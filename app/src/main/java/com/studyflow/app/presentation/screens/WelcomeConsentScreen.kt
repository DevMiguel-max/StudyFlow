package com.studyflow.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.studyflow.app.domain.manager.AgeGroup
import com.studyflow.app.domain.manager.PrivacyManager
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Alias de compatibilidade retroativa para WelcomeConsentScreen delegando para WelcomeScreen.
 */
@Composable
fun WelcomeConsentScreen(
    navController: NavController,
    privacyManager: PrivacyManager = koinInject()
) {
    WelcomeScreen(navController = navController, privacyManager = privacyManager)
}
