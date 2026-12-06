package com.doujinzip.android.model

import java.text.Normalizer

internal data class AutomaticSeries(val name: String, val books: List<LibraryBook>)

private val episodeSuffix = Regex(
    """(?:\b(?:vol(?:ume)?|ch(?:apter)?|episode|ep|part)\.?\s*#?(\d{1,3}(?:\.\d+)?)|(?<!\d)(?:第|제)?\s*(\d{1,3}(?:\.\d+)?)\s*(?:[화권장話巻章回]|[전중후상하]편|완결|특별편|외전)|[\s_#-]+#?(\d{1,3}(?:\.\d+)?))\s*$""",
    RegexOption.IGNORE_CASE,
)
private val titleLabel = Regex("""^\s*\[[^]]+]\s*""")
private val nonTitleCharacters = Regex("""[^\p{L}\p{N}]+""")
private val titleNumbers = Regex("""\d+""")
private val genericTitles = setOf("외전", "완결", "특별편", "전편", "중편", "후편", "상편", "하편", "extra", "special", "finale")

private fun normalizedSeriesText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase().replace(nonTitleCharacters, "")

private data class SeriesTitlePart(val display: String, val key: String, val episode: Double?) {
    val numbers = titleNumbers.findAll(key).map { it.value }.toList()
    val bigrams = key.codePoints().toArray().toList().zipWithNext().groupingBy { it }.eachCount()
    val bigramCount = bigrams.values.sum()

    fun matches(other: SeriesTitlePart): Boolean {
        if (key == other.key) return true
        if (numbers != other.numbers) return false
        val overlap = bigrams.entries.sumOf { (pair, count) -> minOf(count, other.bigrams[pair] ?: 0) }
        return 2.0 * overlap / (bigramCount + other.bigramCount) >= 0.82
    }
}

private data class SeriesBookTitle(val book: LibraryBook) {
    private val parts = Normalizer.normalize(book.title, Normalizer.Form.NFKC).split('|').map { part ->
        val title = part.replace(titleLabel, "").trim()
        val suffix = episodeSuffix.find(title)
        val display = (suffix?.let { title.substring(0, it.range.first) } ?: title).trim(' ', '-', '_', '.', ':')
        val episode = suffix?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toDoubleOrNull()
        SeriesTitlePart(display, normalizedSeriesText(display), episode)
    }
    val aliases = parts.filter { it.key.codePointCount(0, it.key.length) >= 2 && it.key !in genericTitles }.distinctBy { it.key }
    val episode = parts.mapNotNull { it.episode }.distinct().singleOrNull()
    val artists = book.metadata.artists.map(::normalizedSeriesText).filter(String::isNotEmpty).toSet()
}

internal fun findAutomaticSeries(books: List<LibraryBook>): List<AutomaticSeries> {
    val remaining = books.asSequence()
        .filterNot { it.webtoon == true || it.metadata.galleryType.equals("webtoon", true) ||
            it.metadata.tags.any { tag -> tag.trim().equals("webtoon", true) } }
        .map(::SeriesBookTitle)
        .filter { it.aliases.isNotEmpty() && it.artists.isNotEmpty() }
        .sortedWith(compareByDescending<SeriesBookTitle> { it.aliases.size }.thenBy { it.book.id })
        .toList()
    val groupedIds = hashSetOf<String>()
    return buildList {
        for (anchor in remaining) {
            if (anchor.book.id in groupedIds) continue
            var commonArtists = anchor.artists
            val group = mutableListOf(anchor)
            for (candidate in remaining) {
                if (candidate === anchor || candidate.book.id in groupedIds) continue
                val sharedArtists = commonArtists.intersect(candidate.artists)
                if (sharedArtists.isEmpty()) continue
                if (anchor.aliases.none { alias -> candidate.aliases.any(alias::matches) }) continue
                commonArtists = sharedArtists
                group += candidate
            }
            if (group.size < 2) continue
            groupedIds += group.map { it.book.id }
            val sortedBooks = group.sortedWith(compareBy<SeriesBookTitle> { it.episode ?: Double.POSITIVE_INFINITY }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.book.title }.thenBy { it.book.id }).map { it.book }
            add(AutomaticSeries(anchor.aliases.joinToString(" | ") { it.display }, sortedBooks))
        }
    }
}
