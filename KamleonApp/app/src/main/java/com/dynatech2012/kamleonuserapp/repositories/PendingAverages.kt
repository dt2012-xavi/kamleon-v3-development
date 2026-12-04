package com.dynatech2012.kamleonuserapp.repositories

import java.time.LocalDate
import java.time.YearMonth

/**
 * The days and months whose average still has to be fetched: a new sample changed it and the answer
 * has not arrived yet. Kept between launches, so a failed request is not forgotten.
 */
interface PendingAverages {
    fun days(): Set<LocalDate>
    fun addDays(added: Set<LocalDate>)
    fun removeDays(done: Set<LocalDate>)
    fun months(): Set<YearMonth>
    fun addMonths(added: Set<YearMonth>)
    fun removeMonths(done: Set<YearMonth>)
}

private const val MAX_PERIODS_PER_LOAD = 90

/**
 * What to ask for now: the [pending] periods and those with samples ([measured]) but no [stored]
 * average, which recovers averages lost before. The newest first, [limit] at most.
 */
internal fun <T : Comparable<in T>> periodsToFetch(
    pending: Set<T>,
    measured: Set<T>,
    stored: Set<T>,
    limit: Int = MAX_PERIODS_PER_LOAD
): List<T> = (pending + (measured - stored)).sortedWith { a, b -> b.compareTo(a) }.take(limit)

internal fun encodePeriods(periods: Set<Any>): String = periods.joinToString(",")

/** A period that cannot be read is dropped; the samples will point at it again. */
internal fun <T : Any> decodePeriods(text: String?, parse: (CharSequence) -> T): Set<T> =
    text.orEmpty().split(',').mapNotNull { runCatching { parse(it) }.getOrNull() }.toSet()
