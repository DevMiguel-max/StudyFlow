package com.studyflow.app.domain.ai

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class GenerationGate(private val configured: Boolean, private val allowed: Flow<Boolean>,
                     private val current: () -> Boolean, private val timeoutMs: Long = 60_000,
                     private val online: () -> Boolean = { true }) {
    suspend fun <T: Any> run(request: suspend () -> T): T {
        if (!configured) throw AIError.Configuration()
        if (!current() || !allowed.first()) throw AIError.Consent()
        if (!online()) throw AIError.Network()
        return try {
            withTimeoutOrNull(timeoutMs) {
                coroutineScope {
                    val watch = launch(start = CoroutineStart.UNDISPATCHED) {
                        allowed.firstOrNull { !it } ?: return@launch
                        throw AIError.Consent()
                    }
                    try {
                        ensureActive()
                        if (!current()) throw AIError.Consent()
                        request().also {
                            ensureActive()
                            if (!current() || !allowed.first()) throw AIError.Consent()
                        }
                    } finally { watch.cancel() }
                }
            } ?: throw AIError.Timeout()
        } catch (e: Exception) { throw e.toAIError() }
    }
}

fun checkedText(value: String?) = value?.takeIf { it.isNotBlank() } ?: throw AIError.InvalidResponse()

fun contentKey(operation: String, text: String, options: Map<String,String> = emptyMap(),
               model: String = AIConfig.MODEL, version: String = "v2"): String {
    val sha = java.security.MessageDigest.getInstance("SHA-256")
    fun field(value: String) {
        val bytes = value.toByteArray()
        sha.update("${bytes.size}:".toByteArray())
        sha.update(bytes)
    }
    listOf(operation, model, version, text).forEach(::field)
    options.toSortedMap().forEach { (k,v) -> field(k); field(v) }
    return operation.substringBefore(':') + "_" + sha.digest().joinToString("") { "%02x".format(it) }
}

suspend fun synthesize(text: String, instruction: String, generate: suspend (String, String) -> String): String {
    require(text.isNotBlank() && text.length <= 150_000)
    val parts = text.chunked(25_000)
    if (parts.size == 1) return checkedText(generate(text, instruction))
    val summaries = parts.mapIndexed { index, part ->
        val response = checkedText(generate(part, "Extraia os pontos relevantes para a tarefa. $instruction"))
        "Trecho ${index+1}\n$response"
    }
    return checkedText(generate(summaries.joinToString("\n\n"), "Sintetize todos os trechos. $instruction"))
}
