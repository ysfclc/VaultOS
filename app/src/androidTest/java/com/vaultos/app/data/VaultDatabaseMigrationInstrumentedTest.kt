package com.vaultos.app.data

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VaultDatabaseMigrationInstrumentedTest {
    @Test
    fun migrationPreservesLegacyRowsAndFlagsUnknownFilesForReview() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE items (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, mimeType TEXT NOT NULL, category TEXT NOT NULL, source TEXT NOT NULL, originalUri TEXT, archivedPath TEXT, sizeBytes INTEGER NOT NULL, sha256 TEXT, createdAt INTEGER NOT NULL, modifiedAt INTEGER NOT NULL, isArchived INTEGER NOT NULL, isPinned INTEGER NOT NULL, textContent TEXT, isTrashed INTEGER NOT NULL, trashedAt INTEGER, trashOriginalPath TEXT)")
                        db.execSQL("INSERT INTO items VALUES ('known','report.pdf','application/pdf','Documents','Shared',NULL,'/vault/report.pdf',12,'hash-a',100,110,1,0,NULL,0,NULL,NULL)")
                        db.execSQL("INSERT INTO items VALUES ('unknown','blob.bin','application/octet-stream','Other','Device storage','file:///blob.bin',NULL,4,'hash-b',200,210,0,0,NULL,0,NULL,NULL)")
                        db.execSQL("INSERT INTO items VALUES ('text','Copied text','text/plain','Text','Clipboard',NULL,'/vault/text/copy.txt',6,'hash-c',300,310,1,0,'hello',0,NULL,NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val db = helper.writableDatabase
            VaultDatabase.MIGRATION_4_5.migrate(db)

            db.query("SELECT category, itemType, fileFamily, classificationState, preservationState FROM items WHERE id = 'known'").use { cursor ->
                check(cursor.moveToFirst())
                assertEquals("Documents", cursor.getString(0))
                assertEquals("FILE", cursor.getString(1))
                assertEquals("DOCUMENT", cursor.getString(2))
                assertEquals("CLASSIFIED", cursor.getString(3))
                assertEquals("PRIVATE_COPY", cursor.getString(4))
            }
            db.query("SELECT category, itemType, fileFamily, classificationState, preservationState FROM items WHERE id = 'unknown'").use { cursor ->
                check(cursor.moveToFirst())
                assertEquals("Unclassified", cursor.getString(0))
                assertEquals("FILE", cursor.getString(1))
                assertEquals("UNCLASSIFIED", cursor.getString(2))
                assertEquals("NEEDS_REVIEW", cursor.getString(3))
                assertEquals("DEVICE_REFERENCE", cursor.getString(4))
            }
            db.query("SELECT itemType, fileFamily, classificationState FROM items WHERE id = 'text'").use { cursor ->
                check(cursor.moveToFirst())
                assertEquals("TEXT", cursor.getString(0))
                assertNull(cursor.getString(1))
                assertEquals("CLASSIFIED", cursor.getString(2))
            }
            db.query("SELECT COUNT(*) FROM capture_events").use { cursor ->
                check(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            helper.close()
        }
    }
}
