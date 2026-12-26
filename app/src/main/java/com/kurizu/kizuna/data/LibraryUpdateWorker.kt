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
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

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

        val api = MangaDexApi()
        val extManager = ExtensionManager(app)
        runCatching { extManager.reloadInstalled() }

        val candidates = repo.state.value.library.filter { manga ->
            val isOnline = manga.remoteId != null && (
                manga.source == "mangadex" ||
                    manga.source.startsWith("ext:") ||
                    manga.source.startsWith("novel:")
                )
            if (!isOnline) return@filter false
            if (settings.updateOnlyUnread) manga.unreadCount > 0 || manga.chapters.isEmpty() else true
        }
        if (candidates.isEmpty()) return@withContext Result.success()

        var totalNew = 0
        val updatedTitles = mutableListOf<String>()

        for (manga in candidates) {
            val found = runCatching {
                when {
                    manga.source.startsWith("ext:") -> refreshExtension(repo, extManager, manga)
                    manga.source.startsWith("novel:") -> refreshNovel(repo, manga)
                    else -> refreshMangaDex(repo, api, manga)
                }
            }.getOrDefault(0)
            if (found > 0) {
                totalNew += found
                updatedTitles += manga.title
            }
        }

        repo.markLibraryUpdated()
        repo.flushPersist()
        if (totalNew > 0) {
            postUpdateNotification(applicationContext, totalNew, updatedTitles)
        }
        Result.success()
    }

    private suspend fun refreshMangaDex(repo: KizunaRepository, api: MangaDexApi, manga: Manga): Int {
        val remoteId = manga.remoteId ?: return 0
        val remoteChapters = api.chapters(remoteId)
        if (remoteChapters.isEmpty()) return 0
        val latest = repo.state.value.library.firstOrNull { it.id == manga.id } ?: manga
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
        val (finalChapters, addedCount) = mergeRemoteChapters(latest.chapters, incoming)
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

    private suspend fun refreshExtension(repo: KizunaRepository, extManager: ExtensionManager, manga: Manga): Int {
        val remoteUrl = manga.remoteId?.takeIf { it.isNotBlank() } ?: return 0
        val sourceId = manga.source.removePrefix("ext:").toLongOrNull() ?: return 0
        val source = extManager.sourceById(sourceId) ?: return 0
        val smanga = SManga.create().apply {
            url = remoteUrl
            title = manga.title
        }
        val update = source.getMangaUpdate(smanga, emptyList(), false, true)
        if (update.chapters.isEmpty()) return 0
        val latest = repo.state.value.library.firstOrNull { it.id == manga.id } ?: manga
        val incoming = update.chapters.map { sch ->
            val num = if (sch.chapter_number >= 0f) sch.chapter_number.toString().removeSuffix(".0")
            else extractChapterNumber(sch.name).orEmpty()
            val ts = if (sch.date_upload <= 0L) System.currentTimeMillis()
            else if (sch.date_upload > 1_000_000_000_000L) sch.date_upload else sch.date_upload * 1000L
            Chapter(
                id = "ext-${source.id}-${sch.url.hashCode().toUInt()}",
                title = sch.name,
                number = num,
                pages = emptyList(),
                pageCountHint = 0,
                remoteId = sch.url,
                addedAt = ts
            )
        }
        val (finalChapters, addedCount) = mergeRemoteChapters(latest.chapters, incoming)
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

    private suspend fun refreshNovel(repo: KizunaRepository, manga: Manga): Int {
        val source = NovelSourceRegistry.byId(manga.source) ?: return 0
        val remoteId = manga.remoteId ?: return 0
        val detail = source.fetchDetail(remoteId)
        if (detail.chapters.isEmpty()) return 0
        val latest = repo.state.value.library.firstOrNull { it.id == manga.id } ?: manga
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
        val (finalChapters, addedCount) = mergeRemoteChapters(latest.chapters, incoming)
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

    companion object {
        private const val WORK_NAME = "kizuna_library_updates"
        private const val CHANNEL_ID = "kizuna_updates"
        private const val NOTIFICATION_ID = 7001

        fun schedule(context: Context, settings: Settings) {
            val wm = WorkManager.getInstance(context)
            val hours = when (settings.updateInterval) {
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
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<LibraryUpdateWorker>(hours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        private fun postUpdateNotification(context: Context, count: Int, titles: List<String>) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Chapter Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when new chapters arrive on your Kizuna shelf"
                }
                nm.createNotificationChannel(channel)
            }
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summary = titles.distinct().take(3).joinToString(", ") +
                if (titles.distinct().size > 3) " +${titles.distinct().size - 3} more" else ""
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("$count new chapter${if (count == 1) "" else "s"} on Kizuna ♡")
                .setContentText(summary.ifBlank { "Tap to open your updates tab." })
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif) }
        }
    }
}
