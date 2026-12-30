package com.studyflow.app.domain.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.studyflow.app.StudyFlowApplication
import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.domain.repository.*
import com.studyflow.app.domain.util.NotificationHelper
import kotlinx.coroutines.flow.first

private fun CoroutineWorker.current() = (applicationContext as StudyFlowApplication).session.value?.koin?.takeIf {
    it.get<PrivacyManager>().scope == inputData.getString("owner")
}

class StudyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = current() ?: return Result.success()
        if (graph.get<StudyFlowRepository>().getUserProfile().first()?.notificationsEnabled != true ||
            !graph.get<PrivacyManager>().isConsentAndAgeCompleted.first() || current() !== graph) return Result.success()
        NotificationHelper.createNotificationChannel(applicationContext)
        NotificationHelper.showStudyReminderNotification(applicationContext)
        return Result.success()
    }
}

class ProfileSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = current() ?: return Result.success()
        val privacy = graph.get<PrivacyManager>()
        if (!privacy.autoSync.first() || !privacy.isConsentAndAgeCompleted.first() || current() !== graph) return Result.success()
        if (privacy.wifiOnly.first()) {
            val network = applicationContext.getSystemService(android.net.ConnectivityManager::class.java)
            if (network.getNetworkCapabilities(network.activeNetwork)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) != true)
                return Result.retry()
        }
        return if (graph.get<SyncRepository>().syncNow().isSuccess) Result.success() else Result.retry()
    }
}
