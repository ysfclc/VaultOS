package com.vaultos.app.viewer

import com.vaultos.app.data.VaultItem
import com.vaultos.app.util.FileClassifier
import com.vaultos.app.util.FileMimeTypeResolver

/**
 * Product-level destination for an item. This is deliberately independent of
 * UI labels and Android rendering classes so routing can be tested on the JVM.
 */
enum class ViewerRoute {
    IMAGE,
    VIDEO,
    AUDIO,
    PDF,
    TEXT,
    NOTE,
    LINK,
    ARCHIVE,
    PACKAGE_DETAILS,
    EXTERNAL_DOCUMENT,
    REVIEW_REQUIRED,
    SOURCE_UNAVAILABLE
}

object ViewerRouteResolver {
    fun resolve(item: VaultItem): ViewerRoute {
        val itemType = item.itemType.uppercase()
        val preservation = item.preservationState.uppercase()

        when (itemType) {
            "TEXT" -> return if (hasReadableSource(item, preservation)) ViewerRoute.TEXT else ViewerRoute.SOURCE_UNAVAILABLE
            "NOTE" -> return if (hasReadableSource(item, preservation)) ViewerRoute.NOTE else ViewerRoute.SOURCE_UNAVAILABLE
            "LINK" -> return if (preservation == "METADATA_ONLY" && !item.canonicalUrl.isNullOrBlank()) {
                ViewerRoute.LINK
            } else {
                ViewerRoute.SOURCE_UNAVAILABLE
            }
            "FILE" -> Unit
            else -> return ViewerRoute.REVIEW_REQUIRED
        }

        if (!hasReadableSource(item, preservation)) return ViewerRoute.SOURCE_UNAVAILABLE
        val family = item.fileFamily?.uppercase()
        if (item.classificationState.equals("NEEDS_REVIEW", ignoreCase = true) ||
            item.classificationState.equals("UNCLASSIFIED", ignoreCase = true) ||
            family.isNullOrBlank() || family == "UNCLASSIFIED"
        ) return ViewerRoute.REVIEW_REQUIRED

        val mime = FileMimeTypeResolver.resolve(item.name, item.mimeType)
        val evidence = FileClassifier.classifyDetailed(item.name, mime)
        if (evidence.state == "NEEDS_REVIEW" ||
            (evidence.family != "UNCLASSIFIED" && evidence.family != family)
        ) return ViewerRoute.REVIEW_REQUIRED

        return when (family) {
            "IMAGE" -> ViewerRoute.IMAGE
            "VIDEO" -> ViewerRoute.VIDEO
            "AUDIO" -> ViewerRoute.AUDIO
            "DOCUMENT" -> if (mime.equals("application/pdf", ignoreCase = true)) {
                ViewerRoute.PDF
            } else {
                ViewerRoute.EXTERNAL_DOCUMENT
            }
            "CODE", "TEXT_FILE" -> ViewerRoute.TEXT
            "ARCHIVE" -> ViewerRoute.ARCHIVE
            "ANDROID_PACKAGE" -> ViewerRoute.PACKAGE_DETAILS
            else -> ViewerRoute.REVIEW_REQUIRED
        }
    }

    private fun hasReadableSource(item: VaultItem, preservation: String): Boolean = when (preservation) {
        "PRIVATE_COPY" -> !item.archivedPath.isNullOrBlank()
        "DEVICE_REFERENCE" -> !item.originalUri.isNullOrBlank()
        "METADATA_ONLY" -> item.itemType.equals("LINK", ignoreCase = true)
        else -> false
    }
}
