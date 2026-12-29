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
    val matchedGenres: List<String>,
    val sameAuthor: Boolean = false,
    val score: Double = 0.0
) {
    val matchedGenre: String get() = matchedGenres.firstOrNull().orEmpty()
}

data class RemoteCandidate(
    val item: RemoteManga,
    val sourceId: String,
    val sourceName: String,
    val queryMatchedGenres: Set<String> = emptySet(),
    val fromAuthorQuery: Boolean = false
)

/**
 * Recommends similar manga, manhwa, and light novels using multi-genre weighted overlap,
 * multi-genre synergy bonuses, synopsis/theme keyword similarity, same author, and medium.
 */
object RecommendationEngine {

    private val noiseTags = setOf(
        "ongoing", "completed", "complete", "hiatus", "cancelled", "canceled",
        "web comic", "webcomic", "long strip", "full color", "official colored",
        "fan colored", "adaptation", "oneshot", "one-shot", "raw", "manga",
        "manhwa", "manhua", "novel", "light novel", "web novel", "webnovel",
        "anthology", "doujinshi", "self-published", "award winning", "user created"
    )

    /**
     * Ultra-broad genres that almost every title has; still counted, but weighted slightly
     * lower than distinctive genres so recommendations don't collapse to generic "Action" hits.
     */
    private val broadGenres = setOf(
        "action", "adventure", "comedy", "drama", "fantasy", "shounen", "seinen", "shoujo", "josei"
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
     * Fallback genre keyword rules for tagless local EPUBs, PDFs, Studio novels, or sparse sources.
     */
    private val inferredGenreRules: List<Pair<String, List<String>>> = listOf(
        "Isekai" to listOf("isekai", "another world", "reincarnat", "transmigrat", "summoned to", "transported to"),
        "Xianxia" to listOf("cultivat", "immortal", "qi ", "spiritual energy", "sect", "dao ", "nascent soul", "dantian", "tribulation"),
        "Wuxia" to listOf("martial arts", "jianghu", "murim", "swordsmanship", "sect master", "inner energy"),
        "Omegaverse" to listOf("omegaverse", "pheromone", "alpha", "omega", "heat cycle", "rut "),
        "Mystery" to listOf("mystery", "detective", "murder", "clue", "investigat", "suspect", "secret", "apothecary", "poison"),
        "Horror" to listOf("horror", "ghost", "haunted", "zombie", "nightmare", "curse", "undead", "apocalypse"),
        "Sci-Fi" to listOf("spaceship", "galaxy", "cyberpunk", "android", "mecha", "planet", "futuristic", "starship", "ai "),
        "Slice of Life" to listOf("slice of life", "slow life", "cafe", "bakery", "farming", "cozy", "everyday life", "shopkeeper"),
        "Historical" to listOf("empire", "emperor", "duke", "duchess", "noble", "palace", "imperial", "dynasty", "court"),
        "School" to listOf("academy", "high school", "classroom", "student council", "campus", "transfer student"),
        "Psychological" to listOf("psychological", "manipulat", "mind game", "obsession", "trauma", "madness"),
        "Romance" to listOf("romance", "fall in love", "fell in love", "fiance", "fiancé", "marriage", "bride", "crush", "kiss", "lover", "heartbreak"),
        "Fantasy" to listOf("magic", "mana", "dragon", "elf", "sorcerer", "wizard", "kingdom", "mage", "demon lord", "guild", "dungeon"),
        "Action" to listOf("hunter", "dungeon", "tower", "battle", "fight", "assassin", "sword", "combat", "monster", "boss"),
        "Comedy" to listOf("comedy", "hilarious", "funny", "parody", "absurd", "misunderstanding"),
        "Drama" to listOf("betrayal", "revenge", "tragedy", "vengeance", "heir", "throne")
    )

    /**
     * Distinctive story/theme terms extracted from synopses so titles with matching tropes/settings
     * rank higher even when tags are broad or sparse.
     */
    private val themeKeywords = setOf(
        "academy", "alchemy", "apocalypse", "apothecary", "assassin", "beast", "betrayal",
        "boss", "clan", "contract", "court", "cultivation", "curse", "cyberpunk", "demon",
        "detective", "dragon", "duchess", "duke", "dungeon", "dynasty", "elf", "emperor",
        "empire", "fiance", "gate", "ghost", "guild", "harem", "healer", "hunter", "immortal",
        "imperial", "isekai", "knight", "level", "magic", "mana", "marriage", "martial",
        "mecha", "merchant", "monster", "murder", "murim", "necromancer", "noble", "omega",
        "palace", "pheromone", "poison", "prince", "princess", "regression", "reincarnation",
        "revenge", "royal", "saintess", "sect", "slime", "sorcerer", "spaceship", "summon",
        "survival", "sword", "system", "tamer", "throne", "tower", "vampire", "villainess",
        "witch", "wizard", "zombie"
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

    fun genreWeight(normalizedTag: String): Double =
        if (normalizedTag in broadGenres) 1.0 else 1.4

    /**
     * Returns ordered, deduplicated canonical genre labels for a title.
     * Falls back to keyword inference from title + description when explicit tags are sparse.
     */
    fun extractGenres(manga: Manga): List<String> =
        extractGenres(manga.tags, manga.title, manga.description)

    fun extractGenres(tags: List<String>, title: String, description: String): List<String> {
        val seen = LinkedHashMap<String, String>() // normalized -> display label
        tags.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return@forEach
            val norm = normalizeTag(trimmed)
            if (norm.isBlank() || norm in noiseTags) return@forEach
            if (norm !in seen) seen[norm] = prettyTag(norm)
        }
        if (seen.size < 2) {
            val haystack = "$title $description".lowercase()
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

    /**
     * Orders a title's genres with distinctive/specific genres first and broad umbrella genres
     * ("Action", "Adventure", "Comedy", etc.) after, so multi-genre queries capture the title's
     * real identity instead of just returning generic top-Action hits.
     */
    fun prioritizedGenres(manga: Manga): List<String> {
        val all = extractGenres(manga)
        val specific = all.filter { normalizeTag(it) !in broadGenres }
        val broad = all.filter { normalizeTag(it) in broadGenres }
        return specific + broad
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

    private fun extractThemeTerms(title: String, description: String): Set<String> {
        val text = "$title $description".lowercase()
        if (text.isBlank()) return emptySet()
        val tokens = text.split(Regex("[^a-z]+")).filter { it.length >= 4 }.toSet()
        return tokens.intersect(themeKeywords)
    }

    private fun computeMultiGenreScore(
        targetGenreKeys: Set<String>,
        candGenreKeys: Set<String>,
        sharedKeys: Set<String>,
        sameAuthor: Boolean,
        sameMedium: Boolean,
        titleOverlap: Int,
        themeOverlap: Int
    ): Double {
        val weightedGenres = sharedKeys.sumOf { 4.0 * genreWeight(it) }
        val synergyBonus = when {
            sharedKeys.size >= 4 -> 11.0 + (sharedKeys.size - 4) * 2.0
            sharedKeys.size == 3 -> 8.5
            sharedKeys.size == 2 -> 4.5
            else -> 0.0
        }
        val unionCount = (targetGenreKeys.size + candGenreKeys.size - sharedKeys.size).coerceAtLeast(1)
        val jaccard = sharedKeys.size.toDouble() / unionCount.toDouble()

        var score = weightedGenres + synergyBonus + jaccard * 7.0
        if (sameAuthor) score += 7.0
        if (sameMedium) score += 2.5
        score += (titleOverlap.coerceAtMost(3)) * 1.6
        score += (themeOverlap.coerceAtMost(5)) * 1.4
        return score
    }

    /**
     * Ranks other titles on the user's shelf by multi-genre weighted overlap, synergy bonus,
     * synopsis/theme similarity, author match, and medium match.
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
        val targetThemes = extractThemeTerms(target.title, target.description)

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
            val sharedLabels = sharedKeys
                .sortedByDescending { genreWeight(it) }
                .map { targetGenres[it] ?: prettyTag(it) }

            val candAuthor = normalizeAuthor(cand.author)
            val sameAuthor = targetAuthor.isNotBlank() && candAuthor == targetAuthor
            val sameMedium = isNovel(cand) == targetIsNovel
            val titleOverlap = if (targetTitleWords.isNotEmpty()) {
                targetTitleWords.intersect(significantTitleWords(cand.title)).size
            } else 0
            val themeOverlap = if (targetThemes.isNotEmpty()) {
                targetThemes.intersect(extractThemeTerms(cand.title, cand.description)).size
            } else 0

            // Require at least one genuine genre, author, theme, or franchise match
            if (sharedLabels.isEmpty() && !sameAuthor && titleOverlap < 2 && themeOverlap < 2) continue

            val score = computeMultiGenreScore(
                targetGenreKeys = targetGenres.keys,
                candGenreKeys = candGenres.keys,
                sharedKeys = sharedKeys,
                sameAuthor = sameAuthor,
                sameMedium = sameMedium,
                titleOverlap = titleOverlap,
                themeOverlap = themeOverlap
            )

            results += ShelfRecommendation(
                manga = cand,
                score = score,
                sharedGenres = sharedLabels,
                sameAuthor = sameAuthor
            )
        }

        val sorted = results.sortedWith(
            compareByDescending<ShelfRecommendation> { it.score }
                .thenByDescending { it.sharedGenres.size }
                .thenByDescending { it.manga.addedAt }
        )

        // When target has multiple genres and we have plenty of strong multi-genre matches,
        // keep multi-genre / same-author matches ahead of weak 1-broad-genre matches.
        return sorted.take(limit)
    }

    /**
     * Merges and ranks online candidates gathered across multiple genre queries so titles
     * matching MULTIPLE genres of the target (via tags, multi-genre query hits, themes, or author)
     * rise to the top instead of generic single-genre results.
     */
    fun rankRemoteCandidates(
        target: Manga,
        candidates: List<RemoteCandidate>,
        excludeRemoteIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet(),
        limit: Int = 12
    ): List<RemoteRecommendation> {
        if (candidates.isEmpty()) return emptyList()

        val targetGenres = extractGenres(target).associateBy { normalizeTag(it) }
        val targetAuthor = normalizeAuthor(target.author)
        val targetTitleKey = normalizeTitleKey(target.title)
        val targetTitleWords = significantTitleWords(target.title)
        val targetThemes = extractThemeTerms(target.title, target.description)

        // Merge duplicate candidates returned by multiple genre queries, accumulating all matched genres
        data class Acc(
            var item: RemoteManga,
            val sourceId: String,
            val sourceName: String,
            val queryGenres: LinkedHashSet<String> = LinkedHashSet(),
            var fromAuthor: Boolean = false
        )

        val merged = LinkedHashMap<String, Acc>()
        for (c in candidates) {
            if (c.item.title.isBlank()) continue
            if (c.item.id in excludeRemoteIds) continue
            val tKey = normalizeTitleKey(c.item.title)
            if (tKey.isBlank() || tKey == targetTitleKey || tKey in excludeTitleKeys) continue

            val acc = merged.getOrPut(tKey) {
                Acc(c.item, c.sourceId, c.sourceName)
            }
            // Prefer the richer RemoteManga payload (with tags/description/cover)
            if (acc.item.tags.size < c.item.tags.size ||
                (acc.item.description.isBlank() && c.item.description.isNotBlank()) ||
                (acc.item.coverUrl.isBlank() && c.item.coverUrl.isNotBlank())
            ) {
                acc.item = c.item
            }
            c.queryMatchedGenres.forEach { g ->
                val norm = normalizeTag(g)
                if (norm.isNotBlank() && norm !in noiseTags) acc.queryGenres += norm
            }
            if (c.fromAuthorQuery) acc.fromAuthor = true
        }

        val ranked = merged.values.map { acc ->
            val itemGenres = extractGenres(acc.item.tags, acc.item.title, acc.item.description)
                .map { normalizeTag(it) }
                .toSet()
            val combinedCandGenres = itemGenres + acc.queryGenres
            val sharedKeys = if (targetGenres.isNotEmpty()) {
                (targetGenres.keys.intersect(combinedCandGenres)) +
                    acc.queryGenres.filter { it in targetGenres.keys }
            } else {
                acc.queryGenres
            }
            val displayMatched = sharedKeys
                .sortedByDescending { genreWeight(it) }
                .map { targetGenres[it] ?: prettyTag(it) }
                .ifEmpty {
                    acc.queryGenres.map { prettyTag(it) }
                }

            val candAuthor = normalizeAuthor(acc.item.author)
            val sameAuthor = acc.fromAuthor || (targetAuthor.isNotBlank() && candAuthor == targetAuthor)
            val titleOverlap = if (targetTitleWords.isNotEmpty()) {
                targetTitleWords.intersect(significantTitleWords(acc.item.title)).size
            } else 0
            val themeOverlap = if (targetThemes.isNotEmpty()) {
                targetThemes.intersect(extractThemeTerms(acc.item.title, acc.item.description)).size
            } else 0

            val score = computeMultiGenreScore(
                targetGenreKeys = targetGenres.keys,
                candGenreKeys = combinedCandGenres.ifEmpty { sharedKeys },
                sharedKeys = sharedKeys,
                sameAuthor = sameAuthor,
                sameMedium = true,
                titleOverlap = titleOverlap,
                themeOverlap = themeOverlap
            )

            RemoteRecommendation(
                item = acc.item,
                sourceId = acc.sourceId,
                sourceName = acc.sourceName,
                matchedGenres = displayMatched,
                sameAuthor = sameAuthor,
                score = score
            )
        }

        return ranked
            .sortedWith(
                compareByDescending<RemoteRecommendation> { it.matchedGenres.size }
                    .thenByDescending { it.score }
            )
            .take(limit)
    }
}
