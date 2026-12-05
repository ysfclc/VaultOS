package com.vaultos.app.viewer.source

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.vaultos.app.data.VaultItem
import com.vaultos.app.viewer.ViewerLaunchResolver
import com.vaultos.app.viewer.ViewerLaunchResult
import com.vaultos.app.viewer.ViewerRoute
import com.vaultos.app.viewer.statusLabel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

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
    }

    @Test
    fun opensAuthorizedContentUriThroughContentResolver() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/readable")
        val source = resolver.resolve(item(archivedPath = null, originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
        assertTrue(source is ContentSourceResolution.ContentProvider)

        val opened = resolver.openInputStream(source)
        assertTrue(opened is SourceReadResult.Opened)
        val value = (opened as SourceReadResult.Opened).stream.bufferedReader().use { it.readText() }
        assertEquals("VaultOS provider fixture", value)
    }


    @Test
    fun opensSeekableContentProviderDescriptorForDocumentRenderers() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/readable")
        val source = resolver.resolve(item(archivedPath = null, originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
        val opened = resolver.openFileDescriptor(source)
        assertTrue(opened is SourceDescriptorResult.Opened)
        val value = ParcelFileDescriptor.AutoCloseInputStream((opened as SourceDescriptorResult.Opened).descriptor)
            .bufferedReader()
            .use { it.readText() }
        assertEquals("VaultOS provider fixture", value)
    }

    @Test
    fun rejectsNonSeekableProviderDescriptors() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/pipe")
        val source = resolver.resolve(item(archivedPath = null, originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
        val opened = resolver.openFileDescriptor(source)
        assertTrue(opened is SourceDescriptorResult.Unsupported)
    }

    @Test
    fun reportsRevokedProviderAccessSeparately() {
        val uri = Uri.parse("content://com.vaultos.app.testcontent/revoked")
        val source = resolver.resolve(item(archivedPath = null, originalUri = uri.toString(), preservation = "DEVICE_REFERENCE"))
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


    @Test
    fun rejectsArchivedPathWhosePreservationStateClaimsDeviceReference() {
        val payload = File(vaultRoot, "image.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val source = resolver.resolve(
            item(
                archivedPath = payload.absolutePath,
                originalUri = Uri.fromFile(payload).toString(),
                preservation = "DEVICE_REFERENCE"
            )
        )
        assertTrue(source is ContentSourceResolution.Unsafe)
    }

    @Test
    fun verifiesPrivateCopyLengthAndHashOnlyWhenRequested() {
        val payload = File(vaultRoot, "verified.bin").apply { writeText("preserved bytes") }
        val bytes = payload.readBytes()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val record = item(archivedPath = payload.absolutePath).copy(
            name = payload.name,
            sizeBytes = bytes.size.toLong(),
            sha256 = hash
        )
        val source = resolver.resolve(record)
        assertEquals(IntegrityVerification.VERIFIED, resolver.verifyIntegrity(record, source))
        val changedRecord = record.copy(sizeBytes = bytes.size.toLong() + 1L)
        assertEquals(IntegrityVerification.MISMATCH, resolver.verifyIntegrity(changedRecord, source))
    }

    @Test
    fun rejectsRemoteAuthorityOnFileUris() {
        val source = resolver.resolve(
            item(
                archivedPath = null,
                originalUri = "file://remote-host/tmp/file.txt",
                preservation = "DEVICE_REFERENCE"
            )
        )
        assertTrue(source is ContentSourceResolution.Unsafe)

        val relative = resolver.resolve(
            item(
                archivedPath = null,
                originalUri = "file:relative.txt",
                preservation = "DEVICE_REFERENCE"
            )
        )
        assertTrue(relative is ContentSourceResolution.Unsafe)
    }


    @Test
    fun buildsOpenHandoffWithResolvedMimeAndReadGrant() {
        val managedRoot = File(context.filesDir, "vault").apply { mkdirs() }
        val payload = File(managedRoot, "phase0-photo.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val record = item(archivedPath = payload.absolutePath).copy(name = "photo.jpg", mimeType = "image/jpeg")
        val result = VaultExternalHandoff(context).open(record)
        assertTrue(result is ExternalHandoffResult.Ready)
        val intent = (result as ExternalHandoffResult.Ready).intent
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("image/jpeg", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("content", intent.data?.scheme)
    }

    @Test
    fun buildsShareHandoffWithoutReadingOrShorteningText() {
        val managedRoot = File(context.filesDir, "vault").apply { mkdirs() }
        val payload = File(managedRoot, "phase0-note.txt").apply { writeText("complete note body") }
        val record = item(archivedPath = payload.absolutePath).copy(
            name = "note.txt",
            mimeType = "text/plain",
            itemType = "NOTE"
        )
        val result = VaultExternalHandoff(context).share(record)
        assertTrue(result is ExternalHandoffResult.Ready)
        val intent = (result as ExternalHandoffResult.Ready).intent
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("text/plain", intent.type)
        assertTrue(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) != null)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }


    @Test
    fun sharesCodeFilesAsTextEvenWhenExtensionHasNoMimeMapping() {
        val managedRoot = File(context.filesDir, "vault").apply { mkdirs() }
        val payload = File(managedRoot, "phase0-source.kt").apply { writeText("fun main() {}") }
        val record = item(archivedPath = payload.absolutePath).copy(
            name = "source.kt",
            mimeType = "application/octet-stream",
            fileFamily = "CODE"
        )
        val result = VaultExternalHandoff(context).share(record)
        assertTrue(result is ExternalHandoffResult.Ready)
        assertEquals("text/plain", (result as ExternalHandoffResult.Ready).intent.type)
    }

    @Test
    fun refusesExternalHandoffForUnsafePrivatePath() {
        val outside = File(context.cacheDir, "not-in-vault.bin").apply { writeText("outside") }
        val record = item(archivedPath = outside.absolutePath)
        assertTrue(VaultExternalHandoff(context).open(record) is ExternalHandoffResult.Unavailable)
    }


    @Test
    fun readingPreservedPayloadDoesNotMutateBytesOrItemProvenance() {
        val payload = File(vaultRoot, "immutable.bin").apply { writeText("original payload bytes") }
        val before = payload.readBytes()
        val record = item(archivedPath = payload.absolutePath).copy(
            sizeBytes = before.size.toLong(),
            sha256 = MessageDigest.getInstance("SHA-256").digest(before).joinToString("") { "%02x".format(it) }
        )
        val originalRecord = record.copy()
        val source = resolver.resolve(record)
        val opened = resolver.openInputStream(source) as SourceReadResult.Opened
        opened.stream.use { it.readBytes() }
        assertArrayEquals(before, payload.readBytes())
        assertEquals(originalRecord, record)
    }

    @Test
    fun viewerLaunchContractCarriesResolvedPrivateSourceAndSemanticRoute() {
        val payload = File(context.filesDir, "vault/launch-photo.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val record = item(archivedPath = payload.absolutePath).copy(
            name = "launch-photo.jpg",
            mimeType = "image/jpeg"
        )
        val source = resolver.resolve(record)
        val result = ViewerLaunchResolver.resolve(record, source)

        assertTrue(result is ViewerLaunchResult.Ready)
        assertEquals(ViewerRoute.IMAGE, result.route)
        assertTrue(result.source is ContentSourceResolution.PrivateCopy)
        assertEquals("Preserved private copy · stored in VaultOS", result.statusLabel())
    }

    @Test
    fun viewerLaunchContractAllowsMetadataOnlyLinksWithoutInventingPayload() {
        val record = item(
            archivedPath = null,
            originalUri = null,
            preservation = "METADATA_ONLY",
            itemType = "LINK"
        ).copy(canonicalUrl = "https://example.com")
        val source = resolver.resolve(record)
        val result = ViewerLaunchResolver.resolve(record, source)

        assertTrue(result is ViewerLaunchResult.Ready)
        assertEquals(ViewerRoute.LINK, result.route)
        assertTrue(result.source is ContentSourceResolution.MetadataOnly)
        assertEquals("Metadata only · no local payload", result.statusLabel())
    }

    @Test
    fun viewerLaunchContractSeparatesReviewUnsafeAndMissingStates() {
        val reviewPayload = File(context.filesDir, "vault/review-photo.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val reviewItem = item(archivedPath = reviewPayload.absolutePath).copy(
            classificationState = "NEEDS_REVIEW"
        )
        val reviewSource = resolver.resolve(reviewItem)
        val review = ViewerLaunchResolver.resolve(reviewItem, reviewSource)
        assertTrue(review is ViewerLaunchResult.ReviewRequired)
        assertTrue(review.statusLabel().contains("Needs review"))

        val outside = File(context.cacheDir, "outside-launch-source.bin").apply { writeText("outside") }
        val unsafeItem = item(archivedPath = outside.absolutePath)
        val unsafe = ViewerLaunchResolver.resolve(unsafeItem, resolver.resolve(unsafeItem))
        assertTrue(unsafe is ViewerLaunchResult.Blocked)
        assertTrue(unsafe.statusLabel().contains("Blocked as unsafe"))

        val missingItem = item(archivedPath = File(vaultRoot, "missing-launch-source.jpg").absolutePath)
        val missing = ViewerLaunchResolver.resolve(missingItem, resolver.resolve(missingItem))
        assertTrue(missing is ViewerLaunchResult.Unavailable)
        assertTrue(missing.statusLabel().contains("Source unavailable"))
    }

    @Test
    fun malformedContentUriProducesTypedMissingOrFailureResult() {
        val source = resolver.resolve(
            item(
                archivedPath = null,
                originalUri = "content:/missing-authority",
                preservation = "DEVICE_REFERENCE"
            )
        )
        assertTrue(source is ContentSourceResolution.ContentProvider)
        val result = resolver.openInputStream(source)
        assertTrue(result is SourceReadResult.Missing || result is SourceReadResult.Failed)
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
