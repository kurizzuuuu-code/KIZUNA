package com.kurizu.kizuna.data

import java.util.UUID

data class Chapter(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Chapter",
    val number: String = "",
    /** Local file paths, remote URLs, or asset:demo/... paths. */
    val pages: List<String> = emptyList(),
    /** Page count reported by an online source before pages are fetched. */
    val pageCountHint: Int = 0,
    /** MangaDex chapter id or extension chapter URL for online chapters. */
    val remoteId: String? = null,
    val read: Boolean = false,
    val lastPage: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long = 0L,
    /** Scanlator / uploader group reported by a source. */
    val scanlator: String = ""
) {
    val pageCount: Int get() = if (pages.isNotEmpty()) pages.size else pageCountHint
    val progress: Float get() = if (pageCount <= 0) 0f else ((lastPage + 1).toFloat() / pageCount).coerceIn(0f, 1f)
    val started: Boolean get() = lastReadAt > 0L || lastPage > 0
}

data class Category(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New category",
    val order: Int = 0
)

data class StoryNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Note",
    val category: String = "Character", // Character, World, Plot, Note
    val body: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class Bookmark(
    val id: String = UUID.randomUUID().toString(),
    val mangaId: String = "",
    val chapterId: String = "",
    val mangaTitle: String = "",
    val chapterTitle: String = "",
    val page: Int = 0,
    val snippet: String = "",
    val isNovel: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Manga(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled",
    val author: String = "",
    val description: String = "",
    val cover: String = "",
    val source: String = "local",
    val remoteId: String? = null,
    val status: String = "unknown",
    val publicationStatus: String = "",
    val tags: List<String> = emptyList(),
    val chapters: List<Chapter> = emptyList(),
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadAt: Long = 0L,
    val latestAt: Long = System.currentTimeMillis(),
    /** Library category ids this title belongs to. */
    val categoryIds: List<String> = emptyList(),
    /** Reader sort order for chapters: asc or desc. */
    val chapterOrder: String = "asc",
    /** Author notes / story bible entries for Novel Writer projects. */
    val notes: List<StoryNote> = emptyList(),
    /** Novel Writer target total word goal (default 10,000 words). */
    val wordGoal: Int = 10_000,
    /** Novel Writer target words per chapter (default 1,500 words). */
    val chapterWordGoal: Int = 1_500,
    /** Per-novel translation glossary: source KR/CN term -> locked English translation. */
    val translationGlossary: Map<String, String> = emptyMap(),
    /** External tracker bindings (AniList & MyAnimeList). */
    val aniListId: Int = 0,
    val aniListTitle: String = "",
    val aniListProgress: Int = 0,
    val malId: Int = 0,
    val malTitle: String = "",
    val malProgress: Int = 0
) {
    val isNovel: Boolean get() = source == "epub" || source == "studio" || source.startsWith("novel:")
    val unreadCount: Int get() = chapters.count { !it.read }
    val readCount: Int get() = chapters.count { it.read }
    val progress: Float get() = if (chapters.isEmpty()) 0f else readCount.toFloat() / chapters.size
    val currentChapter: Chapter? get() = chapters.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt }
    /** Chapters in ascending reading order (Ch 1 -> Ch 2 -> Ch 3), independent of UI sort toggle. */
    val readingOrderChapters: List<Chapter>
        get() = chapters.sortedWith(
            compareBy<Chapter> {
                it.number.toDoubleOrNull()
                    ?: extractChapterNumber(it.title)?.toDoubleOrNull()
                    ?: Double.MAX_VALUE
            }
                .thenBy { it.addedAt }
        )

    val sortedChapters: List<Chapter>
        get() = if (chapterOrder == "desc") readingOrderChapters.reversed() else readingOrderChapters

    val nextChapter: Chapter?
        get() = readingOrderChapters.firstOrNull { !it.read } ?: readingOrderChapters.lastOrNull()
    val latestChapter: Chapter? get() = chapters.maxByOrNull { it.addedAt }
}

data class HistoryEntry(
    val mangaId: String,
    val chapterId: String,
    val at: Long
)

data class Settings(
    // ---------------------------------------------------------------- general
    val accent: String = "pink",
    val themeMode: String = "light",
    val customThemeColor: String = "#5B2C8E",
    val customThemeDark: Boolean = true,
    val startScreen: String = "library",
    val confirmExit: Boolean = false,
    val reduceMotion: Boolean = false,
    val language: String = "English",

    // ---------------------------------------------------------------- library
    val libraryLayout: String = "grid",
    val librarySort: String = "lastRead",
    val librarySortAscending: Boolean = false,
    val showLibraryBadges: Boolean = true,
    val showContinueReading: Boolean = true,
    val showTitlesInGrid: Boolean = true,
    val autoUpdateLibrary: Boolean = true,
    val updateInterval: String = "6h",              // "manual" | "3h" | "6h" | "12h" | "24h"
    val updateOnlyUnread: Boolean = true,           // skip completed/dropped titles to save battery & data
    val notifyChapterUpdates: Boolean = true,       // Android notifications for new manga & novel chapters
    val liveUpdateScanner: Boolean = true,          // smart foreground live auto-scan on resume (15m cooldown)
    val updateWifiOnly: Boolean = false,            // restrict automatic scans to Wi-Fi
    val skipEntry: Boolean = false,
    val askCategoryOnAdd: Boolean = true,
    val defaultCategoryId: String = "",             // "" = auto (Manga/Novels), "none" = All only, or category id

    // ----------------------------------------------------------------- reader
    val readerMode: String = "paged",
    val readingDirection: String = "ltr",
    val keepScreenOn: Boolean = true,
    val showPageNumber: Boolean = true,
    val readerColorFilter: String = "none",
    val readerBackground: String = "black",
    val readerPageGap: Int = 0,
    val readerFullscreen: Boolean = true,
    val readerVolumeKeys: Boolean = true,
    val readerTapZones: Boolean = true,
    val readerDoubleTapZoom: Boolean = true,
    val readerCropBorders: Boolean = false,
    val readerDoublePage: Boolean = true,            // auto side-by-side spreads in landscape / tablets
    val readerWarmTint: Float = 0f,                  // 0f..0.7f warm night blue-light filter overlay
    val readerBrightness: Float = 1f,
    val readerPreload: Int = 3,
    val readerAutoNextChapter: Boolean = true,
    val webtoonAutoScrollSpeed: Float = 1.0f,        // 0.4x..3.0x hands-free vertical scroll speed
    val webtoonGapless: Boolean = true,              // zero-gap seamless vertical strip stitching
    val ttsSpeed: Float = 1.0f,                      // 0.6x..2.0x offline novel TTS speed
    val ttsPitch: Float = 1.0f,                      // 0.7x..1.4x offline novel TTS pitch
    val novelFontSize: Int = 18,
    val novelFontFamily: String = "serif",
    val novelLineHeight: Float = 1.65f,
    val novelMarginHorizontal: Int = 22,
    val novelParagraphSpacing: Int = 16,
    val novelTextAlign: String = "left",
    val novelShowMiniBar: Boolean = true,
    val novelReadingMode: String = "vertical",       // "vertical" | "horizontal"
    val novelPageTurnEffect: String = "curl",        // "curl" (Apple 3D Real Page Turn) | "slide" | "none"
    val novelPageTurnSpeed: Float = 1.0f,            // 0.5x (slow) .. 2.0x (fast)
    val novelTranslateEnabled: Boolean = false,      // novel text translation (KR/CN -> EN)
    val novelTranslateSource: String = "auto",       // "auto" | "ko" | "zh"
    val novelTranslateMode: String = "online",       // "online" (free cloud NMT) | "ai" (Gemini literary) | "offline" (ML Kit)
    val novelTranslateEngineMigrated: Boolean = false,

    // --------------------------------------------------------- ai co-writer
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",

    // -------------------------------------------------------- cozy ambience
    val ambientEnabled: Boolean = false,             // always off by default on fresh install
    val ambientTrack: String = "rain",               // "rain" | "cafe" | "lofi"
    val ambientVolume: Float = 0.45f,                // 0.05f .. 1.0f

    // -------------------------------------------------------------- downloads
    val downloadOnlyOnWifi: Boolean = false,
    val autoDownloadNewChapters: Boolean = false,
    val removeAfterRead: Boolean = false,
    val downloadDirectory: String = "",
    val concurrentDownloads: Int = 3,

    // --------------------------------------------------------------- tracking
    val trackingAuto: Boolean = false,
    val trackMal: Boolean = false,
    val trackAniList: Boolean = false,
    val trackKitsu: Boolean = false,
    val trackMangaUpdates: Boolean = false,
    val aniListToken: String = "",
    val aniListUsername: String = "",
    val aniListClientId: String = "",
    val malToken: String = "",
    val malUsername: String = "",
    val malClientId: String = "",

    // --------------------------------------------------------------- advanced
    val incognito: Boolean = false,
    val showNsfw: Boolean = false,
    val showNsfwSources: Boolean = false,
    val extensionUpdates: Boolean = true,
    val backupReminder: Boolean = true,
    val autoBackupInterval: String = "daily",        // "off" | "daily" | "weekly"
    val autoBackupMaxFiles: Int = 5,                 // rotating local backup count (3..5)

    // ------------------------------------------------------------- extensions
    val repositoryUrls: List<String> = listOf(
        "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json"
    ),
    val pinnedSourceIds: List<String> = emptyList(),
    val lastSourceId: String = "mangadex"
)

data class PersistedState(
    val library: List<Manga> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val settings: Settings = Settings(),
    val categories: List<Category> = emptyList(),
    val seeded: Boolean = false,
    val version: Int = 2,
    val lastBackupAt: Long = 0L,
    val lastLibraryUpdateAt: Long = 0L,
    val totalReadingSeconds: Long = 0L,
    val dailyReadingSeconds: Map<String, Long> = emptyMap(),
    val longestStreakDays: Int = 0
)

data class ImportResult(
    val added: List<Manga> = emptyList(),
    val failed: Int = 0,
    val message: String? = null
)

private val CHAPTER_NUM_REGEX = Regex("""(?:ch(?:apter|\.)?|ep(?:isode|\.)?|#)\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
private val FALLBACK_NUM_REGEX = Regex("""\b(\d+(?:\.\d+)?)\b""")

fun extractChapterNumber(title: String): String? {
    val primary = CHAPTER_NUM_REGEX.find(title)?.groupValues?.getOrNull(1)
    if (primary != null) return primary.removeSuffix(".0")
    return FALLBACK_NUM_REGEX.find(title)?.groupValues?.getOrNull(1)?.removeSuffix(".0")
}

private fun normalizeRemoteKey(remoteId: String?): String? =
    remoteId?.trim()?.trimEnd('/')?.lowercase()?.takeIf { it.isNotBlank() }

fun canonicalChapterKey(chapter: Chapter): String {
    val num = (chapter.number.toDoubleOrNull()
        ?: extractChapterNumber(chapter.title)?.toDoubleOrNull())
    if (num != null) {
        val asLong = num.toLong()
        return if (num == asLong.toDouble()) "num:$asLong" else "num:$num"
    }
    val cleanTitle = chapter.title.trim().lowercase().replace(Regex("\\s+"), " ")
    if (cleanTitle.isNotBlank()) return "title:$cleanTitle"
    return "id:${chapter.id}"
}

/**
 * Merges duplicate chapters that represent the same chapter number/title,
 * keeping downloaded pages, read status, and the freshest remote URL.
 */
fun deduplicateChapters(chapters: List<Chapter>): List<Chapter> {
    if (chapters.size <= 1) return chapters
    val groups = LinkedHashMap<String, MutableList<Chapter>>()
    for (ch in chapters) {
        groups.getOrPut(canonicalChapterKey(ch)) { mutableListOf() }.add(ch)
    }
    return groups.values.map { group ->
        if (group.size == 1) {
            group[0]
        } else {
            val primary = group.firstOrNull { it.pages.isNotEmpty() }
                ?: group.firstOrNull { it.read || it.lastReadAt > 0L }
                ?: group.first()
            val freshestRemote = group.firstOrNull { !it.remoteId.isNullOrBlank() && it.pages.isEmpty() }
                ?: group.firstOrNull { !it.remoteId.isNullOrBlank() }
                ?: primary
            primary.copy(
                remoteId = freshestRemote.remoteId ?: primary.remoteId,
                pageCountHint = group.maxOf { it.pageCountHint },
                read = group.any { it.read },
                lastPage = group.maxOf { it.lastPage },
                lastReadAt = group.maxOf { it.lastReadAt },
                addedAt = group.minOf { it.addedAt }
            )
        }
    }
}

data class MergeChaptersResult(
    val chapters: List<Chapter>,
    val addedChapters: List<Chapter>
) {
    val addedCount: Int get() = addedChapters.size

    /**
     * Picks the highest-numbered newly added chapter (or latest by timestamp if unnumbered)
     * so notifications & Updates always report the actual latest dropped chapter.
     */
    val newestAddedChapter: Chapter?
        get() = addedChapters.maxWithOrNull(
            compareBy<Chapter> {
                it.number.toDoubleOrNull()
                    ?: extractChapterNumber(it.title)?.toDoubleOrNull()
                    ?: Double.NEGATIVE_INFINITY
            }.thenBy { it.addedAt }
        )
}

/**
 * Merges freshly fetched remote chapters into existing chapters without duplicating
 * downloaded or read chapters when a source changes URLs or scanlators.
 * Ensures genuinely newly discovered chapters always get an `addedAt` strictly newer
 * than pre-existing chapters even when sources emit missing (`0`) or midnight dates.
 */
fun mergeRemoteChaptersDetailed(
    existing: List<Chapter>,
    incoming: List<Chapter>,
    now: Long = System.currentTimeMillis()
): MergeChaptersResult {
    val cleanExisting = deduplicateChapters(existing)
    // Deduplicate incoming first so sources returning multiple scanlations for the same
    // chapter number (e.g. MangaDex, Comick) never inflate addedCount on every refresh.
    val cleanIncoming = deduplicateChapters(incoming)
    val byRemote = LinkedHashMap<String, Chapter>()
    val byCanonical = LinkedHashMap<String, Chapter>()
    cleanExisting.forEach { ch ->
        normalizeRemoteKey(ch.remoteId)?.let { byRemote.putIfAbsent(it, ch) }
        byCanonical.putIfAbsent(canonicalChapterKey(ch), ch)
    }
    val existingMaxAddedAt = cleanExisting.maxOfOrNull { it.addedAt } ?: 0L
    val freshBaseTs = if (cleanExisting.isNotEmpty()) maxOf(now, existingMaxAddedAt + 1L) else now
    var newSeq = 0L

    val consumedIds = HashSet<String>()
    val added = mutableListOf<Chapter>()
    val merged = cleanIncoming.map { fresh ->
        val rKey = normalizeRemoteKey(fresh.remoteId)
        val cKey = canonicalChapterKey(fresh)
        val matched = (rKey?.let { byRemote[it] } ?: byCanonical[cKey])
            ?.takeIf { it.id !in consumedIds }
        if (matched != null) {
            consumedIds += matched.id
            matched.copy(
                title = fresh.title.ifBlank { matched.title },
                number = fresh.number.ifBlank { matched.number },
                remoteId = fresh.remoteId ?: matched.remoteId,
                pageCountHint = if (fresh.pageCountHint > 0) fresh.pageCountHint else matched.pageCountHint,
                scanlator = fresh.scanlator.ifBlank { matched.scanlator }
            )
        } else {
            val alreadyExisted = (rKey != null && rKey in byRemote) || cKey in byCanonical
            val stamped = if (!alreadyExisted && cleanExisting.isNotEmpty() && fresh.addedAt <= existingMaxAddedAt) {
                fresh.copy(addedAt = freshBaseTs + (newSeq++))
            } else {
                fresh
            }
            if (!alreadyExisted) added += stamped
            stamped
        }
    }
    val kept = cleanExisting.filter { it.id !in consumedIds && (it.pages.isNotEmpty() || it.read || it.lastReadAt > 0L) }
    val finalList = deduplicateChapters(merged + kept)
    return MergeChaptersResult(chapters = finalList, addedChapters = added)
}

/**
 * Merges freshly fetched remote chapters into existing chapters without duplicating
 * downloaded or read chapters when a source changes URLs or scanlators.
 * Returns Pair(mergedChapters, newlyAddedCount).
 */
fun mergeRemoteChapters(
    existing: List<Chapter>,
    incoming: List<Chapter>
): Pair<List<Chapter>, Int> {
    val result = mergeRemoteChaptersDetailed(existing, incoming)
    return result.chapters to result.addedCount
}
