package com.studyflow.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.studyflow.app.data.local.StudyFlowDao
import com.studyflow.app.data.local.UserProfile
import com.studyflow.app.domain.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class SyncRepositoryImpl(
    private val firestore: FirebaseFirestore,
    private val authRepo: AuthRepository,
    private val dao: StudyFlowDao
) : SyncRepository {
    private val lock = Mutex()
    private val status = MutableStateFlow(SyncStatus.IDLE)
    private val last = MutableStateFlow(0L)
    override val syncStatus = status.asStateFlow()
    override val lastSyncTime = last.asStateFlow()
    override suspend fun syncNow() = transfer(false)
    override suspend fun backupNow() = syncNow()
    override suspend fun restoreBackup() = transfer(true)

    private suspend fun transfer(readOnly: Boolean): Result<Unit> = lock.withLock {
        status.value = SyncStatus.SYNCING
        try {
            val uid = checkNotNull(authRepo.currentUser.first()).uid
            val ref = firestore.collection("users").document(uid)
            val local = dao.getUserProfileSync()
            val remote = if (readOnly) {
                checkNotNull(ref.get(Source.SERVER).await().toObject(UserProfile::class.java))
            } else {
                firestore.runTransaction { tx ->
                    val other = tx.get(ref).toObject(UserProfile::class.java)
                    when {
                        local == null -> checkNotNull(other)
                        other == null || local.updatedAt > other.updatedAt -> {
                            tx.set(ref, local)
                            local
                        }
                        other.updatedAt == local.updatedAt && local != other -> error("Conflito de perfil")
                        else -> other
                    }
                }.await()
            }
            check(remote.id == 1 && remote.level >= 1 && remote.xp >= 0)
            check(authRepo.currentUser.first()?.uid == uid && dao.getUserProfileSync() == local)
            check(local == null || remote == local || remote.updatedAt > local.updatedAt)
            if (local != remote) dao.insertUserProfile(remote)
            last.value = System.currentTimeMillis()
            status.value = SyncStatus.SUCCESS
            Result.success(Unit)
        } catch (e: CancellationException) {
            status.value = SyncStatus.IDLE
            throw e
        } catch (e: Exception) {
            status.value = SyncStatus.ERROR
            Result.failure(e)
        }
    }
}
