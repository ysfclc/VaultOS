package com.vaultos.app.viewer.source

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.core.content.FileProvider
import com.vaultos.app.data.VaultItem
import com.vaultos.app.util.FileMimeTypeResolver
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

sealed interface ContentSourceResolution {
    data class PrivateCopy(val file: File) : ContentSourceResolution
    data class ContentProvider(val uri: Uri) : ContentSourceResolution
    data class DeviceFile(val file: File) : ContentSourceResolution
    data class MetadataOnly(val reason: String) : ContentSourceResolution
    data class Missing(val reason: String) : ContentSourceResolution
    data class Unsafe(val reason: String) : ContentSourceResolution
    data class Unsupported(val scheme: String?) : ContentSourceResolution
}

sealed interface SourceReadResult {
    data class Opened(val stream: InputStream) : SourceReadResult
    data class PermissionRevoked(val reason: String? = null) : SourceReadResult
    data class Missing(val reason: String? = null) : SourceReadResult
    data class Unsupported(val reason: String) : SourceReadResult
    data class Unsafe(val reason: String) : SourceReadResult
    data class Failed(val reason: String? = null) : SourceReadResult
}

sealed interface SourceDescriptorResult {
    data class Opened(val descriptor: ParcelFileDescriptor) : SourceDescriptorResult
    data class PermissionRevoked(val reason: String? = null) : SourceDescriptorResult
    data class Missing(val reason: String? = null) : SourceDescriptorResult
    data class Unsafe(val reason: String) : SourceDescriptorResult
    data class Unsupported(val reason: String) : SourceDescriptorResult
    data class Failed(val reason: String? = null) : SourceDescriptorResult
}

sealed interface ExternalUriResult {
    data class Ready(val uri: Uri) : ExternalUriResult
    data class Unavailable(val reason: String) : ExternalUriResult
}

enum class IntegrityVerification {
    VERIFIED,
    LENGTH_ONLY,
    MISMATCH,
    NOT_RECORDED,
    UNREADABLE
}

sealed interface ExternalHandoffResult {
    data class Ready(val intent: Intent, val chooserTitle: String) : ExternalHandoffResult
    data class Unavailable(val reason: String) : ExternalHandoffResult
}

/** Builds explicit Android handoffs only after the source has passed resolution. */
class VaultExternalHandoff(context: Context) {
    private val resolver = VaultContentSourceResolver(context)

    fun open(item: VaultItem): ExternalHandoffResult {
        val uri = when (val result = resolver.externalUri(resolver.resolve(item))) {
            is ExternalUriResult.Ready -> result.uri
            is ExternalUriResult.Unavailable -> return ExternalHandoffResult.Unavailable(result.reason)
        }
        val mime = resolvedMime(item)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return ExternalHandoffResult.Ready(intent, "Open with")
    }

    private fun resolvedMime(item: VaultItem): String {
        val mime = FileMimeTypeResolver.resolve(item.name, item.mimeType, item.itemType == "TEXT")
        return if (mime == "application/octet-stream" &&
            (item.fileFamily == "CODE" || item.fileFamily == "TEXT_FILE")
        ) "text/plain" else mime
    }

    fun share(item: VaultItem): ExternalHandoffResult {
        val uri = when (val result = resolver.externalUri(resolver.resolve(item))) {
            is ExternalUriResult.Ready -> result.uri
            is ExternalUriResult.Unavailable -> return ExternalHandoffResult.Unavailable(result.reason)
        }
        val isText = item.itemType == "TEXT" || item.itemType == "NOTE" ||
            item.fileFamily == "CODE" || item.fileFamily == "TEXT_FILE"
        val mime = if (isText) "text/plain" else resolvedMime(item)
        val intent = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return ExternalHandoffResult.Ready(intent, if (isText) "Share text" else "Share file")
    }
}

/**
 * Resolves the bytes behind a VaultItem without treating every URI as a path.
 *
 * The vault root is an explicit trust boundary for managed copies. Device
 * references are validated as readable regular files but are never described
 * as preserved private copies.
 */
class VaultContentSourceResolver(
    private val context: Context,
    private val vaultRoot: File = File(context.filesDir, "vault")
) {
    fun resolve(item: VaultItem): ContentSourceResolution {
        val itemType = item.itemType.uppercase()
        val preservation = item.preservationState.uppercase()

        if (itemType == "LINK" || preservation == "METADATA_ONLY") {
            return ContentSourceResolution.MetadataOnly("This item stores metadata or a link, not a local payload")
        }

        val archivedPath = item.archivedPath?.takeIf { it.isNotBlank() }
        if (archivedPath != null) {
            if (preservation != "PRIVATE_COPY") {
                return ContentSourceResolution.Unsafe("An archived path conflicts with preservation state $preservation")
            }
            return resolvePrivateCopy(archivedPath)
        }
        if (preservation == "PRIVATE_COPY") {
            return ContentSourceResolution.Missing("The preserved copy has no stored file path")
        }
        if (preservation == "MISSING") {
            return ContentSourceResolution.Missing("The original payload is marked missing")
        }

        val rawUri = item.originalUri?.takeIf { it.isNotBlank() }
            ?: return ContentSourceResolution.Missing("No readable payload source is recorded")
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull()
            ?: return ContentSourceResolution.Unsupported(null)

        return when (uri.scheme?.lowercase()) {
            "content" -> ContentSourceResolution.ContentProvider(uri)
            "file" -> resolveDeviceFile(uri)
            else -> ContentSourceResolution.Unsupported(uri.scheme)
        }
    }

    private fun resolvePrivateCopy(path: String): ContentSourceResolution {
        val root = runCatching { vaultRoot.canonicalFile }.getOrNull()
            ?: return ContentSourceResolution.Unsafe("The private vault root cannot be resolved")
        val candidate = runCatching { File(path).canonicalFile }.getOrNull()
            ?: return ContentSourceResolution.Unsafe("The stored private-copy path cannot be resolved")
        val rootPath = root.path.trimEnd(File.separatorChar)
        val candidatePath = candidate.path
        if (!candidatePath.startsWith(rootPath + File.separator)) {
            return ContentSourceResolution.Unsafe("The stored path resolves outside the private vault")
        }
        if (!candidate.isFile || !candidate.canRead()) {
            return ContentSourceResolution.Missing("The preserved file is missing or unreadable")
        }
        return ContentSourceResolution.PrivateCopy(candidate)
    }

    private fun resolveDeviceFile(uri: Uri): ContentSourceResolution {
        if (!uri.isHierarchical) {
            return ContentSourceResolution.Unsafe("A device file URI must be hierarchical and absolute")
        }
        val authority = uri.authority
        if (!authority.isNullOrBlank() && !authority.equals("localhost", ignoreCase = true)) {
            return ContentSourceResolution.Unsafe("A file URI with a remote authority is not supported")
        }
        val path = uri.path?.takeIf { it.isNotBlank() }
            ?: return ContentSourceResolution.Missing("The device file URI has no path")
        val rawFile = File(path)
        if (!rawFile.isAbsolute) return ContentSourceResolution.Unsafe("The device file path is not absolute")
        val file = runCatching { rawFile.canonicalFile }.getOrNull()
            ?: return ContentSourceResolution.Unsafe("The device file path cannot be resolved")
        if (!file.isFile || !file.canRead()) {
            return ContentSourceResolution.Missing("The device reference is missing or unreadable")
        }
        return ContentSourceResolution.DeviceFile(file)
    }

    fun openInputStream(source: ContentSourceResolution): SourceReadResult {
        return try {
            val stream = when (source) {
                is ContentSourceResolution.PrivateCopy -> FileInputStream(source.file)
                is ContentSourceResolution.DeviceFile -> FileInputStream(source.file)
                is ContentSourceResolution.ContentProvider ->
                    context.contentResolver.openInputStream(source.uri)
                        ?: return SourceReadResult.Missing("The content provider returned no stream")
                is ContentSourceResolution.MetadataOnly ->
                    return SourceReadResult.Unsupported(source.reason)
                is ContentSourceResolution.Missing ->
                    return SourceReadResult.Missing(source.reason)
                is ContentSourceResolution.Unsafe ->
                    return SourceReadResult.Unsafe(source.reason)
                is ContentSourceResolution.Unsupported ->
                    return SourceReadResult.Unsupported("Unsupported URI scheme: ${source.scheme ?: "none"}")
            }
            SourceReadResult.Opened(stream)
        } catch (failure: SecurityException) {
            SourceReadResult.PermissionRevoked(failure.message)
        } catch (failure: FileNotFoundException) {
            SourceReadResult.Missing(failure.message)
        } catch (failure: IOException) {
            SourceReadResult.Failed(failure.message)
        } catch (failure: RuntimeException) {
            SourceReadResult.Failed(failure.message)
        }
    }

    /** Opens a seekable descriptor for renderers such as PdfRenderer and Media3. */
    fun openFileDescriptor(source: ContentSourceResolution): SourceDescriptorResult {
        return try {
            val descriptor = when (source) {
                is ContentSourceResolution.PrivateCopy ->
                    ParcelFileDescriptor.open(source.file, ParcelFileDescriptor.MODE_READ_ONLY)
                is ContentSourceResolution.DeviceFile ->
                    ParcelFileDescriptor.open(source.file, ParcelFileDescriptor.MODE_READ_ONLY)
                is ContentSourceResolution.ContentProvider ->
                    context.contentResolver.openFileDescriptor(source.uri, "r")
                        ?: return SourceDescriptorResult.Missing("The content provider returned no file descriptor")
                is ContentSourceResolution.MetadataOnly ->
                    return SourceDescriptorResult.Unsupported(source.reason)
                is ContentSourceResolution.Missing ->
                    return SourceDescriptorResult.Missing(source.reason)
                is ContentSourceResolution.Unsafe ->
                    return SourceDescriptorResult.Unsafe(source.reason)
                is ContentSourceResolution.Unsupported ->
                    return SourceDescriptorResult.Unsupported("Unsupported URI scheme: ${source.scheme ?: "none"}")
            }
            val seekable = try {
                Os.lseek(descriptor.fileDescriptor, 0L, OsConstants.SEEK_CUR)
                true
            } catch (_: ErrnoException) {
                false
            } catch (_: RuntimeException) {
                false
            }
            if (!seekable) {
                runCatching { descriptor.close() }
                return SourceDescriptorResult.Unsupported(
                    "The content source returned a non-seekable descriptor"
                )
            }
            SourceDescriptorResult.Opened(descriptor)
        } catch (failure: SecurityException) {
            SourceDescriptorResult.PermissionRevoked(failure.message)
        } catch (failure: FileNotFoundException) {
            SourceDescriptorResult.Missing(failure.message)
        } catch (failure: IOException) {
            SourceDescriptorResult.Failed(failure.message)
        } catch (failure: RuntimeException) {
            SourceDescriptorResult.Failed(failure.message)
        }
    }

    /** Creates a read-grantable URI for an explicit Android app handoff. */
    fun externalUri(source: ContentSourceResolution): ExternalUriResult {
        return try {
            val uri = when (source) {
                is ContentSourceResolution.ContentProvider -> source.uri
                is ContentSourceResolution.PrivateCopy ->
                    FileProvider.getUriForFile(context, "${context.packageName}.files", source.file)
                is ContentSourceResolution.DeviceFile ->
                    FileProvider.getUriForFile(context, "${context.packageName}.files", source.file)
                is ContentSourceResolution.MetadataOnly ->
                    return ExternalUriResult.Unavailable(source.reason)
                is ContentSourceResolution.Missing ->
                    return ExternalUriResult.Unavailable(source.reason)
                is ContentSourceResolution.Unsafe ->
                    return ExternalUriResult.Unavailable(source.reason)
                is ContentSourceResolution.Unsupported ->
                    return ExternalUriResult.Unavailable("Unsupported URI scheme: ${source.scheme ?: "none"}")
            }
            ExternalUriResult.Ready(uri)
        } catch (failure: IllegalArgumentException) {
            ExternalUriResult.Unavailable(failure.message ?: "Android could not create a safe file URI")
        } catch (failure: SecurityException) {
            ExternalUriResult.Unavailable(failure.message ?: "Access to this source is not allowed")
        }
    }

    /**
     * Performs an explicit, streaming integrity check. Call from an IO
     * dispatcher; ordinary viewer resolution never hashes large media files.
     */
    fun verifyIntegrity(item: VaultItem, source: ContentSourceResolution): IntegrityVerification {
        val expectedHash = item.sha256?.takeIf { it.isNotBlank() }
        if (item.sizeBytes < 0L && expectedHash == null) return IntegrityVerification.NOT_RECORDED
        val opened = openInputStream(source)
        if (opened !is SourceReadResult.Opened) return IntegrityVerification.UNREADABLE

        val digest = MessageDigest.getInstance("SHA-256")
        var count = 0L
        return try {
            opened.stream.use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    count += read
                }
            }
            if (item.sizeBytes >= 0L && count != item.sizeBytes) return IntegrityVerification.MISMATCH
            if (expectedHash == null) IntegrityVerification.LENGTH_ONLY
            else {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (actual.equals(expectedHash, ignoreCase = true)) IntegrityVerification.VERIFIED
                else IntegrityVerification.MISMATCH
            }
        } catch (_: IOException) {
            runCatching { opened.stream.close() }
            IntegrityVerification.UNREADABLE
        }
    }
}
