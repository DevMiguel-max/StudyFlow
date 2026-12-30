package com.studyflow.app.domain.worker

import android.content.Context
import androidx.work.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

object WorkManagerHelper {
    private const val REMINDER = "daily_study_reminder"
    private const val SYNC = "profile_sync"

    fun cancel(context: Context) {
        val work = WorkManager.getInstance(context)
        work.cancelUniqueWork(REMINDER)
        work.cancelUniqueWork(SYNC)
    }

    fun configure(context: Context, scope: String, reminders: Boolean, sync: Boolean, wifi: Boolean) {
        val work = WorkManager.getInstance(context)
        val owner = workDataOf("owner" to scope)
        if (!reminders) work.cancelUniqueWork(REMINDER)
        else {
            val due = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 18)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DATE, 1)
            }
            val request = PeriodicWorkRequestBuilder<StudyReminderWorker>(24, TimeUnit.HOURS)
                .setInputData(owner)
                .setInitialDelay((due.timeInMillis - System.currentTimeMillis()).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                .build()
            work.enqueueUniquePeriodicWork(REMINDER, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
        if (!sync || scope == "guest") work.cancelUniqueWork(SYNC)
        else {
            val constraints = Constraints.Builder().setRequiredNetworkType(
                if (wifi) NetworkType.UNMETERED else NetworkType.CONNECTED
            ).build()
            val request = PeriodicWorkRequestBuilder<ProfileSyncWorker>(24, TimeUnit.HOURS)
                .setInputData(owner).setConstraints(constraints).build()
            work.enqueueUniquePeriodicWork(SYNC, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
