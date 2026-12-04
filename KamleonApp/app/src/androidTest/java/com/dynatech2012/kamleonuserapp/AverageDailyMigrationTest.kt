package com.dynatech2012.kamleonuserapp

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.dynatech2012.kamleonuserapp.database.AVERAGE_DAILY_MIGRATION_2_3
import com.dynatech2012.kamleonuserapp.database.AverageDailyMeasureDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** A phone that already has daily averages keeps every one of them, under its new id. */
class AverageDailyMigrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "average-daily-migration-test"

    @After fun delete() {
        context.deleteDatabase(name)
    }

    /** Version 2 as app/schemas/…AverageDailyMeasureDatabase/2.json describes it. */
    private fun createVersion2() {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE `AverageDailyMeasureData` (`id` TEXT NOT NULL, `hydration` REAL NOT NULL, " +
                    "`colorChart` REAL NOT NULL, `maxScore` INTEGER NOT NULL, `minScore` INTEGER NOT NULL, " +
                    "`num` INTEGER NOT NULL, `usg` REAL NOT NULL, `volume` REAL NOT NULL, `year` INTEGER NOT NULL, " +
                    "`month` INTEGER NOT NULL, `day` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, " +
                    "`msCond` REAL NOT NULL, `isPrecise` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES(42, '5d8d34a792a4127584e6d0912d56f702')")
            listOf(Triple("2026111", 1, 11), Triple("2026112", 11, 2)).forEach { (id, month, day) ->
                db.execSQL("INSERT INTO AverageDailyMeasureData VALUES('$id',70,1,80,60,2,1.01,200,2026,$month,$day,1,10,1)")
            }
            db.version = 2
        }
    }

    @Test fun theMigrationKeepsEveryRowWithItsNewId() = runBlocking {
        createVersion2()
        val room = Room.databaseBuilder(context, AverageDailyMeasureDatabase::class.java, name)
            .addMigrations(AVERAGE_DAILY_MIGRATION_2_3)
            .build()
        try {
            val ids = room.averageDailyMeasureDao().getAllAverageDailyMeasures().map { it.id }.sorted()
            assertEquals(listOf("20260111", "20261102"), ids)
        } finally {
            room.close()
        }
    }
}
