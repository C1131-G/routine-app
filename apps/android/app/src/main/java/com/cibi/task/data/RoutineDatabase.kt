package com.cibi.task.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [TaskEntity::class, DailyReview::class, HabitEntity::class, HabitCheckin::class], version = 3, exportSchema = true)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    abstract fun reviews(): ReviewDao

    abstract fun habits(): HabitDao

    abstract fun habitCheckins(): HabitCheckinDao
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

val MIGRATION_2_3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS habits (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "title TEXT NOT NULL, kind TEXT NOT NULL, cue TEXT NOT NULL, daysMask INTEGER NOT NULL, " +
                    "startDate TEXT NOT NULL, archivedAt TEXT, updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, " +
                    "conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS habit_checkins (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "habitId TEXT NOT NULL, checkinDate TEXT NOT NULL, succeeded INTEGER NOT NULL, note TEXT NOT NULL, " +
                    "updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
            )
        }
    }
