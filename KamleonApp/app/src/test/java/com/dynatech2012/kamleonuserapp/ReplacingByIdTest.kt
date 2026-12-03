package com.dynatech2012.kamleonuserapp

import com.dynatech2012.kamleonuserapp.utils.replacingById
import org.junit.Assert.assertEquals
import org.junit.Test

class ReplacingByIdTest {

    private data class Row(val id: String, val value: Int)

    @Test
    fun freshRowsReplaceTheStoredOnesAndNewOnesGoLast() {
        val merged = replacingById(
            stored = listOf(Row("a", 1), Row("b", 2)),
            fresh = listOf(Row("c", 3), Row("a", 10)),
            id = Row::id,
        )
        assertEquals(listOf(Row("a", 10), Row("b", 2), Row("c", 3)), merged)
    }
}
