package com.dynatech2012.kamleonuserapp.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.Locale

/** Month or day as the Realtime Database names them: two Latin digits, whatever the phone's language. */
internal fun twoDigits(value: Int): String = String.format(Locale.ROOT, "%02d", value)

/** `yyyyMMdd`. Without the zeros the 11th of January and the 1st of November were the same average. */
internal fun dailyAverageId(year: Int, month: Int, day: Int): String =
    String.format(Locale.ROOT, "%04d%02d%02d", year, month, day)

/** Rewrites the ids of the stored daily averages as [dailyAverageId] makes them. */
val AVERAGE_DAILY_MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE AverageDailyMeasureData SET id = printf('%04d%02d%02d', year, month, day)")
    }
}
