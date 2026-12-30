package com.studyflow.app

import androidx.test.core.app.ApplicationProvider
import com.studyflow.app.data.local.*
import com.studyflow.app.di.appModule
import com.studyflow.app.domain.manager.*
import com.studyflow.app.domain.repository.StudyFlowRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class ReopenStudyTest {
    @Test fun reopenNoteCardQuestionScheduleAndChallenge() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<StudyFlowApplication>()
        fun open() = koinApplication { androidContext(app); modules(appModule(null,"synthetic-reopen")) }
        val first = open()
        val repo = first.koin.get<StudyFlowRepository>()
        val subject = Subject(name="Math",color="navy",isFavorite=true)
        val sid = repo.insertSubject(subject).toInt()
        val task = Task(subjectId=sid,title="Algebra",date=123,startTime=200,endTime=500,goalId=7,
            origin="study_goal",difficulty=4,recommendedMethodId="cornell")
        val tid = repo.insertTask(task).toInt()
        repo.updateSubject(subject.copy(id=sid,professor="P"))
        repo.updateTask(repo.getTaskById(tid)!!.copy(title="Linear algebra"))
        for (kind in listOf("feynman","cornell","blurting")) {
            repo.insertStudyNote(StudyNote(subjectId=sid,title=kind,type=kind,
                contentMain="body",contentSecondary="secondary",summary="summary",date=10))
        }
        val card = Flashcard(subjectId=sid,question="q",answer="a",box=2,nextReviewDate=200)
        val cid = repo.insertFlashcard(card).toInt()
        repo.updateFlashcard(card.copy(id=cid,answer="updated"))
        val database = first.koin.get<StudyFlowDatabase>()
        val qid = database.studyFlowDao().insertGeneratedQuestion(GeneratedQuestion(
            type="TRUE_FALSE",statement="Q",options="[]",correctAnswer="Falso",explanation="E",
            difficulty="M",subject="Math",topic="T")).toInt()
        assertTrue(repo.recordAnswer(qid,"Falso",true))
        assertFalse(repo.recordAnswer(qid,"Verdadeiro",false))
        val manager = first.koin.get<GamificationManager>()
        val now = System.currentTimeMillis()
        manager.seed(now)
        repo.transaction { manager.completeAction("TASK_COMPLETED") }
        manager.seed(now)
        assertEquals(1,repo.getAllChallenges().first().single { it.id=="task_daily" }.currentAmount)
        database.close()
        first.close()

        val next = open()
        val second = next.koin.get<StudyFlowRepository>()
        assertEquals(subject.copy(id=sid,professor="P"),second.getSubjectById(sid))
        assertEquals(task.copy(id=tid,title="Linear algebra"),second.getTaskById(tid))
        val notes = second.getStudyNotesBySubject(sid).first()
        assertEquals(3,notes.size)
        assertTrue(notes.all { it.contentMain=="body" && it.contentSecondary=="secondary" && it.summary=="summary" })
        val saved = second.getFlashcardsBySubject(sid).first().single()
        assertEquals(card.copy(id=cid,answer="updated"),saved)
        second.deleteFlashcard(saved)
        assertTrue(second.getFlashcardsBySubject(sid).first().isEmpty())
        val db = next.koin.get<StudyFlowDatabase>()
        val question = db.studyFlowDao().getAllGeneratedQuestions().first().single()
        assertEquals("Falso",question.selectedAnswer)
        assertTrue(question.wasCorrect && question.isAnswered)
        next.koin.get<GamificationManager>().seed(civilDay(now,8))
        val challenges = second.getAllChallenges().first()
        assertTrue(challenges.any { it.type=="WEEKLY" })
        assertTrue(challenges.all { it.currentAmount==0 })
        assertEquals(6000,second.getAllAchievements().first().single { it.id=="hours_100" }.maxProgress)
        db.close()
        next.close()
    }
}
