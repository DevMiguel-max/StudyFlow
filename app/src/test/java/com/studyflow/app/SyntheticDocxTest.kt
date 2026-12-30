package com.studyflow.app

import com.studyflow.app.domain.util.DocumentTextExtractor
import org.junit.Assert.*
import org.junit.Test
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.io.ByteArrayOutputStream

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class SyntheticDocxTest {
    private fun extract(content: String): String {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use {
            it.putNextEntry(ZipEntry("word/document.xml"))
            it.write(content.toByteArray())
            it.closeEntry()
        }
        return DocumentTextExtractor.extractDocx(bytes.toByteArray().inputStream())
    }
    @Test fun preservesMultibyteText() {
        val body = "ação e educação ".repeat(500)
        assertTrue(extract("<document><p><t>$body</t></p></document>").contains(body))
    }
    @Test fun rejectsDoctype() {
        assertTrue(runCatching { extract("<!DOCTYPE document><document>texto</document>") }.isFailure)
    }
}
