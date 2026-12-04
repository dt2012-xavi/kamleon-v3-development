package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureData
import java.time.LocalDate

/** Where the samples of a user come from. */
interface MeasureSource {
    /** The samples after [lastDate] (milliseconds), the newest first. */
    suspend fun getUserMeasuresNoPag(userId: String?, lastDate: Long?): Response<FetchedMeasures>
}

/** Where the daily and monthly averages come from; [onMissing] is told of each one the server lacks. */
interface AverageSource {
    suspend fun getDaysAverages(
        userId: String?,
        dayArray: List<LocalDate>,
        onMissing: (LocalDate) -> Unit = {}
    ): Response<ArrayList<AverageDailyMeasureData>>

    suspend fun getMonthsAverages(
        userId: String?,
        monthArray: List<LocalDate>,
        onMissing: (LocalDate) -> Unit = {}
    ): Response<ArrayList<AverageMonthlyMeasureData>>
}
