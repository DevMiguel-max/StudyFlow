package com.studyflow.app.domain.ai

import com.studyflow.app.data.local.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MentorAnalysisResult(
    val recommendations: List<RecommendationDto>,
    val missions: List<MissionDto>,
    val adaptiveScheduleSuggestions: List<String>,
    val overallProgressAssessment: String
)

@Serializable
data class RecommendationDto(
    val text: String,
    val reason: String,
    val type: String
)

@Serializable
data class MissionDto(
    val title: String,
    val description: String,
    val type: String,
    val targetAmount: Int,
    val xpReward: Int
)

class MentorService(
    private val geminiClient: GeminiClient
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun analyzeProgress(
        profile: MentorProfile,
        subjects: List<Subject>,
        tasks: List<Task>,
        sessions: List<StudySession>,
        goals: List<StudyGoal>,
        simulations: List<Simulation>
    ): MentorAnalysisResult {
        val prompt = """
            Você é um Mentor Inteligente de estudos.
            Analise os dados do estudante e forneça recomendações personalizadas e missões.
            
            Perfil do Estudante:
            - Objetivo: ${profile.mainGoal}
            - Tipo de prova: ${profile.examType}
            - Horas por dia: ${profile.hoursPerDay}
            - Disciplinas Favoritas: ${profile.favoriteSubjects}
            - Disciplinas com Dificuldade: ${profile.difficultSubjects}
            
            Dados atuais:
            - Metas por tipo: ${goals.groupingBy { it.type }.eachCount()}
            - Simulados recentes: ${simulations.sortedByDescending { it.date }.take(5).map { "${it.correctAnswers}/${it.totalQuestions}" }}
            - Minutos: ${sessions.filter { it.status == "completed" }.sumOf { it.durationMinutes }}
            - Disciplinas estudadas: ${subjects.map { it.name }}
            - Tarefas ativas: ${tasks.size}
            - Sessões de estudo recentes: ${sessions.size}
            
            Retorne APENAS um JSON válido no seguinte formato exato, sem marcações markdown:
            {
              "recommendations": [
                {
                  "text": "Ex: Você está há 5 dias sem revisar Biologia.",
                  "reason": "Ex: Revisão espaçada é essencial.",
                  "type": "Review"
                }
              ],
              "missions": [
                {
                  "title": "Ex: Revise Informática hoje",
                  "description": "Ex: Resolva 20 questões",
                  "type": "Review",
                  "targetAmount": 20,
                  "xpReward": 50
                }
              ],
              "adaptiveScheduleSuggestions": ["Sugestão 1"],
              "overallProgressAssessment": "Avaliação geral..."
            }
        """.trimIndent()

        return try {
            val responseText = geminiClient.generateText(
                prompt = prompt,
                systemInstruction = "Você é um AI Mentor para estudos."
            )
            if (responseText.isBlank()) {
                throw AIError.Unknown("Resposta vazia recebida do AI Mentor.")
            }
            var cleanJson = responseText.replace("```json", "").replace("```", "").trim()
            val startIndex = cleanJson.indexOf("{")
            val endIndex = cleanJson.lastIndexOf("}")
            if (startIndex != -1 && endIndex != -1) {
                cleanJson = cleanJson.substring(startIndex, endIndex + 1)
            }
            
            json.decodeFromString<MentorAnalysisResult>(cleanJson).also { result ->
                if (result.overallProgressAssessment.isBlank() || result.recommendations.any { it.text.isBlank() || it.reason.isBlank() } ||
                    result.missions.any { it.title.isBlank() || it.targetAmount <= 0 || it.xpReward !in 0..100 }) throw AIError.InvalidResponse()
            }
        } catch (e: Exception) {
            throw e.toAIError()
        }
    }
}
