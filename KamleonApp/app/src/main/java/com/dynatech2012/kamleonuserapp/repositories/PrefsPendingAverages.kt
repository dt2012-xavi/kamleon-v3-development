package com.dynatech2012.kamleonuserapp.repositories

import android.content.Context
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.utils.SharedPrefUtil
import java.time.LocalDate
import java.time.YearMonth

/** [PendingAverages] in the user's preferences, which the logout clears. */
class PrefsPendingAverages(private val context: Context) : PendingAverages {
    override fun days(): Set<LocalDate> = decodePeriods(read(PREF_PENDING_AVERAGE_DAYS), LocalDate::parse)
    override fun addDays(added: Set<LocalDate>) = write(PREF_PENDING_AVERAGE_DAYS, days() + added)
    override fun removeDays(done: Set<LocalDate>) = write(PREF_PENDING_AVERAGE_DAYS, days() - done)
    override fun months(): Set<YearMonth> = decodePeriods(read(PREF_PENDING_AVERAGE_MONTHS), YearMonth::parse)
    override fun addMonths(added: Set<YearMonth>) = write(PREF_PENDING_AVERAGE_MONTHS, months() + added)
    override fun removeMonths(done: Set<YearMonth>) = write(PREF_PENDING_AVERAGE_MONTHS, months() - done)

    private fun read(key: String) = SharedPrefUtil(context).getString(key, null)
    private fun write(key: String, periods: Set<Any>) = SharedPrefUtil(context).saveString(key, encodePeriods(periods))
}
