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

    /** The periods the server has no average for: not asked for again until a new sample changes them. */
    fun absentDays(): Set<LocalDate>
    fun markAbsentDays(added: Set<LocalDate>)
    fun forgetAbsentDays(done: Set<LocalDate>)
    fun absentMonths(): Set<YearMonth>
    fun markAbsentMonths(added: Set<YearMonth>)
    fun forgetAbsentMonths(done: Set<YearMonth>)
}

/**
 * What to ask for now, the newest first: the [pending] periods, and those with samples ([measured]) but
 * no [stored] average, which recovers averages lost before, unless known to be [absent].
 */
internal fun <T : Comparable<in T>> periodsToFetch(
    pending: Set<T>,
    measured: Set<T>,
    stored: Set<T>,
    absent: Set<T> = emptySet()
): List<T> = (pending + (measured - stored - absent)).sortedWith { a, b -> b.compareTo(a) }

/**
 * Of the periods the server had no average for, the ones to stop asking about: all but those a new
 * sample is [pending] on and are recent enough ([recentFrom] or later) for the server to be computing.
 */
internal fun <T : Comparable<in T>> givenUp(missing: Set<T>, pending: Set<T>, recentFrom: T): Set<T> =
    missing.filterNot { it in pending && it >= recentFrom }.toSet()

/** How long the server is assumed to take to recompute an average after a sample arrives. */
private const val AVERAGE_SETTLE_MS = 10 * 60 * 1000L

/** Whether an average read [now] already counts the period's [newestSample]. */
internal fun isSettled(newestSample: Long, now: Long): Boolean = now - newestSample >= AVERAGE_SETTLE_MS

internal fun encodePeriods(periods: Set<Any>): String = periods.joinToString(",")

/** A period that cannot be read is dropped; the samples will point at it again. */
internal fun <T : Any> decodePeriods(text: String?, parse: (CharSequence) -> T): Set<T> =
    text.orEmpty().split(',').mapNotNull { runCatching { parse(it) }.getOrNull() }.toSet()
