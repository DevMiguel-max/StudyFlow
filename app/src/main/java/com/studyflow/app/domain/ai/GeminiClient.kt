package com.studyflow.app.domain.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.*

class GeminiClient(private val gate: GenerationGate, val defaultModelName: String = AIConfig.MODEL) {
    private val ai by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }
    suspend fun generateText(prompt: String, systemInstruction: String? = null,
        temperature: Float? = null, maxOutputTokens: Int? = null, modelName: String? = null
    ): String = gate.run {
        val model = ai.generativeModel(
            modelName = modelName?.takeIf(String::isNotBlank) ?: defaultModelName,
            generationConfig = generationConfig {
                temperature?.let { this.temperature = it }
                maxOutputTokens?.let { this.maxOutputTokens = it }
            },
            systemInstruction = systemInstruction?.let { content { text(it) } }
        )
        checkedText(model.generateContent(prompt).text)
    }

    fun generateContentStream(prompt: String, modelName: String? = null): Flow<String> = channelFlow {
        gate.run {
            val model = ai.generativeModel(modelName?.takeIf(String::isNotBlank) ?: defaultModelName)
            var received = false
            model.generateContentStream(prompt).collect { response ->
                response.text?.let {
                    if (it.isNotBlank()) received = true
                    send(it)
                }
            }
            if (!received) throw AIError.InvalidResponse()
        }
    }
}
