package com.example.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.model.Medication
import java.util.Calendar
import java.util.concurrent.TimeUnit

object MedicationScheduler {

    private fun workName(medicationId: String): String = "med_reminder_$medicationId"

    fun syncAllMedications(context: Context, medications: List<Medication>) {
        MedicationReminderWorker.ensureNotificationChannel(context)
        medications.forEach { med ->
            if (med.active && med.id.isNotBlank()) {
                scheduleDailyReminder(context, med)
            } else if (med.id.isNotBlank()) {
                cancelReminder(context, med.id)
            }
        }
    }

    fun scheduleDailyReminder(context: Context, medication: Medication) {
        if (medication.id.isBlank()) return
        MedicationReminderWorker.ensureNotificationChannel(context)

        val delayMillis = computeInitialDelayMillis(
            hour = medication.reminderHour.toInt(),
            minute = medication.reminderMinute.toInt()
        )

        val inputData = buildInputData(medication)
        val request = PeriodicWorkRequestBuilder<MedicationReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag("harbor_med_reminders")
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            workName(medication.id),
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateTestReminder(context: Context, medication: Medication) {
        MedicationReminderWorker.ensureNotificationChannel(context)
        val request = OneTimeWorkRequestBuilder<MedicationReminderWorker>()
            .setInputData(buildInputData(medication))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    fun cancelReminder(context: Context, medicationId: String) {
        if (medicationId.isBlank()) return
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(medicationId))
    }

    private fun buildInputData(medication: Medication): Data {
        return Data.Builder()
            .putString(MedicationReminderWorker.KEY_MED_ID, medication.id)
            .putString(MedicationReminderWorker.KEY_MED_NAME, medication.name)
            .putString(MedicationReminderWorker.KEY_DOSAGE, medication.dosage)
            .putString(MedicationReminderWorker.KEY_SCHEDULED_TIME, medication.formattedReminderTime())
            .putString(MedicationReminderWorker.KEY_INSTRUCTIONS, medication.instructions)
            .build()
    }

    fun computeInitialDelayMillis(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)
    }
}
