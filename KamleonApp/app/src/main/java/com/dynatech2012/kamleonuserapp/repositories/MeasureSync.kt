package com.dynatech2012.kamleonuserapp.repositories

import com.dynatech2012.kamleonuserapp.database.MeasureData

/** What a fetch brought, and the oldest sample in it that could not be read, if any. */
data class FetchedMeasures(val measures: List<MeasureData>, val oldestSkipped: Long?)

/** Where the date of the oldest sample still to be read again is kept between launches. */
interface RetryMark {
    var retryFrom: Long?
}

/** After a month a sample that still cannot be read is given up, so every load does not fetch it again. */
internal const val RETRY_WINDOW_MS = 30L * 24 * 3600 * 1000

/**
 * The date to fetch samples after: the newest stored one, or earlier when a sample could not be read.
 * The query asks for what is after this plus one millisecond, hence the two taken off [retryFrom].
 */
internal fun fetchAfter(newestStored: Long, retryFrom: Long?, now: Long): Long =
    if (retryFrom == null || now - retryFrom > RETRY_WINDOW_MS) newestStored
    else minOf(newestStored, retryFrom - 2).coerceAtLeast(0)

/** [all] from the newest to the oldest; [fresh], the ones that were not stored yet. */
data class MergedMeasures(val all: List<MeasureData>, val fresh: List<MeasureData>)

/** Samples are told apart by their date: the ids are the database's own. */
internal fun mergeMeasures(stored: List<MeasureData>, fetched: List<MeasureData>): MergedMeasures {
    val known = stored.mapTo(HashSet()) { it.analysisDate }
    val fresh = fetched.filterNot { it.analysisDate in known }
    return MergedMeasures((stored + fresh).sortedByDescending { it.analysisDate }, fresh)
}
