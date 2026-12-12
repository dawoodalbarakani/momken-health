package com.momken.health.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.OffsetDateTime
import java.time.Duration
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private fun name(id: String) = "momken-health-reminder-$id"
    fun schedule(context: Context, id: String, title: String, dueAt: String) {
        val due = runCatching { OffsetDateTime.parse(dueAt).toInstant() }.getOrNull() ?: return
        val delay = Duration.between(java.time.Instant.now(), due).toMillis().coerceAtLeast(0)
        val data = Data.Builder().putString(ReminderNotificationWorker.KEY_ID, id).putString(ReminderNotificationWorker.KEY_TITLE, title).build()
        val request = OneTimeWorkRequestBuilder<ReminderNotificationWorker>().setInputData(data).setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(id), ExistingWorkPolicy.REPLACE, request)
    }
    fun scheduleMedicationDaily(context: Context, id: String, title: String, dueAt: String, imagePath: String?, language: String) {
        val due = runCatching { OffsetDateTime.parse(dueAt).toInstant() }.getOrNull() ?: return
        val delay = Duration.between(java.time.Instant.now(), due).toMillis().coerceAtLeast(0)
        val data = Data.Builder()
            .putString(ReminderNotificationWorker.KEY_ID, id)
            .putString(ReminderNotificationWorker.KEY_TITLE, title)
            .putString(ReminderNotificationWorker.KEY_IMAGE_PATH, imagePath)
            .putString(ReminderNotificationWorker.KEY_LANGUAGE, language)
            .build()
        val request = PeriodicWorkRequestBuilder<ReminderNotificationWorker>(24, TimeUnit.HOURS, 15, TimeUnit.MINUTES)
            .setInputData(data)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(name(id), ExistingPeriodicWorkPolicy.UPDATE, request)
    }
    fun cancel(context: Context, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(id))
        WorkManager.getInstance(context).cancelUniqueWork(name(id))
    }
}
