package com.momken.health.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.momken.health.auth.AndroidSessionStore
import com.momken.health.auth.AndroidCloudSyncConsentStore
import com.momken.health.auth.CloudSyncConsentPolicy
import com.momken.health.auth.ApiException
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

object HealthConnectBackgroundSync {
    private const val PREFS = "health_connect_sync"
    private const val KEY_ENABLED = "background_sync_enabled"
    private const val UNIQUE_WORK = "health_connect_periodic_sync"

    fun isEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (enabled && !CloudSyncConsentPolicy.permits(AndroidCloudSyncConsentStore(context).read(), "health_connect")) {
            preferences.edit().putBoolean(KEY_ENABLED, false).apply()
            cancel(context)
            return
        }
        preferences.edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) schedule(context) else cancel(context)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK)
    }

    private fun schedule(context: Context) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<HealthConnectPeriodicSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    internal fun enabled(context: Context) = isEnabled(context)

    internal fun disableWithoutCancelling(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, false).apply()
    }
}

class HealthConnectPeriodicSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!HealthConnectBackgroundSync.enabled(applicationContext)) return Result.success()
        if (!CloudSyncConsentPolicy.permits(AndroidCloudSyncConsentStore(applicationContext).read(), "health_connect")) {
            HealthConnectBackgroundSync.disableWithoutCancelling(applicationContext)
            HealthConnectBackgroundSync.cancel(applicationContext)
            return Result.success()
        }
        val session = AndroidSessionStore(applicationContext).read() ?: return Result.success()
        val expiresAt = runCatching { Instant.parse(session.expiresAt) }.getOrNull() ?: run { HealthConnectBackgroundSync.disableWithoutCancelling(applicationContext); return Result.failure() }
        if (!expiresAt.isAfter(Instant.now())) { HealthConnectBackgroundSync.disableWithoutCancelling(applicationContext); return Result.failure() }

        val sdkStatus = HealthConnectClient.getSdkStatus(applicationContext, HealthConnectRepository.PROVIDER_PACKAGE)
        if (sdkStatus != HealthConnectClient.SDK_AVAILABLE) return Result.success()
        val client = runCatching { HealthConnectClient.getOrCreate(applicationContext, HealthConnectRepository.PROVIDER_PACKAGE) }.getOrNull()
            ?: return Result.retry()
        val local = HealthConnectRepository(client)
        val cloud = HealthConnectSyncRepository()

        return try {
            val status = cloud.status(session.accessToken)
            if (!status.enabled) { HealthConnectBackgroundSync.disableWithoutCancelling(applicationContext); return Result.success() }
            val permissions = local.grantedPermissions()
            if (!BackgroundSyncPolicy.canRun(true, status.enabled, true, permissions, HealthConnectRepository.PERMISSIONS, CloudSyncConsentPolicy.permits(AndroidCloudSyncConsentStore(applicationContext).read(), "health_connect"))) return Result.success()
            val snapshot = local.readSnapshot(permissions)
            if (snapshot.syncRecords.isNotEmpty()) cloud.sync(session.accessToken, snapshot.syncRecords)
            Result.success()
        } catch (error: ApiException) {
            if (error.status >= 500 || error.status == 429) Result.retry() else Result.failure()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: SecurityException) {
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
