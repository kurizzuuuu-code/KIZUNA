package com.kurizu.kizuna.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Bookmark
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelTextField
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.imageModel
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val IMG_PREFIX = "[[IMG:"
private const val IMG_SUFFIX = "]]"

internal fun parseInlineImage(block: String): String? {
    val t = block.trim()
    return if (t.startsWith(IMG_PREFIX) && t.endsWith(IMG_SUFFIX)) {
        t.removePrefix(IMG_PREFIX).removeSuffix(IMG_SUFFIX).trim().takeIf { it.isNotBlank() }
    } else null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovelReaderScreen(
    manga: Manga,
    chapter: Chapter,
    settings: Settings,
    bookmarks: List<Bookmark> = emptyList(),
    vm: KizunaViewModel,
    onBack: () -> Unit,
    onOpenReader: (String, String) -> Unit,
    onEditChapter: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var paragraphs by remember(chapter.id) { mutableStateOf<List<String>?>(null) }
    var loadError by remember(chapter.id) { mutableStateOf<String?>(null) }
    var retryTick by remember(chapter.id) { mutableIntStateOf(0) }
    var chrome by remember { mutableStateOf(true) }
    var showChapters by remember { mutableStateOf(false) }
    var showTypography by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember(chapter.id) { mutableStateOf("") }
    var searchMatchIdx by remember(chapter.id, searchQuery) { mutableIntStateOf(0) }
    var lightboxImage by remember { mutableStateOf<String?>(null) }
    var selectedParagraph by remember { mutableStateOf<Pair<Int, String>?>(null) }

    LaunchedEffect(chapter.id, retryTick) {
        paragraphs = null
        loadError = null
        vm.novelParagraphsFor(manga.id, chapter.id)
            .onSuccess { paragraphs = it }
            .onFailure { loadError = vm.friendlyError(it) }
    }

    val (bgColor, textColor, mutedColor) = when (settings.readerBackground) {
        "white" -> Triple(Color(0xFFFAF8F5), Color(0xFF1F1A24), Color(0xFF6B5F75))
        "sepia" -> Triple(Color(0xFFF4ECD8), Color(0xFF3A2B1C), Color(0xFF7A634C))
        "gray" -> Triple(Color(0xFF23242B), Color(0xFFEBE6F2), Color(0xFFA29AB0))
        else -> Triple(Color(0xFF100A18), Color(0xFFF0E6FA), Color(0xFFA892C4))
    }

    val fontFamily = when (settings.novelFontFamily) {
        "sans" -> QuicksandFamily
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Serif
    }
    val fontSizeSp = settings.novelFontSize.coerceIn(14, 28)
    val lineMult = settings.novelLineHeight.coerceIn(1.2f, 2.2f)
    val lineHeightSp = (fontSizeSp * lineMult).toInt()
    val marginH = settings.novelMarginHorizontal.coerceIn(10, 40)
    val paraGap = settings.novelParagraphSpacing.coerceIn(8, 28)
    val textAlign = if (settings.novelTextAlign == "justify") TextAlign.Justify else TextAlign.Start

    val readingChapters = remember(manga.chapters) { manga.readingOrderChapters }
    val currentIdx = readingChapters.indexOfFirst { it.id == chapter.id }
    val prevChapter = if (currentIdx > 0) readingChapters.getOrNull(currentIdx - 1) else null
    val nextChapter = if (currentIdx >= 0) readingChapters.getOrNull(currentIdx + 1) else null

    val loadedList = paragraphs
    if (loadError != null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(title = "novel.err", badge = "oops") {
                Text(
                    loadError.orEmpty(),
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = LocalKizunaPalette.current.cardText
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("retry") { retryTick++ }
                    PixelButton("back", accent = Mist, onClick = onBack)
                }
            }
        }
        return
    }
    if (loadedList == null) {
        Box(
            Modifier
                .fillMaxSize()
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                KizunaLoadingMascot(size = 100.dp)
                Spacer(Modifier.height(10.dp))
                Text("opening chapter...", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = Lilac)
            }
        }
        return
    }

    val searchMatches = remember(loadedList, searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) emptyList()
        else loadedList.mapIndexedNotNull { idx, p ->
            if (parseInlineImage(p) == null && p.contains(q, ignoreCase = true)) idx else null
        }
    }

    key(chapter.id) {
        val startIdx = if (chapter.lastPage > 0) {
            (chapter.lastPage + 1).coerceIn(0, loadedList.size)
        } else 0
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)

        val currentParagraph by remember(loadedList.size) {
            derivedStateOf {
                (listState.firstVisibleItemIndex - 1).coerceIn(0, (loadedList.size - 1).coerceAtLeast(0))
            }
        }
        val reachedBottom by remember(loadedList.size) {
            derivedStateOf {
                val info = listState.layoutInfo
                loadedList.isNotEmpty() &&
                    info.totalItemsCount > 0 &&
                    info.visibleItemsInfo.isNotEmpty() &&
                    !listState.canScrollForward
            }
        }
        val latestParagraph by rememberUpdatedState(currentParagraph)
        val latestReachedBottom by rememberUpdatedState(reachedBottom)

        LaunchedEffect(chapter.id, currentParagraph, reachedBottom) {
            if (!reachedBottom) delay(450)
            vm.saveProgress(
                mangaId = manga.id,
                chapterId = chapter.id,
                page = currentParagraph,
                totalPages = loadedList.size.coerceAtLeast(1),
                markRead = reachedBottom
            )
        }

        DisposableEffect(chapter.id) {
            onDispose {
                vm.saveProgress(
                    mangaId = manga.id,
                    chapterId = chapter.id,
                    page = latestParagraph,
                    totalPages = loadedList.size.coerceAtLeast(1),
                    markRead = latestReachedBottom
                )
            }
        }

        val pct = if (loadedList.isEmpty()) 100 else ((currentParagraph + 1) * 100 / loadedList.size).coerceIn(0, 100)

        Box(
            Modifier
                .fillMaxSize()
                .background(bgColor)
                .pointerInput(Unit) {
                    detectTapGestures { chrome = !chrome }
                }
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = marginH.dp,
                    end = marginH.dp,
                    top = 92.dp,
                    bottom = 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(paraGap.dp)
            ) {
                item(key = "title_header") {
                    Column(Modifier.padding(bottom = 12.dp)) {
                        Text(
                            manga.title,
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            chapter.title,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (fontSizeSp + 5).sp,
                            lineHeight = ((fontSizeSp + 5) * 1.3f).sp,
                            color = textColor
                        )
                    }
                }

                if (loadedList.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "This chapter doesn't contain any readable text yet.",
                            fontFamily = QuicksandFamily,
                            fontSize = 14.sp,
                            color = mutedColor
                        )
                    }
                } else {
                    itemsIndexed(loadedList, key = { idx, _ -> "p#$idx" }) { idx, block ->
                        val imgSrc = parseInlineImage(block)
                        if (imgSrc != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(mutedColor.copy(alpha = 0.12f))
                                    .clickable { lightboxImage = imgSrc },
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = imageModel(context, imgSrc),
                                    contentDescription = "Novel illustration",
                                    contentScale = ContentScale.FillWidth,
                                    placeholder = ColorPainter(mutedColor.copy(alpha = 0.15f)),
                                    error = ColorPainter(mutedColor.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp)
                                )
                            }
                        } else {
                            val isMatch = searchQuery.trim().length >= 2 &&
                                block.contains(searchQuery.trim(), ignoreCase = true)
                            val isBookmarkedPara = bookmarks.any {
                                it.mangaId == manga.id && it.chapterId == chapter.id && it.page == idx
                            }
                            Text(
                                text = block,
                                fontFamily = fontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp.sp,
                                textAlign = textAlign,
                                color = textColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        when {
                                            isMatch -> Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(LocalAccent.current.copy(alpha = 0.26f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                            isBookmarkedPara -> Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(PinkHot.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                            else -> Modifier
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = { chrome = !chrome },
                                        onLongClick = { selectedParagraph = idx to block }
                                    )
                            )
                        }
                    }
                }

                item(key = "chapter_footer") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "— end of ${chapter.title} —",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (prevChapter != null) {
                                PixelButton("prev ch", accent = Mist) {
                                    onOpenReader(manga.id, prevChapter.id)
                                }
                            }
                            if (nextChapter != null) {
                                PixelButton("next chapter →") {
                                    vm.saveProgress(
                                        manga.id,
                                        chapter.id,
                                        loadedList.lastIndex.coerceAtLeast(0),
                                        loadedList.size.coerceAtLeast(1),
                                        markRead = true
                                    )
                                    onOpenReader(manga.id, nextChapter.id)
                                }
                            }
                        }
                    }
                }
            }

            // Moon+ Reader subtle mini status bar when chrome is hidden
            if (!chrome && settings.novelShowMiniBar) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(bgColor.copy(alpha = 0.92f))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(mutedColor.copy(alpha = 0.22f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct / 100f)
                                .height(2.dp)
                                .background(LocalAccent.current)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            chapter.title,
                            fontFamily = QuicksandFamily,
                            fontSize = 10.sp,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "ch ${currentIdx + 1}/${readingChapters.size} · $pct%",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = mutedColor
                        )
                    }
                }
            }

            if (settings.readerBrightness < 0.99f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (1f - settings.readerBrightness) * 0.72f))
                )
            }

            // Top chrome bar + optional in-chapter search bar
            AnimatedVisibility(
                visible = chrome || showSearch,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButtonPixel(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            accent = Mist,
                            onClick = onBack
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                manga.title,
                                fontFamily = ChangoFamily,
                                fontSize = 15.sp,
                                color = Paper,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${chapter.title} · $pct%",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Lilac,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onEditChapter != null) {
                            IconButtonPixel(
                                icon = Icons.Default.Edit,
                                contentDescription = "Edit chapter",
                                accent = Mist,
                                size = 34.dp,
                                onClick = onEditChapter
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Search,
                            contentDescription = "Search in chapter",
                            accent = if (showSearch) LocalAccent.current else Mist,
                            size = 34.dp,
                            onClick = { showSearch = !showSearch }
                        )
                        Spacer(Modifier.width(5.dp))
                        val isBookmarked = bookmarks.any {
                            it.mangaId == manga.id && it.chapterId == chapter.id && it.page == currentParagraph
                        }
                        IconButtonPixel(
                            icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                            accent = if (isBookmarked) PinkHot else Mist,
                            size = 34.dp,
                            onClick = {
                                val snippet = loadedList.getOrNull(currentParagraph)
                                    ?.takeIf { parseInlineImage(it) == null }
                                    .orEmpty()
                                vm.toggleBookmark(manga.id, chapter.id, currentParagraph, snippet)
                            }
                        )
                        Spacer(Modifier.width(5.dp))
                        IconButtonPixel(
                            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                            contentDescription = "Chapters",
                            accent = Mist,
                            size = 34.dp,
                            onClick = { showChapters = true }
                        )
                        Spacer(Modifier.width(5.dp))
                        IconButtonPixel(
                            icon = Icons.Default.TextFields,
                            contentDescription = "Visual options",
                            accent = LocalAccent.current,
                            size = 34.dp,
                            onClick = { showTypography = true }
                        )
                    }
                    if (showSearch) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PixelTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "find in chapter...",
                                leadingIcon = Icons.Default.Search,
                                modifier = Modifier.weight(1f)
                            )
                            if (searchMatches.isNotEmpty()) {
                                Text(
                                    "${(searchMatchIdx % searchMatches.size) + 1}/${searchMatches.size}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = Paper
                                )
                                IconButtonPixel(
                                    icon = Icons.Default.ChevronRight,
                                    contentDescription = "Next match",
                                    accent = LocalAccent.current,
                                    size = 32.dp
                                ) {
                                    val target = searchMatches[searchMatchIdx % searchMatches.size]
                                    searchMatchIdx++
                                    scope.launch { listState.animateScrollToItem(target + 1) }
                                }
                            }
                            IconButtonPixel(
                                icon = Icons.Default.Close,
                                contentDescription = "Close search",
                                accent = Mist,
                                size = 32.dp
                            ) {
                                searchQuery = ""
                                showSearch = false
                            }
                        }
                    }
                }
            }

            // Bottom chrome bar with live Moon+ Reader chapter scrubber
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
                                listOf(Color.Transparent, Ink.copy(alpha = 0.82f), Ink.copy(alpha = 0.97f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (loadedList.size > 1) {
                        Slider(
                            value = currentParagraph.toFloat(),
                            onValueChange = { v ->
                                scope.launch { listState.scrollToItem(v.toInt() + 1) }
                            },
                            valueRange = 0f..loadedList.lastIndex.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.height(26.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButtonPixel(
                            icon = Icons.Default.ChevronLeft,
                            contentDescription = "Previous chapter",
                            accent = Mist,
                            onClick = { prevChapter?.let { onOpenReader(manga.id, it.id) } }
                        )
                        Text(
                            "ch ${currentIdx + 1}/${readingChapters.size} · $pct% · ${fontSizeSp}sp",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac,
                            modifier = Modifier.weight(1f)
                        )
                        IconButtonPixel(
                            icon = Icons.Default.ChevronRight,
                            contentDescription = "Next chapter",
                            accent = LocalAccent.current,
                            onClick = {
                                nextChapter?.let {
                                    vm.saveProgress(
                                        manga.id,
                                        chapter.id,
                                        loadedList.lastIndex.coerceAtLeast(0),
                                        loadedList.size.coerceAtLeast(1),
                                        markRead = true
                                    )
                                    onOpenReader(manga.id, it.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Moon+ Reader Visual Options dialog
    if (showTypography) {
        val palette = LocalKizunaPalette.current
        Dialog(
            onDismissRequest = { showTypography = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                WindowCard(
                    title = "reader.visual",
                    badge = "${fontSizeSp}sp",
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("font size · ${fontSizeSp}sp", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Slider(
                            value = fontSizeSp.toFloat(),
                            onValueChange = { v -> vm.updateSettings { it.copy(novelFontSize = v.toInt()) } },
                            valueRange = 14f..28f,
                            steps = 13,
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                            )
                        )
                        Text("line spacing · ${String.format("%.2fx", lineMult)}", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Slider(
                            value = lineMult,
                            onValueChange = { v -> vm.updateSettings { it.copy(novelLineHeight = v) } },
                            valueRange = 1.2f..2.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                            )
                        )
                        Text("brightness · ${(settings.readerBrightness * 100).toInt()}%", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Slider(
                            value = settings.readerBrightness.coerceIn(0.25f, 1f),
                            onValueChange = { v -> vm.updateSettings { it.copy(readerBrightness = v) } },
                            valueRange = 0.25f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                            )
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("font family", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("serif" to "serif", "sans" to "sans", "mono" to "mono").forEach { (id, label) ->
                                KizunaChip(label, selected = settings.novelFontFamily == id) {
                                    vm.updateSettings { it.copy(novelFontFamily = id) }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("margins & alignment", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(12 to "narrow", 22 to "normal", 34 to "wide").forEach { (dpVal, label) ->
                                KizunaChip(label, selected = marginH == dpVal) {
                                    vm.updateSettings { it.copy(novelMarginHorizontal = dpVal) }
                                }
                            }
                            KizunaChip("left", selected = settings.novelTextAlign != "justify") {
                                vm.updateSettings { it.copy(novelTextAlign = "left") }
                            }
                            KizunaChip("justify", selected = settings.novelTextAlign == "justify") {
                                vm.updateSettings { it.copy(novelTextAlign = "justify") }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("paper theme", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "black" to "night",
                                "sepia" to "sepia",
                                "white" to "paper",
                                "gray" to "slate"
                            ).forEach { (id, label) ->
                                KizunaChip(label, selected = settings.readerBackground == id) {
                                    vm.updateSettings { it.copy(readerBackground = id) }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("mini status bar", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft, modifier = Modifier.weight(1f))
                            KizunaChip(
                                text = if (settings.novelShowMiniBar) "on" else "off",
                                selected = settings.novelShowMiniBar
                            ) {
                                vm.updateSettings { it.copy(novelShowMiniBar = !it.novelShowMiniBar) }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        PixelButton("done", modifier = Modifier.fillMaxWidth()) { showTypography = false }
                    }
                }
            }
        }
    }

    // Long-press paragraph quote menu (Bookmark / Copy)
    selectedParagraph?.let { (idx, para) ->
        val palette = LocalKizunaPalette.current
        AlertDialog(
            onDismissRequest = { selectedParagraph = null },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("quote.tools", fontFamily = ChangoFamily, fontSize = 19.sp, color = palette.cardText) },
            text = {
                Text(
                    "“${para.take(220)}${if (para.length > 220) "…" else ""}”",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.toggleBookmark(manga.id, chapter.id, idx, para)
                        selectedParagraph = null
                    }
                ) {
                    Text("bookmark ♡", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(para))
                        selectedParagraph = null
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ContentCopy, null, tint = palette.cardTextSoft, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("copy", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = palette.cardTextSoft)
                    }
                }
            }
        )
    }

    // Full-screen pinch-to-zoom illustration lightbox (Moon+ Reader style)
    lightboxImage?.let { imgSrc ->
        var scale by remember(imgSrc) { mutableFloatStateOf(1f) }
        var offset by remember(imgSrc) { mutableStateOf(Offset.Zero) }
        Dialog(
            onDismissRequest = { lightboxImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.96f))
                    .pointerInput(imgSrc) {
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
                    .pointerInput(imgSrc) {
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
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageModel(context, imgSrc),
                    contentDescription = "Zoomed illustration",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(14.dp)
                ) {
                    IconButtonPixel(
                        icon = Icons.Default.Close,
                        contentDescription = "Close illustration",
                        accent = Mist,
                        onClick = { lightboxImage = null }
                    )
                }
            }
        }
    }

    if (showChapters) {
        val palette = LocalKizunaPalette.current
        Dialog(
            onDismissRequest = { showChapters = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                WindowCard(
                    title = "chapters.list",
                    badge = "${readingChapters.size}",
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(readingChapters, key = { it.id }) { ch ->
                            val isCurrent = ch.id == chapter.id
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isCurrent) LocalAccent.current else palette.chipBg)
                                    .border(2.dp, palette.border, RoundedCornerShape(9.dp))
                                    .clickable {
                                        showChapters = false
                                        if (!isCurrent) onOpenReader(manga.id, ch.id)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .alpha(if (ch.read && !isCurrent) 0.55f else 1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    ch.number.ifBlank { "•" },
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = if (isCurrent) Ink else palette.cardTextSoft,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    ch.title,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (isCurrent) Ink else palette.cardText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PixelButton("close", accent = Mist, modifier = Modifier.fillMaxWidth()) {
                        showChapters = false
                    }
                }
            }
        }
    }
}
