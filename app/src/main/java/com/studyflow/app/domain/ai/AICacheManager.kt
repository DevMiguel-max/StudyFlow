package com.studyflow.app.domain.ai

import com.studyflow.app.data.local.AICacheDao
import com.studyflow.app.data.local.AICacheEntity
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class AICacheManager(private val dao: AICacheDao, private val metadataManager: AIMetadataManager,
    private val privacy: com.studyflow.app.domain.manager.PrivacyManager) : AICache {
    private val CACHE_EXPIRATION_MS = 30L * 24 * 60 * 60 * 1000 // 30 dias (LGPD / Retenção)
    

    suspend fun purgeExpiredCache() {
        val cutoff = System.currentTimeMillis() - CACHE_EXPIRATION_MS
        dao.deleteExpiredCache(cutoff)
        metadataManager.setLastCleanupTime(System.currentTimeMillis())
    }

    override suspend fun get(key: String): String? {
        val isEnabled = metadataManager.cacheEnabled.first()
        if (!isEnabled || !privacy.canUseAI.first()) return null

        val entry = dao.getCache(key) ?: return null
        if (System.currentTimeMillis() - entry.timestamp > CACHE_EXPIRATION_MS) {
            dao.deleteCache(key)
            return null
        }
        return entry.content
    }
    
    override suspend fun put(key: String, data: String) {
        val isEnabled = metadataManager.cacheEnabled.first()
        if (!isEnabled || !privacy.canUseAI.first()) return

        val type = when {
            key.startsWith("material_") -> "material"
            key.startsWith("flashcards_") -> "flashcards"
            key.startsWith("questions_") -> "questions"
            key.startsWith("doc_analysis_") -> "doc_analysis"
            else -> "general"
        }
        dao.insertCache(AICacheEntity(key, data, System.currentTimeMillis(), type))
        dao.deleteExpiredCache(System.currentTimeMillis() - CACHE_EXPIRATION_MS)
    }
    
    override suspend fun clear() {
        dao.clearAll()
        metadataManager.setLastCleanupTime(System.currentTimeMillis())
    }
}
