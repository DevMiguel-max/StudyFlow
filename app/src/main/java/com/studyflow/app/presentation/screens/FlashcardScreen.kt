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
fun FlashcardScreen(navController: NavController, subjectId: Int) {
    SubjectEditor(navController, "Meus cartões", subjectId) { subject,repo ->
        val cards by remember(subject) { repo.getFlashcardsBySubject(subject) }.collectAsState(emptyList())
        var editing by rememberSaveable { mutableIntStateOf(0) }
        var question by rememberSaveable { mutableStateOf("") }
        var answer by rememberSaveable { mutableStateOf("") }
        var removing by remember { mutableStateOf<Flashcard?>(null) }
        val scope = rememberCoroutineScope()
        var busy by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        fun change(action: suspend () -> Unit) {
            if (busy) return
            busy = true
            failed = false
            scope.launch {
                try {
                    action()
                    question = ""
                    answer = ""
                    editing = 0
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
                finally { busy = false }
            }
        }
        OutlinedTextField(question,{ question = it },label = { Text("Pergunta") },enabled = !busy)
        OutlinedTextField(answer,{ answer = it },label = { Text("Resposta") },enabled = !busy)
        if (failed) Text("Não foi possível salvar a alteração.")
        Button(enabled = !busy && question.isNotBlank() && answer.isNotBlank(),onClick = {
            change {
                if (editing == 0) repo.insertFlashcard(Flashcard(subjectId = subject,question = question,
                    answer = answer,nextReviewDate = System.currentTimeMillis(),source = "manual"))
                else repo.updateFlashcard(cards.first { it.id == editing }.copy(question = question,answer = answer))
            }
        }) { Text(if (editing == 0) "Criar cartão" else "Salvar alterações") }
        OutlinedButton(onClick = { navController.navigate("flashcard_review?subjectId=$subject") }) { Text("Revisar vencidos") }
        cards.forEach { card ->
            Text("${card.question} · Caixa ${card.box}")
            Row {
                TextButton(enabled = !busy,onClick = {
                    editing = card.id
                    question = card.question
                    answer = card.answer
                }) { Text("Editar") }
                TextButton(enabled = !busy,onClick = { removing = card }) { Text("Excluir") }
            }
        }
        removing?.let { card ->
            AlertDialog(onDismissRequest = { removing = null },title = { Text("Excluir este cartão?") },
                text = { Text(card.question) },confirmButton = {
                    TextButton(onClick = { removing = null; change { repo.deleteFlashcard(card) } }) { Text("Excluir") }
                },dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancelar") } })
        }
    }
}
