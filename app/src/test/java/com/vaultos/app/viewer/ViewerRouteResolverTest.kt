package com.vaultos.app.viewer

import com.vaultos.app.data.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerRouteResolverTest {
    @Test
    fun routesSupportedFamiliesFromPersistedIdentity() {
        assertEquals(ViewerRoute.IMAGE, ViewerRouteResolver.resolve(item("photo.jpg", "IMAGE", mime = "image/jpeg")))
        assertEquals(ViewerRoute.VIDEO, ViewerRouteResolver.resolve(item("clip.mp4", "VIDEO", mime = "video/mp4")))
        assertEquals(ViewerRoute.AUDIO, ViewerRouteResolver.resolve(item("track.mp3", "AUDIO", mime = "audio/mpeg")))
        assertEquals(ViewerRoute.PDF, ViewerRouteResolver.resolve(item("report.pdf", "DOCUMENT", mime = "application/pdf")))
        assertEquals(ViewerRoute.EXTERNAL_DOCUMENT, ViewerRouteResolver.resolve(item("report.docx", "DOCUMENT", mime = "application/octet-stream")))
        assertEquals(ViewerRoute.TEXT, ViewerRouteResolver.resolve(item("source.kt", "CODE", mime = "text/plain")))
        assertEquals(ViewerRoute.ARCHIVE, ViewerRouteResolver.resolve(item("backup.zip", "ARCHIVE", mime = "application/zip")))
        assertEquals(ViewerRoute.PACKAGE_DETAILS, ViewerRouteResolver.resolve(item("app.apk", "ANDROID_PACKAGE", mime = "application/vnd.android.package-archive")))
    }

    @Test
    fun routesSemanticItemsWithoutUsingDisplayCategories() {
        assertEquals(ViewerRoute.TEXT, ViewerRouteResolver.resolve(item("Selection", null, itemType = "TEXT", category = "Unrelated")))
        assertEquals(ViewerRoute.NOTE, ViewerRouteResolver.resolve(item("Meeting", null, itemType = "NOTE", category = "Unrelated")))
        assertEquals(ViewerRoute.LINK, ViewerRouteResolver.resolve(item("Example", null, itemType = "LINK", preservation = "METADATA_ONLY", canonicalUrl = "https://example.com")))
    }

    @Test
    fun refusesWeakOrConflictingClassificationEvidence() {
        assertEquals(
            ViewerRoute.REVIEW_REQUIRED,
            ViewerRouteResolver.resolve(item("unknown.bin", "UNCLASSIFIED", mime = "application/octet-stream", classification = "NEEDS_REVIEW"))
        )
        assertEquals(
            ViewerRoute.REVIEW_REQUIRED,
            ViewerRouteResolver.resolve(item("photo.jpg", "IMAGE", mime = "video/mp4"))
        )
        assertEquals(
            ViewerRoute.REVIEW_REQUIRED,
            ViewerRouteResolver.resolve(item("photo.jpg", null, mime = "image/jpeg"))
        )
    }

    @Test
    fun refusesItemsWithoutAReadablePreservationReference() {
        assertEquals(
            ViewerRoute.SOURCE_UNAVAILABLE,
            ViewerRouteResolver.resolve(item("photo.jpg", "IMAGE", preservation = "MISSING", archivedPath = null))
        )
        assertEquals(
            ViewerRoute.SOURCE_UNAVAILABLE,
            ViewerRouteResolver.resolve(item("photo.jpg", "IMAGE", preservation = "PRIVATE_COPY", archivedPath = null))
        )
        assertEquals(
            ViewerRoute.SOURCE_UNAVAILABLE,
            ViewerRouteResolver.resolve(item("Example", null, itemType = "LINK", preservation = "METADATA_ONLY", canonicalUrl = null))
        )
    }

    private fun item(
        name: String,
        family: String?,
        mime: String = "application/octet-stream",
        itemType: String = "FILE",
        category: String = "Ignored display label",
        classification: String = "CLASSIFIED",
        preservation: String = "PRIVATE_COPY",
        archivedPath: String? = "/vault/items/$name",
        originalUri: String? = null,
        canonicalUrl: String? = null
    ) = VaultItem(
        id = "test-$name",
        name = name,
        mimeType = mime,
        category = category,
        source = "test",
        originalUri = originalUri,
        archivedPath = archivedPath,
        sizeBytes = 10L,
        sha256 = "0123456789abcdef",
        createdAt = 1L,
        modifiedAt = 1L,
        isArchived = archivedPath != null,
        itemType = itemType,
        fileFamily = family,
        classificationState = classification,
        classificationEvidence = "test",
        classifierVersion = "test",
        preservationState = preservation,
        canonicalUrl = canonicalUrl
    )
}
