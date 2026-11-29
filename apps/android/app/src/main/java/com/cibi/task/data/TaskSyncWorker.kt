package com.cibi.task.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cibi.task.RoutineApplication
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException

class TaskSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as RoutineApplication
        val client = app.supabase ?: return Result.failure()
        val ownerId = client.auth.currentUserOrNull()?.id ?: return Result.failure()
        return try {
            app.tasks.sync(ownerId)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
