package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.components.sourceLabel
import com.kurizu.kizuna.ui.components.statusLabel
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.GaeguFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.Lime
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: PersistedState,
    mangaId: String,
    onBack: () -> Unit,
    onOpenReader: (String, String) -> Unit,
    onSearchTag: (String) -> Unit = {},
    onOpenWebView: (String, String) -> Unit = { _, _ -> },
    vm: KizunaViewModel
) {
    val manga = state.library.firstOrNull { it.id == mangaId }

    if (manga == null) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            ScreenHeader(title = "detail", subtitle = "not found", onBack = onBack)
            Spacer(Modifier.height(20.dp))
            EmptyState(
                title = "gone.exe",
                body = "That title isn't on your shelf anymore."
            ) {
                PixelButton("back to shelf", onClick = onBack)
            }
        }
        return
    }

    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }

    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val sorted = remember(manga.chapters, manga.chapterOrder) { manga.sortedChapters }
    val nextChapter = remember(manga) {
        manga.currentChapter?.takeIf { !it.read }
            ?: manga.nextChapter
            ?: manga.chapters.firstOrNull()
    }
    val undownloadedCount = remember(manga.chapters, manga.source) {
        manga.chapters.count { ch ->
            ch.pages.isEmpty() && ((manga.source == "mangadex" && ch.remoteId != null) || manga.source.startsWith("ext:"))
        }
    }
    val downloadedCount = remember(manga.chapters, manga.source) {
        if (manga.source == "local" || manga.source == "demo") 0
        else manga.chapters.count { it.pages.isNotEmpty() }
    }
    val activeDownload = downloads?.takeIf { it.mangaId == manga.id }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "manga.info",
                subtitle = sourceLabel(manga.source),
                onBack = onBack,
                actions = {
                    IconButtonPixel(
                        icon = Icons.Default.MoreVert,
                        contentDescription = "More actions",
                        accent = Mist,
                        onClick = { menuOpen = true }
                    )
                }
            )
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopEnd
            ) {
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { DetailMenuText("mark all chapters read") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, null, tint = Lime) },
                        onClick = {
                            menuOpen = false
                            vm.markAllRead(manga.id)
                        }
                    )
                    DropdownMenuItem(
                        text = { DetailMenuText("manage categories") },
                        leadingIcon = { Icon(Icons.Default.MenuBook, null, tint = Orchid) },
                        onClick = {
                            menuOpen = false
                            showCategories = true
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            DetailMenuText(
                                if (manga.chapterOrder == "desc") "chapters: oldest first"
                                else "chapters: newest first"
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Refresh, null, tint = Mist) },
                        onClick = {
                            menuOpen = false
                            vm.setChapterOrder(manga.id, if (manga.chapterOrder == "desc") "asc" else "desc")
                        }
                    )
                    if (undownloadedCount > 0 && activeDownload == null) {
                        DropdownMenuItem(
                            text = { DetailMenuText("download all ($undownloadedCount)") },
                            leadingIcon = { Icon(Icons.Default.Download, null, tint = Orchid) },
                            onClick = {
                                menuOpen = false
                                vm.downloadAllChapters(manga.id)
                            }
                        )
                    }
                    if (activeDownload != null) {
                        DropdownMenuItem(
                            text = { DetailMenuText("cancel downloads") },
                            leadingIcon = { Icon(Icons.Default.Close, null, tint = PinkHot) },
                            onClick = {
                                menuOpen = false
                                vm.cancelAllDownloads()
                            }
                        )
                    }
                    if (downloadedCount > 0) {
                        DropdownMenuItem(
                            text = { DetailMenuText("delete all downloads ($downloadedCount)") },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = PinkHot) },
                            onClick = {
                                menuOpen = false
                                vm.deleteAllMangaDownloads(manga.id)
                            }
                        )
                    }
                    if (manga.remoteId != null) {
                        DropdownMenuItem(
                            text = { DetailMenuText("open in webview") },
                            leadingIcon = { Icon(Icons.Default.Language, null, tint = Orchid) },
                            onClick = {
                                menuOpen = false
                                val url = vm.webUrlForManga(manga)
                                if (url != null) onOpenWebView(url, manga.title)
                            }
                        )
                        DropdownMenuItem(
                            text = { DetailMenuText("check for new chapters") },
                            leadingIcon = { Icon(Icons.Default.Refresh, null, tint = Lilac) },
                            onClick = {
                                menuOpen = false
                                vm.refreshRemote(manga.id)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { DetailMenuText("remove from shelf") },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = PinkHot) },
                        onClick = {
                            menuOpen = false
                            confirmDelete = true
                        }
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                if (manga.remoteId != null) vm.refreshRemote(manga.id)
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

        item { HeroCard(manga, state.categories, onSearchTag = onSearchTag) }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelButton(
                    text = if (manga.readCount == 0) "start reading" else "resume",
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.weight(1f)
                ) {
                    nextChapter?.let { onOpenReader(manga.id, it.id) }
                }
                if (activeDownload != null) {
                    IconButtonPixel(
                        icon = Icons.Default.Close,
                        contentDescription = "Cancel downloads",
                        accent = PinkHot,
                        size = 44.dp
                    ) {
                        vm.cancelAllDownloads()
                    }
                } else if (undownloadedCount > 0) {
                    IconButtonPixel(
                        icon = Icons.Default.Download,
                        contentDescription = "Download all chapters",
                        accent = Mist,
                        size = 44.dp
                    ) {
                        vm.downloadAllChapters(manga.id)
                    }
                }
            }
        }

        if (activeDownload != null) {
            item {
                val progress = if (activeDownload.totalChapters > 0) {
                    (activeDownload.completedChapters.toFloat() / activeDownload.totalChapters).coerceIn(0f, 1f)
                } else 0f
                WindowCard(
                    title = "download.sys",
                    badge = "${activeDownload.completedChapters}/${activeDownload.totalChapters}",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val palette = LocalKizunaPalette.current
                    Text(
                        buildString {
                            append("saving ${activeDownload.currentChapterTitle}")
                            if (activeDownload.totalPages > 0) {
                                append(" · ${activeDownload.currentPage}/${activeDownload.totalPages}p")
                            }
                        },
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = palette.cardText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    PixelProgress(progress, height = 10.dp)
                    Spacer(Modifier.height(8.dp))
                    PixelButton(
                        text = "cancel all downloads",
                        icon = Icons.Default.Close,
                        accent = PinkHot,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        vm.cancelAllDownloads()
                    }
                }
            }
        }

        item {
            WindowCard(
                title = "progress.sys",
                badge = "${manga.readCount}/${manga.chapters.size}",
                modifier = Modifier.fillMaxWidth()
            ) {
                PixelProgress(manga.progress, height = 14.dp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${manga.unreadCount} unread · ${manga.chapters.size} total",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = LocalKizunaPalette.current.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KizunaChip(
                        text = "mark all read",
                        selected = false,
                        onClick = { vm.markAllRead(manga.id) }
                    )
                }
            }
        }

        if (manga.description.isNotBlank()) {
            item {
                WindowCard(
                    title = "readme.txt",
                    badge = "synopsis",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        manga.description,
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = LocalKizunaPalette.current.cardTextSoft
                    )
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "chapters",
                    fontFamily = ChangoFamily,
                    fontSize = 24.sp,
                    color = Paper
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${sorted.size}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 9.sp,
                    color = Lilac
                )
                Spacer(Modifier.weight(1f))
                KizunaChip(
                    text = if (manga.chapterOrder == "desc") "newest ↑" else "oldest ↓",
                    selected = manga.chapterOrder == "desc",
                    onClick = {
                        vm.setChapterOrder(manga.id, if (manga.chapterOrder == "desc") "asc" else "desc")
                    }
                )
            }
        }

        itemsIndexed(sorted, key = { index, chapter -> "${chapter.id}#$index" }) { _, chapter ->
            val isActive = downloads?.currentChapterId == chapter.id
            val isQueued = chapter.id in (downloads?.queuedChapterIds ?: emptySet())
            ChapterRow(
                chapter = chapter,
                isDownloading = isActive,
                isQueued = isQueued,
                onOpen = { onOpenReader(manga.id, chapter.id) },
                onToggleRead = { vm.markRead(manga.id, chapter.id, !chapter.read) },
                onDownload = if (chapter.pages.isEmpty() && (
                        (manga.source == "mangadex" && chapter.remoteId != null) ||
                            manga.source.startsWith("ext:")
                    )
                ) {
                    { vm.downloadChapter(manga.id, chapter.id) }
                } else {
                    null
                },
                onCancelDownload = if (isActive || isQueued) {
                    { vm.cancelChapterDownload(chapter.id) }
                } else {
                    null
                }
            )
        }

                if (sorted.isEmpty()) {
                    item {
                        EmptyState(
                            title = "no chapters yet",
                            body = "This title has no readable chapters. Swipe down to refresh from the source."
                        )
                    }
                }

                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Sticker("♡ ${manga.title}", rotate = -2f, accent = Mist)
                    }
                }
            }
        }
    }

    if (showCategories) {
        val palette = LocalKizunaPalette.current
        AlertDialog(
            onDismissRequest = { showCategories = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = {
                Text("shelf categories", fontFamily = ChangoFamily, fontSize = 22.sp, color = palette.cardText)
            },
            text = {
                Column {
                    if (state.categories.isEmpty()) {
                        Text(
                            "No categories yet. Create them in Settings → Categories, then assign titles here.",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = palette.cardTextSoft
                        )
                    }
                    state.categories.forEach { category ->
                        val checked = category.id in manga.categoryIds
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.toggleCategory(manga.id, category.id, !checked)
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (checked) Lime else Lilac
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                category.name,
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = palette.cardText
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategories = false }) {
                    Text("done", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            }
        )
    }

    if (confirmDelete) {
        val palette = LocalKizunaPalette.current
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = {
                Text(
                    "remove from shelf?",
                    fontFamily = ChangoFamily,
                    fontSize = 22.sp,
                    color = palette.cardText
                )
            },
            text = {
                Text(
                    "This removes “${manga.title}”, its reading history, and any downloaded chapters from your shelf.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        vm.deleteManga(manga.id)
                        onBack()
                    }
                ) {
                    Text(
                        "delete",
                        fontFamily = SilkscreenFamily,
                        fontSize = 10.sp,
                        color = PinkHot
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(
                        "keep",
                        fontFamily = SilkscreenFamily,
                        fontSize = 10.sp,
                        color = palette.cardTextSoft
                    )
                }
            }
        )
    }
}

@Composable
private fun DetailMenuText(text: String) {
    Text(
        text,
        fontFamily = QuicksandFamily,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(
    manga: Manga,
    categories: List<com.kurizu.kizuna.data.Category>,
    onSearchTag: (String) -> Unit = {}
) {
    val palette = LocalKizunaPalette.current
    val categoryNames = manga.categoryIds.mapNotNull { id ->
        categories.firstOrNull { it.id == id }?.name
    }
    WindowCard(
        title = "manga.info",
        badge = statusLabel(manga.status),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row {
            Box(
                Modifier
                    .width(112.dp)
                    .aspectRatio(0.68f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(3.dp, palette.border, RoundedCornerShape(12.dp))
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    manga.title,
                    fontFamily = ChangoFamily,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    color = palette.cardText
                )
                if (manga.author.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "by ${manga.author}",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.cardTextSoft,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "${manga.chapters.size} chapters · ${manga.unreadCount} unread",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = palette.cardTextSoft
                )
                if (manga.publicationStatus.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        manga.publicationStatus.replaceFirstChar { it.uppercase() },
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = Orchid
                    )
                }
                if (categoryNames.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "shelf: ${categoryNames.joinToString(", ")}",
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = LocalAccent.current,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (manga.tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        manga.tags.take(10).forEach { tag ->
                            Text(
                                tag,
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Ink,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Mist)
                                    .border(1.5.dp, Ink, RoundedCornerShape(5.dp))
                                    .clickable { onSearchTag(tag) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterRow(
    chapter: Chapter,
    isDownloading: Boolean = false,
    isQueued: Boolean = false,
    onOpen: () -> Unit,
    onToggleRead: () -> Unit,
    onDownload: (() -> Unit)?,
    onCancelDownload: (() -> Unit)? = null
) {
    val palette = LocalKizunaPalette.current
    val offline = chapter.pages.isNotEmpty()
    val readDimAlpha = if (chapter.read) 0.52f else 1f
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .alpha(readDimAlpha)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 5.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (chapter.read) palette.cardBgDim else palette.cardBg)
                .border(2.5.dp, palette.border, RoundedCornerShape(12.dp))
                .combinedClickable(onClick = onOpen, onLongClick = onToggleRead)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (chapter.read) Lilac else LocalAccent.current)
                    .border(2.dp, palette.border, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    chapter.number.ifBlank { "ch" },
                    fontFamily = SilkscreenFamily,
                    fontSize = 9.sp,
                    color = Ink,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    chapter.title,
                    fontFamily = QuicksandFamily,
                    fontWeight = if (chapter.read) FontWeight.Medium else FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    color = if (chapter.read) palette.cardTextSoft else palette.cardText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append("${chapter.pageCount} pages · ${relativeTime(chapter.addedAt)}")
                        if (offline) append(" · offline")
                        if (isDownloading) append(" · downloading...")
                        else if (isQueued) append(" · queued")
                        if (chapter.started && !chapter.read) append(" · p.${chapter.lastPage + 1}")
                    },
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = if (offline && !chapter.read) Orchid else palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (chapter.started && !chapter.read && chapter.pageCount > 1) {
                    Spacer(Modifier.height(5.dp))
                    PixelProgress(chapter.progress, height = 6.dp)
                }
            }
            if (onCancelDownload != null) {
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.Close,
                    contentDescription = "Cancel download",
                    accent = if (isDownloading) PinkHot else Mist,
                    size = 32.dp,
                    onClick = onCancelDownload
                )
            } else if (onDownload != null) {
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.Download,
                    contentDescription = "Download chapter",
                    accent = Mist,
                    size = 32.dp,
                    onClick = onDownload
                )
            }
        }
    }
}
