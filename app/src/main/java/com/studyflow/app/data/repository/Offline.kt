package com.studyflow.app.data.repository

import com.studyflow.app.domain.repository.*
import kotlinx.coroutines.flow.flowOf

class MissingConfiguration : IllegalStateException("Firebase não configurado nesta instalação.")

object OfflineAuth : AuthRepository {
    override val currentUser = flowOf<AuthUser?>(null)
    override suspend fun signInWithGoogle(idToken: String) = Result.failure<AuthUser>(MissingConfiguration())
    override suspend fun signUpWithEmail(email: String, pass: String) = Result.failure<AuthUser>(MissingConfiguration())
    override suspend fun signInWithEmail(email: String, pass: String) = Result.failure<AuthUser>(MissingConfiguration())
    override suspend fun recoverPassword(email: String) = Result.failure<Unit>(MissingConfiguration())
    override suspend fun reauthenticateWithEmail(password: String) = Result.failure<Unit>(MissingConfiguration())
    override suspend fun reauthenticateWithGoogle(idToken: String) = Result.failure<Unit>(MissingConfiguration())
    override suspend fun deleteAccount() = Result.failure<Unit>(MissingConfiguration())
    override suspend fun signOut() = Unit
}

object OfflineSync : SyncRepository {
    override val syncStatus = flowOf(SyncStatus.ERROR)
    override val lastSyncTime = flowOf(0L)
    override suspend fun syncNow() = Result.failure<Unit>(MissingConfiguration())
    override suspend fun backupNow() = syncNow()
    override suspend fun restoreBackup() = syncNow()
}
