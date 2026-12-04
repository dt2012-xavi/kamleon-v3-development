package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureData
import com.dynatech2012.kamleonuserapp.repositories.MeasuresRepository
import com.dynatech2012.kamleonuserapp.repositories.SessionData
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MeasuresRepositoryTest {
    private val database = FakeDatabase()
    private val server = FakeMeasureSource()
    private val averages = FakeAverageSource()
    private val mark = FakeRetryMark()
    private val pending = FakePendingAverages()
    private val session = SessionData()
    private val today: LocalDate = LocalDate.now()
    private val longAgo: LocalDate = today.minusDays(60)

    private val noon: Long = millisOf(today)
    private var clock = noon + 60 * 60 * 1000

    private fun repository() = MeasuresRepository(database.source, server, averages, mark, pending, session) { clock }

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

    /** Two screens can load at the same time: both read the database before either saves. */
    @Test fun twoLoadsAtOnceDoNotDuplicateASample() = runTest {
        server.server = listOf(millisOf(longAgo))
        val answer = CompletableDeferred<Unit>()
        server.beforeAnswer = { answer.await() }
        val first = repository()
        val second = repository()
        launch { first.load() }
        launch { second.load() }
        runCurrent()
        answer.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, database.measures.rows.size)
    }

    @Test fun aFinishedSessionAsksForNothingElse() = runTest {
        server.server = listOf(millisOf(longAgo))
        val repository = repository()
        val before = repository.sessionEpoch()
        repository.load(before)
        session.clear { database.measures.rows.clear() }
        repository.getUserMeasuresFromFS(null, before)
        repository.getUserDailyAverages(null, before)
        repository.getUserMonthlyAverages(null, before)
        assertEquals(1, server.calls)
        assertEquals(0, averages.calls)
    }

    /** The server computes the average after the sample arrives: one read at once may be the old one. */
    @Test fun anAverageOfASampleJustTakenIsAskedForAgain() = runTest {
        server.server = listOf(noon)
        averages.known = setOf(today)
        clock = noon + 60 * 1000
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertEquals(1, database.daily.rows.size)
        assertEquals(setOf(today), pending.days())
    }

    @Test fun anAverageOfASettledSampleIsNot() = runTest {
        server.server = listOf(noon)
        averages.known = setOf(today)
        clock = noon + 11 * 60 * 1000
        val repository = repository()
        repository.load()
        // The sample has just reached the app: it is also waited for from then.
        clock += 11 * 60 * 1000
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertTrue(pending.days().isEmpty())
    }

    @Test fun aSampleThatArrivesLateIsReadAgainAfterTheWait() = runTest {
        val day = today.minusDays(2)
        server.server = listOf(millisOf(day))
        averages.known = setOf(day)
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertEquals(setOf(day), pending.days())
        clock += 11 * 60 * 1000
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertTrue(pending.days().isEmpty())
        assertTrue(pending.daysSeen().isEmpty())
    }

    /** The phone's clock was ahead when the sample arrived and has been set right since. */
    @Test fun anArrivalNotedInTheFutureDoesNotHoldTheAverage() = runTest {
        val day = today.minusDays(2)
        server.server = listOf(millisOf(day))
        averages.known = setOf(day)
        val right = clock
        clock = right + 2 * 24 * 60 * 60 * 1000L
        val repository = repository()
        repository.load()
        clock = right
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertTrue(pending.days().isEmpty())
    }

    @Test fun anOldSampleThatArrivesIsNotNotedAsSeen() = runTest {
        server.server = listOf(millisOf(longAgo))
        repository().load()
        assertTrue(pending.daysSeen().isEmpty())
        assertTrue(pending.monthsSeen().isEmpty())
    }

    @Test fun anOldMissingAverageIsGivenUp() = runTest {
        server.server = listOf(millisOf(longAgo))
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertTrue(pending.days().isEmpty())
        assertEquals(setOf(longAgo), pending.absentDays())
    }

    @Test fun aStaleLoadDoesNotEmptyTheNewSessionsCache() = runTest {
        server.server = listOf(millisOf(longAgo))
        val answer = CompletableDeferred<Unit>()
        server.beforeAnswer = { answer.await() }
        val repository = repository()
        val old = repository.sessionEpoch()
        launch { repository.load(old) }
        runCurrent()
        session.clear { database.measures.rows.clear() }
        server.beforeAnswer = {}
        repository.load()
        answer.complete(Unit)
        advanceUntilIdle()
        server.server = emptyList()
        val kept = repository.getUserMeasuresFromFS("user", repository.sessionEpoch())
        assertEquals(1, kept.dataValue!!.all.size)
    }

    @Test fun theNextSessionDoesNotSeeThePreviousSamples() = runTest {
        server.server = listOf(millisOf(longAgo))
        val repository = repository()
        repository.load()
        session.clear { database.measures.rows.clear() }
        server.server = emptyList()
        val answer = repository.getUserMeasuresFromFS("user", repository.sessionEpoch())
        assertTrue(answer.dataValue!!.all.isEmpty())
    }

    @Test fun theRetryWindowFollowsTheRepositorysClock() = runTest {
        clock = 1_000_000_000L
        database.measures.rows += sampleAt(900_000_000L)
        mark.retryFrom = 500_000_000L
        server.server = listOf(600_000_000L)
        repository().load()
        assertTrue(database.measures.rows.any { it.analysisDate == 600_000_000L })
    }

    private suspend fun storeDay(day: LocalDate, samples: Int, counted: Int) {
        repeat(samples) { database.measures.rows += sampleAt(millisOf(day) + it) }
        database.source.saveAverageDailyMeasures(arrayListOf(
            AverageDailyMeasureData(70.0, 1f, 80, 60, 10.0, counted, 1.01f, 200.0, day.year, day.monthValue, day.dayOfMonth, millisOf(day))
        ))
    }

    @Test fun aNewSampleBringsBackARecentAverageThatFellShort() = runTest {
        val short = today.minusDays(3)
        storeDay(short, samples = 2, counted = 1)
        server.server = listOf(noon)
        repository().load()
        assertTrue(short in pending.days())
        assertTrue(YearMonth.from(short) in pending.months())
        assertTrue(short !in pending.daysSeen())
    }

    @Test fun aRecentDayMarkedAbsentIsAskedForAgain() = runTest {
        val absent = today.minusDays(3)
        database.measures.rows += sampleAt(millisOf(absent))
        pending.markAbsentDays(setOf(absent))
        server.server = listOf(noon)
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertEquals(1, averages.askedDays.count { it == absent })
    }

    /** Once more for each sample that arrives, not on every load until the day stops being recent. */
    @Test fun aRecentDayStillWithoutAverageIsNotAskedOnEveryLoad() = runTest {
        val absent = today.minusDays(3)
        database.measures.rows += sampleAt(millisOf(absent))
        pending.markAbsentDays(setOf(absent))
        server.server = listOf(noon)
        val repository = repository()
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        repository.load()
        repository.getUserDailyAverages("user", repository.sessionEpoch())
        assertEquals(1, averages.askedDays.count { it == absent })
        assertTrue(absent in pending.absentDays())
    }

    @Test fun anOldShortAverageIsLeftAlone() = runTest {
        storeDay(longAgo, samples = 2, counted = 1)
        server.server = listOf(noon)
        repository().load()
        assertTrue(longAgo !in pending.days())
    }

    @Test fun withNoNewSampleNothingIsReviewed() = runTest {
        storeDay(today.minusDays(3), samples = 2, counted = 1)
        repository().load()
        assertTrue(pending.days().isEmpty())
    }

    private suspend fun MeasuresRepository.readDays() = getUserDailyAverages("user", sessionEpoch())

    private val minute = 60 * 1000L

    /** Loads a sample taken a minute ago and reads its averages: the wait for them starts. */
    private suspend fun loadedJustNow(): MeasuresRepository {
        clock = noon + minute
        server.server = listOf(noon)
        averages.known = setOf(today)
        val repository = repository()
        repository.load()
        repository.readDays()
        return repository
    }

    @Test fun duringTheWaitAnAverageIsReadOnce() = runTest {
        val repository = loadedJustNow()
        clock += minute
        repository.load()
        repository.readDays()
        assertEquals(1, averages.askedDays.size)
        assertEquals(setOf(today), pending.days())
    }

    @Test fun afterTheWaitItIsReadOnceMore() = runTest {
        val repository = loadedJustNow()
        clock += 11 * minute
        repository.readDays()
        repository.readDays()
        assertEquals(2, averages.askedDays.size)
        assertTrue(pending.days().isEmpty())
    }

    @Test fun aNewSampleLetsTheAverageBeReadAtOnce() = runTest {
        val repository = loadedJustNow()
        server.server = listOf(noon, noon + minute)
        clock += minute
        repository.load()
        repository.readDays()
        assertEquals(2, averages.askedDays.size)
    }

    @Test fun aReadThatFailedIsTriedOnTheNextLoad() = runTest {
        clock = noon + minute
        server.server = listOf(noon)
        averages.failing = true
        val repository = repository()
        repository.load()
        repository.readDays()
        repository.readDays()
        assertEquals(2, averages.askedDays.size)
    }

    @Test fun anAverageNotThereYetIsNotAskedForAgainDuringTheWait() = runTest {
        clock = noon + minute
        server.server = listOf(noon)
        val repository = repository()
        repository.load()
        repository.readDays()
        repository.readDays()
        assertEquals(1, averages.askedDays.size)
        repository.getUserMonthlyAverages("user", repository.sessionEpoch())
        repository.getUserMonthlyAverages("user", repository.sessionEpoch())
        assertEquals(1, averages.askedMonths.size)
    }

    @Test fun anAverageFoundShortWhenASampleArrivesIsReadAtOnce() = runTest {
        val short = today.minusDays(3)
        server.server = listOf(millisOf(short), millisOf(short) + 1)
        averages.known = setOf(short)
        val repository = repository()
        repository.load()
        repository.readDays()
        server.server += noon
        repository.load()
        repository.readDays()
        assertEquals(2, averages.askedDays.count { it == short })
    }

    /** A phone whose clock is behind never reaches the end of the wait: it must not stop reading. */
    @Test fun withTheClockBehindTheAverageIsStillReadNowAndThen() = runTest {
        clock = noon - 24 * 60 * minute
        server.server = listOf(noon)
        averages.known = setOf(today)
        val repository = repository()
        repository.load()
        repository.readDays()
        clock += 11 * minute
        repository.readDays()
        assertEquals(2, averages.askedDays.size)
    }
}
