package com.momken.health.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.util.Locale
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ReminderNotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("momken-health-settings", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("notifications", true) || !prefs.getBoolean("health-reminders", true)) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Health reminders", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Scheduled reminders from Momken Health" })
        val title = inputData.getString(KEY_TITLE) ?: "Health reminder"
        val id = inputData.getString(KEY_ID)?.hashCode() ?: title.hashCode()
        val arabic = Locale.getDefault().language == "ar"
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(com.momken.health.R.drawable.ic_health_notification)
            .setContentTitle(title)
            .setContentText(if (arabic) "حان الآن موعد التذكير الصحي" else "It is time for your health reminder")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(id, notification) }
        return Result.success()
    }
    companion object { const val CHANNEL_ID = "momken_health_reminders"; const val KEY_ID = "reminder_id"; const val KEY_TITLE = "reminder_title" }
}
