package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.repositories.PendingAverages
import com.dynatech2012.kamleonuserapp.repositories.decodePeriods
import com.dynatech2012.kamleonuserapp.repositories.encodePeriods
import com.dynatech2012.kamleonuserapp.repositories.periodsToFetch
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class FakePendingAverages : PendingAverages {
    private val days = mutableSetOf<LocalDate>()
    private val months = mutableSetOf<YearMonth>()
    override fun days(): Set<LocalDate> = days.toSet()
    override fun addDays(added: Set<LocalDate>) { days += added }
    override fun removeDays(done: Set<LocalDate>) { days -= done }
    override fun months(): Set<YearMonth> = months.toSet()
    override fun addMonths(added: Set<YearMonth>) { months += added }
    override fun removeMonths(done: Set<YearMonth>) { months -= done }
}

class PendingAveragesTest {
    private val monday: LocalDate = LocalDate.of(2026, 11, 30)
    private val tuesday: LocalDate = LocalDate.of(2026, 12, 1)

    @Test fun aDayWhoseAverageFailedIsAskedAgainAfterARestart() {
        val store = FakePendingAverages().apply { addDays(setOf(monday)) }
        // The next launch: nothing new, and an old average of that day is already stored.
        assertEquals(listOf(monday), periodsToFetch(store.days(), setOf(monday), setOf(monday)))
    }

    @Test fun daysWithSamplesAndNoAverageAreRecovered() =
        assertEquals(listOf(tuesday), periodsToFetch(emptySet(), setOf(monday, tuesday), setOf(monday)))

    @Test fun aNewSampleRefreshesAnExistingAverage() =
        assertEquals(listOf(tuesday), periodsToFetch(setOf(tuesday), setOf(tuesday), setOf(tuesday)))

    @Test fun atMostNinetyPeriodsPerLoadNewestFirst() {
        val days = (0L until 200L).map { monday.minusDays(it) }.toSet()
        val asked = periodsToFetch(emptySet(), days, emptySet())
        assertEquals(90, asked.size)
        assertEquals(monday, asked.first())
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
