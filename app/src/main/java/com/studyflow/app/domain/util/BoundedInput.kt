package com.studyflow.app.domain.util

internal fun copyLimited(input: java.io.InputStream,maxBytes: Long,output: java.io.OutputStream? = null): Long {
    require(maxBytes >= 0)
    var count = 0L
    val buffer = ByteArray(8192)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) return count
        count += read
        require(count <= maxBytes) { "Documento ou conteúdo descompactado excede o limite de leitura." }
        output?.write(buffer,0,read)
    }
}

internal fun readBoundedText(reader: java.io.Reader,limit: Int): String {
    val result = StringBuilder()
    val buffer = CharArray(4096)
    while (result.length <= limit) {
        val n = reader.read(buffer,0,minOf(buffer.size,limit+1-result.length))
        if (n < 0) break
        result.append(buffer,0,n)
    }
    return result.toString()
}
