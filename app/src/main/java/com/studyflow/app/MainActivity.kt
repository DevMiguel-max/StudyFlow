package com.studyflow.app


import androidx.compose.runtime.*
import org.koin.compose.KoinIsolatedContext
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.studyflow.app.presentation.navigation.AppNavigation
import com.studyflow.app.presentation.theme.StudyFlowTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {

        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StudyFlowTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val graph by (application as StudyFlowApplication).session.collectAsState()
                    graph?.let { current ->
                        key(current.koin.get<com.studyflow.app.domain.manager.PrivacyManager>().scope) {
                            val owner = remember(current) {
                                object : androidx.lifecycle.ViewModelStoreOwner {
                                    override val viewModelStore = androidx.lifecycle.ViewModelStore()
                                }
                            }
                            DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
                            CompositionLocalProvider(androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner provides owner) {
                                KoinIsolatedContext(current) { AppNavigation() }
                            }
                        }
                    }
                }
            }
        }
    }
}
