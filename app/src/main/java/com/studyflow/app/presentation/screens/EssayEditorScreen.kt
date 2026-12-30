package com.studyflow.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.studyflow.app.presentation.components.AppButton
import com.studyflow.app.presentation.viewmodel.EssayViewModel
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel

import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.presentation.components.AIConsentDialog
import org.koin.compose.koinInject
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EssayEditorScreen(
    navController: NavController,
    submissionId: Int,
    themeId: Int,
    viewModel: EssayViewModel = koinViewModel(),
    privacyManager: PrivacyManager = koinInject()
) {
    val state by viewModel.state.collectAsState()
    val aiConsentGranted by privacyManager.aiConsentGranted.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var showConsentDialog by remember { mutableStateOf(false) }

    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var timeSpentSeconds by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }
    var isTimerRunning by remember { mutableStateOf(true) }
    var showMotivationalTexts by remember { mutableStateOf(false) }

    LaunchedEffect(submissionId, themeId) {
        if (submissionId != -1) {
            viewModel.loadSubmission(submissionId)
        } else {
            viewModel.selectTheme(themeId)
        }
    }

    LaunchedEffect(state.currentSubmission) {
        if (state.currentSubmission != null && text.isEmpty()) {
            text = state.currentSubmission!!.text
            timeSpentSeconds = state.currentSubmission!!.timeSpentSeconds
            if (state.currentSubmission!!.status != "draft") {
                isTimerRunning = false
            }
        }
    }

    LaunchedEffect(isTimerRunning) {
        while (isTimerRunning) {
            delay(1000)
            timeSpentSeconds++
            // Auto save every 30 seconds
            if (timeSpentSeconds % 30 == 0) {
                viewModel.saveSubmission(text, timeSpentSeconds, "draft")
            }
        }
    }

    val theme = state.currentTheme
    val isReadOnly = state.currentSubmission?.status == "graded"

    fun leaveEditor() {
        if (isReadOnly || state.isLoading || theme == null || (text.isBlank() && state.currentSubmission == null)) {
            navController.popBackStack()
        } else {
            viewModel.saveSubmission(text,timeSpentSeconds,"draft") { navController.popBackStack() }
        }
    }
    androidx.activity.compose.BackHandler(enabled = !showConsentDialog && !showMotivationalTexts) { leaveEditor() }
    state.error?.let { message ->
        AlertDialog(onDismissRequest = viewModel::clearError, title = { Text("Redação") },
            text = { Text(message) },confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Voltar ao texto") }
            })
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editor", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { 
                        leaveEditor()
                    }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (!isReadOnly) {
                        IconButton(onClick = { 
                            if (aiConsentGranted) {
                                viewModel.submitForCorrection(text, timeSpentSeconds)
                            } else {
                                showConsentDialog = true
                            }
                        }) {
                            Icon(Icons.Default.Send, contentDescription = "Enviar para Correção")
                        }
                    } else {
                        TextButton(onClick = { navController.navigate("essay_result/${state.currentSubmission?.id}") }) {
                            Text("Ver Correção")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (state.isLoading) Text("Texto salvo. Correção orientativa em andamento. Sair pode interromper a análise.")
            if (theme != null) {
                Text(theme.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tempo: ${String.format("%02d:%02d", timeSpentSeconds / 60, timeSpentSeconds % 60)}", style = MaterialTheme.typography.labelSmall)
                val wordCount = text.split("\\s+".toRegex()).count { it.isNotBlank() }
                Text("$wordCount palavras", style = MaterialTheme.typography.labelSmall)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (state.currentMotivationalTexts.isNotEmpty()) {
                AppButton(
                    text = "Ver Textos Motivadores",
                    onClick = { showMotivationalTexts = true },
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            OutlinedTextField(
                value = text,
                onValueChange = { if (!isReadOnly) text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                placeholder = { Text("Comece a escrever sua redação aqui...") },
                readOnly = isReadOnly || state.isLoading || theme == null
            )
        }

        if (showMotivationalTexts) {
            ModalBottomSheet(onDismissRequest = { showMotivationalTexts = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .padding(bottom = 32.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text("Textos Motivadores", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    state.currentMotivationalTexts.forEach { mt ->
                        Text(mt.title, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(mt.content, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Fonte: ${mt.source}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    if (showConsentDialog) {
        AIConsentDialog(
            onAccept = {
                scope.launch {
                    privacyManager.setAiConsent(true)
                    showConsentDialog = false
                    viewModel.submitForCorrection(text, timeSpentSeconds)
                }
            },
            onDismiss = {
                showConsentDialog = false
            }
        )
    }
}
