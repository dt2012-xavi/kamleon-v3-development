package com.dynatech2012.kamleonuserapp.utils

/** [stored] with each row that [fresh] brings again replaced in place, and the new rows at the end. */
fun <T> replacingById(stored: List<T>, fresh: List<T>, id: (T) -> String): ArrayList<T> {
    val rows = LinkedHashMap<String, T>()
    stored.forEach { rows[id(it)] = it }
    fresh.forEach { rows[id(it)] = it }
    return ArrayList(rows.values)
}
