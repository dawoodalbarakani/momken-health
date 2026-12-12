package com.momken.health.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.BitmapFactory
import java.io.File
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
        val arabic = (inputData.getString(KEY_LANGUAGE) ?: Locale.getDefault().language) == "ar"
        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(com.momken.health.R.drawable.ic_health_notification)
            .setContentTitle(title)
            .setContentText(if (arabic) "حان الآن موعد الجرعة" else "It is time for your dose")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
        val imagePath = inputData.getString(KEY_IMAGE_PATH)
        val image = imagePath?.let { path -> runCatching { if (File(path).isFile) BitmapFactory.decodeFile(path) else null }.getOrNull() }
        if (image != null) builder.setLargeIcon(image).setStyle(NotificationCompat.BigPictureStyle().bigPicture(image).bigLargeIcon(null as android.graphics.Bitmap?))
        val notification = builder.build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(id, notification) }
        return Result.success()
    }
    companion object { const val CHANNEL_ID = "momken_health_reminders"; const val KEY_ID = "reminder_id"; const val KEY_TITLE = "reminder_title"; const val KEY_IMAGE_PATH = "reminder_image_path"; const val KEY_LANGUAGE = "reminder_language" }
}
