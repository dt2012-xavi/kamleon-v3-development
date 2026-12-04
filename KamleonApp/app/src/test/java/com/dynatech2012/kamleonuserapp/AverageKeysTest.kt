package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.database.dailyAverageId
import com.dynatech2012.kamleonuserapp.database.twoDigits
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AverageKeysTest {
    @Test fun theEleventhOfJanuaryIsNotTheFirstOfNovember() {
        assertNotEquals(dailyAverageId(2026, 1, 11), dailyAverageId(2026, 11, 1))
        assertEquals("20260111", dailyAverageId(2026, 1, 11))
    }

    @Test fun pathsUseLatinDigitsInAnyLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("03", twoDigits(3))
            assertEquals("20260102", dailyAverageId(2026, 1, 2))
        } finally {
            Locale.setDefault(before)
        }
    }
}
