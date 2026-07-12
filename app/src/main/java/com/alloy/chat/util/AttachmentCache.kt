package com.alloy.chat.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.net.URLConnection
import java.util.Locale
import java.util.UUID

fun Context.cacheAttachmentForChat(sourceUri: Uri): String {
    val name = resolveChatAttachmentName(sourceUri)
    val mime = resolveChatAttachmentMime(sourceUri, name)
    val extension = name.substringAfterLast('.', "")
        .takeIf { it.length in 1..8 && it.all { ch -> ch.isLetterOrDigit() } }
        ?: mimeToExtension(mime)
        ?: "bin"
    val dir = File(filesDir, "chat_attachments").apply { mkdirs() }
    val file = File(dir, "${System.currentTimeMillis()}-${UUID.randomUUID()}.$extension")
    contentResolver.openInputStream(sourceUri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    } ?: error("无法读取附件")
    return Uri.fromFile(file).toString()
}

fun Context.resolveChatAttachmentName(uri: Uri): String {
    if (uri.scheme == "file") {
        return File(uri.path.orEmpty()).name.ifBlank { "附件" }
    }
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) {
            return cursor.getString(index).orEmpty().ifBlank { uri.lastPathSegment ?: "附件" }
        }
    }
    return uri.lastPathSegment ?: "附件"
}

fun Context.resolveChatAttachmentMime(uri: Uri, name: String = resolveChatAttachmentName(uri)): String {
    val resolverType = runCatching { contentResolver.getType(uri) }.getOrNull()
        ?.lowercase(Locale.ROOT)
        ?.takeUnless { it == "application/octet-stream" }
    if (!resolverType.isNullOrBlank()) return resolverType

    if (uri.scheme == "file") {
        val file = File(uri.path.orEmpty())
        guessMimeFromHeader(file)?.let { return it }
    }

    val lowerName = name.lowercase(Locale.ROOT)
    return when {
        lowerName.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        lowerName.endsWith(".pdf") -> "application/pdf"
        lowerName.endsWith(".txt") -> "text/plain"
        lowerName.endsWith(".md") -> "text/markdown"
        lowerName.endsWith(".csv") -> "text/csv"
        lowerName.endsWith(".json") -> "application/json"
        lowerName.endsWith(".xml") -> "application/xml"
        lowerName.endsWith(".html") || lowerName.endsWith(".htm") -> "text/html"
        else -> URLConnection.guessContentTypeFromName(name)?.lowercase(Locale.ROOT)
            ?: "application/octet-stream"
    }
}

private fun guessMimeFromHeader(file: File): String? = runCatching {
    if (!file.exists() || file.length() < 8) return@runCatching null
    file.inputStream().use { input ->
        val bytes = ByteArray(16)
        val read = input.read(bytes)
        when {
            read >= 12 && bytes.copyOfRange(4, 12).toString(Charsets.US_ASCII).startsWith("ftypheic") -> "image/heic"
            read >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
            read >= 8 && bytes.copyOfRange(0, 8).contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) -> "image/png"
            read >= 12 && bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
                bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WEBP" -> "image/webp"
            read >= 6 && bytes.copyOfRange(0, 6).toString(Charsets.US_ASCII).let { it == "GIF89a" || it == "GIF87a" } -> "image/gif"
            else -> null
        }
    }
}.getOrNull()

private fun mimeToExtension(mime: String): String? = when (mime.lowercase(Locale.ROOT)) {
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/webp" -> "webp"
    "image/gif" -> "gif"
    "image/heic" -> "heic"
    "application/pdf" -> "pdf"
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
    "text/plain" -> "txt"
    "text/markdown" -> "md"
    "text/csv" -> "csv"
    "application/json" -> "json"
    "application/xml" -> "xml"
    "text/html" -> "html"
    else -> null
}
