package com.studyflow.app.domain.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString

class AIEssayCorrectorService(
    private val geminiClient: GeminiClient,
    private val aiCache: AICache
) {
    
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun correctEssay(
        modelName: String,
        temperature: Float,
        essayText: String,
        themeTitle: String,
        motivationalTexts: String
    ): AICorrectionResult {
        val prompt = """
            Tema: $themeTitle
            
            Textos Motivadores:
            $motivationalTexts
            
            Redação do Aluno:
            $essayText
            
            Avalie a redação acima seguindo as diretrizes do ENEM. Retorne apenas o JSON.
        """.trimIndent()

        val responseText = try {
            geminiClient.generateText(
                prompt = prompt,
                systemInstruction = PromptManager.getEssayCorrectionPrompt(),
                temperature = temperature,
                maxOutputTokens = 2048,
                modelName = if (modelName.contains("llama") || modelName.isBlank()) null else modelName
            )
        } catch (e: Exception) {
            throw e.toAIError()
        }
        
        if (responseText.isBlank()) {
            throw AIError.Unknown("Resposta vazia da IA ao analisar redação.")
        }
        
        return try {
            // Limpar o JSON (remover blocos de markdown e chaves residuais)
            var cleanJson = responseText.replace("```json", "").replace("```", "").trim()
            val startIndex = cleanJson.indexOf("{")
            val endIndex = cleanJson.lastIndexOf("}")
            if (startIndex != -1 && endIndex != -1) {
                cleanJson = cleanJson.substring(startIndex, endIndex + 1)
            }
            val parsedResult = json.decodeFromString<AICorrectionResult>(cleanJson)

            val scores = listOf(parsedResult.comp1, parsedResult.comp2, parsedResult.comp3,
                parsedResult.comp4, parsedResult.comp5).map { it.score }
            if (!scores.all { it in 0..200 && it % 40 == 0 }) throw AIError.InvalidResponse()
            parsedResult.copy(totalScore = scores.sum())
        } catch (e: AIError) { throw e
        } catch (e: Exception) {
            throw AIError.Unknown("Falha ao interpretar a avaliação estruturada da redação.", e)
        }
    }
}
