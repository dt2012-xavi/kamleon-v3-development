package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.database.MeasureData
import com.dynatech2012.kamleonuserapp.repositories.RETRY_WINDOW_MS
import com.dynatech2012.kamleonuserapp.repositories.fetchAfter
import com.dynatech2012.kamleonuserapp.repositories.mergeMeasures
import com.dynatech2012.kamleonuserapp.repositories.queryStart
import org.junit.Assert.assertEquals
import org.junit.Test

class MeasureSyncTest {
    private val now = 10_000_000_000L
    private fun sample(date: Long) = MeasureData().apply { analysisDate = date }

    @Test fun withNothingSkippedItFetchesAfterTheNewest() = assertEquals(500, fetchAfter(500, null, now))

    /** The query asks for what is after this value: the skipped sample must fall inside. */
    @Test fun aBadSampleIsAskedForAgain() = assertEquals(now - 701, fetchAfter(now - 500, now - 700, now))

    /** Samples are told apart by the millisecond: asking from the next one loses none and repeats none. */
    @Test fun theQueryStartsAtTheMillisecondAfterTheNewest() = assertEquals(1001L, queryStart(1000).time)

    @Test fun withNothingStoredItStartsAtTheBeginning() = assertEquals(0L, queryStart(null).time)

    @Test fun anOldBadSampleIsGivenUp() =
        assertEquals(now - 500, fetchAfter(now - 500, now - RETRY_WINDOW_MS - 86_400_000, now))

    @Test fun aBadSampleNewerThanTheNewestChangesNothing() = assertEquals(now - 700, fetchAfter(now - 700, now - 500, now))

    @Test fun refetchedSamplesAreNotDuplicated() {
        val merged = mergeMeasures(listOf(sample(500), sample(200)), listOf(sample(500), sample(300)))
        assertEquals(listOf(300L), merged.fresh.map { it.analysisDate })
        assertEquals(listOf(500L, 300L, 200L), merged.all.map { it.analysisDate })
    }

    @Test fun theLatestStaysTheNewest() =
        assertEquals(500L, mergeMeasures(listOf(sample(500)), listOf(sample(300))).all.first().analysisDate)
}
