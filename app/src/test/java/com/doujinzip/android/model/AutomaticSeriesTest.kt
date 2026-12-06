package com.doujinzip.android.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticSeriesTest {
    private fun book(id: String, title: String, artist: String = "fixture artist") =
        LibraryBook(id, title, locationUri = "", locationName = "", folderUri = "",
            pages = emptyList(), modifiedAt = 0, metadata = LibraryMetadata(artists = listOf(artist)))

    @Test fun `multilingual representative connects Korean English and Japanese installments`() {
        val books = listOf(
            book("2", "Moonlit Garden ch2"),
            book("3", "달빛 정원 3화"),
            book("4", "月光庭園 第4話"),
            book("9", "달빛 정원 ｜ Moonlit Garden Ch. 1 | 月光庭園 第1話"),
        )
        val group = findAutomaticSeries(books).single()
        assertEquals("달빛 정원 | Moonlit Garden | 月光庭園", group.name)
        assertEquals(listOf(books[3], books[0], books[1], books[2]), group.books)
    }

    @Test fun `unlinked translations and numbers in the actual title stay separate`() {
        val books = listOf(
            book("1", "달빛 정원 1"),
            book("2", "Moonlit Garden ch2"),
            book("3", "Planet 1984 Chronicles Ch. 1 | 외전"),
            book("4", "Planet 1985 Chronicles Ch. 2 | 외전"),
        )
        assertTrue(findAutomaticSeries(books).isEmpty())
    }

    @Test fun `keeps legacy part markers and skips webtoons and unrelated creators`() {
        val first = book("1", "만화1 전편")
        val second = book("2", "만화2 후편")
        val webtoon = book("3", "만화3 완결").copy(webtoon = true)
        val different = book("4", "만화4 완결", "different fixture artist")
        assertEquals(listOf(first, second), findAutomaticSeries(listOf(first, second, webtoon, different)).single().books)
    }
}
