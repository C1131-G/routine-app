package com.cibi.task.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.cibi.task.MainActivity
import com.cibi.task.RoutineApplication
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When the daily review opens. Stored on this phone only: it is a personal rhythm,
 * not data to sync. Default: 21:00.
 */
data class ReviewSchedule(
    val dailyOn: Boolean = true,
    val dailyTime: LocalTime = LocalTime.of(21, 0),
) {
    /** The daily review opens at its time; an earlier day is always open. */
    fun dailyOpen(
        day: LocalDate,
        now: LocalDateTime,
    ): Boolean = day < now.toLocalDate() || (day == now.toLocalDate() && !now.toLocalTime().isBefore(dailyTime))

    fun nextDaily(now: LocalDateTime): LocalDateTime {
        val today = now.toLocalDate().atTime(dailyTime)
        return if (now.isBefore(today)) today else today.plusDays(1)
    }

    companion object {
        private const val PREFS = "routine-reviews"

        fun load(context: Context): ReviewSchedule {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val defaults = ReviewSchedule()
            return ReviewSchedule(
                dailyOn = prefs.getBoolean("daily-on", defaults.dailyOn),
                dailyTime = LocalTime.ofSecondOfDay(prefs.getInt("daily-time", defaults.dailyTime.toSecondOfDay()).toLong()),
            )
        }

        fun save(
            context: Context,
            schedule: ReviewSchedule,
        ) {
            context
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("daily-on", schedule.dailyOn)
                .putInt("daily-time", schedule.dailyTime.toSecondOfDay())
                .apply()
            ReviewReminders.schedule(context)
        }
    }
}

object ReviewReminders {
    private const val CHANNEL = "reviews"
    private const val KIND = "kind"
    private const val DAILY = "daily"

    /** (Re)plans the daily reminder from the saved schedule. Safe to call on every app start. */
    fun schedule(context: Context) {
        val schedule = ReviewSchedule.load(context)
        val now = LocalDateTime.now()
        plan(context, DAILY, schedule.dailyOn, schedule.nextDaily(now), now)
        // The weekly review is gone; drop any reminder an older version left queued.
        WorkManager.getInstance(context).cancelUniqueWork("review-reminder-weekly")
    }

    private fun plan(
        context: Context,
        kind: String,
        enabled: Boolean,
        at: LocalDateTime,
        now: LocalDateTime,
    ) {
        val work = WorkManager.getInstance(context)
        val name = "review-reminder-$kind"
        if (!enabled) {
            work.cancelUniqueWork(name)
            return
        }
        val request =
            OneTimeWorkRequestBuilder<ReviewReminderWorker>()
                .setInitialDelay(Duration.between(now, at))
                .setInputData(workDataOf(KIND to kind))
                .build()
        work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    internal suspend fun remind(
        context: Context,
        kind: String,
    ) {
        val app = context.applicationContext as RoutineApplication
        val ownerId = context.getSharedPreferences("routine-lock", Context.MODE_PRIVATE).getString("owner-id", null)
        if (ownerId != null && app.supabase != null) {
            val today = LocalDate.now()
            // Only speak up when there is something to review; otherwise stay silent.
            when (kind) {
                DAILY ->
                    if (app.tasks.needsDailyReview(ownerId, today.toString())) {
                        notify(context, 1, "Time to review your day", "See what got done and plan tomorrow.")
                    }
                else -> Unit
            }
        }
        schedule(context)
    }

    // The permission is checked at the top; lint can't follow that early return.
    @SuppressLint("MissingPermission")
    private fun notify(
        context: Context,
        id: Int,
        title: String,
        text: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        context
            .getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Review reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open =
            PendingIntent.getActivity(
                context,
                id,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}

class ReviewReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ReviewReminders.remind(applicationContext, inputData.getString("kind").orEmpty())
        return Result.success()
    }
}
