package com.cibi.task.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cibi.task.RoutineApplication
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class TaskSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as RoutineApplication
        if (applicationContext.getSharedPreferences("routine-lock", Context.MODE_PRIVATE).getBoolean("deleting-data", false)) {
            return Result.failure()
        }
        val client = app.supabase ?: return Result.failure()
        val status =
            withTimeoutOrNull(20_000) {
                client.auth.sessionStatus.first { it !is SessionStatus.Initializing }
            } ?: return Result.retry()
        val ownerId =
            when (status) {
                is SessionStatus.Authenticated -> status.session.user?.id ?: client.auth.currentUserOrNull()?.id
                is SessionStatus.RefreshFailure -> return Result.retry()
                is SessionStatus.NotAuthenticated -> return Result.failure()
                SessionStatus.Initializing -> return Result.retry()
            } ?: return Result.retry()
        return try {
            if (applicationContext.getSharedPreferences("routine-lock", Context.MODE_PRIVATE).getBoolean("deleting-data", false)) {
                return Result.failure()
            }
            app.tasks.sync(ownerId)
            app.habits.sync(ownerId)
            app.weeklyReviews.sync(ownerId)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
