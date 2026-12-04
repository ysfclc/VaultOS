package com.vaultos.app.util

/**
 * Deterministic, offline technical classification for file assets.
 * Unknown or conflicting evidence is retained for human review.
 */
data class FileClassification(
    val family: String,
    val state: String,
    val evidence: String,
    val version: String = FileClassifier.VERSION
) {
    val category: String get() = when (family) {
        "IMAGE" -> "Images"
        "VIDEO" -> "Videos"
        "AUDIO" -> "Audio"
        "DOCUMENT" -> "Documents"
        "ARCHIVE" -> "Archives"
        "CODE" -> "Code"
        "TEXT_FILE" -> "Text"
        "ANDROID_PACKAGE" -> "Apps & APKs"
        else -> "Unclassified"
    }
}

object FileClassifier {
    const val VERSION = "2"
    private val imageExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "tif", "tiff", "svg", "avif")
    private val videoExtensions = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp", "m4v", "mpeg", "mpg")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "mid", "midi")
    private val documentExtensions = setOf("pdf", "doc", "docx", "odt", "rtf", "xls", "xlsx", "ppt", "pptx", "epub", "csv")
    private val archiveExtensions = setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz", "tgz")
    private val codeExtensions = setOf("kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "json", "xml", "html", "htm", "css", "yml", "yaml", "sh", "sql", "gradle", "toml", "properties", "md", "ipynb", "c", "h", "cpp", "hpp", "rs", "go", "swift", "dart")
    private val textExtensions = setOf("txt", "log", "text", "ini", "cfg", "conf")
    private val packageExtensions = setOf("apk", "aab", "apks", "xapk")

    fun classifyDetailed(name: String, mimeType: String?, isText: Boolean = false): FileClassification {
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = mimeType.orEmpty().substringBefore(';').trim().lowercase()
        val byExtension = extensionFamily(ext)
        val byMime = mimeFamily(mime)
        val evidence = "extension=" + ext.ifBlank { "none" } + ";mime=" + mime.ifBlank { "none" }

        if (byExtension != null && byMime != null && !compatible(byExtension, byMime)) {
            return FileClassification("UNCLASSIFIED", "NEEDS_REVIEW", evidence + ";conflict=" + byExtension + "/" + byMime)
        }
        val family = byExtension ?: byMime ?: if (isText) "TEXT_FILE" else "UNCLASSIFIED"
        val state = if (family == "UNCLASSIFIED") "NEEDS_REVIEW" else "CLASSIFIED"
        val reason = when {
            byExtension != null && byMime != null -> "extension-and-mime"
            byExtension != null -> "extension"
            byMime != null -> "mime"
            isText -> "explicit-text"
            else -> "no-reliable-evidence"
        }
        return FileClassification(family, state, evidence + ";decision=" + reason)
    }

    /** Compatibility display category for existing call sites. Persist detailed metadata alongside it. */
    fun classify(name: String, mimeType: String, isText: Boolean = false): String =
        classifyDetailed(name, mimeType, isText).category

    private fun extensionFamily(ext: String): String? = when {
        ext in packageExtensions -> "ANDROID_PACKAGE"
        ext in imageExtensions -> "IMAGE"
        ext in videoExtensions -> "VIDEO"
        ext in audioExtensions -> "AUDIO"
        ext in documentExtensions -> "DOCUMENT"
        ext in archiveExtensions -> "ARCHIVE"
        ext in codeExtensions -> "CODE"
        ext in textExtensions -> "TEXT_FILE"
        else -> null
    }

    private fun mimeFamily(mime: String): String? = when {
        mime == "application/vnd.android.package-archive" -> "ANDROID_PACKAGE"
        mime.startsWith("image/") -> "IMAGE"
        mime.startsWith("video/") -> "VIDEO"
        mime.startsWith("audio/") -> "AUDIO"
        mime == "application/pdf" || mime.contains("msword") || mime.contains("officedocument") ||
            mime == "application/rtf" || mime == "application/epub+zip" || mime == "text/csv" -> "DOCUMENT"
        mime == "application/zip" || mime == "application/x-7z-compressed" || mime == "application/vnd.rar" ||
            mime == "application/x-tar" || mime == "application/gzip" || mime == "application/x-bzip2" ||
            mime == "application/x-xz" -> "ARCHIVE"
        mime == "application/json" || mime == "application/xml" || mime == "text/html" ||
            mime == "text/css" || mime == "application/javascript" -> "CODE"
        mime.startsWith("text/") -> "TEXT_FILE"
        else -> null
    }

    private fun compatible(extension: String, mime: String): Boolean =
        extension == mime || (extension == "CODE" && mime == "TEXT_FILE") ||
            (extension == "TEXT_FILE" && mime == "CODE")

    fun safeFileName(name: String): String = name
        .replace(Regex("[/\\\\\\u0000-\\u001f]"), "_")
        .trim()
        .take(180)
        .ifBlank { "Imported_${System.currentTimeMillis()}" }
}
