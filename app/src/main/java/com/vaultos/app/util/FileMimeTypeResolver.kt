package com.vaultos.app.util

import java.util.Locale

/**
 * Resolves the MIME type used for Android open/share intents.
 *
 * Content providers sometimes report application/octet-stream (or no type)
 * even when a filename extension gives a reliable common format. Keep the
 * provider's specific MIME type, but recover a concrete type from known
 * extensions when the provider gives only a generic one.
 */
object FileMimeTypeResolver {
    private val byExtension = mapOf(
        // Images
        "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "png" to "image/png",
        "gif" to "image/gif", "webp" to "image/webp", "heic" to "image/heic",
        "heif" to "image/heif", "bmp" to "image/bmp", "tif" to "image/tiff",
        "tiff" to "image/tiff", "svg" to "image/svg+xml", "avif" to "image/avif",
        // Video
        "mp4" to "video/mp4", "m4v" to "video/x-m4v", "mov" to "video/quicktime",
        "mkv" to "video/x-matroska", "webm" to "video/webm", "avi" to "video/x-msvideo",
        "3gp" to "video/3gpp", "mpeg" to "video/mpeg", "mpg" to "video/mpeg",
        // Audio
        "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "aac" to "audio/aac",
        "wav" to "audio/wav", "flac" to "audio/flac", "ogg" to "audio/ogg",
        "opus" to "audio/opus", "wma" to "audio/x-ms-wma", "mid" to "audio/midi",
        "midi" to "audio/midi",
        // Documents
        "pdf" to "application/pdf", "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "odt" to "application/vnd.oasis.opendocument.text", "rtf" to "application/rtf",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "epub" to "application/epub+zip", "csv" to "text/csv",
        // Archives and packages
        "zip" to "application/zip", "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar", "tar" to "application/x-tar",
        "gz" to "application/gzip", "bz2" to "application/x-bzip2",
        "xz" to "application/x-xz", "apk" to "application/vnd.android.package-archive",
        // Text and source formats
        "txt" to "text/plain", "log" to "text/plain", "text" to "text/plain",
        "md" to "text/markdown", "html" to "text/html", "htm" to "text/html",
        "xml" to "application/xml", "json" to "application/json", "css" to "text/css",
        "js" to "text/javascript", "jsx" to "text/javascript", "ts" to "text/typescript",
        "tsx" to "text/typescript", "yml" to "text/yaml", "yaml" to "text/yaml",
        "sql" to "application/sql", "sh" to "application/x-sh"
    )

    private val genericTypes = setOf(
        "application/octet-stream",
        "binary/octet-stream",
        "application/x-unknown",
        "application/unknown",
        "*/*"
    )

    fun resolve(fileName: String, declaredMimeType: String?, isText: Boolean = false): String {
        if (isText) return "text/plain"
        val declared = declaredMimeType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
        if (declared != null && declared !in genericTypes) return declared

        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return byExtension[extension] ?: declared ?: "application/octet-stream"
    }
}
