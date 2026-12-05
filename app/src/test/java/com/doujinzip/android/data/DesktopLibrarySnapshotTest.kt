package com.doujinzip.android.data

import com.doujinzip.android.model.CustomSeriesAssignment
import com.doujinzip.android.model.LibraryBook
import com.doujinzip.android.model.LibraryPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DesktopLibrarySnapshotTest {
    private val book = LibraryBook(
        id = "fixture-book", title = "Fixture", locationUri = "fixture-library",
        locationName = "Fixture", folderUri = "fixture-folder", modifiedAt = 1,
        pages = listOf(LibraryPage("fixture-page", "1")), isCloud = true,
    )

    @Test fun `polling order and connection details do not change the catalog snapshot`() {
        val second = book.copy(id = "second-book")
        val reconnected = book.copy(pages = listOf(LibraryPage("new-fixture-page", "1")),
            cloudToken = "synthetic", coverUriOverride = "fixture-cover", syncStateVersion = 2, syncedRead = true)
        assertEquals(desktopLibrarySnapshotDigest(listOf(book, second)),
            desktopLibrarySnapshotDigest(listOf(second, reconnected)))
    }

    @Test fun `book removal content updates and series edits change the catalog snapshot`() {
        val before = desktopLibrarySnapshotDigest(listOf(book))
        assertNotEquals(before, desktopLibrarySnapshotDigest(emptyList()))
        assertNotEquals(before, desktopLibrarySnapshotDigest(listOf(book.copy(contentRevision = 2))))
        assertNotEquals(before, desktopLibrarySnapshotDigest(listOf(book.copy(syncedSeries = CustomSeriesAssignment("Fixture series", 1)))))
    }
}
