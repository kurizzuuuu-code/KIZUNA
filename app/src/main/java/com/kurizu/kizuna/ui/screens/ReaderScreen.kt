package com.kurizu.kizuna.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.imageModel
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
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
    onOpenReader: (String, String) -> Unit = { _, _ -> }
) {
    val manga = state.library.firstOrNull { it.id == mangaId }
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
                    color = Ink
                )
                Spacer(Modifier.height(12.dp))
                PixelButton("go back", onClick = onBack)
            }
        }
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
                    CircularProgressIndicator(
                        color = PinkHot,
                        trackColor = Lilac.copy(alpha = 0.35f),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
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
                            color = Ink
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
                    onBack = onBack,
                    onOpenReader = onOpenReader,
                    onLoadChapterPages = { targetChapterId -> vm.pagesFor(mangaId, targetChapterId) },
                    onProgress = { cId, page -> vm.saveProgress(mangaId, cId, page) },
                    onToggleMode = {
                        vm.updateSettings {
                            it.copy(readerMode = if (it.readerMode == "vertical") "paged" else "vertical")
                        }
                    },
                    onToggleDirection = {
                        vm.updateSettings {
                            it.copy(readingDirection = if (it.readingDirection == "rtl") "ltr" else "rtl")
                        }
                    }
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
    onBack: () -> Unit,
    onOpenReader: (String, String) -> Unit,
    onLoadChapterPages: suspend (String) -> Result<List<String>>,
    onProgress: (String, Int) -> Unit,
    onToggleMode: () -> Unit,
    onToggleDirection: () -> Unit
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
    val pagerState = rememberPagerState(initialPage = startPage) { firstChapterPages.size }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage)
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var chrome by remember { mutableStateOf(true) }

    val vertical = settings.readerMode == "vertical"

    val activePosition by remember(vertical, verticalItems, firstChapterPages.size, chapter) {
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
                Triple(chapter, pagerState.currentPage.coerceIn(0, firstChapterPages.lastIndex), firstChapterPages.size)
            }
        }
    }
    val activeChapter = activePosition.first
    val currentPage = activePosition.second
    val activePageCount = activePosition.third.coerceAtLeast(1)
    val latestChapterId by rememberUpdatedState(activeChapter.id)
    val latestPage by rememberUpdatedState(currentPage)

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

    // Mark previous chapters as completed once the user scrolls into the next chapter.
    var lastTrackedChapterId by remember(chapter.id) { mutableStateOf(chapter.id) }
    LaunchedEffect(activeChapter.id) {
        if (activeChapter.id != lastTrackedChapterId) {
            val prev = loadedChapters.firstOrNull { it.chapter.id == lastTrackedChapterId }
            if (prev != null && prev.pages.isNotEmpty()) {
                onProgress(prev.chapter.id, prev.pages.lastIndex)
            }
            lastTrackedChapterId = activeChapter.id
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(activeChapter.id, currentPage) {
        delay(500)
        onProgress(activeChapter.id, currentPage)
    }

    DisposableEffect(Unit) {
        onDispose { onProgress(latestChapterId, latestPage) }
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
                pagerState.animateScrollToPage(target)
            }
        }
    }

    fun nextPage() {
        if (!vertical && currentPage >= activePageCount - 1 && nextAfterActive != null) {
            onProgress(activeChapter.id, activePageCount - 1)
            onOpenReader(manga.id, nextAfterActive.id)
        } else if (vertical && currentPage >= activePageCount - 1) {
            val nextIdx = verticalItems.indexOfFirst {
                it is VerticalItem.PageItem && it.chapter.id == nextAfterActive?.id && it.pageIndex == 0
            }
            if (nextIdx >= 0) {
                scope.launch { listState.animateScrollToItem(nextIdx) }
            } else if (nextAfterActive != null) {
                onProgress(activeChapter.id, activePageCount - 1)
                onOpenReader(manga.id, nextAfterActive.id)
            }
        } else {
            goTo(currentPage + 1)
        }
    }

    fun previousPage() {
        goTo(currentPage - 1)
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(settings.readerPageGap.dp)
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
                                contentScale = if (settings.readerCropBorders) ContentScale.Crop else ContentScale.FillWidth
                            ) { chrome = !chrome }
                        }
                    }
                }
                if (loadingNextChapter) {
                    item(key = "loading_next") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = PinkHot,
                                trackColor = Lilac.copy(alpha = 0.25f),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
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
        } else {
            HorizontalPager(
                state = pagerState,
                reverseLayout = settings.readingDirection == "rtl",
                beyondViewportPageCount = settings.readerPreload.coerceIn(1, 8),
                pageSpacing = settings.readerPageGap.dp,
                modifier = Modifier.fillMaxSize()
            ) { index ->
                ZoomablePage(
                    src = firstChapterPages[index],
                    fallbackSrc = pages.getOrNull(index) ?: firstChapterPages[index],
                    filter = settings.readerColorFilter,
                    contentScale = if (settings.readerCropBorders) ContentScale.Crop else ContentScale.Fit,
                    doubleTapZoom = settings.readerDoubleTapZoom,
                    tapZones = settings.readerTapZones,
                    onTapLeft = {
                        if (settings.readingDirection == "rtl") nextPage() else previousPage()
                    },
                    onTapRight = {
                        if (settings.readingDirection == "rtl") previousPage() else nextPage()
                    },
                    onTapCenter = { chrome = !chrome }
                )
            }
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
                        onProgress(activeChapter.id, currentPage)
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
                IconButtonPixel(
                    icon = if (vertical) Icons.Default.ViewCarousel else Icons.Default.ViewAgenda,
                    contentDescription = "Toggle reading mode",
                    accent = Mist,
                    onClick = { onToggleMode() }
                )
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
                                    pagerState.scrollToPage(target)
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
}

@Composable
private fun ZoomablePage(
    src: String,
    fallbackSrc: String,
    filter: String,
    contentScale: ContentScale,
    doubleTapZoom: Boolean,
    tapZones: Boolean,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var attempt by remember(src) { mutableIntStateOf(0) }
    var failed by remember(src, attempt) { mutableStateOf(false) }
    var loading by remember(src, attempt) { mutableStateOf(true) }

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
                            if (next > 1f && pan != Offset.Zero) offset += pan
                            if (next <= 1.01f) offset = Offset.Zero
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
                    }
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
            val activeSrc = if (attempt > 0) fallbackSrc else src
            val pageRequest = remember(activeSrc, attempt) {
                val data: Any = when {
                    activeSrc.startsWith("asset:") -> "file:///android_asset/" + activeSrc.removePrefix("asset:")
                    activeSrc.startsWith("http") -> activeSrc
                    activeSrc.isBlank() -> ""
                    else -> java.io.File(activeSrc)
                }
                coil.request.ImageRequest.Builder(context)
                    .data(data)
                    .size(coil.size.Size(coil.size.Dimension(2048), coil.size.Dimension(4096)))
                    .scale(coil.size.Scale.FIT)
                    .allowHardware(false)
                    .crossfade(false)
                    .apply {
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
                colorFilter = readerColorFilter(filter),
                onLoading = {
                    loading = true
                    failed = false
                },
                onSuccess = {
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
                CircularProgressIndicator(
                    color = PinkHot,
                    trackColor = Lilac.copy(alpha = 0.25f),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(28.dp)
                )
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
    contentScale: ContentScale,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    var attempt by remember(fallbackSrc) { mutableIntStateOf(0) }
    var failed by remember(fallbackSrc, attempt) { mutableStateOf(false) }
    var loading by remember(fallbackSrc, attempt) { mutableStateOf(true) }
    var aspectRatio by remember(fallbackSrc) { mutableStateOf<Float?>(null) }

    val activeSrc = if (attempt > 0) fallbackSrc else src
    val request = remember(activeSrc, attempt) {
        val data: Any = when {
            activeSrc.startsWith("asset:") -> "file:///android_asset/" + activeSrc.removePrefix("asset:")
            activeSrc.startsWith("http") -> activeSrc
            activeSrc.isBlank() -> ""
            else -> java.io.File(activeSrc)
        }
        coil.request.ImageRequest.Builder(context)
            .data(data)
            .size(coil.size.Size(coil.size.Dimension(1600), coil.size.Dimension(4096)))
            .scale(coil.size.Scale.FIT)
            .allowHardware(false)
            .crossfade(false)
            .apply {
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

    Box(
        Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { onTap() } },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = contentScale,
            colorFilter = readerColorFilter(filter),
            onLoading = {
                if (aspectRatio == null) loading = true
                failed = false
            },
            onSuccess = { state ->
                val size = state.painter.intrinsicSize
                if (size.width > 0f && size.height > 0f) {
                    aspectRatio = (size.width / size.height).coerceIn(0.05f, 10f)
                }
                loading = false
                failed = false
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
            CircularProgressIndicator(
                color = PinkHot,
                trackColor = Lilac.copy(alpha = 0.25f),
                strokeWidth = 3.dp,
                modifier = Modifier.size(28.dp)
            )
        }
        if (failed) {
            PageRetry { attempt++ }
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
