package com.kurizu.kizuna.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Bookmark
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Night
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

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
    var paragraphs by remember(chapter.id) { mutableStateOf<List<String>?>(null) }
    var loadError by remember(chapter.id) { mutableStateOf<String?>(null) }
    var retryTick by remember(chapter.id) { mutableStateOf(0) }
    var chrome by remember { mutableStateOf(true) }
    var showChapters by remember { mutableStateOf(false) }
    var showTypography by remember { mutableStateOf(false) }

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
        "gray" -> Triple(Color(0xFF2B2A33), Color(0xFFEBE6F2), Color(0xFFA99EB8))
        else -> Triple(Color(0xFF14081F), Color(0xFFF0E6FA), Color(0xFFA892C4))
    }

    val fontFamily = when (settings.novelFontFamily) {
        "sans" -> QuicksandFamily
        "mono" -> FontFamily.Monospace
        else -> FontFamily.Serif
    }
    val fontSizeSp = settings.novelFontSize.coerceIn(14, 28)
    val lineHeightSp = (fontSizeSp * 1.62f).toInt()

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
                start = 22.dp,
                end = 22.dp,
                top = 92.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        "This chapter doesn't contain any readable text.",
                        fontFamily = QuicksandFamily,
                        fontSize = 14.sp,
                        color = mutedColor
                    )
                }
            } else {
                itemsIndexed(loadedList, key = { idx, _ -> "p#$idx" }) { _, para ->
                    Text(
                        text = para,
                        fontFamily = fontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        color = textColor
                    )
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
                                vm.saveProgress(manga.id, chapter.id, loadedList.lastIndex.coerceAtLeast(0), loadedList.size.coerceAtLeast(1), markRead = true)
                                onOpenReader(manga.id, nextChapter.id)
                            }
                        }
                    }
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
                            listOf(Ink.copy(alpha = 0.96f), Ink.copy(alpha = 0.6f), Color.Transparent)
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
                    onClick = onBack
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        manga.title,
                        fontFamily = ChangoFamily,
                        fontSize = 16.sp,
                        color = Paper,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val pct = if (loadedList.isEmpty()) 100 else ((currentParagraph + 1) * 100 / loadedList.size).coerceIn(0, 100)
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
                        onClick = onEditChapter
                    )
                    Spacer(Modifier.width(6.dp))
                }
                val isBookmarked = bookmarks.any {
                    it.mangaId == manga.id && it.chapterId == chapter.id && it.page == currentParagraph
                }
                IconButtonPixel(
                    icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                    accent = if (isBookmarked) PinkHot else Mist,
                    onClick = {
                        val snippet = loadedList.getOrNull(currentParagraph).orEmpty()
                        vm.toggleBookmark(manga.id, chapter.id, currentParagraph, snippet)
                    }
                )
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.FormatListBulleted,
                    contentDescription = "Chapters",
                    accent = Mist,
                    onClick = { showChapters = true }
                )
                Spacer(Modifier.width(6.dp))
                IconButtonPixel(
                    icon = Icons.Default.TextFields,
                    contentDescription = "Typography settings",
                    accent = LocalAccent.current,
                    onClick = { showTypography = true }
                )
            }
        }

        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Ink.copy(alpha = 0.72f), Ink.copy(alpha = 0.97f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    "ch ${currentIdx + 1}/${readingChapters.size} · ${fontSizeSp}sp",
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
                            vm.saveProgress(manga.id, chapter.id, loadedList.lastIndex.coerceAtLeast(0), loadedList.size.coerceAtLeast(1), markRead = true)
                            onOpenReader(manga.id, it.id)
                        }
                    }
                )
            }
        }
    }
    }

    if (showTypography) {
        val palette = LocalKizunaPalette.current
        Dialog(
            onDismissRequest = { showTypography = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                WindowCard(
                    title = "novel.font",
                    badge = "${fontSizeSp}sp",
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                ) {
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
                    Spacer(Modifier.height(6.dp))
                    Text("font style", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("serif" to "serif", "sans" to "sans", "mono" to "mono").forEach { (key, label) ->
                            KizunaChip(label, selected = settings.novelFontFamily == key) {
                                vm.updateSettings { it.copy(novelFontFamily = key) }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("paper theme", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("black" to "night", "sepia" to "sepia", "white" to "paper", "gray" to "gray").forEach { (key, label) ->
                            KizunaChip(label, selected = settings.readerBackground == key) {
                                vm.updateSettings { it.copy(readerBackground = key) }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    PixelButton("done", modifier = Modifier.fillMaxWidth()) { showTypography = false }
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
                            val isCurrent = ch.id == chapter.id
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
                                        showChapters = false
                                        if (ch.id != chapter.id) onOpenReader(manga.id, ch.id)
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
                                    Text("now", fontFamily = SilkscreenFamily, fontSize = 7.sp, color = PinkHot)
                                }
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
