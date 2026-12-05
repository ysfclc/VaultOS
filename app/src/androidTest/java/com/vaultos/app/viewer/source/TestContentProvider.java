package com.vaultos.app.viewer.source;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Java-only provider fixture.
 *
 * Instrumentation providers can be loaded by the target process from the test APK.
 * Keeping this fixture free of Kotlin runtime references avoids class-loading failures
 * when Android invokes it outside the instrumentation class loader.
 */
public final class TestContentProvider extends ContentProvider {
    private static final String PAYLOAD = "VaultOS provider fixture";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "text/plain";
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder
    ) {
        String[] columns = projection != null
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) {
                row[i] = "provider.txt";
            } else if (OpenableColumns.SIZE.equals(columns[i])) {
                row[i] = (long) PAYLOAD.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String path = uri.getLastPathSegment();
        if ("revoked".equals(path)) {
            throw new SecurityException("Test provider access revoked");
        }
        if ("pipe".equals(path)) {
            try {
                ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
                pipe[1].close();
                return pipe[0];
            } catch (IOException failure) {
                throw new FileNotFoundException(failure.getMessage());
            }
        }
        if (!"readable".equals(path)) {
            throw new FileNotFoundException("Unknown test content");
        }
        File cache = getContext().getCacheDir();
        File file = new File(cache, "vaultos-provider-fixture.txt");
        if (!file.exists()) {
            try (java.io.FileOutputStream output = new java.io.FileOutputStream(file)) {
                output.write(PAYLOAD.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException failure) {
                throw new FileNotFoundException(failure.getMessage());
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
