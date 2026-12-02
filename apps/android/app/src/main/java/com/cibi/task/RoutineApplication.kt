package com.cibi.task

import android.app.Application
import androidx.room.Room
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.MIGRATION_1_2
import com.cibi.task.data.MIGRATION_2_3
import com.cibi.task.data.MIGRATION_3_4
import com.cibi.task.data.MIGRATION_4_5
import com.cibi.task.data.MIGRATION_5_6
import com.cibi.task.data.MIGRATION_6_7
import com.cibi.task.data.MIGRATION_7_8
import com.cibi.task.data.MIGRATION_8_9
import com.cibi.task.data.MIGRATION_9_10
import com.cibi.task.data.RoutineDatabase
import com.cibi.task.data.TaskRepository
import com.cibi.task.data.WeeklyReviewRepository
import com.cibi.task.data.clearAllData
import com.cibi.task.data.exportJson
import com.cibi.task.data.importJson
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
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
            ).build()
    }

    val tasks: TaskRepository by lazy {
        TaskRepository(this, database.tasks(), database.reviews(), requireNotNull(supabase))
    }

    val habits: HabitRepository by lazy {
        HabitRepository(database.habits(), database.habitCheckins(), requireNotNull(supabase), tasks::scheduleSync)
    }

    val weeklyReviews: WeeklyReviewRepository by lazy {
        WeeklyReviewRepository(
            database.weeklyReviews(),
            requireNotNull(supabase),
            tasks::scheduleSync,
        )
    }

    suspend fun exportJson(ownerId: String) = database.exportJson(ownerId)

    suspend fun importJson(
        ownerId: String,
        text: String,
    ) = database.importJson(ownerId, text)

    suspend fun clearAllData() = database.clearAllData()
}
