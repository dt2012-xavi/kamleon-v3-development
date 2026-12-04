package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.repositories.PendingAverages
import com.dynatech2012.kamleonuserapp.repositories.decodePeriods
import com.dynatech2012.kamleonuserapp.repositories.decodeSeen
import com.dynatech2012.kamleonuserapp.repositories.encodeSeen
import com.dynatech2012.kamleonuserapp.repositories.encodePeriods
import com.dynatech2012.kamleonuserapp.repositories.givenUp
import com.dynatech2012.kamleonuserapp.repositories.lacking
import com.dynatech2012.kamleonuserapp.repositories.periodsToFetch
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakePendingAverages : PendingAverages {
    private val days = mutableSetOf<LocalDate>()
    private val months = mutableSetOf<YearMonth>()
    override fun days(): Set<LocalDate> = days.toSet()
    override fun addDays(added: Set<LocalDate>) { days += added }
    override fun removeDays(done: Set<LocalDate>) { days -= done; seenDays -= done }
    private val seenDays = mutableMapOf<LocalDate, Long>()
    private val seenMonths = mutableMapOf<YearMonth, Long>()
    override fun daysSeen(): Map<LocalDate, Long> = seenDays.toMap()
    override fun markDaysSeen(days: Set<LocalDate>, at: Long) { days.forEach { seenDays[it] = at } }
    override fun monthsSeen(): Map<YearMonth, Long> = seenMonths.toMap()
    override fun markMonthsSeen(months: Set<YearMonth>, at: Long) { months.forEach { seenMonths[it] = at } }
    override fun months(): Set<YearMonth> = months.toSet()
    override fun addMonths(added: Set<YearMonth>) { months += added }
    override fun removeMonths(done: Set<YearMonth>) { months -= done; seenMonths -= done }
    private val absentDays = mutableSetOf<LocalDate>()
    private val absentMonths = mutableSetOf<YearMonth>()
    override fun absentDays(): Set<LocalDate> = absentDays.toSet()
    override fun markAbsentDays(added: Set<LocalDate>) { absentDays += added }
    override fun forgetAbsentDays(done: Set<LocalDate>) { absentDays -= done }
    override fun absentMonths(): Set<YearMonth> = absentMonths.toSet()
    override fun markAbsentMonths(added: Set<YearMonth>) { absentMonths += added }
    override fun forgetAbsentMonths(done: Set<YearMonth>) { absentMonths -= done }
}

class PendingAveragesTest {
    private val monday: LocalDate = LocalDate.of(2026, 11, 30)
    private val tuesday: LocalDate = LocalDate.of(2026, 12, 1)

    @Test fun aDayWhoseAverageFailedIsAskedAgainAfterARestart() {
        val store = FakePendingAverages().apply { addDays(setOf(monday)) }
        // The next launch: nothing new, and an old average of that day is already stored.
        assertEquals(listOf(monday), periodsToFetch(store.days(), setOf(monday), setOf(monday)))
    }

    @Test fun seenTimesSurviveEncodingAndBadOnesAreDropped() =
        assertEquals(
            mapOf(monday to 5L),
            decodeSeen(encodeSeen(mapOf(monday to 5L)) + ",junk,2026-12-01=x", LocalDate::parse)
        )

    @Test fun anAverageThatCountsFewerSamplesIsLacking() =
        assertEquals(setOf(monday, tuesday), lacking(mapOf(monday to 2, tuesday to 1), mapOf(monday to 1)))

    @Test fun anAverageThatCountsThemAllIsNot() =
        assertTrue(lacking(mapOf(monday to 2), mapOf(monday to 3)).isEmpty())

    @Test fun daysWithSamplesAndNoAverageAreRecovered() =
        assertEquals(listOf(tuesday), periodsToFetch(emptySet(), setOf(monday, tuesday), setOf(monday)))

    @Test fun aNewSampleRefreshesAnExistingAverage() =
        assertEquals(listOf(tuesday), periodsToFetch(setOf(tuesday), setOf(tuesday), setOf(tuesday)))

    /** As before this change: a new phone gets all its averages in the first load, the newest first. */
    @Test fun everyPeriodIsAskedForAtOnceNewestFirst() {
        val days = (0L until 400L).map { monday.minusDays(it) }.toSet()
        val asked = periodsToFetch(emptySet(), days, emptySet())
        assertEquals(400, asked.size)
        assertEquals(monday, asked.first())
    }

    @Test fun aDayKnownToHaveNoAverageIsNotRecoveredAgain() =
        assertEquals(emptyList<LocalDate>(), periodsToFetch(emptySet(), setOf(monday), emptySet(), absent = setOf(monday)))

    @Test fun aNewSampleAsksForADayThatHadNoAverage() =
        assertEquals(listOf(monday), periodsToFetch(setOf(monday), setOf(monday), emptySet(), absent = setOf(monday)))

    @Test fun aMissingAverageIsGivenUpUnlessTheServerMayStillBeComputingIt() {
        val old = monday.minusDays(40)
        val recentFrom = monday.minusDays(7)
        // Owed by a new sample and recent: asked again. Old, or only found by the recovery: given up.
        assertEquals(
            setOf(old, tuesday),
            givenUp(missing = setOf(old, monday, tuesday), pending = setOf(old, monday), recentFrom = recentFrom)
        )
    }

    @Test fun periodsSurviveBeingWrittenDown() {
        val days = setOf(monday, tuesday)
        assertEquals(days, decodePeriods(encodePeriods(days), LocalDate::parse))
        val months = setOf(YearMonth.of(2026, 11))
        assertEquals(months, decodePeriods(encodePeriods(months), YearMonth::parse))
        assertEquals(emptySet<LocalDate>(), decodePeriods(null, LocalDate::parse))
        assertEquals(setOf(monday), decodePeriods("nonsense,2026-11-30", LocalDate::parse))
    }
}
