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
    val chapterOrder: String = "asc"
) {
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
    val autoUpdateLibrary: Boolean = false,
    val updateInterval: String = "12h",
    val updateOnlyUnread: Boolean = true,
    val skipEntry: Boolean = false,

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
    val readerBrightness: Float = 1f,
    val readerPreload: Int = 3,
    val readerAutoNextChapter: Boolean = true,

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

    // --------------------------------------------------------------- advanced
    val incognito: Boolean = false,
    val showNsfw: Boolean = false,
    val showNsfwSources: Boolean = false,
    val extensionUpdates: Boolean = true,
    val backupReminder: Boolean = true,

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
    val settings: Settings = Settings(),
    val categories: List<Category> = emptyList(),
    val seeded: Boolean = false,
    val version: Int = 2,
    val lastBackupAt: Long = 0L,
    val lastLibraryUpdateAt: Long = 0L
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
