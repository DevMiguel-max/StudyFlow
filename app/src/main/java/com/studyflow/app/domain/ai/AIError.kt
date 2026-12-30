package com.studyflow.app.domain.ai

import java.io.IOException

sealed class AIError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class ModelNotFound(
        message: String = "Modelo de IA não encontrado ou indisponível.",
        cause: Throwable? = null
    ) : AIError(message, cause)

    class PermissionDenied(
        message: String = "Acesso não autorizado ou App Check não habilitado.",
        cause: Throwable? = null
    ) : AIError(message, cause)

    class Network(
        message: String = "Sem conexão com a IA. Verifique sua internet.",
        cause: Throwable? = null
    ) : AIError(message, cause)

    class Unknown(
        message: String = "Erro inesperado ao processar requisição com a IA.",
        cause: Throwable? = null
    ) : AIError(message, cause)
    class Configuration : AIError("Firebase não configurado nesta instalação.")
    class Consent : AIError("Verifique a conta e a permissão de IA nas configurações.")
    class Authentication : AIError("Sessão inválida (401). Entre de novo.")
    class Quota : AIError("Limite da IA atingido (429). Verifique a cota e aguarde.")
    class Timeout : AIError("Tempo de resposta da IA esgotado.")
    class Unavailable : AIError("Serviço indisponível. Tente novamente em instantes.")
    class InvalidResponse : AIError("Resposta vazia ou inválida da IA.")
}

fun Throwable.toAIError(): AIError {
    val causes = generateSequence(this) { it.cause }.take(8).toList()
    causes.filterIsInstance<kotlinx.coroutines.CancellationException>().firstOrNull()?.let { throw it }
    causes.filterIsInstance<AIError>().firstOrNull()?.let { return it }
    val text = causes.joinToString(" ") { it.javaClass.simpleName + " " + it.message.orEmpty() }.lowercase()
    fun has(vararg hints: String) = hints.any { text.contains(it) }
    return when {
        has("429","quota","resource_exhausted") -> AIError.Quota()
        has("403","permission_denied","permission denied","app check","appcheck") -> AIError.PermissionDenied("Acesso negado (403). Verifique projeto, API e App Check.")
        has("401","unauthenticated") -> AIError.Authentication()
        has("404","not_found","not found") -> AIError.ModelNotFound("Modelo indisponível (404). Confira o ID e o provedor.")
        has("500","502","503","unavailable") -> AIError.Unavailable()
        has("timeout","504","timed out") -> AIError.Timeout()
        causes.any { it is IOException } || has("network","connection") -> AIError.Network()
        else -> AIError.Unknown()
    }
}
val AIError.retryable get() = this is AIError.Network || this is AIError.Timeout || this is AIError.Unavailable
