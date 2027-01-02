package com.kurizu.kizuna.data

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kurizu.kizuna.MainActivity
import com.kurizu.kizuna.R
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class UpdatedTitleSummary(
    val mangaId: String,
    val title: String,
    val isNovel: Boolean,
    val newCount: Int,
    val latestChapterTitle: String,
    val latestChapterKey: String = latestChapterTitle,
    val coverUrl: String = ""
)

class LibraryUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? Application ?: return@withContext Result.success()
        val repo = KizunaRepository.get(app)
        repo.awaitLoaded()
        val settings = repo.state.value.settings
        if (!settings.autoUpdateLibrary || settings.updateInterval == "manual") {
            return@withContext Result.success()
        }

        val candidates = selectUpdateCandidates(
            library = repo.state.value.library,
            skipCompleted = settings.updateOnlyUnread
        )
        if (candidates.isEmpty()) {
            repo.markLibraryUpdated()
            repo.flushPersist()
            return@withContext Result.success()
        }

        val api = MangaDexApi()
        // Optimization: only load extension APKs when the candidate list actually includes extension titles.
        val extManager = if (candidates.any { it.source.startsWith("ext:") }) {
            ExtensionManager(app).also { runCatching { it.reloadInstalled() } }
        } else null

        val globalGate = Semaphore(3)
        val sourceLocks = ConcurrentHashMap<String, Mutex>()
        val incomingByManga = ConcurrentHashMap<String, List<Chapter>>()

        coroutineScope {
            candidates.map { manga ->
                async(Dispatchers.IO) {
                    val srcLock = sourceLocks.getOrPut(manga.source) { Mutex() }
                    srcLock.withLock {
                        globalGate.withPermit {
                            val incoming = runCatching {
                                withTimeout(18_000L) {
                                    when {
                                        manga.source.startsWith("ext:") ->
                                            fetchExtensionChapters(extManager, manga)
                                        manga.source.startsWith("novel:") ->
                                            fetchNovelChapters(manga)
                                        else ->
                                            fetchMangaDexChapters(api, manga)
                                    }
                                }
                            }.getOrNull()
                            if (!incoming.isNullOrEmpty()) {
                                incomingByManga[manga.id] = incoming
                            }
                            delay(120L)
                        }
                    }
                }
            }.awaitAll()
        }

        // Atomically merge scanned chapters into the LIVE library state so concurrent reading
        // progress or downloads are never overwritten by a stale pre-scan snapshot.
        val mergedByManga = repo.mergeScannedChapters(incomingByManga, markUpdated = true)
        repo.flushPersist()

        val liveById = repo.state.value.library.associateBy { it.id }
        val foundList = buildList {
            mergedByManga.forEach { (mangaId, merged) ->
                if (merged.addedCount <= 0) return@forEach
                val liveManga = liveById[mangaId] ?: return@forEach
                val newest = merged.newestAddedChapter
                val newestTitle = newest?.title.orEmpty()
                val newestKey = newest?.let { canonicalChapterKey(it) } ?: newestTitle
                add(
                    UpdatedTitleSummary(
                        mangaId = liveManga.id,
                        title = liveManga.title,
                        isNovel = liveManga.isNovel,
                        newCount = merged.addedCount,
                        latestChapterTitle = newestTitle,
                        latestChapterKey = newestKey,
                        coverUrl = liveManga.cover
                    )
                )
            }
        }

        // Honor "Auto-download new chapters" in background updates too (respecting Wi-Fi only).
        if (settings.autoDownloadNewChapters && foundList.isNotEmpty() && (!settings.downloadOnlyOnWifi || isOnWifi(app))) {
            var remainingBudget = 12
            for ((mangaId, merged) in mergedByManga) {
                if (remainingBudget <= 0) break
                val liveManga = repo.state.value.library.firstOrNull { it.id == mangaId } ?: continue
                for (ch in merged.addedChapters) {
                    if (remainingBudget <= 0) break
                    if (ch.pages.isNotEmpty()) continue
                    val ok = runCatching {
                        withTimeout(45_000L) {
                            autoDownloadChapter(app, repo, api, extManager, liveManga, ch)
                        }
                    }.getOrDefault(false)
                    if (ok) remainingBudget--
                }
            }
            repo.flushPersist()
        }

        if (foundList.isNotEmpty() && settings.notifyChapterUpdates) {
            postUpdateNotification(applicationContext, foundList)
        }
        Result.success()
    }

    private fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private suspend fun autoDownloadChapter(
        app: Application,
        repo: KizunaRepository,
        api: MangaDexApi,
        extManager: ExtensionManager?,
        manga: Manga,
        chapter: Chapter
    ): Boolean {
        val dir = java.io.File(app.filesDir, "library/${manga.id}/offline/${chapter.id}")
        val localPages: List<String> = when {
            manga.source.startsWith("novel:") -> {
                val source = NovelSourceRegistry.byId(manga.source) ?: return false
                val chUrl = chapter.remoteId ?: return false
                val paragraphs = source.fetchChapterText(chUrl)
                if (paragraphs.isEmpty()) return false
                dir.mkdirs()
                val dest = java.io.File(dir, "chapter.txt")
                dest.writeText(paragraphs.joinToString("\n\n"), Charsets.UTF_8)
                listOf(dest.absolutePath)
            }
            manga.source == "mangadex" -> {
                val remoteId = chapter.remoteId ?: return false
                val urls = api.pages(remoteId)
                if (urls.isEmpty()) return false
                dir.mkdirs()
                val saved = mutableListOf<String>()
                urls.forEachIndexed { idx, url ->
                    val rawExt = url.substringAfterLast('.').substringBefore('?').lowercase(java.util.Locale.US)
                    val ext = if (rawExt in setOf("jpg", "jpeg", "png", "webp", "gif")) rawExt else "jpg"
                    val dest = java.io.File(dir, "page_%04d.%s".format(java.util.Locale.US, idx + 1, ext))
                    if (api.downloadPage(url, dest)) saved += dest.absolutePath
                }
                if (saved.size != urls.size) return false
                saved
            }
            manga.source.startsWith("ext:") -> {
                val sid = manga.source.removePrefix("ext:").toLongOrNull() ?: return false
                val http = extManager?.sourceById(sid) as? eu.kanade.tachiyomi.source.online.HttpSource ?: return false
                val sch = eu.kanade.tachiyomi.source.model.SChapter.create().apply {
                    url = chapter.remoteId ?: return false
                    name = chapter.title
                }
                val pages = http.getPageList(sch)
                if (pages.isEmpty()) return false
                dir.mkdirs()
                val saved = mutableListOf<String>()
                pages.forEachIndexed { idx, page ->
                    val rawImgUrl = page.imageUrl ?: runCatching { http.getImageUrl(page) }.getOrNull().orEmpty()
                    val imgUrl = when {
                        rawImgUrl.startsWith("//") -> "https:$rawImgUrl"
                        rawImgUrl.startsWith("/") -> http.baseUrl.trimEnd('/') + rawImgUrl
                        else -> rawImgUrl.trim()
                    }
                    if (imgUrl.isBlank()) return false
                    page.imageUrl = imgUrl
                    val req = runCatching { http.buildImageRequest(page) }.getOrNull() ?: return false
                    val rawExt = imgUrl.substringAfterLast('.').substringBefore('?').lowercase(java.util.Locale.US)
                    val ext = if (rawExt in setOf("jpg", "jpeg", "png", "webp", "gif")) rawExt else "jpg"
                    val dest = java.io.File(dir, "page_%04d.%s".format(java.util.Locale.US, idx + 1, ext))
                    val temp = java.io.File(dir, dest.name + ".part")
                    val ok = try {
                        http.client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) false
                            else {
                                val stream = resp.body?.byteStream() ?: return@use false
                                stream.use { input -> temp.outputStream().use { input.copyTo(it, 65_536) } }
                                if (temp.length() >= 12L) {
                                    if (dest.exists()) dest.delete()
                                    temp.renameTo(dest) || run { temp.copyTo(dest, true); true }
                                } else false
                            }
                        }
                    } finally {
                        if (temp.exists()) runCatching { temp.delete() }
                    }
                    if (ok) saved += dest.absolutePath
                }
                if (saved.size != pages.size) return false
                saved
            }
            else -> return false
        }
        val fresh = repo.state.value.library.firstOrNull { it.id == manga.id } ?: return false
        repo.replaceManga(
            fresh.copy(
                chapters = fresh.chapters.map {
                    if (it.id == chapter.id) it.copy(pages = localPages, pageCountHint = localPages.size) else it
                }
            )
        )
        return true
    }

    private suspend fun fetchMangaDexChapters(api: MangaDexApi, manga: Manga): List<Chapter> {
        val remoteId = manga.remoteId ?: return emptyList()
        val remoteChapters = api.chapters(remoteId)
        return remoteChapters.map { rc ->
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

    private suspend fun fetchExtensionChapters(extManager: ExtensionManager?, manga: Manga): List<Chapter> {
        val remoteUrl = manga.remoteId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val sourceId = manga.source.removePrefix("ext:").toLongOrNull() ?: return emptyList()
        val source = extManager?.sourceById(sourceId) ?: return emptyList()
        val smanga = SManga.create().apply {
            url = remoteUrl
            title = manga.title
        }
        // Lightweight chapter-only fetch during background scans to cut HTTP calls in half
        val update = source.getMangaUpdate(smanga, emptyList(), false, true)
        return update.chapters.map { sch ->
            val num = if (sch.chapter_number >= 0f) sch.chapter_number.toString().removeSuffix(".0")
            else extractChapterNumber(sch.name).orEmpty()
            val ts = if (sch.date_upload <= 0L) System.currentTimeMillis()
            else if (sch.date_upload > 1_000_000_000_000L) sch.date_upload else sch.date_upload * 1000L
            Chapter(
                id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                title = sch.name.ifBlank { "Chapter" },
                number = num,
                pages = emptyList(),
                pageCountHint = 0,
                remoteId = sch.url,
                addedAt = ts,
                scanlator = sch.scanlator.orEmpty()
            )
        }
    }

    private fun fetchNovelChapters(manga: Manga): List<Chapter> {
        val source = NovelSourceRegistry.byId(manga.source) ?: return emptyList()
        val remoteId = manga.remoteId ?: return emptyList()
        val detail = source.fetchDetail(remoteId)
        if (detail.chapters.isEmpty()) return emptyList()
        val now = System.currentTimeMillis()
        return detail.chapters.mapIndexed { idx, ch ->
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

    companion object {
        private const val WORK_NAME = "kizuna_library_updates"
        private const val CHANNEL_ID = "kizuna_updates"
        private const val NOTIFICATION_ID = 7001
        private const val NOTIF_PREFS = "kizuna_update_notif_prefs"
        private const val KEY_NOTIFIED_DROPS = "notified_drops"
        const val EXTRA_OPEN_UPDATES = "com.kurizu.kizuna.OPEN_UPDATES"

        fun cancelUpdateNotification(context: Context) {
            runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
        }

        /**
         * Selects online manga & light novels eligible for update scanning:
         * - Always excludes local-only / EPUB / Studio / Demo titles.
         * - When `skipCompleted` is true, skips series marked completed/dropped (user status
         *   or completed/cancelled publication status once chapters are present) — while ALWAYS
         *   keeping ongoing series you are caught up on (`unreadCount == 0`)!
         * - Prioritizes recently read titles first so active reads update first.
         */
        fun selectUpdateCandidates(
            library: List<Manga>,
            skipCompleted: Boolean
        ): List<Manga> {
            return library
                .filter { manga ->
                    val isOnline = !manga.remoteId.isNullOrBlank() && (
                        manga.source == "mangadex" ||
                            manga.source.startsWith("ext:") ||
                            manga.source.startsWith("novel:")
                        )
                    if (!isOnline) return@filter false
                    if (!skipCompleted) return@filter true
                    val userStatus = manga.status.trim().lowercase()
                    val pubStatus = manga.publicationStatus.trim().lowercase()
                    val finishedByUser = userStatus == "completed" || userStatus == "dropped"
                    val finishedBySource = manga.chapters.isNotEmpty() &&
                        (pubStatus == "completed" || pubStatus == "cancelled" || pubStatus == "canceled")
                    !finishedByUser && !finishedBySource
                }
                .sortedWith(
                    compareByDescending<Manga> { it.lastReadAt }
                        .thenByDescending { it.latestAt }
                )
        }

        fun schedule(context: Context, settings: Settings) {
            val wm = WorkManager.getInstance(context)
            val hours = when (settings.updateInterval) {
                "3h" -> 3L
                "6h" -> 6L
                "12h" -> 12L
                "24h" -> 24L
                else -> 0L
            }
            if (!settings.autoUpdateLibrary || hours <= 0L) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (settings.updateWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<LibraryUpdateWorker>(hours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        /**
         * Posts an expandable Kizuna-themed Android notification for newly dropped manga & novel
         * chapters. Uses DecoratedCustomViewStyle so Android renders the native expand down-arrow
         * (`v`), revealing cover thumbnails + [MANGA]/[LN] badges for each updated title.
         * Deduplicates notified chapters so the same drop never buzzes twice unless `forceShow`.
         */
        suspend fun postUpdateNotification(
            context: Context,
            updated: List<UpdatedTitleSummary>,
            forceShow: Boolean = false
        ) {
            if (updated.isEmpty()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            // Filter out chapter drops we already alerted the user about so refreshes never re-buzz
            val freshDrops = if (forceShow) {
                updated
            } else {
                val prefs = context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
                val alreadyNotified = prefs.getStringSet(KEY_NOTIFIED_DROPS, emptySet())?.toMutableSet() ?: mutableSetOf()
                val filtered = updated.filter { u ->
                    val fp = "${u.mangaId}|${u.latestChapterKey}"
                    fp !in alreadyNotified
                }
                if (filtered.isEmpty()) return
                filtered.forEach { u -> alreadyNotified += "${u.mangaId}|${u.latestChapterKey}" }
                val trimmedSet = if (alreadyNotified.size > 200) {
                    alreadyNotified.toList().takeLast(200).toSet()
                } else alreadyNotified
                prefs.edit().putStringSet(KEY_NOTIFIED_DROPS, trimmedSet).apply()
                filtered
            }

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Manga & Novel Chapter Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when new manga, manhwa, or light novel chapters drop on your Kizuna shelf"
                }
                nm.createNotificationChannel(channel)
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UPDATES, true)
            }
            val pi = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val totalNew = freshDrops.sumOf { it.newCount }
            val mangaCount = freshDrops.count { !it.isNovel }
            val novelCount = freshDrops.count { it.isNovel }

            val titleText = if (freshDrops.size == 1) {
                val one = freshDrops.first()
                val kind = if (one.isNovel) "novel" else "manga"
                if (one.newCount == 1) "new $kind chapter dropped ♡"
                else "${one.newCount} new $kind chapters dropped ♡"
            } else {
                "$totalNew new chapters dropped ♡"
            }

            val summaryText = if (freshDrops.size == 1) {
                val one = freshDrops.first()
                if (one.latestChapterTitle.isNotBlank()) "${one.title} · ${one.latestChapterTitle}"
                else one.title
            } else {
                val parts = buildList {
                    if (mangaCount > 0) add("$mangaCount manga")
                    if (novelCount > 0) add("$novelCount novel${if (novelCount == 1) "" else "s"}")
                }
                val names = freshDrops.take(3).joinToString(", ") { it.title }
                val more = if (freshDrops.size > 3) " +${freshDrops.size - 3} more" else ""
                "${parts.joinToString(" · ")} — $names$more"
            }

            // Load compact cover thumbnails (up to 4) on IO so the expanded notification shows
            // real manga & novel covers while staying well below Android's Binder IPC limit.
            val topItems = freshDrops.take(4)
            val thumbs = withContext(Dispatchers.IO) {
                topItems.map { item -> loadNotificationThumb(context, item.coverUrl) }
            }
            val fallbackIcon = runCatching {
                android.graphics.BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
            }.getOrNull()

            val expanded = android.widget.RemoteViews(context.packageName, R.layout.notification_updates_expanded)
            expanded.setTextViewText(R.id.notif_header, titleText)

            val rowIds = intArrayOf(R.id.notif_row_0, R.id.notif_row_1, R.id.notif_row_2, R.id.notif_row_3)
            val thumbIds = intArrayOf(R.id.notif_thumb_0, R.id.notif_thumb_1, R.id.notif_thumb_2, R.id.notif_thumb_3)
            val tagIds = intArrayOf(R.id.notif_tag_0, R.id.notif_tag_1, R.id.notif_tag_2, R.id.notif_tag_3)
            val titleIds = intArrayOf(R.id.notif_title_0, R.id.notif_title_1, R.id.notif_title_2, R.id.notif_title_3)
            val subIds = intArrayOf(R.id.notif_sub_0, R.id.notif_sub_1, R.id.notif_sub_2, R.id.notif_sub_3)

            topItems.forEachIndexed { idx, item ->
                expanded.setViewVisibility(rowIds[idx], android.view.View.VISIBLE)
                val bmp = thumbs.getOrNull(idx) ?: fallbackIcon
                if (bmp != null) {
                    expanded.setImageViewBitmap(thumbIds[idx], bmp)
                } else {
                    expanded.setImageViewResource(thumbIds[idx], R.mipmap.ic_launcher)
                }
                expanded.setTextViewText(tagIds[idx], if (item.isNovel) "LN" else "MANGA")
                expanded.setInt(
                    tagIds[idx],
                    "setBackgroundResource",
                    if (item.isNovel) R.drawable.notif_badge_novel else R.drawable.notif_badge_manga
                )
                expanded.setTextViewText(titleIds[idx], item.title)
                val chHint = item.latestChapterTitle.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                expanded.setTextViewText(subIds[idx], "+${item.newCount} new$chHint")
            }

            if (freshDrops.size > 4) {
                expanded.setViewVisibility(R.id.notif_footer, android.view.View.VISIBLE)
                expanded.setTextViewText(
                    R.id.notif_footer,
                    "+${freshDrops.size - 4} more updated title${if (freshDrops.size - 4 == 1) "" else "s"} · Tap to open Updates"
                )
            } else {
                expanded.setViewVisibility(R.id.notif_footer, android.view.View.VISIBLE)
                expanded.setTextViewText(R.id.notif_footer, "Tap to open Updates in Kizuna ♡")
            }

            val largeIcon = thumbs.firstOrNull() ?: fallbackIcon
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(titleText)
                .setContentText(summaryText)
                .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomBigContentView(expanded)
                .setOnlyAlertOnce(!forceShow)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif) }
        }

        private suspend fun loadNotificationThumb(context: Context, coverSrc: String): android.graphics.Bitmap? {
            if (coverSrc.isBlank()) return null
            val raw: android.graphics.Bitmap? = runCatching {
                when {
                    coverSrc.startsWith("http", ignoreCase = true) -> {
                        val loader = coil.Coil.imageLoader(context)
                        val req = coil.request.ImageRequest.Builder(context)
                            .data(coverSrc)
                            .size(120, 168)
                            .scale(coil.size.Scale.FILL)
                            .allowHardware(false)
                            .build()
                        val res = withTimeout(5_000L) { loader.execute(req) }
                        val drawable = (res as? coil.request.SuccessResult)?.drawable
                        (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                    }
                    coverSrc.startsWith("asset:") -> {
                        context.assets.open(coverSrc.removePrefix("asset:")).use {
                            android.graphics.BitmapFactory.decodeStream(it)
                        }
                    }
                    else -> {
                        val file = java.io.File(coverSrc)
                        if (!file.isFile) return@runCatching null
                        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
                        val sample = maxOf(1, minOf(bounds.outWidth / 120, bounds.outHeight / 168))
                        val opts = android.graphics.BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                        }
                        android.graphics.BitmapFactory.decodeFile(file.absolutePath, opts)
                    }
                }
            }.getOrNull()
            if (raw == null) return null
            return cropAndRoundThumb(raw, targetW = 108, targetH = 150, radiusPx = 14f)
        }

        private fun cropAndRoundThumb(
            src: android.graphics.Bitmap,
            targetW: Int,
            targetH: Int,
            radiusPx: Float
        ): android.graphics.Bitmap {
            val out = android.graphics.Bitmap.createBitmap(targetW, targetH, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            val rectF = android.graphics.RectF(0f, 0f, targetW.toFloat(), targetH.toFloat())
            val path = android.graphics.Path().apply { addRoundRect(rectF, radiusPx, radiusPx, android.graphics.Path.Direction.CW) }
            canvas.clipPath(path)
            val scale = maxOf(targetW.toFloat() / src.width.coerceAtLeast(1), targetH.toFloat() / src.height.coerceAtLeast(1))
            val drawW = src.width * scale
            val drawH = src.height * scale
            val left = (targetW - drawW) / 2f
            val top = (targetH - drawH) / 2f
            canvas.drawBitmap(src, null, android.graphics.RectF(left, top, left + drawW, top + drawH), paint)
            return out
        }
    }
}
