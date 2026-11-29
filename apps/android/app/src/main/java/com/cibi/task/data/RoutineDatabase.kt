package com.cibi.task.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [TaskEntity::class], version = 1, exportSchema = true)
abstract class RoutineDatabase : RoomDatabase() {
    abstract fun tasks(): TaskDao
}
