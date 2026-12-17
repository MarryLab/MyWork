package com.example.inspectionlab4

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InspectionDatabaseMigrationTest {
    @Test
    fun migration2To3PreservesLegacyRecordsAndAddsCurrentColumns() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val filename = "inspection-migration-${System.nanoTime()}.db"
        context.deleteDatabase(filename)

        context.openOrCreateDatabase(filename, Context.MODE_PRIVATE, null).use { legacy ->
            legacy.execSQL(
                """CREATE TABLE inspection_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    taskId TEXT NOT NULL,
                    deviceName TEXT NOT NULL,
                    location TEXT NOT NULL,
                    inspectorName TEXT NOT NULL,
                    recordedAt INTEGER NOT NULL
                )"""
            )
            legacy.execSQL(
                """CREATE TABLE route_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    inspectorName TEXT NOT NULL,
                    startedAt INTEGER NOT NULL,
                    endedAt INTEGER NOT NULL,
                    pointCount INTEGER NOT NULL,
                    distanceMeters REAL NOT NULL
                )"""
            )
            legacy.execSQL(
                """INSERT INTO inspection_records
                    (taskId, deviceName, location, inspectorName, recordedAt)
                    VALUES ('A203-DEMO', '投影仪', 'A203', 'Chen', 100)"""
            )
            legacy.execSQL(
                """INSERT INTO route_records
                    (inspectorName, startedAt, endedAt, pointCount, distanceMeters)
                    VALUES ('Chen', 200, 300, 1, 0.0)"""
            )
            legacy.version = 2
        }

        val database = Room.databaseBuilder(
            context,
            InspectionDatabase::class.java,
            filename,
        ).addMigrations(InspectionDatabase.MIGRATION_2_3).build()

        try {
            val inspection = database.recordDao().observeAll().first().single()
            assertEquals("A203-DEMO", inspection.taskId)
            assertEquals("Chen", inspection.inspectorName)
            assertEquals("", inspection.note)
            assertEquals("正常", inspection.condition)
            assertEquals("[]", inspection.photoPathsJson)

            val route = database.routeDao().observeAll().first().single()
            assertEquals("Chen", route.inspectorName)
            assertEquals(1, route.pointCount)
            assertEquals("[]", route.pointsJson)
        } finally {
            database.close()
            context.deleteDatabase(filename)
        }
    }
}
