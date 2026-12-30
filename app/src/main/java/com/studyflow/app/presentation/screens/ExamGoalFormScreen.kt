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
import com.studyflow.app.data.local.StudyGoal
import com.studyflow.app.presentation.components.AppButton
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExamGoalFormScreen(
    navController: NavController,
    initialType: String,
    id: Int,
    repository: StudyFlowRepository = koinInject()
) {
    var type by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var targetScore by remember { mutableStateOf("") }

    val goals by remember(repository) { repository.getAllStudyGoals() }.collectAsState(emptyList())
    val current = goals.find { it.id == id }
    var date by remember { mutableStateOf<Long?>(null) }
    var saving by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(current?.id) {
        current?.let {
            type = it.type
            title = it.title
            course = it.course.orEmpty()
            institution = it.institution.orEmpty()
            role = it.role.orEmpty()
            date = it.date
            targetScore = it.targetScore?.toString().orEmpty()
        }
    }
    val coroutineScope = rememberCoroutineScope()
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurar Objetivo", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Tipo de Objetivo", style = MaterialTheme.typography.labelMedium)
            
            FlowRow(
                modifier = Modifier.fillMaxWidth(), 
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val types = listOf("Escola", "ENEM", "Vestibular", "Concurso", "Faculdade", "Certificação", "Idioma", "Personalizado")
                types.forEach { t ->
                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) })
                }
            }

            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título (Ex: ENEM 2024)") }, modifier = Modifier.fillMaxWidth())
            
            if (type == "ENEM" || type == "Vestibular" || type == "Faculdade") {
                OutlinedTextField(value = course, onValueChange = { course = it }, label = { Text("Curso Desejado") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = targetScore, onValueChange = { targetScore = it }, label = { Text("Meta de Nota") }, modifier = Modifier.fillMaxWidth())
            }

            if (type == "Concurso") {
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Cargo (Ex: Analista)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = institution, onValueChange = { institution = it }, label = { Text("Órgão (Ex: Banco do Brasil)") }, modifier = Modifier.fillMaxWidth())
            }

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedButton(onClick = {
                val day = Calendar.getInstance().apply { date?.let { timeInMillis = it } }
                android.app.DatePickerDialog(context,{ _,y,m,d ->
                    day.clear()
                    day.set(y,m,d,12,0)
                    date = day.timeInMillis
                },day.get(Calendar.YEAR),day.get(Calendar.MONTH),day.get(Calendar.DAY_OF_MONTH)).show()
            }) { Text(date?.let { java.text.DateFormat.getDateInstance().format(Date(it)) } ?: "Escolher data da prova") }
            val score = targetScore.replace(',', '.').toFloatOrNull()
            Button(enabled = !saving && title.isNotBlank() && date != null && (id == 0 || current != null) &&
                (targetScore.isBlank() || (score != null && score.isFinite() && score >= 0)),onClick = {
                saving = true
                coroutineScope.launch {
                    val goal = (current ?: StudyGoal(type = type,title = title)).copy(
                        updatedAt = System.currentTimeMillis(),
                        type = type,
                        title = title.ifBlank { "Novo Objetivo" },
                        course = course.takeIf { it.isNotBlank() },
                        role = role.takeIf { it.isNotBlank() },
                        institution = institution.takeIf { it.isNotBlank() },
                        targetScore = score,
                        date = date
                    )
                    if (current == null) repository.insertStudyGoal(goal) else repository.updateStudyGoal(goal)
                    navController.popBackStack()
                }
            }) { Text("Salvar objetivo") }
        }
    }
}
