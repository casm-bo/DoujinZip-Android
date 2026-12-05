package com.doujinzip.android.data

import com.doujinzip.android.model.DesktopProfile
import com.doujinzip.android.model.GalleryPresentation
import com.doujinzip.android.model.hasSameContent
import com.doujinzip.android.network.CompanionClient

/** The caller serializes sync runs. A store belongs to exactly one desktop profile. */
class PresentationSync(private val client: CompanionClient, private val store: PresentationStore, private val covers: PresentationCovers) {
    suspend fun sync(profile: DesktopProfile): Boolean {
        // Shared edits use the durable PC-confirmed request path; never upload legacy device edits here.
        var cursor = 0L
        val confirmed = linkedMapOf<String, GalleryPresentation>()
        do {
            val page = client.getPresentations(profile, cursor)
            require(page.cursor >= cursor && (!page.hasMore || page.cursor > cursor)) { "Invalid metadata sync cursor" }
            for (value in page.values) { downloadCover(profile, value); confirmed[value.key] = value }
            cursor = page.cursor
        } while (page.hasMore)
        val previous = store.all().associate { it.value.key to it.value }
        val changed = previous.keys != confirmed.keys ||
            confirmed.any { (key, value) -> previous[key]?.hasSameContent(value) != true }
        store.replaceConfirmedSnapshot(confirmed.values.toList(), cursor)
        return changed
    }
    private suspend fun downloadCover(profile: DesktopProfile, value: GalleryPresentation) {
        value.coverHash?.let { hash -> if (!covers.contains(hash)) covers.put(hash, client.transferCover(profile, hash)) }
    }
}
