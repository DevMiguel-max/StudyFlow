package com.studyflow.app.domain.ai

import com.studyflow.app.domain.manager.accountScope
import com.studyflow.app.data.repository.drainPages
import com.studyflow.app.domain.util.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class GenerationGateTest {
    @Test fun scopeAndCache() {
        assertEquals(3,setOf(accountScope("A"),accountScope("B"),accountScope(null)).size)
        assertNotEquals(contentKey("x","Aa"),contentKey("x","BB"))
        assertNotEquals(contentKey("x","a",model="a"),contentKey("x","a",model="b"))
        assertNotEquals(contentKey("x","a",mapOf("language" to "pt")),contentKey("x","a",mapOf("language" to "fr")))
        assertEquals(contentKey("x","a",mapOf("1" to "2","3" to "4")),contentKey("x","a",mapOf("3" to "4","1" to "2")))
    }
    @Test fun typedFailures() {
        assertTrue(Exception("403").toAIError() is AIError.PermissionDenied)
        assertTrue(Exception("404").toAIError() is AIError.ModelNotFound)
        assertTrue(Exception("429").toAIError() is AIError.Quota)
        assertTrue(Exception("503").toAIError().retryable)
        assertFalse(Exception("403").toAIError().retryable)
        assertTrue(java.io.IOException().toAIError().retryable)
        assertThrows(AIError.InvalidResponse::class.java) { checkedText("  ") }
    }
    @Test fun blockedBeforeTransport() = runTest {
        var calls = 0
        val allowed = MutableStateFlow(false)
        val offline = GenerationGate(false,allowed,{true})
        val gate = GenerationGate(true,allowed,{true})
        assertTrue(runCatching { offline.run { ++calls } }.exceptionOrNull() is AIError.Configuration)
        assertTrue(runCatching { gate.run { ++calls } }.exceptionOrNull() is AIError.Consent)
        allowed.value = true
        val disconnected = GenerationGate(true,allowed,{true},online={false})
        assertTrue(runCatching { disconnected.run { ++calls } }.exceptionOrNull() is AIError.Network)
        assertEquals(0,calls)
        assertEquals(1,gate.run { ++calls })
    }
    @Test fun revokeCancelsFakeRequest() = runTest {
        val allowed = MutableStateFlow(true)
        val gate = GenerationGate(true,allowed,{true})
        launch { delay(5); allowed.value = false }
        val error = runCatching { gate.run { delay(100); "fake" } }.exceptionOrNull()
        assertTrue(error is AIError.Consent)
    }
    @Test fun timeoutAndParentCancellation() = runTest {
        val gate = GenerationGate(true,MutableStateFlow(true),{true},10)
        assertTrue(runCatching { gate.run { delay(20) } }.exceptionOrNull() is AIError.Timeout)
        assertTrue(runCatching { withTimeout(5) { gate.run { delay(20) } } }.exceptionOrNull() is TimeoutCancellationException)
    }
    @Test fun includesLastBlock() = runTest {
        var calls = 0
        val result = synthesize("a".repeat(25_000)+"final","resuma") { part,_ -> calls++; part.takeLast(5) }
        assertEquals("final",result)
        assertEquals(3,calls)
    }
    @Test fun invalidAnswers() {
        assertThrows(AIError.InvalidResponse::class.java) { MaterialParser.cards("""[{"question":"q","answer":""}]""",1) }
        val base = """[{"text":"Q","explanation":"E","options":["A","B","C","D","E"]}]"""
        fun parse(raw:String) = MaterialParser.questions(raw,1,"MÚLTIPLA ESCOLHA","M","s")
        assertThrows(AIError.InvalidResponse::class.java) { parse(base) }
        assertThrows(AIError.InvalidResponse::class.java) { parse("not JSON") }
        val valid = base.replace("}]", ""","correctAnswerIndex":1}]""")
        assertEquals("B",parse(valid).single().correctAnswer)
        assertThrows(AIError.InvalidResponse::class.java) { parse(valid.replace(":1}",":5}")) }
    }
    @Test fun openAndBinary() {
        fun answer(raw:String,type:String) = MaterialParser.questions(raw,1,type,"M","s").single().correctAnswer
        assertEquals("Falso",answer("""[{"text":"Q","correct":false,"explanation":"E"}]""","VERDADEIRO/FALSO"))
        assertEquals("R",answer("""[{"text":"Q","reference":"R","explanation":"E"}]""","DISSERTATIVA"))
    }
    @Test fun unknownSizeIsBounded() {
        assertThrows(IllegalArgumentException::class.java) { copyLimited(ByteArray(16).inputStream(),15) }
        assertEquals(16L,copyLimited(ByteArray(16).inputStream(),16))
        assertEquals(101,readBoundedText("é".repeat(500).reader(),100).length)
    }
    @Test fun retryResumesAfterSecondPageFails() = runTest {
        val docs = (1..501).toMutableList()
        val failure = runCatching {
            drainPages({ docs.take(400) }) {
                if (docs.size < 400) throw java.io.IOException()
                docs.removeAll(it)
            }
        }
        assertTrue(failure.exceptionOrNull() is java.io.IOException)
        assertEquals(101,docs.size)
        drainPages({ docs.take(400) }) { docs.removeAll(it) }
        assertTrue(docs.isEmpty())
    }
}
