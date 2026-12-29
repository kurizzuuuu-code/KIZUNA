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
    val latestChapterKey: String = latestChapterTitle
)

class LibraryUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext as? Application ?: return@withContext Result.success()
        val repo = KizunaRepository.get(app)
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
        val changedMangas = ConcurrentHashMap<String, Manga>()
        val summaries = java.util.Collections.synchronizedList(mutableListOf<UpdatedTitleSummary>())

        coroutineScope {
            candidates.map { manga ->
                async(Dispatchers.IO) {
                    val srcLock = sourceLocks.getOrPut(manga.source) { Mutex() }
                    srcLock.withLock {
                        globalGate.withPermit {
                            val outcome = runCatching {
                                withTimeout(18_000L) {
                                    when {
                                        manga.source.startsWith("ext:") ->
                                            refreshExtension(extManager, manga)
                                        manga.source.startsWith("novel:") ->
                                            refreshNovel(manga)
                                        else ->
                                            refreshMangaDex(api, manga)
                                    }
                                }
                            }.getOrNull()
                            if (outcome != null) {
                                val (updatedManga, addedCount, newestTitle) = outcome
                                if (updatedManga != null) {
                                    changedMangas[manga.id] = updatedManga
                                }
                                if (addedCount > 0) {
                                    summaries += UpdatedTitleSummary(
                                        mangaId = manga.id,
                                        title = manga.title,
                                        isNovel = manga.isNovel,
                                        newCount = addedCount,
                                        latestChapterTitle = newestTitle,
                                        latestChapterKey = (updatedManga ?: manga).chapters.maxByOrNull { it.addedAt }
                                            ?.let { canonicalChapterKey(it) } ?: newestTitle
                                    )
                                }
                            }
                            delay(120L)
                        }
                    }
                }
            }.awaitAll()
        }

        // Single batched state update & disk flush for zero write amplification
        repo.replaceMangas(changedMangas, markUpdated = true)
        repo.flushPersist()

        val foundList = summaries.toList()
        if (foundList.isNotEmpty() && settings.notifyChapterUpdates) {
            postUpdateNotification(applicationContext, foundList)
        }
        Result.success()
    }

    private suspend fun refreshMangaDex(api: MangaDexApi, manga: Manga): Triple<Manga?, Int, String> {
        val remoteId = manga.remoteId ?: return Triple(null, 0, "")
        val remoteChapters = api.chapters(remoteId)
        if (remoteChapters.isEmpty()) return Triple(null, 0, "")
        val incoming = remoteChapters.map { rc ->
            Chapter(
                id = "mdx-${rc.id}",
                title = rc.title.ifBlank { "Chapter ${rc.number}" },
                number = rc.number,
                pageCountHint = rc.pages,
                remoteId = rc.id,
                addedAt = parseDate(rc.publishedAt)
            )
        }
        val (finalChapters, addedCount) = mergeRemoteChapters(manga.chapters, incoming)
        val newest = finalChapters.maxByOrNull { it.addedAt }?.title.orEmpty()
        val updated = if (addedCount > 0 || finalChapters.size != manga.chapters.size) {
            manga.copy(
                chapters = finalChapters,
                latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: manga.latestAt
            )
        } else null
        return Triple(updated, addedCount, newest)
    }

    private suspend fun refreshExtension(extManager: ExtensionManager?, manga: Manga): Triple<Manga?, Int, String> {
        val remoteUrl = manga.remoteId?.takeIf { it.isNotBlank() } ?: return Triple(null, 0, "")
        val sourceId = manga.source.removePrefix("ext:").toLongOrNull() ?: return Triple(null, 0, "")
        val source = extManager?.sourceById(sourceId) ?: return Triple(null, 0, "")
        val smanga = SManga.create().apply {
            url = remoteUrl
            title = manga.title
        }
        // Lightweight chapter-only fetch during background scans to cut HTTP calls in half
        val update = source.getMangaUpdate(smanga, emptyList(), false, true)
        if (update.chapters.isEmpty()) return Triple(null, 0, "")
        val incoming = update.chapters.map { sch ->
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
        val (finalChapters, addedCount) = mergeRemoteChapters(manga.chapters, incoming)
        val newest = finalChapters.maxByOrNull { it.addedAt }?.title.orEmpty()
        val updated = if (addedCount > 0 || finalChapters.size != manga.chapters.size) {
            manga.copy(
                chapters = finalChapters,
                latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: manga.latestAt
            )
        } else null
        return Triple(updated, addedCount, newest)
    }

    private fun refreshNovel(manga: Manga): Triple<Manga?, Int, String> {
        val source = NovelSourceRegistry.byId(manga.source) ?: return Triple(null, 0, "")
        val remoteId = manga.remoteId ?: return Triple(null, 0, "")
        val detail = source.fetchDetail(remoteId)
        if (detail.chapters.isEmpty()) return Triple(null, 0, "")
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
        val (finalChapters, addedCount) = mergeRemoteChapters(manga.chapters, incoming)
        val newest = finalChapters.maxByOrNull { it.addedAt }?.title.orEmpty()
        val updated = if (addedCount > 0 || finalChapters.size != manga.chapters.size) {
            manga.copy(
                chapters = finalChapters,
                latestAt = finalChapters.maxOfOrNull { it.addedAt } ?: manga.latestAt
            )
        } else null
        return Triple(updated, addedCount, newest)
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
         * Posts a grouped Kizuna-themed Android notification for newly dropped manga & novel chapters.
         * Deduplicates notified chapters so the same drop never buzzes or vibrates twice, and
         * tapping opens the Updates tab directly.
         */
        fun postUpdateNotification(context: Context, updated: List<UpdatedTitleSummary>) {
            if (updated.isEmpty()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            // Filter out chapter drops we already alerted the user about so refreshes never re-buzz
            val prefs = context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
            val alreadyNotified = prefs.getStringSet(KEY_NOTIFIED_DROPS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val freshDrops = updated.filter { u ->
                val fp = "${u.mangaId}|${u.latestChapterKey}"
                fp !in alreadyNotified
            }
            if (freshDrops.isEmpty()) return
            freshDrops.forEach { u -> alreadyNotified += "${u.mangaId}|${u.latestChapterKey}" }
            val trimmedSet = if (alreadyNotified.size > 200) {
                alreadyNotified.toList().takeLast(200).toSet()
            } else alreadyNotified
            prefs.edit().putStringSet(KEY_NOTIFIED_DROPS, trimmedSet).apply()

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

            val inbox = NotificationCompat.InboxStyle().setBigContentTitle(titleText)
            freshDrops.take(6).forEach { u ->
                val tag = if (u.isNovel) "[LN] " else ""
                val chHint = u.latestChapterTitle.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                inbox.addLine("$tag${u.title} (+${u.newCount}$chHint)")
            }
            if (freshDrops.size > 6) {
                inbox.setSummaryText("+${freshDrops.size - 6} more updated titles on Kizuna")
            } else {
                inbox.setSummaryText("Tap to read in Kizuna")
            }

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(titleText)
                .setContentText(summaryText)
                .setStyle(inbox)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif) }
        }
    }
}
