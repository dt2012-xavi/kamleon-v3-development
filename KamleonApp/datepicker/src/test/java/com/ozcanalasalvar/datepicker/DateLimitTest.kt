package com.ozcanalasalvar.datepicker

import com.ozcanalasalvar.datepicker.model.Date
import com.ozcanalasalvar.datepicker.utils.isAfterDay
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/** The limit of the date wheel (the minimum age) is a calendar day. Months are 0-based. */
class DateLimitTest {
    private fun date(year: Int, month: Int, day: Int, hour: Int = 12) =
        Date(GregorianCalendar(year, month, day, hour, 0).timeInMillis)

    private val limit = date(2012, Calendar.DECEMBER, 2)

    @Test
    fun theNextDayIsPastTheLimit() = assertTrue(date(2012, Calendar.DECEMBER, 3).isAfterDay(limit))

    @Test
    fun aLaterYearIsPastTheLimit() = assertTrue(date(2013, Calendar.JANUARY, 1).isAfterDay(limit))

    @Test
    fun theLimitItselfIsAllowedAtAnyTime() = assertFalse(date(2012, Calendar.DECEMBER, 2, hour = 23).isAfterDay(limit))

    @Test
    fun earlierDaysAreAllowed() {
        assertFalse(date(2012, Calendar.NOVEMBER, 30).isAfterDay(limit))
        assertFalse(date(2011, Calendar.DECEMBER, 31).isAfterDay(limit))
    }
}
