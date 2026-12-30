package com.studyflow.app.domain.util

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.util.JsonWriter
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.studyflow.app.data.local.StudyFlowDatabase
import com.studyflow.app.domain.manager.PrivacyManager
import com.studyflow.app.domain.manager.privacyDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.File
import java.security.DigestOutputStream
import java.security.MessageDigest

class UserDataExporter(private val database: StudyFlowDatabase, private val privacy: PrivacyManager) {
    // Allowlist revisada contra o schema 15. Exclui ai_cache e tabelas internas do Room.
    private val tables = listOf(
        "reward_events", "subjects", "tasks", "study_methods", "goals", "achievements",
        "user_profile", "exam_goals", "essay_themes", "motivational_texts", "essay_submissions",
        "essay_corrections", "simulations", "study_plans", "study_sessions", "review_schedules",
        "flashcards", "study_notes", "mind_map_nodes", "study_goals", "exam_notices",
        "exam_notice_versions", "exam_notice_subjects", "study_documents", "document_analysis",
        "challenges", "ai_conversations", "ai_messages", "analyzed_documents", "generated_materials",
        "generated_questions", "mentor_profile", "mentor_recommendation", "smart_mission", "mentor_history"
    )

    suspend fun exportUserDataToJson(context: Context): Result<Uri> = withContext(Dispatchers.IO) {
        var partial: File? = null
        try {
            val dir = File(context.cacheDir,"exports_${privacy.scope}").apply { mkdirs() }
            val file = File.createTempFile("StudyFlow-", ".json", dir)
            partial = file
            val prefix = "${privacy.scope}_"
            val prefs = context.privacyDataStore.data.first().asMap().filterKeys { it.name.startsWith(prefix) }
            val digest = MessageDigest.getInstance("SHA-256")
            DigestOutputStream(file.outputStream(), digest).use { stream ->
                JsonWriter(stream.bufferedWriter()).use { json ->
                    json.beginObject().name("formatVersion").value(2L).name("roomVersion").value(15L)
                    json.name("exportedAt").value(System.currentTimeMillis())
                    json.name("scope").value(privacy.scope)
                    json.name("preferences").beginObject()
                    for ((key, value) in prefs) {
                        json.name(key.name.removePrefix(prefix))
                        when (value) {
                            is Number -> json.value(value)
                            is Boolean -> json.value(value)
                            else -> json.value(value.toString())
                        }
                    }
                    json.endObject().name("tables").beginObject()
                    database.withTransaction {
                        val db = database.openHelper.readableDatabase
                        for (table in tables) {
                            json.name(table).beginArray()
                            db.query("SELECT * FROM `$table`").use { cursor ->
                                while (cursor.moveToNext()) {
                                    currentCoroutineContext().ensureActive()
                                    json.beginObject()
                                    for (i in 0 until cursor.columnCount) {
                                        json.name(cursor.getColumnName(i))
                                        when (cursor.getType(i)) {
                                            Cursor.FIELD_TYPE_NULL -> json.nullValue()
                                            Cursor.FIELD_TYPE_INTEGER -> json.value(cursor.getLong(i))
                                            Cursor.FIELD_TYPE_FLOAT -> json.value(cursor.getDouble(i))
                                            Cursor.FIELD_TYPE_STRING -> json.value(cursor.getString(i))
                                            else -> error("Formato de coluna incompatível")
                                        }
                                    }
                                    json.endObject()
                                }
                            }
                            json.endArray()
                        }
                    }
                    json.endObject()
                    json.flush()
                    stream.on(false)
                    json.name("sha256").value(digest.digest().joinToString("") { "%02x".format(it) })
                    json.endObject()
                }
            }
            currentCoroutineContext().ensureActive()
            Result.success(FileProvider.getUriForFile(context, "${context.packageName}.provider", file))
        } catch (e: CancellationException) {
            partial?.delete()
            throw e
        } catch (e: Exception) {
            partial?.delete()
            Result.failure(e)
        }
    }

    companion object {
        fun shareExportedFile(context: Context, uri: Uri) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Exportação de Dados Pessoais - StudyFlow")
                putExtra(Intent.EXTRA_TEXT, "Segue em anexo a exportação dos seus dados cadastrais e de estudos no StudyFlow (formato JSON - LGPD).")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Exportar meus dados (LGPD)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }
}
