package com.studyflow.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.studyflow.app.di.appModule
import com.studyflow.app.domain.ai.*
import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.domain.repository.StudyFlowRepository
import com.studyflow.app.domain.worker.WorkManagerHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication

class StudyFlowApplication : Application(), androidx.work.Configuration.Provider {
    override val workManagerConfiguration by lazy { androidx.work.Configuration.Builder().build() }
    private val process = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val active = MutableStateFlow<KoinApplication?>(null)
    val session = active.asStateFlow()
    private var owner: String? = null
    private var jobs: Job? = null

    override fun onCreate() {
        super.onCreate()
        com.studyflow.app.domain.util.DocumentTextExtractor.init(this)
        val firebase = runCatching { FirebaseApp.initializeApp(this) }.getOrNull()
        val auth = firebase?.let {
            try {
                AppCheckInitializer.init()
                FirebaseAuth.getInstance(it)
            } catch (_: Exception) {
                android.util.Log.w("StudyFlow","Serviços de nuvem indisponíveis nesta instalação.")
                null
            }
        }
        fun switch() {
            val uid = auth?.currentUser?.uid
            if (active.value != null && owner == uid) return
            jobs?.cancel()
            val old = active.value
            old?.koin?.get<PrivacyManager>()?.deactivate()
            if (old != null) WorkManagerHelper.cancel(this)
            AITelemetry.clearStats()
            owner = uid
            val graph = koinApplication {
                androidContext(this@StudyFlowApplication)
                modules(appModule(auth,uid))
            }
            active.value = graph
            val privacy = graph.koin.get<PrivacyManager>()
            jobs = process.launch {
                launch {
                    val manager = graph.koin.get<com.studyflow.app.domain.manager.GamificationManager>()
                    privacy.isConsentAndAgeCompleted.distinctUntilChanged().collectLatest { accepted ->
                        if (accepted) com.studyflow.app.domain.manager.studyClock()
                            .distinctUntilChangedBy { com.studyflow.app.domain.manager.civilDay(it) }
                            .collect { manager.seed(it) }
                    }
                }
                launch { privacy.analyticsOptIn.collect { privacy.applyAnalytics(it) } }
                launch {
                    val repo = graph.koin.get<StudyFlowRepository>()
                    combine(repo.getUserProfile(),privacy.isConsentAndAgeCompleted,privacy.autoSync,privacy.wifiOnly) { profile,terms,sync,wifi ->
                        Triple(terms && profile?.notificationsEnabled == true,terms && sync,wifi)
                    }.distinctUntilChanged().collect { (notify,sync,wifi) ->
                        WorkManagerHelper.configure(this@StudyFlowApplication,privacy.scope,notify,sync,wifi)
                    }
                }
                launch(Dispatchers.IO) {
                    try { graph.koin.get<AICacheManager>().purgeExpiredCache() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { android.util.Log.w("StudyFlow","Falha ao limpar cache local") }
                }
            }
            if (old != null) {
                val db = old.koin.get<com.studyflow.app.data.local.StudyFlowDatabase>()
                process.launch {
                    delay(500)
                    withContext(Dispatchers.IO) { db.close() }
                    old.close()
                }
            }
        }
        switch()
        auth?.addAuthStateListener { switch() }
    }
}
