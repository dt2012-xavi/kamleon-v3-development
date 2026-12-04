package com.dynatech2012.kamleonuserapp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dynatech2012.kamleonuserapp.repositories.PrefsPendingAverages
import com.dynatech2012.kamleonuserapp.utils.SharedPrefUtil
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogoutPreferencesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** The dates of one user's samples must not stay on the phone for the next one. */
    @Test fun loggingOutForgetsEveryPeriodOfTheUser() {
        val averages = PrefsPendingAverages(context)
        val day = LocalDate.of(2026, 12, 2)
        val month = YearMonth.from(day)
        averages.addDays(setOf(day))
        averages.addMonths(setOf(month))
        averages.markAbsentDays(setOf(day))
        averages.markAbsentMonths(setOf(month))
        averages.markDaysSeen(setOf(day), 1)
        averages.markMonthsSeen(setOf(month), 1)

        SharedPrefUtil(context).removeUser()

        assertTrue(averages.days().isEmpty() && averages.months().isEmpty())
        assertTrue(averages.absentDays().isEmpty() && averages.absentMonths().isEmpty())
        assertTrue(averages.daysSeen().isEmpty() && averages.monthsSeen().isEmpty())
    }
}
