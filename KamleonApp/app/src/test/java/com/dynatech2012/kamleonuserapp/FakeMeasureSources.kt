package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureDataDao
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureDataDao
import com.dynatech2012.kamleonuserapp.database.MeasureData
import com.dynatech2012.kamleonuserapp.database.MeasureDataDao
import com.dynatech2012.kamleonuserapp.repositories.AverageSource
import com.dynatech2012.kamleonuserapp.repositories.DatabaseDataSource
import com.dynatech2012.kamleonuserapp.repositories.FetchedMeasures
import com.dynatech2012.kamleonuserapp.repositories.MeasureSource
import com.dynatech2012.kamleonuserapp.repositories.Response
import com.dynatech2012.kamleonuserapp.repositories.RetryMark
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

fun sampleAt(millis: Long) = MeasureData().apply { analysisDate = millis }

fun millisOf(day: LocalDate): Long = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

class FakeMeasureDao : MeasureDataDao {
    val rows = mutableListOf<MeasureData>()
    override suspend fun insertMeasure(measureData: MeasureData): Long { rows += measureData; return rows.size.toLong() }
    override suspend fun insertMeasures(measureDataList: List<MeasureData>) { rows += measureDataList }
    override suspend fun deleteMeasuresFromDate(analysisDate: Long) { rows.removeAll { it.analysisDate < analysisDate } }
    override suspend fun getAllMeasures(): List<MeasureData> = rows.sortedByDescending { it.analysisDate }
    override suspend fun deleteAllMeasures() = rows.clear()
}

class FakeDailyDao : AverageDailyMeasureDataDao {
    val rows = mutableMapOf<String, AverageDailyMeasureData>()
    override suspend fun insertAverageDailyMeasure(averageDailyMeasureData: AverageDailyMeasureData): Long {
        rows[averageDailyMeasureData.id] = averageDailyMeasureData
        return rows.size.toLong()
    }
    override suspend fun insertAverageDailyMeasures(averageDailyMeasureDataList: List<AverageDailyMeasureData>) =
        averageDailyMeasureDataList.forEach { rows[it.id] = it }
    override suspend fun deleteAverageDailyMeasuresFromDay(day: Int) = Unit
    override suspend fun deleteAverageDailyMeasuresFromMonth(month: Int) = Unit
    override suspend fun deleteAverageDailyMeasuresFromYear(year: Int) = Unit
    override suspend fun getAllAverageDailyMeasures() = rows.values.toList()
    override suspend fun deleteAllAverageDailyMeasures() = rows.clear()
}

class FakeMonthlyDao : AverageMonthlyMeasureDataDao {
    val rows = mutableMapOf<String, AverageMonthlyMeasureData>()
    override suspend fun insertAverageMonthlyMeasure(averageMonthlyMeasureData: AverageMonthlyMeasureData): Long {
        rows[averageMonthlyMeasureData.id] = averageMonthlyMeasureData
        return rows.size.toLong()
    }
    override suspend fun insertAverageMonthlyMeasures(averageMonthlyMeasureDataList: List<AverageMonthlyMeasureData>) =
        averageMonthlyMeasureDataList.forEach { rows[it.id] = it }
    override suspend fun deleteAverageMonthlyMeasuresFromMonth(month: Int) = Unit
    override suspend fun deleteAverageMonthlyMeasuresFromYear(year: Int) = Unit
    override suspend fun getAllAverageMonthlyMeasures() = rows.values.toList()
    override suspend fun deleteAllAverageMonthlyMeasures() = rows.clear()
}

class FakeDatabase {
    val measures = FakeMeasureDao()
    val daily = FakeDailyDao()
    val monthly = FakeMonthlyDao()
    val source = DatabaseDataSource(measures, daily, monthly)
}

/** The server's samples; like the query, it answers with those after the date asked for. */
class FakeMeasureSource : MeasureSource {
    var server = listOf<Long>()
    var oldestSkipped: Long? = null
    var calls = 0
    var beforeAnswer: suspend () -> Unit = {}
    override suspend fun getUserMeasuresNoPag(userId: String?, lastDate: Long?): Response<FetchedMeasures> {
        calls++
        beforeAnswer()
        val after = lastDate ?: 0
        return Response.Success(FetchedMeasures(server.filter { it > after }.sortedDescending().map(::sampleAt), oldestSkipped))
    }
}

/** Averages for the days in [known]; the others have none on the server. */
class FakeAverageSource : AverageSource {
    var known = setOf<LocalDate>()
    var calls = 0
    val askedDays = mutableListOf<LocalDate>()
    val askedMonths = mutableListOf<YearMonth>()
    var failing = false
    override suspend fun getDaysAverages(
        userId: String?, dayArray: List<LocalDate>, onMissing: (LocalDate) -> Unit
    ): Response<ArrayList<AverageDailyMeasureData>> {
        calls++
        askedDays += dayArray
        if (failing) return Response.Failure(IllegalStateException("down"))
        dayArray.filterNot { it in known }.forEach(onMissing)
        return Response.Success(ArrayList(dayArray.filter { it in known }.map {
            AverageDailyMeasureData(70.0, 1f, 80, 60, 10.0, 1, 1.01f, 200.0, it.year, it.monthValue, it.dayOfMonth, millisOf(it))
        }))
    }
    override suspend fun getMonthsAverages(
        userId: String?, monthArray: List<LocalDate>, onMissing: (LocalDate) -> Unit
    ): Response<ArrayList<AverageMonthlyMeasureData>> {
        calls++
        askedMonths += monthArray.map { YearMonth.from(it) }
        monthArray.forEach(onMissing)
        return Response.Success(ArrayList())
    }
}

class FakeRetryMark : RetryMark {
    override var retryFrom: Long? = null
}
