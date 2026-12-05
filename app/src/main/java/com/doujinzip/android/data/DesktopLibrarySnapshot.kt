package com.doujinzip.android.data

import com.doujinzip.android.model.LibraryBook
import java.security.MessageDigest
import org.json.JSONArray

/** Detects library changes without storing book paths, titles, or credentials in preferences. */
internal fun desktopLibrarySnapshotDigest(books: List<LibraryBook>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for (book in books.sortedBy { it.id }) {
        val metadata = book.metadata
        val fields = JSONArray(listOf(
            book.id, book.remoteBookId, book.title, book.locationUri, book.folderUri,
            book.pages.size, book.contentVersion, book.contentRevision, book.modifiedAt,
            metadata.hitomiId, metadata.artists, metadata.groups, metadata.galleryType,
            metadata.series, metadata.characters, metadata.tags, metadata.language, metadata.publishedDate,
            book.syncedSeries?.name, book.syncedSeries?.order,
        ))
        digest.update(fields.toString().toByteArray(Charsets.UTF_8))
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
