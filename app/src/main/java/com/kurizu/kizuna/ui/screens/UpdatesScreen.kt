package com.kurizu.kizuna.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.VerticalFastScroller
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.components.rememberSourceLabel
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.Lime
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesScreen(
    state: PersistedState,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    onBrowse: () -> Unit,
    vm: KizunaViewModel
) {
    val context = LocalContext.current
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val scanState by vm.updateScanState.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("all") } // "all" | "manga" | "novels" | "unread"
    val listState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.updateSettings { it.copy(notifyChapterUpdates = granted) }
    }

    val allUpdates = remember(state.library) {
        state.library.mapNotNull { manga ->
            val latest = manga.chapters.maxByOrNull { it.addedAt } ?: return@mapNotNull null
            val nextUnread = manga.readingOrderChapters.firstOrNull { !it.read } ?: latest
            Triple(manga, latest, nextUnread)
        }.sortedByDescending { it.second.addedAt }
    }

    val visibleUpdates = remember(allUpdates, filter) {
        when (filter) {
            "manga" -> allUpdates.filter { !it.first.isNovel }
            "novels" -> allUpdates.filter { it.first.isNovel }
            "unread" -> allUpdates.filter { !it.second.read || it.first.unreadCount > 0 }
            else -> allUpdates
        }
    }

    val groupedUpdates = remember(visibleUpdates) {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        val yesterdayStart = todayStart - 86_400_000L
        val weekStart = todayStart - 7L * 86_400_000L

        val buckets = LinkedHashMap<String, MutableList<Triple<Manga, Chapter, Chapter>>>()
        visibleUpdates.forEach { entry ->
            val ts = entry.second.addedAt
            val label = when {
                ts >= todayStart -> "today"
                ts >= yesterdayStart -> "yesterday"
                ts >= weekStart -> "this week"
                else -> "earlier"
            }
            buckets.getOrPut(label) { mutableListOf() }.add(entry)
        }
        buckets.toList()
    }

    val onlineMangaCount = remember(state.library) {
        state.library.count { !it.remoteId.isNullOrBlank() && (it.source == "mangadex" || it.source.startsWith("ext:")) }
    }
    val onlineNovelCount = remember(state.library) {
        state.library.count { !it.remoteId.isNullOrBlank() && it.source.startsWith("novel:") }
    }
    val onlineCount = onlineMangaCount + onlineNovelCount
    val settings = state.settings
    val lastScanAt = maxOf(state.lastLibraryUpdateAt, scanState.lastScanAt)

    fun cycleInterval() {
        val order = listOf("manual", "3h", "6h", "12h", "24h")
        val next = order[(order.indexOf(settings.updateInterval) + 1) % order.size]
        vm.updateSettings {
            it.copy(
                updateInterval = next,
                autoUpdateLibrary = next != "manual"
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "updates",
                subtitle = if (scanState.scanning) {
                    "live scanning ${scanState.checkedCount}/${scanState.totalCount}"
                } else if (lastScanAt > 0L) {
                    "last scan · ${relativeTime(lastScanAt)}"
                } else {
                    "manga & novel live scanner"
                },
                actions = {
                    if (scanState.scanning) {
                        IconButtonPixel(
                            icon = Icons.Default.Close,
                            contentDescription = "Stop scan",
                            accent = PinkHot,
                            onClick = { vm.cancelUpdateScan() }
                        )
                    } else {
                        IconButtonPixel(
                            icon = Icons.Default.Refresh,
                            contentDescription = "Scan for updates",
                            accent = LocalAccent.current,
                            onClick = { vm.refreshAllRemote() }
                        )
                    }
                }
            )
        }

        PullToRefreshBox(
            isRefreshing = refreshing && !scanState.scanning,
            onRefresh = { vm.refreshAllRemote() },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 22.dp, top = 0.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Live Update Scanner card
                    item {
                        val palette = LocalKizunaPalette.current
                        WindowCard(
                            title = "live.scanner",
                            badge = when {
                                scanState.scanning -> "${scanState.checkedCount}/${scanState.totalCount}"
                                onlineCount > 0 -> "$onlineCount tracked"
                                else -> "offline"
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (scanState.scanning) {
                                val progress = if (scanState.totalCount > 0) {
                                    (scanState.checkedCount.toFloat() / scanState.totalCount.toFloat()).coerceIn(0.04f, 1f)
                                } else 0.1f
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "scanning ${scanState.currentTitle.ifBlank { "sources" }}...",
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = palette.cardText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            buildString {
                                                append("${scanState.checkedCount}/${scanState.totalCount} checked")
                                                if (scanState.newChaptersFound > 0) {
                                                    append(" · +${scanState.newChaptersFound} new found")
                                                }
                                            },
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 7.sp,
                                            color = if (scanState.newChaptersFound > 0) LocalAccent.current else palette.cardTextSoft
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    KizunaChip(text = "stop", selected = true) {
                                        vm.cancelUpdateScan()
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                PixelProgress(progress, height = 10.dp)
                            } else {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (settings.notifyChapterUpdates) {
                                            Icons.Default.NotificationsActive
                                        } else {
                                            Icons.Default.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = if (settings.notifyChapterUpdates) LocalAccent.current else palette.cardTextSoft,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (onlineCount > 0) {
                                                "$onlineMangaCount manga · $onlineNovelCount novel${if (onlineNovelCount == 1) "" else "s"} tracked"
                                            } else {
                                                "No online manga or novels tracked yet"
                                            },
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = palette.cardText
                                        )
                                        Text(
                                            if (lastScanAt > 0L) {
                                                "last checked ${relativeTime(lastScanAt)} · smart skip active"
                                            } else {
                                                "tap scan now or pull down to check sources"
                                            },
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 7.sp,
                                            color = palette.cardTextSoft
                                        )
                                    }
                                    PixelButton(
                                        text = "scan",
                                        icon = Icons.Default.Refresh,
                                        enabled = onlineCount > 0
                                    ) { vm.refreshAllRemote() }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                KizunaChip(
                                    text = if (settings.notifyChapterUpdates) "alerts: on" else "alerts: off",
                                    selected = settings.notifyChapterUpdates
                                ) {
                                    if (!settings.notifyChapterUpdates &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        vm.updateSettings { it.copy(notifyChapterUpdates = !it.notifyChapterUpdates) }
                                    }
                                }
                                KizunaChip(
                                    text = if (settings.liveUpdateScanner) "live: on" else "live: off",
                                    selected = settings.liveUpdateScanner
                                ) {
                                    vm.updateSettings { it.copy(liveUpdateScanner = !it.liveUpdateScanner) }
                                }
                                KizunaChip(
                                    text = "bg: ${if (!settings.autoUpdateLibrary || settings.updateInterval == "manual") "off" else settings.updateInterval}",
                                    selected = settings.autoUpdateLibrary && settings.updateInterval != "manual"
                                ) { cycleInterval() }
                                if (onlineCount > 0) {
                                    KizunaChip(
                                        text = "dl new",
                                        selected = false
                                    ) { vm.downloadAllNewUpdates() }
                                }
                                if (state.library.isNotEmpty()) {
                                    KizunaChip(
                                        text = "test alert",
                                        selected = false
                                    ) { vm.sendTestUpdateNotification() }
                                }
                            }

                            if (scanState.recentDrops.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "just dropped (+${scanState.newChaptersFound})",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = PinkHot
                                )
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scanState.recentDrops.forEach { drop ->
                                        val tag = if (drop.isNovel) "[LN] " else ""
                                        KizunaChip(
                                            text = "$tag${drop.title.take(18)} +${drop.newCount}",
                                            selected = true
                                        ) { onOpenManga(drop.mangaId) }
                                    }
                                }
                            }
                        }
                    }

                    // Filter bar: all / manga / novels / unread
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "all" to "all (${allUpdates.size})",
                                "manga" to "manga (${allUpdates.count { !it.first.isNovel }})",
                                "novels" to "novels (${allUpdates.count { it.first.isNovel }})",
                                "unread" to "unread (${allUpdates.count { !it.second.read || it.first.unreadCount > 0 }})"
                            ).forEach { (key, label) ->
                                KizunaChip(
                                    text = label,
                                    selected = filter == key
                                ) { filter = key }
                            }
                        }
                    }

                    if (visibleUpdates.isEmpty()) {
                        item {
                            EmptyState(
                                title = if (allUpdates.isEmpty()) "all quiet" else "nothing here",
                                body = if (allUpdates.isEmpty()) {
                                    "No chapters yet. Add a manga or light novel to your shelf and new chapters will land here."
                                } else {
                                    "No updates match this filter right now."
                                }
                            ) {
                                if (allUpdates.isEmpty()) {
                                    PixelButton("browse sources", icon = Icons.Default.Explore, onClick = onBrowse)
                                } else {
                                    PixelButton("show all", accent = Mist) { filter = "all" }
                                }
                            }
                        }
                    }

                    groupedUpdates.forEach { (sectionLabel, entries) ->
                        item(key = "sec:$sectionLabel") {
                            Text(
                                "$sectionLabel · ${entries.size}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = Lilac,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 2.dp)
                            )
                        }
                        items(entries, key = { it.first.id }) { (manga, latestChapter, targetChapter) ->
                            val canDownload = targetChapter.pages.isEmpty() && (
                                (manga.source == "mangadex" && targetChapter.remoteId != null) ||
                                    manga.source.startsWith("ext:") ||
                                    (manga.source.startsWith("novel:") && targetChapter.remoteId != null)
                                )
                            val isDownloading = downloads?.currentChapterId == targetChapter.id ||
                                targetChapter.id in (downloads?.queuedChapterIds ?: emptySet())
                            UpdateRow(
                                manga = manga,
                                latestChapter = latestChapter,
                                targetChapter = targetChapter,
                                canDownload = canDownload,
                                isDownloading = isDownloading,
                                onDownload = { vm.downloadChapter(manga.id, targetChapter.id) },
                                onOpen = { onOpenReader(manga.id, targetChapter.id) },
                                onLongPress = { onOpenManga(manga.id) }
                            )
                        }
                    }

                    if (visibleUpdates.isNotEmpty()) {
                        item {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Sticker(
                                    "♡ ${visibleUpdates.count { !it.second.read }} unread",
                                    rotate = 2f,
                                    accent = Lilac
                                )
                            }
                        }
                    }
                }

                val totalListItems by remember { derivedStateOf { listState.layoutInfo.totalItemsCount } }
                val scrollFraction by remember {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val maxIdx = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
                        (listState.firstVisibleItemIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                    }
                }
                VerticalFastScroller(
                    fraction = scrollFraction,
                    visible = visibleUpdates.size >= 10 && totalListItems > 10,
                    bubbleLabel = "${(listState.firstVisibleItemIndex).coerceIn(1, visibleUpdates.size.coerceAtLeast(1))}/${visibleUpdates.size}",
                    onFractionChange = { f ->
                        val maxIdx = (totalListItems - 1).coerceAtLeast(0)
                        val target = (f * maxIdx).toInt().coerceIn(0, maxIdx)
                        scrollScope.launch { listState.scrollToItem(target) }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UpdateRow(
    manga: Manga,
    latestChapter: Chapter,
    targetChapter: Chapter,
    canDownload: Boolean,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val resolvedSource = rememberSourceLabel(manga.source)
    val chapterSubtitle = if (targetChapter.id != latestChapter.id) {
        "next: ${targetChapter.title} · latest: ${latestChapter.title}"
    } else {
        latestChapter.title
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.cardBg)
                .border(2.5.dp, palette.border, RoundedCornerShape(14.dp))
                .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp, 66.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(InkSoft)
                    .border(2.dp, palette.border, RoundedCornerShape(8.dp))
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
                if (manga.isNovel) {
                    Text(
                        "LN",
                        fontFamily = SilkscreenFamily,
                        fontSize = 6.sp,
                        color = Paper,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Ink.copy(alpha = 0.85f))
                            .border(1.dp, Lilac, RoundedCornerShape(4.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    manga.title,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    chapterSubtitle,
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "$resolvedSource · ${relativeTime(latestChapter.addedAt)}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Lilac,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!latestChapter.read || manga.unreadCount > 0) {
                val badgeLabel = if (manga.unreadCount > 1) "+${manga.unreadCount}" else "new"
                Text(
                    badgeLabel,
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Ink,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (!latestChapter.read) Lime else LocalAccent.current)
                        .border(1.5.dp, Ink, RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            if (canDownload) {
                IconButtonPixel(
                    icon = Icons.Default.Download,
                    contentDescription = "Download chapter",
                    accent = if (isDownloading) PinkHot else Mist,
                    size = 34.dp,
                    onClick = { if (!isDownloading) onDownload() }
                )
                Spacer(Modifier.width(5.dp))
            }
            IconButtonPixel(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Read chapter",
                accent = LocalAccent.current,
                size = 34.dp,
                onClick = onOpen
            )
        }
    }
}
