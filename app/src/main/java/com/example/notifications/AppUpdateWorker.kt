package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.local.DEFAULT_GITHUB_REPO
import com.example.data.local.PreferencesRepository
import com.example.data.remote.GitHubReleaseInfo
import com.example.data.remote.GitHubUpdateRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AppUpdateWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefsRepo = PreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferences.first()
        if (!prefs.autoUpdateEnabled) {
            return Result.success()
        }

        val repoSlug = prefs.githubRepo.ifBlank { DEFAULT_GITHUB_REPO }
        val updateRepo = GitHubUpdateRepository()
        val checkResult = updateRepo.checkLatestUpdate(
            rawRepoInput = repoSlug,
            currentVersionName = BuildConfig.VERSION_NAME
        )

        val release = checkResult.getOrNull() ?: return Result.success()
        prefsRepo.setLastUpdateCheckAtMillis(System.currentTimeMillis())

        if (!release.isNewerThanCurrent) {
            return Result.success()
        }
        if (release.latestVersionTag == prefs.dismissedUpdateTag) {
            return Result.success()
        }
        if (release.latestVersionTag == prefs.lastNotifiedUpdateTag) {
            return Result.success()
        }

        prefsRepo.setLastNotifiedUpdateTag(release.latestVersionTag)
        postUpdateNotification(
            context = applicationContext,
            release = release,
            autoDownloadOnTap = prefs.autoDownloadUpdates
        )
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "rayflora_app_updates"
        const val EXTRA_OPEN_UPDATES = "extra_open_github_updates"
        const val EXTRA_AUTO_DOWNLOAD_UPDATE = "extra_auto_download_update"
        private const val PERIODIC_WORK_NAME = "rayflora_periodic_github_update_check"
        private const val UPDATE_NOTIFICATION_ID = 4101

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.update_notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.update_notification_channel_desc)
                }
                mgr.createNotificationChannel(channel)
            }
        }

        fun schedulePeriodicChecks(context: Context) {
            ensureChannel(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodicChecks(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        fun runImmediateCheck(context: Context) {
            ensureChannel(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<AppUpdateWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }

        fun postUpdateNotification(
            context: Context,
            release: GitHubReleaseInfo,
            autoDownloadOnTap: Boolean
        ) {
            ensureChannel(context)
            if (!TreatmentReminderWorker.hasNotificationPermission(context)) {
                return
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_UPDATES, true)
                putExtra(EXTRA_AUTO_DOWNLOAD_UPDATE, autoDownloadOnTap)
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                UPDATE_NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val summaryBody = buildString {
                append(release.releaseTitle)
                if (release.releaseNotes.isNotBlank()) {
                    append(" — ")
                    append(release.releaseNotes.replace('\n', ' ').take(140))
                }
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("RayFlora ${release.latestVersionTag} Update Ready")
                .setContentText(summaryBody)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPendingIntent)

            if (!release.apkDownloadUrl.isNullOrBlank()) {
                val downloadIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(EXTRA_OPEN_UPDATES, true)
                    putExtra(EXTRA_AUTO_DOWNLOAD_UPDATE, true)
                }
                val downloadPendingIntent = PendingIntent.getActivity(
                    context,
                    UPDATE_NOTIFICATION_ID + 1,
                    downloadIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    android.R.drawable.stat_sys_download,
                    "Download & Install",
                    downloadPendingIntent
                )
            }

            try {
                NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, builder.build())
            } catch (_: SecurityException) {
            }
        }
    }
}
