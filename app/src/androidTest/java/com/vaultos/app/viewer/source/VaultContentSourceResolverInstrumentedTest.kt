package com.vaultos.app.viewer.source

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.vaultos.app.data.VaultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class VaultContentSourceResolverInstrumentedTest {
    private lateinit var context: Context
    private lateinit var vaultRoot: File
    private lateinit var resolver: VaultContentSourceResolver

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        vaultRoot = File(context.cacheDir, "phase0-vault").apply {
            deleteRecursively()
            mkdirs()
        }
        resolver = VaultContentSourceResolver(context, vaultRoot)
        File(context.cacheDir, "phase0-provider-source.txt").writeText("VaultOS provider fixture")
    }

    @Test
    fun opensAuthorizedContentUriThroughContentResolver() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/readable")
        val source = resolver.resolve(item(originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
        assertTrue(source is ContentSourceResolution.ContentProvider)

        val opened = resolver.openInputStream(source)
        assertTrue(opened is SourceReadResult.Opened)
        val value = (opened as SourceReadResult.Opened).stream.bufferedReader().use { it.readText() }
        assertEquals("VaultOS provider fixture", value)
    }

    @Test
    fun reportsRevokedProviderAccessSeparately() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/revoked")
        val source = resolver.resolve(item(originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
        assertTrue(source is ContentSourceResolution.ContentProvider)
        assertTrue(resolver.openInputStream(source) is SourceReadResult.PermissionRevoked)
    }

    @Test
    fun resolvesPrivateCopiesOnlyInsideVaultRoot() {
        val payload = File(vaultRoot, "image.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val safe = resolver.resolve(item(archivedPath = payload.absolutePath, originalUri = null))
        assertTrue(safe is ContentSourceResolution.PrivateCopy)

        val outside = File(context.cacheDir, "outside-vault.bin").apply { writeBytes(byteArrayOf(4)) }
        val traversal = File(vaultRoot, "../outside-vault.bin").path
        assertTrue(resolver.resolve(item(archivedPath = traversal, originalUri = null)) is ContentSourceResolution.Unsafe)

        val link = File(vaultRoot, "escape")
        try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
        } catch (failure: Throwable) {
            assumeNoException(failure)
        }
        assertTrue(resolver.resolve(item(archivedPath = link.absolutePath, originalUri = null)) is ContentSourceResolution.Unsafe)
    }

    @Test
    fun rejectsMissingPrivateCopyInsteadOfSilentlyFallingBackToOriginal() {
        val source = resolver.resolve(
            item(
                archivedPath = File(vaultRoot, "missing.mp4").absolutePath,
                originalUri = "content://com.vaultos.app.testcontent/readable"
            )
        )
        assertTrue(source is ContentSourceResolution.Missing)
    }

    @Test
    fun readsValidatedDeviceFileReferenceAndRejectsUnsupportedSchemes() {
        val deviceFile = File(context.cacheDir, "device-reference.txt").apply { writeText("device bytes") }
        val device = resolver.resolve(
            item(
                archivedPath = null,
                originalUri = Uri.fromFile(deviceFile).toString(),
                preservation = "DEVICE_REFERENCE"
            )
        )
        assertTrue(device is ContentSourceResolution.DeviceFile)
        val opened = resolver.openInputStream(device) as SourceReadResult.Opened
        assertEquals("device bytes", opened.stream.bufferedReader().use { it.readText() })

        val remote = resolver.resolve(
            item(archivedPath = null, originalUri = "https://example.com/video.mp4", preservation = "DEVICE_REFERENCE")
        )
        assertTrue(remote is ContentSourceResolution.Unsupported)
    }

    @Test
    fun metadataOnlyItemsNeverResolveAsMediaPayloads() {
        val source = resolver.resolve(
            item(
                archivedPath = null,
                originalUri = "https://example.com/video.mp4",
                preservation = "METADATA_ONLY",
                itemType = "LINK"
            )
        )
        assertTrue(source is ContentSourceResolution.MetadataOnly)
        assertFalse(source is ContentSourceResolution.ContentProvider)
    }

    private fun item(
        archivedPath: String? = File(vaultRoot, "image.jpg").absolutePath,
        originalUri: String? = null,
        preservation: String = "PRIVATE_COPY",
        itemType: String = "FILE"
    ) = VaultItem(
        id = "phase0-test",
        name = "image.jpg",
        mimeType = "image/jpeg",
        category = "Images",
        source = "instrumentation",
        originalUri = originalUri,
        archivedPath = archivedPath,
        sizeBytes = 3L,
        sha256 = null,
        createdAt = 1L,
        modifiedAt = 1L,
        isArchived = archivedPath != null,
        itemType = itemType,
        fileFamily = if (itemType == "FILE") "IMAGE" else null,
        classificationState = "CLASSIFIED",
        classificationEvidence = "instrumentation",
        classifierVersion = "test",
        preservationState = preservation
    )
}
