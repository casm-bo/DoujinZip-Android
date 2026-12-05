package com.doujinzip.android.data

import com.doujinzip.android.model.DownloadQueueItem
import com.doujinzip.android.model.DownloadStatus
import org.junit.Assert.*
import org.junit.Test

class DesktopCompletionTest {
    private fun item(id: Long, status: DownloadStatus) = DownloadQueueItem(id, 42, "Synthetic", null, null, status, 100, 1, 1, 0, null, "2026-01-01T00:00:00Z")
    @Test fun completionRequiresMatchingServerAndQueueItem() {
        val request = DownloadRequest(galleryId=42, title="Synthetic", profileId="test-pc", status=RequestStatus.SENT, desktopQueueId=8)
        val requests = listOf(request)
        val beforeFetch = setOf(request)
        assertEquals(requests, requests.reconcileDesktopQueue("other-pc", listOf(item(8, DownloadStatus.COMPLETED)), beforeFetch))
        assertTrue(requests.reconcileDesktopQueue("test-pc", listOf(item(9, DownloadStatus.COMPLETED)), beforeFetch).isEmpty())
        assertEquals(requests, requests.reconcileDesktopQueue("test-pc", listOf(item(8, DownloadStatus.DOWNLOADING)), beforeFetch))
        assertEquals(listOf(request.copy(status = RequestStatus.COMPLETED)),
            requests.reconcileDesktopQueue("test-pc", listOf(item(8, DownloadStatus.COMPLETED)), beforeFetch))
    }

    @Test fun `empty queue clears only confirmed sent requests from before the fetch`() {
        val deleted = DownloadRequest(id = "deleted", galleryId = 42, title = "Synthetic", profileId = "test-pc",
            status = RequestStatus.SENT, desktopQueueId = 1)
        val finished = deleted.copy(id = "finished", status = RequestStatus.COMPLETED)
        val waiting = deleted.copy(id = "waiting", status = RequestStatus.WAITING)
        val legacy = deleted.copy(id = "legacy", desktopQueueId = null)
        val otherPc = deleted.copy(id = "other", profileId = "other-pc")
        val local = deleted.copy(id = "local", target = DownloadTarget.LOCAL)
        val sending = deleted.copy(id = "sending", status = RequestStatus.SENDING, desktopQueueId = null)
        val sentDuringFetch = sending.copy(status = RequestStatus.SENT, desktopQueueId = 3)
        val preserved = listOf(finished, waiting, legacy, otherPc, local)

        val reconciled = (preserved + deleted + sentDuringFetch)
            .reconcileDesktopQueue("test-pc", emptyList(), (preserved + deleted + sending).toSet())

        assertEquals(preserved + sentDuringFetch, reconciled)
    }
    @Test fun queueIdSurvivesStorage() {
        val request = DownloadRequest(galleryId=42,title="Synthetic",desktopQueueId=8)
        assertEquals(8L, decodeDownloadRequests(encodeDownloadRequests(listOf(request))).single().desktopQueueId)
    }
    @Test fun missedCompletionsAreRecoveredAfterRestart() {
        val requests = (1L..3L).map { id -> DownloadRequest(galleryId=42, title="Synthetic", profileId="test-pc",
            status=if (id == 1L) RequestStatus.COMPLETED else RequestStatus.SENT, desktopQueueId=id) }
        val restored = decodeDownloadRequests(encodeDownloadRequests(requests)).map { it.recover() }
        assertTrue(restored.reconcileDesktopQueue("test-pc", (1L..3L).map { item(it, DownloadStatus.COMPLETED) }, restored.toSet())
            .all { it.status == RequestStatus.COMPLETED })
        val interrupted = requests.last().copy(status=RequestStatus.SENDING, desktopAttempted=true).recover()
        val queue = listOf(item(3, DownloadStatus.COMPLETED))
        assertEquals(RequestStatus.COMPLETED,
            listOf(interrupted).reconcileDesktopQueue("test-pc", queue, setOf(interrupted)).single().status)
        val unattempted = interrupted.copy(desktopAttempted = false)
        assertEquals(listOf(unattempted), listOf(unattempted).reconcileDesktopQueue("test-pc", queue, setOf(unattempted)))
    }
}
