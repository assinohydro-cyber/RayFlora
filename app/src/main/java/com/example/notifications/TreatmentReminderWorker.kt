package com.example.notifications

import android.Manifest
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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.QHomeDatabase
import com.example.data.model.PlantCatalog
import com.example.data.model.PotLifecycleStage
import com.example.data.model.PotVisualState
import com.example.domain.StatusCalculator
import java.util.concurrent.TimeUnit

class TreatmentReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = QHomeDatabase.getInstance(applicationContext)
        val dao = db.qHomeDao()
        val pots = dao.getPotsOnce()
        val treatments = dao.getTreatmentsOnce().associateBy { it.id }
        val schedules = dao.getSchedulesOnce()

        ensureChannel(applicationContext)
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val now = System.currentTimeMillis()
        var notifId = 2001

        pots.filter { it.stage == PotLifecycleStage.PLANTED }.forEach { pot ->
            val potSchedules = schedules.filter { it.potId == pot.id }
            val status = StatusCalculator.evaluatePot(pot, potSchedules, now)
            val schedule = status.nextDueSchedule ?: return@forEach
            val treatment = treatments[schedule.treatmentId] ?: return@forEach
            val speciesName = pot.speciesId?.let { PlantCatalog.byId(it).commonName } ?: "Plant"

            when (status.visualState) {
                PotVisualState.PLANTED_YELLOW_WARNING -> {
                    val days = status.daysUntilDue ?: 2
                    postNotification(
                        context = applicationContext,
                        id = notifId++,
                        title = "Yellow Warning (${days}d prior): ${pot.label}",
                        body = "$speciesName needs ${treatment.name} (${treatment.dosageGuide}) in $days day(s)."
                    )
                }
                PotVisualState.PLANTED_RED_DUE -> {
                    val overdueText = if ((status.daysUntilDue ?: 0) < 0) "Overdue today" else "Due today"
                    postNotification(
                        context = applicationContext,
                        id = notifId++,
                        title = "Treatment Due ($overdueText): ${pot.label}",
                        body = "Apply ${treatment.name} (${treatment.dosageGuide}) to $speciesName in ${pot.roomName}."
                    )
                }
                else -> Unit
            }
        }

        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "qhome_treatment_alerts"
        private const val PERIODIC_WORK_NAME = "qhome_daily_treatment_check"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                }
                mgr.createNotificationChannel(channel)
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun schedulePeriodicChecks(context: Context) {
            ensureChannel(context)
            val request = PeriodicWorkRequestBuilder<TreatmentReminderWorker>(12, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun runImmediateCheck(context: Context) {
            ensureChannel(context)
            val request = OneTimeWorkRequestBuilder<TreatmentReminderWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }

        private fun postNotification(
            context: Context,
            id: Int,
            title: String,
            body: String
        ) {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(id, notif)
            } catch (_: SecurityException) {
            }
        }
    }
}
