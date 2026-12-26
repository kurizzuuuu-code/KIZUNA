package com.kurizu.kizuna.data

data class ShelfRecommendation(
    val manga: Manga,
    val score: Double,
    val sharedGenres: List<String>,
    val sameAuthor: Boolean
)

data class RemoteRecommendation(
    val item: RemoteManga,
    val sourceId: String,
    val sourceName: String,
    val matchedGenre: String
)

/**
 * Recommends similar manga, manhwa, and light novels by shared genres/tags,
 * inferred description keywords (for tagless EPUBs/imports), same author, and medium.
 */
object RecommendationEngine {

    private val noiseTags = setOf(
        "ongoing", "completed", "complete", "hiatus", "cancelled", "canceled",
        "web comic", "webcomic", "long strip", "full color", "official colored",
        "fan colored", "adaptation", "oneshot", "one-shot", "raw", "manga",
        "manhwa", "manhua", "novel", "light novel", "web novel", "webnovel",
        "anthology", "doujinshi", "self-published", "award winning", "user created"
    )

    private val tagAliases = mapOf(
        "sci fi" to "sci-fi",
        "science fiction" to "sci-fi",
        "scifi" to "sci-fi",
        "boys love" to "boys' love",
        "boy's love" to "boys' love",
        "bl" to "boys' love",
        "yaoi" to "boys' love",
        "shounen ai" to "boys' love",
        "shonen ai" to "boys' love",
        "girls love" to "girls' love",
        "girl's love" to "girls' love",
        "gl" to "girls' love",
        "yuri" to "girls' love",
        "shoujo ai" to "girls' love",
        "martial art" to "martial arts",
        "school life" to "school",
        "slice-of-life" to "slice of life",
        "slice of life" to "slice of life",
        "super natural" to "supernatural",
        "shonen" to "shounen",
        "shojo" to "shoujo",
        "post apocalyptic" to "post-apocalyptic",
        "time travel" to "time travel",
        "video games" to "game",
        "litrpg" to "game",
        "gamelit" to "game",
        "reincarnated" to "reincarnation",
        "isekai" to "isekai",
        "transmigration" to "isekai",
        "cultivation" to "xianxia"
    )

    /**
     * Fallback genre keyword rules for tagless local EPUBs, PDFs, or Studio novels.
     */
    private val inferredGenreRules: List<Pair<String, List<String>>> = listOf(
        "Isekai" to listOf("isekai", "another world", "reincarnat", "transmigrat", "summoned to", "transported to"),
        "Fantasy" to listOf("magic", "mana", "dragon", "elf", "sorcerer", "wizard", "kingdom", "mage", "demon lord", "guild", "dungeon"),
        "Xianxia" to listOf("cultivat", "immortal", "qi ", "spiritual energy", "sect", "dao ", "nascent soul", "dantian", "tribulation"),
        "Wuxia" to listOf("martial arts", "jianghu", "murim", "swordsmanship", "sect master", "inner energy"),
        "Action" to listOf("hunter", "dungeon", "tower", "battle", "fight", "assassin", "sword", "combat", "monster", "boss"),
        "Romance" to listOf("romance", "fall in love", "fell in love", "fiance", "fiancé", "marriage", "bride", "crush", "kiss", "lover", "heartbreak"),
        "Omegaverse" to listOf("omegaverse", "pheromone", "alpha", "omega", "heat cycle", "rut "),
        "Mystery" to listOf("mystery", "detective", "murder", "clue", "investigat", "suspect", "secret", "apothecary", "poison"),
        "Horror" to listOf("horror", "ghost", "haunted", "zombie", "nightmare", "curse", "undead", "apocalypse"),
        "Sci-Fi" to listOf("spaceship", "galaxy", "cyberpunk", "android", "mecha", "planet", "futuristic", "starship", "ai "),
        "Comedy" to listOf("comedy", "hilarious", "funny", "parody", "absurd", "misunderstanding"),
        "Slice of Life" to listOf("slice of life", "slow life", "cafe", "bakery", "farming", "cozy", "everyday life", "shopkeeper"),
        "Historical" to listOf("empire", "emperor", "duke", "duchess", "noble", "palace", "imperial", "dynasty", "court"),
        "School" to listOf("academy", "high school", "classroom", "student council", "campus", "transfer student"),
        "Psychological" to listOf("psychological", "manipulat", "mind game", "obsession", "trauma", "madness"),
        "Drama" to listOf("betrayal", "revenge", "tragedy", "vengeance", "heir", "throne")
    )

    private val titleStopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "into", "your", "have",
        "will", "what", "when", "where", "they", "them", "been", "were", "only",
        "just", "more", "most", "about", "after", "over", "under", "again", "very",
        "world", "story", "novel", "manga", "life", "time", "chapter", "volume", "part"
    )

    fun isNovel(manga: Manga): Boolean =
        manga.source == "epub" || manga.source == "studio" || manga.source.startsWith("novel:")

    fun normalizeTag(raw: String): String {
        val cleaned = raw.trim().lowercase().replace(Regex("\\s+"), " ")
        return tagAliases[cleaned] ?: cleaned
    }

    fun prettyTag(normalized: String): String = when (normalized) {
        "sci-fi" -> "Sci-Fi"
        "boys' love" -> "Boys' Love"
        "girls' love" -> "Girls' Love"
        "slice of life" -> "Slice of Life"
        "martial arts" -> "Martial Arts"
        "post-apocalyptic" -> "Post-Apocalyptic"
        "time travel" -> "Time Travel"
        else -> normalized.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    /**
     * Returns ordered, deduplicated canonical genre labels for a title.
     * Falls back to keyword inference from title + description when explicit tags are sparse.
     */
    fun extractGenres(manga: Manga): List<String> {
        val seen = LinkedHashMap<String, String>() // normalized -> display label
        manga.tags.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return@forEach
            val norm = normalizeTag(trimmed)
            if (norm.isBlank() || norm in noiseTags) return@forEach
            if (norm !in seen) seen[norm] = prettyTag(norm)
        }
        if (seen.size < 2) {
            val haystack = "${manga.title} ${manga.description}".lowercase()
            if (haystack.isNotBlank()) {
                for ((genre, needles) in inferredGenreRules) {
                    val norm = normalizeTag(genre)
                    if (norm !in seen && needles.any { it in haystack }) {
                        seen[norm] = genre
                        if (seen.size >= 4) break
                    }
                }
            }
        }
        return seen.values.toList()
    }

    fun normalizeTitleKey(title: String): String =
        title.lowercase().replace(Regex("[^a-z0-9가-힣\\u4e00-\\u9fff]+"), "")

    private fun normalizeAuthor(author: String): String {
        val norm = author.trim().lowercase().replace(Regex("\\s+"), " ")
        return if (norm.length < 2 || norm in setOf("unknown", "n/a", "none", "kizuna", "anonymous", "various")) "" else norm
    }

    private fun significantTitleWords(title: String): Set<String> =
        title.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in titleStopWords }
            .toSet()

    /**
     * Ranks other titles on the user's shelf by genre overlap, author match, and medium match.
     */
    fun recommendFromShelf(
        target: Manga,
        library: List<Manga>,
        limit: Int = 12
    ): List<ShelfRecommendation> {
        val targetGenres = extractGenres(target).associateBy { normalizeTag(it) }
        val targetAuthor = normalizeAuthor(target.author)
        val targetIsNovel = isNovel(target)
        val targetTitleKey = normalizeTitleKey(target.title)
        val targetTitleWords = significantTitleWords(target.title)

        val results = mutableListOf<ShelfRecommendation>()
        for (cand in library) {
            if (cand.id == target.id) continue
            if (!target.remoteId.isNullOrBlank() &&
                cand.source == target.source &&
                cand.remoteId == target.remoteId
            ) continue
            val candTitleKey = normalizeTitleKey(cand.title)
            if (targetTitleKey.isNotBlank() && candTitleKey == targetTitleKey) continue

            val candGenres = extractGenres(cand).associateBy { normalizeTag(it) }
            val sharedKeys = targetGenres.keys.intersect(candGenres.keys)
            val sharedLabels = sharedKeys.map { targetGenres[it] ?: prettyTag(it) }

            val candAuthor = normalizeAuthor(cand.author)
            val sameAuthor = targetAuthor.isNotBlank() && candAuthor == targetAuthor
            val sameMedium = isNovel(cand) == targetIsNovel
            val titleOverlap = if (targetTitleWords.isNotEmpty()) {
                targetTitleWords.intersect(significantTitleWords(cand.title)).size
            } else 0

            // Require at least one genuine genre, author, or franchise match
            if (sharedLabels.isEmpty() && !sameAuthor && titleOverlap < 2) continue

            val unionCount = (targetGenres.keys.size + candGenres.keys.size - sharedKeys.size).coerceAtLeast(1)
            val jaccard = sharedKeys.size.toDouble() / unionCount.toDouble()

            var score = sharedKeys.size * 4.5 + jaccard * 6.0
            if (sameAuthor) score += 6.0
            if (sameMedium) score += 2.5
            score += (titleOverlap.coerceAtMost(3)) * 1.5

            results += ShelfRecommendation(
                manga = cand,
                score = score,
                sharedGenres = sharedLabels,
                sameAuthor = sameAuthor
            )
        }

        return results
            .sortedWith(
                compareByDescending<ShelfRecommendation> { it.score }
                    .thenByDescending { it.sharedGenres.size }
                    .thenByDescending { it.manga.addedAt }
            )
            .take(limit)
    }
}
