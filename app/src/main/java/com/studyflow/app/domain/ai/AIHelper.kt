package com.studyflow.app.domain.ai

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

object AIHelper {
    suspend inline fun <reified T> withRetryAndTelemetry(
        operationName: String,
        maxRetries: Int = 3,
        estimatedTokens: Int = 500,
        cacheKey: String? = null,
        cache: AICache,
        crossinline block: suspend () -> T
    ): T {
        if (cacheKey != null) {
            val cached = try {
                cache.get(cacheKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("AIHelper", "Falha ao obter entrada do cache")
                null
            }
            if (cached != null) {
                if (T::class == String::class) {
                    return cached as T
                }
            }
        }
        
        val startTime = System.currentTimeMillis()
        var currentAttempt = 0
        while (currentAttempt < maxRetries) {
            try {
                val result = block()
                val latency = System.currentTimeMillis() - startTime
                AITelemetry.logRequest(latency, true, currentAttempt > 0, estimatedTokens)
                
                if (cacheKey != null && result is String) {
                    try {
                        cache.put(cacheKey, result)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w("AIHelper", "Falha ao gravar no cache")
                    }
                }
                
                return result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentAttempt++
                if (currentAttempt >= maxRetries || !e.toAIError().retryable) {
                    val latency = System.currentTimeMillis() - startTime
                    AITelemetry.logRequest(latency, false, true, 0)
                    throw e
                }
                delay((500L shl (currentAttempt - 1).coerceAtMost(5)) + kotlin.random.Random.nextLong(250L))
            }
        }
        throw IllegalStateException("Should not reach here")
    }
}
