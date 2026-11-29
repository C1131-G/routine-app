package com.cibi.task.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TaskEntity::class, DailyReview::class], version = 2, exportSchema = true)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    abstract fun reviews(): ReviewDao
}

val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN plannedDate TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN dueTime TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN frequency TEXT NOT NULL DEFAULT 'once'")
            db.execSQL("ALTER TABLE tasks ADD COLUMN seriesId TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN incompleteReason TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN reviewNote TEXT")
            db.execSQL("UPDATE tasks SET plannedDate = date('now', 'localtime') WHERE plannedDate IS NULL")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS daily_reviews (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "reviewDate TEXT NOT NULL, note TEXT NOT NULL, updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, lastSyncedAt TEXT)",
            )
        }
    }
