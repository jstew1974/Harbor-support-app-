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
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R

class MedicationReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val medId = inputData.getString(KEY_MED_ID) ?: return Result.failure()
        val medName = inputData.getString(KEY_MED_NAME) ?: "Medication"
        val dosage = inputData.getString(KEY_DOSAGE).orEmpty()
        val scheduledTime = inputData.getString(KEY_SCHEDULED_TIME).orEmpty()
        val instructions = inputData.getString(KEY_INSTRUCTIONS).orEmpty()

        ensureNotificationChannel(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return Result.success()
            }
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, "medications")
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            medId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = buildString {
            append(medName)
            if (dosage.isNotBlank()) append(" ($dosage)")
            if (scheduledTime.isNotBlank()) append(" • Scheduled $scheduledTime")
            if (instructions.isNotBlank()) append(" — $instructions")
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Medication Reminder")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(applicationContext)
            .notify(medId.hashCode(), notification)

        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "harbor_med_reminders"
        const val KEY_MED_ID = "med_id"
        const val KEY_MED_NAME = "med_name"
        const val KEY_DOSAGE = "dosage"
        const val KEY_SCHEDULED_TIME = "scheduled_time"
        const val KEY_INSTRUCTIONS = "instructions"
        const val EXTRA_OPEN_TAB = "open_tab"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.med_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = context.getString(R.string.med_channel_description)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }
}
