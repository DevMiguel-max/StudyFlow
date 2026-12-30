package com.studyflow.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.studyflow.app.presentation.components.AppButton

@Composable
fun CornellScreen(navController: NavController, subjectId: Int) =
    MethodNotes(navController,subjectId,"cornell","Notas de Cornell")

@Composable
fun BlurtingScreen(navController: NavController, subjectId: Int) =
    MethodNotes(navController,subjectId,"blurting","Blurting")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SQ3RScreen(navController: NavController, subjectId: Int) {
    var step by remember { mutableStateOf(1) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Guia SQ3R") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "") } }) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (step) {
                1 -> { Text("1. Survey (Pesquisar)", style = MaterialTheme.typography.titleLarge); Text("Leia títulos, subtítulos e resumos do capítulo.") }
                2 -> { Text("2. Question (Questionar)", style = MaterialTheme.typography.titleLarge); Text("Transforme os títulos em perguntas.") }
                3 -> { Text("3. Read (Ler)", style = MaterialTheme.typography.titleLarge); Text("Leia ativamente buscando responder às perguntas.") }
                4 -> { Text("4. Recite (Recitar)", style = MaterialTheme.typography.titleLarge); Text("Explique em voz alta o que acabou de ler.") }
                5 -> { Text("5. Review (Revisar)", style = MaterialTheme.typography.titleLarge); Text("Revise suas anotações e as perguntas.") }
            }
            Spacer(modifier = Modifier.weight(1f))
            AppButton(text = if (step < 5) "Próximo" else "Concluir", onClick = { if (step < 5) step++ else navController.popBackStack() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeBlockingScreen(navController: NavController) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Time Blocking") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "") } }) }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text("Adicione blocos de tempo no seu calendário (Acesse a aba Calendário para ver).")
        }
    }
}
