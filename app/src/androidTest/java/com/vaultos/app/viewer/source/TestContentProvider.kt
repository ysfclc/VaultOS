package com.vaultos.app.viewer.source

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

class TestContentProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "text/plain"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            addRow(columns.map { column ->
                when (column) {
                    OpenableColumns.DISPLAY_NAME -> "provider.txt"
                    OpenableColumns.SIZE -> "VaultOS provider fixture".toByteArray(Charsets.UTF_8).size.toLong()
                    else -> null
                }
            })
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (uri.lastPathSegment == "revoked") throw SecurityException("Test provider access revoked")
        if (uri.lastPathSegment == "pipe") {
            val pipe = ParcelFileDescriptor.createPipe()
            Thread {
                ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { output ->
                    output.write("VaultOS provider fixture".toByteArray(Charsets.UTF_8))
                }
            }.start()
            return pipe[0]
        }
        if (uri.lastPathSegment != "readable") throw FileNotFoundException("Unknown test content")
        val file = File(requireNotNull(context).cacheDir, "vaultos-provider-fixture.txt")
        if (!file.exists()) file.writeText("VaultOS provider fixture")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
