package com.dynatech2012.kamleonuserapp.repositories

import android.content.Context
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_ABSENT_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_ABSENT_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_SEEN_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_SEEN_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.utils.SharedPrefUtil
import java.time.LocalDate
import java.time.YearMonth

/** [PendingAverages] in the user's preferences, which the logout clears. */
class PrefsPendingAverages(private val context: Context) : PendingAverages {
    override fun days(): Set<LocalDate> = decodePeriods(read(PREF_PENDING_AVERAGE_DAYS), LocalDate::parse)
    override fun addDays(added: Set<LocalDate>) = write(PREF_PENDING_AVERAGE_DAYS, days() + added)
    override fun removeDays(done: Set<LocalDate>) {
        write(PREF_PENDING_AVERAGE_DAYS, days() - done)
        writeSeen(PREF_SEEN_AVERAGE_DAYS, daysSeen() - done)
    }
    override fun months(): Set<YearMonth> = decodePeriods(read(PREF_PENDING_AVERAGE_MONTHS), YearMonth::parse)
    override fun addMonths(added: Set<YearMonth>) = write(PREF_PENDING_AVERAGE_MONTHS, months() + added)
    override fun removeMonths(done: Set<YearMonth>) {
        write(PREF_PENDING_AVERAGE_MONTHS, months() - done)
        writeSeen(PREF_SEEN_AVERAGE_MONTHS, monthsSeen() - done)
    }

    override fun daysSeen(): Map<LocalDate, Long> = decodeSeen(read(PREF_SEEN_AVERAGE_DAYS), LocalDate::parse)
    override fun markDaysSeen(days: Set<LocalDate>, at: Long) =
        writeSeen(PREF_SEEN_AVERAGE_DAYS, daysSeen() + days.associateWith { at })
    override fun monthsSeen(): Map<YearMonth, Long> = decodeSeen(read(PREF_SEEN_AVERAGE_MONTHS), YearMonth::parse)
    override fun markMonthsSeen(months: Set<YearMonth>, at: Long) =
        writeSeen(PREF_SEEN_AVERAGE_MONTHS, monthsSeen() + months.associateWith { at })
    override fun absentDays(): Set<LocalDate> = decodePeriods(read(PREF_ABSENT_AVERAGE_DAYS), LocalDate::parse)
    override fun markAbsentDays(added: Set<LocalDate>) = write(PREF_ABSENT_AVERAGE_DAYS, absentDays() + added)
    override fun forgetAbsentDays(done: Set<LocalDate>) = write(PREF_ABSENT_AVERAGE_DAYS, absentDays() - done)
    override fun absentMonths(): Set<YearMonth> = decodePeriods(read(PREF_ABSENT_AVERAGE_MONTHS), YearMonth::parse)
    override fun markAbsentMonths(added: Set<YearMonth>) = write(PREF_ABSENT_AVERAGE_MONTHS, absentMonths() + added)
    override fun forgetAbsentMonths(done: Set<YearMonth>) = write(PREF_ABSENT_AVERAGE_MONTHS, absentMonths() - done)

    private fun read(key: String) = SharedPrefUtil(context).getString(key, null)
    private fun write(key: String, periods: Set<Any>) = SharedPrefUtil(context).saveString(key, encodePeriods(periods))
    private fun writeSeen(key: String, seen: Map<out Any, Long>) = SharedPrefUtil(context).saveString(key, encodeSeen(seen))
}
