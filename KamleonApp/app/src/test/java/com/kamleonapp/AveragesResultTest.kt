package com.kamleonapp

import com.dynatech2012.kamleonuserapp.diagnostics.Diagnostics
import com.dynatech2012.kamleonuserapp.diagnostics.FakeBackend
import com.dynatech2012.kamleonuserapp.diagnostics.Operation
import com.dynatech2012.kamleonuserapp.repositories.MissingAverageException
import com.dynatech2012.kamleonuserapp.repositories.Response
import com.dynatech2012.kamleonuserapp.repositories.averagesResult
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The averages are read one day or month at a time; a network failure must not look like "no data". */
class AveragesResultTest {
    private val fake = FakeBackend()

    @Before fun start() {
        Diagnostics.resetForTest()
        Diagnostics.init(fake) { true }
    }

    @After fun stop() = Diagnostics.resetForTest()

    @Test fun somePartialFailuresAreReported() {
        val result = averagesResult(Operation.MeasuresDaily, listOf(Result.success(1), Result.failure(IOException("x")), Result.success(3)))
        assertEquals(Response.Success(arrayListOf(1, 3)), result)
        assertEquals("measures.daily_averages PARTIAL_RESULT", fake.records.single().message)
        assertEquals(mapOf("operation" to "measures.daily_averages", "failed" to "1", "total" to "3"), fake.recordKeys.single())
    }

    @Test fun missingDaysAreNotAFailure() {
        val allMissing = averagesResult(Operation.MeasuresDaily, listOf(Result.failure<Int>(MissingAverageException())))
        assertEquals(Response.Success(arrayListOf<Int>()), allMissing)
        averagesResult(Operation.MeasuresDaily, listOf(Result.success(1), Result.failure(MissingAverageException())))
        assertTrue(fake.records.isEmpty())
    }

    @Test fun allSucceedingReportsNothing() {
        averagesResult(Operation.MeasuresDaily, listOf(Result.success(1)))
        assertTrue(fake.records.isEmpty())
    }

    @Test fun someReadsSucceedingGivesTheOnesThatDid() {
        val result = averagesResult(Operation.MeasuresDaily, listOf(Result.success(1), Result.failure(IOException("x")), Result.success(3)))
        assertEquals(Response.Success(arrayListOf(1, 3)), result)
    }

    @Test fun everyReadFailingIsAFailureWithTheFirstException() {
        val first = IOException("first")
        val result = averagesResult(Operation.MeasuresDaily, listOf(Result.failure<Int>(first), Result.failure<Int>(IOException("second"))))
        assertTrue(result is Response.Failure)
        assertEquals(first, (result as Response.Failure).exception)
    }

    @Test fun nothingToReadIsAnEmptySuccess() {
        assertEquals(Response.Success(arrayListOf<Int>()), averagesResult(Operation.MeasuresDaily, emptyList<Result<Int>>()))
    }
}
