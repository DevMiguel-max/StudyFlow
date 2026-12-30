package com.studyflow.app

import androidx.test.core.app.ApplicationProvider
import com.studyflow.app.data.local.*
import com.studyflow.app.di.appModule
import com.studyflow.app.domain.manager.*
import com.studyflow.app.domain.repository.StudyFlowRepository
import com.studyflow.app.domain.util.UserDataExporter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import java.security.MessageDigest

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class ScopedDataTest {
    @Test fun separatesAccountsAndGuestAndExportsOnlyCurrentScope() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<StudyFlowApplication>()
        fun graph(uid: String) = koinApplication { androidContext(app); modules(appModule(null,uid)) }
        val a = graph("synthetic-a")
        val b = graph("synthetic-b")
        val repo = a.koin.get<StudyFlowRepository>()
        repo.insertSubject(Subject(name="fictionA"))
        val privacy = a.koin.get<PrivacyManager>()
        privacy.acceptCurrentTerms(AgeGroup.ADULT_18_PLUS)
        privacy.setAiConsent(true)
        assertTrue(privacy.canUseAI.first())
        for (other in listOf(b,app.session.value!!)) {
            assertTrue(other.koin.get<StudyFlowRepository>().getSubjects().first().isEmpty())
            assertFalse(other.koin.get<PrivacyManager>().canUseAI.first())
        }
        b.koin.get<StudyFlowRepository>().insertSubject(Subject(name="fictionB"))
        val awards = List(5) { async(Dispatchers.IO) { repo.transaction { repo.claimReward("test:1") } } }
        assertEquals(1,awards.awaitAll().count { it })
        val uri = a.koin.get<UserDataExporter>().exportUserDataToJson(app).getOrThrow()
        val raw = app.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
        val json = JSONObject(raw)
        val tables = json.getJSONObject("tables")
        assertEquals(35,tables.length())
        assertFalse(tables.has("ai_cache"))
        assertEquals("fictionA",tables.getJSONArray("subjects").getJSONObject(0).getString("name"))
        assertFalse(raw.contains("fictionB"))
        val hash = MessageDigest.getInstance("SHA-256").digest(raw.substringBefore(",\"sha256\":").toByteArray())
        assertEquals(hash.joinToString("") { "%02x".format(it) },json.getString("sha256"))
        privacy.revokeTermsConsent()
        assertFalse(privacy.canUseAI.first())
        for (instance in listOf(a,b)) {
            instance.koin.get<StudyFlowDatabase>().close()
            instance.close()
        }
    }
}
