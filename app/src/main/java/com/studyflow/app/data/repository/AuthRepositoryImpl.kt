package com.studyflow.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.studyflow.app.domain.ai.aiMetadataDataStore
import android.util.Log
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.studyflow.app.data.local.StudyFlowDatabase
import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.domain.repository.AuthRepository
import com.studyflow.app.domain.repository.AuthUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AuthRepositoryImpl(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore? = null,
    private val database: StudyFlowDatabase? = null,
    private val privacyManager: PrivacyManager? = null,
    private val context: Context,
    private val initialUid: String?
) : AuthRepository {

    private val verified = java.util.concurrent.atomic.AtomicReference<String?>(null)
    override val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null && user.uid == initialUid) {
                trySend(AuthUser(user.uid, user.email, user.displayName, user.photoUrl?.toString()))
            } else {
                trySend(null)
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithEmail(email: String, pass: String): Result<AuthUser> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), pass).await()
        val user = result.user ?: throw Exception("Usuário inválido ou nulo.")
        AuthUser(user.uid, user.email, user.displayName, user.photoUrl?.toString())
    }

    override suspend fun signUpWithEmail(email: String, pass: String): Result<AuthUser> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), pass).await()
        val user = result.user ?: throw Exception("Usuário inválido ou nulo.")
        AuthUser(user.uid, user.email, user.displayName, user.photoUrl?.toString())
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(credential).await()
        val user = result.user ?: throw Exception("Usuário inválido ou nulo.")
        AuthUser(user.uid, user.email, user.displayName, user.photoUrl?.toString())
    }

    override suspend fun reauthenticateWithEmail(password: String): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Nenhum usuário conectado.")
        val email = user.email ?: throw IllegalStateException("E-mail não encontrado para o usuário.")
        val credential = EmailAuthProvider.getCredential(email.trim(), password)
        check(initialUid == user.uid)
        verified.set(null)
        user.reauthenticate(credential).await()
        verified.set(user.uid)
        Unit
    }

    override suspend fun reauthenticateWithGoogle(idToken: String): Result<Unit> = runCatching {
        val user = auth.currentUser ?: throw IllegalStateException("Nenhum usuário conectado.")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        check(initialUid == user.uid)
        verified.set(null)
        user.reauthenticate(credential).await()
        verified.set(user.uid)
        Unit
    }

    override suspend fun recoverPassword(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    override suspend fun signOut() {
        verified.set(null)
        auth.signOut()
    }

    override suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val user = auth.currentUser ?: throw IllegalStateException("Nenhum usuário autenticado.")
            val uid = user.uid
            check(initialUid == uid && verified.getAndSet(null) == uid)
            val fs = checkNotNull(firestore)
            checkNotNull(privacyManager)
            checkNotNull(database)
            val doc = fs.collection("users").document(uid)
            for (name in listOf("subjects", "tasks", "study_goals", "study_sessions", "flashcards",
                "study_notes", "mind_map_nodes", "essay_submissions", "simulations", "achievements",
                "challenges", "generated_materials", "generated_questions", "study_plans", "exam_goals")) {
                drainPages(fetch = {
                    check(auth.currentUser?.uid == uid)
                    doc.collection(name).limit(400).get(com.google.firebase.firestore.Source.SERVER).await().documents
                }) { rows ->
                    check(auth.currentUser?.uid == uid)
                    val batch = fs.batch()
                    rows.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            check(auth.currentUser?.uid == uid)
            doc.delete().await()
            check(auth.currentUser?.uid == uid)
            database.clearAllTables()
            val scope = privacyManager.scope
            context.aiMetadataDataStore.edit { prefs ->
                prefs.asMap().keys.filter { it.name.startsWith("${scope}_") }.forEach { prefs.remove(it) }
            }
            val exports = java.io.File(context.cacheDir, "exports_$scope")
            if (exports.exists()) check(exports.deleteRecursively())
            check(context.getSharedPreferences("focus_$scope", Context.MODE_PRIVATE).edit().clear().commit())
            privacyManager.clearAll()
            com.studyflow.app.domain.ai.AITelemetry.clearStats()
            user.delete().await()
            Unit
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }
}

internal suspend fun <T> drainPages(fetch: suspend () -> List<T>, remove: suspend (List<T>) -> Unit) {
    while (true) {
        val rows = fetch()
        if (rows.isEmpty()) return
        kotlinx.coroutines.yield()
        remove(rows)
    }
}
