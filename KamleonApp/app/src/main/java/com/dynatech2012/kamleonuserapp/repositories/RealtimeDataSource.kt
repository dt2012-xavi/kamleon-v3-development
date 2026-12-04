package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.database.twoDigits
import com.dynatech2012.kamleonuserapp.diagnostics.Detail
import com.dynatech2012.kamleonuserapp.diagnostics.Problem
import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import com.dynatech2012.kamleonuserapp.diagnostics.notSignedIn
import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.constants.Constants
import com.dynatech2012.kamleonuserapp.constants.FirebaseConstants.REALTIME_COLLECTION_AVERAGES
import com.dynatech2012.kamleonuserapp.constants.FirebaseConstants.REALTIME_FOLDER_DAILY
import com.dynatech2012.kamleonuserapp.constants.FirebaseConstants.REALTIME_FOLDER_MONTHLY
import com.dynatech2012.kamleonuserapp.constants.FirebaseConstants.USER_UID_DEBUG
import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.database.AverageMonthlyMeasureData
import com.dynatech2012.kamleonuserapp.network.CallKind
import com.dynatech2012.kamleonuserapp.network.NetworkGate
import com.google.firebase.Firebase
import com.google.firebase.database.database
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import javax.inject.Inject
import com.dynatech2012.kamleonuserapp.utils.DebugLog

/**
 *
 * <font color="teal">
 * Edu:<br></br>
 * This repository has the responsibility
 * to manage access to Realtime Database <br></br>
 * It holds a reference to Realtime FirebaseDatabase instance
</font> */
class RealtimeDataSource @Inject constructor(
    private val userRepository: UserRepository,
    private val gate: NetworkGate
) : AverageSource {
    private val db =  Firebase.database
    private val averagesRef = db.reference.child(REALTIME_COLLECTION_AVERAGES)

    private val uuid: String?
        get() = if (Constants.DEBUG_MODE) USER_UID_DEBUG else userRepository.uuid

    /**
     *
     * <font color="teal">
     * Edu:<br></br>
     * Upload a new scanned QR ID to Realtime
    </font> */

    /**
     *
     * <font color="teal">
     * Edu:<br></br>
     * ------- DAILY AVERAGE MEASURES -------
    </font> */
    override suspend fun getDaysAverages(
        userId: String?,
        dayArray: List<LocalDate>,
        onMissing: (LocalDate) -> Unit
    ): Response<ArrayList<AverageDailyMeasureData>> {
        DebugLog.d(TAG) { "getDaysAverage" }
        if (userId == null) return notSignedIn(Operation.MeasuresDaily)
        val ref = averagesRef.child(userId).child(REALTIME_FOLDER_DAILY)
        val results = coroutineScope {
            dayArray.map { dayItem ->
                async {
                    val year = dayItem.year
                    val monthInt = dayItem.monthValue
                    val dayInt = dayItem.dayOfMonth
                    val month = twoDigits(monthInt)
                    val day = twoDigits(dayInt)
                    val read = gate.safeCall(Operation.MeasuresDaily, CallKind.Read) {
                        val map = ref.child(year.toString()).child(month).child(day).get().await()
                        if (!map.exists()) {
                            onMissing(dayItem)
                            throw MissingAverageException()
                        }
                        AverageDailyMeasureData(map, year, monthInt, dayInt)
                    }
                    read.dataValue?.let { Result.success(it) }
                        ?: Result.failure(read.error ?: IllegalStateException("No daily average"))
                }
            }.awaitAll()
        }
        return averagesResult(Operation.MeasuresDaily, results)
    }

    /**
     *
     * <font color="teal">
     * Edu:<br></br>
     * ------- MONTHLY AVERAGE MEASURES -------
    </font> */

    override suspend fun getMonthsAverages(
        userId: String?,
        monthArray: List<LocalDate>,
        onMissing: (LocalDate) -> Unit
    ): Response<ArrayList<AverageMonthlyMeasureData>> {
        DebugLog.d(TAG) { "getMonthAverage" }
        if (userId == null) return notSignedIn(Operation.MeasuresMonthly)
        val ref = averagesRef.child(userId).child(REALTIME_FOLDER_MONTHLY)
        val results = coroutineScope {
            monthArray.map { monthItem ->
                async {
                    val year = monthItem.year
                    val monthInt = monthItem.monthValue
                    val month = twoDigits(monthInt)
                    val read = gate.safeCall(Operation.MeasuresMonthly, CallKind.Read) {
                        val map = ref.child(year.toString()).child(month).get().await()
                        if (!map.exists()) {
                            onMissing(monthItem)
                            throw MissingAverageException()
                        }
                        AverageMonthlyMeasureData(map, year, monthInt)
                    }
                    read.dataValue?.let { Result.success(it) }
                        ?: Result.failure(read.error ?: IllegalStateException("No monthly average"))
                }
            }.awaitAll()
        }
        return averagesResult(Operation.MeasuresMonthly, results)
    }

    companion object {
        private val TAG = RealtimeDataSource::class.java.simpleName
    }
}

/** The server has no average for that day or month. */
class MissingAverageException : Exception("No average")

/**
 * The outcome of reading each day or month on its own: what was read, or the first failure when
 * **every** read failed. A network failure must not look like "no data" (an empty success).
 */
internal fun <T : Any> averagesResult(operation: Operation, results: List<Result<T>>): Response<ArrayList<T>> {
    val values = results.mapNotNull { it.getOrNull() }
    // A day or month with no average is not a failure: there is simply nothing there yet.
    val failures = results.mapNotNull { it.exceptionOrNull() }.filterNot { it is MissingAverageException }
    val firstFailure = failures.firstOrNull()
    if (values.isNotEmpty() && firstFailure != null) {
        // The gate already reported each cause; this says that the rest was shown without them.
        Diagnostics.problem(
            operation, Problem.PARTIAL_RESULT,
            mapOf(Detail.FAILED to failures.size, Detail.TOTAL to results.size)
        )
    }
    return if (values.isEmpty() && firstFailure != null) {
        Response.Failure(firstFailure as Exception)
    } else {
        Response.Success(ArrayList(values))
    }
}
