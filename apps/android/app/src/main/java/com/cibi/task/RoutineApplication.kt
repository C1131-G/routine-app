package com.cibi.task

import android.app.Application
import androidx.room.Room
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.MIGRATION_1_2
import com.cibi.task.data.MIGRATION_2_3
import com.cibi.task.data.MIGRATION_3_4
import com.cibi.task.data.ReadingRepository
import com.cibi.task.data.RoutineDatabase
import com.cibi.task.data.TaskRepository
import com.cibi.task.data.clearAllData
import com.cibi.task.data.exportJson
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

class RoutineApplication : Application() {
    val supabase: SupabaseClient? by lazy {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_KEY.isBlank()) {
            null
        } else {
            createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
                install(Auth)
                install(Postgrest)
            }
        }
    }

    private val database by lazy {
        Room
            .databaseBuilder(this, RoutineDatabase::class.java, "routine.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }

    val tasks: TaskRepository by lazy {
        TaskRepository(this, database.tasks(), database.reviews(), requireNotNull(supabase))
    }

    val habits: HabitRepository by lazy {
        HabitRepository(database.habits(), database.habitCheckins(), requireNotNull(supabase), tasks::scheduleSync)
    }

    val reading: ReadingRepository by lazy {
        ReadingRepository(
            database.books(),
            database.readingEntries(),
            database.weeklyReviews(),
            requireNotNull(supabase),
            tasks::scheduleSync,
        )
    }

    suspend fun exportJson(ownerId: String) = database.exportJson(ownerId)

    suspend fun clearAllData() = database.clearAllData()
}
