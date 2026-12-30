package com.studyflow.app.domain.ai

import com.studyflow.app.data.local.GeneratedQuestion
import kotlinx.serialization.*
import kotlinx.serialization.json.Json

@Serializable internal data class CardText(val question:String, val answer:String,
    val category:String? = null, val topic:String? = null)
@Serializable private data class Choice(val text:String, val options:List<String>,
    val correctAnswerIndex:Int, val explanation:String, val topic:String = "")
@Serializable private data class Binary(val text:String, val correct:Boolean,
    val explanation:String, val topic:String = "")
@Serializable private data class OpenAnswer(val text:String, val reference:String,
    val explanation:String, val topic:String = "")

internal object MaterialParser {
    private val json = Json { ignoreUnknownKeys = true }
    private inline fun <reified T> parse(raw:String,count:Int): List<T> {
        val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val values = try { json.decodeFromString<List<T>>(clean) }
            catch (_: IllegalArgumentException) { throw AIError.InvalidResponse() }
        if (count <= 0 || values.size != count) throw AIError.InvalidResponse()
        return values
    }

    fun cards(raw:String,count:Int) = parse<CardText>(raw,count).onEach {
        checkedText(it.question)
        checkedText(it.answer)
    }

    fun questions(raw:String,count:Int,kind:String,difficulty:String,subject:String): List<GeneratedQuestion> {
        fun result(type:String,text:String,options:List<String>,answer:String,why:String,topic:String) =
            GeneratedQuestion(type = type, statement = checkedText(text), options = json.encodeToString(options),
                correctAnswer = checkedText(answer), explanation = checkedText(why), difficulty = difficulty,
                subject = subject, topic = topic, source = "Gerado via IA")
        return when (kind) {
            "VERDADEIRO/FALSO" -> parse<Binary>(raw,count).map {
                result("TRUE_FALSE",it.text,listOf("Verdadeiro","Falso"),
                    if (it.correct) "Verdadeiro" else "Falso",it.explanation,it.topic)
            }
            "DISSERTATIVA" -> parse<OpenAnswer>(raw,count).map {
                result("OPEN",it.text,emptyList(),it.reference,it.explanation,it.topic)
            }
            "MÚLTIPLA ESCOLHA" -> parse<Choice>(raw,count).map {
                val options = it.options.map(String::trim)
                if (options.size != 5 || options.distinct().size != 5 || options.any(String::isBlank) ||
                    it.correctAnswerIndex !in options.indices) throw AIError.InvalidResponse()
                result("MULTIPLE_CHOICE",it.text,options,options[it.correctAnswerIndex],it.explanation,it.topic)
            }
            else -> throw AIError.InvalidResponse()
        }
    }
}
