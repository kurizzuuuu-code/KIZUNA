package com.kurizu.kizuna.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipFile

class KizunaRepository(private val context: Context) {

    private val gson = GsonBuilder().disableHtmlEscaping().create()
    private val stateFile = File(context.filesDir, "kizuna/library.json")
    private val mutex = Mutex()
    private val persistMutex = Mutex()
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var persistJob: Job? = null
    @Volatile
    private var hasPendingPersist: Boolean = false
    private val _state = MutableStateFlow(PersistedState())
    val state: StateFlow<PersistedState> = _state.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val bootstrapJob: Job

    private val settingsTemplate: JsonObject by lazy {
        gson.toJsonTree(Settings()).asJsonObject
    }

    init {
        // Never block the Main Thread on cold start: load & migrate library.json on Dispatchers.IO.
        bootstrapJob = persistScope.launch {
            runCatching { bootstrap() }
            _loaded.value = true
        }
    }

    suspend fun awaitLoaded() {
        bootstrapJob.join()
    }

    private fun bootstrap() {
        val loadedState = runCatching { loadState() }.getOrNull()
        var next = loadedState ?: PersistedState()
        var changed = false
        if (next.version < 2) {
            if (next.categories.isEmpty() && next.library.isNotEmpty()) {
                next = next.copy(categories = defaultCategories())
            }
            next = next.copy(version = 2)
            changed = true
        }
        if (next.version < 3) {
            var cats = next.categories.toMutableList()
            val existingMangaCat = cats.firstOrNull { it.name.equals("Manga", ignoreCase = true) }
            val existingNovelCat = cats.firstOrNull {
                it.name.equals("Novels", ignoreCase = true) || it.name.equals("Novel", ignoreCase = true)
            }
            val mangaCatId = existingMangaCat?.id ?: CAT_MANGA_ID
            val novelCatId = existingNovelCat?.id ?: CAT_NOVELS_ID
            val prepended = mutableListOf<Category>()
            if (existingMangaCat == null) prepended += Category(id = CAT_MANGA_ID, name = "Manga", order = 0)
            if (existingNovelCat == null) prepended += Category(id = CAT_NOVELS_ID, name = "Novels", order = 1)
            if (prepended.isNotEmpty()) {
                cats = (prepended + cats).mapIndexed { index, cat -> cat.copy(order = index) }.toMutableList()
            }
            val taggedLibrary = next.library.map { manga ->
                val targetCat = if (manga.isNovel) novelCatId else mangaCatId
                if (targetCat in manga.categoryIds) manga
                else manga.copy(categoryIds = (manga.categoryIds + targetCat).distinct())
            }
            next = next.copy(
                categories = cats,
                library = taggedLibrary,
                version = 3
            )
            changed = true
        }
        if (!next.seeded) {
            next = next.copy(seeded = true)
            changed = true
        }
        val demoIds = next.library
            .filter { it.source == "demo" || it.id in DEMO_MANGA_IDS }
            .map { it.id }
            .toSet()
        if (demoIds.isNotEmpty()) {
            next = next.copy(
                library = next.library.filterNot { it.id in demoIds },
                history = next.history.filterNot { it.mangaId in demoIds }
            )
            changed = true
        }
        val migratedSettings = migrateSettings(next.settings)
        if (migratedSettings != next.settings) {
            next = next.copy(settings = migratedSettings)
            changed = true
        }
        var dedupedAny = false
        val dedupedLibrary = next.library.map { manga ->
            val isOnline = manga.source == "mangadex" || manga.source.startsWith("ext:") || manga.source.startsWith("novel:")
            if (!isOnline || manga.chapters.size <= 1) {
                manga
            } else {
                val cleaned = deduplicateChapters(manga.chapters)
                if (cleaned.size != manga.chapters.size) {
                    dedupedAny = true
                    manga.copy(chapters = cleaned)
                } else {
                    manga
                }
            }
        }
        if (dedupedAny) {
            next = next.copy(library = dedupedLibrary)
            changed = true
        }
        var blankRemoteFixed = false
        val cleanedRemotes = next.library.map { manga ->
            if (manga.remoteId != null && manga.remoteId.isBlank()) {
                blankRemoteFixed = true
                manga.copy(remoteId = null)
            } else {
                manga
            }
        }
        if (blankRemoteFixed) {
            next = next.copy(library = cleanedRemotes)
            changed = true
        }
        _state.value = next
        if (changed) persistNow(next)
    }

    private fun migrateSettings(settings: Settings): Settings {
        val migratedRepos = settings.repositoryUrls
            .map { ExtensionManager.canonicalRepoUrl(it) }
            .filter { it.isNotBlank() }
            .distinct()
        var next = if (migratedRepos == settings.repositoryUrls) settings else settings.copy(repositoryUrls = migratedRepos)
        if (!next.novelTranslateEngineMigrated) {
            next = next.copy(
                novelTranslateMode = if (next.novelTranslateMode == NovelTranslator.MODE_OFFLINE) {
                    NovelTranslator.MODE_ONLINE
                } else {
                    next.novelTranslateMode
                },
                novelTranslateEngineMigrated = true
            )
        }
        return next
    }

    /**
     * Single-pass streaming Gson loader: avoids reading multi-MB library.json into `org.json`
     * + re-serializing to a second huge string. Merges default values ONLY for the small flat
     * `settings` object (preserving boolean/numeric defaults on app updates) and sanitizes any
     * null Kotlin collections/strings on Manga & Chapter in linear time.
     */
    private fun loadState(): PersistedState? {
        if (!stateFile.exists()) return null
        val root = stateFile.bufferedReader(Charsets.UTF_8).use { reader ->
            JsonParser.parseReader(reader)
        }
        return parseStateElement(root)
    }

    internal fun parseStateElement(element: JsonElement?): PersistedState? {
        if (element == null || !element.isJsonObject) return null
        val root = element.asJsonObject
        val settingsObj = root.get("settings")?.takeIf { it.isJsonObject }?.asJsonObject
            ?: JsonObject().also { root.add("settings", it) }
        mergeGsonDefaults(settingsObj, settingsTemplate)
        val raw = gson.fromJson(root, PersistedState::class.java) ?: return null
        return sanitizeLoadedState(raw)
    }

    private fun mergeGsonDefaults(target: JsonObject, defaults: JsonObject) {
        for ((key, fallback) in defaults.entrySet()) {
            val existing = target.get(key)
            if (existing == null || existing.isJsonNull) {
                target.add(key, fallback.deepCopy())
            } else if (existing.isJsonObject && fallback.isJsonObject) {
                mergeGsonDefaults(existing.asJsonObject, fallback.asJsonObject)
            }
        }
    }

    @Suppress("USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
    private fun sanitizeLoadedState(raw: PersistedState): PersistedState {
        val safeLibrary = (raw.library ?: emptyList()).map { m ->
            val safeChapters = (m.chapters ?: emptyList()).map { ch ->
                ch.copy(
                    id = ch.id ?: UUID.randomUUID().toString(),
                    title = ch.title ?: "Chapter",
                    number = ch.number ?: "",
                    pages = ch.pages ?: emptyList(),
                    scanlator = ch.scanlator ?: ""
                )
            }
            val safeNotes = (m.notes ?: emptyList()).map { n ->
                n.copy(
                    id = n.id ?: UUID.randomUUID().toString(),
                    title = n.title ?: "Note",
                    category = n.category ?: "Character",
                    body = n.body ?: ""
                )
            }
            m.copy(
                id = m.id ?: UUID.randomUUID().toString(),
                title = m.title ?: "Untitled",
                author = m.author ?: "",
                description = m.description ?: "",
                cover = m.cover ?: "",
                source = m.source ?: "local",
                status = m.status ?: "unknown",
                publicationStatus = m.publicationStatus ?: "",
                tags = m.tags ?: emptyList(),
                chapters = safeChapters,
                categoryIds = m.categoryIds ?: emptyList(),
                chapterOrder = m.chapterOrder ?: "asc",
                notes = safeNotes,
                wordGoal = if (m.wordGoal <= 0) 10_000 else m.wordGoal,
                chapterWordGoal = if (m.chapterWordGoal <= 0) 1_500 else m.chapterWordGoal,
                translationGlossary = m.translationGlossary ?: emptyMap(),
                aniListTitle = m.aniListTitle ?: "",
                malTitle = m.malTitle ?: ""
            )
        }
        val safeCategories = (raw.categories ?: emptyList()).map { c ->
            c.copy(
                id = c.id ?: UUID.randomUUID().toString(),
                name = c.name ?: "Category"
            )
        }
        val safeBookmarks = (raw.bookmarks ?: emptyList()).map { b ->
            b.copy(
                id = b.id ?: UUID.randomUUID().toString(),
                mangaId = b.mangaId ?: "",
                chapterId = b.chapterId ?: "",
                mangaTitle = b.mangaTitle ?: "",
                chapterTitle = b.chapterTitle ?: "",
                snippet = b.snippet ?: ""
            )
        }
        val safeHistory = (raw.history ?: emptyList()).filter { h ->
            (h.mangaId as String?) != null && (h.chapterId as String?) != null
        }
        val s = raw.settings ?: Settings()
        val safeSettings = s.copy(
            repositoryUrls = s.repositoryUrls ?: Settings().repositoryUrls,
            pinnedSourceIds = s.pinnedSourceIds ?: emptyList(),
            aniListToken = s.aniListToken ?: "",
            aniListUsername = s.aniListUsername ?: "",
            aniListClientId = s.aniListClientId ?: "",
            malToken = s.malToken ?: "",
            malUsername = s.malUsername ?: "",
            malClientId = s.malClientId ?: ""
        )
        return raw.copy(
            library = safeLibrary,
            history = safeHistory,
            bookmarks = safeBookmarks,
            settings = safeSettings,
            categories = safeCategories,
            dailyReadingSeconds = raw.dailyReadingSeconds ?: emptyMap()
        )
    }

    private fun defaultCategories(): List<Category> = listOf(
        Category(id = CAT_MANGA_ID, name = "Manga", order = 0),
        Category(id = CAT_NOVELS_ID, name = "Novels", order = 1),
        Category(id = "cat-reading", name = "Reading", order = 2),
        Category(id = "cat-favorites", name = "Favorites", order = 3)
    )

    private fun persistNow(value: PersistedState) {
        runCatching {
            stateFile.parentFile?.mkdirs()
            val json = gson.toJson(value)
            val tmp = File(stateFile.parentFile, "library.json.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(stateFile)) {
                stateFile.writeText(json)
                tmp.delete()
            }
        }
    }

    private suspend fun persist(value: PersistedState) = withContext(Dispatchers.IO) {
        persistMutex.withLock {
            hasPendingPersist = false
            persistNow(value)
        }
    }

    private fun schedulePersist() {
        hasPendingPersist = true
        persistJob?.cancel()
        persistJob = persistScope.launch {
            delay(350)
            flushPersist()
        }
    }

    suspend fun flushPersist() = withContext(Dispatchers.IO) {
        if (!hasPendingPersist) return@withContext
        persistMutex.withLock {
            if (!hasPendingPersist) return@withLock
            hasPendingPersist = false
            persistNow(_state.value)
        }
    }

    fun flushPersistAsync() {
        if (!hasPendingPersist) return
        persistJob?.cancel()
        persistScope.launch { flushPersist() }
    }

    private suspend fun update(block: (PersistedState) -> PersistedState) {
        awaitLoaded()
        mutex.withLock {
            val next = block(_state.value)
            if (next === _state.value) return
            _state.value = next
        }
        schedulePersist()
    }

    // ---------------------------------------------------------------- imports

    suspend fun importCbz(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val name = queryDisplayName(uri) ?: "imported_manga.cbz"
        val low = name.lowercase(Locale.US)
        if (low.endsWith(".epub")) {
            return@withContext importEpub(uri)
        }
        if (low.endsWith(".pdf")) {
            return@withContext importPdf(uri)
        }
        val title = cleanTitle(name)
        val manga = importCbzInternal(uri, title)?.let { attachDefaultImportCategory(it) }
        if (manga == null) {
            ImportResult(failed = 1, message = "That file didn't contain any readable images.")
        } else if (addManga(manga)) {
            ImportResult(added = listOf(manga))
        } else {
            File(context.filesDir, "library/${manga.id}").deleteRecursively()
            ImportResult(failed = 1, message = "That title is already in your library.")
        }
    }

    suspend fun importEpub(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val name = queryDisplayName(uri) ?: "imported_novel.epub"
        val title = cleanTitle(name)
        val novel = EpubImporter.importEpub(context, uri, title)?.let { attachDefaultImportCategory(it) }
        if (novel == null) {
            ImportResult(failed = 1, message = "That EPUB didn't contain any readable chapters.")
        } else if (addManga(novel)) {
            ImportResult(added = listOf(novel))
        } else {
            File(context.filesDir, "library/${novel.id}").deleteRecursively()
            ImportResult(failed = 1, message = "That light novel is already on your shelf.")
        }
    }

    suspend fun importPdf(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val name = queryDisplayName(uri) ?: "imported_book.pdf"
        val title = cleanTitle(name)
        val book = PdfImporter.importPdf(context, uri, title)?.let { attachDefaultImportCategory(it) }
        if (book == null) {
            ImportResult(failed = 1, message = "That PDF couldn't be imported.")
        } else if (addManga(book)) {
            ImportResult(added = listOf(book))
        } else {
            File(context.filesDir, "library/${book.id}").deleteRecursively()
            ImportResult(failed = 1, message = "That title is already on your shelf.")
        }
    }

    suspend fun importTree(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val root = DocumentFile.fromTreeUri(context, uri)
            ?: return@withContext ImportResult(failed = 1, message = "I couldn't open that folder.")
        val cbzFiles = mutableListOf<DocumentFile>()
        val epubFiles = mutableListOf<DocumentFile>()
        val imageFolders = mutableListOf<Pair<String, List<DocumentFile>>>()

        fun walk(dir: DocumentFile, depth: Int) {
            if (depth > 5) return
            val images = mutableListOf<DocumentFile>()
            dir.listFiles().forEach { child ->
                val name = child.name ?: return@forEach
                if (name.startsWith(".")) return@forEach
                when {
                    child.isDirectory -> walk(child, depth + 1)
                    name.lowercase(Locale.US).endsWith(".epub") -> epubFiles += child
                    name.lowercase(Locale.US).endsWith(".cbz") ||
                        name.lowercase(Locale.US).endsWith(".zip") -> cbzFiles += child
                    isImage(name) -> images += child
                }
            }
            if (images.isNotEmpty()) {
                imageFolders += (dir.name?.let { cleanTitle(it) } ?: "Imported manga") to images
            }
        }
        walk(root, 0)

        val added = mutableListOf<Manga>()
        var failed = 0
        epubFiles.take(30).forEach { file ->
            val novel = EpubImporter.importEpub(context, file.uri, cleanTitle(file.name ?: "Imported novel"))
            if (novel != null) {
                if (addManga(novel)) added += novel
                else File(context.filesDir, "library/${novel.id}").deleteRecursively()
            } else {
                failed++
            }
        }
        cbzFiles.take(30).forEach { file ->
            val manga = importCbzInternal(file.uri, cleanTitle(file.name ?: "Imported manga"))
            if (manga != null) {
                if (addManga(manga)) added += manga
                else File(context.filesDir, "library/${manga.id}").deleteRecursively()
            } else {
                failed++
            }
        }
        imageFolders.take(30).forEach { (name, files) ->
            val manga = importImageFolder(name, files)
            if (manga != null) {
                if (addManga(manga)) added += manga
                else File(context.filesDir, "library/${manga.id}").deleteRecursively()
            } else {
                failed++
            }
        }

        if (added.isEmpty() && failed == 0) {
            ImportResult(failed = 1, message = "No CBZ files or image folders found in there.")
        } else {
            ImportResult(added = added, failed = failed)
        }
    }

    private fun importCbzInternal(uri: Uri, title: String): Manga? {
        val temp = File(context.cacheDir, "kizuna_import_${System.currentTimeMillis()}.zip")
        var pageDir: File? = null
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source -> temp.outputStream().use { target -> source.copyTo(target) } }

            val mangaId = UUID.randomUUID().toString()
            val chapterId = UUID.randomUUID().toString()
            val dir = File(context.filesDir, "library/$mangaId/$chapterId").apply { mkdirs() }
            pageDir = dir
            val pages = mutableListOf<String>()

            ZipFile(temp).use { zip ->
                val entries = java.util.Collections.list(zip.entries())
                    .filter { !it.isDirectory }
                    .filter { !it.name.startsWith("__MACOSX") && !it.name.substringAfterLast('/').startsWith(".") }
                    .filter { isImage(it.name) }
                    .sortedBy { naturalKey(it.name) }
                    .take(600)

                entries.forEachIndexed { index, entry ->
                    val ext = extensionOf(entry.name) ?: "jpg"
                    val dest = File(dir, "page_%04d.%s".format(Locale.US, index + 1, ext))
                    runCatching {
                        zip.getInputStream(entry).use { source -> dest.outputStream().use { source.copyTo(it) } }
                    }.onSuccess {
                        if (dest.length() > 0) pages += dest.absolutePath
                    }
                }
            }

            if (pages.isEmpty()) {
                dir.deleteRecursively()
                return null
            }
            val now = System.currentTimeMillis()
            Manga(
                id = mangaId,
                title = title,
                source = "local",
                status = "reading",
                cover = pages.first(),
                chapters = listOf(
                    Chapter(
                        id = chapterId,
                        title = "Chapter 1",
                        number = "1",
                        pages = pages,
                        addedAt = now
                    )
                ),
                addedAt = now,
                latestAt = now
            )
        } catch (_: Exception) {
            pageDir?.deleteRecursively()
            null
        } finally {
            temp.delete()
        }
    }

    private fun importImageFolder(name: String, files: List<DocumentFile>): Manga? {
        val sorted = files.sortedBy { naturalKey(it.name ?: "") }.take(600)
        if (sorted.isEmpty()) return null
        val mangaId = UUID.randomUUID().toString()
        val chapterId = UUID.randomUUID().toString()
        val pageDir = File(context.filesDir, "library/$mangaId/$chapterId").apply { mkdirs() }
        val pages = mutableListOf<String>()
        sorted.forEachIndexed { index, file ->
            val ext = extensionOf(file.name ?: "") ?: "jpg"
            val dest = File(pageDir, "page_%04d.%s".format(Locale.US, index + 1, ext))
            if (copyToFile(file.uri, dest)) pages += dest.absolutePath
        }
        if (pages.isEmpty()) {
            pageDir.deleteRecursively()
            return null
        }
        val now = System.currentTimeMillis()
        return Manga(
            id = mangaId,
            title = name.ifBlank { "Imported manga" },
            source = "local",
            status = "reading",
            cover = pages.first(),
            chapters = listOf(
                Chapter(
                    id = chapterId,
                    title = "Chapter 1",
                    number = "1",
                    pages = pages,
                    addedAt = now
                )
            ),
            addedAt = now,
            latestAt = now
        )
    }

    private fun copyToFile(uri: Uri, dest: File): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } != null && dest.length() > 0
    }.getOrDefault(false)

    // ---------------------------------------------------------------- library

    suspend fun addManga(manga: Manga): Boolean {
        awaitLoaded()
        return mutex.withLock {
            val current = _state.value
            val normalizedIncoming = manga.copy(remoteId = manga.remoteId?.trim()?.takeIf { it.isNotBlank() })
            val incomingKey = normalizedIncoming.remoteId?.trimEnd('/')
            val exists = current.library.any { existing ->
                existing.id == normalizedIncoming.id ||
                    (incomingKey != null &&
                        existing.source == normalizedIncoming.source &&
                        existing.remoteId?.trim()?.trimEnd('/') == incomingKey)
            }
            if (exists) return@withLock false
            val next = current.copy(library = current.library + normalizedIncoming)
            _state.value = next
            persist(next)
            true
        }
    }

    suspend fun replaceManga(manga: Manga) = update { current ->
        current.copy(library = current.library.map { if (it.id == manga.id) manga else it })
    }

    suspend fun updateMangaById(mangaId: String, transform: (Manga) -> Manga) = update { current ->
        current.copy(library = current.library.map { if (it.id == mangaId) transform(it) else it })
    }

    /**
     * Atomically merges freshly scanned chapter lists into the LIVE library state inside the
     * repository lock so reading progress, downloads, categories, or status edits made during a
     * long update scan are never overwritten by a stale pre-scan snapshot.
     */
    suspend fun mergeScannedChapters(
        incomingByMangaId: Map<String, List<Chapter>>,
        markUpdated: Boolean = false
    ): Map<String, MergeChaptersResult> {
        if (incomingByMangaId.isEmpty() && !markUpdated) return emptyMap()
        val results = LinkedHashMap<String, MergeChaptersResult>()
        update { current ->
            var anyLibraryChange = false
            val nextLib = if (incomingByMangaId.isEmpty()) current.library else {
                current.library.map { liveManga ->
                    val incoming = incomingByMangaId[liveManga.id]
                    if (incoming.isNullOrEmpty()) {
                        liveManga
                    } else {
                        val merged = mergeRemoteChaptersDetailed(liveManga.chapters, incoming)
                        results[liveManga.id] = merged
                        if (merged.addedCount > 0 || merged.chapters.size != liveManga.chapters.size || merged.chapters != liveManga.chapters) {
                            anyLibraryChange = true
                            liveManga.copy(
                                chapters = merged.chapters,
                                latestAt = merged.chapters.maxOfOrNull { it.addedAt } ?: liveManga.latestAt
                            )
                        } else {
                            liveManga
                        }
                    }
                }
            }
            if (!anyLibraryChange && !markUpdated) current
            else current.copy(
                library = nextLib,
                lastLibraryUpdateAt = if (markUpdated) System.currentTimeMillis() else current.lastLibraryUpdateAt
            )
        }
        return results
    }

    /**
     * Applies a batch of updated manga/novels in a single state transition & single disk write.
     */
    suspend fun replaceMangas(updates: Map<String, Manga>, markUpdated: Boolean = false) {
        if (updates.isEmpty() && !markUpdated) return
        update { current ->
            val nextLib = if (updates.isEmpty()) current.library
            else current.library.map { updates[it.id] ?: it }
            current.copy(
                library = nextLib,
                lastLibraryUpdateAt = if (markUpdated) System.currentTimeMillis() else current.lastLibraryUpdateAt
            )
        }
    }

    suspend fun deleteManga(mangaId: String) {
        deleteMangas(setOf(mangaId))
    }

    suspend fun deleteMangas(mangaIds: Set<String>) {
        if (mangaIds.isEmpty()) return
        update { current ->
            current.copy(
                library = current.library.filterNot { it.id in mangaIds },
                history = current.history.filterNot { it.mangaId in mangaIds }
            )
        }
        withContext(Dispatchers.IO) {
            mangaIds.forEach { id ->
                File(context.filesDir, "library/$id").deleteRecursively()
            }
        }
    }

    suspend fun deleteAllImports(): Int {
        val current = _state.value
        val imports = current.library.filter { it.source == "local" || it.source == "epub" }
        if (imports.isEmpty()) return 0
        val ids = imports.map { it.id }.toSet()
        withContext(Dispatchers.IO) {
            imports.forEach { File(context.filesDir, "library/${it.id}").deleteRecursively() }
        }
        update { state ->
            state.copy(
                library = state.library.filterNot { it.id in ids },
                history = state.history.filterNot { it.mangaId in ids }
            )
        }
        return imports.size
    }

    suspend fun setStatus(mangaId: String, status: String) = update { current ->
        current.copy(library = current.library.map { if (it.id == mangaId) it.copy(status = status) else it })
    }

    suspend fun setChapterOrder(mangaId: String, order: String) = update { current ->
        current.copy(library = current.library.map { if (it.id == mangaId) it.copy(chapterOrder = order) else it })
    }

    // -------------------------------------------------------------- categories

    suspend fun addCategory(name: String): Category? {
        val trimmed = name.trim().take(60)
        if (trimmed.isBlank()) return null
        val existing = _state.value.categories.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) return existing
        val category = Category(
            id = when {
                trimmed.equals("Manga", ignoreCase = true) -> CAT_MANGA_ID
                trimmed.equals("Novels", ignoreCase = true) -> CAT_NOVELS_ID
                else -> "cat-${UUID.randomUUID().toString().take(8)}"
            },
            name = trimmed,
            order = _state.value.categories.size
        )
        update { it.copy(categories = it.categories + category) }
        return category
    }

    /**
     * Restores the built-in "Manga" or "Novels" category after the user deleted it,
     * and automatically assigns existing manga or novels to it.
     */
    suspend fun restoreBuiltInCategory(kind: String): Category {
        val isNovels = kind.equals("novels", ignoreCase = true) || kind.equals("novel", ignoreCase = true)
        val targetId = if (isNovels) CAT_NOVELS_ID else CAT_MANGA_ID
        val targetName = if (isNovels) "Novels" else "Manga"
        var result: Category? = null
        update { current ->
            val existing = current.categories.firstOrNull {
                it.id == targetId || it.name.equals(targetName, ignoreCase = true)
            }
            val cat = existing ?: Category(
                id = targetId,
                name = targetName,
                order = current.categories.size
            )
            result = cat
            val updatedCats = if (existing != null) current.categories else current.categories + cat
            val updatedLib = current.library.map { manga ->
                val matches = if (isNovels) manga.isNovel else !manga.isNovel
                if (matches && cat.id !in manga.categoryIds) {
                    manga.copy(categoryIds = manga.categoryIds + cat.id)
                } else {
                    manga
                }
            }
            current.copy(categories = updatedCats, library = updatedLib)
        }
        return result ?: Category(id = targetId, name = targetName, order = 0)
    }

    private fun attachDefaultImportCategory(manga: Manga): Manga {
        if (manga.categoryIds.isNotEmpty()) return manga
        val cats = _state.value.categories
        val match = if (manga.isNovel) {
            cats.firstOrNull {
                it.id == CAT_NOVELS_ID || it.name.equals("Novels", ignoreCase = true) || it.name.equals("Novel", ignoreCase = true)
            }
        } else {
            cats.firstOrNull {
                it.id == CAT_MANGA_ID || it.name.equals("Manga", ignoreCase = true)
            }
        }
        return if (match != null) manga.copy(categoryIds = listOf(match.id)) else manga
    }

    suspend fun moveCategory(categoryId: String, delta: Int) {
        if (delta == 0) return
        update { current ->
            val sorted = current.categories.sortedBy { it.order }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == categoryId }
            if (idx < 0) return@update current
            val targetIdx = (idx + delta).coerceIn(0, sorted.lastIndex)
            if (targetIdx == idx) return@update current
            val item = sorted.removeAt(idx)
            sorted.add(targetIdx, item)
            val reindexed = sorted.mapIndexed { i, cat -> cat.copy(order = i) }
            current.copy(categories = reindexed)
        }
    }

    suspend fun recordReadingSeconds(seconds: Long) {
        if (seconds <= 0L) return
        val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
        update { current ->
            val nextDaily = current.dailyReadingSeconds.toMutableMap()
            nextDaily[todayKey] = (nextDaily[todayKey] ?: 0L) + seconds
            // Prune entries older than 90 days so library.json stays lean
            if (nextDaily.size > 90) {
                val keepKeys = nextDaily.keys.sortedDescending().take(90).toSet()
                nextDaily.keys.retainAll(keepKeys)
            }
            val streak = computeCurrentStreakDays(nextDaily)
            current.copy(
                totalReadingSeconds = current.totalReadingSeconds + seconds,
                dailyReadingSeconds = nextDaily,
                longestStreakDays = maxOf(current.longestStreakDays, streak)
            )
        }
    }

    suspend fun renameCategory(categoryId: String, name: String) {
        val trimmed = name.trim().take(60)
        if (trimmed.isBlank()) return
        update { current ->
            current.copy(categories = current.categories.map {
                if (it.id == categoryId) it.copy(name = trimmed) else it
            })
        }
    }

    suspend fun deleteCategory(categoryId: String) {
        update { current ->
            current.copy(
                categories = current.categories.filterNot { it.id == categoryId },
                library = current.library.map {
                    if (categoryId in it.categoryIds) {
                        it.copy(categoryIds = it.categoryIds.filterNot { id -> id == categoryId })
                    } else {
                        it
                    }
                }
            )
        }
    }

    suspend fun setMangaCategory(mangaId: String, categoryId: String, selected: Boolean) = update { current ->
        current.copy(library = current.library.map { manga ->
            if (manga.id != mangaId) manga else {
                val ids = if (selected) {
                    (manga.categoryIds + categoryId).distinct()
                } else {
                    manga.categoryIds.filterNot { it == categoryId }
                }
                manga.copy(categoryIds = ids)
            }
        })
    }

    suspend fun setMangasCategories(
        mangaIds: Set<String>,
        addCategoryIds: Set<String>,
        removeCategoryIds: Set<String>
    ) = update { current ->
        if (mangaIds.isEmpty()) current else current.copy(
            library = current.library.map { manga ->
                if (manga.id !in mangaIds) manga else {
                    val updated = (manga.categoryIds.filterNot { it in removeCategoryIds } + addCategoryIds).distinct()
                    manga.copy(categoryIds = updated)
                }
            }
        )
    }

    // -------------------------------------------------------- backup & restore

    fun exportJson(): String = gson.toJson(_state.value)

    suspend fun importJson(text: String): Int = withContext(Dispatchers.IO) {
        awaitLoaded()
        val imported = parseStateElement(JsonParser.parseString(text))
            ?: throw IllegalArgumentException("Invalid Kizuna backup JSON.")
        val cleanedLib = imported.library.map { m ->
            if (m.remoteId != null && m.remoteId.isBlank()) m.copy(remoteId = null) else m
        }
        val count = cleanedLib.size
        mutex.withLock {
            val next = imported.copy(
                library = cleanedLib,
                settings = migrateSettings(imported.settings),
                seeded = true,
                version = maxOf(imported.version, 3),
                lastBackupAt = System.currentTimeMillis()
            )
            _state.value = next
            persistNow(next)
        }
        count
    }

    suspend fun markBackupDone() = update { it.copy(lastBackupAt = System.currentTimeMillis()) }

    suspend fun markLibraryUpdated() = update { it.copy(lastLibraryUpdateAt = System.currentTimeMillis()) }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val dirs = listOf(
            File(context.cacheDir, "extensions"),
            File(context.cacheDir, "kizuna-pages"),
            File(context.cacheDir, "kizuna-novels"),
            File(context.cacheDir, "image_cache"),
            File(context.filesDir, "library/.cache")
        )
        var freed = 0L
        dirs.forEach { dir ->
            if (dir.exists()) {
                freed += dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                dir.deleteRecursively()
            }
        }
        runCatching { coil.Coil.imageLoader(context).memoryCache?.clear() }
        freed
    }

    suspend fun markRead(mangaId: String, chapterId: String, read: Boolean) = update { current ->
        current.copy(library = current.library.map { manga ->
            if (manga.id != mangaId) manga else manga.copy(
                chapters = manga.chapters.map { chapter ->
                    if (chapter.id != chapterId) chapter else chapter.copy(
                        read = read,
                        lastPage = if (read) chapter.lastPage else 0,
                        lastReadAt = if (read) chapter.lastReadAt else 0L
                    )
                }
            )
        })
    }

    suspend fun markAllRead(mangaId: String) = update { current ->
        current.copy(library = current.library.map { manga ->
            if (manga.id != mangaId) manga else manga.copy(
                chapters = manga.chapters.map { it.copy(read = true) }
            )
        })
    }

    suspend fun markMangasReadState(mangaIds: Set<String>, read: Boolean) = update { current ->
        if (mangaIds.isEmpty()) current else current.copy(
            library = current.library.map { manga ->
                if (manga.id !in mangaIds) manga else manga.copy(
                    status = if (read && manga.chapters.isNotEmpty()) "completed" else if (!read) "plan" else manga.status,
                    chapters = manga.chapters.map { ch ->
                        if (read) ch.copy(read = true) else ch.copy(read = false, lastPage = 0)
                    }
                )
            }
        )
    }

    suspend fun saveProgress(
        mangaId: String,
        chapterId: String,
        page: Int,
        totalPages: Int = 0,
        markRead: Boolean = false,
        recordHistory: Boolean = true
    ) {
        // Fast-path: skip disk write when page, read status, and top history entry haven't changed
        val snap = _state.value
        val curManga = snap.library.firstOrNull { it.id == mangaId }
        val curCh = curManga?.chapters?.firstOrNull { it.id == chapterId }
        if (curCh != null) {
            val eff = maxOf(curCh.pageCount, totalPages)
            val safe = if (eff > 0) page.coerceIn(0, eff - 1) else page.coerceAtLeast(0)
            val willBeRead = curCh.read || markRead || (eff > 0 && safe >= eff - 1)
            val sameHint = curCh.pages.isNotEmpty() || eff <= curCh.pageCountHint
            val sameHistory = !recordHistory ||
                (snap.history.firstOrNull()?.let { it.mangaId == mangaId && it.chapterId == chapterId } == true)
            if (curCh.lastPage == safe && curCh.read == willBeRead && sameHint && sameHistory) {
                return
            }
        }
        update { current ->
        val now = System.currentTimeMillis()
        val library = current.library.map { manga ->
            if (manga.id != mangaId) manga else {
                val chapters = manga.chapters.map { chapter ->
                    if (chapter.id != chapterId) chapter else {
                        val effectiveCount = maxOf(chapter.pageCount, totalPages)
                        val safePage = if (effectiveCount > 0) {
                            page.coerceIn(0, effectiveCount - 1)
                        } else {
                            page.coerceAtLeast(0)
                        }
                        val reachedEnd = effectiveCount > 0 && safePage >= effectiveCount - 1
                        val updatedHint = if (chapter.pages.isEmpty() && effectiveCount > chapter.pageCountHint) {
                            effectiveCount
                        } else {
                            chapter.pageCountHint
                        }
                        chapter.copy(
                            pageCountHint = updatedHint,
                            lastPage = safePage,
                            lastReadAt = now,
                            read = chapter.read || markRead || reachedEnd
                        )
                    }
                }
                manga.copy(chapters = chapters, lastReadAt = now)
            }
        }
        val history = if (recordHistory) {
            (listOf(HistoryEntry(mangaId, chapterId, now)) +
                current.history.filterNot { it.mangaId == mangaId }).take(120)
        } else {
            current.history
        }
        current.copy(library = library, history = history)
        }
    }

    suspend fun clearHistory() = update { it.copy(history = emptyList()) }

    suspend fun toggleBookmark(bookmark: Bookmark): Boolean {
        var added = false
        update { current ->
            val existing = current.bookmarks.firstOrNull {
                it.mangaId == bookmark.mangaId && it.chapterId == bookmark.chapterId && it.page == bookmark.page
            }
            if (existing != null) {
                added = false
                current.copy(bookmarks = current.bookmarks.filterNot { it.id == existing.id })
            } else {
                added = true
                current.copy(bookmarks = (listOf(bookmark) + current.bookmarks).take(200))
            }
        }
        return added
    }

    suspend fun removeBookmark(id: String) = update { current ->
        current.copy(bookmarks = current.bookmarks.filterNot { it.id == id })
    }

    suspend fun clearBookmarks() = update { it.copy(bookmarks = emptyList()) }

    suspend fun setSettings(settings: Settings) = update { it.copy(settings = settings) }

    suspend fun storageBytes(): Long = withContext(Dispatchers.IO) {
        val root = File(context.filesDir, "library")
        if (!root.exists()) 0L else root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    // ----------------------------------------------------------------- utils

    private fun queryDisplayName(uri: Uri): String? {
        var name: String? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) name = cursor.getString(0)
            }
        }
        return name
    }

    private fun cleanTitle(raw: String): String {
        val base = raw.substringBeforeLast('.').ifBlank { raw }
        return base.replace('_', ' ')
            .replace('.', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Imported manga" }
            .take(90)
    }

    private fun isImage(name: String): Boolean = extensionOf(name) != null

    private fun extensionOf(name: String): String? {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "jpg", "jpeg" -> "jpg"
            "png", "webp", "gif", "bmp", "avif" -> ext
            else -> null
        }
    }

    private fun naturalKey(name: String): String =
        name.lowercase(Locale.US).replace(Regex("\\d+")) { it.value.padStart(8, '0') }

    companion object {
        const val CAT_MANGA_ID = "cat-manga"
        const val CAT_NOVELS_ID = "cat-novels"

        fun computeCurrentStreakDays(dailySeconds: Map<String, Long>): Int {
            if (dailySeconds.isEmpty()) return 0
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = java.util.Calendar.getInstance()
            val todayKey = fmt.format(cal.time)
            if ((dailySeconds[todayKey] ?: 0L) <= 0L) {
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            }
            var streak = 0
            while (streak < 365) {
                val key = fmt.format(cal.time)
                if ((dailySeconds[key] ?: 0L) > 0L) {
                    streak++
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            }
            return streak
        }

        private val DEMO_MANGA_IDS = setOf("demo-wisteria", "demo-lab", "demo-sketchbook")

        @Volatile
        private var instance: KizunaRepository? = null

        fun get(context: Context): KizunaRepository =
            instance ?: synchronized(this) {
                instance ?: KizunaRepository(context.applicationContext).also { instance = it }
            }
    }
}
