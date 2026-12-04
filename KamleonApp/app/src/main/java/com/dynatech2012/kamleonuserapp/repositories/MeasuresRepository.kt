package com.dynatech2012.kamleonuserapp.repositories

import java.util.concurrent.ConcurrentHashMap
import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import java.time.YearMonth
import java.time.LocalDate
import java.time.Instant
import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureData
import com.dynatech2012.kamleonuserapp.database.MeasureData
import com.dynatech2012.kamleonuserapp.utils.DebugLog
import java.time.ZoneId
import java.util.Date

/** Built by the DI module, which is why its constructor carries no annotation. */
class MeasuresRepository(
    private val database: DatabaseDataSource,
    private val firestore: MeasureSource,
    private val realtime: AverageSource,
    private val mark: RetryMark,
    private val pending: PendingAverages,
    private val session: SessionData,
    private val now: () -> Long = System::currentTimeMillis
) {

    /** The samples in memory, the newest first, and the session they belong to. */
    private class Samples(val epoch: Int, val list: List<MeasureData>)

    private var samples = Samples(0, emptyList())

    /** A day or month of one session. */
    private data class ReadKey(val epoch: Int, val period: Any)

    /**
     * When each period's average was last answered since a sample of it arrived. Only in memory: after a
     * restart it is read once more.
     */
    private val answeredAt = ConcurrentHashMap<ReadKey, Long>()

    /** The current session's samples: what another one left in memory is not read. */
    @Synchronized
    private fun cached(): List<MeasureData> = if (samples.epoch == session.epoch()) samples.list else emptyList()

    /** A load that outlived its session cannot replace what a newer one kept. */
    @Synchronized
    private fun keep(epoch: Int, list: List<MeasureData>) {
        if (epoch >= samples.epoch) samples = Samples(epoch, list)
    }

    suspend fun getUserLastMeasureFromDB(): Response<ArrayList<MeasureData>> {
        DebugLog.d(TAG) { "will try to get measures from DB 1" }
        // Taken before reading: if the session ends meanwhile, what was read is not the next one's.
        val epoch = session.epoch()
        val response = database.getAllMeasures()
        if (response.isSuccess) {
            val measures = response.dataValue
            keep(epoch, measures.orEmpty())
            DebugLog.d(TAG) { "got measures from DB 2 size ${measures?.size}" }
            if (measures?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got measures from DB not empty" }
            }
            else {
                DebugLog.w(TAG) { "got measures from DB EMPTY" }
            }
        }
        return response
    }

    /** The session a load belongs to: take it when the load starts and hand it to whatever saves. */
    fun sessionEpoch(): Int = session.epoch()

    /** Fetches what is new and saves it; the answer holds every sample, and which of them are new. */
    suspend fun getUserMeasuresFromFS(userId: String?, epoch: Int): Response<MergedMeasures> {
        if (epoch != session.epoch()) return Response.Success(MergedMeasures(emptyList(), emptyList()))
        DebugLog.d(TAG) { "will try to get measures from FS 1" }
        val known = cached()
        val after = fetchAfter(known.firstOrNull()?.analysisDate ?: 0L, mark.retryFrom, now())
        return when (val response = firestore.getUserMeasuresNoPag(userId, after)) {
            is Response.Success -> {
                val merged = mergeMeasures(known, response.data.measures)
                DebugLog.d(TAG) { "got measures from FS, new: ${merged.fresh.size}" }
                val kept = session.write(epoch) {
                    mark.retryFrom = response.data.oldestSkipped
                    if (merged.fresh.isNotEmpty()) {
                        // Before saving them: their averages are owed even if the app stops right here.
                        val days = merged.fresh.mapTo(HashSet()) { dayOf(it) }
                        pending.addDays(days)
                        pending.addMonths(days.mapTo(HashSet()) { YearMonth.from(it) })
                        noteArrival(merged.fresh)
                        pending.forgetAbsentDays(days)
                        pending.forgetAbsentMonths(days.mapTo(HashSet()) { YearMonth.from(it) })
                        // Another load may have saved some of them since this one read the database.
                        val saved = database.getAllMeasures().dataValue.orEmpty()
                        database.saveMeasures(ArrayList(mergeMeasures(saved, merged.fresh).fresh))
                        forgetAnswers(epoch, days, days.mapTo(HashSet()) { YearMonth.from(it) })
                        reviewRecentAverages(epoch, merged.all)
                    }
                    keep(epoch, merged.all)
                }
                if (!kept) return Response.Success(MergedMeasures(emptyList(), emptyList()))
                Response.Success(merged)
            }
            is Response.Failure -> response
            is Response.Loading -> response
            is Response.Inactive -> response
        }
    }

    suspend fun getDailyAveragesFromDB(): Response<ArrayList<AverageDailyMeasureData>> {
        DebugLog.d(TAG) { "will try to get average daily from DB 1" }
        val response = database.getAllAverageDailyMeasures()
        if (response.isSuccess) {
            val avDaily = response.dataValue
            DebugLog.d(TAG) { "got average daily from DB 2 size ${avDaily?.size}" }
            if (avDaily?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got average daily from DB not empty" }
            }
            else {
                DebugLog.w(TAG) { "got average daily from DB EMPTY" }
            }
        }
        return response
    }

    suspend fun getMonthlyAveragesFromDB(): Response<ArrayList<AverageMonthlyMeasureData>> {
        DebugLog.d(TAG) { "will try to get average monthly from DB 1" }
        val response = database.getAllAverageMonthlyMeasures()
        if (response.isSuccess) {
            val avMonthly = response.dataValue
            DebugLog.d(TAG) { "got average monthly from DB 2 size ${avMonthly?.size}" }
            if (avMonthly?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got average monthly from DB not empty" }
            }
            else {
                DebugLog.w(TAG) { "got average monthly from DB EMPTY" }
            }
        }
        return response
    }

    suspend fun getUserDailyAverages(userId: String?, epoch: Int): Response<ArrayList<AverageDailyMeasureData>> {
        // The session ended: whoever asks now has no right to these, and there is nowhere to keep them.
        if (epoch != session.epoch()) return Response.Success(ArrayList())
        val have = database.getAllAverageDailyMeasures().dataValue.orEmpty()
            .mapTo(HashSet()) { LocalDate.of(it.year, it.month, it.day) }
        val days = notWaiting(
            epoch,
            periodsToFetch(pending.days(), cached().mapTo(HashSet()) { dayOf(it) }, have, pending.absentDays()),
            pending.daysSeen(), ::dayOf
        )
        if (days.isEmpty()) return Response.Success(ArrayList())
        val missing: MutableSet<LocalDate> = ConcurrentHashMap.newKeySet()
        val response = realtime.getDaysAverages(userId, days) { missing += it }
        val averages = response.dataValue.orEmpty()
        val kept = session.write(epoch) {
            if (averages.isNotEmpty()) saveNewAverageDailyMeasuresToDB(averages)
            val read = averages.mapTo(HashSet()) { LocalDate.of(it.year, it.month, it.day) }
            noteAnswers(epoch, read + missing)
            pending.removeDays(settled(read, pending.daysSeen(), ::dayOf))
            val gone = givenUp(missing, pending.days(), recentDay())
            pending.removeDays(gone)
            pending.markAbsentDays(gone)
        }
        noteAverages("daily", days.size, averages.size, missing.size)
        return if (kept) response else Response.Success(ArrayList())
    }

    private suspend fun saveNewAverageDailyMeasuresToDB(measureDataList: List<AverageDailyMeasureData?>?) {
        if (measureDataList != null) {
            val measureDataListNotNull = measureDataList.filterNotNull()
            database.saveAverageDailyMeasures(ArrayList(measureDataListNotNull))
        }
    }

    suspend fun getUserMonthlyAverages(userId: String?, epoch: Int): Response<ArrayList<AverageMonthlyMeasureData>> {
        // The session ended: whoever asks now has no right to these, and there is nowhere to keep them.
        if (epoch != session.epoch()) return Response.Success(ArrayList())
        val have = database.getAllAverageMonthlyMeasures().dataValue.orEmpty()
            .mapTo(HashSet()) { YearMonth.of(it.year, it.month) }
        val months = notWaiting(
            epoch,
            periodsToFetch(
                pending.months(), cached().mapTo(HashSet()) { YearMonth.from(dayOf(it)) }, have, pending.absentMonths()
            ),
            pending.monthsSeen()
        ) { YearMonth.from(dayOf(it)) }
        if (months.isEmpty()) return Response.Success(ArrayList())
        val missing: MutableSet<YearMonth> = ConcurrentHashMap.newKeySet()
        val response = realtime.getMonthsAverages(userId, months.map { it.atDay(1) }) { missing += YearMonth.from(it) }
        val averages = response.dataValue.orEmpty()
        val kept = session.write(epoch) {
            if (averages.isNotEmpty()) saveNewAverageMonthlyMeasuresToDB(averages)
            val read = averages.mapTo(HashSet()) { YearMonth.of(it.year, it.month) }
            noteAnswers(epoch, read + missing)
            pending.removeMonths(settled(read, pending.monthsSeen()) { YearMonth.from(dayOf(it)) })
            val gone = givenUp(missing, pending.months(), YearMonth.from(recentDay()))
            pending.removeMonths(gone)
            pending.markAbsentMonths(gone)
        }
        noteAverages("monthly", months.size, averages.size, missing.size)
        return if (kept) response else Response.Success(ArrayList())
    }

    /**
     * A sample arriving is the chance to catch up: the recent days and months whose average is missing, or
     * counts fewer samples than the phone has, are asked for again, even if the server had none before.
     * A missing one is only no longer marked absent, so that if it is still missing it is marked again at
     * once; owing it would have every load ask until the day stops being recent.
     */
    private suspend fun reviewRecentAverages(epoch: Int, all: List<MeasureData>) {
        val from = recentDay()
        val days = all.map { dayOf(it) }.filter { it >= from }.groupingBy { it }.eachCount()
        val recentMonths = days.keys.mapTo(HashSet()) { YearMonth.from(it) }
        val months = all.map { YearMonth.from(dayOf(it)) }.filter { it in recentMonths }.groupingBy { it }.eachCount()
        val dayCounts = database.getAllAverageDailyMeasures().dataValue.orEmpty()
            .associate { LocalDate.of(it.year, it.month, it.day) to it.num }
        val monthCounts = database.getAllAverageMonthlyMeasures().dataValue.orEmpty()
            .associate { YearMonth.of(it.year, it.month) to it.num }
        val shortDays = lacking(days, dayCounts)
        val shortMonths = lacking(months, monthCounts)
        // A stored one that fell short would not be asked for on its own.
        pending.addDays(shortDays.filterTo(HashSet()) { it in dayCounts })
        pending.forgetAbsentDays(shortDays)
        pending.addMonths(shortMonths.filterTo(HashSet()) { it in monthCounts })
        pending.forgetAbsentMonths(shortMonths)
        forgetAnswers(epoch, shortDays, shortMonths)
    }

    /**
     * Of the [periods] to read, all but those already answered whose wait is not over: another read now
     * would most likely say the same. The wait is also limited from the answer itself, so that a phone
     * whose clock is behind, for which it would not end, still reads now and then.
     */
    private fun <T : Any> notWaiting(
        epoch: Int, periods: List<T>, seen: Map<T, Long>, periodOf: (MeasureData) -> T
    ): List<T> {
        val over = settled(periods.toSet(), seen, periodOf)
        val time = now()
        return periods.filter { period ->
            val answered = answeredAt[ReadKey(epoch, period)]
            answered == null || period in over || time < answered || isSettled(answered, time)
        }
    }

    private fun noteAnswers(epoch: Int, periods: Set<Any>) {
        val time = now()
        periods.forEach { answeredAt[ReadKey(epoch, it)] = time }
    }

    /** A sample arriving makes its periods worth reading at once. */
    private fun forgetAnswers(epoch: Int, days: Set<LocalDate>, months: Set<YearMonth>) {
        days.forEach { answeredAt.remove(ReadKey(epoch, it)) }
        months.forEach { answeredAt.remove(ReadKey(epoch, it)) }
    }

    /** Notes when the app got the recent ones of [fresh]: the server may have got them long after they were taken. */
    private fun noteArrival(fresh: List<MeasureData>) {
        val from = recentDay()
        val days = fresh.map { dayOf(it) }.filterTo(HashSet()) { it >= from }
        pending.markDaysSeen(days, now())
        pending.markMonthsSeen(days.mapTo(HashSet()) { YearMonth.from(it) }, now())
    }

    /**
     * Of the [periods] just read, those the server has had time to count: since their newest sample, and
     * since the app got it ([seen]). An arrival noted later than now comes from a clock that was ahead and
     * has been set right: waiting for it would last as long as the error.
     */
    private fun <T> settled(periods: Set<T>, seen: Map<T, Long>, periodOf: (MeasureData) -> T): Set<T> {
        val newest = cached().groupBy(periodOf).mapValues { (_, samples) -> samples.maxOf { it.analysisDate } }
        val time = now()
        return periods.filterTo(HashSet()) { period ->
            listOfNotNull(newest[period], seen[period]?.takeIf { it <= time }).maxOrNull()?.let { isSettled(it, time) } ?: true
        }
    }

    /** From this day on, a missing average that a new sample is owed may still be on its way. */
    private fun recentDay(): LocalDate = dayOf(now()).minusDays(AVERAGE_WAIT_DAYS)

    /** One line for the whole batch: a line for each read would push everything else out of the trail. */
    private fun noteAverages(kind: String, asked: Int, read: Int, missing: Int) =
        Diagnostics.trail("averages $kind", mapOf("asked" to asked, "read" to read, "missing" to missing))

    private fun dayOf(measure: MeasureData): LocalDate = dayOf(measure.analysisDate)

    private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    private suspend fun saveNewAverageMonthlyMeasuresToDB(measureDataList: List<AverageMonthlyMeasureData?>?) {
        if (measureDataList != null) {
            val measureDataListNotNull = measureDataList.filterNotNull()
            database.saveAverageMonthlyMeasures(ArrayList(measureDataListNotNull))
        }
    }

    companion object {
        /** How long the server is given to compute the average a new sample changed. */
        private const val AVERAGE_WAIT_DAYS = 7L
        val TAG = MeasuresRepository::class.simpleName
    }
}