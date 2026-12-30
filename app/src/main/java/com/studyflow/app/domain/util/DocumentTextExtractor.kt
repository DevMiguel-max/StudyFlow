package com.studyflow.app.domain.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExtractedDocument(
    val fileName: String,
    val text: String,
    val truncated: Boolean,
    val totalPages: Int?,
    val pagesRead: Int?,
    val totalChars: Int,
    val charsKept: Int
)

object DocumentTextExtractor {
    
    private const val MAX_FILE_SIZE_BYTES = 25 * 1024 * 1024L // 25 MB
    const val MAX_CHUNKS = 6
    const val CHUNK_SIZE = 25_000
    const val MAX_TOTAL_CHARS = MAX_CHUNKS * CHUNK_SIZE // 150.000 caracteres
    const val MAX_PAGES_TO_READ = 40

    fun init(context: Context) {
        try {
            PDFBoxResourceLoader.init(context)
        } catch (e: Exception) {
            // Não registrar dados ou exceções externas.
        }
    }

    fun validateFormat(fileName: String, mimeType: String?) {
        val lowerMime = mimeType?.lowercase()
        val isPdf = fileName.endsWith(".pdf", ignoreCase = true) || lowerMime == "application/pdf"
        val isDocx = fileName.endsWith(".docx", ignoreCase = true) || lowerMime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val isTxt = fileName.endsWith(".txt", ignoreCase = true) || lowerMime == "text/plain"
        val isMd = fileName.endsWith(".md", ignoreCase = true) || lowerMime == "text/markdown" || lowerMime == "text/x-markdown"

        if (!isPdf && !isDocx && !isTxt && !isMd) {
            throw IllegalArgumentException("Formato não suportado. Use PDF, DOCX, TXT ou MD.")
        }
    }

    fun validateContent(rawText: String) {
        if (isBinaryContent(rawText)) {
            throw IllegalArgumentException("Arquivo inválido ou binário. O conteúdo de texto contém caracteres não legíveis.")
        }

        if (rawText.isBlank() || rawText.trim().length < 30) {
            throw IllegalArgumentException("PDF escaneado ou vazio: nenhuma camada de texto pesquisável foi encontrada no documento.")
        }
    }

    fun processExtractedText(
        rawText: String,
        totalPages: Int?,
        pagesRead: Int?,
        fileName: String
    ): ExtractedDocument {
        validateContent(rawText)

        val totalChars = rawText.length
        val truncatedByChars = totalChars > MAX_TOTAL_CHARS
        val truncatedByPages = totalPages != null && pagesRead != null && pagesRead < totalPages
        val isTruncated = truncatedByChars || truncatedByPages

        val finalText = if (truncatedByChars) rawText.take(MAX_TOTAL_CHARS) else rawText
        val charsKept = finalText.length

        return ExtractedDocument(
            fileName = fileName,
            text = finalText,
            truncated = isTruncated,
            totalPages = totalPages,
            pagesRead = pagesRead,
            totalChars = totalChars,
            charsKept = charsKept
        )
    }

    suspend fun extractText(context: Context, uri: Uri): ExtractedDocument = withContext(Dispatchers.IO) {
        var fileName = "documento"
        var fileSize = -1L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    fileName = cursor.getString(nameIndex) ?: "documento"
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1) {
                    fileSize = cursor.getLong(sizeIndex)
                }
            }
        }

        if (fileSize > MAX_FILE_SIZE_BYTES) {
            throw IllegalArgumentException("O arquivo selecionado excede o limite máximo permitido de 25MB.")
        }

        val mimeType = try {
            context.contentResolver.getType(uri)?.lowercase()
        } catch (e: Exception) {
            null
        }

        validateFormat(fileName, mimeType)

        val isPdf = fileName.endsWith(".pdf", ignoreCase = true) || mimeType == "application/pdf"
        val isDocx = fileName.endsWith(".docx", ignoreCase = true) || mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val isTxt = fileName.endsWith(".txt", ignoreCase = true) || mimeType == "text/plain"
        val isMd = fileName.endsWith(".md", ignoreCase = true) || mimeType == "text/markdown" || mimeType == "text/x-markdown"

        val file = java.io.File.createTempFile("studyflow-import-", ".tmp", context.cacheDir)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use { copyLimited(input, MAX_FILE_SIZE_BYTES, it) }
            }
            val (raw,pages,read) = when {
                isPdf -> {
                    val magic = ByteArray(5)
                    require(file.inputStream().use { it.read(magic) } == 5 && String(magic) == "%PDF-") { "Assinatura PDF inválida." }
                    PDDocument.load(file).use { doc ->
                        require(doc.numberOfPages > 0)
                        val count = doc.numberOfPages.coerceAtMost(MAX_PAGES_TO_READ)
                        val text = StringBuilder()
                        val stripper = PDFTextStripper()
                        var page = 0
                        while (page < count && text.length <= MAX_TOTAL_CHARS) {
                            page++
                            stripper.startPage = page
                            stripper.endPage = page
                            text.append(stripper.getText(doc).take(MAX_TOTAL_CHARS+1-text.length))
                        }
                        require(text.isNotBlank()) { "PDF sem texto selecionável. OCR indisponível." }
                        Triple(text.toString(),doc.numberOfPages,page)
                    }
                }
                isDocx -> Triple(file.inputStream().use { extractDocx(it) },null,null)
                isTxt || isMd -> Triple(file.bufferedReader(Charsets.UTF_8).use { readBoundedText(it,MAX_TOTAL_CHARS) },null,null)
                else -> error("Formato não suportado.")
            }
            processExtractedText(raw,pages,read,fileName)
        } finally { file.delete() }
    }

    internal fun extractDocx(input: InputStream): String {
        val output = java.io.ByteArrayOutputStream()
        ZipInputStream(input).use { zip ->
            var remaining = MAX_FILE_SIZE_BYTES
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entries <= 2048) { "DOCX contém entradas demais." }
                val found = entry.name == "word/document.xml"
                remaining -= copyLimited(zip, if (found) minOf(remaining,8L*1024*1024) else remaining, output.takeIf { found })
                if (found) break
            }
        }
        require(output.size() > 0) { "DOCX sem corpo." }
        val parser = android.util.Xml.newPullParser()
        parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(output.toByteArray().inputStream(),"UTF-8")
        val text = StringBuilder()
        while (text.length <= MAX_TOTAL_CHARS) {
            when (parser.nextToken()) {
                org.xmlpull.v1.XmlPullParser.DOCDECL -> error("DTD não permitida.")
                org.xmlpull.v1.XmlPullParser.END_DOCUMENT -> break
                org.xmlpull.v1.XmlPullParser.TEXT, org.xmlpull.v1.XmlPullParser.ENTITY_REF ->
                    text.append(requireNotNull(parser.text).take(MAX_TOTAL_CHARS+1-text.length))
                org.xmlpull.v1.XmlPullParser.END_TAG -> if (parser.name == "p") text.append('\n')
            }
        }
        return text.toString()
    }

    fun isBinaryContent(text: String): Boolean {
        if (text.contains('\u0000')) return true
        var controlChars = 0
        val sample = text.take(2000)
        for (ch in sample) {
            if (ch.isISOControl() && ch != '\n' && ch != '\r' && ch != '\t') {
                controlChars++
            }
        }
        return sample.isNotEmpty() && (controlChars.toDouble() / sample.length > 0.05)
    }
}
