package com.example.inspectionlab4

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [InspectionRecord::class, RouteRecord::class],
    version = 3,
    exportSchema = true,
)
abstract class InspectionDatabase : RoomDatabase() {
    abstract fun recordDao(): InspectionRecordDao
    abstract fun routeDao(): RouteRecordDao

    companion object {
        private var instance: InspectionDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN condition TEXT NOT NULL DEFAULT '正常'")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN photoPathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN latitude REAL")
                db.execSQL("ALTER TABLE inspection_records ADD COLUMN longitude REAL")
                db.execSQL("""CREATE TABLE IF NOT EXISTS route_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    inspectorName TEXT NOT NULL,
                    startedAt INTEGER NOT NULL,
                    endedAt INTEGER NOT NULL,
                    pointCount INTEGER NOT NULL,
                    distanceMeters REAL NOT NULL,
                    pointsJson TEXT NOT NULL
                )""")
            }
        }

        /*
         * v2 已在安装包中发布过，但后续字段没有同步增加版本号。这里根据旧库实际
         * 列重建为当前表结构，并把同名列迁入；缺失列使用 Entity 中声明的默认值。
         * 这样既修复 v2 的校验失败，也保留已有巡检记录和轨迹。
         */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildInspectionRecords(db)
                rebuildRouteRecords(db)
            }
        }

        @Synchronized
        fun get(context: Context): InspectionDatabase =
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                InspectionDatabase::class.java,
                "inspection.db",
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
    }
}

private data class MigrationColumn(
    val name: String,
    val fallbackSql: String? = null,
)

private fun rebuildInspectionRecords(db: SupportSQLiteDatabase) {
    val temporaryTable = "inspection_records_v3"
    db.execSQL("DROP TABLE IF EXISTS `$temporaryTable`")
    db.execSQL("""CREATE TABLE IF NOT EXISTS `$temporaryTable` (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        taskId TEXT NOT NULL,
        deviceName TEXT NOT NULL,
        location TEXT NOT NULL,
        inspectorName TEXT NOT NULL,
        recordedAt INTEGER NOT NULL,
        note TEXT NOT NULL DEFAULT '',
        condition TEXT NOT NULL DEFAULT '正常',
        photoPathsJson TEXT NOT NULL DEFAULT '[]',
        latitude REAL,
        longitude REAL
    )""")

    rebuildTable(
        db = db,
        sourceTable = "inspection_records",
        temporaryTable = temporaryTable,
        columns = listOf(
            MigrationColumn("id"),
            MigrationColumn("taskId", "''"),
            MigrationColumn("deviceName", "''"),
            MigrationColumn("location", "''"),
            MigrationColumn("inspectorName", "''"),
            MigrationColumn("recordedAt", "0"),
            MigrationColumn("note", "''"),
            MigrationColumn("condition", "'正常'"),
            MigrationColumn("photoPathsJson", "'[]'"),
            MigrationColumn("latitude", "NULL"),
            MigrationColumn("longitude", "NULL"),
        ),
    )
}

private fun rebuildRouteRecords(db: SupportSQLiteDatabase) {
    val temporaryTable = "route_records_v3"
    db.execSQL("DROP TABLE IF EXISTS `$temporaryTable`")
    db.execSQL("""CREATE TABLE IF NOT EXISTS `$temporaryTable` (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        inspectorName TEXT NOT NULL,
        startedAt INTEGER NOT NULL,
        endedAt INTEGER NOT NULL,
        pointCount INTEGER NOT NULL,
        distanceMeters REAL NOT NULL,
        pointsJson TEXT NOT NULL
    )""")

    rebuildTable(
        db = db,
        sourceTable = "route_records",
        temporaryTable = temporaryTable,
        columns = listOf(
            MigrationColumn("id"),
            MigrationColumn("inspectorName", "''"),
            MigrationColumn("startedAt", "0"),
            MigrationColumn("endedAt", "0"),
            MigrationColumn("pointCount", "0"),
            MigrationColumn("distanceMeters", "0.0"),
            MigrationColumn("pointsJson", "'[]'"),
        ),
    )
}

private fun rebuildTable(
    db: SupportSQLiteDatabase,
    sourceTable: String,
    temporaryTable: String,
    columns: List<MigrationColumn>,
) {
    val existingColumns = db.tableColumns(sourceTable)
    if (existingColumns.isNotEmpty()) {
        val targetColumns = mutableListOf<String>()
        val sourceExpressions = mutableListOf<String>()

        columns.forEach { column ->
            val expression = when {
                column.name in existingColumns && column.fallbackSql != null ->
                    "COALESCE(`${column.name}`, ${column.fallbackSql})"

                column.name in existingColumns -> "`${column.name}`"
                column.fallbackSql != null -> column.fallbackSql
                else -> null
            }

            if (expression != null) {
                targetColumns += "`${column.name}`"
                sourceExpressions += expression
            }
        }

        if (targetColumns.isNotEmpty()) {
            db.execSQL(
                "INSERT INTO `$temporaryTable` (${targetColumns.joinToString()}) " +
                    "SELECT ${sourceExpressions.joinToString()} FROM `$sourceTable`"
            )
        }
    }

    db.execSQL("DROP TABLE IF EXISTS `$sourceTable`")
    db.execSQL("ALTER TABLE `$temporaryTable` RENAME TO `$sourceTable`")
}

private fun SupportSQLiteDatabase.tableColumns(tableName: String): Set<String> =
    query("PRAGMA table_info(`$tableName`)").use { cursor ->
        buildSet {
            val nameColumn = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                add(cursor.getString(nameColumn))
            }
        }
    }
