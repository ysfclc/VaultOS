package com.vaultos.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FileMimeTypeResolverTest {
    @Test
    fun resolvesCommonImagesWhenProviderReturnsGenericMime() {
        assertEquals("image/jpeg", FileMimeTypeResolver.resolve("photo.jpg", "application/octet-stream"))
        assertEquals("image/png", FileMimeTypeResolver.resolve("photo.png", null))
    }

    @Test
    fun resolvesVideoAndAudioTypesForExternalPlayers() {
        assertEquals("video/mp4", FileMimeTypeResolver.resolve("clip.mp4", "application/octet-stream"))
        assertEquals("video/x-matroska", FileMimeTypeResolver.resolve("clip.mkv", null))
        assertEquals("audio/mpeg", FileMimeTypeResolver.resolve("song.mp3", "binary/octet-stream"))
    }

    @Test
    fun resolvesDocumentsArchivesAndPackages() {
        assertEquals("application/pdf", FileMimeTypeResolver.resolve("report.pdf", null))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            FileMimeTypeResolver.resolve("report.docx", "application/octet-stream")
        )
        assertEquals("application/zip", FileMimeTypeResolver.resolve("backup.zip", null))
        assertEquals("application/vnd.android.package-archive", FileMimeTypeResolver.resolve("app.apk", null))
    }

    @Test
    fun keepsSpecificProviderMimeTypeEvenWhenExtensionDiffers() {
        assertEquals("image/webp", FileMimeTypeResolver.resolve("asset.bin", "image/webp"))
    }

    @Test
    fun preservesUnknownTypesAndForcesExplicitTextToPlainText() {
        assertEquals("application/octet-stream", FileMimeTypeResolver.resolve("opaque.unknown", null))
        assertEquals("text/plain", FileMimeTypeResolver.resolve("selection.html", "text/html", isText = true))
    }
}
