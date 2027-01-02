package com.kurizu.kizuna

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.ExtensionManager
import com.kurizu.kizuna.data.ImageHeaders
import com.kurizu.kizuna.data.KizunaRepository
import com.kurizu.kizuna.data.LibraryUpdateWorker
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.MangaDexApi
import com.kurizu.kizuna.data.NovelSourceRegistry
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SManga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.RemoteManga
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.data.parseDate
import com.kurizu.kizuna.data.toManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.UnknownHostException
import java.util.Locale

data class BrowseUiState(
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val items: List<RemoteManga> = emptyList(),
    val query: String = "",
    val sort: String = "popular",
    val tag: String? = null,
    val offset: Int = 0,
    val endReached: Boolean = false
)

data class NovelIllustration(
    val chapterId: String,
    val chapterTitle: String,
    val chapterNumber: String,
    val src: String
)

data class RemotePreviewInfo(
    val chapterCount: Int? = null,
    val latestChapter: String? = null,
    val description: String? = null,
    val author: String? = null,
    val previewManga: Manga? = null,
    val loading: Boolean = true,
    val error: Boolean = false,
    val errorMessage: String? = null,
    val webViewUrl: String? = null
)

data class SourceSearchResult(
    val sourceId: String,
    val sourceName: String,
    val language: String,
    val items: List<RemoteManga> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null
)

data class GlobalSearchState(
    val query: String = "",
    val active: Boolean = false,
    val searching: Boolean = false,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val usingPinned: Boolean = false,
    val results: List<SourceSearchResult> = emptyList()
)

data class DownloadProgress(
    val mangaId: String,
    val mangaTitle: String,
    val currentChapterId: String,
    val currentChapterTitle: String,
    val completedChapters: Int,
    val totalChapters: Int,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val queuedItems: List<Pair<String, String>> = emptyList(),
    val paused: Boolean = false
) {
    val queuedChapterIds: Set<String> get() = queuedItems.map { it.second }.toSet()
}

data class UpdateScanState(
    val scanning: Boolean = false,
    val checkedCount: Int = 0,
    val totalCount: Int = 0,
    val currentTitle: String = "",
    val newChaptersFound: Int = 0,
    val updatedTitlesCount: Int = 0,
    val failures: Int = 0,
    val recentDrops: List<com.kurizu.kizuna.data.UpdatedTitleSummary> = emptyList(),
    val lastScanAt: Long = 0L
)

class KizunaViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = KizunaRepository.get(app)
    private val api = MangaDexApi()
    val extensionManager = ExtensionManager(app)

    val state: StateFlow<PersistedState> = repo.state
    val repoLoaded: StateFlow<Boolean> = repo.loaded
    @Volatile
    private var initialStartupComplete = false
    @Volatile
    private var lastResumeAt = 0L

    private val _extensionBrowse = MutableStateFlow(BrowseUiState())
    val extensionBrowse = _extensionBrowse.asStateFlow()
    private val _selectedExtensionSourceId = MutableStateFlow<Long?>(null)
    val selectedExtensionSourceId = _selectedExtensionSourceId.asStateFlow()
    private val extensionMangaMap = java.util.concurrent.ConcurrentHashMap<String, Pair<Source, SManga>>()
    private var extensionPage = 1
    private var extensionBrowseSourceId: Long? = null
    private var extensionBrowseJob: Job? = null

    private val _activeSourceId = MutableStateFlow<String?>(null)
    val activeSourceId = _activeSourceId.asStateFlow()

    private val _browseTab = MutableStateFlow("sources")
    val browseTab = _browseTab.asStateFlow()

    private val _repoStatus = MutableStateFlow<List<ExtensionManager.RepoStatus>>(emptyList())
    val repoStatus = _repoStatus.asStateFlow()

    private val _lastExtensionRefresh = MutableStateFlow(0L)
    val lastExtensionRefresh = _lastExtensionRefresh.asStateFlow()

    private val _busy = MutableStateFlow<String?>(null)
    val busy = _busy.asStateFlow()

    /** Transient unshelved manga opened for chapter preview/verification from Browse. */
    private val _previewManga = MutableStateFlow<Manga?>(null)
    val previewManga = _previewManga.asStateFlow()

    fun setPreviewManga(manga: Manga?) {
        _previewManga.value = manga
    }

    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private val _updateScanState = MutableStateFlow(UpdateScanState())
    val updateScanState = _updateScanState.asStateFlow()
    private val _unseenUpdatesCount = MutableStateFlow(0)
    val unseenUpdatesCount = _unseenUpdatesCount.asStateFlow()
    @Volatile
    private var isViewingUpdates: Boolean = false
    private var updateScanJob: Job? = null
    private var lastForegroundAutoScanAt: Long = 0L

    fun setViewingUpdates(viewing: Boolean) {
        isViewingUpdates = viewing
        if (viewing) {
            clearUnseenUpdates()
        }
    }

    fun clearUnseenUpdates() {
        _unseenUpdatesCount.value = 0
        LibraryUpdateWorker.cancelUpdateNotification(getApplication())
    }

    fun cancelUpdateScan() {
        updateScanJob?.cancel()
        updateScanJob = null
        _refreshing.value = false
        _updateScanState.update { it.copy(scanning = false, currentTitle = "") }
    }

    private val _downloads = MutableStateFlow<DownloadProgress?>(null)
    val downloads = _downloads.asStateFlow()
    private val _downloadsPaused = MutableStateFlow(false)
    val downloadsPaused = _downloadsPaused.asStateFlow()
    private val downloadLock = Any()
    private val downloadQueue = mutableListOf<Pair<String, String>>()
    private val activeDownloadCalls = java.util.concurrent.ConcurrentHashMap.newKeySet<okhttp3.Call>()
    private var downloadJob: Job? = null
    private var activeChapterJob: Job? = null
    @Volatile
    private var cancelledActiveChapterId: String? = null
    private var downloadBatchCompleted = 0
    private var downloadBatchTotal = 0

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val message = _message.asSharedFlow()

    private val _browse = MutableStateFlow(BrowseUiState())
    val browse = _browse.asStateFlow()

    private val _globalSearch = MutableStateFlow(GlobalSearchState())
    val globalSearch = _globalSearch.asStateFlow()
    private var globalSearchJob: Job? = null
    private val remotePreviewCache = java.util.concurrent.ConcurrentHashMap<String, RemotePreviewInfo>()

    private val _storage = MutableStateFlow(0L)
    val storage = _storage.asStateFlow()

    private val _appUpdate = MutableStateFlow<com.kurizu.kizuna.data.AppUpdateInfo?>(null)
    val appUpdate = _appUpdate.asStateFlow()
    private val _appUpdateProgress = MutableStateFlow<Float?>(null)
    val appUpdateProgress = _appUpdateProgress.asStateFlow()
    private val _checkingAppUpdate = MutableStateFlow(false)
    val checkingAppUpdate = _checkingAppUpdate.asStateFlow()
    private val _appUpdateStatus = MutableStateFlow<String?>(null)
    val appUpdateStatus = _appUpdateStatus.asStateFlow()

    private val remotePageCache = object : LinkedHashMap<String, List<String>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean =
            size > 12
    }

    /** chapterId -> per-page local file path once a page has been prefetched. */
    private val _prefetchedPages = MutableStateFlow<Map<String, List<String?>>>(emptyMap())
    val prefetchedPages = _prefetchedPages.asStateFlow()
    private val prefetchJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    private val plainClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    init {
        com.kurizu.kizuna.data.DownloadServiceBridge.onTogglePause = { togglePauseDownloads() }
        com.kurizu.kizuna.data.DownloadServiceBridge.onCancelAll = { cancelAllDownloads() }
        // Run ALL cold-start I/O, extension loading, WebView UA warm-up, header registration,
        // and WorkManager scheduling on Dispatchers.IO so the Main Thread stays 100% responsive.
        viewModelScope.launch(Dispatchers.IO) {
            repo.awaitLoaded()
            refreshStorage()
            extensionManager.reloadInstalled()
            registerLibraryCoverHeaders()
            runCatching { LibraryUpdateWorker.schedule(getApplication(), state.value.settings) }
            runCatching { com.kurizu.kizuna.data.AutoBackupWorker.schedule(getApplication(), state.value.settings) }
            initialStartupComplete = true
            lastResumeAt = System.currentTimeMillis()
            maybeAutoUpdate()
            checkForAppUpdate(silent = true)
        }
    }

    fun webUrlForManga(manga: Manga): String? {
        val remote = manga.remoteId?.takeIf { it.isNotBlank() } ?: return null
        return when {
            manga.source == "mangadex" -> "https://mangadex.org/title/$remote"
            manga.source.startsWith("novel:") -> remote
            manga.source.startsWith("ext:") -> {
                val sid = manga.source.removePrefix("ext:").toLongOrNull() ?: return null
                val http = extensionManager.sourceById(sid) as? eu.kanade.tachiyomi.source.online.HttpSource ?: return null
                absoluteUrl(http.baseUrl, remote)
            }
            else -> null
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun isOnWifi(): Boolean {
        val cm = getApplication<Application>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun registerLibraryCoverHeaders() {
        val sourcesById = extensionManager.allSources().associateBy { it.id }
        state.value.library.forEach { manga ->
            if (!manga.cover.startsWith("http")) return@forEach
            when {
                manga.source.startsWith("ext:") -> {
                    val id = manga.source.removePrefix("ext:").toLongOrNull() ?: return@forEach
                    val httpSource = sourcesById[id] as? eu.kanade.tachiyomi.source.online.HttpSource ?: return@forEach
                    ImageHeaders.register(manga.cover, httpSource.headers)
                }
                manga.source.startsWith("novel:") -> {
                    val ns = NovelSourceRegistry.byId(manga.source) ?: return@forEach
                    ImageHeaders.register(
                        manga.cover,
                        okhttp3.Headers.headersOf(
                            "Referer", "${ns.baseUrl}/",
                            "User-Agent", eu.kanade.tachiyomi.ExtensionHost.network.defaultUserAgentProvider()
                        )
                    )
                }
            }
        }
    }

    private fun maybeAutoUpdate() {
        val settings = state.value.settings
        if (!settings.autoUpdateLibrary && !settings.liveUpdateScanner) return
        if (!isNetworkAvailable()) return
        if (settings.updateWifiOnly && !isOnWifi()) return
        val intervalMs = when {
            settings.liveUpdateScanner -> 15L * 60 * 1000L
            settings.updateInterval == "3h" -> 3L * 60 * 60 * 1000L
            settings.updateInterval == "6h" -> 6L * 60 * 60 * 1000L
            settings.updateInterval == "12h" -> 12L * 60 * 60 * 1000L
            settings.updateInterval == "24h" -> 24L * 60 * 60 * 1000L
            else -> return
        }
        val last = maxOf(state.value.lastLibraryUpdateAt, lastForegroundAutoScanAt)
        if (last > 0L && System.currentTimeMillis() - last < intervalMs) return
        lastForegroundAutoScanAt = System.currentTimeMillis()
        refreshAllRemote(silent = true)
    }

    fun onAppResumed() {
        if (!initialStartupComplete) return
        val now = System.currentTimeMillis()
        if (now - lastResumeAt < 3_000L) return
        lastResumeAt = now
        reloadExtensions()
        if (state.value.settings.liveUpdateScanner) {
            maybeAutoUpdate()
        }
    }

    fun importFileUri(uri: Uri) {
        val app = getApplication<Application>()
        val mime = runCatching { app.contentResolver.getType(uri).orEmpty().lowercase() }.getOrDefault("")
        val name = runCatching {
            app.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment.orEmpty() }.lowercase()
        when {
            mime.contains("epub") || name.endsWith(".epub") -> importEpub(uri)
            mime.contains("pdf") || name.endsWith(".pdf") -> importPdf(uri)
            else -> importCbz(uri)
        }
    }

    val installedExtensions = extensionManager.installed
    val availableExtensions = extensionManager.available
    val extensionsLoading = extensionManager.loading

    // ---------------------------------------------------------------- imports

    fun importCbz(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "unpacking your comic..."
            try {
                val result = repo.importCbz(uri)
                if (result.added.isNotEmpty()) {
                    val manga = result.added.first()
                    val pages = manga.chapters.firstOrNull()?.pageCount ?: 0
                    _message.emit("Added “${manga.title}” · $pages pages")
                } else {
                    _message.emit(result.message ?: "That import didn't work.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
                refreshStorage()
            }
        }
    }

    fun importEpub(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "unpacking your light novel..."
            try {
                val result = repo.importEpub(uri)
                if (result.added.isNotEmpty()) {
                    val novel = result.added.first()
                    _message.emit("Added “${novel.title}” · ${novel.chapters.size} chapters")
                } else {
                    _message.emit(result.message ?: "That EPUB couldn't be imported.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
                refreshStorage()
            }
        }
    }

    fun importPdf(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "reading your pdf..."
            try {
                val result = repo.importPdf(uri)
                if (result.added.isNotEmpty()) {
                    val book = result.added.first()
                    val detail = if (book.isNovel) "${book.chapters.size} chapters"
                    else "${book.chapters.firstOrNull()?.pageCount ?: 0} pages"
                    _message.emit("Added “${book.title}” · $detail ♡")
                } else {
                    _message.emit(result.message ?: "That PDF couldn't be imported.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
                refreshStorage()
            }
        }
    }

    fun importTree(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "digging through your folder..."
            try {
                val result = repo.importTree(uri)
                when {
                    result.added.isNotEmpty() -> {
                        val extra = if (result.failed > 0) " · ${result.failed} skipped" else ""
                        _message.emit("Added ${result.added.size} title${if (result.added.size == 1) "" else "s"}$extra")
                    }
                    else -> _message.emit(result.message ?: "No comics found in that folder.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
                refreshStorage()
            }
        }
    }

    fun deleteManga(mangaId: String) {
        purgeDeletedFromDownloads(setOf(mangaId))
        viewModelScope.launch {
            repo.deleteManga(mangaId)
            _message.emit("Removed from your shelf.")
            refreshStorage()
        }
    }

    fun deleteMangas(mangaIds: Set<String>) {
        if (mangaIds.isEmpty()) return
        purgeDeletedFromDownloads(mangaIds)
        viewModelScope.launch {
            repo.deleteMangas(mangaIds)
            val count = mangaIds.size
            _message.emit("Removed $count title${if (count == 1) "" else "s"} from your shelf.")
            refreshStorage()
        }
    }

    private fun purgeDeletedFromDownloads(mangaIds: Set<String>) {
        var cancelActive = false
        synchronized(downloadLock) {
            val before = downloadQueue.size
            downloadQueue.removeAll { it.first in mangaIds }
            val removed = before - downloadQueue.size
            if (removed > 0) {
                downloadBatchTotal = (downloadBatchTotal - removed).coerceAtLeast(downloadBatchCompleted)
            }
            val current = _downloads.value
            if (current != null) {
                if (current.mangaId in mangaIds) {
                    cancelActive = true
                    cancelledActiveChapterId = current.currentChapterId
                } else if (removed > 0) {
                    _downloads.value = current.copy(
                        totalChapters = downloadBatchTotal,
                        queuedItems = downloadQueue.toList()
                    )
                }
            }
        }
        if (cancelActive) {
            activeDownloadCalls.forEach { runCatching { it.cancel() } }
            activeDownloadCalls.clear()
            activeChapterJob?.cancel()
        }
    }

    fun deleteDownloadsForMangas(mangaIds: Set<String>) {
        if (mangaIds.isEmpty()) return
        viewModelScope.launch {
            var totalChapters = 0
            var touchedMangas = 0
            val targets = state.value.library.filter {
                it.id in mangaIds && (it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:"))
            }
            for (manga in targets) {
                val count = manga.chapters.count { it.pages.isNotEmpty() }
                if (count > 0) {
                    totalChapters += count
                    touchedMangas++
                    withContext(Dispatchers.IO) {
                        File(getApplication<Application>().filesDir, "library/${manga.id}/offline").deleteRecursively()
                    }
                    val fresh = state.value.library.firstOrNull { it.id == manga.id } ?: manga
                    repo.replaceManga(
                        fresh.copy(chapters = fresh.chapters.map { it.copy(pages = emptyList()) })
                    )
                }
            }
            refreshStorage()
            _message.emit(
                if (totalChapters > 0) {
                    "Deleted $totalChapters downloaded chapter${if (totalChapters == 1) "" else "s"} across $touchedMangas title${if (touchedMangas == 1) "" else "s"}."
                } else {
                    "Selected titles have no downloaded chapters."
                }
            )
        }
    }

    fun deleteAllImports() {
        viewModelScope.launch {
            _busy.value = "tidying up..."
            val count = repo.deleteAllImports()
            _busy.value = null
            _message.emit(if (count > 0) "Deleted $count imported title${if (count == 1) "" else "s"}." else "No imported titles to delete.")
            refreshStorage()
        }
    }

    // ---------------------------------------------------------------- reading

    fun markRead(mangaId: String, chapterId: String, read: Boolean) {
        viewModelScope.launch {
            repo.markRead(mangaId, chapterId, read)
            if (read && state.value.settings.trackingAuto) {
                syncMangaTrackers(mangaId, silent = true)
            }
        }
    }

    fun markAllRead(mangaId: String) {
        viewModelScope.launch {
            repo.markAllRead(mangaId)
            _message.emit("Marked every chapter as read.")
        }
    }

    fun markMangasRead(mangaIds: Set<String>, read: Boolean) {
        if (mangaIds.isEmpty()) return
        viewModelScope.launch {
            repo.markMangasReadState(mangaIds, read)
            val label = if (read) "read" else "unread"
            _message.emit("Marked ${mangaIds.size} title${if (mangaIds.size == 1) "" else "s"} as $label.")
        }
    }

    fun saveProgress(
        mangaId: String,
        chapterId: String,
        page: Int,
        totalPages: Int = 0,
        markRead: Boolean = false
    ) {
        if (mangaId.startsWith("preview-") || state.value.library.none { it.id == mangaId }) return
        viewModelScope.launch {
            val settings = state.value.settings
            val finished = markRead || (totalPages > 0 && page >= totalPages - 1)
            repo.saveProgress(
                mangaId = mangaId,
                chapterId = chapterId,
                page = page,
                totalPages = totalPages,
                markRead = markRead,
                recordHistory = !settings.incognito
            )
            if (finished && settings.trackingAuto && !settings.incognito) {
                syncMangaTrackers(mangaId, silent = true)
            }
            if (finished && settings.removeAfterRead) {
                val manga = state.value.library.firstOrNull { it.id == mangaId }
                val chapter = manga?.chapters?.firstOrNull { it.id == chapterId }
                if (manga != null && chapter != null &&
                    chapter.pages.isNotEmpty() &&
                    (manga.source == "mangadex" || manga.source.startsWith("ext:") || manga.source.startsWith("novel:"))
                ) {
                    withContext(Dispatchers.IO) {
                        File(getApplication<Application>().filesDir, "library/$mangaId/offline/$chapterId").deleteRecursively()
                    }
                    val fresh = state.value.library.firstOrNull { it.id == mangaId } ?: manga
                    repo.replaceManga(
                        fresh.copy(
                            chapters = fresh.chapters.map {
                                if (it.id == chapterId) it.copy(pages = emptyList()) else it
                            }
                        )
                    )
                    refreshStorage()
                }
            }
        }
    }

    fun setStatus(mangaId: String, status: String) {
        viewModelScope.launch { repo.setStatus(mangaId, status) }
    }

    fun setChapterOrder(mangaId: String, order: String) {
        viewModelScope.launch { repo.setChapterOrder(mangaId, order) }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            val prev = state.value.settings
            val next = transform(prev)
            repo.setSettings(next)
            val scheduleUpdates = prev.autoUpdateLibrary != next.autoUpdateLibrary ||
                prev.updateInterval != next.updateInterval ||
                prev.updateWifiOnly != next.updateWifiOnly
            val scheduleBackup = prev.autoBackupInterval != next.autoBackupInterval
            if (scheduleUpdates || scheduleBackup) {
                withContext(Dispatchers.IO) {
                    if (scheduleUpdates) runCatching { LibraryUpdateWorker.schedule(getApplication(), next) }
                    if (scheduleBackup) runCatching { com.kurizu.kizuna.data.AutoBackupWorker.schedule(getApplication(), next) }
                }
            }
        }
    }

    fun recordReadingSeconds(seconds: Long) {
        if (seconds <= 0L || state.value.settings.incognito) return
        viewModelScope.launch {
            repo.recordReadingSeconds(seconds)
        }
    }

    fun runAutoBackupNow(onDone: (List<File>) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = "saving local backup..."
            try {
                val maxFiles = state.value.settings.autoBackupMaxFiles
                val file = com.kurizu.kizuna.data.AutoBackupWorker.performBackup(getApplication(), repo, maxFiles)
                onDone(com.kurizu.kizuna.data.AutoBackupWorker.listBackups(getApplication()))
                _message.emit("Saved backup ${file.name} ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun listAutoBackups(): List<File> =
        com.kurizu.kizuna.data.AutoBackupWorker.listBackups(getApplication())

    fun restoreAutoBackup(file: File) {
        viewModelScope.launch {
            _busy.value = "restoring auto-backup..."
            try {
                val text = withContext(Dispatchers.IO) { file.readText(Charsets.UTF_8) }
                val count = repo.importJson(text)
                refreshStorage()
                _message.emit("Restored $count title${if (count == 1) "" else "s"} from ${file.name} ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun resolveDefaultCategoriesForAdd(isNovel: Boolean): List<String> {
        val s = state.value.settings
        val cats = state.value.categories
        return when (s.defaultCategoryId) {
            "none" -> emptyList()
            "" -> {
                val match = if (isNovel) {
                    cats.firstOrNull {
                        it.id == KizunaRepository.CAT_NOVELS_ID ||
                            it.name.equals("Novels", ignoreCase = true) ||
                            it.name.equals("Novel", ignoreCase = true)
                    }
                } else {
                    cats.firstOrNull {
                        it.id == KizunaRepository.CAT_MANGA_ID ||
                            it.name.equals("Manga", ignoreCase = true)
                    }
                }
                listOfNotNull(match?.id)
            }
            else -> cats.firstOrNull { it.id == s.defaultCategoryId }?.let { listOf(it.id) } ?: emptyList()
        }
    }

    fun moveCategory(categoryId: String, delta: Int) {
        viewModelScope.launch { repo.moveCategory(categoryId, delta) }
    }

    // -------------------------------------------------------------- categories

    fun addCategory(name: String, onCreated: (com.kurizu.kizuna.data.Category) -> Unit = {}) {
        viewModelScope.launch {
            val category = repo.addCategory(name)
            if (category != null) {
                onCreated(category)
                _message.emit("Created “${category.name}”.")
            } else {
                _message.emit("Give the category a name first.")
            }
        }
    }

    fun restoreBuiltInCategory(kind: String, onCreated: (com.kurizu.kizuna.data.Category) -> Unit = {}) {
        viewModelScope.launch {
            val category = repo.restoreBuiltInCategory(kind)
            onCreated(category)
            _message.emit("Restored “${category.name}” category ♡")
        }
    }

    fun setMangasCategories(
        mangaIds: Set<String>,
        addCategoryIds: Set<String>,
        removeCategoryIds: Set<String>
    ) {
        if (mangaIds.isEmpty()) return
        viewModelScope.launch {
            repo.setMangasCategories(mangaIds, addCategoryIds, removeCategoryIds)
            _message.emit("Updated categories for ${mangaIds.size} title${if (mangaIds.size == 1) "" else "s"}.")
        }
    }

    fun renameCategory(categoryId: String, name: String) {
        viewModelScope.launch { repo.renameCategory(categoryId, name) }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repo.deleteCategory(categoryId)
            _message.emit("Category deleted.")
        }
    }

    fun toggleCategory(mangaId: String, categoryId: String, selected: Boolean) {
        viewModelScope.launch { repo.setMangaCategory(mangaId, categoryId, selected) }
    }

    // ------------------------------------------------------------- backup/restore

    fun backupTo(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "writing backup..."
            try {
                val json = repo.exportJson()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray())
                    } ?: throw IOException("Could not open that file.")
                }
                repo.markBackupDone()
                _message.emit("Backup saved ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun restoreFrom(uri: Uri) {
        viewModelScope.launch {
            _busy.value = "restoring backup..."
            try {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IOException("Could not read that file.")
                }
                val count = repo.importJson(text)
                extensionManager.reloadInstalled()
                _message.emit("Restored $count title${if (count == 1) "" else "s"} from backup ♡")
                refreshStorage()
            } catch (t: Throwable) {
                _message.emit("That doesn't look like a Kizuna backup.")
            } finally {
                _busy.value = null
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            _busy.value = "cleaning cache..."
            val freed = repo.clearCache()
            _prefetchedPages.value = emptyMap()
            synchronized(remotePageCache) { remotePageCache.clear() }
            ImageHeaders.clear()
            _busy.value = null
            _message.emit("Freed ${formatBytes(freed)}.")
            refreshStorage()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
            _message.emit("History cleared.")
        }
    }

    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            _storage.value = repo.storageBytes()
        }
    }

    // --------------------------------------------------------------- mangadex

    fun loadPopular(force: Boolean = false) {
        val current = _browse.value
        if (current.loading) return
        if (!force && current.items.isNotEmpty() && current.query.isBlank() && current.sort == "popular" && current.tag == null) return
        browseRemote(sort = "popular", query = "", tag = null, reset = true)
    }

    fun searchRemote(query: String) {
        val current = _browse.value
        browseRemote(sort = current.sort, query = query, tag = current.tag, reset = true)
    }

    fun setRemoteSort(sort: String) {
        val current = _browse.value
        browseRemote(sort = sort, query = current.query, tag = current.tag, reset = true)
    }

    fun toggleRemoteTag(tag: String) {
        val current = _browse.value
        val nextTag = if (current.tag.equals(tag, ignoreCase = true)) null else tag
        browseRemote(sort = current.sort, query = current.query, tag = nextTag, reset = true)
    }

    private fun browseRemote(sort: String, query: String, tag: String?, reset: Boolean) {
        viewModelScope.launch {
            _browse.update {
                it.copy(
                    loading = true,
                    error = null,
                    query = query,
                    sort = sort,
                    tag = tag,
                    items = if (reset) emptyList() else it.items,
                    offset = 0,
                    endReached = false
                )
            }
            runCatching { api.browse(sort = sort, query = query, tag = tag, offset = 0, includeNsfw = state.value.settings.showNsfw) }
                .onSuccess { raw ->
                    val items = raw.distinctBy { it.id }
                    _browse.update {
                        it.copy(
                            loading = false,
                            items = items,
                            offset = raw.size,
                            endReached = raw.size < 24
                        )
                    }
                }
                .onFailure { error ->
                    _browse.update { it.copy(loading = false, error = friendlyError(error)) }
                }
        }
    }

    fun loadMoreRemote() {
        val current = _browse.value
        if (current.loading || current.loadingMore || current.endReached) return
        viewModelScope.launch {
            _browse.update { it.copy(loadingMore = true) }
            runCatching {
                api.browse(
                    sort = current.sort,
                    query = current.query,
                    tag = current.tag,
                    offset = current.offset,
                    includeNsfw = state.value.settings.showNsfw
                )
            }.onSuccess { raw ->
                _browse.update {
                    it.copy(
                        loadingMore = false,
                        items = (it.items + raw).distinctBy { m -> m.id },
                        offset = it.offset + raw.size,
                        endReached = raw.size < 24
                    )
                }
            }.onFailure { error ->
                _browse.update { it.copy(loadingMore = false, error = friendlyError(error)) }
            }
        }
    }

    fun addRemote(
        remote: RemoteManga,
        categoryIds: List<String> = emptyList(),
        onAdded: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = "wiring up “${remote.title}”..."
            try {
                val chapters = withContext(Dispatchers.IO) { api.chapters(remote.id) }
                if (chapters.isEmpty()) {
                    _message.emit("No readable chapters found for that one.")
                    return@launch
                }
                val manga = remote.toManga(chapters).copy(categoryIds = categoryIds.distinct())
                val added = repo.addManga(manga)
                if (added) {
                    _message.emit("Added “${manga.title}” · ${chapters.size} chapters")
                    refreshStorage()
                    onAdded(manga.id)
                } else {
                    _message.emit("That one is already on your shelf.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun refreshRemote(mangaId: String, showOverlay: Boolean = false) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return
        if (manga.source.startsWith("ext:")) {
            refreshExtensionManga(mangaId, showOverlay)
            return
        }
        if (manga.source.startsWith("novel:")) {
            refreshNovelManga(mangaId, showOverlay)
            return
        }
        if (manga.remoteId == null) return
        viewModelScope.launch {
            _refreshing.value = true
            if (showOverlay) _busy.value = "checking for new chapters..."
            try {
                val newCount = refreshMangaInternal(manga)
                _message.emit(
                    if (newCount > 0) "Found $newCount new chapter${if (newCount == 1) "" else "s"} ♡"
                    else "You're up to date."
                )
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _refreshing.value = false
                if (showOverlay) _busy.value = null
            }
        }
    }

    private fun refreshExtensionManga(mangaId: String, showOverlay: Boolean = false) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return
        viewModelScope.launch {
            _refreshing.value = true
            if (showOverlay) _busy.value = "checking for new chapters..."
            try {
                val newCount = refreshExtensionInternal(manga)
                _message.emit(if (newCount > 0) "Found $newCount new chapter${if (newCount == 1) "" else "s"} ♡" else "You're up to date.")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _refreshing.value = false
                if (showOverlay) _busy.value = null
            }
        }
    }

    private suspend fun refreshExtensionInternal(manga: Manga): Int {
        val sourceId = manga.source.removePrefix("ext:").toLongOrNull() ?: return 0
        val source = extensionManager.sourceById(sourceId) ?: return 0
        val httpSource = source as? eu.kanade.tachiyomi.source.online.HttpSource
        val smanga = eu.kanade.tachiyomi.source.model.SManga.create().apply {
            url = manga.remoteId ?: ""
            title = manga.title
            thumbnail_url = manga.cover.takeIf { it.isNotBlank() }
        }
        // Fetch both details & chapters so extensions that rotate manga URLs/slugs (Asura, Madara/Aqua, etc.)
        // update remoteId and metadata alongside the refreshed chapter list.
        val update = withContext(Dispatchers.IO) { source.getMangaUpdate(smanga, emptyList(), true, true) }
        if (update.chapters.isEmpty()) return 0
        val latest = state.value.library.firstOrNull { it.id == manga.id } ?: manga
        val incoming = update.chapters.map { sch ->
            Chapter(
                id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                title = sch.name.ifBlank { "Chapter" },
                number = chapterNumberFor(sch, ""),
                pages = emptyList(),
                pageCountHint = 0,
                remoteId = sch.url,
                addedAt = normalizeDate(sch.date_upload),
                scanlator = sch.scanlator.orEmpty()
            )
        }
        val (finalChapters, addedCount) = com.kurizu.kizuna.data.mergeRemoteChapters(latest.chapters, incoming)
        val refreshedRemoteId = update.manga.url.takeIf { it.isNotBlank() } ?: latest.remoteId
        val refreshedCover = update.manga.thumbnail_url?.takeIf { it.isNotBlank() }?.let {
            absoluteUrl(httpSource?.baseUrl.orEmpty(), it)
        }?.takeIf { it.isNotBlank() } ?: latest.cover
        val refreshedTags = update.manga.getGenres()?.takeIf { it.isNotEmpty() } ?: latest.tags
        val nextDesc = update.manga.description?.takeIf { it.isNotBlank() } ?: latest.description
        val nextAuthor = update.manga.author?.takeIf { it.isNotBlank() } ?: latest.author
        val nextLatestAt = finalChapters.maxOfOrNull { it.addedAt } ?: latest.latestAt
        val changed = addedCount > 0 ||
            finalChapters.size != latest.chapters.size ||
            refreshedRemoteId != latest.remoteId ||
            refreshedCover != latest.cover ||
            refreshedTags != latest.tags ||
            nextDesc != latest.description ||
            nextAuthor != latest.author
        if (changed) {
            repo.replaceManga(
                latest.copy(
                    remoteId = refreshedRemoteId,
                    cover = refreshedCover,
                    tags = refreshedTags,
                    description = nextDesc,
                    author = nextAuthor,
                    chapters = finalChapters,
                    latestAt = nextLatestAt
                )
            )
        }
        return addedCount
    }

    private fun refreshNovelManga(mangaId: String, showOverlay: Boolean = false) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return
        viewModelScope.launch {
            _refreshing.value = true
            if (showOverlay) _busy.value = "checking for new chapters..."
            try {
                val newCount = refreshNovelInternal(manga)
                _message.emit(if (newCount > 0) "Found $newCount new chapter${if (newCount == 1) "" else "s"} ♡" else "You're up to date.")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _refreshing.value = false
                if (showOverlay) _busy.value = null
            }
        }
    }

    private suspend fun refreshNovelInternal(manga: Manga): Int {
        val source = NovelSourceRegistry.byId(manga.source) ?: return 0
        val novelUrl = manga.remoteId ?: return 0
        val detail = withContext(Dispatchers.IO) { source.fetchDetail(novelUrl) }
        if (detail.chapters.isEmpty()) return 0
        val latest = state.value.library.firstOrNull { it.id == manga.id } ?: manga
        val now = System.currentTimeMillis()
        val incoming = detail.chapters.mapIndexed { idx, ch ->
            Chapter(
                id = "nov-${source.id}-${ch.url.hashCode().toUInt()}",
                title = ch.title,
                number = ch.number,
                pages = emptyList(),
                pageCountHint = 0,
                remoteId = ch.url,
                addedAt = now + idx
            )
        }
        val (finalChapters, addedCount) = com.kurizu.kizuna.data.mergeRemoteChapters(latest.chapters, incoming)
        if (addedCount > 0 || finalChapters.size != latest.chapters.size) {
            repo.replaceManga(
                latest.copy(
                    chapters = finalChapters,
                    latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: latest.latestAt
                )
            )
        }
        return addedCount
    }

    /**
     * Optimized live update scanner for both manga/manhwa and light novels:
     * - Single-flight & cancellable (no overlapping scans).
     * - Prioritizes recently read titles and skips finished/dropped series when configured.
     * - Up to 3 distinct sources scanned concurrently with per-source mutex & polite pacing
     *   plus 18s per-title timeout so one slow source never stalls the scanner.
     * - Lightweight chapter-only checks + single batched disk write at the end.
     * - Posts rich Kizuna notifications and updates the live Updates badge when new chapters drop.
     */
    fun refreshAllRemote(silent: Boolean = false, showOverlay: Boolean = false, forceAll: Boolean = false) {
        if (updateScanJob?.isActive == true) {
            if (!silent) _message.tryEmit("Live scanner is already running.")
            return
        }
        updateScanJob = viewModelScope.launch {
            val settings = state.value.settings
            val remotes = LibraryUpdateWorker.selectUpdateCandidates(
                library = state.value.library,
                skipCompleted = !forceAll && settings.updateOnlyUnread
            )
            if (remotes.isEmpty()) {
                if (!silent) _message.emit("No active online titles to scan — add one from Browse.")
                return@launch
            }
            if (!silent) _refreshing.value = true
            if (!silent && showOverlay) _busy.value = "scanning ${remotes.size} online title${if (remotes.size == 1) "" else "s"}..."

            _updateScanState.value = UpdateScanState(
                scanning = true,
                checkedCount = 0,
                totalCount = remotes.size,
                currentTitle = remotes.first().title,
                newChaptersFound = 0,
                updatedTitlesCount = 0,
                failures = 0,
                recentDrops = emptyList(),
                lastScanAt = state.value.lastLibraryUpdateAt
            )

            val globalGate = Semaphore(3)
            val sourceLocks = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.sync.Mutex>()
            val incomingByManga = java.util.concurrent.ConcurrentHashMap<String, List<Chapter>>()
            val previewDrops = java.util.Collections.synchronizedList(mutableListOf<com.kurizu.kizuna.data.UpdatedTitleSummary>())
            val checkedCounter = java.util.concurrent.atomic.AtomicInteger(0)
            val previewNewCounter = java.util.concurrent.atomic.AtomicInteger(0)
            val failureCounter = java.util.concurrent.atomic.AtomicInteger(0)

            var finalDrops = emptyList<com.kurizu.kizuna.data.UpdatedTitleSummary>()
            var finalNewCount = 0
            val autoDownloadPairs = mutableListOf<Pair<String, String>>()

            try {
                withContext(Dispatchers.IO) {
                    kotlinx.coroutines.coroutineScope {
                        remotes.map { manga ->
                            async(Dispatchers.IO) {
                                val srcLock = sourceLocks.getOrPut(manga.source) { kotlinx.coroutines.sync.Mutex() }
                                srcLock.withLock {
                                    globalGate.withPermit {
                                        _updateScanState.update { it.copy(currentTitle = manga.title) }
                                        val res = runCatching {
                                            kotlinx.coroutines.withTimeout(18_000L) {
                                                fetchIncomingChaptersLightweight(manga)
                                            }
                                        }
                                        res.onSuccess { incoming ->
                                            if (!incoming.isNullOrEmpty()) {
                                                incomingByManga[manga.id] = incoming
                                                // Preview count for live progress UI; authoritative merge happens
                                                // atomically inside repo.mergeScannedChapters() against live state.
                                                val preview = com.kurizu.kizuna.data.mergeRemoteChaptersDetailed(manga.chapters, incoming)
                                                if (preview.addedCount > 0) {
                                                    previewNewCounter.addAndGet(preview.addedCount)
                                                    val newest = preview.newestAddedChapter
                                                    val newestTitle = newest?.title.orEmpty()
                                                    val newestKey = newest?.let { com.kurizu.kizuna.data.canonicalChapterKey(it) } ?: newestTitle
                                                    previewDrops += com.kurizu.kizuna.data.UpdatedTitleSummary(
                                                        mangaId = manga.id,
                                                        title = manga.title,
                                                        isNovel = manga.isNovel,
                                                        newCount = preview.addedCount,
                                                        latestChapterTitle = newestTitle,
                                                        latestChapterKey = newestKey,
                                                        coverUrl = manga.cover
                                                    )
                                                }
                                            }
                                        }.onFailure { err ->
                                            if (err is kotlinx.coroutines.CancellationException) throw err
                                            failureCounter.incrementAndGet()
                                        }
                                        val done = checkedCounter.incrementAndGet()
                                        _updateScanState.update { cur ->
                                            cur.copy(
                                                checkedCount = done,
                                                newChaptersFound = previewNewCounter.get(),
                                                updatedTitlesCount = previewDrops.size,
                                                failures = failureCounter.get(),
                                                recentDrops = previewDrops.toList()
                                            )
                                        }
                                        kotlinx.coroutines.delay(100L)
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                }
            } finally {
                // Atomically merge scanned chapters into the LIVE library so reading progress,
                // downloads, or category edits made during the scan are never overwritten.
                val mergedByManga = if (incomingByManga.isNotEmpty()) {
                    repo.mergeScannedChapters(incomingByManga, markUpdated = true)
                } else {
                    repo.markLibraryUpdated()
                    emptyMap()
                }
                val liveById = state.value.library.associateBy { it.id }
                val authoritativeDrops = buildList {
                    mergedByManga.forEach { (mId, merged) ->
                        if (merged.addedCount <= 0) return@forEach
                        val liveManga = liveById[mId] ?: return@forEach
                        val newest = merged.newestAddedChapter
                        val newestTitle = newest?.title.orEmpty()
                        val newestKey = newest?.let { com.kurizu.kizuna.data.canonicalChapterKey(it) } ?: newestTitle
                        add(
                            com.kurizu.kizuna.data.UpdatedTitleSummary(
                                mangaId = liveManga.id,
                                title = liveManga.title,
                                isNovel = liveManga.isNovel,
                                newCount = merged.addedCount,
                                latestChapterTitle = newestTitle,
                                latestChapterKey = newestKey,
                                coverUrl = liveManga.cover
                            )
                        )
                        merged.addedChapters
                            .filter { it.pages.isEmpty() }
                            .forEach { ch -> autoDownloadPairs += (liveManga.id to ch.id) }
                    }
                }
                finalDrops = authoritativeDrops
                finalNewCount = authoritativeDrops.sumOf { it.newCount }

                lastForegroundAutoScanAt = System.currentTimeMillis()
                val failures = failureCounter.get()

                _updateScanState.value = UpdateScanState(
                    scanning = false,
                    checkedCount = checkedCounter.get(),
                    totalCount = remotes.size,
                    currentTitle = "",
                    newChaptersFound = finalNewCount,
                    updatedTitlesCount = finalDrops.size,
                    failures = failures,
                    recentDrops = finalDrops,
                    lastScanAt = lastForegroundAutoScanAt
                )
                if (!silent) _refreshing.value = false
                if (!silent && showOverlay) _busy.value = null

                if (finalDrops.isNotEmpty()) {
                    if (!isViewingUpdates) {
                        _unseenUpdatesCount.update { it + finalNewCount }
                    }
                    // Never buzz/vibrate with a system notification when the user manually
                    // refreshed inside the app or is already viewing the Updates tab.
                    if (silent && !isViewingUpdates && state.value.settings.notifyChapterUpdates) {
                        LibraryUpdateWorker.postUpdateNotification(getApplication(), finalDrops)
                    }
                    // Honor the "Auto-download new chapters" setting when new chapters drop.
                    val latestSettings = state.value.settings
                    if (latestSettings.autoDownloadNewChapters &&
                        autoDownloadPairs.isNotEmpty() &&
                        (!latestSettings.downloadOnlyOnWifi || isOnWifi())
                    ) {
                        val queued = enqueueDownloads(autoDownloadPairs)
                        if (queued > 0) ensureDownloadWorker()
                    }
                }
            }

            val failures = failureCounter.get()
            if (silent) {
                if (finalNewCount > 0) {
                    _message.emit("Live scan found $finalNewCount new chapter${if (finalNewCount == 1) "" else "s"} ♡")
                }
                return@launch
            }
            _message.emit(
                when {
                    failures == remotes.size -> "Couldn't reach your online sources right now. Try again in a bit."
                    finalNewCount > 0 -> "Found $finalNewCount new chapter${if (finalNewCount == 1) "" else "s"} across ${finalDrops.size} title${if (finalDrops.size == 1) "" else "s"} ♡"
                    else -> "You're all caught up."
                }
            )
        }
    }

    /**
     * Lightweight per-title chapter fetch used by the live update scanner:
     * returns the incoming remote chapters without mutating any stale `Manga` snapshot.
     */
    private suspend fun fetchIncomingChaptersLightweight(manga: Manga): List<Chapter>? {
        return when {
            manga.source.startsWith("ext:") -> {
                val remoteUrl = manga.remoteId?.takeIf { it.isNotBlank() } ?: return null
                val sourceId = manga.source.removePrefix("ext:").toLongOrNull() ?: return null
                val source = extensionManager.sourceById(sourceId) ?: return null
                val smanga = eu.kanade.tachiyomi.source.model.SManga.create().apply {
                    url = remoteUrl
                    title = manga.title
                }
                val update = source.getMangaUpdate(smanga, emptyList(), false, true)
                if (update.chapters.isEmpty()) return null
                update.chapters.map { sch ->
                    Chapter(
                        id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                        title = sch.name.ifBlank { "Chapter" },
                        number = chapterNumberFor(sch, ""),
                        pages = emptyList(),
                        pageCountHint = 0,
                        remoteId = sch.url,
                        addedAt = normalizeDate(sch.date_upload),
                        scanlator = sch.scanlator.orEmpty()
                    )
                }
            }
            manga.source.startsWith("novel:") -> {
                val source = NovelSourceRegistry.byId(manga.source) ?: return null
                val novelUrl = manga.remoteId ?: return null
                val detail = source.fetchDetail(novelUrl)
                if (detail.chapters.isEmpty()) return null
                val now = System.currentTimeMillis()
                detail.chapters.mapIndexed { idx, ch ->
                    Chapter(
                        id = "nov-${source.id}-${ch.url.hashCode().toUInt()}",
                        title = ch.title,
                        number = ch.number,
                        pages = emptyList(),
                        pageCountHint = 0,
                        remoteId = ch.url,
                        addedAt = now + idx
                    )
                }
            }
            else -> {
                val remoteId = manga.remoteId ?: return null
                val remoteChapters = api.chapters(remoteId)
                if (remoteChapters.isEmpty()) return null
                remoteChapters.map { rc ->
                    Chapter(
                        id = "mdx-${rc.id}",
                        title = rc.title.ifBlank { "Chapter ${rc.number}" },
                        number = rc.number,
                        pageCountHint = rc.pages,
                        remoteId = rc.id,
                        addedAt = parseDate(rc.publishedAt)
                    )
                }
            }
        }
    }

    private suspend fun refreshMangaInternal(manga: Manga): Int {
        val remoteId = manga.remoteId ?: return 0
        val remoteChapters = api.chapters(remoteId)
        if (remoteChapters.isEmpty()) return 0
        val latest = state.value.library.firstOrNull { it.id == manga.id } ?: manga
        val incoming = remoteChapters.map { remoteChapter ->
            Chapter(
                id = "mdx-${remoteChapter.id}",
                title = remoteChapter.title.ifBlank { "Chapter ${remoteChapter.number}" },
                number = remoteChapter.number,
                pageCountHint = remoteChapter.pages,
                remoteId = remoteChapter.id,
                addedAt = parseDate(remoteChapter.publishedAt)
            )
        }
        val (finalChapters, addedCount) = com.kurizu.kizuna.data.mergeRemoteChapters(latest.chapters, incoming)
        if (addedCount > 0 || finalChapters.size != latest.chapters.size) {
            repo.replaceManga(
                latest.copy(
                    chapters = finalChapters,
                    latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: latest.latestAt
                )
            )
        }
        return addedCount
    }

    fun downloadChapter(mangaId: String, chapterId: String) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return
        val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return
        if (chapter.pages.isNotEmpty()) {
            _message.tryEmit("That chapter is already saved offline.")
            return
        }
        if (!manga.source.startsWith("ext:") && chapter.remoteId == null) {
            _message.tryEmit("This chapter is already stored on your device.")
            return
        }
        if (state.value.settings.downloadOnlyOnWifi && !isOnWifi()) {
            _message.tryEmit("Wi-Fi only downloads enabled — connect to Wi-Fi or turn it off in Settings.")
            return
        }
        val added = enqueueDownloads(listOf(mangaId to chapterId))
        if (added > 0) {
            _message.tryEmit("Downloading ${chapter.title}...")
            ensureDownloadWorker()
        }
    }

    fun downloadAllChapters(mangaId: String) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return
        val targets = manga.readingOrderChapters.filter { ch ->
            ch.pages.isEmpty() && (
                (manga.source == "mangadex" && ch.remoteId != null) ||
                    manga.source.startsWith("ext:") ||
                    (manga.source.startsWith("novel:") && ch.remoteId != null)
                )
        }
        if (targets.isEmpty()) {
            _message.tryEmit("All chapters are already saved offline.")
            return
        }
        if (state.value.settings.downloadOnlyOnWifi && !isOnWifi()) {
            _message.tryEmit("Wi-Fi only downloads enabled — connect to Wi-Fi or turn it off in Settings.")
            return
        }
        val added = enqueueDownloads(targets.map { mangaId to it.id })
        if (added > 0) {
            _message.tryEmit("Queued $added chapter${if (added == 1) "" else "s"} for download.")
            ensureDownloadWorker()
        } else {
            _message.tryEmit("Those chapters are already queued.")
        }
    }

    fun downloadMangas(mangaIds: Set<String>) {
        if (mangaIds.isEmpty()) return
        val pairs = buildList {
            state.value.library.filter { it.id in mangaIds }.forEach { manga ->
                manga.readingOrderChapters.forEach { ch ->
                    val downloadable = ch.pages.isEmpty() && (
                        (manga.source == "mangadex" && ch.remoteId != null) ||
                            manga.source.startsWith("ext:") ||
                            (manga.source.startsWith("novel:") && ch.remoteId != null)
                        )
                    if (downloadable) add(manga.id to ch.id)
                }
            }
        }
        if (pairs.isEmpty()) {
            _message.tryEmit("All chapters in the selected titles are already offline.")
            return
        }
        if (state.value.settings.downloadOnlyOnWifi && !isOnWifi()) {
            _message.tryEmit("Wi-Fi only downloads enabled — connect to Wi-Fi or turn it off in Settings.")
            return
        }
        val added = enqueueDownloads(pairs)
        if (added > 0) {
            _message.tryEmit("Queued $added chapter${if (added == 1) "" else "s"} for download.")
            ensureDownloadWorker()
        } else {
            _message.tryEmit("Those chapters are already queued.")
        }
    }

    fun downloadAllNewUpdates() {
        val pairs = buildList {
            state.value.library.forEach { manga ->
                val isOnline = (manga.source == "mangadex" && !manga.remoteId.isNullOrBlank()) ||
                    manga.source.startsWith("ext:") ||
                    (manga.source.startsWith("novel:") && !manga.remoteId.isNullOrBlank())
                if (!isOnline) return@forEach
                val target = manga.readingOrderChapters.firstOrNull { ch ->
                    !ch.read && ch.pages.isEmpty() && (manga.source.startsWith("ext:") || ch.remoteId != null)
                } ?: return@forEach
                add(manga.id to target.id)
            }
        }
        if (pairs.isEmpty()) {
            _message.tryEmit("All next unread chapters are already saved offline.")
            return
        }
        if (state.value.settings.downloadOnlyOnWifi && !isOnWifi()) {
            _message.tryEmit("Wi-Fi only downloads enabled — connect to Wi-Fi or turn it off in Settings.")
            return
        }
        val added = enqueueDownloads(pairs)
        if (added > 0) {
            _message.tryEmit("Queued $added unread chapter${if (added == 1) "" else "s"} for download.")
            ensureDownloadWorker()
        } else {
            _message.tryEmit("Those chapters are already queued.")
        }
    }

    fun togglePauseDownloads() {
        val next = !_downloadsPaused.value
        _downloadsPaused.value = next
        _downloads.update { cur ->
            val updated = cur?.copy(paused = next)
            if (updated != null) {
                com.kurizu.kizuna.data.DownloadForegroundService.syncProgress(
                    context = getApplication(),
                    mangaTitle = updated.mangaTitle,
                    chapterTitle = updated.currentChapterTitle,
                    completed = updated.completedChapters,
                    total = updated.totalChapters,
                    page = updated.currentPage,
                    totalPages = updated.totalPages,
                    queued = updated.queuedItems.size,
                    paused = next,
                    force = true
                )
            }
            updated
        }
        _message.tryEmit(if (next) "Downloads paused." else "Downloads resumed.")
    }

    fun cancelChapterDownload(chapterId: String) {
        val wasActive: Boolean
        synchronized(downloadLock) {
            val removed = downloadQueue.removeAll { it.second == chapterId }
            if (removed) {
                downloadBatchTotal = (downloadBatchTotal - 1).coerceAtLeast(downloadBatchCompleted)
            }
            wasActive = _downloads.value?.currentChapterId == chapterId
            val current = _downloads.value
            if (wasActive) {
                cancelledActiveChapterId = chapterId
                downloadBatchTotal = (downloadBatchTotal - 1).coerceAtLeast(downloadBatchCompleted)
            } else if (current != null) {
                _downloads.value = current.copy(
                    totalChapters = downloadBatchTotal,
                    queuedItems = downloadQueue.toList()
                )
            }
        }
        if (wasActive) {
            activeDownloadCalls.forEach { runCatching { it.cancel() } }
            activeDownloadCalls.clear()
            activeChapterJob?.cancel()
            _message.tryEmit("Chapter download cancelled.")
        } else {
            _message.tryEmit("Removed from download queue.")
        }
    }

    fun cancelAllDownloads() {
        _downloadsPaused.value = false
        synchronized(downloadLock) {
            downloadQueue.clear()
            downloadBatchCompleted = 0
            downloadBatchTotal = 0
            cancelledActiveChapterId = _downloads.value?.currentChapterId
        }
        activeDownloadCalls.forEach { runCatching { it.cancel() } }
        activeDownloadCalls.clear()
        activeChapterJob?.cancel()
        activeChapterJob = null
        downloadJob?.cancel()
        downloadJob = null
        _downloads.value = null
        com.kurizu.kizuna.data.DownloadForegroundService.stop(getApplication())
        _message.tryEmit("Downloads cancelled.")
    }

    fun deleteChapterDownload(mangaId: String, chapterId: String) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            if (manga.source == "local" || manga.source == "demo") return@launch
            val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return@launch
            withContext(Dispatchers.IO) {
                File(getApplication<Application>().filesDir, "library/$mangaId/offline/$chapterId").deleteRecursively()
            }
            val fresh = state.value.library.firstOrNull { it.id == mangaId } ?: manga
            repo.replaceManga(
                fresh.copy(
                    chapters = fresh.chapters.map {
                        if (it.id == chapterId) it.copy(pages = emptyList()) else it
                    }
                )
            )
            refreshStorage()
            _message.emit("Deleted offline copy of ${chapter.title}.")
        }
    }

    fun deleteAllMangaDownloads(mangaId: String) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            if (manga.source == "local" || manga.source == "demo") return@launch
            val count = manga.chapters.count { it.pages.isNotEmpty() }
            if (count == 0) return@launch
            withContext(Dispatchers.IO) {
                File(getApplication<Application>().filesDir, "library/$mangaId/offline").deleteRecursively()
            }
            val fresh = state.value.library.firstOrNull { it.id == mangaId } ?: manga
            repo.replaceManga(
                fresh.copy(chapters = fresh.chapters.map { it.copy(pages = emptyList()) })
            )
            refreshStorage()
            _message.emit("Deleted $count offline chapter${if (count == 1) "" else "s"} for ${manga.title}.")
        }
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            var total = 0
            val onlineMangas = state.value.library.filter {
                it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:")
            }
            for (manga in onlineMangas) {
                val count = manga.chapters.count { it.pages.isNotEmpty() }
                if (count > 0) {
                    total += count
                    withContext(Dispatchers.IO) {
                        File(getApplication<Application>().filesDir, "library/${manga.id}/offline").deleteRecursively()
                    }
                    val fresh = state.value.library.firstOrNull { it.id == manga.id } ?: manga
                    repo.replaceManga(
                        fresh.copy(chapters = fresh.chapters.map { it.copy(pages = emptyList()) })
                    )
                }
            }
            refreshStorage()
            _message.emit(
                if (total > 0) "Deleted $total offline chapter${if (total == 1) "" else "s"}."
                else "No downloaded chapters to delete."
            )
        }
    }

    private fun enqueueDownloads(items: List<Pair<String, String>>): Int {
        synchronized(downloadLock) {
            val activeId = _downloads.value?.currentChapterId
            var added = 0
            items.forEach { pair ->
                if (pair.second != activeId && pair !in downloadQueue) {
                    downloadQueue += pair
                    downloadBatchTotal++
                    added++
                }
            }
            val current = _downloads.value
            if (current != null && added > 0) {
                _downloads.value = current.copy(
                    totalChapters = downloadBatchTotal,
                    queuedItems = downloadQueue.toList()
                )
            }
            return added
        }
    }

    private fun ensureDownloadWorker() {
        if (downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            var savedCount = 0
            var failedCount = 0
            try {
                while (true) {
                    while (_downloadsPaused.value) {
                        _downloads.update { it?.copy(paused = true) }
                        kotlinx.coroutines.delay(250L)
                    }
                    val next = synchronized(downloadLock) {
                        if (downloadQueue.isEmpty()) null else downloadQueue.removeAt(0)
                    } ?: break
                    val (mangaId, chapterId) = next
                    val manga = state.value.library.firstOrNull { it.id == mangaId } ?: continue
                    val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: continue
                    if (chapter.pages.isNotEmpty()) {
                        synchronized(downloadLock) { downloadBatchCompleted++ }
                        continue
                    }
                    synchronized(downloadLock) {
                        if (cancelledActiveChapterId == chapterId) cancelledActiveChapterId = null
                        val prog = DownloadProgress(
                            mangaId = manga.id,
                            mangaTitle = manga.title,
                            currentChapterId = chapter.id,
                            currentChapterTitle = chapter.title,
                            completedChapters = downloadBatchCompleted,
                            totalChapters = downloadBatchTotal.coerceAtLeast(downloadBatchCompleted + 1),
                            currentPage = 0,
                            totalPages = chapter.pageCountHint,
                            queuedItems = downloadQueue.toList(),
                            paused = _downloadsPaused.value
                        )
                        _downloads.value = prog
                        com.kurizu.kizuna.data.DownloadForegroundService.syncProgress(
                            context = getApplication(),
                            mangaTitle = prog.mangaTitle,
                            chapterTitle = prog.currentChapterTitle,
                            completed = prog.completedChapters,
                            total = prog.totalChapters,
                            page = prog.currentPage,
                            totalPages = prog.totalPages,
                            queued = prog.queuedItems.size,
                            paused = prog.paused,
                            force = true
                        )
                    }
                    var chapterOk = false
                    val job = launch {
                        chapterOk = downloadSingleChapter(mangaId, chapterId)
                    }
                    activeChapterJob = job
                    job.join()
                    activeChapterJob = null
                    val wasExplicitCancel = cancelledActiveChapterId == chapterId || job.isCancelled
                    if (cancelledActiveChapterId == chapterId) cancelledActiveChapterId = null
                    if (chapterOk) {
                        savedCount++
                        synchronized(downloadLock) { downloadBatchCompleted++ }
                    } else if (!wasExplicitCancel) {
                        failedCount++
                        synchronized(downloadLock) { downloadBatchCompleted++ }
                    }
                }
                if (savedCount > 0) {
                    refreshStorage()
                    val extra = if (failedCount > 0) " · $failedCount failed" else ""
                    _message.emit("Saved $savedCount chapter${if (savedCount == 1) "" else "s"} offline$extra ♡")
                } else if (failedCount > 0) {
                    _message.emit("Download failed. Try again in a bit.")
                }
            } finally {
                _downloadsPaused.value = false
                synchronized(downloadLock) {
                    if (downloadQueue.isEmpty()) {
                        downloadBatchCompleted = 0
                        downloadBatchTotal = 0
                    }
                    cancelledActiveChapterId = null
                }
                activeDownloadCalls.forEach { runCatching { it.cancel() } }
                activeDownloadCalls.clear()
                _downloads.value = null
                com.kurizu.kizuna.data.DownloadForegroundService.stop(getApplication())
                activeChapterJob = null
                downloadJob = null
            }
        }
    }

    private fun updateDownloadPageProgress(chapterId: String, done: Int, total: Int) {
        val current = _downloads.value ?: return
        if (current.currentChapterId == chapterId) {
            val next = current.copy(currentPage = done, totalPages = total)
            _downloads.value = next
            com.kurizu.kizuna.data.DownloadForegroundService.syncProgress(
                context = getApplication(),
                mangaTitle = next.mangaTitle,
                chapterTitle = next.currentChapterTitle,
                completed = next.completedChapters,
                total = next.totalChapters,
                page = next.currentPage,
                totalPages = next.totalPages,
                queued = next.queuedItems.size,
                paused = next.paused
            )
        }
    }

    private suspend fun downloadSingleChapter(mangaId: String, chapterId: String): Boolean {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return false
        val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return false
        if (chapter.pages.isNotEmpty()) return true
        val dir = File(getApplication<Application>().filesDir, "library/$mangaId/offline/$chapterId")
        val prefetchDir = File(getApplication<Application>().cacheDir, "kizuna-pages/$mangaId/$chapterId")
        val parallelism = (state.value.settings.concurrentDownloads * 2).coerceIn(4, 10)
        return try {
            val local: List<String> = if (manga.source.startsWith("novel:")) {
                val source = NovelSourceRegistry.byId(manga.source) ?: return false
                val chUrl = chapter.remoteId ?: return false
                updateDownloadPageProgress(chapterId, 0, 1)
                val paragraphs = withContext(Dispatchers.IO) { source.fetchChapterText(chUrl) }
                if (paragraphs.isEmpty()) return false
                dir.mkdirs()
                val imgRegex = Regex("""\[\[IMG:(https?://[^\]]+)\]\]""")
                val imgDir = File(dir, "images")
                var imgCounter = 0
                val rewritten = withContext(Dispatchers.IO) {
                    paragraphs.map { para ->
                        imgRegex.replace(para) { match ->
                            val remoteImg = match.groupValues[1].trim()
                            imgCounter++
                            val ext = remoteImg.substringAfterLast('.').substringBefore('?').lowercase(Locale.US)
                                .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") } ?: "jpg"
                            val imgFile = File(imgDir, "img_%04d.%s".format(Locale.US, imgCounter, ext))
                            val ok = (imgFile.exists() && isImageFile(imgFile)) ||
                                downloadPageWithRetry(null, remoteImg, imgFile, trackCancel = true)
                            if (ok) "[[IMG:${imgFile.absolutePath}]]" else match.value
                        }
                    }
                }
                val dest = File(dir, "chapter.txt")
                withContext(Dispatchers.IO) {
                    dest.writeText(rewritten.joinToString("\n\n"), Charsets.UTF_8)
                }
                updateDownloadPageProgress(chapterId, 1, 1)
                listOf(dest.absolutePath)
            } else if (manga.source.startsWith("ext:")) {
                val urls = pagesFor(mangaId, chapterId, prefetch = false).getOrElse { throw it }
                if (urls.isEmpty()) return false
                updateDownloadPageProgress(chapterId, 0, urls.size)
                val sourceId = manga.source.removePrefix("ext:").toLongOrNull()
                val source = sourceId?.let { extensionManager.sourceById(it) }
                val httpSource = source as? eu.kanade.tachiyomi.source.online.HttpSource
                dir.mkdirs()
                val doneCounter = java.util.concurrent.atomic.AtomicInteger(0)
                val downloaded = withContext(Dispatchers.IO) {
                    val semaphore = Semaphore(parallelism)
                    kotlinx.coroutines.coroutineScope {
                        urls.mapIndexed { index, url ->
                            async {
                                semaphore.acquire()
                                try {
                                    if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == false) {
                                        return@async null
                                    }
                                    val dest = pageFile(dir, index, url)
                                    val cached = pageFile(prefetchDir, index, url)
                                    val ok = when {
                                        dest.exists() && isImageFile(dest) -> true
                                        cached.exists() && isImageFile(cached) -> runCatching {
                                            cached.copyTo(dest, overwrite = true)
                                            true
                                        }.getOrDefault(false)
                                        else -> {
                                            if (dest.exists()) dest.delete()
                                            downloadPageWithRetry(httpSource, url, dest, trackCancel = true)
                                        }
                                    }
                                    if (ok) {
                                        updateDownloadPageProgress(chapterId, doneCounter.incrementAndGet(), urls.size)
                                        dest.absolutePath
                                    } else {
                                        android.util.Log.w("KizunaExt", "Page ${index + 1}/${urls.size} failed for $chapterId: $url")
                                        null
                                    }
                                } finally {
                                    semaphore.release()
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                }
                if (downloaded.size != urls.size) {
                    android.util.Log.w("KizunaExt", "Chapter $chapterId incomplete: ${downloaded.size}/${urls.size} pages")
                    return false
                }
                downloaded
            } else {
                val remoteId = chapter.remoteId ?: return false
                val urls = withContext(Dispatchers.IO) { api.pages(remoteId) }
                if (urls.isEmpty()) return false
                updateDownloadPageProgress(chapterId, 0, urls.size)
                dir.mkdirs()
                val doneCounter = java.util.concurrent.atomic.AtomicInteger(0)
                val downloaded = withContext(Dispatchers.IO) {
                    val semaphore = Semaphore(parallelism)
                    kotlinx.coroutines.coroutineScope {
                        urls.mapIndexed { index, url ->
                            async {
                                semaphore.acquire()
                                try {
                                    if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == false) {
                                        return@async null
                                    }
                                    val rawExt = url.substringAfterLast('.').substringBefore('?').lowercase(Locale.US)
                                    val ext = if (rawExt in setOf("jpg", "jpeg", "png", "webp", "gif")) rawExt else "jpg"
                                    val dest = File(dir, "page_%04d.%s".format(Locale.US, index + 1, ext))
                                    val ok = (dest.exists() && isImageFile(dest)) ||
                                        api.downloadPage(
                                            url = url,
                                            dest = dest,
                                            onCallCreated = { activeDownloadCalls.add(it) },
                                            onCallFinished = { activeDownloadCalls.remove(it) }
                                        ) || run {
                                            if (kotlinx.coroutines.currentCoroutineContext()[Job]?.isActive == false) return@run false
                                            if (dest.exists()) dest.delete()
                                            api.downloadPage(
                                                url = url,
                                                dest = dest,
                                                onCallCreated = { activeDownloadCalls.add(it) },
                                                onCallFinished = { activeDownloadCalls.remove(it) }
                                            )
                                        }
                                    if (ok) {
                                        updateDownloadPageProgress(chapterId, doneCounter.incrementAndGet(), urls.size)
                                        dest.absolutePath
                                    } else {
                                        null
                                    }
                                } finally {
                                    semaphore.release()
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                }
                if (downloaded.size != urls.size) return false
                downloaded
            }
            val fresh = state.value.library.firstOrNull { it.id == mangaId } ?: manga
            repo.replaceManga(
                fresh.copy(
                    chapters = fresh.chapters.map {
                        if (it.id == chapterId) it.copy(pages = local, pageCountHint = local.size) else it
                    }
                )
            )
            true
        } catch (e: kotlinx.coroutines.CancellationException) {
            dir.deleteRecursively()
            throw e
        } catch (t: Throwable) {
            android.util.Log.w("KizunaExt", "downloadSingleChapter failed for $chapterId", t)
            false
        }
    }

    suspend fun novelIllustrationsFor(mangaId: String): List<NovelIllustration> =
        withContext(Dispatchers.IO) {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@withContext emptyList()
            val out = mutableListOf<NovelIllustration>()
            val seen = HashSet<String>()
            val imgRegex = Regex("""\[\[IMG:([^\]]+)\]\]""")
            val cacheRoot = File(getApplication<Application>().cacheDir, "kizuna-novels/$mangaId")
            manga.readingOrderChapters.forEach { ch ->
                val offlineFile = ch.pages.firstOrNull()?.takeIf { it.isNotBlank() }?.let { File(it) }
                    ?.takeIf { it.isFile }
                val file = offlineFile ?: File(cacheRoot, "${ch.id}.txt").takeIf { it.isFile }
                if (file != null) {
                    val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                    imgRegex.findAll(text).forEach { m ->
                        val src = m.groupValues[1].trim()
                        if (src.isNotBlank() && seen.add(src)) {
                            out += NovelIllustration(
                                chapterId = ch.id,
                                chapterTitle = ch.title,
                                chapterNumber = ch.number,
                                src = src
                            )
                        }
                    }
                }
            }
            out
        }

    suspend fun novelParagraphsFor(mangaId: String, chapterId: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            val manga = state.value.library.firstOrNull { it.id == mangaId }
                ?: _previewManga.value?.takeIf { it.id == mangaId }
                ?: return@withContext Result.failure(IOException("That light novel is no longer on your shelf."))
            val chapter = manga.chapters.firstOrNull { it.id == chapterId }
                ?: return@withContext Result.failure(IOException("That chapter is gone."))
            val offlinePath = chapter.pages.firstOrNull()
            if (!offlinePath.isNullOrBlank()) {
                val file = File(offlinePath)
                if (file.isFile) {
                    val list = runCatching {
                        val raw = file.readText(Charsets.UTF_8).replace("\r\n", "\n")
                        val byBlank = raw.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotBlank() }
                        if (byBlank.size <= 1 && raw.contains('\n')) {
                            raw.split('\n').map { it.trim() }.filter { it.isNotBlank() }
                        } else byBlank
                    }.getOrDefault(emptyList())
                    if (list.isNotEmpty() || manga.source == "studio" || manga.source == "epub") {
                        return@withContext Result.success(list)
                    }
                } else if (manga.source == "studio") {
                    return@withContext Result.success(emptyList())
                }
            } else if (manga.source == "studio") {
                return@withContext Result.success(emptyList())
            }
            val cacheFile = File(getApplication<Application>().cacheDir, "kizuna-novels/$mangaId/$chapterId.txt")
            if (cacheFile.isFile) {
                val cached = runCatching {
                    cacheFile.readText(Charsets.UTF_8).split("\n\n").map { it.trim() }.filter { it.isNotBlank() }
                }.getOrDefault(emptyList())
                if (cached.isNotEmpty()) return@withContext Result.success(cached)
            }
            val source = NovelSourceRegistry.byId(manga.source)
                ?: return@withContext Result.failure(IOException("Unsupported novel source."))
            val chUrl = chapter.remoteId
                ?: return@withContext Result.failure(IOException("No chapter link available."))
            runCatching {
                val paragraphs = source.fetchChapterText(chUrl)
                if (paragraphs.isEmpty()) throw IOException("Couldn't extract chapter text from ${source.name}.")
                cacheFile.parentFile?.mkdirs()
                runCatching { cacheFile.writeText(paragraphs.joinToString("\n\n"), Charsets.UTF_8) }
                paragraphs
            }
        }

    suspend fun pagesFor(mangaId: String, chapterId: String, prefetch: Boolean = true): Result<List<String>> =
        withContext(Dispatchers.IO) {
            val manga = state.value.library.firstOrNull { it.id == mangaId }
                ?: _previewManga.value?.takeIf { it.id == mangaId }
                ?: return@withContext Result.failure(IOException("That manga is no longer on your shelf."))
            val chapter = manga.chapters.firstOrNull { it.id == chapterId }
                ?: return@withContext Result.failure(IOException("That chapter is gone."))
            if (chapter.pages.isNotEmpty()) return@withContext Result.success(chapter.pages)
            (synchronized(remotePageCache) { remotePageCache[chapterId] })?.let {
                return@withContext Result.success(it)
            }

            if (manga.source.startsWith("ext:")) {
                val sourceId = manga.source.removePrefix("ext:").toLongOrNull()
                val source = sourceId?.let { extensionManager.sourceById(it) }
                    ?: return@withContext Result.failure(IOException("That source is no longer installed."))
                val httpSource = source as? eu.kanade.tachiyomi.source.online.HttpSource
                    ?: return@withContext Result.failure(IOException("Unsupported source."))
                val imageUrls = resolveExtensionPages(manga, chapter, httpSource, prefetch = prefetch)
                    .getOrElse { return@withContext Result.failure(it) }
                synchronized(remotePageCache) { remotePageCache[chapterId] = imageUrls }
                return@withContext Result.success(imageUrls)
            }

            val remoteId = chapter.remoteId
                ?: return@withContext Result.failure(IOException("No pages are available for this chapter."))
            runCatching { api.pages(remoteId) }.mapCatching { pages ->
                if (pages.isEmpty()) throw IOException("MangaDex didn't send any pages for this chapter.")
                synchronized(remotePageCache) { remotePageCache[chapterId] = pages }
                pages
            }
        }

    private suspend fun resolveExtensionPages(
        manga: Manga,
        chapter: Chapter,
        source: eu.kanade.tachiyomi.source.online.HttpSource,
        prefetch: Boolean = true
    ): Result<List<String>> {
        val smanga = eu.kanade.tachiyomi.source.model.SManga.create().apply {
            url = manga.remoteId ?: ""
            title = manga.title
        }
        val schapter = eu.kanade.tachiyomi.source.model.SChapter.create().apply {
            url = chapter.remoteId ?: ""
            name = chapter.title
            chapter_number = chapter.number.toFloatOrNull() ?: -1f
            date_upload = chapter.addedAt
            scanlator = chapter.scanlator.takeIf { it.isNotBlank() }
        }
        var pageList = runCatching { source.getPageList(schapter) }.getOrElse { firstErr ->
            android.util.Log.w("KizunaExt", "getPageList failed for ${manga.title} / ${chapter.title}: ${firstErr.message}", firstErr)
            val msg = firstErr.message.orEmpty()
            val shouldRefresh = msg.contains("refresh", ignoreCase = true) ||
                msg.contains("404", ignoreCase = true) ||
                msg.contains("chapter", ignoreCase = true) ||
                msg.contains("expired", ignoreCase = true) ||
                msg.contains("token", ignoreCase = true)
            if (shouldRefresh) {
                // Fetch fresh chapter list directly from the source (works for BOTH shelf manga & preview manga!)
                val freshUpdate = runCatching {
                    withContext(Dispatchers.IO) { source.getMangaUpdate(smanga, emptyList(), true, true) }
                }.getOrNull()
                if (freshUpdate != null && freshUpdate.chapters.isNotEmpty()) {
                    // Also persist refreshed chapters if this manga is on the shelf
                    if (state.value.library.any { it.id == manga.id }) {
                        runCatching {
                            val latest = state.value.library.firstOrNull { it.id == manga.id } ?: manga
                            val incoming = freshUpdate.chapters.map { sch ->
                                Chapter(
                                    id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                                    title = sch.name.ifBlank { "Chapter" },
                                    number = chapterNumberFor(sch, ""),
                                    pages = emptyList(),
                                    pageCountHint = 0,
                                    remoteId = sch.url,
                                    addedAt = normalizeDate(sch.date_upload),
                                    scanlator = sch.scanlator.orEmpty()
                                )
                            }
                            val (finalChapters, _) = com.kurizu.kizuna.data.mergeRemoteChapters(latest.chapters, incoming)
                            repo.replaceManga(
                                latest.copy(
                                    remoteId = freshUpdate.manga.url.takeIf { it.isNotBlank() } ?: latest.remoteId,
                                    chapters = finalChapters,
                                    latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: latest.latestAt
                                )
                            )
                        }
                    }
                    val targetNum = chapter.number.ifBlank { com.kurizu.kizuna.data.extractChapterNumber(chapter.title).orEmpty() }
                    val matchedFresh = freshUpdate.chapters.firstOrNull { sch ->
                        sch.url == chapter.remoteId ||
                            sch.name.equals(chapter.title, ignoreCase = true) ||
                            (targetNum.isNotBlank() && chapterNumberFor(sch, "").equals(targetNum, ignoreCase = true))
                    }
                    if (matchedFresh != null) {
                        runCatching { source.getPageList(matchedFresh) }.getOrElse { retryErr ->
                            android.util.Log.w("KizunaExt", "getPageList retry failed: ${retryErr.message}", retryErr)
                            return Result.failure(IOException(retryErr.message ?: "Failed to load pages."))
                        }
                    } else {
                        return Result.failure(IOException(firstErr.message ?: "Failed to load pages."))
                    }
                } else {
                    return Result.failure(IOException(firstErr.message ?: "Failed to load pages."))
                }
            } else {
                return Result.failure(IOException(firstErr.message ?: "Failed to load pages."))
            }
        }
        if (pageList.isEmpty()) return Result.failure(IOException("No pages available."))
        val imageUrls = kotlinx.coroutines.coroutineScope {
            val sem = Semaphore(6)
            pageList.map { page ->
                async(Dispatchers.IO) {
                    val raw = page.imageUrl ?: run {
                        sem.acquire()
                        try {
                            runCatching { source.getImageUrl(page) }.getOrNull().orEmpty()
                        } finally {
                            sem.release()
                        }
                    }
                    val url = absoluteUrl(source.baseUrl, raw)
                    if (url.isNotBlank()) page.imageUrl = url
                    url
                }
            }.awaitAll()
        }
        if (imageUrls.isEmpty() || imageUrls.any { it.isBlank() }) {
            return Result.failure(IOException("Could not resolve page images."))
        }
        pageList.forEach { page ->
            val url = page.imageUrl ?: return@forEach
            // Use the extension's own image request when possible: sources that override
            // imageRequest() attach per-page Referer/UA headers there, not in source.headers.
            val request = runCatching { source.buildImageRequest(page) }.getOrNull()
            if (request != null) {
                ImageHeaders.register(url, request)
            } else {
                ImageHeaders.register(url, source.headers)
            }
        }
        if (prefetch) startPagePrefetch(manga.id, chapter.id, imageUrls, source, pageList)
        return Result.success(imageUrls)
    }

    private fun absoluteUrl(baseUrl: String, url: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> baseUrl.trimEnd('/') + trimmed
            else -> trimmed
        }
    }


    private fun pageFile(dir: File, index: Int, url: String): File {
        val rawExt = url.substringAfterLast('.').substringBefore('?').lowercase(Locale.US)
        val ext = if (rawExt in setOf("jpg", "jpeg", "png", "webp", "gif")) rawExt else "jpg"
        return File(dir, "page_%04d.%s".format(Locale.US, index + 1, ext))
    }

    private fun downloadPageTo(
        source: eu.kanade.tachiyomi.source.online.HttpSource?,
        url: String,
        dest: File,
        page: eu.kanade.tachiyomi.source.model.Page? = null,
        trackCancel: Boolean = false
    ): Boolean = runCatching {
        val pageForRequest = page ?: eu.kanade.tachiyomi.source.model.Page(0, url, url)
        if (pageForRequest.imageUrl.isNullOrBlank()) pageForRequest.imageUrl = url
        val request = runCatching { source?.buildImageRequest(pageForRequest) }.getOrNull()
            ?: okhttp3.Request.Builder()
                .url(url)
                .apply { if (source != null) headers(source.headers) }
                .build()
        ImageHeaders.register(url, request)
        val client = source?.client ?: plainClient
        val call = client.newCall(request)
        if (trackCancel) activeDownloadCalls.add(call)
        val temp = File(dest.parentFile, dest.name + ".part")
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    if (trackCancel) android.util.Log.w("KizunaExt", "downloadPage HTTP ${response.code} for $url")
                    return@runCatching false
                }
                val stream = response.body?.byteStream() ?: return@runCatching false
                dest.parentFile?.mkdirs()
                stream.use { input -> temp.outputStream().use { input.copyTo(it, bufferSize = 65_536) } }
                if (!isImageFile(temp)) {
                    if (trackCancel) android.util.Log.w("KizunaExt", "downloadPage non-image body (${temp.length()} bytes) for $url")
                    temp.delete()
                    return@runCatching false
                }
                if (dest.exists()) dest.delete()
                if (!temp.renameTo(dest)) {
                    temp.copyTo(dest, overwrite = true)
                    temp.delete()
                }
                dest.exists() && dest.length() >= 12L
            }
        } finally {
            if (trackCancel) activeDownloadCalls.remove(call)
            if (temp.exists()) runCatching { temp.delete() }
        }
    }.getOrDefault(false)

    private fun downloadPageWithRetry(
        source: eu.kanade.tachiyomi.source.online.HttpSource?,
        url: String,
        dest: File,
        page: eu.kanade.tachiyomi.source.model.Page? = null,
        trackCancel: Boolean = false
    ): Boolean {
        repeat(2) { attempt ->
            if (trackCancel && activeChapterJob?.isCancelled == true) return false
            if (downloadPageTo(source, url, dest, page, trackCancel)) return true
            if (attempt == 0) {
                if (trackCancel && activeChapterJob?.isCancelled == true) return false
                runCatching { Thread.sleep(350) }
            }
        }
        return false
    }

    /**
     * Rejects HTML/JSON error pages that some CDNs return with a 200 status. Those used to be
     * cached as "images", which made a page fail on every later read.
     */
    private fun isImageFile(file: File): Boolean {
        if (!file.isFile || file.length() < 12L) return false
        val head = ByteArray(12)
        val read = runCatching { file.inputStream().use { it.read(head) } }.getOrDefault(0)
        if (read < 4) return false
        fun at(index: Int, vararg bytes: Int): Boolean =
            read > index + bytes.lastIndex &&
                bytes.indices.all { (head[index + it].toInt() and 0xFF) == bytes[it] }
        return when {
            at(0, 0xFF, 0xD8, 0xFF) -> true
            at(0, 0x89, 0x50, 0x4E, 0x47) -> true
            at(0, 0x47, 0x49, 0x46, 0x38) -> true
            at(0, 0x42, 0x4D) -> true
            at(0, 0x52, 0x49, 0x46, 0x46) && at(8, 0x57, 0x45, 0x42, 0x50) -> true
            at(4, 0x66, 0x74, 0x79, 0x70) -> true
            else -> false
        }
    }

    private fun publishPrefetch(chapterId: String, slots: Map<Int, String>, size: Int) {
        val list = List(size) { slots[it] }
        _prefetchedPages.update { it + (chapterId to list) }
    }

    private fun startPagePrefetch(
        mangaId: String,
        chapterId: String,
        urls: List<String>,
        source: eu.kanade.tachiyomi.source.online.HttpSource,
        pages: List<eu.kanade.tachiyomi.source.model.Page>
    ) {
        if (prefetchJobs[chapterId]?.isActive == true) return
        prefetchJobs[chapterId] = viewModelScope.launch(Dispatchers.IO) {
            try {
                val dir = File(
                    getApplication<Application>().cacheDir,
                    "kizuna-pages/$mangaId/$chapterId"
                ).apply { mkdirs() }
                val slots = java.util.concurrent.ConcurrentHashMap<Int, String>()

                urls.forEachIndexed { index, url ->
                    val existing = pageFile(dir, index, url)
                    if (existing.exists() && isImageFile(existing)) {
                        slots[index] = existing.absolutePath
                    } else if (existing.exists()) {
                        existing.delete()
                    }
                }
                publishPrefetch(chapterId, slots, urls.size)

                val semaphore = Semaphore(4)
                kotlinx.coroutines.coroutineScope {
                    urls.mapIndexed { index, url ->
                        async {
                            if (slots.containsKey(index)) return@async
                            semaphore.acquire()
                            try {
                                val dest = pageFile(dir, index, url)
                                val ok = if (dest.exists() && isImageFile(dest)) {
                                    true
                                } else {
                                    if (dest.exists()) dest.delete()
                                    downloadPageWithRetry(source, url, dest, pages.getOrNull(index))
                                }
                                if (ok) {
                                    slots[index] = dest.absolutePath
                                    publishPrefetch(chapterId, slots, urls.size)
                                }
                            } finally {
                                semaphore.release()
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                prefetchJobs.remove(chapterId)
            }
        }
    }

    // --------------------------------------------------------------- extensions

    fun reloadExtensions() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.awaitLoaded()
            extensionManager.reloadInstalled()
            registerLibraryCoverHeaders()
        }
    }

    fun setBrowseTab(tab: String) {
        _browseTab.value = tab
    }

    fun openSource(sourceId: String) {
        _activeSourceId.value = sourceId
        when {
            sourceId == "mangadex" -> {
                _selectedExtensionSourceId.value = null
                loadPopular()
            }
            sourceId == "local" -> {
                _selectedExtensionSourceId.value = null
            }
            sourceId.startsWith("novel:") -> {
                _selectedExtensionSourceId.value = null
                extensionBrowseJob?.cancel()
                extensionBrowseJob = null
                extensionBrowseSourceId = null
                extensionPage = 1
                _extensionBrowse.value = BrowseUiState()
                browseNovel(sourceId, sort = "popular", query = "", tag = null)
            }
            sourceId.startsWith("ext:") -> {
                val id = sourceId.removePrefix("ext:").toLongOrNull()
                val changed = id != extensionBrowseSourceId
                _selectedExtensionSourceId.value = id
                if (changed) {
                    extensionBrowseJob?.cancel()
                    extensionBrowseJob = null
                    extensionBrowseSourceId = id
                    extensionPage = 1
                    _extensionBrowse.value = BrowseUiState()
                }
                if (id != null) loadExtensionPopular(force = changed)
            }
        }
    }

    fun closeSource() {
        extensionBrowseJob?.cancel()
        extensionBrowseJob = null
        extensionBrowseSourceId = null
        extensionPage = 1
        _extensionBrowse.value = BrowseUiState()
        _activeSourceId.value = null
        _selectedExtensionSourceId.value = null
    }

    fun togglePinSource(sourceId: String) {
        updateSettings { settings ->
            val pinned = settings.pinnedSourceIds
            settings.copy(
                pinnedSourceIds = if (sourceId in pinned) pinned - sourceId else pinned + sourceId
            )
        }
    }

    fun clearPinnedSources() {
        updateSettings { it.copy(pinnedSourceIds = emptyList()) }
    }

    fun clearGlobalSearch() {
        globalSearchJob?.cancel()
        globalSearchJob = null
        _globalSearch.value = GlobalSearchState()
    }

    fun clearRemotePreviewCache() {
        remotePreviewCache.clear()
    }

    /**
     * Returns the exact User-Agent an installed extension uses for [targetUrl] so the in-app
     * WebView generates Cloudflare cookies bound to the exact same User-Agent string.
     */
    fun userAgentForWebView(targetUrl: String): String? {
        val targetHost = runCatching { java.net.URI(targetUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
        val activeExtId = _selectedExtensionSourceId.value
        val activeHttp = activeExtId?.let { extensionManager.sourceById(it) as? eu.kanade.tachiyomi.source.online.HttpSource }
        if (activeHttp != null) {
            val activeHost = runCatching { java.net.URI(activeHttp.baseUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            if (targetHost == null || activeHost == targetHost || targetHost.endsWith(".$activeHost")) {
                activeHttp.headers["User-Agent"]?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        if (targetHost != null) {
            extensionManager.allSources()
                .filterIsInstance<eu.kanade.tachiyomi.source.online.HttpSource>()
                .firstOrNull { src ->
                    val h = runCatching { java.net.URI(src.baseUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull()
                    h != null && (targetHost == h || targetHost.endsWith(".$h"))
                }
                ?.headers
                ?.get("User-Agent")
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return null
    }

    fun sourceWebUrlFor(sourceId: String, remoteId: String? = null): String? {
        return when {
            sourceId == "mangadex" -> if (!remoteId.isNullOrBlank()) "https://mangadex.org/title/$remoteId" else "https://mangadex.org"
            sourceId.startsWith("novel:") -> {
                val ns = NovelSourceRegistry.byId(sourceId) ?: return null
                if (!remoteId.isNullOrBlank() && remoteId.startsWith("http")) remoteId else ns.baseUrl
            }
            sourceId.startsWith("ext:") -> {
                val sid = sourceId.removePrefix("ext:").toLongOrNull() ?: return null
                val http = extensionManager.sourceById(sid) as? eu.kanade.tachiyomi.source.online.HttpSource ?: return null
                if (!remoteId.isNullOrBlank()) {
                    val smanga = extensionMangaMap[remoteId]?.second
                        ?: SManga.create().apply { url = remoteId }
                    runCatching { http.getMangaUrl(smanga) }.getOrNull()?.takeIf { it.startsWith("http") }
                        ?: absoluteUrl(http.baseUrl, remoteId).takeIf { it.startsWith("http") }
                        ?: http.baseUrl
                } else {
                    http.baseUrl
                }
            }
            else -> null
        }
    }

    suspend fun fetchRemotePreview(
        sourceId: String,
        remote: RemoteManga,
        forceRefresh: Boolean = false
    ): RemotePreviewInfo {
        val key = "$sourceId:${remote.id}"
        if (!forceRefresh) {
            remotePreviewCache[key]?.let { cached ->
                if (!cached.error && (cached.chapterCount ?: 0) > 0) return cached
            }
        }
        val fallbackWebUrl = sourceWebUrlFor(sourceId, remote.id)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                kotlinx.coroutines.withTimeout(25_000L) {
                    if (sourceId == "mangadex") {
                        val chapters = api.chapters(remote.id)
                        val built = remote.toManga(chapters)
                        val previewId = "preview-mdx-${remote.id}"
                        RemotePreviewInfo(
                            chapterCount = built.chapters.size,
                            latestChapter = chapters.firstOrNull()?.let { ch ->
                                ch.title.ifBlank { "Chapter ${ch.number}" }
                            },
                            description = remote.description.takeIf { it.isNotBlank() },
                            author = remote.author.takeIf { it.isNotBlank() },
                            previewManga = built.copy(id = previewId),
                            loading = false,
                            webViewUrl = fallbackWebUrl
                        )
                    } else if (sourceId.startsWith("novel:")) {
                        val source = NovelSourceRegistry.byId(sourceId)
                            ?: return@withTimeout RemotePreviewInfo(
                                loading = false,
                                error = true,
                                errorMessage = "Novel source unavailable."
                            )
                        val detail = source.fetchDetail(remote.id, remote)
                        val now = System.currentTimeMillis()
                        val chapters = detail.chapters.mapIndexed { idx, ch ->
                            Chapter(
                                id = "nov-${source.id}-${ch.url.hashCode().toUInt()}",
                                title = ch.title,
                                number = ch.number,
                                pages = emptyList(),
                                pageCountHint = 0,
                                remoteId = ch.url,
                                addedAt = now + idx
                            )
                        }
                        val previewId = "preview-nov-${source.id}-${remote.id.hashCode().toUInt()}"
                        val built = Manga(
                            id = previewId,
                            title = detail.title.ifBlank { remote.title },
                            author = detail.author.ifBlank { remote.author },
                            description = detail.description.ifBlank { remote.description },
                            cover = detail.coverUrl.ifBlank { remote.coverUrl },
                            source = source.id,
                            remoteId = remote.id,
                            status = "plan",
                            publicationStatus = detail.status.ifBlank { remote.publicationStatus },
                            tags = detail.tags.ifEmpty { remote.tags },
                            chapters = chapters,
                            addedAt = now,
                            latestAt = now
                        )
                        RemotePreviewInfo(
                            chapterCount = chapters.size,
                            latestChapter = detail.chapters.lastOrNull()?.title,
                            description = detail.description.takeIf { it.isNotBlank() },
                            author = detail.author.takeIf { it.isNotBlank() },
                            previewManga = built,
                            loading = false,
                            webViewUrl = fallbackWebUrl
                        )
                    } else {
                        val sid = sourceId.removePrefix("ext:").toLongOrNull()
                            ?: return@withTimeout RemotePreviewInfo(
                                loading = false,
                                error = true,
                                errorMessage = "Source not found."
                            )
                        val source = extensionManager.sourceById(sid)
                            ?: return@withTimeout RemotePreviewInfo(
                                loading = false,
                                error = true,
                                errorMessage = "Extension is not installed."
                            )
                        val smanga = extensionMangaMap[remote.id]?.second?.copy()
                            ?: SManga.create().apply {
                                url = remote.id
                                title = remote.title
                                thumbnail_url = remote.coverUrl
                                author = remote.author
                                description = remote.description
                            }
                        val update = source.getMangaUpdate(
                            smanga,
                            emptyList(),
                            fetchDetails = remote.description.isBlank() || remote.author.isBlank(),
                            fetchChapters = true
                        )
                        val built = extensionUpdateToManga(source, update.manga, update.chapters, fallback = remote)
                        val previewId = "preview-ext-$sid-${remote.id.hashCode().toUInt()}"
                        RemotePreviewInfo(
                            chapterCount = built.chapters.size,
                            latestChapter = update.chapters.firstOrNull()?.name,
                            description = built.description.takeIf { it.isNotBlank() },
                            author = built.author.takeIf { it.isNotBlank() },
                            previewManga = built.copy(id = previewId),
                            loading = false,
                            webViewUrl = fallbackWebUrl
                        )
                    }
                }
            }.getOrElse { err ->
                android.util.Log.w("KizunaExt", "fetchRemotePreview failed for $sourceId / ${remote.title}", err)
                val cfUrl = (err as? eu.kanade.tachiyomi.network.interceptor.CloudflareBlockedException)?.url
                RemotePreviewInfo(
                    loading = false,
                    error = true,
                    errorMessage = friendlyError(err),
                    webViewUrl = cfUrl ?: fallbackWebUrl
                )
            }
        }
        if (!result.error && (result.chapterCount ?: 0) > 0) {
            remotePreviewCache[key] = result
        }
        return result
    }

    fun searchTagAcrossSources(tag: String) {
        searchAcrossSources(tag, isTagSearch = true)
    }

    fun searchAcrossSources(query: String, isTagSearch: Boolean = false) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val pinned = state.value.settings.pinnedSourceIds
        val allOnline = buildList {
            add(Triple("mangadex", "MangaDex", "en"))
            NovelSourceRegistry.all.forEach { ns ->
                add(Triple(ns.id, ns.name, "en"))
            }
            extensionManager.allSources().forEach { src ->
                add(Triple("ext:${src.id}", src.name, src.lang.ifBlank { "all" }.lowercase()))
            }
        }.distinctBy { it.first }
        val pinnedOnline = allOnline.filter { it.first in pinned }
        val targets = if (pinnedOnline.isNotEmpty()) {
            pinnedOnline
        } else {
            allOnline.filter { it.first == "mangadex" || it.third == "en" || it.third == "all" }
        }
        _browseTab.value = "sources"
        _activeSourceId.value = null
        _selectedExtensionSourceId.value = null
        globalSearch(clean, targets, usingPinned = pinnedOnline.isNotEmpty(), isTagSearch = isTagSearch)
    }

    fun globalSearch(
        rawQuery: String,
        targets: List<Triple<String, String, String>>,
        usingPinned: Boolean,
        isTagSearch: Boolean = false
    ) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            clearGlobalSearch()
            return
        }
        if (targets.isEmpty()) {
            _message.tryEmit("No searchable sources available.")
            return
        }
        globalSearchJob?.cancel()
        val initialResults = targets.map { (id, name, lang) ->
            SourceSearchResult(sourceId = id, sourceName = name, language = lang, loading = true)
        }
        _globalSearch.value = GlobalSearchState(
            query = query,
            active = true,
            searching = true,
            completedCount = 0,
            totalCount = targets.size,
            usingPinned = usingPinned,
            results = initialResults
        )
        globalSearchJob = viewModelScope.launch {
            val semaphore = Semaphore(4)
            val completed = java.util.concurrent.atomic.AtomicInteger(0)
            try {
                kotlinx.coroutines.coroutineScope {
                    targets.map { (sourceId, sourceName, lang) ->
                        async(Dispatchers.IO) {
                            semaphore.acquire()
                            try {
                                val result = runCatching {
                                    kotlinx.coroutines.withTimeout(15_000L) {
                                        if (sourceId == "mangadex") {
                                            api.browse(
                                                sort = "popular",
                                                query = if (isTagSearch) "" else query,
                                                tag = if (isTagSearch) query else null,
                                                offset = 0,
                                                includeNsfw = state.value.settings.showNsfw
                                            ).distinctBy { it.id }
                                        } else if (sourceId.startsWith("novel:")) {
                                            val ns = NovelSourceRegistry.byId(sourceId)
                                                ?: return@withTimeout emptyList<RemoteManga>()
                                            ns.browse(
                                                sort = "popular",
                                                query = if (isTagSearch) "" else query,
                                                tag = if (isTagSearch) query else null,
                                                page = 1
                                            ).first.distinctBy { it.id }
                                        } else {
                                            val id = sourceId.removePrefix("ext:").toLongOrNull()
                                                ?: return@withTimeout emptyList<RemoteManga>()
                                            val source = extensionManager.sourceById(id)
                                                ?: return@withTimeout emptyList<RemoteManga>()
                                            val baseUrl = (source as? eu.kanade.tachiyomi.source.online.HttpSource)?.baseUrl.orEmpty()
                                            val (filters, matchedTag) = if (isTagSearch) {
                                                buildExtensionFilters(source, sort = "popular", tag = query)
                                            } else {
                                                // Mihon always passes source.getFilterList() so Madara (Aqua Manga, etc.)
                                                // and theme extensions receive their default filter state.
                                                runCatching { source.getFilterList() }.getOrElse { FilterList() } to false
                                            }
                                            val searchQuery = if (isTagSearch && matchedTag) "" else query
                                            val page = source.getSearchManga(1, searchQuery, filters)
                                            cacheExtensionManga(source, page.mangas)
                                            page.mangas.map { it.toRemoteManga(baseUrl) }.distinctBy { it.id }
                                        }
                                    }
                                }
                                val entry = result.fold(
                                    onSuccess = { items ->
                                        SourceSearchResult(
                                            sourceId = sourceId,
                                            sourceName = sourceName,
                                            language = lang,
                                            items = items,
                                            loading = false
                                        )
                                    },
                                    onFailure = { err ->
                                        if (err is kotlinx.coroutines.CancellationException) throw err
                                        android.util.Log.w("KizunaExt", "globalSearch failed for $sourceName ($sourceId): ${err.message}", err)
                                        SourceSearchResult(
                                            sourceId = sourceId,
                                            sourceName = sourceName,
                                            language = lang,
                                            items = emptyList(),
                                            loading = false,
                                            error = friendlyError(err)
                                        )
                                    }
                                )
                                val doneNow = completed.incrementAndGet()
                                _globalSearch.update { cur ->
                                    if (cur.query != query) cur else cur.copy(
                                        completedCount = doneNow,
                                        searching = doneNow < cur.totalCount,
                                        results = cur.results.map { if (it.sourceId == sourceId) entry else it }
                                    )
                                }
                            } finally {
                                semaphore.release()
                            }
                        }
                    }.awaitAll()
                }
            } finally {
                _globalSearch.update { cur ->
                    if (cur.query != query) cur else cur.copy(searching = false)
                }
            }
        }
    }

    fun selectExtensionSource(sourceId: Long?) {
        if (sourceId == null) {
            openSource("mangadex")
        } else {
            openSource("ext:$sourceId")
        }
    }

    fun fetchAvailableExtensions() {
        viewModelScope.launch {
            _busy.value = "checking repositories..."
            val statuses = extensionManager.fetchAvailable(state.value.settings.repositoryUrls)
            _repoStatus.value = statuses
            _lastExtensionRefresh.value = System.currentTimeMillis()
            _busy.value = null
            val total = statuses.sumOf { it.count }
            val failed = statuses.count { it.error != null }
            _message.emit(
                when {
                    statuses.isEmpty() -> "Add a repository URL first."
                    total == 0 && failed == statuses.size -> "Couldn't read any repository. Check the URLs."
                    failed > 0 -> "Found $total extensions · $failed repo${if (failed == 1) "" else "s"} failed."
                    else -> "Found $total extensions across ${statuses.size} repos."
                }
            )
        }
    }

    fun addRepository(url: String) {
        val canonical = ExtensionManager.canonicalRepoUrl(url)
        if (canonical.isBlank()) return
        viewModelScope.launch {
            val current = state.value.settings
            if (current.repositoryUrls.any { it.equals(canonical, ignoreCase = true) }) {
                _message.emit("That repository is already added.")
                return@launch
            }
            repo.setSettings(current.copy(repositoryUrls = current.repositoryUrls + canonical))
            _busy.value = "checking new repository..."
            val statuses = extensionManager.fetchAvailable(state.value.settings.repositoryUrls)
            _repoStatus.value = statuses
            _lastExtensionRefresh.value = System.currentTimeMillis()
            _busy.value = null
            val added = statuses.firstOrNull { it.url == canonical } ?: statuses.lastOrNull()
            _message.emit(
                when {
                    added?.error != null -> "Repository failed: ${added.error}"
                    else -> "Repository added · ${added?.count ?: 0} extensions."
                }
            )
        }
    }

    fun removeRepository(url: String) {
        viewModelScope.launch {
            val current = state.value.settings
            repo.setSettings(current.copy(repositoryUrls = current.repositoryUrls.filterNot { it == url }))
            _repoStatus.value = _repoStatus.value.filterNot { it.url == url }
            _message.emit("Repository removed.")
        }
    }

    fun installExtension(ext: ExtensionManager.AvailableExtension) {
        viewModelScope.launch {
            _busy.value = "downloading ${ext.name}..."
            try {
                val file = extensionManager.downloadApk(ext.apkUrl)
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    getApplication(),
                    "${getApplication<Application>().packageName}.fileprovider",
                    file
                )
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                getApplication<Application>().startActivity(intent)
                _message.emit("Installer opened for ${ext.name}.")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun uninstallExtension(pkg: String) {
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$pkg")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        } catch (t: Throwable) {
            _message.tryEmit("Could not open the uninstaller.")
        }
    }

    fun installedVersion(pkg: String): Long =
        extensionManager.installed.value.firstOrNull { it.packageName == pkg }?.versionCode ?: 0L

    fun browseNovel(sourceId: String, sort: String, query: String, tag: String?) {
        val source = NovelSourceRegistry.byId(sourceId) ?: return
        extensionBrowseJob?.cancel()
        extensionPage = 1
        extensionBrowseJob = viewModelScope.launch {
            _extensionBrowse.value = BrowseUiState(
                loading = true,
                query = query,
                sort = sort,
                tag = tag
            )
            runCatching { withContext(Dispatchers.IO) { source.browse(sort, query, tag, 1) } }
                .onSuccess { (items, hasNext) ->
                    if (_activeSourceId.value != sourceId) return@onSuccess
                    extensionPage = 2
                    _extensionBrowse.value = BrowseUiState(
                        loading = false,
                        query = query,
                        sort = sort,
                        tag = tag,
                        items = items,
                        offset = 2,
                        endReached = !hasNext
                    )
                }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if (_activeSourceId.value != sourceId) return@onFailure
                    _extensionBrowse.value = _extensionBrowse.value.copy(loading = false, error = friendlyError(e))
                }
        }
    }

    fun loadMoreNovel(sourceId: String) {
        val source = NovelSourceRegistry.byId(sourceId) ?: return
        val current = _extensionBrowse.value
        if (current.loading || current.loadingMore || current.endReached) return
        val page = extensionPage.coerceAtLeast(2)
        extensionBrowseJob = viewModelScope.launch {
            _extensionBrowse.value = current.copy(loadingMore = true)
            runCatching {
                withContext(Dispatchers.IO) { source.browse(current.sort, current.query, current.tag, page) }
            }.onSuccess { (items, hasNext) ->
                if (_activeSourceId.value != sourceId) return@onSuccess
                extensionPage = page + 1
                _extensionBrowse.value = _extensionBrowse.value.copy(
                    loadingMore = false,
                    items = (_extensionBrowse.value.items + items).distinctBy { it.id },
                    offset = extensionPage,
                    endReached = !hasNext
                )
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (_activeSourceId.value != sourceId) return@onFailure
                _extensionBrowse.value = _extensionBrowse.value.copy(loadingMore = false, error = friendlyError(e))
            }
        }
    }

    fun addNovelManga(
        sourceId: String,
        remote: RemoteManga,
        categoryIds: List<String> = emptyList(),
        onAdded: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = "wiring up “${remote.title}”..."
            try {
                val source = NovelSourceRegistry.byId(sourceId)
                    ?: throw IllegalStateException("Novel source unavailable.")
                val detail = withContext(Dispatchers.IO) { source.fetchDetail(remote.id, remote) }
                if (detail.chapters.isEmpty()) {
                    _message.emit("No readable chapters found for that novel.")
                    return@launch
                }
                val now = System.currentTimeMillis()
                val chapters = detail.chapters.mapIndexed { idx, ch ->
                    Chapter(
                        id = "nov-${source.id}-${ch.url.hashCode().toUInt()}",
                        title = ch.title,
                        number = ch.number,
                        pages = emptyList(),
                        pageCountHint = 0,
                        remoteId = ch.url,
                        addedAt = now + idx
                    )
                }.distinctBy { it.id }
                val novel = Manga(
                    id = java.util.UUID.randomUUID().toString(),
                    title = detail.title,
                    author = detail.author,
                    description = detail.description,
                    cover = detail.coverUrl,
                    source = source.id,
                    remoteId = remote.id,
                    status = detail.status.ifBlank { "ongoing" },
                    tags = detail.tags,
                    chapters = chapters,
                    addedAt = now,
                    latestAt = now,
                    categoryIds = categoryIds.distinct()
                )
                val added = repo.addManga(novel)
                if (added) {
                    _message.emit("Added “${novel.title}” · ${chapters.size} chapters")
                    refreshStorage()
                    onAdded(novel.id)
                } else {
                    _message.emit("That light novel is already on your shelf.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun loadExtensionPopular(force: Boolean = false) {
        val sourceId = _selectedExtensionSourceId.value ?: return
        val current = _extensionBrowse.value
        val sameSource = extensionBrowseSourceId == sourceId
        if (!force && sameSource && current.loading) return
        if (!force && sameSource && current.items.isNotEmpty() && current.query.isBlank() && current.sort == "popular" && current.tag == null) return
        browseExtension(sort = "popular", query = "", tag = null)
    }

    fun searchExtension(query: String) {
        val current = _extensionBrowse.value
        browseExtension(sort = current.sort, query = query, tag = current.tag)
    }

    fun setExtensionSort(sort: String) {
        val current = _extensionBrowse.value
        browseExtension(sort = sort, query = current.query, tag = current.tag)
    }

    fun toggleExtensionTag(tag: String) {
        val current = _extensionBrowse.value
        val nextTag = if (current.tag.equals(tag, ignoreCase = true)) null else tag
        browseExtension(sort = current.sort, query = current.query, tag = nextTag)
    }

    private fun browseExtension(sort: String, query: String, tag: String?) {
        val sourceId = _selectedExtensionSourceId.value ?: return
        val source = extensionManager.sourceById(sourceId) ?: return
        extensionBrowseJob?.cancel()
        extensionBrowseSourceId = sourceId
        extensionBrowseJob = viewModelScope.launch {
            _extensionBrowse.value = BrowseUiState(
                loading = true,
                error = null,
                query = query,
                sort = sort,
                tag = tag,
                items = emptyList(),
                offset = 0,
                endReached = false
            )
            extensionPage = 1
            runCatching {
                withContext(Dispatchers.IO) { fetchExtensionPage(source, 1, sort, query, tag) }
            }
                .onSuccess { page ->
                    if (extensionBrowseSourceId != sourceId) return@onSuccess
                    cacheExtensionManga(source, page.mangas)
                    val baseUrl = (source as? eu.kanade.tachiyomi.source.online.HttpSource)?.baseUrl.orEmpty()
                    val items = page.mangas.map { it.toRemoteManga(baseUrl) }.distinctBy { it.id }
                    extensionPage = 2
                    _extensionBrowse.value = BrowseUiState(
                        loading = false,
                        query = query,
                        sort = sort,
                        tag = tag,
                        items = items,
                        offset = 2,
                        endReached = !page.hasNextPage
                    )
                }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if (extensionBrowseSourceId != sourceId) return@onFailure
                    android.util.Log.w("KizunaExt", "browseExtension failed for $sourceId", e)
                    _extensionBrowse.value = _extensionBrowse.value.copy(loading = false, error = friendlyError(e))
                }
        }
    }

    fun loadMoreExtension() {
        val sourceId = _selectedExtensionSourceId.value ?: return
        val source = extensionManager.sourceById(sourceId) ?: return
        val current = _extensionBrowse.value
        if (current.loading || current.loadingMore || current.endReached) return
        val page = extensionPage.coerceAtLeast(2)
        extensionBrowseJob = viewModelScope.launch {
            _extensionBrowse.value = current.copy(loadingMore = true)
            runCatching {
                withContext(Dispatchers.IO) {
                    fetchExtensionPage(source, page, current.sort, current.query, current.tag)
                }
            }.onSuccess { p ->
                if (extensionBrowseSourceId != sourceId) return@onSuccess
                cacheExtensionManga(source, p.mangas)
                val baseUrl = (source as? eu.kanade.tachiyomi.source.online.HttpSource)?.baseUrl.orEmpty()
                val items = p.mangas.map { it.toRemoteManga(baseUrl) }
                extensionPage = page + 1
                _extensionBrowse.value = _extensionBrowse.value.copy(
                    loadingMore = false,
                    items = (_extensionBrowse.value.items + items).distinctBy { it.id },
                    offset = extensionPage,
                    endReached = !p.hasNextPage
                )
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (extensionBrowseSourceId != sourceId) return@onFailure
                _extensionBrowse.value = _extensionBrowse.value.copy(loadingMore = false, error = friendlyError(e))
            }
        }
    }

    private suspend fun fetchExtensionPage(
        source: Source,
        page: Int,
        sort: String,
        query: String,
        tag: String?
    ): eu.kanade.tachiyomi.source.model.MangasPage {
        val cat = source as? eu.kanade.tachiyomi.source.CatalogueSource
        val hasQuery = query.isNotBlank()
        val hasTag = !tag.isNullOrBlank()
        if (!hasQuery && !hasTag) {
            return when (sort) {
                "newest" -> {
                    if (cat?.supportsLatest == true) source.getLatestUpdates(page)
                    else {
                        val (filters, _) = buildExtensionFilters(source, sort = "newest", tag = null)
                        runCatching { source.getSearchManga(page, "", filters) }
                            .getOrElse { source.getPopularManga(page) }
                    }
                }
                "oldest" -> {
                    val (filters, _) = buildExtensionFilters(source, sort = "oldest", tag = null)
                    val res = runCatching { source.getSearchManga(page, "", filters) }
                        .getOrElse { source.getPopularManga(page) }
                    if (res.mangas.isNotEmpty()) res else source.getPopularManga(page).let {
                        eu.kanade.tachiyomi.source.model.MangasPage(it.mangas.reversed(), it.hasNextPage)
                    }
                }
                else -> source.getPopularManga(page)
            }
        }
        val (filters, matchedTag) = buildExtensionFilters(source, sort = sort, tag = tag)
        val effectiveQuery = when {
            hasQuery -> query
            hasTag && !matchedTag -> tag.orEmpty()
            else -> ""
        }
        return source.getSearchManga(page, effectiveQuery, filters)
    }

    private fun buildExtensionMultiTagFilters(
        source: Source,
        sort: String,
        tags: List<String>
    ): Pair<FilterList, List<String>> {
        val cat = source as? eu.kanade.tachiyomi.source.CatalogueSource ?: return FilterList() to emptyList()
        val filters = runCatching { cat.getFilterList() }.getOrElse { return FilterList() to emptyList() }
        val normalizedTargets = tags
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .associateBy { com.kurizu.kizuna.data.RecommendationEngine.normalizeTag(it) }
        if (normalizedTargets.isEmpty()) return filters to emptyList()

        val matched = LinkedHashSet<String>()
        fun matchTarget(candidate: String): String? {
            val clean = candidate.trim()
            if (clean.isEmpty()) return null
            val norm = com.kurizu.kizuna.data.RecommendationEngine.normalizeTag(clean)
            return normalizedTargets[norm]
        }

        fun visit(items: List<*>) {
            for (f in items) {
                when (f) {
                    is eu.kanade.tachiyomi.source.model.Filter.Group<*> -> visit(f.state)
                    is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> {
                        matchTarget(f.name)?.let { label ->
                            f.state = true
                            matched += label
                        }
                    }
                    is eu.kanade.tachiyomi.source.model.Filter.TriState -> {
                        matchTarget(f.name)?.let { label ->
                            f.state = eu.kanade.tachiyomi.source.model.Filter.TriState.STATE_INCLUDE
                            matched += label
                        }
                    }
                    is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> {
                        if (matched.isEmpty()) {
                            for ((_, label) in normalizedTargets) {
                                val idx = f.values.indexOfFirst { matchTarget(it.toString()) == label }
                                if (idx >= 0) {
                                    f.state = idx
                                    matched += label
                                    break
                                }
                            }
                        }
                        if (sort == "newest") {
                            val idx = f.values.indexOfFirst {
                                val s = it.toString().lowercase()
                                s.contains("new") || s.contains("latest") || s.contains("update")
                            }
                            if (idx >= 0) f.state = idx
                        }
                    }
                }
            }
        }
        runCatching { visit(filters.list) }
        return filters to matched.toList()
    }

    private fun buildExtensionFilters(
        source: Source,
        sort: String,
        tag: String?
    ): Pair<FilterList, Boolean> {
        val cat = source as? eu.kanade.tachiyomi.source.CatalogueSource ?: return FilterList() to false
        val filters = runCatching { cat.getFilterList() }.getOrElse { return FilterList() to false }
        var matchedTag = false
        val rawTag = tag?.trim().orEmpty()
        val targetTag = rawTag.lowercase()
        val targetNorm = if (rawTag.isNotEmpty()) {
            com.kurizu.kizuna.data.RecommendationEngine.normalizeTag(rawTag)
        } else ""

        fun tagMatches(candidate: String): Boolean {
            if (targetTag.isEmpty()) return false
            val candClean = candidate.trim()
            if (candClean.equals(targetTag, ignoreCase = true)) return true
            return com.kurizu.kizuna.data.RecommendationEngine.normalizeTag(candClean) == targetNorm
        }

        fun visit(items: List<*>) {
            for (f in items) {
                when (f) {
                    is eu.kanade.tachiyomi.source.model.Filter.Group<*> -> visit(f.state)
                    is eu.kanade.tachiyomi.source.model.Filter.CheckBox -> {
                        if (tagMatches(f.name)) {
                            f.state = true
                            matchedTag = true
                        }
                    }
                    is eu.kanade.tachiyomi.source.model.Filter.TriState -> {
                        if (tagMatches(f.name)) {
                            f.state = eu.kanade.tachiyomi.source.model.Filter.TriState.STATE_INCLUDE
                            matchedTag = true
                        }
                    }
                    is eu.kanade.tachiyomi.source.model.Filter.Select<*> -> {
                        if (targetTag.isNotEmpty()) {
                            val idx = f.values.indexOfFirst { tagMatches(it.toString()) }
                            if (idx >= 0) {
                                f.state = idx
                                matchedTag = true
                            }
                        }
                        if (sort == "newest") {
                            val idx = f.values.indexOfFirst {
                                val s = it.toString().lowercase()
                                s.contains("new") || s.contains("latest") || s.contains("update")
                            }
                            if (idx >= 0) f.state = idx
                        } else if (sort == "oldest") {
                            val idx = f.values.indexOfFirst {
                                val s = it.toString().lowercase()
                                s.contains("old") || s.contains("created") || s.contains("a-z")
                            }
                            if (idx >= 0) f.state = idx
                        }
                    }
                    is eu.kanade.tachiyomi.source.model.Filter.Sort -> {
                        if (sort == "newest") {
                            val idx = f.values.indexOfFirst {
                                val s = it.lowercase()
                                s.contains("new") || s.contains("latest") || s.contains("update")
                            }
                            if (idx >= 0) f.state = eu.kanade.tachiyomi.source.model.Filter.Sort.Selection(idx, ascending = false)
                        } else if (sort == "oldest") {
                            val cur = f.state
                            val idx = f.values.indexOfFirst {
                                val s = it.lowercase()
                                s.contains("old") || s.contains("date") || s.contains("create") || s.contains("update")
                            }.takeIf { it >= 0 } ?: cur?.index ?: 0
                            f.state = eu.kanade.tachiyomi.source.model.Filter.Sort.Selection(idx, ascending = true)
                        }
                    }
                }
            }
        }
        runCatching { visit(filters.list) }
        return filters to matchedTag
    }

    private fun cacheExtensionManga(source: Source, mangas: List<SManga>) {
        val httpSource = source as? eu.kanade.tachiyomi.source.online.HttpSource
        val headers = httpSource?.headers
        val baseUrl = httpSource?.baseUrl.orEmpty()
        mangas.forEach { smanga ->
            extensionMangaMap[smanga.url] = source to smanga
            if (headers != null) {
                smanga.thumbnail_url?.takeIf { it.isNotBlank() }?.let { rawCover ->
                    val cover = absoluteUrl(baseUrl, rawCover)
                    ImageHeaders.register(cover, headers)
                }
            }
        }
    }

    fun addMultipleRemote(
        targets: List<Pair<String, RemoteManga>>,
        categoryIds: List<String> = emptyList()
    ) {
        if (targets.isEmpty()) return
        val cleanCats = categoryIds.distinct()
        viewModelScope.launch {
            var addedCount = 0
            var skippedCount = 0
            targets.forEachIndexed { idx, (sourceId, remote) ->
                _busy.value = "adding ${idx + 1}/${targets.size}: ${remote.title.take(24)}..."
                val added = runCatching {
                    when {
                        sourceId == "mangadex" -> {
                            val chapters = api.chapters(remote.id)
                            repo.addManga(remote.toManga(chapters).copy(categoryIds = cleanCats))
                        }
                        sourceId.startsWith("novel:") -> {
                            val source = NovelSourceRegistry.byId(sourceId) ?: return@runCatching false
                            val detail = withContext(Dispatchers.IO) { source.fetchDetail(remote.id, remote) }
                            if (detail.chapters.isEmpty()) return@runCatching false
                            val now = System.currentTimeMillis()
                            val chapters = detail.chapters.mapIndexed { cIdx, ch ->
                                Chapter(
                                    id = "nov-${source.id}-${ch.url.hashCode().toUInt()}",
                                    title = ch.title,
                                    number = ch.number,
                                    pages = emptyList(),
                                    pageCountHint = 0,
                                    remoteId = ch.url,
                                    addedAt = now + cIdx
                                )
                            }
                            repo.addManga(
                                Manga(
                                    id = "nov-${source.id}-${remote.id.hashCode().toUInt()}",
                                    title = detail.title.ifBlank { remote.title },
                                    author = detail.author.ifBlank { remote.author },
                                    description = detail.description.ifBlank { remote.description },
                                    cover = detail.coverUrl.ifBlank { remote.coverUrl },
                                    source = source.id,
                                    remoteId = remote.id,
                                    status = "plan",
                                    publicationStatus = detail.status.ifBlank { remote.publicationStatus },
                                    tags = detail.tags.ifEmpty { remote.tags },
                                    chapters = chapters,
                                    addedAt = now,
                                    latestAt = now,
                                    categoryIds = cleanCats
                                )
                            )
                        }
                        else -> {
                            val sid = sourceId.removePrefix("ext:").toLongOrNull() ?: return@runCatching false
                            val source = extensionManager.sourceById(sid) ?: return@runCatching false
                            val smanga = extensionMangaMap[remote.id]?.second?.copy()
                                ?: SManga.create().apply {
                                    url = remote.id
                                    title = remote.title
                                    thumbnail_url = remote.coverUrl
                                }
                            val update = withContext(Dispatchers.IO) {
                                source.getMangaUpdate(smanga, emptyList(), true, true)
                            }
                            repo.addManga(
                                extensionUpdateToManga(source, update.manga, update.chapters, fallback = remote)
                                    .copy(categoryIds = cleanCats)
                            )
                        }
                    }
                }.getOrDefault(false)
                if (added) addedCount++ else skippedCount++
            }
            _busy.value = null
            refreshStorage()
            val msg = buildString {
                append("Added $addedCount title${if (addedCount == 1) "" else "s"} to your shelf")
                if (skippedCount > 0) append(" ($skippedCount already on shelf or empty)")
                append(".")
            }
            _message.emit(msg)
        }
    }

    fun addExtensionManga(
        sourceId: Long,
        remote: RemoteManga,
        categoryIds: List<String> = emptyList(),
        onAdded: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = "wiring up “${remote.title}”..."
            try {
                val source = extensionManager.sourceById(sourceId)
                    ?: throw IllegalStateException("Source not installed.")
                val smanga = extensionMangaMap[remote.id]?.second?.copy()
                    ?: SManga.create().apply {
                        url = remote.id
                        title = remote.title
                        thumbnail_url = remote.coverUrl
                    }
                val update = withContext(Dispatchers.IO) {
                    source.getMangaUpdate(smanga, emptyList(), true, true)
                }
                val manga = extensionUpdateToManga(source, update.manga, update.chapters, fallback = remote)
                    .copy(categoryIds = categoryIds.distinct())
                val added = repo.addManga(manga)
                if (added) {
                    _message.emit("Added “${manga.title}” · ${manga.chapters.size} chapters")
                    refreshStorage()
                    onAdded(manga.id)
                } else {
                    _message.emit("That one is already on your shelf.")
                }
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    private fun extensionUpdateToManga(
        source: Source,
        smanga: SManga,
        schapters: List<eu.kanade.tachiyomi.source.model.SChapter>,
        fallback: RemoteManga? = null
    ): Manga {
        val now = System.currentTimeMillis()
        val httpSource = source as? eu.kanade.tachiyomi.source.online.HttpSource
        val resolvedCover = smanga.thumbnail_url?.takeIf { it.isNotBlank() }?.let {
            absoluteUrl(httpSource?.baseUrl.orEmpty(), it)
        }?.takeIf { it.isNotBlank() } ?: fallback?.coverUrl.orEmpty()
        if (resolvedCover.isNotBlank()) {
            httpSource?.headers?.let { headers ->
                ImageHeaders.register(resolvedCover, headers)
            }
        }
        val chapters = schapters.map { sch ->
            Chapter(
                id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                title = sch.name.ifBlank { "Chapter" },
                number = chapterNumberFor(sch, ""),
                pages = emptyList(),
                pageCountHint = 0,
                remoteId = sch.url,
                addedAt = normalizeDate(sch.date_upload),
                scanlator = sch.scanlator.orEmpty()
            )
        }.distinctBy { it.id }
        return Manga(
            id = java.util.UUID.randomUUID().toString(),
            title = smanga.title.ifBlank { fallback?.title.orEmpty().ifBlank { "Untitled" } },
            author = smanga.author?.takeIf { it.isNotBlank() } ?: fallback?.author.orEmpty(),
            description = smanga.description?.takeIf { it.isNotBlank() } ?: fallback?.description.orEmpty(),
            cover = resolvedCover,
            source = "ext:${source.id}",
            remoteId = smanga.url.ifBlank { fallback?.id.orEmpty() }.takeIf { it.isNotBlank() },
            status = statusString(smanga.status),
            tags = smanga.getGenres()?.takeIf { it.isNotEmpty() } ?: fallback?.tags.orEmpty(),
            chapters = chapters,
            addedAt = now,
            latestAt = chapters.maxOfOrNull { it.addedAt } ?: now
        )
    }

    private fun chapterNumberFor(sch: eu.kanade.tachiyomi.source.model.SChapter, fallback: String): String =
        if (sch.chapter_number >= 0f) sch.chapter_number.toString().removeSuffix(".0")
        else com.kurizu.kizuna.data.extractChapterNumber(sch.name) ?: fallback

    private fun normalizeDate(value: Long): Long =
        if (value <= 0L) System.currentTimeMillis()
        else if (value > 1_000_000_000_000L) value else value * 1000L

    private fun statusString(status: Int): String = when (status) {
        eu.kanade.tachiyomi.source.model.SManga.ONGOING -> "ongoing"
        eu.kanade.tachiyomi.source.model.SManga.COMPLETED -> "completed"
        eu.kanade.tachiyomi.source.model.SManga.LICENSED -> "licensed"
        eu.kanade.tachiyomi.source.model.SManga.PUBLISHING_FINISHED -> "completed"
        eu.kanade.tachiyomi.source.model.SManga.CANCELLED -> "cancelled"
        eu.kanade.tachiyomi.source.model.SManga.ON_HIATUS -> "hiatus"
        else -> "unknown"
    }

    private fun SManga.toRemoteManga(baseUrl: String = ""): RemoteManga = RemoteManga(
        id = url,
        title = title,
        author = author ?: "",
        description = description ?: "",
        coverUrl = thumbnail_url?.takeIf { it.isNotBlank() }?.let { absoluteUrl(baseUrl, it) } ?: "",
        tags = getGenres() ?: emptyList(),
        publicationStatus = statusString(status),
        year = ""
    )

    // ------------------------------------------------------------- novel writer

    fun createStudioNovel(
        title: String,
        author: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        coverUri: Uri? = null,
        onCreated: (mangaId: String, chapterId: String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifBlank { "Untitled Novel" }
            val mangaId = java.util.UUID.randomUUID().toString()
            val chapterId = "stu-${java.util.UUID.randomUUID().toString().take(12)}"
            val now = System.currentTimeMillis()
            val coverPath = withContext(Dispatchers.IO) {
                if (coverUri != null) copyStudioCover(mangaId, coverUri) else ""
            }
            val chapterFile = withContext(Dispatchers.IO) {
                val dir = File(getApplication<Application>().filesDir, "library/$mangaId/studio")
                dir.mkdirs()
                File(dir, "$chapterId.txt").apply { writeText("", Charsets.UTF_8) }
            }
            val firstChapter = Chapter(
                id = chapterId,
                title = "Chapter 1",
                number = "1",
                pages = listOf(chapterFile.absolutePath),
                pageCountHint = 0,
                addedAt = now
            )
            val cleanTags = (listOf("Light Novel", "Original") + tags.map { it.trim() }.filter { it.isNotBlank() })
                .distinctBy { it.lowercase() }
                .take(10)
            val novelCat = state.value.categories.firstOrNull {
                it.id == KizunaRepository.CAT_NOVELS_ID ||
                    it.name.equals("Novels", ignoreCase = true) ||
                    it.name.equals("Novel", ignoreCase = true)
            }
            val novel = Manga(
                id = mangaId,
                title = cleanTitle,
                author = author.trim().ifBlank { "You" },
                description = description.trim(),
                cover = coverPath,
                source = "studio",
                status = "ongoing",
                tags = cleanTags,
                chapters = listOf(firstChapter),
                addedAt = now,
                latestAt = now,
                categoryIds = listOfNotNull(novelCat?.id)
            )
            repo.addManga(novel)
            refreshStorage()
            _message.emit("Created “$cleanTitle” ♡")
            onCreated(mangaId, chapterId)
        }
    }

    fun updateStudioNovelMeta(
        mangaId: String,
        title: String,
        author: String,
        description: String,
        tags: List<String>,
        status: String,
        coverUri: Uri? = null
    ) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val coverPath = if (coverUri != null) {
                withContext(Dispatchers.IO) { copyStudioCover(mangaId, coverUri) }.ifBlank { manga.cover }
            } else {
                manga.cover
            }
            val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(10)
            repo.replaceManga(
                manga.copy(
                    title = title.trim().ifBlank { manga.title },
                    author = author.trim(),
                    description = description.trim(),
                    tags = cleanTags,
                    status = status.ifBlank { manga.status },
                    cover = coverPath
                )
            )
            refreshStorage()
            _message.emit("Novel details saved ♡")
        }
    }

    fun createStudioChapter(
        mangaId: String,
        title: String = "",
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val nextNum = (manga.chapters.mapNotNull { it.number.toIntOrNull() }.maxOrNull() ?: manga.chapters.size) + 1
            val chapterId = "stu-${java.util.UUID.randomUUID().toString().take(12)}"
            val cleanTitle = title.trim().ifBlank { "Chapter $nextNum" }
            val now = System.currentTimeMillis()
            val chapterFile = withContext(Dispatchers.IO) {
                val dir = File(getApplication<Application>().filesDir, "library/$mangaId/studio")
                dir.mkdirs()
                File(dir, "$chapterId.txt").apply { writeText("", Charsets.UTF_8) }
            }
            val newChapter = Chapter(
                id = chapterId,
                title = cleanTitle,
                number = nextNum.toString(),
                pages = listOf(chapterFile.absolutePath),
                pageCountHint = 0,
                addedAt = now
            )
            repo.replaceManga(
                manga.copy(
                    chapters = manga.chapters + newChapter,
                    latestAt = now
                )
            )
            onCreated(chapterId)
        }
    }

    fun saveStudioChapter(
        mangaId: String,
        chapterId: String,
        title: String,
        bodyText: String,
        silent: Boolean = false
    ) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return@launch
            val normalized = bodyText.replace("\r\n", "\n")
            val paragraphCount = normalized.split(Regex("\\n\\s*\\n|\\n")).count { it.isNotBlank() }
            val filePath = withContext(Dispatchers.IO) {
                val existing = chapter.pages.firstOrNull()?.takeIf { it.isNotBlank() }?.let { File(it) }
                val dest = existing ?: File(
                    File(getApplication<Application>().filesDir, "library/$mangaId/studio").apply { mkdirs() },
                    "$chapterId.txt"
                )
                dest.parentFile?.mkdirs()
                dest.writeText(normalized, Charsets.UTF_8)
                dest.absolutePath
            }
            val now = System.currentTimeMillis()
            val updatedChapter = chapter.copy(
                title = title.trim().ifBlank { chapter.title },
                pages = listOf(filePath),
                pageCountHint = paragraphCount
            )
            val fresh = state.value.library.firstOrNull { it.id == mangaId } ?: manga
            repo.replaceManga(
                fresh.copy(
                    chapters = fresh.chapters.map { if (it.id == chapterId) updatedChapter else it },
                    latestAt = now
                )
            )
            if (!silent) {
                _message.emit("Saved “${updatedChapter.title}” ♡")
            }
        }
    }

    suspend fun readStudioChapterText(mangaId: String, chapterId: String): String = withContext(Dispatchers.IO) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@withContext ""
        val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return@withContext ""
        val path = chapter.pages.firstOrNull() ?: return@withContext ""
        val file = File(path)
        if (file.isFile) runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("") else ""
    }

    fun deleteStudioChapter(mangaId: String, chapterId: String) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return@launch
            withContext(Dispatchers.IO) {
                chapter.pages.firstOrNull()?.let { runCatching { File(it).delete() } }
            }
            repo.replaceManga(
                manga.copy(chapters = manga.chapters.filterNot { it.id == chapterId })
            )
            refreshStorage()
            _message.emit("Deleted “${chapter.title}”.")
        }
    }

    fun exportStudioNovelTxt(mangaId: String, uri: Uri) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            _busy.value = "exporting manuscript..."
            try {
                withContext(Dispatchers.IO) {
                    val out = buildString {
                        appendLine(manga.title)
                        if (manga.author.isNotBlank()) appendLine("By ${manga.author}")
                        if (manga.description.isNotBlank()) {
                            appendLine()
                            appendLine(manga.description)
                        }
                        appendLine()
                        appendLine("=".repeat(40))
                        manga.readingOrderChapters.forEach { ch ->
                            appendLine()
                            appendLine(ch.title)
                            appendLine("-".repeat(ch.title.length.coerceAtMost(40)))
                            appendLine()
                            val text = ch.pages.firstOrNull()?.let { File(it) }
                                ?.takeIf { it.isFile }
                                ?.readText(Charsets.UTF_8)
                                .orEmpty()
                            appendLine(text.trim())
                            appendLine()
                        }
                    }
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(out.toByteArray(Charsets.UTF_8))
                    } ?: throw IOException("Could not open export destination.")
                }
                _message.emit("Exported “${manga.title}.txt” ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun exportStudioNovelMarkdown(mangaId: String, uri: Uri) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            _busy.value = "exporting markdown..."
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        com.kurizu.kizuna.data.NovelExporter.exportMarkdown(manga, stream)
                    } ?: throw IOException("Could not open export destination.")
                }
                _message.emit("Exported “${manga.title}.md” ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun exportStudioNovelDocx(mangaId: String, uri: Uri) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            _busy.value = "exporting Word (.docx)..."
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        com.kurizu.kizuna.data.NovelExporter.exportDocx(manga, stream)
                    } ?: throw IOException("Could not open export destination.")
                }
                _message.emit("Exported “${manga.title}.docx” ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun updateStudioWordGoals(mangaId: String, wordGoal: Int, chapterWordGoal: Int) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            repo.replaceManga(
                manga.copy(
                    wordGoal = wordGoal.coerceIn(500, 500_000),
                    chapterWordGoal = chapterWordGoal.coerceIn(100, 50_000)
                )
            )
            _message.emit("Word goals updated ♡")
        }
    }

    suspend fun computeStudioTotalWords(mangaId: String): Int = withContext(Dispatchers.IO) {
        val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@withContext 0
        var total = 0
        manga.chapters.forEach { ch ->
            val path = ch.pages.firstOrNull() ?: return@forEach
            val file = File(path)
            if (file.isFile) {
                val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("").trim()
                if (text.isNotEmpty()) {
                    total += text.split(Regex("\\s+")).size
                }
            }
        }
        total
    }

    fun addStudioChapterImage(mangaId: String, uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val mime = resolver.getType(uri).orEmpty()
                    val ext = when {
                        mime.contains("png") -> "png"
                        mime.contains("webp") -> "webp"
                        mime.contains("gif") -> "gif"
                        else -> "jpg"
                    }
                    val dir = File(getApplication<Application>().filesDir, "library/$mangaId/images").apply { mkdirs() }
                    val dest = File(dir, "ill_${System.currentTimeMillis()}.$ext")
                    resolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { input.copyTo(it) }
                    }
                    if (dest.length() > 0L) dest.absolutePath else ""
                }.getOrDefault("")
            }
            if (savedPath.isNotBlank()) {
                refreshStorage()
                onSaved(savedPath)
            } else {
                _message.emit("Couldn't import that image.")
            }
        }
    }

    private fun copyStudioCover(mangaId: String, uri: Uri): String {
        return runCatching {
            val resolver = getApplication<Application>().contentResolver
            val mime = resolver.getType(uri).orEmpty()
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                else -> "jpg"
            }
            val dir = File(getApplication<Application>().filesDir, "library/$mangaId").apply { mkdirs() }
            val dest = File(dir, "cover_${System.currentTimeMillis()}.$ext")
            resolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { input.copyTo(it) }
            } ?: return ""
            dest.absolutePath
        }.getOrDefault("")
    }

    fun exportStudioNovelEpub(mangaId: String, uri: Uri) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            _busy.value = "building epub..."
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                        com.kurizu.kizuna.data.EpubExporter.export(manga, stream)
                    } ?: throw IOException("Could not open export destination.")
                }
                _message.emit("Exported “${manga.title}.epub” ♡")
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    fun saveStoryNote(
        mangaId: String,
        noteId: String? = null,
        title: String,
        category: String,
        body: String
    ) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank { "Untitled Note" }
            val cleanCategory = category.trim().ifBlank { "Note" }
            val cleanBody = body.trim()
            val updatedNotes = if (noteId != null && manga.notes.any { it.id == noteId }) {
                manga.notes.map { n ->
                    if (n.id == noteId) n.copy(title = cleanTitle, category = cleanCategory, body = cleanBody, updatedAt = now)
                    else n
                }
            } else {
                listOf(
                    com.kurizu.kizuna.data.StoryNote(
                        title = cleanTitle,
                        category = cleanCategory,
                        body = cleanBody,
                        updatedAt = now
                    )
                ) + manga.notes
            }
            repo.replaceManga(manga.copy(notes = updatedNotes))
            _message.emit("Saved note “$cleanTitle” ♡")
        }
    }

    fun deleteStoryNote(mangaId: String, noteId: String) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            repo.replaceManga(manga.copy(notes = manga.notes.filterNot { it.id == noteId }))
            _message.emit("Note deleted.")
        }
    }

    // --------------------------------------------------------------- bookmarks

    fun toggleBookmark(mangaId: String, chapterId: String, page: Int, snippet: String = "") {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val chapter = manga.chapters.firstOrNull { it.id == chapterId } ?: return@launch
            val bm = com.kurizu.kizuna.data.Bookmark(
                mangaId = manga.id,
                chapterId = chapter.id,
                mangaTitle = manga.title,
                chapterTitle = chapter.title,
                page = page.coerceAtLeast(0),
                snippet = snippet.trim().take(160),
                isNovel = manga.isNovel
            )
            val added = repo.toggleBookmark(bm)
            _message.emit(if (added) "Bookmarked ♡" else "Bookmark removed.")
        }
    }

    fun removeBookmark(id: String) {
        viewModelScope.launch { repo.removeBookmark(id) }
    }

    fun clearBookmarks() {
        viewModelScope.launch {
            repo.clearBookmarks()
            _message.emit("Bookmarks cleared.")
        }
    }

    // -------------------------------------------------------- source migration

    suspend fun searchMigrationSources(
        manga: Manga,
        query: String
    ): List<SourceSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val targets: List<Triple<String, String, String>> = if (manga.isNovel) {
            NovelSourceRegistry.all
                .filter { it.id != manga.source }
                .map { Triple(it.id, it.name, "en") }
        } else {
            buildList {
                if (manga.source != "mangadex") add(Triple("mangadex", "MangaDex", "en"))
                extensionManager.installed.value
                    .flatMap { it.sources }
                    .filter { "ext:${it.id}" != manga.source && (it.lang.equals("en", true) || it.lang.equals("all", true)) }
                    .distinctBy { it.id }
                    .take(16)
                    .forEach { src -> add(Triple("ext:${src.id}", src.name, src.lang)) }
            }
        }
        val sem = Semaphore(4)
        kotlinx.coroutines.coroutineScope {
            targets.map { (srcId, srcName, lang) ->
                async {
                    sem.acquire()
                    try {
                        val items = runCatching {
                            kotlinx.coroutines.withTimeout(12_000L) {
                                when {
                                    srcId == "mangadex" ->
                                        api.browse(sort = "popular", query = cleanQuery, tag = null, offset = 0, includeNsfw = state.value.settings.showNsfw)
                                    srcId.startsWith("novel:") ->
                                        NovelSourceRegistry.byId(srcId)?.browse("popular", cleanQuery, null, 1)?.first.orEmpty()
                                    srcId.startsWith("ext:") -> {
                                        val sid = srcId.removePrefix("ext:").toLongOrNull() ?: return@withTimeout emptyList()
                                        val src = extensionManager.sourceById(sid) ?: return@withTimeout emptyList()
                                        val base = (src as? eu.kanade.tachiyomi.source.online.HttpSource)?.baseUrl.orEmpty()
                                        val defaultFilters = runCatching { src.getFilterList() }.getOrElse { FilterList() }
                                        val page = src.getSearchManga(1, cleanQuery, defaultFilters)
                                        cacheExtensionManga(src, page.mangas)
                                        page.mangas.map { it.toRemoteManga(base) }
                                    }
                                    else -> emptyList()
                                }
                            }
                        }.getOrDefault(emptyList()).distinctBy { it.id }.take(8)
                        SourceSearchResult(srcId, srcName, lang, items = items, loading = false)
                    } finally {
                        sem.release()
                    }
                }
            }.awaitAll().filter { it.items.isNotEmpty() }
        }
    }

    fun migrateManga(
        mangaId: String,
        targetSourceId: String,
        targetRemote: RemoteManga,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val old = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            _busy.value = "migrating “${old.title}”..."
            try {
                val now = System.currentTimeMillis()
                val fetched: Manga = withContext(Dispatchers.IO) {
                    when {
                        targetSourceId == "mangadex" -> {
                            val chapters = api.chapters(targetRemote.id)
                            targetRemote.toManga(chapters)
                        }
                        targetSourceId.startsWith("novel:") -> {
                            val src = NovelSourceRegistry.byId(targetSourceId)
                                ?: throw IOException("Target novel source unavailable.")
                            val detail = src.fetchDetail(targetRemote.id, targetRemote)
                            val chs = detail.chapters.mapIndexed { idx, ch ->
                                Chapter(
                                    id = "nov-${src.id}-${ch.url.hashCode().toUInt()}",
                                    title = ch.title,
                                    number = ch.number,
                                    remoteId = ch.url,
                                    addedAt = now + idx
                                )
                            }.distinctBy { it.id }
                            Manga(
                                id = old.id,
                                title = detail.title,
                                author = detail.author,
                                description = detail.description,
                                cover = detail.coverUrl,
                                source = src.id,
                                remoteId = targetRemote.id,
                                status = detail.status.ifBlank { old.status },
                                tags = detail.tags,
                                chapters = chs,
                                addedAt = old.addedAt,
                                latestAt = now
                            )
                        }
                        targetSourceId.startsWith("ext:") -> {
                            val sid = targetSourceId.removePrefix("ext:").toLongOrNull()
                                ?: throw IOException("Target source unavailable.")
                            val src = extensionManager.sourceById(sid)
                                ?: throw IOException("Target extension is not installed.")
                            val smanga = eu.kanade.tachiyomi.source.model.SManga.create().apply {
                                url = targetRemote.id
                                title = targetRemote.title
                                thumbnail_url = targetRemote.coverUrl
                                author = targetRemote.author
                                description = targetRemote.description
                            }
                            val update = src.getMangaUpdate(smanga, emptyList(), true, true)
                            extensionUpdateToManga(src, update.manga, update.chapters)
                        }
                        else -> throw IOException("Unsupported migration target.")
                    }
                }
                if (fetched.chapters.isEmpty()) {
                    _message.emit("Target source has no readable chapters.")
                    return@launch
                }
                // Transfer read progress by canonical chapter key AND up to highest read chapter number
                val readKeys = old.chapters.filter { it.read }
                    .map { com.kurizu.kizuna.data.canonicalChapterKey(it) }
                    .toSet()
                val maxReadNum = old.chapters.filter { it.read }
                    .mapNotNull { it.number.toDoubleOrNull() ?: com.kurizu.kizuna.data.extractChapterNumber(it.title)?.toDoubleOrNull() }
                    .maxOrNull()

                val transferredChapters = com.kurizu.kizuna.data.deduplicateChapters(fetched.chapters).map { ch ->
                    val key = com.kurizu.kizuna.data.canonicalChapterKey(ch)
                    val chNum = ch.number.toDoubleOrNull() ?: com.kurizu.kizuna.data.extractChapterNumber(ch.title)?.toDoubleOrNull()
                    val wasRead = key in readKeys || (maxReadNum != null && chNum != null && chNum <= maxReadNum)
                    if (wasRead) ch.copy(read = true) else ch
                }

                // Clean old offline downloads since chapters now belong to the new source
                withContext(Dispatchers.IO) {
                    File(getApplication<Application>().filesDir, "library/${old.id}/offline").deleteRecursively()
                }

                val keepCustomCover = old.cover.contains("custom_cover_") && File(old.cover).isFile
                val migrated = old.copy(
                    title = fetched.title.ifBlank { old.title },
                    author = fetched.author.ifBlank { old.author },
                    description = fetched.description.ifBlank { old.description },
                    cover = if (keepCustomCover) old.cover else fetched.cover.ifBlank { old.cover },
                    source = fetched.source,
                    remoteId = fetched.remoteId,
                    tags = fetched.tags.ifEmpty { old.tags },
                    chapters = transferredChapters,
                    latestAt = now
                )
                repo.replaceManga(migrated)
                refreshStorage()
                val transferredCount = transferredChapters.count { it.read }
                _message.emit("Migrated to ${fetched.title} · $transferredCount read chapters kept ♡")
                onDone()
            } catch (t: Throwable) {
                _message.emit(friendlyError(t))
            } finally {
                _busy.value = null
            }
        }
    }

    // ------------------------------------------------- glossary & metadata

    fun showToast(text: String) {
        _message.tryEmit(text)
    }

    fun updateTranslationGlossary(mangaId: String, glossary: Map<String, String>) {
        val cleaned = glossary.entries
            .map { it.key.trim() to it.value.trim() }
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .toMap()
        viewModelScope.launch {
            repo.updateMangaById(mangaId) { it.copy(translationGlossary = cleaned) }
            com.kurizu.kizuna.data.NovelTranslator.clearCacheForManga(getApplication(), mangaId)
            _message.emit("Glossary saved (${cleaned.size} term${if (cleaned.size == 1) "" else "s"}) ♡")
        }
    }

    fun updateMangaMetadata(
        mangaId: String,
        title: String,
        author: String,
        description: String,
        tags: List<String>,
        coverUrl: String,
        pickedCoverUri: Uri? = null
    ) {
        viewModelScope.launch {
            val existing = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            var resolvedCover = coverUrl.trim().ifBlank { existing.cover }
            if (pickedCoverUri != null) {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(getApplication<Application>().filesDir, "library/$mangaId").apply { mkdirs() }
                        dir.listFiles()?.filter { it.name.startsWith("custom_cover_") }?.forEach { it.delete() }
                        val dest = File(dir, "custom_cover_${System.currentTimeMillis()}.jpg")
                        getApplication<Application>().contentResolver.openInputStream(pickedCoverUri)?.use { input ->
                            dest.outputStream().use { out -> input.copyTo(out) }
                        }
                        dest.takeIf { it.isFile && it.length() > 0L }?.absolutePath
                    }.getOrNull()
                }
                if (savedPath != null) {
                    resolvedCover = savedPath
                } else {
                    _message.emit("Couldn't read the selected cover image.")
                }
            }
            val cleanTitle = title.trim().ifBlank { existing.title }
            val cleanAuthor = author.trim()
            val cleanDesc = description.trim()
            val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(16)
            repo.updateMangaById(mangaId) { cur ->
                cur.copy(
                    title = cleanTitle,
                    author = cleanAuthor,
                    description = cleanDesc,
                    tags = cleanTags,
                    cover = resolvedCover
                )
            }
            refreshStorage()
            _message.emit("Updated “$cleanTitle” ♡")
        }
    }

    fun sendTestUpdateNotification() {
        viewModelScope.launch {
            val sample = state.value.library
                .sortedWith(compareByDescending<Manga> { it.isNovel }.thenByDescending { it.latestAt })
                .let { lib ->
                    val mangas = lib.filter { !it.isNovel }.take(2)
                    val novels = lib.filter { it.isNovel }.take(2)
                    (mangas + novels).ifEmpty { lib.take(4) }
                }
                .map { m ->
                    val latest = m.latestChapter
                    com.kurizu.kizuna.data.UpdatedTitleSummary(
                        mangaId = m.id,
                        title = m.title,
                        isNovel = m.isNovel,
                        newCount = 1,
                        latestChapterTitle = latest?.title ?: "Chapter 1",
                        latestChapterKey = latest?.let { com.kurizu.kizuna.data.canonicalChapterKey(it) } ?: "test",
                        coverUrl = m.cover
                    )
                }
            if (sample.isEmpty()) {
                _message.emit("Add a manga or novel to your shelf first to preview notifications.")
                return@launch
            }
            LibraryUpdateWorker.postUpdateNotification(getApplication(), sample, forceShow = true)
            _message.emit("Sent expandable notification preview — pull down to check it ♡")
        }
    }

    // ----------------------------------------- AniList & MyAnimeList sync

    fun connectAniListToken(token: String, clientId: String = "") {
        viewModelScope.launch {
            _busy.value = "verifying AniList..."
            try {
                val res = com.kurizu.kizuna.data.TrackerManager.verifyAniListToken(token)
                res.onSuccess { username ->
                    val cleanTok = token.trim().removePrefix("Bearer ").trim()
                    updateSettings {
                        it.copy(
                            trackAniList = true,
                            aniListToken = cleanTok,
                            aniListUsername = username,
                            aniListClientId = clientId.trim().ifBlank { it.aniListClientId }
                        )
                    }
                    _message.emit("Connected AniList as @$username ♡")
                }.onFailure { err ->
                    _message.emit(friendlyError(err))
                }
            } finally {
                _busy.value = null
            }
        }
    }

    fun disconnectAniList() {
        updateSettings {
            it.copy(trackAniList = false, aniListToken = "", aniListUsername = "")
        }
        _message.tryEmit("Disconnected AniList.")
    }

    fun connectMalToken(token: String, clientId: String = "") {
        viewModelScope.launch {
            _busy.value = "verifying MyAnimeList..."
            try {
                val res = com.kurizu.kizuna.data.TrackerManager.verifyMalToken(token)
                res.onSuccess { username ->
                    val cleanTok = token.trim().removePrefix("Bearer ").trim()
                    updateSettings {
                        it.copy(
                            trackMal = true,
                            malToken = cleanTok,
                            malUsername = username,
                            malClientId = clientId.trim().ifBlank { it.malClientId }
                        )
                    }
                    _message.emit("Connected MyAnimeList as @$username ♡")
                }.onFailure { err ->
                    _message.emit(friendlyError(err))
                }
            } finally {
                _busy.value = null
            }
        }
    }

    fun disconnectMal() {
        updateSettings {
            it.copy(trackMal = false, malToken = "", malUsername = "")
        }
        _message.tryEmit("Disconnected MyAnimeList.")
    }

    fun handleTrackerAuthUri(uri: Uri) {
        val path = uri.path.orEmpty().lowercase()
        if (path.contains("anilist")) {
            val fragment = uri.fragment.orEmpty()
            val token = fragment.split('&')
                .mapNotNull { part ->
                    val kv = part.split('=', limit = 2)
                    if (kv.size == 2 && kv[0] == "access_token") kv[1] else null
                }
                .firstOrNull()
                ?: uri.getQueryParameter("access_token")
            if (!token.isNullOrBlank()) {
                connectAniListToken(token)
            } else {
                _message.tryEmit("AniList sign-in did not return a token.")
            }
        } else if (path.contains("mal")) {
            val code = uri.getQueryParameter("code")
            val verifier = com.kurizu.kizuna.data.TrackerManager.pendingMalCodeVerifier
            val clientId = state.value.settings.malClientId
            if (!code.isNullOrBlank() && !verifier.isNullOrBlank() && clientId.isNotBlank()) {
                viewModelScope.launch {
                    _busy.value = "finishing MAL sign-in..."
                    val exchanged = com.kurizu.kizuna.data.TrackerManager.exchangeMalCode(clientId, code, verifier)
                    _busy.value = null
                    exchanged.onSuccess { tok -> connectMalToken(tok, clientId) }
                        .onFailure { _message.emit(friendlyError(it)) }
                }
            } else {
                _message.tryEmit("Could not finish MAL sign-in — try pasting your access token.")
            }
        }
    }

    suspend fun searchTracker(
        service: String,
        query: String,
        isNovel: Boolean
    ): Result<List<com.kurizu.kizuna.data.TrackerSearchResult>> {
        val s = state.value.settings
        return if (service == com.kurizu.kizuna.data.TrackerManager.SERVICE_MAL) {
            com.kurizu.kizuna.data.TrackerManager.searchMal(query, s.malToken, s.malClientId)
        } else {
            com.kurizu.kizuna.data.TrackerManager.searchAniList(query, isNovel, s.aniListToken)
        }
    }

    fun bindTracker(mangaId: String, item: com.kurizu.kizuna.data.TrackerSearchResult) {
        viewModelScope.launch {
            repo.updateMangaById(mangaId) { m ->
                if (item.service == com.kurizu.kizuna.data.TrackerManager.SERVICE_MAL) {
                    m.copy(malId = item.remoteId, malTitle = item.title)
                } else {
                    m.copy(aniListId = item.remoteId, aniListTitle = item.title)
                }
            }
            _message.emit("Linked to ${item.title} ♡")
            syncMangaTrackers(mangaId, silent = false)
        }
    }

    fun unbindTracker(mangaId: String, service: String) {
        viewModelScope.launch {
            repo.updateMangaById(mangaId) { m ->
                if (service == com.kurizu.kizuna.data.TrackerManager.SERVICE_MAL) {
                    m.copy(malId = 0, malTitle = "", malProgress = 0)
                } else {
                    m.copy(aniListId = 0, aniListTitle = "", aniListProgress = 0)
                }
            }
            _message.emit("Unlinked tracker.")
        }
    }

    fun syncMangaTrackers(mangaId: String, silent: Boolean = false) {
        viewModelScope.launch {
            val manga = state.value.library.firstOrNull { it.id == mangaId } ?: return@launch
            val s = state.value.settings
            val highestRead = manga.chapters
                .filter { it.read }
                .mapNotNull { ch ->
                    ch.number.toDoubleOrNull()
                        ?: com.kurizu.kizuna.data.extractChapterNumber(ch.title)?.toDoubleOrNull()
                }
                .maxOrNull()?.toInt()
                ?: manga.readCount

            val synced = mutableListOf<String>()
            val errors = mutableListOf<String>()

            if (manga.aniListId > 0 && s.aniListToken.isNotBlank()) {
                val res = com.kurizu.kizuna.data.TrackerManager.syncAniListProgress(
                    token = s.aniListToken,
                    mediaId = manga.aniListId,
                    chapterNum = highestRead,
                    kizunaStatus = manga.status
                )
                res.onSuccess {
                    repo.updateMangaById(mangaId) { it.copy(aniListProgress = highestRead) }
                    synced += "AniList (Ch $highestRead)"
                }.onFailure { errors += "AniList: ${it.message}" }
            }

            if (manga.malId > 0 && s.malToken.isNotBlank()) {
                val res = com.kurizu.kizuna.data.TrackerManager.syncMalProgress(
                    token = s.malToken,
                    mangaId = manga.malId,
                    chapterNum = highestRead,
                    kizunaStatus = manga.status
                )
                res.onSuccess {
                    repo.updateMangaById(mangaId) { it.copy(malProgress = highestRead) }
                    synced += "MAL (Ch $highestRead)"
                }.onFailure { errors += "MAL: ${it.message}" }
            }

            if (!silent) {
                when {
                    synced.isNotEmpty() -> _message.emit("Synced ${synced.joinToString(" · ")} ♡")
                    errors.isNotEmpty() -> _message.emit(errors.first())
                    else -> _message.emit("Connect AniList or MAL in Settings -> Tracking first.")
                }
            }
        }
    }

    // ------------------------------------------------------------- app updates

    fun checkForAppUpdate(silent: Boolean = false) {
        if (_checkingAppUpdate.value) return
        val app = getApplication<Application>()
        val sp = app.getSharedPreferences("kizuna_updater", android.content.Context.MODE_PRIVATE)
        if (silent) {
            val lastCheck = sp.getLong("last_check_at", 0L)
            if (System.currentTimeMillis() - lastCheck < 6L * 60 * 60 * 1000) return
        }
        viewModelScope.launch {
            _checkingAppUpdate.value = true
            try {
                val info = withContext(Dispatchers.IO) {
                    com.kurizu.kizuna.data.AppUpdater.checkLatestRelease(BuildConfig.VERSION_NAME)
                }
                sp.edit().putLong("last_check_at", System.currentTimeMillis()).apply()
                if (info != null) {
                    _appUpdateStatus.value = "new update available: v${info.version} ♡"
                    val skipped = sp.getString("skipped_version", null)
                    if (!silent || skipped != info.version) {
                        _appUpdate.value = info
                        com.kurizu.kizuna.data.AppUpdater.postMascotUpdateNotification(app, info)
                    }
                } else {
                    val clean = com.kurizu.kizuna.data.AppUpdater.normalizeVersion(BuildConfig.VERSION_NAME)
                    _appUpdateStatus.value = "✓ already on the latest version (v$clean) ♡"
                    if (!silent) {
                        _message.emit("You're already on the latest version (v$clean) ♡")
                    }
                }
            } catch (t: Throwable) {
                if (!silent) _message.emit(friendlyError(t))
            } finally {
                _checkingAppUpdate.value = false
            }
        }
    }

    fun dismissAppUpdate(skipVersion: Boolean = false) {
        val current = _appUpdate.value
        if (skipVersion && current != null) {
            getApplication<Application>()
                .getSharedPreferences("kizuna_updater", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("skipped_version", current.version)
                .apply()
        }
        _appUpdate.value = null
    }

    fun downloadAndInstallAppUpdate() {
        val info = _appUpdate.value ?: return
        if (_appUpdateProgress.value != null) return
        val app = getApplication<Application>()
        if (info.apkUrl.isBlank()) {
            runCatching {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(info.htmlUrl)).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                app.startActivity(intent)
            }
            _appUpdate.value = null
            return
        }
        viewModelScope.launch {
            _appUpdateProgress.value = 0f
            try {
                val apkFile = withContext(Dispatchers.IO) {
                    com.kurizu.kizuna.data.AppUpdater.downloadApk(app, info.apkUrl) { pct ->
                        _appUpdateProgress.value = pct
                    }
                }
                _appUpdateProgress.value = null
                _appUpdate.value = null
                com.kurizu.kizuna.data.AppUpdater.launchInstaller(app, apkFile)
            } catch (t: Throwable) {
                _appUpdateProgress.value = null
                _message.emit(friendlyError(t))
            }
        }
    }

    suspend fun connectGeminiApiKey(
        apiKey: String,
        model: String = state.value.settings.geminiModel
    ): Result<Triple<String, List<Pair<String, String>>, String?>> =
        withContext(Dispatchers.IO) {
            runCatching {
                com.kurizu.kizuna.data.GeminiCoWriter.connectAndVerify(apiKey, model)
            }
        }

    suspend fun fetchGeminiModels(apiKey: String = state.value.settings.geminiApiKey): Result<List<Pair<String, String>>> =
        withContext(Dispatchers.IO) {
            runCatching {
                com.kurizu.kizuna.data.GeminiCoWriter.fetchAvailableModels(apiKey).take(8)
            }
        }

    suspend fun runGeminiCoWriter(
        action: com.kurizu.kizuna.data.CoWriterAction,
        stylePreset: String,
        novelTitle: String,
        novelSynopsis: String,
        chapterTitle: String,
        chapterText: String,
        selectedText: String,
        storyNotes: List<com.kurizu.kizuna.data.StoryNote>,
        includeNotes: Boolean,
        customInstruction: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val s = state.value.settings
        runCatching {
            com.kurizu.kizuna.data.GeminiCoWriter.generate(
                apiKey = s.geminiApiKey,
                model = s.geminiModel,
                action = action,
                stylePreset = stylePreset,
                novelTitle = novelTitle,
                novelSynopsis = novelSynopsis,
                chapterTitle = chapterTitle,
                chapterText = chapterText,
                selectedText = selectedText,
                storyNotes = storyNotes,
                includeNotes = includeNotes,
                customInstruction = customInstruction
            )
        }
    }

    fun friendlyError(t: Throwable): String {
        val msg = t.message.orEmpty()
        return when {
            t is eu.kanade.tachiyomi.network.interceptor.CloudflareBlockedException ->
                t.message ?: "Cloudflare check required. Tap WebView to verify, then retry."
            t is eu.kanade.tachiyomi.network.HttpException && (t.code == 403 || t.code == 503) ->
                "Blocked by site protection (HTTP ${t.code}). Tap WebView to verify, then retry."
            t is eu.kanade.tachiyomi.network.HttpException && t.code == 429 ->
                "Rate-limited by this source (HTTP 429). Wait a few seconds and retry."
            msg.contains("browser check", ignoreCase = true) ->
                "MangaDex is checking this network for bots. Try again in a few minutes."
            t is UnknownHostException || msg.contains("Unable to resolve host", ignoreCase = true) ->
                "No internet? Check your connection and try again."
            msg.contains("timeout", ignoreCase = true) ->
                "The source took too long to answer. Try again?"
            msg.isBlank() -> "Something glitched. Try again?"
            else -> msg
        }
    }

    private val similarOnlineCache = java.util.concurrent.ConcurrentHashMap<String, List<com.kurizu.kizuna.data.RemoteRecommendation>>()

    /**
     * Fetches multi-genre recommendations online using the current manga/novel's own source:
     * - `ext:<id>` -> combines multi-checkbox genre `AND` filters + cross-genre query intersection
     *   on THAT installed Mihon extension, then re-ranks candidates by multi-genre + theme + author match.
     * - `novel:<id>` / `epub` / `studio` -> gathers across multiple prioritized genres and ranks
     *   novels that overlap multiple genres & themes highest.
     * - `mangadex` / `local` / `demo` -> multi-tag AND/OR fetch + full multi-genre re-ranking.
     */
    suspend fun fetchSimilarOnline(
        manga: Manga,
        forceRefresh: Boolean = false
    ): List<com.kurizu.kizuna.data.RemoteRecommendation> = withContext(Dispatchers.IO) {
        val prioritized = com.kurizu.kizuna.data.RecommendationEngine.prioritizedGenres(manga)
        val cacheKey = "${manga.id}|${manga.source}|v2|${prioritized.take(4).joinToString(",")}|${state.value.settings.showNsfw}"
        if (!forceRefresh) {
            similarOnlineCache[cacheKey]?.let { cached ->
                val shelfTitles = state.value.library.map { com.kurizu.kizuna.data.RecommendationEngine.normalizeTitleKey(it.title) }.toSet()
                val shelfRemoteIds = state.value.library.mapNotNull { it.remoteId }.toSet()
                return@withContext cached.filter { rec ->
                    rec.item.id !in shelfRemoteIds &&
                        com.kurizu.kizuna.data.RecommendationEngine.normalizeTitleKey(rec.item.title) !in shelfTitles
                }
            }
        }

        val shelfTitleKeys = state.value.library
            .map { com.kurizu.kizuna.data.RecommendationEngine.normalizeTitleKey(it.title) }
            .toMutableSet()
        shelfTitleKeys += com.kurizu.kizuna.data.RecommendationEngine.normalizeTitleKey(manga.title)
        val shelfRemoteIds = state.value.library.mapNotNull { it.remoteId }.toMutableSet()
        manga.remoteId?.let { shelfRemoteIds += it }

        val isNovel = com.kurizu.kizuna.data.RecommendationEngine.isNovel(manga)
        val candidates = mutableListOf<com.kurizu.kizuna.data.RemoteCandidate>()

        when {
            manga.source.startsWith("ext:") -> {
                val sid = manga.source.removePrefix("ext:").toLongOrNull()
                val source = sid?.let { extensionManager.sourceById(it) }
                if (source != null) {
                    val baseUrl = (source as? eu.kanade.tachiyomi.source.online.HttpSource)?.baseUrl.orEmpty()
                    val queryGenres = prioritized.ifEmpty { listOf("Action", "Fantasy") }.take(4)

                    // 1. True multi-genre AND filter (select 2–3 genres simultaneously on extensions with checkboxes)
                    if (queryGenres.size >= 2) {
                        val (multiFilters3, matched3) = buildExtensionMultiTagFilters(source, "popular", queryGenres.take(3))
                        if (matched3.size >= 2) {
                            val page = runCatching {
                                kotlinx.coroutines.withTimeout(10_000L) {
                                    source.getSearchManga(1, "", multiFilters3)
                                }
                            }.getOrNull()
                            if (page != null && page.mangas.isNotEmpty()) {
                                cacheExtensionManga(source, page.mangas)
                                val hitSet = matched3.toSet()
                                page.mangas.map { it.toRemoteManga(baseUrl) }.forEach { item ->
                                    candidates += com.kurizu.kizuna.data.RemoteCandidate(item, manga.source, source.name, hitSet)
                                }
                            }
                        }
                        if (candidates.size < 8 && queryGenres.size >= 2) {
                            val (multiFilters2, matched2) = buildExtensionMultiTagFilters(source, "popular", queryGenres.take(2))
                            if (matched2.size >= 2) {
                                val page = runCatching {
                                    kotlinx.coroutines.withTimeout(10_000L) {
                                        source.getSearchManga(1, "", multiFilters2)
                                    }
                                }.getOrNull()
                                if (page != null && page.mangas.isNotEmpty()) {
                                    cacheExtensionManga(source, page.mangas)
                                    val hitSet = matched2.toSet()
                                    page.mangas.map { it.toRemoteManga(baseUrl) }.forEach { item ->
                                        candidates += com.kurizu.kizuna.data.RemoteCandidate(item, manga.source, source.name, hitSet)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Query top 3 prioritized genres individually (never stop after genre #1!)
                    //    so titles appearing across multiple genres accumulate multi-genre overlap scores.
                    if (candidates.size < 14) {
                        for (genre in queryGenres.take(3)) {
                            val (filters, matchedTag) = buildExtensionFilters(source, sort = "popular", tag = genre)
                            val searchQuery = if (matchedTag) "" else genre
                            val page = runCatching {
                                kotlinx.coroutines.withTimeout(8_000L) {
                                    source.getSearchManga(1, searchQuery, filters)
                                }
                            }.getOrNull()
                            if (page != null && page.mangas.isNotEmpty()) {
                                cacheExtensionManga(source, page.mangas)
                                page.mangas.map { it.toRemoteManga(baseUrl) }.forEach { item ->
                                    candidates += com.kurizu.kizuna.data.RemoteCandidate(item, manga.source, source.name, setOf(genre))
                                }
                            }
                        }
                    }

                    // 3. Also check same author on the same extension
                    val authorQuery = manga.author.trim()
                    if (authorQuery.length >= 2 && !authorQuery.equals("unknown", ignoreCase = true)) {
                        val defaultFilters = runCatching { source.getFilterList() }.getOrElse { FilterList() }
                        val byAuthor = runCatching {
                            kotlinx.coroutines.withTimeout(7_000L) {
                                source.getSearchManga(1, authorQuery, defaultFilters)
                            }
                        }.getOrNull()
                        if (byAuthor != null && byAuthor.mangas.isNotEmpty()) {
                            cacheExtensionManga(source, byAuthor.mangas)
                            byAuthor.mangas.map { it.toRemoteManga(baseUrl) }.forEach { item ->
                                candidates += com.kurizu.kizuna.data.RemoteCandidate(
                                    item = item,
                                    sourceId = manga.source,
                                    sourceName = source.name,
                                    fromAuthorQuery = true
                                )
                            }
                        }
                    }

                    // 4. Last-resort popular fallback on the SAME extension if still very few candidates
                    if (candidates.size < 4) {
                        val pop = runCatching {
                            kotlinx.coroutines.withTimeout(8_000L) {
                                source.getPopularManga(1)
                            }
                        }.getOrNull()
                        if (pop != null && pop.mangas.isNotEmpty()) {
                            cacheExtensionManga(source, pop.mangas)
                            pop.mangas.map { it.toRemoteManga(baseUrl) }.forEach { item ->
                                candidates += com.kurizu.kizuna.data.RemoteCandidate(
                                    item = item,
                                    sourceId = manga.source,
                                    sourceName = source.name,
                                    queryMatchedGenres = setOf(queryGenres.firstOrNull() ?: "popular")
                                )
                            }
                        }
                    }
                }
            }
            isNovel -> {
                val ownSource = if (manga.source.startsWith("novel:")) {
                    NovelSourceRegistry.byId(manga.source)
                } else null
                val preferredSources = if (ownSource != null) {
                    listOf(ownSource)
                } else {
                    listOf("novel:novelbin", "novel:readnovelfull", "novel:freewebnovel", "novel:wuxiabox")
                        .mapNotNull { NovelSourceRegistry.byId(it) }
                }
                // Gather across top 3 prioritized genres so novels appearing in multiple genres rank highest
                val queryGenres = prioritized.ifEmpty { listOf("Fantasy", "Action") }.take(3)
                for (genre in queryGenres) {
                    for (src in preferredSources) {
                        val items = runCatching {
                            kotlinx.coroutines.withTimeout(8_000L) {
                                val byTag = src.browse("popular", "", genre, 1).first
                                if (byTag.isNotEmpty()) byTag else src.browse("popular", genre, null, 1).first
                            }
                        }.getOrDefault(emptyList())
                        items.forEach { item ->
                            candidates += com.kurizu.kizuna.data.RemoteCandidate(item, src.id, src.name, setOf(genre))
                        }
                        if (items.size >= 6) break
                    }
                }
            }
            else -> {
                val queryGenres = prioritized.ifEmpty { listOf("Action", "Fantasy") }.take(4)
                val mdItems = runCatching {
                    kotlinx.coroutines.withTimeout(10_000L) {
                        api.browseByTags(queryGenres, includeNsfw = state.value.settings.showNsfw, limit = 32)
                    }
                }.getOrDefault(emptyList())
                mdItems.forEach { item ->
                    candidates += com.kurizu.kizuna.data.RemoteCandidate(item, "mangadex", "MangaDex")
                }
            }
        }

        val finalList = com.kurizu.kizuna.data.RecommendationEngine.rankRemoteCandidates(
            target = manga,
            candidates = candidates,
            excludeRemoteIds = shelfRemoteIds,
            excludeTitleKeys = shelfTitleKeys,
            limit = 12
        )
        if (finalList.isNotEmpty()) {
            similarOnlineCache[cacheKey] = finalList
        }
        finalList
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", mb / 1024.0)
    }
}
