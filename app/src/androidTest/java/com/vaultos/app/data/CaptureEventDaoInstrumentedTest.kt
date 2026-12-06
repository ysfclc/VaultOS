package com.vaultos.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CaptureEventDaoInstrumentedTest {
    private lateinit var database: VaultDatabase
    private lateinit var dao: VaultDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java).build()
        dao = database.dao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun completedCaptureIsRetainedWhenItsItemIsDeleted() = runBlocking {
        dao.upsert(
            VaultItem(
                id = "review-item", name = "unknown.bin", mimeType = "application/octet-stream",
                category = "Unclassified", source = "Shared", originalUri = null, archivedPath = null,
                sizeBytes = 10, sha256 = "hash", createdAt = 100, modifiedAt = 100,
                isArchived = false, itemType = "FILE", fileFamily = null,
                classificationState = "NEEDS_REVIEW", classificationEvidence = "no-reliable-evidence",
                classifierVersion = "2", preservationState = "DEVICE_REFERENCE"
            )
        )
        dao.insertCaptureEvent(
            CaptureEvent(
                id = "capture-1", itemId = null, action = "IMPORT_FILE", source = "Shared",
                status = "STARTED", startedAt = 100, completedAt = null, inputName = "unknown.bin",
                declaredMimeType = null, classificationEvidence = null, failureCode = null, failureMessage = null
            )
        )
        dao.finishCaptureEvent(
            id = "capture-1", itemId = "review-item", status = "COMPLETED",
            completedAt = 150, inputName = "unknown.bin", declaredMimeType = "application/octet-stream",
            evidence = "extension=bin;mime=application/octet-stream;decision=no-reliable-evidence",
            failureCode = null, failureMessage = null
        )

        assertEquals(1, dao.observeReviewQueue().first().size)
        val completed = dao.allCaptureEventsNow().single()
        assertEquals("COMPLETED", completed.status)
        assertEquals("review-item", completed.itemId)
        assertEquals(150L, completed.completedAt)

        dao.delete("review-item")

        assertTrue(dao.observeReviewQueue().first().isEmpty())
        val retained = dao.allCaptureEventsNow().single()
        assertEquals("COMPLETED", retained.status)
        assertNull(retained.itemId)
        assertEquals("IMPORT_FILE", retained.action)
    }
}
