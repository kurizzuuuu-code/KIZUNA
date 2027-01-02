package com.kurizu.kizuna.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.NovelIllustration
import com.kurizu.kizuna.SourceSearchResult
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.RecommendationEngine
import com.kurizu.kizuna.data.RemoteManga
import com.kurizu.kizuna.data.RemoteRecommendation
import com.kurizu.kizuna.data.ShelfRecommendation
import com.kurizu.kizuna.data.TrackerManager
import com.kurizu.kizuna.data.TrackerSearchResult
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.PixelTextField
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.VerticalFastScroller
import com.kurizu.kizuna.ui.components.WindowCard
import kotlinx.coroutines.launch
import com.kurizu.kizuna.ui.components.imageModel
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.components.rememberSourceLabel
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
    onOpenWriter: (String, String) -> Unit = { _, _ -> },
    onSearchTag: (String) -> Unit = {},
    onSearchQuery: (String) -> Unit = {},
    onOpenWebView: (String, String) -> Unit = { _, _ -> },
    onOpenManga: (String) -> Unit = {},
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
    var showMigrate by remember { mutableStateOf(false) }
    var showEditMetadata by remember { mutableStateOf(false) }
    var showTrackerDialog by remember { mutableStateOf(false) }
    var synopsisExpanded by remember(manga.id) { mutableStateOf(false) }
    var detailTab by remember(manga.id) { mutableStateOf("chapters") } // "chapters" or "gallery"
    var illustrations by remember(manga.id) { mutableStateOf<List<NovelIllustration>>(emptyList()) }
    var lightboxIdx by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val scrollScope = rememberCoroutineScope()

    // Similar-genre recommendations (on shelf + live online discover)
    val primaryGenres = remember(manga.id, manga.tags, manga.description) {
        RecommendationEngine.prioritizedGenres(manga)
    }
    val shelfRecs = remember(manga.id, manga.tags, manga.author, state.library) {
        RecommendationEngine.recommendFromShelf(manga, state.library, limit = 12)
    }
    var recTab by remember(manga.id) {
        mutableStateOf(if (shelfRecs.isNotEmpty()) "shelf" else "discover")
    }
    var onlineRecs by remember(manga.id) { mutableStateOf<List<RemoteRecommendation>>(emptyList()) }
    var onlineRecsLoading by remember(manga.id) { mutableStateOf(false) }
    var onlineRecsLoaded by remember(manga.id) { mutableStateOf(false) }
    var onlineRecsRetryTick by remember(manga.id) { mutableIntStateOf(0) }
    var selectedRemoteRec by remember { mutableStateOf<RemoteRecommendation?>(null) }
    var pendingRecAdd by remember { mutableStateOf<RemoteRecommendation?>(null) }

    LaunchedEffect(manga.id, recTab, onlineRecsRetryTick) {
        if (recTab == "discover" && (!onlineRecsLoaded || onlineRecsRetryTick > 0)) {
            onlineRecsLoading = true
            onlineRecs = vm.fetchSimilarOnline(manga, forceRefresh = onlineRecsRetryTick > 0)
            onlineRecsLoading = false
            onlineRecsLoaded = true
        }
    }

    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val sorted = remember(manga.chapters, manga.chapterOrder) { manga.sortedChapters }
    val nextChapter = remember(manga) {
        manga.currentChapter?.takeIf { !it.read }
            ?: manga.nextChapter
            ?: manga.chapters.firstOrNull()
    }
    val isStudio = manga.source == "studio"
    val isNovel = manga.source == "epub" || isStudio || manga.source.startsWith("novel:")
    LaunchedEffect(manga.id, manga.chapters, isNovel) {
        if (isNovel) {
            illustrations = vm.novelIllustrationsFor(manga.id)
        }
    }
    val undownloadedCount = remember(manga.chapters, manga.source) {
        manga.chapters.count { ch ->
            ch.pages.isEmpty() && (
                (manga.source == "mangadex" && ch.remoteId != null) ||
                    manga.source.startsWith("ext:") ||
                    (manga.source.startsWith("novel:") && ch.remoteId != null)
                )
        }
    }
    val downloadedCount = remember(manga.chapters, manga.source) {
        if (manga.source == "local" || manga.source == "demo" || manga.source == "epub" || manga.source == "studio") 0
        else manga.chapters.count { it.pages.isNotEmpty() }
    }
    val activeDownload = downloads?.takeIf { it.mangaId == manga.id }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButtonPixel(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    accent = Mist,
                    onClick = onBack
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    rememberSourceLabel(manga.source),
                    fontFamily = SilkscreenFamily,
                    fontSize = 9.sp,
                    color = Lilac,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButtonPixel(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "More actions",
                    accent = Mist,
                    onClick = { menuOpen = true }
                )
            }
            Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopEnd
            ) {
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    if (isStudio) {
                        DropdownMenuItem(
                            text = { DetailMenuText("new chapter") },
                            leadingIcon = { Icon(Icons.Default.Add, null, tint = Orchid) },
                            onClick = {
                                menuOpen = false
                                vm.createStudioChapter(manga.id) { newId -> onOpenWriter(manga.id, newId) }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { DetailMenuText("mark all chapters read") },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, null, tint = Lime) },
                        onClick = {
                            menuOpen = false
                            vm.markAllRead(manga.id)
                        }
                    )
                    DropdownMenuItem(
                        text = { DetailMenuText("edit cover & info") },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = LocalAccent.current) },
                        onClick = {
                            menuOpen = false
                            showEditMetadata = true
                        }
                    )
                    DropdownMenuItem(
                        text = { DetailMenuText("track (AniList / MAL)") },
                        leadingIcon = { Icon(Icons.Default.Sync, null, tint = Lime) },
                        onClick = {
                            menuOpen = false
                            showTrackerDialog = true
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
                        DropdownMenuItem(
                            text = { DetailMenuText("migrate to another source") },
                            leadingIcon = { Icon(Icons.Default.SwapHoriz, null, tint = LocalAccent.current) },
                            onClick = {
                                menuOpen = false
                                showMigrate = true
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
            Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 22.dp, top = 0.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

        item {
            HeroCard(
                manga = manga,
                categories = state.categories,
                onSearchTag = onSearchTag,
                onSearchQuery = onSearchQuery,
                onEditCover = { showEditMetadata = true },
                onOpenTrackers = { showTrackerDialog = true }
            )
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isStudio) {
                    PixelButton(
                        text = "write",
                        icon = Icons.Default.Edit,
                        modifier = Modifier.weight(1f)
                    ) {
                        val target = manga.readingOrderChapters.lastOrNull()
                        if (target != null) {
                            onOpenWriter(manga.id, target.id)
                        } else {
                            vm.createStudioChapter(manga.id) { newId -> onOpenWriter(manga.id, newId) }
                        }
                    }
                    PixelButton(
                        text = "read",
                        icon = Icons.Default.PlayArrow,
                        accent = Mist,
                        modifier = Modifier.weight(1f)
                    ) {
                        nextChapter?.let { onOpenReader(manga.id, it.id) }
                    }
                    IconButtonPixel(
                        icon = Icons.Default.Add,
                        contentDescription = "New chapter",
                        accent = Mist,
                        size = 44.dp
                    ) {
                        vm.createStudioChapter(manga.id) { newId -> onOpenWriter(manga.id, newId) }
                    }
                } else {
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
                val palette = LocalKizunaPalette.current
                WindowCard(
                    title = "readme.txt",
                    badge = if (synopsisExpanded) "synopsis" else "hidden",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { synopsisExpanded = !synopsisExpanded }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (synopsisExpanded) "hide synopsis" else "show synopsis",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = LocalAccent.current,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (synopsisExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (synopsisExpanded) "Hide synopsis" else "Show synopsis",
                            tint = palette.cardTextSoft,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    AnimatedVisibility(visible = synopsisExpanded) {
                        Text(
                            manga.description,
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = palette.cardTextSoft,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        if (shelfRecs.isNotEmpty() || primaryGenres.isNotEmpty() || manga.remoteId != null) {
            item {
                SimilarRecommendationsCard(
                    isNovel = isNovel,
                    sourceDisplayName = rememberSourceLabel(manga.source),
                    primaryGenres = primaryGenres,
                    recTab = recTab,
                    shelfRecs = shelfRecs,
                    onlineRecs = onlineRecs,
                    onlineLoading = onlineRecsLoading,
                    onSelectTab = { recTab = it },
                    onRefreshOnline = { onlineRecsRetryTick++ },
                    onOpenShelfManga = onOpenManga,
                    onSelectOnlineRec = { selectedRemoteRec = it },
                    onSearchGenre = onSearchTag
                )
            }
        }

        item {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                if (isNovel) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KizunaChip(
                            text = "chapters (${sorted.size})",
                            selected = detailTab == "chapters"
                        ) { detailTab = "chapters" }
                        KizunaChip(
                            text = "gallery (${illustrations.size})",
                            selected = detailTab == "gallery"
                        ) { detailTab = "gallery" }
                        Spacer(Modifier.weight(1f))
                        if (detailTab == "chapters") {
                            KizunaChip(
                                text = if (manga.chapterOrder == "desc") "newest ↑" else "oldest ↓",
                                selected = manga.chapterOrder == "desc",
                                onClick = {
                                    vm.setChapterOrder(manga.id, if (manga.chapterOrder == "desc") "asc" else "desc")
                                }
                            )
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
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
            }
        }

        if (isNovel && detailTab == "gallery") {
            if (illustrations.isEmpty()) {
                item {
                    EmptyState(
                        title = "no illustrations yet",
                        body = "Open or download chapters that contain artwork—or insert images in the Novel Writer—and every illustration will appear here."
                    )
                }
            } else {
                val rows = illustrations.chunked(2)
                itemsIndexed(rows, key = { idx, _ -> "gal#$idx" }) { rowIdx, pair ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEachIndexed { colIdx, ill ->
                            val globalIdx = rowIdx * 2 + colIdx
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(0.72f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(InkSoft)
                                    .border(2.5.dp, Ink, RoundedCornerShape(12.dp))
                                    .clickable { lightboxIdx = globalIdx }
                            ) {
                                CoverArt(ill.src, Modifier.fillMaxSize(), ill.chapterTitle)
                                Text(
                                    "ch ${ill.chapterNumber.ifBlank { "?" }}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = Ink,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(LocalAccent.current)
                                        .border(1.5.dp, Ink, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
        itemsIndexed(sorted, key = { index, chapter -> "${chapter.id}#$index" }) { _, chapter ->
            val isActive = downloads?.currentChapterId == chapter.id
            val isQueued = chapter.id in (downloads?.queuedChapterIds ?: emptySet())
            ChapterRow(
                chapter = chapter,
                isNovel = isNovel,
                isDownloading = isActive,
                isQueued = isQueued,
                onOpen = { onOpenReader(manga.id, chapter.id) },
                onToggleRead = { vm.markRead(manga.id, chapter.id, !chapter.read) },
                onDownload = if (chapter.pages.isEmpty() && (
                        (manga.source == "mangadex" && chapter.remoteId != null) ||
                            manga.source.startsWith("ext:") ||
                            (manga.source.startsWith("novel:") && chapter.remoteId != null)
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
                },
                onEdit = if (isStudio) {
                    { onOpenWriter(manga.id, chapter.id) }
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

            // Fast-scroll vertical slider for long chapter lists
            val totalListItems by remember { derivedStateOf { listState.layoutInfo.totalItemsCount } }
            val scrollFraction by remember {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val maxIdx = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
                    (listState.firstVisibleItemIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                }
            }
            val headerItemCount = remember(manga.description, activeDownload, shelfRecs.size, primaryGenres.size, manga.remoteId) {
                var c = 4 // hero, actions, progress, chapter header
                if (activeDownload != null) c++
                if (manga.description.isNotBlank()) c++
                if (shelfRecs.isNotEmpty() || primaryGenres.isNotEmpty() || manga.remoteId != null) c++
                c
            }
            val fastScrollLabel by remember(sorted, headerItemCount, detailTab) {
                derivedStateOf {
                    val idx = listState.firstVisibleItemIndex
                    if (detailTab != "chapters" || idx < headerItemCount) {
                        "top"
                    } else {
                        val ch = sorted.getOrNull(idx - headerItemCount)
                        when {
                            ch == null -> "${sorted.size}/${sorted.size}"
                            ch.number.isNotBlank() -> "ch ${ch.number}"
                            else -> ch.title.take(14)
                        }
                    }
                }
            }
            VerticalFastScroller(
                fraction = scrollFraction,
                visible = totalListItems > 8,
                bubbleLabel = fastScrollLabel,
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

    selectedRemoteRec?.let { rec ->
        RemoteDetailDialog(
            item = rec.item,
            sourceId = rec.sourceId,
            badge = rec.sourceName,
            vm = vm,
            onDismiss = { selectedRemoteRec = null },
            onOpenReader = onOpenReader,
            onOpenWebView = onOpenWebView,
            onAdd = {
                selectedRemoteRec = null
                if (state.settings.askCategoryOnAdd) {
                    pendingRecAdd = rec
                } else {
                    val cats = vm.resolveDefaultCategoriesForAdd(rec.sourceId.startsWith("novel:"))
                    when {
                        rec.sourceId == "mangadex" ->
                            vm.addRemote(rec.item, cats) { id -> onOpenManga(id) }
                        rec.sourceId.startsWith("novel:") ->
                            vm.addNovelManga(rec.sourceId, rec.item, cats) { id -> onOpenManga(id) }
                        rec.sourceId.startsWith("ext:") -> {
                            val sid = rec.sourceId.removePrefix("ext:").toLongOrNull()
                            if (sid != null) {
                                vm.addExtensionManga(sid, rec.item, cats) { id -> onOpenManga(id) }
                            }
                        }
                    }
                }
            }
        )
    }

    pendingRecAdd?.let { rec ->
        val recIsNovel = rec.sourceId.startsWith("novel:")
        AddToShelfCategoryDialog(
            titleLabel = rec.item.title,
            categories = state.categories.sortedBy { it.order },
            suggestManga = !recIsNovel,
            suggestNovel = recIsNovel,
            onCreateCategory = { name, onCreated -> vm.addCategory(name, onCreated) },
            onConfirm = { chosenCatIds ->
                pendingRecAdd = null
                when {
                    rec.sourceId == "mangadex" ->
                        vm.addRemote(rec.item, chosenCatIds) { id -> onOpenManga(id) }
                    rec.sourceId.startsWith("novel:") ->
                        vm.addNovelManga(rec.sourceId, rec.item, chosenCatIds) { id -> onOpenManga(id) }
                    rec.sourceId.startsWith("ext:") -> {
                        val sid = rec.sourceId.removePrefix("ext:").toLongOrNull()
                        if (sid != null) {
                            vm.addExtensionManga(sid, rec.item, chosenCatIds) { id -> onOpenManga(id) }
                        }
                    }
                }
            },
            onDismiss = { pendingRecAdd = null }
        )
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

    lightboxIdx?.let { idx ->
        val item = illustrations.getOrNull(idx)
        if (item != null) {
            val ctx = LocalContext.current
            var scale by remember(item.src) { mutableFloatStateOf(1f) }
            var offset by remember(item.src) { mutableStateOf(Offset.Zero) }
            Dialog(
                onDismissRequest = { lightboxIdx = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.96f))
                        .pointerInput(item.src) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.4f
                                    }
                                }
                            )
                        }
                        .pointerInput(item.src) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f || scale > 1f) {
                                        scale = (scale * zoom).coerceIn(1f, 4f)
                                        if (scale > 1f) {
                                            offset = Offset(
                                                (offset.x + pan.x).coerceIn(-600f, 600f),
                                                (offset.y + pan.y).coerceIn(-800f, 800f)
                                            )
                                        } else {
                                            offset = Offset.Zero
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                ) {
                    val lightboxRequest = remember(item.src) {
                        val data: Any = when {
                            item.src.startsWith("asset:") -> "file:///android_asset/" + item.src.removePrefix("asset:")
                            item.src.startsWith("http") -> item.src
                            item.src.isBlank() -> ""
                            else -> java.io.File(item.src)
                        }
                        coil.request.ImageRequest.Builder(ctx)
                            .data(data)
                            .size(coil.size.Size(coil.size.Dimension(3072), coil.size.Dimension(4096)))
                            .scale(coil.size.Scale.FIT)
                            .allowHardware(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = lightboxRequest,
                        contentDescription = item.chapterTitle,
                        contentScale = ContentScale.Fit,
                        filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.chapterTitle,
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Paper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "illustration ${idx + 1} of ${illustrations.size}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Lilac
                            )
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            accent = Mist,
                            onClick = { lightboxIdx = null }
                        )
                    }
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (idx > 0) {
                            IconButtonPixel(
                                icon = Icons.Default.ChevronLeft,
                                contentDescription = "Previous illustration",
                                accent = Mist,
                                onClick = { lightboxIdx = idx - 1 }
                            )
                        }
                        PixelButton(
                            text = "open chapter",
                            modifier = Modifier.weight(1f)
                        ) {
                            lightboxIdx = null
                            onOpenReader(manga.id, item.chapterId)
                        }
                        if (idx < illustrations.lastIndex) {
                            IconButtonPixel(
                                icon = Icons.Default.ChevronRight,
                                contentDescription = "Next illustration",
                                accent = LocalAccent.current,
                                onClick = { lightboxIdx = idx + 1 }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMigrate) {
        MigrateSourceDialog(
            manga = manga,
            vm = vm,
            onDismiss = { showMigrate = false }
        )
    }

    if (showEditMetadata) {
        EditMetadataDialog(
            manga = manga,
            vm = vm,
            onDismiss = { showEditMetadata = false }
        )
    }

    if (showTrackerDialog) {
        TrackerBindDialog(
            manga = manga,
            settings = state.settings,
            vm = vm,
            onDismiss = { showTrackerDialog = false }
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
    onSearchTag: (String) -> Unit = {},
    onSearchQuery: (String) -> Unit = {},
    onEditCover: () -> Unit = {},
    onOpenTrackers: () -> Unit = {}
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
                    .clickable(onClick = onEditCover)
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Ink.copy(alpha = 0.78f))
                        .border(1.dp, Lilac, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Edit, "Edit cover", tint = Paper, modifier = Modifier.size(12.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    manga.title,
                    fontFamily = ChangoFamily,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    color = palette.cardText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSearchQuery(manga.title) }
                )
                if (manga.aniListId > 0 || manga.malId > 0) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.clickable(onClick = onOpenTrackers)
                    ) {
                        if (manga.aniListId > 0) {
                            Text(
                                "AL · Ch ${manga.aniListProgress}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Lime)
                                    .border(1.dp, Ink, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        if (manga.malId > 0) {
                            Text(
                                "MAL · Ch ${manga.malProgress}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Mist)
                                    .border(1.dp, Ink, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (manga.author.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "by ${manga.author}",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.cardTextSoft,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSearchQuery(manga.author) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "source: ${rememberSourceLabel(manga.source)}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = LocalAccent.current,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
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
    isNovel: Boolean = false,
    isDownloading: Boolean = false,
    isQueued: Boolean = false,
    onOpen: () -> Unit,
    onToggleRead: () -> Unit,
    onDownload: (() -> Unit)?,
    onCancelDownload: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null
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
                        if (isNovel) {
                            append(if (offline) "offline" else "online")
                            append(" · ${relativeTime(chapter.addedAt)}")
                        } else {
                            append("${chapter.pageCount} pages · ${relativeTime(chapter.addedAt)}")
                            if (offline) append(" · offline")
                        }
                        if (isDownloading) append(" · downloading...")
                        else if (isQueued) append(" · queued")
                        if (!isNovel && chapter.started && !chapter.read) append(" · p.${chapter.lastPage + 1}")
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
            } else if (onEdit != null) {
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.Edit,
                    contentDescription = "Edit chapter",
                    accent = Mist,
                    size = 32.dp,
                    onClick = onEdit
                )
            }
        }
    }
}

@Composable
private fun MigrateSourceDialog(
    manga: Manga,
    vm: KizunaViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    var query by remember { mutableStateOf(manga.title) }
    var searchTick by remember { mutableStateOf(0) }
    var searching by remember { mutableStateOf(true) }
    var results by remember { mutableStateOf<List<SourceSearchResult>>(emptyList()) }
    var pendingTarget by remember { mutableStateOf<Pair<SourceSearchResult, RemoteManga>?>(null) }

    LaunchedEffect(searchTick) {
        searching = true
        results = vm.searchMigrationSources(manga, query)
        searching = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "migrate.source",
                badge = if (manga.isNovel) "novels" else "manga",
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    "Search other sources for “${manga.title}”. Your read chapters, status, and categories will be kept.",
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "title to search...",
                        leadingIcon = Icons.Default.Search,
                        modifier = Modifier.weight(1f),
                        onDone = { searchTick++ }
                    )
                    Spacer(Modifier.width(8.dp))
                    PixelButton("go") { searchTick++ }
                }
                Spacer(Modifier.height(12.dp))
                when {
                    searching -> {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            KizunaLoadingMascot(size = 76.dp, showBar = true)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "scanning other sources...",
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = palette.cardTextSoft
                            )
                        }
                    }
                    results.isEmpty() -> {
                        Text(
                            "No matches found in other sources. Try shortening the title above and tap GO.",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            color = palette.cardTextSoft,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    else -> {
                        val flat = remember(results) {
                            results.flatMap { res -> res.items.take(4).map { res to it } }
                        }
                        LazyColumn(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(flat, key = { (res, item) -> "${res.sourceId}:${item.id}" }) { (res, item) ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.chipBg)
                                        .border(2.dp, palette.border, RoundedCornerShape(10.dp))
                                        .clickable { pendingTarget = res to item }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .width(42.dp)
                                            .aspectRatio(0.7f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                                    ) {
                                        CoverArt(item.coverUrl, Modifier.fillMaxSize(), item.title)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.title,
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = palette.cardText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            res.sourceName,
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 7.sp,
                                            color = Orchid
                                        )
                                    }
                                    Icon(Icons.Default.SwapHoriz, null, tint = PinkHot, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PixelButton("close", accent = Mist, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }

    pendingTarget?.let { (res, item) ->
        AlertDialog(
            onDismissRequest = { pendingTarget = null },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = {
                Text("migrate to ${res.sourceName}?", fontFamily = ChangoFamily, fontSize = 19.sp, color = palette.cardText)
            },
            text = {
                Text(
                    "Replace the source for “${manga.title}” with “${item.title}” from ${res.sourceName}? Your read chapters and categories will be transferred automatically.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingTarget = null
                        onDismiss()
                        vm.migrateManga(manga.id, res.sourceId, item)
                    }
                ) {
                    Text("migrate", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTarget = null }) {
                    Text("cancel", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
}

@Composable
private fun SimilarRecommendationsCard(
    isNovel: Boolean,
    sourceDisplayName: String,
    primaryGenres: List<String>,
    recTab: String,
    shelfRecs: List<ShelfRecommendation>,
    onlineRecs: List<RemoteRecommendation>,
    onlineLoading: Boolean,
    onSelectTab: (String) -> Unit,
    onRefreshOnline: () -> Unit,
    onOpenShelfManga: (String) -> Unit,
    onSelectOnlineRec: (RemoteRecommendation) -> Unit,
    onSearchGenre: (String) -> Unit
) {
    val palette = LocalKizunaPalette.current
    val badgeText = primaryGenres.take(2).joinToString(" · ").ifBlank {
        if (isNovel) "novels" else "manga"
    }

    WindowCard(
        title = "similar.rec",
        badge = badgeText.take(22),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KizunaChip(
                text = "on shelf (${shelfRecs.size})",
                selected = recTab == "shelf"
            ) { onSelectTab("shelf") }
            KizunaChip(
                text = "discover",
                selected = recTab == "discover"
            ) { onSelectTab("discover") }
            Spacer(Modifier.weight(1f))
            primaryGenres.firstOrNull()?.let { topGenre ->
                KizunaChip(
                    text = "more",
                    selected = false
                ) { onSearchGenre(topGenre) }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (recTab == "shelf") {
            if (shelfRecs.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "No other titles on your shelf share these genres yet.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KizunaChip(text = "discover online", selected = true) {
                        onSelectTab("discover")
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 2.dp)
                ) {
                    items(shelfRecs, key = { it.manga.id }) { rec ->
                        val recIsNovel = RecommendationEngine.isNovel(rec.manga)
                        val recSource = rememberSourceLabel(rec.manga.source)
                        val matchPill = when {
                            rec.sameAuthor && rec.sharedGenres.isEmpty() -> "author"
                            rec.sharedGenres.size >= 2 -> "${rec.sharedGenres.size} tags"
                            rec.sharedGenres.size == 1 -> rec.sharedGenres.first().take(11).lowercase()
                            else -> "similar"
                        }
                        val subLabel = buildString {
                            append(recSource)
                            if (rec.sharedGenres.isNotEmpty()) {
                                append(" · ")
                                append(rec.sharedGenres.first())
                            } else if (rec.sameAuthor) {
                                append(" · same author")
                            }
                        }
                        RecommendationPosterCard(
                            cover = rec.manga.cover,
                            title = rec.manga.title,
                            subtitle = subLabel,
                            badge = matchPill,
                            isNovel = recIsNovel,
                            onClick = { onOpenShelfManga(rec.manga.id) }
                        )
                    }
                }
            }
        } else {
            when {
                onlineLoading -> {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        KizunaLoadingMascot(size = 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "finding similar on ${sourceDisplayName.lowercase()}...",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardTextSoft
                        )
                    }
                }
                onlineRecs.isEmpty() -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Couldn't fetch similar titles from $sourceDisplayName right now.",
                            fontFamily = QuicksandFamily,
                            fontSize = 12.sp,
                            color = palette.cardTextSoft,
                            modifier = Modifier.weight(1f)
                        )
                        KizunaChip(text = "retry", selected = false, onClick = onRefreshOnline)
                    }
                }
                else -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 2.dp)
                    ) {
                        items(onlineRecs, key = { "${it.sourceId}:${it.item.id}" }) { rec ->
                            val matchBadge = when {
                                rec.sameAuthor && rec.matchedGenres.isEmpty() -> "author"
                                rec.matchedGenres.size >= 2 -> "${rec.matchedGenres.size} genres"
                                rec.matchedGenres.size == 1 -> rec.matchedGenres.first().take(11).lowercase()
                                else -> "similar"
                            }
                            val subText = buildString {
                                append(rec.sourceName)
                                if (rec.matchedGenres.isNotEmpty()) {
                                    append(" · ")
                                    append(rec.matchedGenres.take(2).joinToString(", "))
                                } else if (rec.sameAuthor) {
                                    append(" · same author")
                                }
                            }
                            RecommendationPosterCard(
                                cover = rec.item.coverUrl,
                                title = rec.item.title,
                                subtitle = subText,
                                badge = matchBadge,
                                isNovel = rec.sourceId.startsWith("novel:"),
                                onClick = { onSelectOnlineRec(rec) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationPosterCard(
    cover: String,
    title: String,
    subtitle: String,
    badge: String,
    isNovel: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Column(
        modifier = Modifier
            .width(104.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(10.dp))
                .background(InkSoft)
                .border(2.dp, palette.border, RoundedCornerShape(10.dp))
        ) {
            CoverArt(cover, Modifier.fillMaxSize(), title)
            if (badge.isNotBlank()) {
                Text(
                    badge,
                    fontFamily = SilkscreenFamily,
                    fontSize = 6.sp,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LocalAccent.current.copy(alpha = 0.94f))
                        .border(1.dp, Ink, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
            if (isNovel) {
                Text(
                    "LN",
                    fontFamily = SilkscreenFamily,
                    fontSize = 6.sp,
                    color = Paper,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Ink.copy(alpha = 0.85f))
                        .border(1.dp, Lilac, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            title,
            fontFamily = QuicksandFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = palette.cardText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                fontFamily = QuicksandFamily,
                fontSize = 9.sp,
                lineHeight = 12.sp,
                color = palette.cardTextSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EditMetadataDialog(
    manga: Manga,
    vm: KizunaViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    var titleDraft by remember(manga.id) { mutableStateOf(manga.title) }
    var authorDraft by remember(manga.id) { mutableStateOf(manga.author) }
    var descDraft by remember(manga.id) { mutableStateOf(manga.description) }
    var tagsDraft by remember(manga.id) { mutableStateOf(manga.tags.joinToString(", ")) }
    var coverUrlDraft by remember(manga.id) { mutableStateOf(if (manga.cover.startsWith("http")) manga.cover else "") }
    var pickedCoverUri by remember(manga.id) { mutableStateOf<Uri?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            pickedCoverUri = uri
            coverUrlDraft = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "edit.meta",
                badge = "cover & info",
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .width(74.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(InkSoft)
                                .border(2.dp, palette.border, RoundedCornerShape(10.dp))
                        ) {
                            if (pickedCoverUri != null) {
                                AsyncImage(
                                    model = pickedCoverUri,
                                    contentDescription = "New cover",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                CoverArt(
                                    coverUrlDraft.trim().ifBlank { manga.cover },
                                    Modifier.fillMaxSize(),
                                    titleDraft
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelButton(
                                text = "pick from gallery",
                                icon = Icons.Default.Image,
                                accent = Mist,
                                modifier = Modifier.fillMaxWidth()
                            ) { coverPicker.launch("image/*") }
                            PixelTextField(
                                value = coverUrlDraft,
                                onValueChange = {
                                    coverUrlDraft = it
                                    if (it.isNotBlank()) pickedCoverUri = null
                                },
                                placeholder = "or paste cover image URL...",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Text("title", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    PixelTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        placeholder = "Title",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("author", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    PixelTextField(
                        value = authorDraft,
                        onValueChange = { authorDraft = it },
                        placeholder = "Author",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("genres / tags (comma separated)", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    PixelTextField(
                        value = tagsDraft,
                        onValueChange = { tagsDraft = it },
                        placeholder = "Action, Fantasy, Romance",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("synopsis", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    PixelTextField(
                        value = descDraft,
                        onValueChange = { descDraft = it },
                        placeholder = "Synopsis...",
                        singleLine = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton(
                            text = "cancel",
                            accent = Mist,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss
                        )
                        PixelButton(
                            text = "save",
                            modifier = Modifier.weight(1f)
                        ) {
                            val parsedTags = tagsDraft.split(',').map { it.trim() }.filter { it.isNotBlank() }
                            vm.updateMangaMetadata(
                                mangaId = manga.id,
                                title = titleDraft,
                                author = authorDraft,
                                description = descDraft,
                                tags = parsedTags,
                                coverUrl = coverUrlDraft,
                                pickedCoverUri = pickedCoverUri
                            )
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerBindDialog(
    manga: Manga,
    settings: com.kurizu.kizuna.data.Settings,
    vm: KizunaViewModel,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val scope = rememberCoroutineScope()
    var service by remember {
        mutableStateOf(
            if (settings.malToken.isNotBlank() && settings.aniListToken.isBlank()) {
                TrackerManager.SERVICE_MAL
            } else {
                TrackerManager.SERVICE_ANILIST
            }
        )
    }
    var query by remember(manga.id) { mutableStateOf(manga.title) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var results by remember(service) { mutableStateOf<List<TrackerSearchResult>>(emptyList()) }

    fun runSearch() {
        val q = query.trim()
        if (q.isBlank()) return
        scope.launch {
            searching = true
            error = null
            vm.searchTracker(service, q, manga.isNovel)
                .onSuccess { results = it }
                .onFailure { error = it.message ?: "Tracker search failed." }
            searching = false
        }
    }

    LaunchedEffect(service) {
        if (service == TrackerManager.SERVICE_ANILIST || settings.malToken.isNotBlank() || settings.malClientId.isNotBlank()) {
            runSearch()
        }
    }

    val linkedId = if (service == TrackerManager.SERVICE_MAL) manga.malId else manga.aniListId
    val linkedTitle = if (service == TrackerManager.SERVICE_MAL) manga.malTitle else manga.aniListTitle
    val linkedProgress = if (service == TrackerManager.SERVICE_MAL) manga.malProgress else manga.aniListProgress
    val isConnected = if (service == TrackerManager.SERVICE_MAL) settings.malToken.isNotBlank() else settings.aniListToken.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "tracker.sync",
                badge = if (linkedId > 0) "linked" else "unlinked",
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KizunaChip(
                            text = if (manga.aniListId > 0) "AniList ✓" else "AniList",
                            selected = service == TrackerManager.SERVICE_ANILIST
                        ) { service = TrackerManager.SERVICE_ANILIST }
                        KizunaChip(
                            text = if (manga.malId > 0) "MyAnimeList ✓" else "MyAnimeList",
                            selected = service == TrackerManager.SERVICE_MAL
                        ) { service = TrackerManager.SERVICE_MAL }
                    }

                    if (!isConnected) {
                        Text(
                            if (service == TrackerManager.SERVICE_MAL) {
                                "Connect your MyAnimeList account in Settings -> Tracking to search & sync."
                            } else {
                                "You can search & link AniList now; connect your token in Settings -> Tracking to push progress."
                            },
                            fontFamily = QuicksandFamily,
                            fontSize = 11.sp,
                            color = PinkHot
                        )
                    }

                    if (linkedId > 0) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.cardBgDim)
                                .border(2.dp, palette.border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    linkedTitle.ifBlank { "#$linkedId" },
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.cardText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "synced: Ch $linkedProgress · id #$linkedId",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = Orchid
                                )
                            }
                            KizunaChip(text = "sync", selected = true) {
                                vm.syncMangaTrackers(manga.id, silent = false)
                            }
                            Spacer(Modifier.width(6.dp))
                            KizunaChip(text = "unlink", selected = false) {
                                vm.unbindTracker(manga.id, service)
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "Search title...",
                            modifier = Modifier.weight(1f)
                        )
                        IconButtonPixel(
                            icon = Icons.Default.Search,
                            contentDescription = "Search tracker",
                            accent = LocalAccent.current
                        ) { runSearch() }
                    }

                    if (error != null) {
                        Text(error.orEmpty(), fontFamily = QuicksandFamily, fontSize = 12.sp, color = PinkHot)
                    }

                    if (searching) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KizunaLoadingMascot(size = 44.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("searching...", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        }
                    } else if (results.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(results, key = { "${it.service}:${it.remoteId}" }) { item ->
                                val isLinked = item.remoteId == linkedId
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isLinked) LocalAccent.current.copy(alpha = 0.2f) else palette.cardBgDim)
                                        .border(
                                            if (isLinked) 2.5.dp else 1.5.dp,
                                            if (isLinked) PinkHot else palette.border,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { vm.bindTracker(manga.id, item) }
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(38.dp, 54.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(InkSoft)
                                            .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                                    ) {
                                        CoverArt(item.coverUrl, Modifier.fillMaxSize(), item.title)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.title,
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = palette.cardText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                item.subtitle,
                                                fontFamily = SilkscreenFamily,
                                                fontSize = 7.sp,
                                                color = palette.cardTextSoft,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    KizunaChip(
                                        text = if (isLinked) "linked" else "link",
                                        selected = isLinked
                                    ) { vm.bindTracker(manga.id, item) }
                                }
                            }
                        }
                    }

                    PixelButton("close", accent = Mist, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
            }
        }
    }
}
