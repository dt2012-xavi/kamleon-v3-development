package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.repositories.MeasuresRepository
import com.dynatech2012.kamleonuserapp.repositories.SessionData
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuresRepositoryTest {
    private val database = FakeDatabase()
    private val server = FakeMeasureSource()
    private val averages = FakeAverageSource()
    private val mark = FakeRetryMark()
    private val pending = FakePendingAverages()
    private val session = SessionData()
    private val today: LocalDate = LocalDate.now()
    private val longAgo: LocalDate = today.minusDays(60)

    private fun repository() = MeasuresRepository(database.source, server, averages, mark, pending, session)

    private suspend fun MeasuresRepository.load(epoch: Int = sessionEpoch()) {
        getUserLastMeasureFromDB()
        getUserMeasuresFromFS("user", epoch)
    }

    @Test fun newSamplesAreSavedAndTheirAveragesOwed() = runTest {
        server.server = listOf(millisOf(longAgo))
        repository().load()
        assertEquals(1, database.measures.rows.size)
        assertEquals(setOf(longAgo), pending.days())
    }

    @Test fun aDroppedLoadSavesNothing() = runTest {
        server.server = listOf(millisOf(longAgo))
        val repository = repository()
        val before = repository.sessionEpoch()
        session.clear { }
        repository.load(before)
        assertTrue(database.measures.rows.isEmpty())
        assertTrue(pending.days().isEmpty())
    }

    @Test fun aSkippedSampleLeavesTheRetryMark() = runTest {
        server.oldestSkipped = millisOf(longAgo)
        repository().load()
        assertEquals(millisOf(longAgo), mark.retryFrom)
    }

    @Test fun anAverageThatArrivesIsNoLongerOwed() = runTest {
        server.server = listOf(millisOf(longAgo))
        averages.known = setOf(longAgo)
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertEquals(1, database.daily.rows.size)
        assertTrue(pending.days().isEmpty())
    }

    @Test fun anOldMissingAverageIsGivenUp() = runTest {
        server.server = listOf(millisOf(longAgo))
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertTrue(pending.days().isEmpty())
        assertEquals(setOf(longAgo), pending.absentDays())
    }
}
