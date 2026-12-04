package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureData
import com.dynatech2012.kamleonuserapp.database.MeasureData
import com.dynatech2012.kamleonuserapp.utils.DebugLog
import java.time.ZoneId
import java.util.Date
import javax.inject.Inject

class MeasuresRepository @Inject constructor(
    private val database: DatabaseDataSource,
    private val firestore: FirestoreDataSource,
    private val realtime: RealtimeDataSource,
    private val mark: RetryMark
) {

    private var lastDateLong = 0L       // last date in DB
    private var newMeasuresFS = ArrayList<MeasureData>()
    private var stored: List<MeasureData> = emptyList()
    suspend fun getUserLastMeasureFromDB(): Response<ArrayList<MeasureData>> {
        DebugLog.d(TAG) { "will try to get measures from DB 1" }
        val response = database.getAllMeasures()
        if (response.isSuccess) {
            val measures = response.dataValue
            stored = measures.orEmpty()
            DebugLog.d(TAG) { "got measures from DB 2 size ${measures?.size}" }
            if (measures?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got measures from DB not empty" }
                lastDateLong = measures[0].analysisDate
                DebugLog.d(TAG) { "Latest local measure found" }

            }
            else {
                DebugLog.w(TAG) { "got measures from DB EMPTY" }
                lastDateLong = 0L
            }
        }
        return response
    }

    /** Fetches what is new and saves it; the answer holds every sample, and which of them are new. */
    suspend fun getUserMeasuresFromFS(userId: String?): Response<MergedMeasures> {
        DebugLog.d(TAG) { "will try to get measures from FS 1" }
        val after = fetchAfter(lastDateLong, mark.retryFrom, System.currentTimeMillis())
        return when (val response = firestore.getUserMeasuresNoPag(userId, after)) {
            is Response.Success -> {
                val merged = mergeMeasures(stored, response.data.measures)
                DebugLog.d(TAG) { "got measures from FS, new: ${merged.fresh.size}" }
                mark.retryFrom = response.data.oldestSkipped
                if (merged.fresh.isNotEmpty()) {
                    database.saveMeasures(ArrayList(merged.fresh))
                    newMeasuresFS = ArrayList(merged.fresh)
                }
                stored = merged.all
                lastDateLong = merged.all.firstOrNull()?.analysisDate ?: 0L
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

    suspend fun getUserDailyAverages(userId: String?): Response<ArrayList<AverageDailyMeasureData>> {
        if (newMeasuresFS.isEmpty()) return Response.Success(ArrayList())
        val dates = newMeasuresFS.map { Date(it.analysisDate).toInstant().atZone(ZoneId.systemDefault()).toLocalDate() }
        val newDays = dates.distinct()
        val response = realtime.getDaysAverages(userId, newDays)
        if (response.isSuccess) {
            val measures = response.dataValue
            if (measures?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got measures from FS not empty" }
                saveNewAverageDailyMeasuresToDB(measures)
            } }
        return response
    }
    private suspend fun saveNewAverageDailyMeasuresToDB(measureDataList: List<AverageDailyMeasureData?>?) {
        if (measureDataList != null) {
            val measureDataListNotNull = measureDataList.filterNotNull()
            database.saveAverageDailyMeasures(ArrayList(measureDataListNotNull))
        }
    }

    suspend fun getUserMonthlyAverages(userId: String?): Response<ArrayList<AverageMonthlyMeasureData>> {
        if (newMeasuresFS.isEmpty()) return Response.Success(ArrayList())
        val dates = newMeasuresFS.map { Date(it.analysisDate).toInstant().atZone(ZoneId.systemDefault()).toLocalDate() }
        val newMonths = dates.distinctBy { it.year to it.month }
        val response = realtime.getMonthsAverages(userId, newMonths)
        if (response.isSuccess) {
            val measures = response.dataValue
            if (measures?.isNotEmpty() == true) {
                DebugLog.d(TAG) { "got measures from FS not empty" }
                saveNewAverageMonthlyMeasuresToDB(measures)
            } }
        return response
    }

    private suspend fun saveNewAverageMonthlyMeasuresToDB(measureDataList: List<AverageMonthlyMeasureData?>?) {
        if (measureDataList != null) {
            val measureDataListNotNull = measureDataList.filterNotNull()
            database.saveAverageMonthlyMeasures(ArrayList(measureDataListNotNull))
        }
    }

    companion object {
        val TAG = MeasuresRepository::class.simpleName
    }
}