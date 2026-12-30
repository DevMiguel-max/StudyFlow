package com.studyflow.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.studyflow.app.data.local.*
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun FeynmanScreen(navController: NavController, subjectId: Int, taskId: Int?) =
    MethodNotes(navController, subjectId, "feynman", "Feynman", taskId)

@Composable
internal fun SubjectEditor(
    nav: NavController, title: String, initial: Int,
    content: @Composable (Int, StudyFlowRepository) -> Unit
) {
    val repo = koinInject<StudyFlowRepository>()
    val subjects by remember(repo) { repo.getSubjects() }.collectAsState(emptyList())
    var selected by rememberSaveable { mutableIntStateOf(initial) }
    var choosing by remember { mutableStateOf(false) }
    val item = subjects.find { it.id == selected }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = { nav.popBackStack() }) { Text("Voltar") }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (subjects.isEmpty()) Text("Crie uma disciplina para começar.")
        else Box {
            OutlinedButton(onClick = { choosing = true }) { Text(item?.name ?: "Escolher disciplina") }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                subjects.forEach { subject ->
                    DropdownMenuItem(text = { Text(subject.name) },onClick = { selected = subject.id; choosing = false })
                }
            }
        }
        if (item != null) key(item.id) { content(item.id,repo) }
    }
}

@Composable
internal fun MethodNotes(nav: NavController, initial: Int, kind: String, method: String, taskId: Int? = null) {
    SubjectEditor(nav,method,initial) { subject,repo ->
        val notes by remember(subject) { repo.getStudyNotesBySubject(subject) }.collectAsState(emptyList())
        var id by rememberSaveable { mutableIntStateOf(0) }
        var title by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        var extra by rememberSaveable { mutableStateOf("") }
        var summary by rememberSaveable { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        var saving by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf(false) }
        val started = remember { android.os.SystemClock.elapsedRealtime() }
        val feynman = kind == "feynman"
        OutlinedTextField(title, { title = it },label = { Text("Tema") })
        OutlinedTextField(body, { body = it },Modifier.fillMaxWidth().heightIn(min = 160.dp),label = {
            Text(when (kind) {
                "feynman" -> "Explique com suas palavras, como se ensinasse"
                "blurting" -> "Escreva o que lembra sem consultar o material"
                else -> "Anotações principais"
            })
        })
        if (kind != "blurting") OutlinedTextField(extra,{ extra = it },label = {
            Text(if (feynman) "Onde tive dificuldade" else "Palavras-chave e dúvidas")
        })
        OutlinedTextField(summary,{ summary = it },label = { Text(if (kind=="blurting") "Compare com o material" else "Síntese") })
        if (error) Text("Não foi possível salvar. Tente novamente.")
        Button(enabled = !saving && body.isNotBlank(),onClick = {
            saving = true
            val now = System.currentTimeMillis()
            val note = StudyNote(id,subject,title.ifBlank { method },kind,body,extra,summary,now)
            val elapsed = android.os.SystemClock.elapsedRealtime() - started
            scope.launch {
                try {
                    repo.transaction {
                        repo.insertStudyNote(note)
                        if (feynman && note.id == 0 && elapsed in 60_000L..14_400_000L) {
                            repo.insertStudySession(StudySession(subjectId = subject,
                                taskId = taskId?.takeIf { repo.getTaskById(it)?.subjectId == subject },
                                techniqueUsed = kind,date = now,startTime = now-elapsed,endTime = now,
                                durationMinutes = (elapsed/60000).toInt(),status = "completed",notes = note.title))
                        }
                    }
                    nav.popBackStack()
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { error = true; saving = false }
            }
        }) { Text(if (id == 0) "Salvar" else "Salvar alterações") }
        Text("Anotações salvas")
        notes.filter { it.type == kind }.forEach { n ->
            TextButton(enabled = !saving,onClick = {
                id = n.id
                title = n.title
                body = n.contentMain
                extra = n.contentSecondary.orEmpty()
                summary = n.summary.orEmpty()
            }) { Text(n.title) }
        }
    }
}
