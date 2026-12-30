package com.studyflow.app.presentation.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import com.studyflow.app.domain.ai.toAIError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyflow.app.data.local.AIConversation
import com.studyflow.app.data.local.AIMessage
import com.studyflow.app.data.local.MessageStatus
import com.studyflow.app.domain.ai.TutorResponder
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

import com.studyflow.app.domain.ai.AIConfig

data class AITutorState(
    val conversations: List<AIConversation> = emptyList(),
    val currentConversationId: Long? = null,
    val messages: List<AIMessage> = emptyList(),
    val isGenerating: Boolean = false,
    val error: String? = null,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 2048,
    val selectedModel: String = AIConfig.MODEL
)

class AITutorViewModel(
    private val repository: StudyFlowRepository,
    private val aiService: TutorResponder
) : ViewModel() {

    private val _state = MutableStateFlow(AITutorState())
    val state: StateFlow<AITutorState> = _state

    private var generation: Job? = null
    private var creation: Job? = null

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeChat() {
        viewModelScope.launch {
            state.map { it.currentConversationId }.distinctUntilChanged().flatMapLatest { id ->
                if (id == null) emptyFlow() else repository.getAIMessages(id).map { id to it }
            }.collect { (id, messages) ->
                _state.update { if (it.currentConversationId == id) it.copy(messages = messages) else it }
            }
        }
    }

    init {
        observeChat()
        loadConversations()
    }

    private fun loadConversations() {
        viewModelScope.launch {
            repository.getActiveAIConversations().collect { convs ->
                _state.update { it.copy(conversations = convs) }
            }
        }
    }

    fun selectConversation(id: Long?) {
        if (id != null && id == state.value.currentConversationId) return
        creation?.cancel()
        generation?.cancel()
        _state.update { it.copy(currentConversationId = id,messages = emptyList(),error = null,isGenerating = false) }
    }

    fun createNewConversation(title: String = "Nova Conversa") {
        if (creation?.isActive == true) return
        creation = viewModelScope.launch {
            val id = repository.insertAIConversation(AIConversation(title = title))
            ensureActive()
            creation = null
            selectConversation(id)
        }
    }

    fun updateSettings(temp: Float, max: Int, model: String) {
        _state.update { it.copy(temperature = temp, maxTokens = max, selectedModel = model) }
    }

    fun sendMessage(text: String) {
        if (text.isNotBlank()) generate(text)
    }

    fun regenerateLastMessage() = generate(null)

    private fun generate(input: String?) {
        val snapshot = state.value
        val id = snapshot.currentConversationId ?: return
        if (snapshot.isGenerating) return
        _state.update { it.copy(isGenerating = true,error = null) }
        generation = viewModelScope.launch {
            try {
                val messages = repository.getAIMessages(id).first()
                val index = if (input != null) messages.size else messages.indexOfLast { it.isUser }
                if (index < 0) return@launch
                val prompt = input ?: messages[index].text
                if (input != null) repository.insertAIMessage(AIMessage(conversationId=id,text=input,isUser=true))
                val response = aiService.sendMessage(snapshot.selectedModel,snapshot.temperature,snapshot.maxTokens,
                    messages.take(index).map { it.text to it.isUser },prompt)
                ensureActive()
                if (state.value.currentConversationId != id) return@launch
                val previous = if (input == null) messages.getOrNull(index+1)?.takeUnless { it.isUser } else null
                repository.insertAIMessage(previous?.copy(text=response)
                    ?: AIMessage(conversationId=id,text=response,isUser=false))
                repository.getAIConversationById(id)?.let { conv ->
                    val title = if (conv.title == "Nova Conversa" && index == 0) prompt.take(30) else conv.title
                    repository.updateAIConversation(conv.copy(title=title,updatedAt=System.currentTimeMillis()))
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                _state.update { if (it.currentConversationId == id) it.copy(error=e.toAIError().message) else it }
            } finally {
                if (coroutineContext[Job]?.isActive == true) _state.update { it.copy(isGenerating=false) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun deleteConversation(id: Long) {
        if (state.value.currentConversationId == id) selectConversation(null)
        viewModelScope.launch {
            val conv = repository.getAIConversationById(id)
            if (conv != null) {
                repository.deleteAIConversation(conv)
                if (_state.value.currentConversationId == id) {
                    _state.update { it.copy(currentConversationId = null, messages = emptyList()) }
                }
            }
        }
    }
    
    fun renameConversation(id: Long, newTitle: String) {
        viewModelScope.launch {
            val conv = repository.getAIConversationById(id)
            if (conv != null) {
                repository.updateAIConversation(conv.copy(title = newTitle))
            }
        }
    }

    fun clearHistory() {
        generation?.cancel()
        _state.update { it.copy(isGenerating=false) }
        val convId = state.value.currentConversationId ?: return
        viewModelScope.launch {
            repository.deleteAIMessages(convId)
        }
    }
}
