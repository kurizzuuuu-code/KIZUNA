package com.kurizu.kizuna.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
import com.kurizu.kizuna.data.NovelTranslator
import com.kurizu.kizuna.data.NovelTtsEngine
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.NovelPage
import com.kurizu.kizuna.ui.components.NovelPageSlice
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelTextField
import com.kurizu.kizuna.ui.components.RealPageCurlContainer
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.findPageForBlock
import com.kurizu.kizuna.ui.components.imageModel
import com.kurizu.kizuna.ui.components.paginateNovelChapter
import com.kurizu.kizuna.ui.components.rememberRealPageCurlController
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Ink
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

private data class LoadedNovelChapter(
    val chapter: Chapter,
    val blocks: List<String>
)

private sealed class NovelFeedItem(val key: String, val type: String, val chapterId: String) {
    data class ChapterHeader(
        val chapter: Chapter,
        val isFirst: Boolean,
        val totalBlocks: Int
    ) : NovelFeedItem("hdr:${chapter.id}", "header", chapter.id)

    data class TextBlock(
        val chapter: Chapter,
        val blockIndex: Int,
        val totalBlocks: Int,
        val text: String
    ) : NovelFeedItem("txt:${chapter.id}:$blockIndex", "text", chapter.id)

    data class ImageBlock(
        val chapter: Chapter,
        val blockIndex: Int,
        val totalBlocks: Int,
        val src: String
    ) : NovelFeedItem("img:${chapter.id}:$blockIndex", "image", chapter.id)

    data class EmptyBlock(
        val chapter: Chapter
    ) : NovelFeedItem("empty:${chapter.id}", "empty", chapter.id)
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
    onEditChapter: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val readingChapters = remember(manga.chapters) { manga.readingOrderChapters }

    var loadedChapters by remember(chapter.id) { mutableStateOf<List<LoadedNovelChapter>>(emptyList()) }
    var initialLoading by remember(chapter.id) { mutableStateOf(true) }
    var loadError by remember(chapter.id) { mutableStateOf<String?>(null) }
    var retryTick by remember(chapter.id) { mutableIntStateOf(0) }
    var loadingNext by remember(chapter.id) { mutableStateOf(false) }
    var nextError by remember(chapter.id) { mutableStateOf<String?>(null) }

    var chrome by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var showTypography by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember(chapter.id) { mutableStateOf("") }
    var searchMatchIdx by remember(chapter.id, searchQuery) { mutableIntStateOf(0) }
    var lightboxImage by remember { mutableStateOf<String?>(null) }
    var selectedParagraph by remember { mutableStateOf<Triple<String, Int, String>?>(null) } // (chapterId, idx, text)
    var ttsVisible by remember { mutableStateOf(false) }
    var ttsPlaying by remember { mutableStateOf(false) }
    var ttsBlockIdx by remember(chapter.id) { mutableIntStateOf(-1) }
    var ttsError by remember { mutableStateOf<String?>(null) }
    var showTtsTune by remember { mutableStateOf(false) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var translatedByChapter by remember(manga.id, settings.novelTranslateSource, settings.novelTranslateMode, manga.translationGlossary) {
        mutableStateOf<Map<String, Pair<String, List<String>>>>(emptyMap())
    }
    var completedTranslationIds by remember(manga.id, settings.novelTranslateSource, settings.novelTranslateMode, manga.translationGlossary) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var activeChapterId by remember(chapter.id) { mutableStateOf(chapter.id) }
    var translateStatus by remember { mutableStateOf<String?>(null) }
    var prefetchStatus by remember { mutableStateOf<String?>(null) }
    var translateError by remember { mutableStateOf<String?>(null) }
    var translateRetryTick by remember { mutableIntStateOf(0) }

    // Translate any loaded chapters (Korean / Chinese -> English) with live progressive batch updates
    LaunchedEffect(
        loadedChapters,
        settings.novelTranslateEnabled,
        settings.novelTranslateSource,
        settings.novelTranslateMode,
        settings.geminiApiKey,
        manga.translationGlossary,
        translateRetryTick
    ) {
        if (!settings.novelTranslateEnabled) {
            translateStatus = null
            prefetchStatus = null
            translateError = null
            return@LaunchedEffect
        }
        translateError = null
        val pending = loadedChapters.filter { it.chapter.id !in completedTranslationIds }
        for (loaded in pending) {
            val res = runCatching {
                NovelTranslator.translateChapter(
                    context = context,
                    mangaId = manga.id,
                    chapterId = loaded.chapter.id,
                    blocks = loaded.blocks,
                    requestedLang = settings.novelTranslateSource,
                    mode = settings.novelTranslateMode,
                    geminiApiKey = settings.geminiApiKey,
                    geminiModel = settings.geminiModel,
                    glossary = manga.translationGlossary,
                    onProgress = { _, _, status -> translateStatus = status },
                    onPartialResult = { partial ->
                        translatedByChapter = translatedByChapter + (loaded.chapter.id to partial)
                    }
                )
            }
            res.onSuccess { pair ->
                translatedByChapter = translatedByChapter + (loaded.chapter.id to pair)
                completedTranslationIds = completedTranslationIds + loaded.chapter.id
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                translateError = err.message ?: "Translation failed."
            }
        }
        translateStatus = null
    }

    // Continuous background lookahead: while reading, pre-translate the next 2–3 upcoming chapters
    // so scrolling or turning into the next chapter displays translated English instantly.
    LaunchedEffect(
        activeChapterId,
        loadedChapters.size,
        completedTranslationIds.size,
        settings.novelTranslateEnabled,
        settings.novelTranslateSource,
        settings.novelTranslateMode,
        settings.geminiApiKey,
        manga.translationGlossary,
        translateRetryTick
    ) {
        if (!settings.novelTranslateEnabled || loadedChapters.isEmpty()) {
            prefetchStatus = null
            return@LaunchedEffect
        }
        // Wait until all currently visible chapters finish translating first
        if (loadedChapters.any { it.chapter.id !in completedTranslationIds }) return@LaunchedEffect

        val effMode = NovelTranslator.effectiveMode(
            settings.novelTranslateMode,
            settings.geminiApiKey.isNotBlank()
        )
        val lookaheadCount = if (effMode == NovelTranslator.MODE_ONLINE) 3 else 2
        val activeIdx = readingChapters.indexOfFirst { it.id == activeChapterId }
        val lastLoadedIdx = readingChapters.indexOfFirst { it.id == loadedChapters.lastOrNull()?.chapter?.id }
        val anchorIdx = maxOf(activeIdx, lastLoadedIdx)
        if (anchorIdx < 0) return@LaunchedEffect

        val upcoming = (1..lookaheadCount).mapNotNull { offset ->
            readingChapters.getOrNull(anchorIdx + offset)
        }
        if (upcoming.isEmpty()) {
            prefetchStatus = null
            return@LaunchedEffect
        }

        val downloadedOfflinePacks = if (effMode == NovelTranslator.MODE_OFFLINE) {
            NovelTranslator.downloadedModels()
        } else emptySet()

        var readyCount = 0
        for (nextCh in upcoming) {
            val alreadyInMemory = nextCh.id in completedTranslationIds
            val alreadyOnDisk = alreadyInMemory || NovelTranslator.hasCachedTranslation(
                context = context,
                mangaId = manga.id,
                chapterId = nextCh.id,
                requestedLang = settings.novelTranslateSource,
                mode = settings.novelTranslateMode,
                hasGeminiKey = settings.geminiApiKey.isNotBlank(),
                glossary = manga.translationGlossary
            )
            if (alreadyOnDisk) {
                readyCount++
                prefetchStatus = "next $readyCount ${if (readyCount == 1) "chapter" else "chapters"} translated & ready"
                continue
            }

            if (effMode == NovelTranslator.MODE_OFFLINE && downloadedOfflinePacks.isEmpty()) {
                break
            }

            prefetchStatus = "pre-translating ${nextCh.title.take(28)}..."
            val blocks = vm.novelParagraphsFor(manga.id, nextCh.id).getOrNull()
            if (blocks.isNullOrEmpty()) continue

            if (effMode == NovelTranslator.MODE_OFFLINE) {
                val neededLang = if (settings.novelTranslateSource == NovelTranslator.LANG_AUTO) {
                    NovelTranslator.detectLanguage(blocks)
                } else settings.novelTranslateSource
                if (neededLang != null && neededLang !in downloadedOfflinePacks) continue
            }

            val trResult = runCatching {
                NovelTranslator.translateChapter(
                    context = context,
                    mangaId = manga.id,
                    chapterId = nextCh.id,
                    blocks = blocks,
                    requestedLang = settings.novelTranslateSource,
                    mode = settings.novelTranslateMode,
                    geminiApiKey = settings.geminiApiKey,
                    geminiModel = settings.geminiModel,
                    glossary = manga.translationGlossary
                )
            }
            val pair = trResult.getOrElse { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                // Stop background lookahead quietly on rate limit / network error
                break
            }
            translatedByChapter = translatedByChapter + (nextCh.id to pair)
            completedTranslationIds = completedTranslationIds + nextCh.id
            readyCount++
            prefetchStatus = "next $readyCount ${if (readyCount == 1) "chapter" else "chapters"} translated & ready"
            delay(if (effMode == NovelTranslator.MODE_AI) 500L else 200L)
        }
    }

    // Track real reading duration for Stats & Streak Dashboard
    LaunchedEffect(manga.id, chapter.id) {
        while (true) {
            delay(15_000L)
            vm.recordReadingSeconds(15L)
        }
    }

    // Live clock & phone battery percentage for the Moon+ Reader mini bottom bar
    var clockText by remember { mutableStateOf("") }
    var batteryPct by remember { mutableIntStateOf(-1) }
    var batteryCharging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val timeFmt = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
        while (true) {
            clockText = timeFmt.format(java.util.Date())
            val intent = runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            if (intent != null) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
                batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
            delay(15_000)
        }
    }

    // Re-enforce true immersive fullscreen (hide top status bar + bottom Android nav bar)
    // whenever reading without chrome or after closing any dialog
    LaunchedEffect(chrome, showChapters, showTypography, showSearch, lightboxImage, selectedParagraph) {
        val activity = generateSequence(context) {
            (it as? android.content.ContextWrapper)?.baseContext
        }.filterIsInstance<android.app.Activity>().firstOrNull()
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (!chrome && !showSearch) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else if (!settings.readerFullscreen) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Initial chapter load
    LaunchedEffect(chapter.id, retryTick) {
        initialLoading = true
        loadError = null
        nextError = null
        loadedChapters = emptyList()
        vm.novelParagraphsFor(manga.id, chapter.id)
            .onSuccess { blocks ->
                loadedChapters = listOf(LoadedNovelChapter(chapter, blocks))
                initialLoading = false
            }
            .onFailure { err ->
                loadError = vm.friendlyError(err)
                initialLoading = false
            }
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

    if (loadError != null && loadedChapters.isEmpty()) {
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

    if (initialLoading || loadedChapters.isEmpty()) {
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

    val displayChapters = remember(loadedChapters, translatedByChapter, settings.novelTranslateEnabled) {
        if (!settings.novelTranslateEnabled) {
            loadedChapters
        } else {
            loadedChapters.map { loaded ->
                val tr = translatedByChapter[loaded.chapter.id]?.second
                if (tr != null && tr.size == loaded.blocks.size) loaded.copy(blocks = tr) else loaded
            }
        }
    }

    // Flatten all loaded chapters into a single continuous feed
    val feedItems = remember(displayChapters) {
        buildList {
            displayChapters.forEachIndexed { chIdx, loaded ->
                val ch = loaded.chapter
                val total = loaded.blocks.size
                add(NovelFeedItem.ChapterHeader(ch, isFirst = chIdx == 0, totalBlocks = total))
                if (loaded.blocks.isEmpty()) {
                    add(NovelFeedItem.EmptyBlock(ch))
                } else {
                    loaded.blocks.forEachIndexed { bIdx, block ->
                        val imgSrc = parseInlineImage(block)
                        if (imgSrc != null) {
                            add(NovelFeedItem.ImageBlock(ch, bIdx, total, imgSrc))
                        } else {
                            add(NovelFeedItem.TextBlock(ch, bIdx, total, block))
                        }
                    }
                }
            }
        }
    }

    val lastLoadedChapter = loadedChapters.last().chapter
    val lastLoadedGlobalIdx = readingChapters.indexOfFirst { it.id == lastLoadedChapter.id }
    val hasMoreChapters = lastLoadedGlobalIdx >= 0 && lastLoadedGlobalIdx < readingChapters.lastIndex
    val upcomingChapter = if (hasMoreChapters) readingChapters.getOrNull(lastLoadedGlobalIdx + 1) else null

    fun loadNextChapter() {
        val target = upcomingChapter ?: return
        if (loadingNext || loadedChapters.any { it.chapter.id == target.id }) return
        loadingNext = true
        nextError = null
        scope.launch {
            vm.novelParagraphsFor(manga.id, target.id)
                .onSuccess { blocks ->
                    if (loadedChapters.none { it.chapter.id == target.id }) {
                        loadedChapters = loadedChapters + LoadedNovelChapter(target, blocks)
                    }
                    loadingNext = false
                }
                .onFailure { err ->
                    nextError = vm.friendlyError(err)
                    loadingNext = false
                }
        }
    }

    val searchMatches = remember(feedItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) emptyList()
        else feedItems.mapIndexedNotNull { idx, item ->
            if (item is NovelFeedItem.TextBlock && item.text.contains(q, ignoreCase = true)) idx else null
        }
    }

    key(chapter.id) {
        val isHorizontal = settings.novelReadingMode == "horizontal"
        val firstBlocks = displayChapters.firstOrNull()?.blocks.orEmpty()
        val firstBlocksCount = firstBlocks.size
        val startIdx = if (chapter.lastPage > 0) {
            (chapter.lastPage + 1).coerceIn(0, firstBlocksCount)
        } else 0
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)

        // Horizontal paged state
        val curlController = rememberRealPageCurlController()
        val focusRequester = remember { FocusRequester() }
        var pagedPages by remember(chapter.id) { mutableStateOf<List<NovelPage>>(emptyList()) }
        var pagedIndex by remember(chapter.id) { mutableIntStateOf(0) }
        var pagedInitialized by remember(chapter.id) { mutableStateOf(false) }
        var anchorBlockForRepagination by remember(chapter.id) {
            mutableIntStateOf(chapter.lastPage.coerceIn(0, (firstBlocksCount - 1).coerceAtLeast(0)))
        }

        LaunchedEffect(isHorizontal) {
            if (isHorizontal) {
                runCatching { focusRequester.requestFocus() }
            }
        }

        // Track which chapter + paragraph is currently at top of viewport (vertical mode)
        val verticalPosition by remember(feedItems) {
            derivedStateOf {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, (feedItems.size - 1).coerceAtLeast(0))
                when (val item = feedItems.getOrNull(idx)) {
                    is NovelFeedItem.ChapterHeader -> Triple(item.chapter, 0, item.totalBlocks)
                    is NovelFeedItem.TextBlock -> Triple(item.chapter, item.blockIndex, item.totalBlocks)
                    is NovelFeedItem.ImageBlock -> Triple(item.chapter, item.blockIndex, item.totalBlocks)
                    is NovelFeedItem.EmptyBlock -> Triple(item.chapter, 0, 0)
                    null -> Triple(chapter, 0, 0)
                }
            }
        }

        val safePagedIndex = pagedIndex.coerceIn(0, (pagedPages.lastIndex).coerceAtLeast(0))
        val currentPagedPage = pagedPages.getOrNull(safePagedIndex)
        val activeChapter = if (isHorizontal) chapter else verticalPosition.first
        LaunchedEffect(activeChapter.id) {
            activeChapterId = activeChapter.id
        }
        val currentParagraph = if (isHorizontal) {
            currentPagedPage?.firstBlockIndex ?: anchorBlockForRepagination
        } else {
            verticalPosition.second
        }
        val activeTotalBlocks = if (isHorizontal) firstBlocksCount else verticalPosition.third

        // Keep anchor block synced so toggling vertical <-> horizontal or changing font size preserves place
        LaunchedEffect(isHorizontal, verticalPosition.second, safePagedIndex, pagedPages) {
            if (isHorizontal) {
                currentPagedPage?.let { anchorBlockForRepagination = it.firstBlockIndex }
            } else {
                anchorBlockForRepagination = verticalPosition.second
            }
        }

        // When switching from horizontal back to vertical, scroll vertical list to current block
        LaunchedEffect(isHorizontal) {
            if (!isHorizontal && pagedInitialized) {
                val targetFeed = (1 + anchorBlockForRepagination).coerceIn(0, (feedItems.lastIndex).coerceAtLeast(0))
                listState.scrollToItem(targetFeed)
            }
        }

        val activeChapterStartFeedIdx = remember(feedItems, activeChapter.id) {
            feedItems.indexOfFirst { it.chapterId == activeChapter.id }.coerceAtLeast(0)
        }

        val activeGlobalIdx = readingChapters.indexOfFirst { it.id == activeChapter.id }
        val prevChapter = if (activeGlobalIdx > 0) readingChapters.getOrNull(activeGlobalIdx - 1) else null
        val nextChapter = if (activeGlobalIdx >= 0) readingChapters.getOrNull(activeGlobalIdx + 1) else null

        val latestNextChapter by rememberUpdatedState(nextChapter)
        val latestFirstBlocksCount by rememberUpdatedState(firstBlocksCount)
        val ttsEngine = remember(chapter.id) {
            NovelTtsEngine(
                context = context,
                onBlockChange = { idx -> ttsBlockIdx = idx },
                onPlayingChange = { playing -> ttsPlaying = playing },
                onChapterDone = {
                    val nxt = latestNextChapter
                    if (nxt != null) {
                        vm.saveProgress(
                            mangaId = manga.id,
                            chapterId = chapter.id,
                            page = (latestFirstBlocksCount - 1).coerceAtLeast(0),
                            totalPages = latestFirstBlocksCount.coerceAtLeast(1),
                            markRead = true
                        )
                        onOpenReader(manga.id, nxt.id)
                    }
                },
                onError = { msg -> ttsError = msg }
            )
        }
        DisposableEffect(ttsEngine) {
            onDispose { ttsEngine.shutdown() }
        }
        LaunchedEffect(settings.ttsSpeed) { ttsEngine.setRate(settings.ttsSpeed) }
        LaunchedEffect(settings.ttsPitch) { ttsEngine.setPitch(settings.ttsPitch) }

        // Auto-follow spoken paragraph in both vertical and horizontal modes
        LaunchedEffect(ttsBlockIdx, isHorizontal, pagedPages) {
            if (ttsBlockIdx < 0) return@LaunchedEffect
            if (isHorizontal) {
                if (pagedPages.isNotEmpty()) {
                    val targetPage = findPageForBlock(pagedPages, ttsBlockIdx)
                    if (targetPage != pagedIndex) pagedIndex = targetPage
                }
            } else {
                val targetFeedIdx = (activeChapterStartFeedIdx + 1 + ttsBlockIdx)
                    .coerceIn(0, (feedItems.lastIndex).coerceAtLeast(0))
                runCatching { listState.animateScrollToItem(targetFeedIdx) }
            }
        }

        val reachedBottomOfFeed by remember(feedItems.size, isHorizontal, safePagedIndex, pagedPages.size) {
            derivedStateOf {
                if (isHorizontal) {
                    pagedPages.isNotEmpty() && safePagedIndex >= pagedPages.lastIndex
                } else {
                    val info = listState.layoutInfo
                    feedItems.isNotEmpty() &&
                        info.totalItemsCount > 0 &&
                        info.visibleItemsInfo.isNotEmpty() &&
                        !listState.canScrollForward
                }
            }
        }

        // Auto-preload next chapter smoothly when user is within 8 items of the end (vertical mode)
        val nearEnd by remember(feedItems.size, isHorizontal) {
            derivedStateOf {
                if (isHorizontal) false
                else {
                    val lastVis = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    feedItems.isNotEmpty() && lastVis >= feedItems.lastIndex - 8
                }
            }
        }
        LaunchedEffect(nearEnd, upcomingChapter?.id, loadingNext, nextError) {
            if (nearEnd && upcomingChapter != null && !loadingNext && nextError == null) {
                loadNextChapter()
            }
        }

        // Automatically mark any earlier chapter in the continuous feed as read once user scrolls into a later chapter
        val markedReadIds = remember(chapter.id) { mutableSetOf<String>() }
        LaunchedEffect(activeChapter.id) {
            val activePosInLoaded = loadedChapters.indexOfFirst { it.chapter.id == activeChapter.id }
            if (activePosInLoaded > 0) {
                for (i in 0 until activePosInLoaded) {
                    val finished = loadedChapters[i]
                    if (markedReadIds.add(finished.chapter.id)) {
                        vm.saveProgress(
                            mangaId = manga.id,
                            chapterId = finished.chapter.id,
                            page = finished.blocks.lastIndex.coerceAtLeast(0),
                            totalPages = finished.blocks.size.coerceAtLeast(1),
                            markRead = true
                        )
                    }
                }
            }
        }

        val latestActiveChapter by rememberUpdatedState(activeChapter)
        val latestParagraph by rememberUpdatedState(currentParagraph)
        val latestTotalBlocks by rememberUpdatedState(activeTotalBlocks)
        val latestReachedBottom by rememberUpdatedState(reachedBottomOfFeed && !hasMoreChapters)

        LaunchedEffect(activeChapter.id, currentParagraph, reachedBottomOfFeed) {
            val atVeryEnd = reachedBottomOfFeed && !hasMoreChapters && activeChapter.id == lastLoadedChapter.id
            if (!atVeryEnd) delay(500)
            vm.saveProgress(
                mangaId = manga.id,
                chapterId = activeChapter.id,
                page = currentParagraph,
                totalPages = activeTotalBlocks.coerceAtLeast(1),
                markRead = atVeryEnd
            )
        }

        DisposableEffect(chapter.id) {
            onDispose {
                vm.saveProgress(
                    mangaId = manga.id,
                    chapterId = latestActiveChapter.id,
                    page = latestParagraph,
                    totalPages = latestTotalBlocks.coerceAtLeast(1),
                    markRead = latestReachedBottom
                )
            }
        }

        val pct = if (isHorizontal && pagedPages.isNotEmpty()) {
            ((safePagedIndex + 1) * 100 / pagedPages.size).coerceIn(0, 100)
        } else if (activeTotalBlocks <= 0) {
            100
        } else {
            ((currentParagraph + 1) * 100 / activeTotalBlocks).coerceIn(0, 100)
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(bgColor)
                .then(
                    if (isHorizontal) {
                        Modifier
                            .focusRequester(focusRequester)
                            .focusable()
                            .onKeyEvent { event ->
                                if (!settings.readerVolumeKeys || event.type != KeyEventType.KeyDown) {
                                    false
                                } else {
                                    when (event.key) {
                                        Key.VolumeUp -> {
                                            curlController.turnPrev()
                                            true
                                        }
                                        Key.VolumeDown -> {
                                            curlController.turnNext()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                            }
                    } else {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { chrome = !chrome }
                        }
                    }
                )
        ) {
            if (isHorizontal) {
                val textMeasurer = rememberTextMeasurer()
                val density = LocalDensity.current

                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val contentWidthPx = with(density) { (maxWidth - (marginH * 2).dp).roundToPx().coerceAtLeast(100) }
                    val topPadDp = 36.dp
                    val bottomPadDp = if (settings.novelShowMiniBar) 48.dp else 28.dp
                    val contentHeightPx = with(density) { (maxHeight - topPadDp - bottomPadDp).roundToPx().coerceAtLeast(120) }

                    val computedPages = remember(
                        chapter.id,
                        firstBlocks,
                        contentWidthPx,
                        contentHeightPx,
                        fontFamily,
                        fontSizeSp,
                        lineHeightSp,
                        paraGap,
                        textAlign
                    ) {
                        paginateNovelChapter(
                            mangaTitle = manga.title,
                            chapter = chapter,
                            blocks = firstBlocks,
                            textMeasurer = textMeasurer,
                            density = density,
                            contentWidthPx = contentWidthPx,
                            contentHeightPx = contentHeightPx,
                            fontFamily = fontFamily,
                            fontSizeSp = fontSizeSp,
                            lineHeightSp = lineHeightSp,
                            paraGapDp = paraGap,
                            textAlign = textAlign
                        )
                    }

                    LaunchedEffect(computedPages) {
                        pagedPages = computedPages
                        val target = findPageForBlock(computedPages, anchorBlockForRepagination)
                        pagedIndex = target.coerceIn(0, (computedPages.lastIndex).coerceAtLeast(0))
                        pagedInitialized = true
                    }

                    val activePages = if (computedPages.isNotEmpty()) computedPages else pagedPages
                    val displayIndex = pagedIndex.coerceIn(0, (activePages.lastIndex).coerceAtLeast(0))

                    RealPageCurlContainer(
                        pageIndex = displayIndex,
                        pageCount = activePages.size,
                        hasPrevChapter = prevChapter != null,
                        hasNextChapter = nextChapter != null,
                        effect = settings.novelPageTurnEffect,
                        turnSpeed = settings.novelPageTurnSpeed,
                        paperBgColor = bgColor,
                        tapZonesEnabled = settings.readerTapZones,
                        reduceMotion = settings.reduceMotion,
                        controller = curlController,
                        onPageChange = { newIdx ->
                            pagedIndex = newIdx.coerceIn(0, (activePages.lastIndex).coerceAtLeast(0))
                        },
                        onPrevChapter = {
                            prevChapter?.let { onOpenReader(manga.id, it.id) }
                        },
                        onNextChapter = {
                            nextChapter?.let { next ->
                                vm.saveProgress(
                                    manga.id,
                                    chapter.id,
                                    (firstBlocksCount - 1).coerceAtLeast(0),
                                    firstBlocksCount.coerceAtLeast(1),
                                    markRead = true
                                )
                                onOpenReader(manga.id, next.id)
                            }
                        },
                        onToggleChrome = { chrome = !chrome },
                        modifier = Modifier.fillMaxSize()
                    ) { idx ->
                        val page = activePages.getOrNull(idx)
                        Column(
                            Modifier
                                .fillMaxSize()
                                .background(bgColor)
                                .padding(
                                    start = marginH.dp,
                                    end = marginH.dp,
                                    top = topPadDp,
                                    bottom = bottomPadDp
                                ),
                            verticalArrangement = Arrangement.spacedBy(paraGap.dp)
                        ) {
                            page?.slices?.forEach { slice ->
                                when (slice) {
                                    is NovelPageSlice.ChapterHeader -> {
                                        Column(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 12.dp)
                                        ) {
                                            Text(
                                                slice.mangaTitle,
                                                fontFamily = SilkscreenFamily,
                                                fontSize = 8.sp,
                                                color = mutedColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                slice.chapterTitle,
                                                fontFamily = fontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (fontSizeSp + 5).sp,
                                                lineHeight = ((fontSizeSp + 5) * 1.3f).sp,
                                                color = textColor
                                            )
                                        }
                                    }

                                    is NovelPageSlice.EmptySlice -> {
                                        Text(
                                            "This chapter doesn't contain any readable text yet.",
                                            fontFamily = QuicksandFamily,
                                            fontSize = 14.sp,
                                            color = mutedColor
                                        )
                                    }

                                    is NovelPageSlice.ImageSlice -> {
                                        NovelInlineIllustration(
                                            src = slice.src,
                                            mutedColor = mutedColor,
                                            onClick = { lightboxImage = slice.src }
                                        )
                                    }

                                    is NovelPageSlice.TextSlice -> {
                                        val q = searchQuery.trim()
                                        val isMatch = q.length >= 2 && slice.text.contains(q, ignoreCase = true)
                                        val isTtsSpeaking = ttsBlockIdx >= 0 && slice.chapterId == chapter.id && slice.blockIndex == ttsBlockIdx
                                        val isBookmarkedPara = bookmarks.any {
                                            it.mangaId == manga.id &&
                                                it.chapterId == slice.chapterId &&
                                                it.page == slice.blockIndex
                                        }
                                        Text(
                                            text = slice.text,
                                            fontFamily = fontFamily,
                                            fontSize = fontSizeSp.sp,
                                            lineHeight = lineHeightSp.sp,
                                            textAlign = textAlign,
                                            color = textColor,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    when {
                                                        isTtsSpeaking -> Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(LocalAccent.current.copy(alpha = 0.30f))
                                                            .padding(horizontal = 6.dp, vertical = 3.dp)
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
                                                .pointerInput(slice.chapterId, slice.blockIndex, slice.fullParagraph) {
                                                    detectTapGestures(
                                                        onLongPress = {
                                                            selectedParagraph = Triple(
                                                                slice.chapterId,
                                                                slice.blockIndex,
                                                                slice.fullParagraph
                                                            )
                                                        }
                                                    )
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = marginH.dp,
                    end = marginH.dp,
                    top = 36.dp,
                    bottom = 64.dp
                ),
                verticalArrangement = Arrangement.spacedBy(paraGap.dp)
            ) {
                items(
                    items = feedItems,
                    key = { it.key },
                    contentType = { it.type }
                ) { item ->
                    when (item) {
                        is NovelFeedItem.ChapterHeader -> {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = if (item.isFirst) 0.dp else 36.dp,
                                        bottom = 12.dp
                                    )
                            ) {
                                if (!item.isFirst) {
                                    HorizontalDivider(
                                        color = mutedColor.copy(alpha = 0.25f),
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(bottom = 24.dp)
                                    )
                                }
                                Text(
                                    if (item.isFirst) manga.title else "NEXT CHAPTER · ${manga.title}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = mutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    item.chapter.title,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (fontSizeSp + 5).sp,
                                    lineHeight = ((fontSizeSp + 5) * 1.3f).sp,
                                    color = textColor
                                )
                            }
                        }

                        is NovelFeedItem.EmptyBlock -> {
                            Text(
                                "This chapter doesn't contain any readable text yet.",
                                fontFamily = QuicksandFamily,
                                fontSize = 14.sp,
                                color = mutedColor
                            )
                        }

                        is NovelFeedItem.ImageBlock -> {
                            NovelInlineIllustration(
                                src = item.src,
                                mutedColor = mutedColor,
                                onClick = { lightboxImage = item.src }
                            )
                        }

                        is NovelFeedItem.TextBlock -> {
                            val q = searchQuery.trim()
                            val isMatch = q.length >= 2 && item.text.contains(q, ignoreCase = true)
                            val isTtsSpeaking = ttsBlockIdx >= 0 && item.chapter.id == chapter.id && item.blockIndex == ttsBlockIdx
                            val isBookmarkedPara = bookmarks.any {
                                it.mangaId == manga.id && it.chapterId == item.chapter.id && it.page == item.blockIndex
                            }
                            Text(
                                text = item.text,
                                fontFamily = fontFamily,
                                fontSize = fontSizeSp.sp,
                                lineHeight = lineHeightSp.sp,
                                textAlign = textAlign,
                                color = textColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        when {
                                            isTtsSpeaking -> Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(LocalAccent.current.copy(alpha = 0.30f))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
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
                                        onLongClick = {
                                            selectedParagraph = Triple(item.chapter.id, item.blockIndex, item.text)
                                        }
                                    )
                            )
                        }
                    }
                }

                // Seamless bottom footer: loading next chapter, retry on error, or end of book
                item(key = "continuous_footer", contentType = "footer") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when {
                            loadingNext -> {
                                KizunaLoadingMascot(size = 56.dp, showBar = false)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "loading ${upcomingChapter?.title ?: "next chapter"}...",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = mutedColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            nextError != null && upcomingChapter != null -> {
                                Text(
                                    nextError.orEmpty(),
                                    fontFamily = QuicksandFamily,
                                    fontSize = 12.sp,
                                    color = PinkHot
                                )
                                Spacer(Modifier.height(8.dp))
                                PixelButton("retry ${upcomingChapter.title.take(18)}") {
                                    loadNextChapter()
                                }
                            }
                            !hasMoreChapters -> {
                                Text(
                                    "— caught up to latest chapter ♡ —",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = mutedColor
                                )
                            }
                        }
                    }
                }
            }
            } // end if (isHorizontal) / else

            // Moon+ Reader subtle mini status bar with live clock & battery %
            if (!chrome && settings.novelShowMiniBar) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(bgColor.copy(alpha = 0.94f))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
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
                    Spacer(Modifier.height(5.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            activeChapter.title,
                            fontFamily = QuicksandFamily,
                            fontSize = 10.sp,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        val sysInfo = buildString {
                            if (isHorizontal && pagedPages.isNotEmpty()) {
                                append("p ${safePagedIndex + 1}/${pagedPages.size} · ")
                            }
                            append("ch ${activeGlobalIdx + 1}/${readingChapters.size} · $pct%")
                            if (clockText.isNotBlank()) append(" · $clockText")
                            if (batteryPct >= 0) {
                                append(if (batteryCharging) " · ⚡$batteryPct%" else " · $batteryPct%")
                            }
                        }
                        Text(
                            sysInfo,
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = mutedColor,
                            maxLines = 1
                        )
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

            // Offline TTS Audiobook Mini Player Bar
            AnimatedVisibility(
                visible = ttsVisible && !chrome,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = if (settings.novelShowMiniBar) 44.dp else 16.dp)
            ) {
                val palette = LocalKizunaPalette.current
                Column(
                    Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.cardBg.copy(alpha = 0.96f))
                        .border(2.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButtonPixel(
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = "Previous paragraph",
                            accent = Mist,
                            size = 32.dp
                        ) { ttsEngine.skipPrev() }
                        IconButtonPixel(
                            icon = if (ttsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (ttsPlaying) "Pause narration" else "Play narration",
                            accent = LocalAccent.current,
                            size = 36.dp
                        ) {
                            ttsError = null
                            if (ttsPlaying) {
                                ttsEngine.pause()
                            } else {
                                val startAt = if (ttsBlockIdx >= 0) ttsBlockIdx else currentParagraph
                                ttsEngine.play(firstBlocks, startAt)
                            }
                        }
                        IconButtonPixel(
                            icon = Icons.Default.SkipNext,
                            contentDescription = "Next paragraph",
                            accent = Mist,
                            size = 32.dp
                        ) { ttsEngine.skipNext() }
                        Spacer(Modifier.weight(1f))
                        val speedLabel = String.format("%.2gx", settings.ttsSpeed)
                        KizunaChip(text = speedLabel, selected = false) {
                            val steps = listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                            val nextIdx = (steps.indexOfFirst { kotlin.math.abs(it - settings.ttsSpeed) < 0.08f } + 1) % steps.size
                            vm.updateSettings { it.copy(ttsSpeed = steps[nextIdx]) }
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Tune,
                            contentDescription = "Voice pitch & speed",
                            accent = if (showTtsTune) LocalAccent.current else Mist,
                            size = 32.dp
                        ) { showTtsTune = !showTtsTune }
                        IconButtonPixel(
                            icon = Icons.Default.Close,
                            contentDescription = "Close audiobook player",
                            accent = Mist,
                            size = 32.dp
                        ) {
                            ttsEngine.stop()
                            ttsVisible = false
                            showTtsTune = false
                        }
                    }
                    if (ttsError != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            ttsError.orEmpty(),
                            fontFamily = QuicksandFamily,
                            fontSize = 11.sp,
                            color = PinkHot
                        )
                    }
                    if (showTtsTune) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "speed · ${String.format("%.2fx", settings.ttsSpeed)}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                        Slider(
                            value = settings.ttsSpeed.coerceIn(0.6f, 2.0f),
                            onValueChange = { v ->
                                val snapped = (kotlin.math.round(v * 20f) / 20f).coerceIn(0.6f, 2.0f)
                                vm.updateSettings { it.copy(ttsSpeed = snapped) }
                            },
                            valueRange = 0.6f..2.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.height(26.dp)
                        )
                        Text(
                            "pitch · ${String.format("%.2fx", settings.ttsPitch)}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                        Slider(
                            value = settings.ttsPitch.coerceIn(0.7f, 1.4f),
                            onValueChange = { v ->
                                val snapped = (kotlin.math.round(v * 20f) / 20f).coerceIn(0.7f, 1.4f)
                                vm.updateSettings { it.copy(ttsPitch = snapped) }
                            },
                            valueRange = 0.7f..1.4f,
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.height(26.dp)
                        )
                    }
                }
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
                                "${activeChapter.title} · $pct%",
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
                                onClick = { onEditChapter(activeChapter.id) }
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Translate,
                            contentDescription = "Offline Translate (KR/CN -> EN)",
                            accent = if (settings.novelTranslateEnabled) LocalAccent.current else Mist,
                            size = 34.dp,
                            onClick = { showTranslateDialog = true }
                        )
                        Spacer(Modifier.width(5.dp))
                        IconButtonPixel(
                            icon = Icons.Default.Headphones,
                            contentDescription = "Audiobook (TTS)",
                            accent = if (ttsVisible || ttsPlaying) LocalAccent.current else Mist,
                            size = 34.dp,
                            onClick = {
                                if (!ttsVisible) {
                                    ttsVisible = true
                                    chrome = false
                                    if (!ttsPlaying) {
                                        val startAt = if (ttsBlockIdx >= 0) ttsBlockIdx else currentParagraph
                                        ttsEngine.play(firstBlocks, startAt)
                                    }
                                } else {
                                    ttsEngine.stop()
                                    ttsVisible = false
                                }
                            }
                        )
                        Spacer(Modifier.width(5.dp))
                        IconButtonPixel(
                            icon = Icons.Default.Search,
                            contentDescription = "Search in chapter",
                            accent = if (showSearch) LocalAccent.current else Mist,
                            size = 34.dp,
                            onClick = { showSearch = !showSearch }
                        )
                        Spacer(Modifier.width(5.dp))
                        val isBookmarked = bookmarks.any {
                            it.mangaId == manga.id && it.chapterId == activeChapter.id && it.page == currentParagraph
                        }
                        IconButtonPixel(
                            icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                            accent = if (isBookmarked) PinkHot else Mist,
                            size = 34.dp,
                            onClick = {
                                val loaded = loadedChapters.firstOrNull { it.chapter.id == activeChapter.id }
                                val snippet = loaded?.blocks?.getOrNull(currentParagraph)
                                    ?.takeIf { parseInlineImage(it) == null }
                                    .orEmpty()
                                vm.toggleBookmark(manga.id, activeChapter.id, currentParagraph, snippet)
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
                                placeholder = "find in loaded chapters...",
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
                                    if (isHorizontal) {
                                        val matchedItem = feedItems.getOrNull(target)
                                        val targetBlock = when (matchedItem) {
                                            is NovelFeedItem.TextBlock -> matchedItem.blockIndex
                                            is NovelFeedItem.ImageBlock -> matchedItem.blockIndex
                                            else -> 0
                                        }
                                        pagedIndex = findPageForBlock(pagedPages, targetBlock)
                                    } else {
                                        scope.launch { listState.animateScrollToItem(target) }
                                    }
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

            // Subtle non-blocking offline translation progress / status pill
            if (translateStatus != null || translateError != null) {
                val palette = LocalKizunaPalette.current
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = if (chrome || showSearch) 66.dp else 10.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardBg.copy(alpha = 0.95f))
                        .border(2.dp, if (translateError != null) PinkHot else palette.border, RoundedCornerShape(10.dp))
                        .clickable { showTranslateDialog = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Translate,
                        contentDescription = null,
                        tint = if (translateError != null) PinkHot else LocalAccent.current,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        translateError ?: translateStatus.orEmpty(),
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = if (translateError != null) PinkHot else palette.cardText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom chrome bar with live scrubber for the active chapter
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
                    if (isHorizontal && pagedPages.size > 1) {
                        Slider(
                            value = safePagedIndex.toFloat(),
                            onValueChange = { v ->
                                pagedIndex = v.toInt().coerceIn(0, pagedPages.lastIndex)
                            },
                            valueRange = 0f..(pagedPages.lastIndex).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = PinkHot,
                                activeTrackColor = LocalAccent.current,
                                inactiveTrackColor = Lilac.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.height(26.dp)
                        )
                    } else if (!isHorizontal && activeTotalBlocks > 1) {
                        Slider(
                            value = currentParagraph.toFloat(),
                            onValueChange = { v ->
                                val targetFeedIdx = (activeChapterStartFeedIdx + 1 + v.toInt())
                                    .coerceIn(0, feedItems.lastIndex)
                                scope.launch { listState.scrollToItem(targetFeedIdx) }
                            },
                            valueRange = 0f..(activeTotalBlocks - 1).toFloat(),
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
                            if (isHorizontal && pagedPages.isNotEmpty()) {
                                "p ${safePagedIndex + 1}/${pagedPages.size} · ch ${activeGlobalIdx + 1}/${readingChapters.size} · $pct%"
                            } else {
                                "ch ${activeGlobalIdx + 1}/${readingChapters.size} · $pct% · ${fontSizeSp}sp"
                            },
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
                                        activeChapter.id,
                                        (activeTotalBlocks - 1).coerceAtLeast(0),
                                        activeTotalBlocks.coerceAtLeast(1),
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

        // Chapters picker (uses activeChapter so current highlight follows continuous scroll!)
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
                                val isCurrent = ch.id == activeChapter.id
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

    // Novel Translation (Korean / Chinese -> English) dialog
    if (showTranslateDialog) {
        NovelTranslateDialog(
            enabled = settings.novelTranslateEnabled,
            sourceLang = settings.novelTranslateSource,
            translateMode = settings.novelTranslateMode,
            hasGeminiKey = settings.geminiApiKey.isNotBlank(),
            detectedLang = translatedByChapter[activeChapterId]?.first ?: translatedByChapter[chapter.id]?.first,
            statusMessage = translateStatus ?: prefetchStatus,
            errorMessage = translateError,
            glossary = manga.translationGlossary,
            onToggleEnabled = { on ->
                vm.updateSettings { it.copy(novelTranslateEnabled = on) }
                if (on) translateRetryTick++
            },
            onSelectSource = { lang ->
                vm.updateSettings { it.copy(novelTranslateSource = lang) }
                if (settings.novelTranslateEnabled) translateRetryTick++
            },
            onSelectMode = { mode ->
                vm.updateSettings { it.copy(novelTranslateMode = mode) }
                if (settings.novelTranslateEnabled) translateRetryTick++
            },
            onSaveGeminiKey = { key ->
                vm.updateSettings { it.copy(geminiApiKey = key.trim()) }
                if (settings.novelTranslateEnabled) translateRetryTick++
            },
            onUpdateGlossary = { updatedGlossary ->
                vm.updateTranslationGlossary(manga.id, updatedGlossary)
                translatedByChapter = emptyMap()
                completedTranslationIds = emptySet()
                prefetchStatus = null
                if (settings.novelTranslateEnabled) translateRetryTick++
            },
            onClearCache = {
                NovelTranslator.clearCacheForManga(context, manga.id)
                translatedByChapter = emptyMap()
                completedTranslationIds = emptySet()
                prefetchStatus = null
                if (settings.novelTranslateEnabled) translateRetryTick++
            },
            onDismiss = { showTranslateDialog = false }
        )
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
                        Text("reading mode", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "vertical" to "vertical scroll",
                                "horizontal" to "horizontal book"
                            ).forEach { (id, label) ->
                                KizunaChip(label, selected = settings.novelReadingMode == id) {
                                    vm.updateSettings { it.copy(novelReadingMode = id) }
                                }
                            }
                        }
                        if (settings.novelReadingMode == "horizontal") {
                            Spacer(Modifier.height(10.dp))
                            Text("page turning effect", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "curl" to "apple 3d curl",
                                    "slide" to "slide",
                                    "none" to "none"
                                ).forEach { (id, label) ->
                                    KizunaChip(label, selected = settings.novelPageTurnEffect == id) {
                                        vm.updateSettings { it.copy(novelPageTurnEffect = id) }
                                    }
                                }
                            }
                            if (settings.novelPageTurnEffect != "none") {
                                val turnSpeed = settings.novelPageTurnSpeed.coerceIn(0.5f, 2.0f)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "turn speed · ${String.format("%.1fx", turnSpeed)}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = palette.cardTextSoft
                                )
                                Slider(
                                    value = turnSpeed,
                                    onValueChange = { v ->
                                        val snapped = (kotlin.math.round(v * 10f) / 10f).coerceIn(0.5f, 2.0f)
                                        vm.updateSettings { it.copy(novelPageTurnSpeed = snapped) }
                                    },
                                    valueRange = 0.5f..2.0f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = PinkHot,
                                        activeTrackColor = LocalAccent.current,
                                        inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        0.6f to "slow",
                                        1.0f to "normal",
                                        1.5f to "fast",
                                        2.0f to "snappy"
                                    ).forEach { (spd, label) ->
                                        KizunaChip(label, selected = kotlin.math.abs(turnSpeed - spd) < 0.08f) {
                                            vm.updateSettings { it.copy(novelPageTurnSpeed = spd) }
                                        }
                                    }
                                }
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
    selectedParagraph?.let { (chId, idx, para) ->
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
                        vm.toggleBookmark(manga.id, chId, idx, para)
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

    // Full-screen pinch-to-zoom illustration lightbox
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
                    model = coil.request.ImageRequest.Builder(context)
                        .data(
                            when {
                                imgSrc.startsWith("http") -> imgSrc
                                else -> java.io.File(imgSrc)
                            }
                        )
                        .size(coil.size.Size(coil.size.Dimension(3072), coil.size.Dimension(4096)))
                        .scale(coil.size.Scale.FIT)
                        .allowHardware(true)
                        .build(),
                    contentDescription = "Zoomed illustration",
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
}

@Composable
private fun NovelInlineIllustration(
    src: String,
    mutedColor: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val initialRatio = remember(src) {
        if (src.startsWith("http") || src.isBlank()) null
        else runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(src, opts)
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.25f, 4f)
            } else null
        }.getOrNull()
    }
    var aspectRatio by remember(src) { mutableStateOf(initialRatio) }

    val request = remember(src) {
        val data: Any = when {
            src.startsWith("asset:") -> "file:///android_asset/" + src.removePrefix("asset:")
            src.startsWith("http") -> src
            src.isBlank() -> ""
            else -> java.io.File(src)
        }
        coil.request.ImageRequest.Builder(context)
            .data(data)
            .size(coil.size.Size(coil.size.Dimension(2160), coil.size.Dimension(4096)))
            .scale(coil.size.Scale.FIT)
            .allowHardware(true)
            .crossfade(false)
            .build()
    }

    val boxMod = if (aspectRatio != null) {
        Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio!!)
    } else {
        Modifier
            .fillMaxWidth()
            .height(280.dp)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(mutedColor.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = request,
            contentDescription = "Novel illustration",
            contentScale = ContentScale.Fit,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            placeholder = ColorPainter(mutedColor.copy(alpha = 0.15f)),
            error = ColorPainter(mutedColor.copy(alpha = 0.22f)),
            onSuccess = { state ->
                val sz = state.painter.intrinsicSize
                if (sz.width > 0f && sz.height > 0f) {
                    aspectRatio = (sz.width / sz.height).coerceIn(0.25f, 4f)
                }
            },
            modifier = boxMod
        )
    }
}

@Composable
private fun NovelTranslateDialog(
    enabled: Boolean,
    sourceLang: String,
    translateMode: String,
    hasGeminiKey: Boolean,
    detectedLang: String?,
    statusMessage: String?,
    errorMessage: String?,
    glossary: Map<String, String>,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectSource: (String) -> Unit,
    onSelectMode: (String) -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onUpdateGlossary: (Map<String, String>) -> Unit,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val scope = rememberCoroutineScope()
    var downloaded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyLang by remember { mutableStateOf<String?>(null) }
    var packError by remember { mutableStateOf<String?>(null) }
    var keyDraft by remember { mutableStateOf("") }
    var showGlossary by remember { mutableStateOf(glossary.isNotEmpty()) }
    var glossarySourceDraft by remember { mutableStateOf("") }
    var glossaryTargetDraft by remember { mutableStateOf("") }
    var showOfflinePacks by remember(translateMode) {
        mutableStateOf(translateMode == NovelTranslator.MODE_OFFLINE)
    }

    LaunchedEffect(Unit) {
        downloaded = NovelTranslator.downloadedModels()
    }

    val normalizedMode = when (translateMode) {
        NovelTranslator.MODE_AI -> NovelTranslator.MODE_AI
        NovelTranslator.MODE_OFFLINE -> NovelTranslator.MODE_OFFLINE
        else -> NovelTranslator.MODE_ONLINE
    }

    Dialog(
        onDismissRequest = { if (busyLang == null) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "translate.novel",
                badge = when {
                    !enabled -> "off"
                    normalizedMode == NovelTranslator.MODE_AI && hasGeminiKey -> "ai literary"
                    normalizedMode == NovelTranslator.MODE_OFFLINE -> "offline"
                    else -> "online"
                },
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Translate Korean & Chinese novels to English. Online (Clean) is free with clean grammar & offline cache; AI Literary (Gemini) gives best novel prose.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.cardTextSoft
                    )

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (enabled) LocalAccent.current.copy(alpha = 0.16f) else palette.chipBg)
                            .border(
                                2.dp,
                                if (enabled) LocalAccent.current else palette.border,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onToggleEnabled(!enabled) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (enabled) "Showing English translation" else "Showing original text",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = palette.cardText
                            )
                            Text(
                                when {
                                    statusMessage != null -> statusMessage
                                    detectedLang == NovelTranslator.LANG_KOREAN -> "Detected: Korean (한국어 → EN)"
                                    detectedLang == NovelTranslator.LANG_CHINESE -> "Detected: Chinese (中文 → EN)"
                                    detectedLang == "en" -> "This chapter is already in English"
                                    else -> "Tap to toggle translated vs original"
                                },
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = palette.cardTextSoft
                            )
                        }
                        KizunaChip(
                            text = if (enabled) "on" else "off",
                            selected = enabled
                        ) { onToggleEnabled(!enabled) }
                    }

                    if (errorMessage != null || packError != null) {
                        Text(
                            packError ?: errorMessage.orEmpty(),
                            fontFamily = QuicksandFamily,
                            fontSize = 12.sp,
                            color = PinkHot
                        )
                    }

                    Text(
                        "translation quality",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = palette.cardTextSoft
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KizunaChip(
                            text = "online (clean)",
                            selected = normalizedMode == NovelTranslator.MODE_ONLINE
                        ) { onSelectMode(NovelTranslator.MODE_ONLINE) }
                        KizunaChip(
                            text = "ai literary",
                            selected = normalizedMode == NovelTranslator.MODE_AI
                        ) { onSelectMode(NovelTranslator.MODE_AI) }
                        KizunaChip(
                            text = "offline (ml kit)",
                            selected = normalizedMode == NovelTranslator.MODE_OFFLINE
                        ) { onSelectMode(NovelTranslator.MODE_OFFLINE) }
                    }

                    when (normalizedMode) {
                        NovelTranslator.MODE_ONLINE -> {
                            Text(
                                "Free full Google Cloud NMT (no API key). Much cleaner grammar & cached on disk for offline re-reading.",
                                fontFamily = QuicksandFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = palette.cardTextSoft
                            )
                        }
                        NovelTranslator.MODE_AI -> {
                            if (!hasGeminiKey) {
                                Text(
                                    "Paste your free Google Gemini API key below for natural literary prose (or use Online Clean for free without a key):",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = PinkHot
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PixelTextField(
                                        value = keyDraft,
                                        onValueChange = { keyDraft = it },
                                        placeholder = "AIza...",
                                        modifier = Modifier.weight(1f)
                                    )
                                    PixelButton(
                                        text = "save",
                                        enabled = keyDraft.trim().length >= 10
                                    ) {
                                        onSaveGeminiKey(keyDraft.trim())
                                        keyDraft = ""
                                    }
                                }
                            } else {
                                Text(
                                    "Using your saved Gemini API key for natural novel-quality prose, idioms & pronouns (cached locally).",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = LocalAccent.current
                                )
                            }
                        }
                        else -> {
                            Text(
                                "100% airplane-mode offline using ~30 MB ML Kit packs. Grammar is simpler than Online or AI Literary.",
                                fontFamily = QuicksandFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = palette.cardTextSoft
                            )
                        }
                    }

                    Text(
                        "source language",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = palette.cardTextSoft
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            NovelTranslator.LANG_AUTO to "auto (kr/cn)",
                            NovelTranslator.LANG_KOREAN to "korean (한국어)",
                            NovelTranslator.LANG_CHINESE to "chinese (中文)"
                        ).forEach { (code, label) ->
                            KizunaChip(
                                text = label,
                                selected = sourceLang == code
                            ) { onSelectSource(code) }
                        }
                    }

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showGlossary = !showGlossary }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "glossary · name lock (${glossary.size})",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardTextSoft
                        )
                        Text(
                            if (showGlossary) "hide" else "edit",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = LocalAccent.current
                        )
                    }

                    if (showGlossary) {
                        Text(
                            "Lock character names, sects, or skills so KR/CN → EN never drifts across chapters.",
                            fontFamily = QuicksandFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = palette.cardTextSoft
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelTextField(
                                value = glossarySourceDraft,
                                onValueChange = { glossarySourceDraft = it },
                                placeholder = "KR/CN term",
                                modifier = Modifier.weight(1f)
                            )
                            PixelTextField(
                                value = glossaryTargetDraft,
                                onValueChange = { glossaryTargetDraft = it },
                                placeholder = "English",
                                modifier = Modifier.weight(1f)
                            )
                            PixelButton(
                                text = "+",
                                enabled = glossarySourceDraft.trim().isNotBlank() && glossaryTargetDraft.trim().isNotBlank()
                            ) {
                                val next = glossary.toMutableMap()
                                next[glossarySourceDraft.trim()] = glossaryTargetDraft.trim()
                                onUpdateGlossary(next)
                                glossarySourceDraft = ""
                                glossaryTargetDraft = ""
                            }
                        }
                        if (glossary.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                glossary.entries.forEach { (srcTerm, dstTerm) ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.chipBg)
                                            .border(1.5.dp, palette.border, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "$srcTerm  →  $dstTerm",
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = palette.cardText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButtonPixel(
                                            icon = Icons.Default.Close,
                                            contentDescription = "Remove glossary entry",
                                            accent = Mist,
                                            size = 24.dp
                                        ) {
                                            val next = glossary.toMutableMap()
                                            next.remove(srcTerm)
                                            onUpdateGlossary(next)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { showOfflinePacks = !showOfflinePacks }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "offline fallback packs (${downloaded.size}/2 ready)",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardTextSoft
                        )
                        Text(
                            if (showOfflinePacks) "hide" else "manage",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = LocalAccent.current
                        )
                    }

                    if (showOfflinePacks) {
                        listOf(
                            Triple(NovelTranslator.LANG_KOREAN, "Korean → English", "한국어 · Hangul webnovels"),
                            Triple(NovelTranslator.LANG_CHINESE, "Chinese → English", "中文 · Xianxia / Wuxia / CN raws")
                        ).forEach { (code, title, sub) ->
                            val isReady = code in downloaded
                            val isBusy = busyLang == code
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.chipBg)
                                    .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        title,
                                        fontFamily = QuicksandFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = palette.cardText
                                    )
                                    Text(
                                        if (isBusy) "downloading offline pack..."
                                        else if (isReady) "$sub · ready offline"
                                        else "$sub · not downloaded",
                                        fontFamily = QuicksandFamily,
                                        fontSize = 11.sp,
                                        color = if (isReady) LocalAccent.current else palette.cardTextSoft
                                    )
                                }
                                if (isBusy) {
                                    Text(
                                        "...",
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 9.sp,
                                        color = LocalAccent.current
                                    )
                                } else if (isReady) {
                                    IconButtonPixel(
                                        icon = Icons.Default.Delete,
                                        contentDescription = "Delete $title pack",
                                        accent = Mist,
                                        size = 30.dp
                                    ) {
                                        if (busyLang != null) return@IconButtonPixel
                                        busyLang = code
                                        packError = null
                                        scope.launch {
                                            runCatching { NovelTranslator.deleteModel(code) }
                                                .onFailure { packError = it.message ?: "Failed to delete pack." }
                                            downloaded = NovelTranslator.downloadedModels()
                                            busyLang = null
                                        }
                                    }
                                } else {
                                    IconButtonPixel(
                                        icon = Icons.Default.Download,
                                        contentDescription = "Download $title pack",
                                        accent = if (busyLang == null) LocalAccent.current else Mist,
                                        size = 32.dp
                                    ) {
                                        if (busyLang != null) return@IconButtonPixel
                                        busyLang = code
                                        packError = null
                                        scope.launch {
                                            runCatching { NovelTranslator.downloadModel(code) }
                                                .onFailure { packError = it.message ?: "Download failed. Check internet connection." }
                                            downloaded = NovelTranslator.downloadedModels()
                                            busyLang = null
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton(
                            text = "re-translate",
                            accent = Mist,
                            enabled = busyLang == null,
                            modifier = Modifier.weight(1f)
                        ) { onClearCache() }
                        PixelButton(
                            text = "done",
                            enabled = busyLang == null,
                            modifier = Modifier.weight(1f)
                        ) { onDismiss() }
                    }
                }
            }
        }
    }
}
