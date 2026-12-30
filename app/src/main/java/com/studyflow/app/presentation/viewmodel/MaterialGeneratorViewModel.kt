package com.studyflow.app.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.GeneratedMaterial
import com.studyflow.app.data.local.GeneratedQuestion
import com.studyflow.app.data.local.Flashcard
import com.studyflow.app.data.local.Subject
import com.studyflow.app.domain.ai.MaterialGeneratorService
import com.studyflow.app.domain.repository.MaterialGeneratorRepository
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MaterialGeneratorState(
    val isGenerating: Boolean = false,
    val generationMessage: String = "",
    val error: String? = null,
    val generatedSummary: String? = null,
    val generatedQuestions: List<GeneratedQuestion> = emptyList(),
    val generatedFlashcards: List<Flashcard> = emptyList()
)

class MaterialGeneratorViewModel(
    private val repository: MaterialGeneratorRepository,
    private val service: MaterialGeneratorService,
    private val studyFlowRepository: StudyFlowRepository,
    private val docRepository: com.studyflow.app.domain.repository.DocumentAnalyzerRepository
) : ViewModel() {

    val analyzedDocuments: StateFlow<List<com.studyflow.app.data.local.AnalyzedDocument>> = docRepository.getAllDocuments().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val subjects: StateFlow<List<Subject>> = studyFlowRepository.getSubjects()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val savedMaterials: StateFlow<List<GeneratedMaterial>> = repository.getAllMaterials()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
        
    val savedQuestions: StateFlow<List<GeneratedQuestion>> = repository.getAllQuestions()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _state = MutableStateFlow(MaterialGeneratorState())
    val state: StateFlow<MaterialGeneratorState> = _state

    fun generateSummary(sourceText: String, type: String, title: String) {
        if (sourceText.isBlank()) {
            _state.value = _state.value.copy(error = "O texto fonte não pode estar vazio.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isGenerating = true, generationMessage = "Gerando resumo ($type)...", error = null, generatedSummary = null)
            try {
                val result = service.generateMaterial(sourceText, type)
                if (result.startsWith("Erro")) {
                    _state.value = _state.value.copy(error = result)
                } else {
                    // Save automatically
                    val material = GeneratedMaterial(
                        type = type,
                        title = title,
                        content = result,
                        source = "Geração Inteligente"
                    )
                    repository.insertMaterial(material)
                    _state.value = _state.value.copy(generatedSummary = result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MaterialGeneratorVM", "Erro ao gerar resumo")
                _state.value = _state.value.copy(error = e.message ?: "Erro ao gerar resumo.")
            } finally {
                _state.value = _state.value.copy(isGenerating = false)
            }
        }
    }

    fun generateFlashcards(sourceText: String, count: Int, difficulty: String, subjectId: Int) {
        if (sourceText.isBlank()) {
            _state.value = _state.value.copy(error = "O texto fonte não pode estar vazio.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isGenerating = true, generationMessage = "Gerando $count flashcards ($difficulty)...", error = null, generatedFlashcards = emptyList())
            val subjectName = subjects.value.find { it.id == subjectId }?.name ?: "Geral"
            val actualDifficulty = if (difficulty == "ADAPTATIVO") getAdaptiveDifficulty(subjectName) else difficulty
            
            try {
                val flashcards = service.generateFlashcards(sourceText, count, actualDifficulty, subjectId, subjectName)
                
                if (flashcards.isEmpty()) {
                    _state.value = _state.value.copy(error = "Não foi possível gerar os flashcards.")
                } else {
                    repository.insertFlashcards(flashcards)
                    _state.value = _state.value.copy(generatedFlashcards = flashcards)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MaterialGeneratorVM", "Erro ao gerar flashcards")
                _state.value = _state.value.copy(error = e.message ?: "Erro ao gerar flashcards.")
            } finally {
                _state.value = _state.value.copy(isGenerating = false)
            }
        }
    }
    
    fun generateQuestions(sourceText: String, count: Int, difficulty: String, type: String, subjectId: Int) {
        if (sourceText.isBlank()) {
            _state.value = _state.value.copy(error = "O texto fonte não pode estar vazio.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isGenerating = true, generationMessage = "Gerando $count questões ($type)...", error = null, generatedQuestions = emptyList())
            val subjectName = subjects.value.find { it.id == subjectId }?.name ?: "Geral"
            val actualDifficulty = if (difficulty == "ADAPTATIVO") getAdaptiveDifficulty(subjectName) else difficulty
            
            try {
                val questions = service.generateQuestions(sourceText, count, actualDifficulty, subjectId, subjectName, type)
                
                if (questions.isEmpty()) {
                    _state.value = _state.value.copy(error = "Não foi possível gerar as questões.")
                } else {
                    val saved = studyFlowRepository.transaction {
                        questions.map { it.copy(id = repository.insertQuestion(it).toInt()) }
                    }
                    _state.value = _state.value.copy(generatedQuestions = saved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MaterialGeneratorVM", "Erro ao gerar questões")
                _state.value = _state.value.copy(error = e.message ?: "Erro ao gerar questões.")
            } finally {
                _state.value = _state.value.copy(isGenerating = false)
            }
        }
    }
    
    fun deleteMaterial(material: GeneratedMaterial) {
        viewModelScope.launch {
            repository.deleteMaterial(material)
        }
    }

    fun getAdaptiveDifficulty(subjectName: String): String {
        val subjectQuestions = savedQuestions.value.filter { it.subject == subjectName && it.isAnswered && it.type != "OPEN" }
        if (subjectQuestions.size < 3) return "MÉDIO"
        val recent = subjectQuestions.sortedByDescending { it.createdAt }.take(5)
        val correctCount = recent.count { it.wasCorrect }
        val rate = correctCount.toFloat() / recent.size
        return when {
            rate >= 0.8f -> "DIFÍCIL"
            rate <= 0.4f -> "FÁCIL"
            else -> "MÉDIO"
        }
    }

    fun clearState() {
        _state.value = MaterialGeneratorState()
    }
    
    fun editMaterial(item: GeneratedMaterial,text: String) {
        if (text.isNotBlank()) viewModelScope.launch { repository.insertMaterial(item.copy(content = text)) }
    }

    fun answerQuestion(question: GeneratedQuestion, selectedAnswer: String) {
        if (question.isAnswered || question.id <= 0 || selectedAnswer.isBlank()) return
        viewModelScope.launch {
            val right = question.type != "OPEN" && selectedAnswer == question.correctAnswer
            if (studyFlowRepository.recordAnswer(question.id, selectedAnswer, right)) {
                val updated = question.copy(isAnswered = true,wasCorrect = right,selectedAnswer = selectedAnswer)
                _state.value = _state.value.copy(generatedQuestions = _state.value.generatedQuestions.map {
                    if (it.id == updated.id) updated else it
                })
            }
        }
    }
}
