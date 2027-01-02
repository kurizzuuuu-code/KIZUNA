package com.kurizu.kizuna.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.AutoCropBordersTransformation
import com.kurizu.kizuna.data.Bookmark
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PageTileRequest
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.data.TallImageTiling
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.imageModel
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Night
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.Pink
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    mangaId: String,
    chapterId: String,
    state: PersistedState,
    vm: KizunaViewModel,
    onBack: () -> Unit,
    onOpenReader: (String, String) -> Unit = { _, _ -> },
    onOpenWriter: (String, String) -> Unit = { _, _ -> }
) {
    val previewManga by vm.previewManga.collectAsStateWithLifecycle()
    val manga = state.library.firstOrNull { it.id == mangaId }
        ?: previewManga?.takeIf { it.id == mangaId }
    val chapter = manga?.chapters?.firstOrNull { it.id == chapterId }
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(state.settings.readerFullscreen) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (state.settings.readerFullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
    }

    DisposableEffect(state.settings.keepScreenOn) {
        view.keepScreenOn = state.settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    if (manga == null || chapter == null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Night),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "reader.err",
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    "That chapter isn't available anymore.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = LocalKizunaPalette.current.cardText
                )
                Spacer(Modifier.height(12.dp))
                PixelButton("go back", onClick = onBack)
            }
        }
        return
    }

    if (manga.source == "epub" || manga.source == "studio" || manga.source.startsWith("novel:")) {
        NovelReaderScreen(
            manga = manga,
            chapter = chapter,
            settings = state.settings,
            bookmarks = state.bookmarks,
            vm = vm,
            onBack = onBack,
            onOpenReader = onOpenReader,
            onEditChapter = if (manga.source == "studio") {
                { activeChId -> onOpenWriter(manga.id, activeChId) }
            } else null
        )
        return
    }

    var pages by remember(mangaId, chapterId) { mutableStateOf(chapter.pages) }
    var loading by remember(mangaId, chapterId) { mutableStateOf(chapter.pages.isEmpty()) }
    var error by remember(mangaId, chapterId) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val prefetched by vm.prefetchedPages.collectAsStateWithLifecycle()

    LaunchedEffect(mangaId, chapterId, retry) {
        if (pages.isNotEmpty()) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        vm.pagesFor(mangaId, chapterId)
            .onSuccess { pages = it }
            .onFailure { error = vm.friendlyError(it) }
        loading = false
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Night)
    ) {
        when {
            loading -> {
                Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    KizunaLoadingMascot(size = 96.dp, showBar = true)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "loading pages...",
                        fontFamily = SilkscreenFamily,
                        fontSize = 9.sp,
                        color = Lilac
                    )
                }
            }

            error != null -> {
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    WindowCard(title = "net.error", badge = "oops") {
                        Text(
                            error.orEmpty(),
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = LocalKizunaPalette.current.cardText
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelButton("retry", onClick = { retry++ })
                            PixelButton("back", accent = Mist, onClick = onBack)
                        }
                    }
                }
            }

            else -> {
                ReaderBody(
                    manga = manga,
                    chapter = chapter,
                    pages = pages,
                    prefetched = prefetched,
                    settings = state.settings,
                    bookmarks = state.bookmarks,
                    onBack = onBack,
                    onOpenReader = onOpenReader,
                    onToggleBookmark = { cId, page ->
                        vm.toggleBookmark(mangaId, cId, page, "Page ${page + 1}")
                    },
                    onLoadChapterPages = { targetChapterId -> vm.pagesFor(mangaId, targetChapterId) },
                    onProgress = { cId, page, totalPages, markRead ->
                        vm.saveProgress(mangaId, cId, page, totalPages, markRead)
                    },
                    onToggleMode = {
                        vm.updateSettings {
                            it.copy(readerMode = if (it.readerMode == "vertical") "paged" else "vertical")
                        }
                    },
                    onToggleDirection = {
                        vm.updateSettings {
                            it.copy(readingDirection = if (it.readingDirection == "rtl") "ltr" else "rtl")
                        }
                    },
                    onAutoScrollSpeed = { spd ->
                        vm.updateSettings { it.copy(webtoonAutoScrollSpeed = spd.coerceIn(0.4f, 3.0f)) }
                    },
                    onToggleGapless = {
                        vm.updateSettings { it.copy(webtoonGapless = !it.webtoonGapless) }
                    },
                    onUpdateSettings = { transform -> vm.updateSettings(transform) },
                    onShowMessage = { msg -> vm.showToast(msg) },
                    onRecordReadingSeconds = { secs -> vm.recordReadingSeconds(secs) }
                )
            }
        }
    }
}

private data class LoadedChapter(
    val chapter: Chapter,
    val pages: List<String>
)

private sealed class VerticalItem(val key: String) {
    data class Divider(val chapter: Chapter) : VerticalItem("div:${chapter.id}")
    data class PageItem(
        val chapter: Chapter,
        val pageIndex: Int,
        val totalPages: Int,
        val src: String,
        val fallbackSrc: String
    ) : VerticalItem("${chapter.id}#$pageIndex")
}

@Composable
private fun ReaderBody(
    manga: Manga,
    chapter: Chapter,
    pages: List<String>,
    prefetched: Map<String, List<String?>>,
    settings: Settings,
    bookmarks: List<Bookmark> = emptyList(),
    onBack: () -> Unit,
    onOpenReader: (String, String) -> Unit,
    onToggleBookmark: (String, Int) -> Unit = { _, _ -> },
    onLoadChapterPages: suspend (String) -> Result<List<String>>,
    onProgress: (String, Int, Int, Boolean) -> Unit,
    onToggleMode: () -> Unit,
    onToggleDirection: () -> Unit,
    onAutoScrollSpeed: (Float) -> Unit = {},
    onToggleGapless: () -> Unit = {},
    onUpdateSettings: ((Settings) -> Settings) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onRecordReadingSeconds: (Long) -> Unit = {}
) {
    val readingChapters = remember(manga.chapters) { manga.readingOrderChapters }
    var loadedChapters by remember(chapter.id) { mutableStateOf(listOf(LoadedChapter(chapter, pages))) }
    var loadingNextChapter by remember(chapter.id) { mutableStateOf(false) }
    var nextChapterError by remember(chapter.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(chapter.id, pages) {
        if (loadedChapters.firstOrNull()?.chapter?.id == chapter.id && loadedChapters.first().pages != pages) {
            loadedChapters = listOf(LoadedChapter(chapter, pages)) + loadedChapters.drop(1)
        }
    }

    val verticalItems = remember(loadedChapters, prefetched) {
        buildList {
            loadedChapters.forEachIndexed { cIdx, loaded ->
                if (cIdx > 0) add(VerticalItem.Divider(loaded.chapter))
                val overrides = prefetched[loaded.chapter.id]
                loaded.pages.forEachIndexed { pIdx, rawUrl ->
                    val displaySrc = overrides?.getOrNull(pIdx) ?: rawUrl
                    add(
                        VerticalItem.PageItem(
                            chapter = loaded.chapter,
                            pageIndex = pIdx,
                            totalPages = loaded.pages.size,
                            src = displaySrc,
                            fallbackSrc = rawUrl
                        )
                    )
                }
            }
        }
    }

    val firstChapterPages = remember(loadedChapters.firstOrNull(), prefetched) {
        val first = loadedChapters.firstOrNull() ?: return@remember emptyList<String>()
        val overrides = prefetched[first.chapter.id]
        if (overrides.isNullOrEmpty()) first.pages
        else first.pages.mapIndexed { idx, p -> overrides.getOrNull(idx) ?: p }
    }

    val startPage = chapter.lastPage.coerceIn(0, (firstChapterPages.size - 1).coerceAtLeast(0))
    val background = when (settings.readerBackground) {
        "white" -> Color(0xFFF3EFE6)
        "gray" -> Color(0xFF3B3B45)
        else -> Night
    }
    if (firstChapterPages.isEmpty()) {
        Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
            Text("no pages to show", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = Lilac)
        }
        return
    }
    val vertical = settings.readerMode == "vertical"
    val configuration = LocalConfiguration.current
    val isLandscapeOrTablet = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        configuration.screenWidthDp >= 600
    val doublePageActive = !vertical && settings.readerDoublePage && isLandscapeOrTablet && firstChapterPages.size > 1
    val spreads = remember(firstChapterPages.size, doublePageActive) {
        if (doublePageActive) {
            firstChapterPages.indices.chunked(2).map { it[0] to it.getOrNull(1) }
        } else {
            firstChapterPages.indices.map { it to null }
        }
    }
    val initialChapterIndex = readingChapters.indexOfFirst { it.id == chapter.id }
    val nextChapterInPaged = if (initialChapterIndex >= 0) readingChapters.getOrNull(initialChapterIndex + 1) else null
    val hasNextInPaged = nextChapterInPaged != null
    val pagerTotalCount = if (hasNextInPaged) spreads.size + 1 else spreads.size
    val initialPagerSlot = if (doublePageActive) {
        (startPage / 2).coerceIn(0, (spreads.lastIndex).coerceAtLeast(0))
    } else {
        startPage.coerceIn(0, (spreads.lastIndex).coerceAtLeast(0))
    }
    val pagerState = rememberPagerState(initialPage = initialPagerSlot) { pagerTotalCount }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var chrome by remember { mutableStateOf(true) }
    var showChapterPicker by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var pageActionTarget by remember { mutableStateOf<Triple<String, Int, String>?>(null) } // (chapterId, pageIdx, imageSrc)
    var verticalScale by remember { mutableFloatStateOf(1f) }
    var verticalOffsetX by remember { mutableFloatStateOf(0f) }

    // In horizontal (paged) mode, swiping past the last page/spread automatically opens the next chapter.
    var pagedAdvanceTriggered by remember(chapter.id) { mutableStateOf(false) }
    LaunchedEffect(vertical, pagerState.currentPage, spreads.size, nextChapterInPaged?.id) {
        if (!vertical && hasNextInPaged && pagerState.currentPage >= spreads.size && !pagedAdvanceTriggered) {
            pagedAdvanceTriggered = true
            onProgress(chapter.id, firstChapterPages.lastIndex, firstChapterPages.size, true)
            nextChapterInPaged?.let { next -> onOpenReader(manga.id, next.id) }
        }
    }

    val activePosition by remember(vertical, verticalItems, firstChapterPages.size, spreads, chapter) {
        derivedStateOf {
            if (vertical) {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, (verticalItems.size - 1).coerceAtLeast(0))
                when (val item = verticalItems.getOrNull(idx)) {
                    is VerticalItem.PageItem -> Triple(item.chapter, item.pageIndex, item.totalPages)
                    is VerticalItem.Divider -> {
                        val nextItem = verticalItems.getOrNull(idx + 1) as? VerticalItem.PageItem
                        Triple(item.chapter, 0, nextItem?.totalPages ?: 1)
                    }
                    null -> Triple(chapter, 0, firstChapterPages.size)
                }
            } else {
                val slot = pagerState.currentPage.coerceIn(0, (spreads.lastIndex).coerceAtLeast(0))
                val pair = spreads.getOrNull(slot)
                val pageIdx = (pair?.second ?: pair?.first ?: slot).coerceIn(0, firstChapterPages.lastIndex)
                Triple(chapter, pageIdx, firstChapterPages.size)
            }
        }
    }
    val activeChapter = activePosition.first
    val currentPage = activePosition.second
    val activePageCount = activePosition.third.coerceAtLeast(1)
    val latestChapterId by rememberUpdatedState(activeChapter.id)
    val latestPage by rememberUpdatedState(currentPage)
    val latestPageCount by rememberUpdatedState(activePageCount)

    val lastLoadedChapter = loadedChapters.lastOrNull()?.chapter ?: chapter
    val lastLoadedIndex = readingChapters.indexOfFirst { it.id == lastLoadedChapter.id }
    val upcomingChapter = if (lastLoadedIndex >= 0) readingChapters.getOrNull(lastLoadedIndex + 1) else null

    val currentChapterIndex = readingChapters.indexOfFirst { it.id == activeChapter.id }
    val nextAfterActive = if (currentChapterIndex >= 0) readingChapters.getOrNull(currentChapterIndex + 1) else null

    // Seamless continuous vertical flow: preload & append the next chapter as the user nears the end.
    val nearVerticalEnd by remember(vertical, verticalItems.size) {
        derivedStateOf {
            if (!vertical || verticalItems.isEmpty()) return@derivedStateOf false
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= (verticalItems.size - 4).coerceAtLeast(0)
        }
    }

    LaunchedEffect(vertical, nearVerticalEnd, upcomingChapter?.id, nextChapterError) {
        if (!vertical || !nearVerticalEnd || upcomingChapter == null || nextChapterError != null) {
            return@LaunchedEffect
        }
        val target = upcomingChapter
        if (loadedChapters.any { it.chapter.id == target.id }) return@LaunchedEffect
        loadingNextChapter = true
        try {
            onLoadChapterPages(target.id)
                .onSuccess { nextPages ->
                    if (nextPages.isNotEmpty() && loadedChapters.none { it.chapter.id == target.id }) {
                        loadedChapters = loadedChapters + LoadedChapter(target, nextPages)
                    }
                }
                .onFailure { err ->
                    nextChapterError = err.message ?: "Couldn't load ${target.title}"
                }
        } finally {
            loadingNextChapter = false
        }
    }

    // Track chapters already marked read during this reader session so we don't spam writes.
    val markedReadIds = remember(chapter.id) { mutableSetOf<String>() }

    // Mark previous chapters as completed once the user scrolls into a later chapter.
    var lastTrackedChapterId by remember(chapter.id) { mutableStateOf(chapter.id) }
    LaunchedEffect(activeChapter.id, loadedChapters.size) {
        val activeIdx = loadedChapters.indexOfFirst { it.chapter.id == activeChapter.id }
        if (activeIdx > 0) {
            for (i in 0 until activeIdx) {
                val prev = loadedChapters[i]
                if (prev.pages.isNotEmpty() && markedReadIds.add(prev.chapter.id)) {
                    onProgress(prev.chapter.id, prev.pages.lastIndex, prev.pages.size, true)
                }
            }
        }
        if (activeChapter.id != lastTrackedChapterId) {
            lastTrackedChapterId = activeChapter.id
        }
    }

    // In vertical mode, also mark a chapter read as soon as its final page is visible at the bottom.
    val finishedVisibleChapter by remember(vertical, verticalItems) {
        derivedStateOf {
            if (!vertical || verticalItems.isEmpty()) return@derivedStateOf null
            val visibleInfos = listState.layoutInfo.visibleItemsInfo
            val lastVisibleIdx = visibleInfos.lastOrNull()?.index ?: return@derivedStateOf null
            val lastItem = verticalItems.getOrNull(lastVisibleIdx)
            when (lastItem) {
                is VerticalItem.Divider -> {
                    val before = verticalItems.getOrNull(lastVisibleIdx - 1) as? VerticalItem.PageItem
                    before?.let { Triple(it.chapter.id, it.totalPages - 1, it.totalPages) }
                }
                is VerticalItem.PageItem -> {
                    if (lastItem.pageIndex >= lastItem.totalPages - 1 && !listState.canScrollForward) {
                        Triple(lastItem.chapter.id, lastItem.totalPages - 1, lastItem.totalPages)
                    } else null
                }
                null -> null
            }
        }
    }

    LaunchedEffect(finishedVisibleChapter) {
        val fin = finishedVisibleChapter ?: return@LaunchedEffect
        if (markedReadIds.add(fin.first)) {
            onProgress(fin.first, fin.second, fin.third, true)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Track real reading duration for Stats & Streak Dashboard
    LaunchedEffect(manga.id, chapter.id) {
        while (true) {
            delay(15_000L)
            onRecordReadingSeconds(15L)
        }
    }

    // Long-strip Webtoon / Manhwa hands-free auto-scroll
    var autoScrollVisible by remember { mutableStateOf(false) }
    var autoScrollRunning by remember { mutableStateOf(false) }
    val latestAutoSpeed by rememberUpdatedState(settings.webtoonAutoScrollSpeed)
    LaunchedEffect(vertical) {
        if (!vertical) {
            autoScrollRunning = false
            autoScrollVisible = false
        }
    }
    LaunchedEffect(vertical, autoScrollRunning) {
        if (!vertical || !autoScrollRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (autoScrollRunning) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastNanos = frameNanos
                val pxPerSec = 175f * latestAutoSpeed.coerceIn(0.4f, 3.0f)
                val delta = pxPerSec * dtSec
                if (delta > 0f && listState.canScrollForward) {
                    listState.dispatchRawDelta(delta)
                } else if (!listState.canScrollForward && !loadingNextChapter && nextAfterActive == null) {
                    autoScrollRunning = false
                }
            }
        }
    }

    LaunchedEffect(activeChapter.id, currentPage, activePageCount) {
        val atEnd = currentPage >= activePageCount - 1
        if (!atEnd) delay(400)
        if (atEnd) markedReadIds.add(activeChapter.id)
        onProgress(activeChapter.id, currentPage, activePageCount, atEnd)
    }

    DisposableEffect(Unit) {
        onDispose {
            onProgress(latestChapterId, latestPage, latestPageCount, latestPage >= latestPageCount - 1)
        }
    }

    fun goTo(page: Int) {
        val target = page.coerceIn(0, activePageCount - 1)
        scope.launch {
            if (vertical) {
                val itemIdx = verticalItems.indexOfFirst {
                    it is VerticalItem.PageItem && it.chapter.id == activeChapter.id && it.pageIndex == target
                }
                if (itemIdx >= 0) listState.animateScrollToItem(itemIdx)
            } else {
                val slot = if (doublePageActive) {
                    (target / 2).coerceIn(0, (spreads.lastIndex).coerceAtLeast(0))
                } else {
                    target
                }
                pagerState.animateScrollToPage(slot)
            }
        }
    }

    fun nextPage() {
        if (!vertical && currentPage >= activePageCount - 1 && nextAfterActive != null) {
            onProgress(activeChapter.id, activePageCount - 1, activePageCount, true)
            onOpenReader(manga.id, nextAfterActive.id)
        } else if (vertical && currentPage >= activePageCount - 1) {
            val nextIdx = verticalItems.indexOfFirst {
                it is VerticalItem.PageItem && it.chapter.id == nextAfterActive?.id && it.pageIndex == 0
            }
            if (nextIdx >= 0) {
                scope.launch { listState.animateScrollToItem(nextIdx) }
            } else if (nextAfterActive != null) {
                onProgress(activeChapter.id, activePageCount - 1, activePageCount, true)
                onOpenReader(manga.id, nextAfterActive.id)
            }
        } else if (!vertical && doublePageActive) {
            scope.launch {
                val nextSlot = (pagerState.currentPage + 1).coerceAtMost((spreads.lastIndex).coerceAtLeast(0))
                pagerState.animateScrollToPage(nextSlot)
            }
        } else {
            goTo(currentPage + 1)
        }
    }

    fun previousPage() {
        if (!vertical && doublePageActive) {
            scope.launch {
                val prevSlot = (pagerState.currentPage - 1).coerceAtLeast(0)
                pagerState.animateScrollToPage(prevSlot)
            }
        } else {
            goTo(currentPage - 1)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(background)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (!settings.readerVolumeKeys || event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (event.key) {
                        Key.VolumeUp -> {
                            previousPage()
                            true
                        }
                        Key.VolumeDown -> {
                            nextPage()
                            true
                        }
                        else -> false
                    }
                }
            }
    ) {
        if (vertical) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (event.changes.size > 1 || verticalScale > 1.01f) {
                                    val next = (verticalScale * zoom).coerceIn(1f, 3.2f)
                                    verticalScale = next
                                    if (next > 1.01f) {
                                        val maxPanX = (size.width * (next - 1f)) / 2f
                                        verticalOffsetX = (verticalOffsetX + pan.x).coerceIn(-maxPanX, maxPanX)
                                        if (event.changes.size > 1) {
                                            event.changes.forEach { it.consume() }
                                        }
                                    } else {
                                        verticalOffsetX = 0f
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .graphicsLayer(
                        scaleX = verticalScale,
                        scaleY = verticalScale,
                        translationX = verticalOffsetX
                    )
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(
                        if (settings.webtoonGapless) 0.dp else settings.readerPageGap.dp
                    )
                ) {
                    items(verticalItems.size, key = { idx -> verticalItems[idx].key }) { idx ->
                        when (val item = verticalItems[idx]) {
                            is VerticalItem.Divider -> {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Night)
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "— ${item.chapter.title} —",
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 9.sp,
                                        color = Lilac,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            is VerticalItem.PageItem -> {
                                VerticalPage(
                                    src = item.src,
                                    fallbackSrc = item.fallbackSrc,
                                    filter = settings.readerColorFilter,
                                    cropBorders = settings.readerCropBorders,
                                    contentScale = ContentScale.FillWidth,
                                    doubleTapZoom = settings.readerDoubleTapZoom,
                                    onDoubleTap = {
                                        if (verticalScale > 1.05f) {
                                            verticalScale = 1f
                                            verticalOffsetX = 0f
                                        } else {
                                            verticalScale = 2f
                                        }
                                    },
                                    onTap = {
                                        if (autoScrollRunning) {
                                            autoScrollRunning = false
                                            autoScrollVisible = true
                                        } else {
                                            chrome = !chrome
                                        }
                                    },
                                    onLongPress = {
                                        autoScrollRunning = false
                                        pageActionTarget = Triple(item.chapter.id, item.pageIndex, item.src.ifBlank { item.fallbackSrc })
                                    }
                                )
                            }
                        }
                    }
                    if (loadingNextChapter) {
                        item(key = "loading_next") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                KizunaLoadingMascot(size = 54.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "loading ${upcomingChapter?.title ?: "next chapter"}...",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = Lilac
                                )
                            }
                        }
                    } else if (nextChapterError != null && upcomingChapter != null) {
                        item(key = "error_next") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelButton("retry ${upcomingChapter.title}", accent = Mist) {
                                    nextChapterError = null
                                }
                            }
                        }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                reverseLayout = settings.readingDirection == "rtl",
                beyondViewportPageCount = settings.readerPreload.coerceIn(1, 8),
                pageSpacing = settings.readerPageGap.dp,
                modifier = Modifier.fillMaxSize()
            ) { index ->
                if (index >= spreads.size) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(background),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            KizunaLoadingMascot(size = 92.dp, showBar = true)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "opening ${nextChapterInPaged?.title ?: "next chapter"}...",
                                fontFamily = SilkscreenFamily,
                                fontSize = 9.sp,
                                color = Lilac
                            )
                        }
                    }
                } else {
                    val (firstIdx, secondIdx) = spreads[index]
                    if (secondIdx != null) {
                        // Landscape / tablet side-by-side double-page spread (respects RTL manga order)
                        val leftIdx = if (settings.readingDirection == "rtl") secondIdx else firstIdx
                        val rightIdx = if (settings.readingDirection == "rtl") firstIdx else secondIdx
                        Row(
                            Modifier
                                .fillMaxSize()
                                .background(background),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.weight(1f).fillMaxSize()) {
                                ZoomablePage(
                                    src = firstChapterPages[leftIdx],
                                    fallbackSrc = pages.getOrNull(leftIdx) ?: firstChapterPages[leftIdx],
                                    filter = settings.readerColorFilter,
                                    cropBorders = settings.readerCropBorders,
                                    contentScale = ContentScale.Fit,
                                    doubleTapZoom = settings.readerDoubleTapZoom,
                                    tapZones = settings.readerTapZones,
                                    onTapLeft = {
                                        if (settings.readingDirection == "rtl") nextPage() else previousPage()
                                    },
                                    onTapRight = { chrome = !chrome },
                                    onTapCenter = { chrome = !chrome },
                                    onLongPress = {
                                        pageActionTarget = Triple(activeChapter.id, leftIdx, firstChapterPages[leftIdx])
                                    }
                                )
                            }
                            Box(Modifier.weight(1f).fillMaxSize()) {
                                ZoomablePage(
                                    src = firstChapterPages[rightIdx],
                                    fallbackSrc = pages.getOrNull(rightIdx) ?: firstChapterPages[rightIdx],
                                    filter = settings.readerColorFilter,
                                    cropBorders = settings.readerCropBorders,
                                    contentScale = ContentScale.Fit,
                                    doubleTapZoom = settings.readerDoubleTapZoom,
                                    tapZones = settings.readerTapZones,
                                    onTapLeft = { chrome = !chrome },
                                    onTapRight = {
                                        if (settings.readingDirection == "rtl") previousPage() else nextPage()
                                    },
                                    onTapCenter = { chrome = !chrome },
                                    onLongPress = {
                                        pageActionTarget = Triple(activeChapter.id, rightIdx, firstChapterPages[rightIdx])
                                    }
                                )
                            }
                        }
                    } else {
                        ZoomablePage(
                            src = firstChapterPages[firstIdx],
                            fallbackSrc = pages.getOrNull(firstIdx) ?: firstChapterPages[firstIdx],
                            filter = settings.readerColorFilter,
                            cropBorders = settings.readerCropBorders,
                            contentScale = ContentScale.Fit,
                            doubleTapZoom = settings.readerDoubleTapZoom,
                            tapZones = settings.readerTapZones,
                            onTapLeft = {
                                if (settings.readingDirection == "rtl") nextPage() else previousPage()
                            },
                            onTapRight = {
                                if (settings.readingDirection == "rtl") previousPage() else nextPage()
                            },
                            onTapCenter = { chrome = !chrome },
                            onLongPress = {
                                pageActionTarget = Triple(activeChapter.id, firstIdx, firstChapterPages[firstIdx])
                            }
                        )
                    }
                }
            }
        }

        if (settings.readerWarmTint > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF9838).copy(alpha = settings.readerWarmTint.coerceIn(0f, 0.7f) * 0.45f))
            )
        }

        if (settings.readerBrightness < 0.99f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (1f - settings.readerBrightness) * 0.72f))
            )
        }

        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButtonPixel(
                    icon = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    accent = Mist,
                    onClick = {
                        onProgress(activeChapter.id, currentPage, activePageCount, currentPage >= activePageCount - 1)
                        onBack()
                    }
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        manga.title,
                        fontFamily = ChangoFamily,
                        fontSize = 17.sp,
                        color = Paper,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${activeChapter.title} · ${currentPage + 1}/$activePageCount",
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Lilac,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val isBookmarked = bookmarks.any {
                    it.mangaId == manga.id && it.chapterId == activeChapter.id && it.page == currentPage
                }
                IconButtonPixel(
                    icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark page",
                    accent = if (isBookmarked) PinkHot else Mist,
                    onClick = { onToggleBookmark(activeChapter.id, currentPage) }
                )
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.FormatListBulleted,
                    contentDescription = "Chapters",
                    accent = Mist,
                    onClick = { showChapterPicker = true }
                )
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.Tune,
                    contentDescription = "Quick reader settings",
                    accent = if (showQuickSettings) LocalAccent.current else Mist,
                    onClick = { showQuickSettings = true }
                )
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = if (vertical) Icons.Default.ViewCarousel else Icons.Default.ViewAgenda,
                    contentDescription = "Toggle reading mode",
                    accent = Mist,
                    onClick = { onToggleMode() }
                )
                if (vertical) {
                    Spacer(Modifier.width(6.dp))
                    IconButtonPixel(
                        icon = if (autoScrollRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Webtoon auto-scroll",
                        accent = if (autoScrollRunning || autoScrollVisible) LocalAccent.current else Mist,
                        onClick = {
                            if (!autoScrollVisible) {
                                autoScrollVisible = true
                                autoScrollRunning = true
                                chrome = false
                            } else {
                                autoScrollRunning = !autoScrollRunning
                            }
                        }
                    )
                }
                if (!vertical) {
                    Spacer(Modifier.width(6.dp))
                    IconButtonPixel(
                        icon = Icons.Default.SwapHoriz,
                        contentDescription = "Toggle reading direction",
                        accent = if (settings.readingDirection == "rtl") Pink else Mist,
                        onClick = { onToggleDirection() }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = vertical && autoScrollVisible && !chrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            val palette = LocalKizunaPalette.current
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardBg.copy(alpha = 0.96f))
                    .border(2.5.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButtonPixel(
                        icon = if (autoScrollRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (autoScrollRunning) "Pause auto-scroll" else "Resume auto-scroll",
                        accent = LocalAccent.current,
                        size = 34.dp
                    ) { autoScrollRunning = !autoScrollRunning }
                    Text(
                        if (autoScrollRunning) "auto-scroll · ${String.format("%.1fx", settings.webtoonAutoScrollSpeed)}"
                        else "paused · ${String.format("%.1fx", settings.webtoonAutoScrollSpeed)}",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = palette.cardText,
                        modifier = Modifier.weight(1f)
                    )
                    KizunaChip(
                        text = if (settings.webtoonGapless) "gapless" else "gapped",
                        selected = settings.webtoonGapless
                    ) { onToggleGapless() }
                    IconButtonPixel(
                        icon = Icons.Default.Close,
                        contentDescription = "Close auto-scroll",
                        accent = Mist,
                        size = 30.dp
                    ) {
                        autoScrollRunning = false
                        autoScrollVisible = false
                    }
                }
                Spacer(Modifier.height(4.dp))
                Slider(
                    value = settings.webtoonAutoScrollSpeed.coerceIn(0.4f, 3.0f),
                    onValueChange = { v ->
                        val snapped = (kotlin.math.round(v * 10f) / 10f).coerceIn(0.4f, 3.0f)
                        onAutoScrollSpeed(snapped)
                    },
                    valueRange = 0.4f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = PinkHot,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.height(26.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.72f), Ink.copy(alpha = 0.97f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                if (settings.showPageNumber) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "page",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac
                        )
                        Text(
                            " ${currentPage + 1}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 11.sp,
                            color = Paper
                        )
                        Text(
                            " / $activePageCount",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${((currentPage + 1) * 100 / activePageCount)}%",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Pink
                        )
                    }
                    Slider(
                        value = currentPage.toFloat(),
                        onValueChange = { value ->
                            val target = value.roundToInt().coerceIn(0, (activePageCount - 1).coerceAtLeast(0))
                            scope.launch {
                                if (vertical) {
                                    val itemIdx = verticalItems.indexOfFirst {
                                        it is VerticalItem.PageItem && it.chapter.id == activeChapter.id && it.pageIndex == target
                                    }
                                    if (itemIdx >= 0) listState.scrollToItem(itemIdx)
                                } else {
                                    val slot = if (doublePageActive) {
                                        (target / 2).coerceIn(0, (spreads.lastIndex).coerceAtLeast(0))
                                    } else {
                                        target
                                    }
                                    pagerState.scrollToPage(slot)
                                }
                            }
                        },
                        valueRange = 0f..(activePageCount - 1).coerceAtLeast(0).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = PinkHot,
                            activeTrackColor = LocalAccent.current,
                            inactiveTrackColor = Lilac.copy(alpha = 0.3f)
                        )
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButtonPixel(
                        icon = Icons.Default.ChevronLeft,
                        contentDescription = "Previous page",
                        accent = Mist,
                        onClick = { goTo(currentPage - 1) }
                    )
                    Text(
                        "ch ${activeChapter.number.ifBlank { com.kurizu.kizuna.data.extractChapterNumber(activeChapter.title) ?: "?" }}",
                        fontFamily = SilkscreenFamily,
                        fontSize = 9.sp,
                        color = Lilac,
                        modifier = Modifier.weight(1f)
                    )
                    IconButtonPixel(
                        icon = Icons.Default.ChevronRight,
                        contentDescription = "Next page",
                        accent = LocalAccent.current,
                        onClick = { nextPage() }
                    )
                }
            }
        }
    }

    if (showChapterPicker) {
        val palette = LocalKizunaPalette.current
        Dialog(
            onDismissRequest = { showChapterPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                WindowCard(
                    title = "chapters",
                    badge = "${readingChapters.size}",
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(readingChapters, key = { it.id }) { ch ->
                            val isCurrent = ch.id == activeChapter.id
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .alpha(if (ch.read && !isCurrent) 0.52f else 1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) LocalAccent.current.copy(alpha = 0.25f) else palette.cardBgDim)
                                    .border(
                                        if (isCurrent) 2.5.dp else 1.5.dp,
                                        if (isCurrent) PinkHot else palette.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        showChapterPicker = false
                                        if (ch.id != activeChapter.id) {
                                            onProgress(activeChapter.id, currentPage, activePageCount, currentPage >= activePageCount - 1)
                                            onOpenReader(manga.id, ch.id)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    ch.title,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = palette.cardText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCurrent) {
                                    Text(
                                        "now",
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 7.sp,
                                        color = PinkHot
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PixelButton("close", accent = Mist, modifier = Modifier.fillMaxWidth()) {
                        showChapterPicker = false
                    }
                }
            }
        }
    }

    if (showQuickSettings) {
        ReaderQuickSettingsDialog(
            settings = settings,
            onUpdateSettings = onUpdateSettings,
            onDismiss = { showQuickSettings = false }
        )
    }

    pageActionTarget?.let { (targetChId, targetPageIdx, targetImgSrc) ->
        val palette = LocalKizunaPalette.current
        val isPageBookmarked = bookmarks.any {
            it.mangaId == manga.id && it.chapterId == targetChId && it.page == targetPageIdx
        }
        Dialog(
            onDismissRequest = { pageActionTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                contentAlignment = Alignment.Center
            ) {
                WindowCard(
                    title = "page.${targetPageIdx + 1}",
                    badge = "actions",
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        "${manga.title} · ${activeChapter.title}",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.cardText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    PixelButton(
                        text = "save page to gallery",
                        icon = Icons.Default.Download,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val hint = "${manga.title}_p${targetPageIdx + 1}"
                        pageActionTarget = null
                        scope.launch {
                            com.kurizu.kizuna.data.PageExportHelper
                                .savePageToGallery(context, targetImgSrc, hint)
                                .onSuccess { path -> onShowMessage("Saved to $path ♡") }
                                .onFailure { err -> onShowMessage(err.message ?: "Couldn't save page.") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PixelButton(
                        text = "share page",
                        icon = Icons.Default.Share,
                        accent = Mist,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val hint = "${manga.title}_p${targetPageIdx + 1}"
                        pageActionTarget = null
                        scope.launch {
                            com.kurizu.kizuna.data.PageExportHelper
                                .sharePageImage(context, targetImgSrc, hint)
                                .onFailure { err -> onShowMessage(err.message ?: "Couldn't share page.") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PixelButton(
                        text = if (isPageBookmarked) "remove bookmark" else "bookmark page",
                        icon = if (isPageBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        accent = if (isPageBookmarked) PinkHot else Mist,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        onToggleBookmark(targetChId, targetPageIdx)
                        pageActionTarget = null
                    }
                    Spacer(Modifier.height(8.dp))
                    PixelButton(
                        text = "cancel",
                        accent = Lilac,
                        modifier = Modifier.fillMaxWidth()
                    ) { pageActionTarget = null }
                }
            }
        }
    }
}

@Composable
private fun ReaderQuickSettingsDialog(
    settings: Settings,
    onUpdateSettings: ((Settings) -> Settings) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "reader.tune",
                badge = "live",
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("mode & direction", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KizunaChip(text = "vertical", selected = settings.readerMode == "vertical") {
                            onUpdateSettings { it.copy(readerMode = "vertical") }
                        }
                        KizunaChip(text = "paged", selected = settings.readerMode != "vertical") {
                            onUpdateSettings { it.copy(readerMode = "paged") }
                        }
                        KizunaChip(text = "ltr →", selected = settings.readingDirection == "ltr") {
                            onUpdateSettings { it.copy(readingDirection = "ltr") }
                        }
                        KizunaChip(text = "← rtl", selected = settings.readingDirection == "rtl") {
                            onUpdateSettings { it.copy(readingDirection = "rtl") }
                        }
                    }

                    Text("color filter", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("none", "warm", "sepia", "grayscale", "invert").forEach { mode ->
                            KizunaChip(text = mode, selected = settings.readerColorFilter == mode) {
                                onUpdateSettings { it.copy(readerColorFilter = mode) }
                            }
                        }
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("brightness", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                            Text("${(settings.readerBrightness * 100).roundToInt()}%", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardText)
                        }
                        Slider(
                            value = settings.readerBrightness.coerceIn(0.25f, 1f),
                            onValueChange = { v -> onUpdateSettings { it.copy(readerBrightness = v.coerceIn(0.25f, 1f)) } },
                            valueRange = 0.25f..1f,
                            colors = SliderDefaults.colors(thumbColor = PinkHot, activeTrackColor = LocalAccent.current)
                        )
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("warm night tint", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                            Text("${(settings.readerWarmTint * 100).roundToInt()}%", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardText)
                        }
                        Slider(
                            value = settings.readerWarmTint.coerceIn(0f, 0.7f),
                            onValueChange = { v -> onUpdateSettings { it.copy(readerWarmTint = v.coerceIn(0f, 0.7f)) } },
                            valueRange = 0f..0.7f,
                            colors = SliderDefaults.colors(thumbColor = PinkHot, activeTrackColor = LocalAccent.current)
                        )
                    }

                    Text("quick toggles", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KizunaChip(text = "crop borders", selected = settings.readerCropBorders) {
                            onUpdateSettings { it.copy(readerCropBorders = !it.readerCropBorders) }
                        }
                        KizunaChip(text = "gapless", selected = settings.webtoonGapless) {
                            onUpdateSettings { it.copy(webtoonGapless = !it.webtoonGapless) }
                        }
                        KizunaChip(text = "2-page spread", selected = settings.readerDoublePage) {
                            onUpdateSettings { it.copy(readerDoublePage = !it.readerDoublePage) }
                        }
                        KizunaChip(text = "fullscreen", selected = settings.readerFullscreen) {
                            onUpdateSettings { it.copy(readerFullscreen = !it.readerFullscreen) }
                        }
                        KizunaChip(text = "keep awake", selected = settings.keepScreenOn) {
                            onUpdateSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
                        }
                    }

                    Text(
                        "Tip: long-press any page to save to gallery, share, or bookmark.",
                        fontFamily = QuicksandFamily,
                        fontSize = 11.sp,
                        color = palette.cardTextSoft
                    )

                    PixelButton("done", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun ZoomablePage(
    src: String,
    fallbackSrc: String,
    filter: String,
    cropBorders: Boolean = false,
    contentScale: ContentScale,
    doubleTapZoom: Boolean,
    tapZones: Boolean,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val context = LocalContext.current
    var scale by remember(fallbackSrc) { mutableFloatStateOf(1f) }
    var offset by remember(fallbackSrc) { mutableStateOf(Offset.Zero) }
    var attempt by remember(fallbackSrc) { mutableIntStateOf(0) }
    var failed by remember(fallbackSrc, attempt) { mutableStateOf(false) }
    var loading by remember(fallbackSrc, attempt) { mutableStateOf(true) }
    var lockedSrc by remember(fallbackSrc, attempt) { mutableStateOf<String?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (scale > 1f || event.changes.size > 1) {
                            val next = (scale * zoom).coerceIn(1f, 4f)
                            if (next != scale) scale = next
                            if (next > 1.01f && pan != Offset.Zero) {
                                val maxX = (size.width * (next - 1f)) / 2f
                                val maxY = (size.height * (next - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else if (next <= 1.01f) {
                                offset = Offset.Zero
                            }
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(tapZones, doubleTapZoom) {
                detectTapGestures(
                    onTap = { tap ->
                        if (!tapZones) {
                            onTapCenter()
                        } else {
                            when {
                                tap.x < size.width * 0.33f -> onTapLeft()
                                tap.x > size.width * 0.67f -> onTapRight()
                                else -> onTapCenter()
                            }
                        }
                    },
                    onDoubleTap = if (doubleTapZoom) {
                        {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.2f
                            }
                        }
                    } else {
                        null
                    },
                    onLongPress = { onLongPress() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                ),
            contentAlignment = Alignment.Center
        ) {
            val activeSrc = if (attempt > 0) fallbackSrc else (lockedSrc ?: src)
            val pageRequest = remember(activeSrc, attempt, cropBorders) {
                val data: Any = when {
                    activeSrc.startsWith("asset:") -> "file:///android_asset/" + activeSrc.removePrefix("asset:")
                    activeSrc.startsWith("http") -> activeSrc
                    activeSrc.isBlank() -> ""
                    else -> java.io.File(activeSrc)
                }
                coil.request.ImageRequest.Builder(context)
                    .data(data)
                    .size(coil.size.Size(coil.size.Dimension(3072), coil.size.Dimension(4096)))
                    .scale(coil.size.Scale.FIT)
                    .allowHardware(!cropBorders)
                    .crossfade(false)
                    .apply {
                        if (cropBorders) {
                            transformations(AutoCropBordersTransformation())
                        }
                        if (attempt > 0 && activeSrc.startsWith("http")) {
                            memoryCacheKey("$activeSrc#retry$attempt")
                            diskCacheKey("$activeSrc#retry$attempt")
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = pageRequest,
                contentDescription = null,
                contentScale = contentScale,
                filterQuality = FilterQuality.Medium,
                colorFilter = readerColorFilter(filter),
                onLoading = {
                    if (lockedSrc == null) loading = true
                    failed = false
                },
                onSuccess = {
                    lockedSrc = activeSrc
                    loading = false
                    failed = false
                },
                onError = { err ->
                    android.util.Log.w("KizunaImg", "Paged image failed ($activeSrc): ${err.result.throwable}")
                    if (attempt == 0 && src != fallbackSrc && fallbackSrc.isNotBlank()) {
                        attempt++
                    } else {
                        loading = false
                        failed = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (loading) {
                KizunaLoadingMascot(size = 76.dp, showBar = true)
            }
            if (failed) {
                PageRetry { attempt++ }
            }
        }
    }
}

@Composable
private fun VerticalPage(
    src: String,
    fallbackSrc: String,
    filter: String,
    cropBorders: Boolean = false,
    contentScale: ContentScale,
    doubleTapZoom: Boolean = true,
    onDoubleTap: () -> Unit = {},
    onTap: () -> Unit,
    onLongPress: () -> Unit = {}
) {
    val context = LocalContext.current
    var attempt by remember(fallbackSrc) { mutableIntStateOf(0) }
    var failed by remember(fallbackSrc, attempt) { mutableStateOf(false) }
    var loading by remember(fallbackSrc, attempt) { mutableStateOf(true) }
    var aspectRatio by remember(fallbackSrc) { mutableStateOf<Float?>(null) }
    var lockedNonTiledSrc by remember(fallbackSrc, attempt) { mutableStateOf<String?>(null) }
    var tilePlan by remember(fallbackSrc, attempt) { mutableStateOf<TallImageTiling.TilePlan?>(null) }
    var diskCacheInspectKey by remember(fallbackSrc, attempt) { mutableStateOf<String?>(null) }
    var tileFallbackToSingle by remember(fallbackSrc, attempt) { mutableStateOf(false) }

    // Inspect local files immediately (downloaded chapters, CBZ/PDF, or prefetched extension pages)
    // so tall webtoon/manhwa strips render in crisp native-resolution tiles without downsampling.
    val localFileCandidate = when {
        attempt > 0 -> fallbackSrc.takeUnless { it.startsWith("http") || it.startsWith("asset:") || it.isBlank() }
        !src.startsWith("http") && !src.startsWith("asset:") && src.isNotBlank() -> src
        else -> null
    }
    LaunchedEffect(localFileCandidate, attempt, tileFallbackToSingle) {
        if (localFileCandidate == null || tileFallbackToSingle) return@LaunchedEffect
        if (tilePlan?.isDiskCacheKey == false && tilePlan?.source == localFileCandidate) return@LaunchedEffect
        val plan = TallImageTiling.planForLocalFile(localFileCandidate)
        if (plan != null) {
            tilePlan = plan
            aspectRatio = plan.fullWidth.toFloat() / plan.fullHeight.toFloat()
            loading = false
            failed = false
        }
    }

    // For live HTTP images (e.g., MangaDex webtoons or before prefetch completes), inspect Coil's
    // raw disk-cache file once downloaded and seamlessly upgrade tall strips to full-res tiles.
    LaunchedEffect(diskCacheInspectKey, attempt, tileFallbackToSingle) {
        val key = diskCacheInspectKey ?: return@LaunchedEffect
        if (tileFallbackToSingle || tilePlan != null) return@LaunchedEffect
        val plan = TallImageTiling.planForDiskCacheKey(coil.Coil.imageLoader(context), key)
        if (plan != null && tilePlan == null) {
            tilePlan = plan
            aspectRatio = plan.fullWidth.toFloat() / plan.fullHeight.toFloat()
            loading = false
            failed = false
        }
    }

    val activeSrc = if (attempt > 0) fallbackSrc else (lockedNonTiledSrc ?: src)
    val activePlan = tilePlan?.takeUnless { tileFallbackToSingle }

    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(doubleTapZoom) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = if (doubleTapZoom) { { onDoubleTap() } } else null,
                    onLongPress = { onLongPress() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (activePlan != null) {
            TiledVerticalImage(
                plan = activePlan,
                filter = filter,
                onEvictedFallback = {
                    tileFallbackToSingle = true
                    tilePlan = null
                }
            )
        } else {
            val request = remember(activeSrc, attempt, cropBorders) {
                val data: Any = when {
                    activeSrc.startsWith("asset:") -> "file:///android_asset/" + activeSrc.removePrefix("asset:")
                    activeSrc.startsWith("http") -> activeSrc
                    activeSrc.isBlank() -> ""
                    else -> java.io.File(activeSrc)
                }
                coil.request.ImageRequest.Builder(context)
                    .data(data)
                    .size(coil.size.Size(coil.size.Dimension(2160), coil.size.Dimension(4096)))
                    .scale(coil.size.Scale.FIT)
                    .allowHardware(!cropBorders)
                    .crossfade(false)
                    .apply {
                        if (cropBorders) {
                            transformations(AutoCropBordersTransformation())
                        }
                        if (attempt > 0 && activeSrc.startsWith("http")) {
                            memoryCacheKey("$activeSrc#retry$attempt")
                            diskCacheKey("$activeSrc#retry$attempt")
                        }
                    }
                    .build()
            }

            val imageModifier = if (aspectRatio != null) {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio!!)
                    .background(Ink)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .background(Ink)
            }

            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = contentScale,
                filterQuality = FilterQuality.Medium,
                colorFilter = readerColorFilter(filter),
                onLoading = {
                    if (aspectRatio == null) loading = true
                    failed = false
                },
                onSuccess = { state ->
                    val size = state.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) {
                        aspectRatio = (size.width / size.height).coerceIn(0.01f, 10f)
                    }
                    lockedNonTiledSrc = activeSrc
                    loading = false
                    failed = false
                    if (!tileFallbackToSingle && tilePlan == null && activeSrc.startsWith("http")) {
                        val key = state.result.diskCacheKey ?: activeSrc
                        if (diskCacheInspectKey != key) {
                            diskCacheInspectKey = key
                        }
                    }
                },
                onError = { err ->
                    android.util.Log.w("KizunaImg", "Vertical image failed ($activeSrc): ${err.result.throwable}")
                    if (attempt == 0 && src != fallbackSrc && fallbackSrc.isNotBlank()) {
                        attempt++
                    } else {
                        loading = false
                        failed = true
                    }
                },
                modifier = imageModifier
            )
            if (loading) {
                KizunaLoadingMascot(size = 76.dp, showBar = true)
            }
            if (failed) {
                PageRetry { attempt++ }
            }
        }
    }
}

@Composable
private fun TiledVerticalImage(
    plan: TallImageTiling.TilePlan,
    filter: String,
    onEvictedFallback: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }.coerceAtLeast(1000f)
    val colorFilter = readerColorFilter(filter)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Ink)
    ) {
        plan.slices.forEach { slice ->
            var nearViewport by remember(plan.source, slice.index) { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(slice.aspectRatio)
                    .onGloballyPositioned { coords ->
                        val bounds = coords.boundsInWindow()
                        val visible = bounds.bottom >= -screenHeightPx * 1.25f &&
                            bounds.top <= screenHeightPx * 2.25f
                        if (visible != nearViewport) {
                            nearViewport = visible
                        }
                    }
            ) {
                if (nearViewport) {
                    val tileRequest = remember(plan.source, plan.isDiskCacheKey, slice) {
                        coil.request.ImageRequest.Builder(context)
                            .data(
                                PageTileRequest(
                                    source = plan.source,
                                    isDiskCacheKey = plan.isDiskCacheKey,
                                    top = slice.top,
                                    bottom = slice.bottom,
                                    width = slice.width,
                                    sampleSize = slice.sampleSize
                                )
                            )
                            .size(coil.size.Size.ORIGINAL)
                            .allowHardware(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = tileRequest,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.Medium,
                        colorFilter = colorFilter,
                        onError = {
                            if (plan.isDiskCacheKey) {
                                onEvictedFallback()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun PageRetry(onRetry: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Ink.copy(alpha = 0.82f))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "page didn't load",
            fontFamily = SilkscreenFamily,
            fontSize = 8.sp,
            color = Lilac
        )
        Spacer(Modifier.height(8.dp))
        PixelButton("retry", accent = Mist, onClick = onRetry)
    }
}

private fun readerColorFilter(mode: String): ColorFilter? = when (mode) {
    "warm" -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                1.00f, 0f, 0f, 0f, 12f,
                0f, 0.91f, 0f, 0f, 0f,
                0f, 0f, 0.76f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    "grayscale" -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    "sepia" -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    "invert" -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    else -> null
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
