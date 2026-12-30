package com.studyflow.app

import com.studyflow.app.data.local.*
import com.studyflow.app.domain.FakeStudyFlowRepository
import com.studyflow.app.domain.ai.*
import com.studyflow.app.domain.manager.GamificationManager
import com.studyflow.app.presentation.viewmodel.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InteractiveStudyTest {
    @Test fun syntheticTutorDoesNotDeliverIntoAnotherConversation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val chats = listOf(1L,2L).associateWith { MutableStateFlow(emptyList<AIMessage>()) }
            val repo = object : FakeStudyFlowRepository() {
                var ids = 0L
                override fun getAIMessages(conversationId: Long) = chats.getValue(conversationId)
                override suspend fun insertAIMessage(message: AIMessage): Long {
                    val id = if (message.id == 0L) ++ids else message.id
                    chats.getValue(message.conversationId).update { rows ->
                        rows.filterNot { it.id == id } + message.copy(id=id)
                    }
                    return id
                }
            }
            var replies = 0
            val fake = TutorResponder { _,_,_,_,text -> delay(100); "synthetic-$text-${++replies}" }
            val vm = AITutorViewModel(repo,fake)
            vm.selectConversation(1)
            vm.sendMessage("A")
            runCurrent()
            assertTrue(vm.state.value.isGenerating)
            vm.selectConversation(2)
            vm.sendMessage("B")
            advanceUntilIdle()
            assertEquals(1,chats.getValue(1).value.size)
            assertEquals(listOf("B","synthetic-B-1"),vm.state.value.messages.map { it.text })
            val id = vm.state.value.messages.last().id
            vm.regenerateLastMessage()
            advanceUntilIdle()
            assertEquals(2,vm.state.value.messages.size)
            assertEquals("synthetic-B-2",vm.state.value.messages.last().text)
            assertEquals(id,vm.state.value.messages.last().id)
            vm.deleteConversation(2)
            advanceUntilIdle()
            assertNull(vm.state.value.currentConversationId)
            assertTrue(vm.state.value.messages.isEmpty())
        } finally { Dispatchers.resetMain() }
    }

    @Test fun doubleTapAndGamesDisabled() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fake = FakeStudyFlowRepository()
            fake.userProfileState.value = UserProfile(gamificationEnabled = false)
            fake.flashcardsList.add(Flashcard(1,1,"q","a",nextReviewDate=1L))
            val vm = FlashcardReviewViewModel(fake,GamificationManager(fake))
            vm.startSession(customNow=100)
            advanceUntilIdle()
            vm.showAnswer()
            vm.answerCard(true,100)
            vm.answerCard(false,100)
            advanceUntilIdle()
            assertEquals(1,fake.updatedFlashcards.size)
            assertEquals(0,vm.state.value.earnedXp)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun invalidSimulationDoesNotPersist() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fake = FakeStudyFlowRepository()
            val vm = SimulationViewModel(fake,GamificationManager(fake))
            for ((total,correct) in listOf(0 to 0,-1 to 0,5 to -1,5 to 6)) vm.addSimulation("s","ENEM",total,correct)
            vm.addSimulation("s","ENEM",5,0)
            vm.addSimulation("s","ENEM",5,5)
            advanceUntilIdle()
            assertEquals(listOf(0f,1000f),fake.insertedSimulations.map { it.score })
        } finally { Dispatchers.resetMain() }
    }

    @Test fun noConfigurationGivesLocalTip() = runTest {
        var queried = false
        val gate = GenerationGate(false,flowOf(true),{ queried = true; true })
        val tip = StudyTipService(GeminiClient(gate)).getDailyTip()
        assertTrue(tip.local)
        assertFalse(queried)
    }
}
