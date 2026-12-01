package com.cibi.task.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class, DailyReview::class, HabitEntity::class, HabitCheckin::class,
        WeeklyReview::class,
    ],
    version = 10,
    exportSchema = true,
)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao

    abstract fun reviews(): ReviewDao

    abstract fun habits(): HabitDao

    abstract fun habitCheckins(): HabitCheckinDao

    abstract fun weeklyReviews(): WeeklyReviewDao
}

val MIGRATION_9_10 =
    object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE habits ADD COLUMN intervalDays INTEGER")
        }
    }

val MIGRATION_8_9 =
    object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE habits ADD COLUMN sortOrder INTEGER")
        }
    }

val MIGRATION_7_8 =
    object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN sortOrder INTEGER")
        }
    }

val MIGRATION_6_7 =
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN steps TEXT")
        }
    }

val MIGRATION_5_6 =
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN category TEXT")
        }
    }

val MIGRATION_4_5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS reading_entries")
            db.execSQL("DROP TABLE IF EXISTS books")
        }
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

val MIGRATION_3_4 =
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS books (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "title TEXT NOT NULL, author TEXT NOT NULL, totalPages INTEGER, status TEXT NOT NULL, " +
                    "updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS reading_entries (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "bookId TEXT NOT NULL, entryDate TEXT NOT NULL, pagesRead INTEGER NOT NULL, learned TEXT NOT NULL, " +
                    "updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS weekly_reviews (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                    "weekStart TEXT NOT NULL, worked TEXT NOT NULL, adjust TEXT NOT NULL, updatedAt TEXT NOT NULL, " +
                    "pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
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
