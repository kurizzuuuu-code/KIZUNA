package com.kurizu.kizuna.ui.screens

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.RemotePreviewInfo
import com.kurizu.kizuna.data.Category
import com.kurizu.kizuna.data.ExtensionManager
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.NovelSourceRegistry
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.RemoteManga
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.MangaCard
import com.kurizu.kizuna.ui.components.MediaTypeBadge
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelTextField
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.GaeguFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

@Composable
fun BrowseScreen(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit = { _, _ -> },
    onOpenWebView: (String, String) -> Unit = { _, _ -> }
) {
    val tab by vm.browseTab.collectAsStateWithLifecycle()
    val activeSourceId by vm.activeSourceId.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = "browse",
                subtitle = if (tab == "extensions") "extensions & repositories" else "sources · pick your poison"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BrowseTabButton(
                    label = "sources",
                    icon = Icons.Default.Language,
                    selected = tab != "extensions"
                ) { vm.setBrowseTab("sources") }
                BrowseTabButton(
                    label = "extensions",
                    icon = Icons.Default.Extension,
                    selected = tab == "extensions"
                ) { vm.setBrowseTab("extensions") }
            }
            Spacer(Modifier.height(10.dp))
        }
        when (tab) {
            "extensions" -> ExtensionsTab(vm)
            else -> SourcesTab(vm, onOpenManga, onOpenReader, activeSourceId, onOpenWebView)
        }
    }
}

@Composable
private fun BrowseTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LocalAccent.current else palette.chipBg)
            .border(2.5.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = if (selected) Ink else palette.chipText, modifier = Modifier.size(15.dp))
        Text(
            label,
            fontFamily = SilkscreenFamily,
            fontSize = 8.sp,
            color = if (selected) Ink else palette.chipText
        )
    }
}

// -------------------------------------------------------------------- sources

private data class SourceEntry(
    val id: String,
    val name: String,
    val language: String,
    val subtitle: String,
    val badge: String,
    val packageName: String? = null
)

@Composable
private fun SourcesTab(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    activeSourceId: String?,
    onOpenWebView: (String, String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val installedExts by vm.installedExtensions.collectAsStateWithLifecycle()

    if (activeSourceId == null) {
        SourceList(vm, state, installedExts, onOpenManga, onOpenReader, onOpenWebView)
    } else {
        SourceBrowser(vm, onOpenManga, onOpenReader, activeSourceId, state, installedExts, onOpenWebView)
    }
}

@Composable
private fun SourceList(
    vm: KizunaViewModel,
    state: PersistedState,
    installedExts: List<ExtensionManager.InstalledExtension>,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    onOpenWebView: (String, String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var mediaFilter by rememberSaveable { mutableStateOf("all") } // "all" | "manga" | "novels"
    var searchScope by rememberSaveable { mutableStateOf("all") } // "all" | "pinned"
    var langFilter by rememberSaveable { mutableStateOf("en") }
    var hideEmptyGlobal by rememberSaveable { mutableStateOf(false) }
    var selectedGlobal by remember { mutableStateOf<Pair<com.kurizu.kizuna.SourceSearchResult, RemoteManga>?>(null) }
    var multiSelectedGlobal by remember { mutableStateOf<Map<String, Pair<String, RemoteManga>>>(emptyMap()) }
    var pendingGlobalAdd by remember { mutableStateOf<List<Pair<String, RemoteManga>>?>(null) }
    var globalChapterCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    val globalSearch by vm.globalSearch.collectAsStateWithLifecycle()
    val pinned = state.settings.pinnedSourceIds

    val globalSelectMode = multiSelectedGlobal.isNotEmpty()
    BackHandler(enabled = globalSelectMode) {
        multiSelectedGlobal = emptyMap()
    }

    LaunchedEffect(globalSearch.active, globalSearch.query) {
        if (globalSearch.active && globalSearch.query.isNotBlank() && query != globalSearch.query) {
            query = globalSearch.query
        }
        if (!globalSearch.active) {
            multiSelectedGlobal = emptyMap()
        }
    }

    val entries = remember(installedExts) {
        buildList {
            add(SourceEntry("mangadex", "MangaDex", "en", "Global scanlation catalogue · official API", "built-in"))
            NovelSourceRegistry.all.forEach { ns ->
                add(SourceEntry(ns.id, ns.name, "en", ns.subtitle, "light novel"))
            }
            add(SourceEntry("local", "Local files", "—", "CBZ files, EPUBs, and image folders on this device", "local"))
            installedExts
                .sortedByDescending { it.versionCode }
                .forEach { ext ->
                    ext.sources.forEach { source ->
                        add(
                            SourceEntry(
                                id = "ext:${source.id}",
                                name = source.name,
                                language = source.lang.ifBlank { "all" }.lowercase(),
                                subtitle = ext.name,
                                badge = "extension",
                                packageName = ext.packageName
                            )
                        )
                    }
                }
        }.distinctBy { it.id }
    }

    val availableLangs = remember(entries) {
        val counts = entries
            .map { it.language.lowercase() }
            .filter { it.isNotBlank() && it != "—" && it != "all" }
            .groupingBy { it }
            .eachCount()
        val top = counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.key == "en" }.thenByDescending { it.value })
            .map { it.key }
            .take(8)
        listOf("en", "all") + top.filterNot { it == "en" }
    }

    val visible = remember(entries, query, mediaFilter, searchScope, langFilter, pinned) {
        entries
            .filter { entry ->
                val isNovelEntry = entry.badge == "light novel"
                val matchesMedia = when (mediaFilter) {
                    "manga" -> !isNovelEntry
                    "novels" -> isNovelEntry
                    else -> true
                }
                val matchesScope = searchScope != "pinned" || entry.id in pinned
                val matchesLang = when {
                    query.isNotBlank() -> true
                    langFilter == "all" -> true
                    entry.id in pinned -> true
                    entry.badge == "local" || entry.badge == "built-in" || entry.badge == "light novel" -> true
                    else -> entry.language.equals(langFilter, ignoreCase = true) ||
                        entry.language.equals("all", ignoreCase = true)
                }
                val matchesQuery = query.isBlank() ||
                    entry.name.contains(query, ignoreCase = true) ||
                    entry.subtitle.contains(query, ignoreCase = true) ||
                    entry.language.contains(query, ignoreCase = true)
                matchesMedia && matchesScope && matchesLang && matchesQuery
            }
            .sortedWith(
                compareByDescending<SourceEntry> { it.id in pinned }
                    .thenBy { it.name.lowercase() }
                    .thenBy { it.language.lowercase() }
            )
    }

    val searchableOnline = remember(entries, mediaFilter, langFilter, pinned) {
        entries.filter { entry ->
            entry.id != "local" && when (mediaFilter) {
                "manga" -> entry.badge != "light novel"
                "novels" -> entry.badge == "light novel"
                else -> true
            }
        }
    }

    val pinnedOnline = remember(searchableOnline, pinned) {
        searchableOnline.filter { it.id in pinned }
    }

    val allOnlineTargets = remember(searchableOnline, langFilter, pinned) {
        searchableOnline
            .filter { entry ->
                when (langFilter) {
                    "all" -> true
                    else -> entry.id in pinned ||
                        entry.badge == "built-in" ||
                        entry.badge == "light novel" ||
                        entry.language.equals(langFilter, ignoreCase = true) ||
                        entry.language.equals("all", ignoreCase = true)
                }
            }
            .sortedWith(
                compareByDescending<SourceEntry> { it.id in pinned }
                    .thenBy { it.name.lowercase() }
            )
            .map { Triple(it.id, it.name, it.language) }
    }

    val pinnedTargets = remember(pinnedOnline) {
        pinnedOnline
            .sortedBy { it.name.lowercase() }
            .map { Triple(it.id, it.name, it.language) }
    }

    val searchTargets = remember(searchScope, allOnlineTargets, pinnedTargets) {
        if (searchScope == "pinned" && pinnedTargets.isNotEmpty()) pinnedTargets else allOnlineTargets
    }

    fun submitGlobalSearch(scopeOverride: String = searchScope) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            vm.clearGlobalSearch()
        } else {
            val usePinned = scopeOverride == "pinned" && pinnedTargets.isNotEmpty()
            val targets = if (usePinned) pinnedTargets else allOnlineTargets
            vm.globalSearch(trimmed, targets, usingPinned = usePinned)
        }
    }

    val globalMatches = remember(globalSearch.results, mediaFilter, searchScope, pinned) {
        globalSearch.results
            .filter { res ->
                res.items.isNotEmpty() &&
                    (searchScope != "pinned" || res.sourceId in pinned) &&
                    when (mediaFilter) {
                        "manga" -> !res.sourceId.startsWith("novel:")
                        "novels" -> res.sourceId.startsWith("novel:")
                        else -> true
                    }
            }
            .sortedWith(
                compareByDescending<com.kurizu.kizuna.SourceSearchResult> { it.sourceId in pinned }
                    .thenByDescending { it.items.size }
                    .thenBy { it.sourceName.lowercase() }
            )
    }

    LaunchedEffect(hideEmptyGlobal, globalMatches) {
        if (!hideEmptyGlobal) return@LaunchedEffect
        val pending = buildList {
            globalMatches.forEach { res ->
                res.items.take(15).forEach { item ->
                    val k = "${res.sourceId}:${item.id}"
                    if (k !in globalChapterCounts) add(Triple(k, res.sourceId, item))
                }
            }
        }
        if (pending.isEmpty()) return@LaunchedEffect
        val sem = kotlinx.coroutines.sync.Semaphore(3)
        kotlinx.coroutines.coroutineScope {
            pending.forEach { (k, sid, item) ->
                launch {
                    sem.acquire()
                    try {
                        val info = vm.fetchRemotePreview(sid, item)
                        info.chapterCount?.let { cnt ->
                            globalChapterCounts = globalChapterCounts + (k to cnt)
                        }
                    } finally {
                        sem.release()
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Anchored search bar + all/manga/novels filter header
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isBlank() && globalSearch.active) vm.clearGlobalSearch()
                    },
                    placeholder = if (searchScope == "pinned" && pinnedTargets.isNotEmpty()) {
                        "search ${pinnedTargets.size} pinned source${if (pinnedTargets.size == 1) "" else "s"}..."
                    } else {
                        "search across ${allOnlineTargets.size} sources..."
                    },
                    leadingIcon = Icons.Default.Search,
                    modifier = Modifier.weight(1f),
                    onDone = { submitGlobalSearch() },
                    trailing = {
                        if (query.isNotEmpty() || globalSearch.active) {
                            Icon(
                                Icons.Default.Close,
                                "Clear",
                                tint = InkSoft,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        query = ""
                                        vm.clearGlobalSearch()
                                    }
                            )
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                PixelButton("go") { submitGlobalSearch() }
            }

            val palette = LocalKizunaPalette.current
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.chipBg)
                    .border(2.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    "all" to "all",
                    "manga" to "manga",
                    "novels" to "novels"
                ).forEach { (key, label) ->
                    val active = mediaFilter == key
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) LocalAccent.current else Color.Transparent)
                            .clickable { mediaFilter = key }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = if (active) Ink else palette.chipText,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KizunaChip(
                    text = "all (${allOnlineTargets.size})",
                    selected = searchScope == "all",
                    onClick = {
                        searchScope = "all"
                        if (globalSearch.active && globalSearch.usingPinned) {
                            submitGlobalSearch("all")
                        }
                    }
                )
                KizunaChip(
                    text = "pinned (${pinnedTargets.size})",
                    selected = searchScope == "pinned",
                    onClick = {
                        searchScope = "pinned"
                        if (globalSearch.active && !globalSearch.usingPinned && pinnedTargets.isNotEmpty()) {
                            // If all sources were already scanned, filtering happens instantly;
                            // if still scanning, focus directly on pinned sources for speed.
                            if (globalSearch.searching) submitGlobalSearch("pinned")
                        }
                    }
                )
                if (globalSearch.active) {
                    KizunaChip(
                        text = "hide 0 ch",
                        selected = hideEmptyGlobal,
                        onClick = { hideEmptyGlobal = !hideEmptyGlobal }
                    )
                }
                if (pinned.isNotEmpty()) {
                    KizunaChip(
                        text = "clear pins",
                        selected = false,
                        onClick = {
                            vm.clearPinnedSources()
                            searchScope = "all"
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

        if (globalSearch.active) {
            item {
                WindowCard(
                    title = "global.search",
                    badge = if (globalSearch.usingPinned) "pinned (${globalSearch.totalCount})" else "all (${globalSearch.totalCount})",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (globalSearch.searching) {
                            KizunaLoadingMascot(size = 44.dp, showBar = false)
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            val palette = LocalKizunaPalette.current
                            Text(
                                "“${globalSearch.query}”",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = palette.cardText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val foundTotal = globalSearch.results.sumOf { it.items.size }
                            Text(
                                if (globalSearch.searching) {
                                    "scanning ${globalSearch.completedCount}/${globalSearch.totalCount} sources · $foundTotal found"
                                } else {
                                    "done · $foundTotal result${if (foundTotal == 1) "" else "s"} across ${globalSearch.results.count { it.items.isNotEmpty() }} source${if (globalSearch.results.count { it.items.isNotEmpty() } == 1) "" else "s"}"
                                },
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = palette.cardTextSoft
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        PixelButton(
                            text = if (globalSearch.searching) "stop" else "back",
                            accent = Mist
                        ) {
                            vm.clearGlobalSearch()
                        }
                    }
                }
            }

            val withMatches = globalMatches

            if (withMatches.isEmpty() && !globalSearch.searching) {
                item {
                    WindowCard(title = "nothing.found", modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No matches for “${globalSearch.query}” in the searched sources. Try another spelling, or unpin sources to scan everything.",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            color = LocalKizunaPalette.current.cardTextSoft
                        )
                    }
                }
            }

            itemsIndexed(withMatches, key = { idx, res -> "gs:${res.sourceId}#$idx" }) { _, res ->
                val filteredItems = remember(res.items, hideEmptyGlobal, globalChapterCounts) {
                    val base = res.items.take(15)
                    if (!hideEmptyGlobal) base
                    else base.filter { item ->
                        val cnt = globalChapterCounts["${res.sourceId}:${item.id}"]
                        cnt == null || cnt > 0
                    }
                }
                if (filteredItems.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    val isPinned = res.sourceId in pinned
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.openSource(res.sourceId) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (isPinned) "Unpin source" else "Pin source",
                            tint = if (isPinned) LocalAccent.current else Lilac,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { vm.togglePinSource(res.sourceId) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            res.sourceName,
                            fontFamily = ChangoFamily,
                            fontSize = 16.sp,
                            color = Paper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${res.language.uppercase()} · ${filteredItems.size}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = Lilac
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Default.ChevronRight, null, tint = Lilac, modifier = Modifier.size(16.dp))
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        itemsIndexed(filteredItems, key = { idx, item -> "${res.sourceId}:${item.id}#$idx" }) { _, item ->
                            val selKey = "${res.sourceId}:${item.id}"
                            val isSel = selKey in multiSelectedGlobal
                            RemoteCard(
                                item = item,
                                isNovel = res.sourceId.startsWith("novel:"),
                                selected = isSel,
                                selectionMode = globalSelectMode,
                                modifier = Modifier.width(128.dp),
                                onLongClick = {
                                    multiSelectedGlobal = if (isSel) {
                                        multiSelectedGlobal - selKey
                                    } else {
                                        multiSelectedGlobal + (selKey to (res.sourceId to item))
                                    }
                                },
                                onOpen = {
                                    if (globalSelectMode) {
                                        multiSelectedGlobal = if (isSel) {
                                            multiSelectedGlobal - selKey
                                        } else {
                                            multiSelectedGlobal + (selKey to (res.sourceId to item))
                                        }
                                    } else {
                                        selectedGlobal = res to item
                                    }
                                },
                                onAdd = {
                                    if (state.settings.askCategoryOnAdd) {
                                        pendingGlobalAdd = listOf(res.sourceId to item)
                                    } else {
                                        val cats = vm.resolveDefaultCategoriesForAdd(res.sourceId.startsWith("novel:"))
                                        when {
                                            res.sourceId == "mangadex" ->
                                                vm.addRemote(item, cats) { id -> onOpenManga(id) }
                                            res.sourceId.startsWith("novel:") ->
                                                vm.addNovelManga(res.sourceId, item, cats) { id -> onOpenManga(id) }
                                            else -> {
                                                val sid = res.sourceId.removePrefix("ext:").toLongOrNull()
                                                if (sid != null) {
                                                    vm.addExtensionManga(sid, item, cats) { id -> onOpenManga(id) }
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
                }
            }
        } else {
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableLangs.forEach { lang ->
                        KizunaChip(
                            text = when (lang) {
                                "all" -> "all langs"
                                "novels" -> "novels"
                                else -> lang.uppercase()
                            },
                            selected = langFilter == lang,
                            onClick = { langFilter = lang }
                        )
                    }
                }
            }

            item {
                Text(
                    "${visible.size} source${if (visible.size == 1) "" else "s"} · ${pinned.size} pinned",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = Lilac,
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                )
            }

            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        title = "no source found",
                        body = "No source named “$query”. Tap GO above to search manga with that name across your sources."
                    ) {
                        PixelButton("search manga", icon = Icons.Default.Search) {
                            submitGlobalSearch()
                        }
                    }
                }
            }

            val failedExtensions = installedExts.filter { it.sources.isEmpty() }
            if (failedExtensions.isNotEmpty()) {
                item {
                    WindowCard(
                        title = "extension.err",
                        badge = "${failedExtensions.size}",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "These extensions are installed, but Kizuna couldn't create their sources. " +
                                "Try updating the extension, then tap reload installed.",
                            fontFamily = QuicksandFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = LocalKizunaPalette.current.cardTextSoft
                        )
                        Spacer(Modifier.height(6.dp))
                        failedExtensions.forEach { ext ->
                            Text(
                                "${ext.name} · ${ext.error.orEmpty().ifBlank { "unknown load error" }}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                lineHeight = 12.sp,
                                color = PinkHot
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelButton("open extensions", icon = Icons.Default.Extension, accent = Mist) {
                                vm.setBrowseTab("extensions")
                            }
                            PixelButton("reload installed") { vm.reloadExtensions() }
                        }
                    }
                }
            }

            itemsIndexed(visible, key = { index, entry -> "${entry.id}#$index" }) { _, entry ->
                SourceRow(
                    entry = entry,
                    pinned = entry.id in pinned,
                    onPin = { vm.togglePinSource(entry.id) },
                    onClick = { vm.openSource(entry.id) }
                )
            }

            item {
                Spacer(Modifier.height(8.dp))
                WindowCard(
                    title = "how sources work",
                    badge = "mihon-style",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Pin ★ your favourite sources to search only those when you type a title and tap GO. Leave nothing pinned to scan all sources at once.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = LocalKizunaPalette.current.cardTextSoft
                    )
                }
            }
        }
        }

        if (globalSelectMode) {
            val palette = LocalKizunaPalette.current
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.cardBg)
                    .border(2.dp, palette.border)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButtonPixel(
                    icon = Icons.Default.Close,
                    contentDescription = "Cancel selection",
                    accent = Mist,
                    size = 32.dp,
                    onClick = { multiSelectedGlobal = emptyMap() }
                )
                Text(
                    "${multiSelectedGlobal.size} selected",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = palette.cardText,
                    modifier = Modifier.weight(1f)
                )
                PixelButton(
                    text = "add (${multiSelectedGlobal.size})",
                    icon = Icons.Default.Add
                ) {
                    val toAdd = multiSelectedGlobal.values.toList()
                    multiSelectedGlobal = emptyMap()
                    pendingGlobalAdd = toAdd
                }
            }
        }
    }

    pendingGlobalAdd?.let { targets ->
        val isSingle = targets.size == 1
        val singleTarget = targets.firstOrNull()
        val suggestNovel = targets.all { it.first.startsWith("novel:") }
        val suggestManga = targets.all { !it.first.startsWith("novel:") }
        AddToShelfCategoryDialog(
            titleLabel = if (isSingle) singleTarget?.second?.title.orEmpty() else "${targets.size} titles",
            categories = state.categories.sortedBy { it.order },
            suggestManga = suggestManga,
            suggestNovel = suggestNovel,
            onCreateCategory = { name, onCreated -> vm.addCategory(name, onCreated) },
            onConfirm = { chosenCatIds ->
                pendingGlobalAdd = null
                if (isSingle && singleTarget != null) {
                    val (srcId, remote) = singleTarget
                    when {
                        srcId == "mangadex" ->
                            vm.addRemote(remote, chosenCatIds) { id -> onOpenManga(id) }
                        srcId.startsWith("novel:") ->
                            vm.addNovelManga(srcId, remote, chosenCatIds) { id -> onOpenManga(id) }
                        else -> {
                            val sid = srcId.removePrefix("ext:").toLongOrNull()
                            if (sid != null) {
                                vm.addExtensionManga(sid, remote, chosenCatIds) { id -> onOpenManga(id) }
                            }
                        }
                    }
                } else {
                    vm.addMultipleRemote(targets, chosenCatIds)
                }
            },
            onDismiss = { pendingGlobalAdd = null }
        )
    }

    selectedGlobal?.let { (res, item) ->
        RemoteDetailDialog(
            item = item,
            sourceId = res.sourceId,
            badge = res.sourceName,
            vm = vm,
            onDismiss = { selectedGlobal = null },
            onOpenReader = onOpenReader,
            onOpenWebView = onOpenWebView,
            onAdd = {
                selectedGlobal = null
                if (state.settings.askCategoryOnAdd) {
                    pendingGlobalAdd = listOf(res.sourceId to item)
                } else {
                    val cats = vm.resolveDefaultCategoriesForAdd(res.sourceId.startsWith("novel:"))
                    when {
                        res.sourceId == "mangadex" ->
                            vm.addRemote(item, cats) { id -> onOpenManga(id) }
                        res.sourceId.startsWith("novel:") ->
                            vm.addNovelManga(res.sourceId, item, cats) { id -> onOpenManga(id) }
                        else -> {
                            val sid = res.sourceId.removePrefix("ext:").toLongOrNull()
                            if (sid != null) {
                                vm.addExtensionManga(sid, item, cats) { id -> onOpenManga(id) }
                            }
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun SourceRow(
    entry: SourceEntry,
    pinned: Boolean,
    onPin: () -> Unit,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val context = LocalContext.current
    val appIconBitmap = remember(entry.packageName) {
        entry.packageName?.let { pkg ->
            runCatching {
                context.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 3.dp)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(palette.cardBg)
                .border(2.5.dp, palette.border, RoundedCornerShape(13.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            appIconBitmap != null -> Paper
                            entry.id == "mangadex" -> Color(0xFFFF6740)
                            entry.id == "local" -> LocalAccent.current
                            entry.id.startsWith("novel:") -> Color(0xFF7B5CFF)
                            else -> Mist
                        }
                    )
                    .border(2.dp, palette.border, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    appIconBitmap != null -> {
                        Image(
                            bitmap = appIconBitmap,
                            contentDescription = entry.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    entry.id == "local" -> {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Local files", tint = Ink, modifier = Modifier.size(22.dp))
                    }
                    entry.id.startsWith("novel:") -> {
                        Icon(Icons.Default.MenuBook, contentDescription = entry.name, tint = Paper, modifier = Modifier.size(22.dp))
                    }
                    entry.id == "mangadex" -> {
                        Text(
                            "MD",
                            fontFamily = ChangoFamily,
                            fontSize = 15.sp,
                            color = Paper
                        )
                    }
                    else -> {
                        Text(
                            entry.name.take(2).uppercase(),
                            fontFamily = ChangoFamily,
                            fontSize = 15.sp,
                            color = Ink
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    entry.subtitle,
                    fontFamily = QuicksandFamily,
                    fontSize = 11.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${entry.language.uppercase()} · ${entry.badge}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Orchid
                )
            }
            IconButtonPixel(
                icon = if (pinned) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = if (pinned) "Unpin" else "Pin",
                accent = if (pinned) LocalAccent.current else Mist,
                size = 30.dp,
                onClick = onPin
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ChevronRight, null, tint = palette.cardTextSoft, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SourceBrowser(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    activeSourceId: String,
    state: PersistedState,
    installedExts: List<ExtensionManager.InstalledExtension>,
    onOpenWebView: (String, String) -> Unit
) {
    val extensionMode = activeSourceId.startsWith("ext:")
    val novelMode = activeSourceId.startsWith("novel:")
    val matchedNovel = NovelSourceRegistry.byId(activeSourceId)
    val sourceId = activeSourceId.removePrefix("ext:").toLongOrNull()
    val matchedSource = installedExts.flatMap { it.sources }.firstOrNull { it.id == sourceId }
    val sourceWebUrl = when {
        activeSourceId == "mangadex" -> "https://mangadex.org"
        matchedNovel != null -> matchedNovel.baseUrl
        matchedSource is eu.kanade.tachiyomi.source.online.HttpSource -> matchedSource.baseUrl
        else -> null
    }
    val sourceName = when {
        activeSourceId == "mangadex" -> "MangaDex"
        activeSourceId == "local" -> "Local files"
        matchedNovel != null -> matchedNovel.name
        else -> installedExts
            .flatMap { it.sources }
            .firstOrNull { it.id == sourceId }
            ?.name
            ?: "Source"
    }
    val sourceLang = when {
        matchedNovel != null -> "EN"
        else -> installedExts
            .flatMap { it.sources }
            .firstOrNull { it.id == sourceId }
            ?.lang
            ?.uppercase()
            .orEmpty()
    }
    val browseState = if (extensionMode || novelMode) vm.extensionBrowse.collectAsStateWithLifecycle().value else vm.browse.collectAsStateWithLifecycle().value
    val localTitles = remember(state.library) { state.library.filter { it.source == "local" || it.source == "epub" || it.source == "studio" } }
    var query by rememberSaveable(activeSourceId) { mutableStateOf("") }
    var hideEmpty by rememberSaveable(activeSourceId) { mutableStateOf(false) }
    var chapterCounts by remember(activeSourceId) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var selected by remember { mutableStateOf<RemoteManga?>(null) }
    var multiSelected by remember(activeSourceId) { mutableStateOf<Map<String, RemoteManga>>(emptyMap()) }
    var pendingSourceAdd by remember(activeSourceId) { mutableStateOf<List<RemoteManga>?>(null) }
    val selectMode = multiSelected.isNotEmpty()

    BackHandler(enabled = selectMode) {
        multiSelected = emptyMap()
    }

    LaunchedEffect(activeSourceId) {
        if (activeSourceId == "mangadex") vm.loadPopular()
        if (extensionMode) vm.loadExtensionPopular()
    }

    LaunchedEffect(hideEmpty, browseState.items, activeSourceId) {
        if (!hideEmpty) return@LaunchedEffect
        val pending = browseState.items.filter { it.id !in chapterCounts }
        if (pending.isEmpty()) return@LaunchedEffect
        val sem = kotlinx.coroutines.sync.Semaphore(3)
        kotlinx.coroutines.coroutineScope {
            pending.forEach { item ->
                launch {
                    sem.acquire()
                    try {
                        val info = vm.fetchRemotePreview(activeSourceId, item)
                        info.chapterCount?.let { cnt ->
                            chapterCounts = chapterCounts + (item.id to cnt)
                        }
                    } finally {
                        sem.release()
                    }
                }
            }
        }
    }

    val visibleItems = remember(browseState.items, hideEmpty, chapterCounts) {
        if (!hideEmpty) browseState.items
        else browseState.items.filter { item ->
            val cnt = chapterCounts[item.id]
            cnt == null || cnt > 0
        }
    }

    if (activeSourceId == "local") {
        LocalSourceGrid(vm, localTitles, onOpenManga)
        return
    }

    Column(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 138.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButtonPixel(
                        icon = Icons.Default.ChevronLeft,
                        contentDescription = "Back to sources",
                        accent = Mist,
                        onClick = { vm.closeSource() }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            sourceName,
                            fontFamily = ChangoFamily,
                            fontSize = 24.sp,
                            color = Paper,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                novelMode -> "$sourceLang · light novel source"
                                sourceLang.isBlank() -> "online source"
                                else -> "$sourceLang · online source"
                            },
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac
                        )
                    }
                    if (!sourceWebUrl.isNullOrBlank()) {
                        IconButtonPixel(
                            icon = Icons.Default.Language,
                            contentDescription = "Open in WebView",
                            accent = Mist,
                            onClick = { onOpenWebView(sourceWebUrl, sourceName) }
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    IconButtonPixel(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        accent = Mist,
                        onClick = {
                            if (query.isBlank()) {
                                when {
                                    novelMode -> vm.browseNovel(activeSourceId, browseState.sort, "", browseState.tag)
                                    extensionMode -> vm.loadExtensionPopular(force = true)
                                    else -> vm.loadPopular(force = true)
                                }
                            } else {
                                when {
                                    novelMode -> vm.browseNovel(activeSourceId, browseState.sort, query, browseState.tag)
                                    extensionMode -> vm.searchExtension(query)
                                    else -> vm.searchRemote(query)
                                }
                            }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "search ${sourceName.lowercase()}...",
                        leadingIcon = Icons.Default.Search,
                        modifier = Modifier.weight(1f),
                        onDone = {
                            when {
                                novelMode -> vm.browseNovel(activeSourceId, browseState.sort, query, browseState.tag)
                                extensionMode -> vm.searchExtension(query)
                                else -> vm.searchRemote(query)
                            }
                        },
                        trailing = {
                            if (query.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Close,
                                    "Clear search",
                                    tint = InkSoft,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { query = "" }
                                )
                            }
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    PixelButton("go") {
                        when {
                            novelMode -> vm.browseNovel(activeSourceId, browseState.sort, query, browseState.tag)
                            extensionMode -> vm.searchExtension(query)
                            else -> vm.searchRemote(query)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "popular" to "popular",
                        "newest" to "newest",
                        "oldest" to "oldest"
                    ).forEach { (key, label) ->
                        KizunaChip(
                            text = label,
                            selected = browseState.sort == key,
                            onClick = {
                                when {
                                    novelMode -> vm.browseNovel(activeSourceId, key, query, browseState.tag)
                                    extensionMode -> vm.setExtensionSort(key)
                                    else -> vm.setRemoteSort(key)
                                }
                            }
                        )
                    }
                    KizunaChip(
                        text = "hide 0 ch",
                        selected = hideEmpty,
                        onClick = { hideEmpty = !hideEmpty }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Action", "Comedy", "Fantasy", "Romance", "Adventure",
                        "Drama", "Isekai", "Sci-Fi", "Horror", "Slice of Life",
                        "Mystery", "Psychological"
                    ).forEach { tag ->
                        val activeTag = browseState.tag.equals(tag, ignoreCase = true)
                        KizunaChip(
                            text = tag.lowercase(),
                            selected = activeTag,
                            onClick = {
                                when {
                                    novelMode -> {
                                        val nextTag = if (activeTag) null else tag
                                        vm.browseNovel(activeSourceId, browseState.sort, query, nextTag)
                                    }
                                    extensionMode -> vm.toggleExtensionTag(tag)
                                    else -> vm.toggleRemoteTag(tag)
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        when {
                            browseState.query.isNotBlank() && !browseState.tag.isNullOrBlank() ->
                                append("Results for “${browseState.query}” · tag ${browseState.tag} (${browseState.sort}).")
                            browseState.query.isNotBlank() ->
                                append("Results for “${browseState.query}” (${browseState.sort}).")
                            !browseState.tag.isNullOrBlank() ->
                                append("${browseState.tag} titles from $sourceName (${browseState.sort}).")
                            browseState.sort == "newest" ->
                                append("Latest & newest titles from $sourceName.")
                            browseState.sort == "oldest" ->
                                append("Oldest titles from $sourceName.")
                            else ->
                                append("Most-followed titles from $sourceName.")
                        }
                    },
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    color = Lilac
                )
                Spacer(Modifier.height(6.dp))
            }
        }

        if (browseState.loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val palette = LocalKizunaPalette.current
                WindowCard(title = "net.load", badge = sourceName, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        KizunaLoadingMascot(size = 84.dp, showBar = true)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "asking $sourceName for something good...",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            color = palette.cardText
                        )
                    }
                }
            }
        }

        if (!browseState.loading && browseState.error != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WindowCard(title = "net.error", badge = "oops", modifier = Modifier.fillMaxWidth()) {
                    Text(
                        browseState.error.orEmpty(),
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = LocalKizunaPalette.current.cardText
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("retry", icon = Icons.Default.Refresh) {
                            if (browseState.query.isBlank()) {
                                when {
                                    novelMode -> vm.browseNovel(activeSourceId, browseState.sort, "", browseState.tag)
                                    extensionMode -> vm.loadExtensionPopular(force = true)
                                    else -> vm.loadPopular(force = true)
                                }
                            } else {
                                when {
                                    novelMode -> vm.browseNovel(activeSourceId, browseState.sort, browseState.query, browseState.tag)
                                    extensionMode -> vm.searchExtension(browseState.query)
                                    else -> vm.searchRemote(browseState.query)
                                }
                            }
                        }
                        if (!sourceWebUrl.isNullOrBlank()) {
                            PixelButton("webview", icon = Icons.Default.Language, accent = Mist) {
                                onOpenWebView(sourceWebUrl, sourceName)
                            }
                        }
                        PixelButton("popular", accent = Mist) {
                            query = ""
                            when {
                                novelMode -> vm.browseNovel(activeSourceId, "popular", "", null)
                                extensionMode -> vm.loadExtensionPopular(force = true)
                                else -> vm.loadPopular(force = true)
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(visibleItems, key = { index, item -> "${item.id}#$index" }) { _, item ->
            val isSel = item.id in multiSelected
            RemoteCard(
                item = item,
                isNovel = novelMode,
                selected = isSel,
                selectionMode = selectMode,
                onLongClick = {
                    multiSelected = if (isSel) multiSelected - item.id else multiSelected + (item.id to item)
                },
                onOpen = {
                    if (selectMode) {
                        multiSelected = if (isSel) multiSelected - item.id else multiSelected + (item.id to item)
                    } else {
                        selected = item
                    }
                },
                onAdd = {
                    if (state.settings.askCategoryOnAdd) {
                        pendingSourceAdd = listOf(item)
                    } else {
                        val cats = vm.resolveDefaultCategoriesForAdd(novelMode)
                        when {
                            novelMode -> vm.addNovelManga(activeSourceId, item, cats) { id -> onOpenManga(id) }
                            extensionMode && sourceId != null -> vm.addExtensionManga(sourceId, item, cats) { id -> onOpenManga(id) }
                            else -> vm.addRemote(item, cats) { id -> onOpenManga(id) }
                        }
                    }
                }
            )
        }

        if (!browseState.loading && browseState.items.isEmpty() && browseState.error == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WindowCard(title = "nothing.found", modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No titles came back. Try a shorter search, or refresh the popular shelf.",
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        color = LocalKizunaPalette.current.cardTextSoft
                    )
                }
            }
        }

        if (browseState.items.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (browseState.loadingMore) {
                        KizunaLoadingMascot(size = 56.dp)
                    } else if (!browseState.endReached) {
                        PixelButton("load more", icon = Icons.Default.Add) {
                            when {
                                novelMode -> vm.loadMoreNovel(activeSourceId)
                                extensionMode -> vm.loadMoreExtension()
                                else -> vm.loadMoreRemote()
                            }
                        }
                    } else {
                        Sticker("that's the whole shelf ♡", rotate = -2f)
                    }
                }
            }
        }
        }

        if (selectMode) {
            val palette = LocalKizunaPalette.current
            val allVisibleSelected = visibleItems.isNotEmpty() && visibleItems.all { it.id in multiSelected }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.cardBg)
                    .border(2.dp, palette.border)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButtonPixel(
                    icon = Icons.Default.Close,
                    contentDescription = "Cancel selection",
                    accent = Mist,
                    size = 32.dp,
                    onClick = { multiSelected = emptyMap() }
                )
                Text(
                    "${multiSelected.size} selected",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = palette.cardText,
                    modifier = Modifier.weight(1f)
                )
                IconButtonPixel(
                    icon = Icons.Default.SelectAll,
                    contentDescription = if (allVisibleSelected) "Deselect all" else "Select all",
                    accent = if (allVisibleSelected) LocalAccent.current else Mist,
                    size = 32.dp,
                    onClick = {
                        multiSelected = if (allVisibleSelected) {
                            emptyMap()
                        } else {
                            visibleItems.associateBy { it.id }
                        }
                    }
                )
                PixelButton(
                    text = "add (${multiSelected.size})",
                    icon = Icons.Default.Add
                ) {
                    val toAdd = multiSelected.values.toList()
                    multiSelected = emptyMap()
                    pendingSourceAdd = toAdd
                }
            }
        }
    }

    pendingSourceAdd?.let { itemsToAdd ->
        val isSingle = itemsToAdd.size == 1
        val singleItem = itemsToAdd.firstOrNull()
        AddToShelfCategoryDialog(
            titleLabel = if (isSingle) singleItem?.title.orEmpty() else "${itemsToAdd.size} titles",
            categories = state.categories.sortedBy { it.order },
            suggestManga = !novelMode,
            suggestNovel = novelMode,
            onCreateCategory = { name, onCreated -> vm.addCategory(name, onCreated) },
            onConfirm = { chosenCatIds ->
                pendingSourceAdd = null
                if (isSingle && singleItem != null) {
                    when {
                        novelMode -> vm.addNovelManga(activeSourceId, singleItem, chosenCatIds) { id -> onOpenManga(id) }
                        extensionMode && sourceId != null -> vm.addExtensionManga(sourceId, singleItem, chosenCatIds) { id -> onOpenManga(id) }
                        else -> vm.addRemote(singleItem, chosenCatIds) { id -> onOpenManga(id) }
                    }
                } else {
                    vm.addMultipleRemote(itemsToAdd.map { activeSourceId to it }, chosenCatIds)
                }
            },
            onDismiss = { pendingSourceAdd = null }
        )
    }

    selected?.let { item ->
        RemoteDetailDialog(
            item = item,
            sourceId = activeSourceId,
            badge = sourceName,
            vm = vm,
            onDismiss = { selected = null },
            onOpenReader = onOpenReader,
            onOpenWebView = onOpenWebView,
            onAdd = {
                val target = item
                selected = null
                if (state.settings.askCategoryOnAdd) {
                    pendingSourceAdd = listOf(target)
                } else {
                    val cats = vm.resolveDefaultCategoriesForAdd(novelMode)
                    when {
                        novelMode -> vm.addNovelManga(activeSourceId, target, cats) { id -> onOpenManga(id) }
                        extensionMode && sourceId != null -> vm.addExtensionManga(sourceId, target, cats) { id -> onOpenManga(id) }
                        else -> vm.addRemote(target, cats) { id -> onOpenManga(id) }
                    }
                }
            }
        )
    }
}

@Composable
private fun LocalSourceGrid(
    vm: KizunaViewModel,
    localTitles: List<Manga>,
    onOpenManga: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 138.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButtonPixel(
                        icon = Icons.Default.ChevronLeft,
                        contentDescription = "Back to sources",
                        accent = Mist,
                        onClick = { vm.closeSource() }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Local files", fontFamily = ChangoFamily, fontSize = 24.sp, color = Paper)
                        Text(
                            "${localTitles.size} imported title${if (localTitles.size == 1) "" else "s"}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        items(localTitles, key = { it.id }) { manga ->
            MangaCard(manga) { onOpenManga(manga.id) }
        }

        if (localTitles.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = "no local files yet",
                    body = "Use the + button on your shelf to import a CBZ file or a folder of images. They will show up here and in your library."
                )
            }
        }
    }
}

// ----------------------------------------------------------------- extensions

@Composable
private fun ExtensionsTab(vm: KizunaViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val installed by vm.installedExtensions.collectAsStateWithLifecycle()
    val available by vm.availableExtensions.collectAsStateWithLifecycle()
    val loading by vm.extensionsLoading.collectAsStateWithLifecycle()
    val repoStatus by vm.repoStatus.collectAsStateWithLifecycle()
    val lastRefresh by vm.lastExtensionRefresh.collectAsStateWithLifecycle()
    val settings = state.settings
    var extQuery by rememberSaveable { mutableStateOf("") }
    var extFilter by rememberSaveable { mutableStateOf("all") }
    var autoFetched by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val missingRepo = settings.repositoryUrls.any { repo ->
            available.none { it.repoUrl == repo }
        }
        if (!autoFetched && settings.repositoryUrls.isNotEmpty() && (available.isEmpty() || missingRepo)) {
            autoFetched = true
            vm.fetchAvailableExtensions()
        }
    }

    val repoExtensions = remember(available, settings.repositoryUrls, settings.showNsfwSources) {
        available.filter { ext ->
            ext.repoUrl in settings.repositoryUrls &&
                (settings.showNsfwSources || ext.contentWarning != 2)
        }
    }

    val visible = remember(repoExtensions, extQuery, extFilter, installed) {
        repoExtensions.filter { ext ->
            val version = installed.firstOrNull { it.packageName == ext.packageName }?.versionCode ?: 0L
            val matchesQuery = extQuery.isBlank() ||
                ext.name.contains(extQuery, ignoreCase = true) ||
                ext.packageName.contains(extQuery, ignoreCase = true) ||
                ext.sources.any { it.name.contains(extQuery, ignoreCase = true) }
            val matchesFilter = when (extFilter) {
                "installed" -> version > 0
                "updates" -> version > 0 && ext.versionCode > version
                else -> true
            }
            matchesQuery && matchesFilter
        }.sortedWith(compareByDescending<ExtensionManager.AvailableExtension> {
            val version = installed.firstOrNull { i -> i.packageName == it.packageName }?.versionCode ?: 0L
            version > 0 && it.versionCode > version
        }.thenBy { it.name.lowercase() })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RepositoriesCard(
                vm = vm,
                repos = settings.repositoryUrls,
                repoStatus = repoStatus,
                loading = loading,
                lastRefresh = lastRefresh
            )
        }

        item {
            WindowCard(
                title = "installed.ext",
                badge = "${installed.size}",
                titleIcon = Icons.Default.Extension,
                modifier = Modifier.fillMaxWidth()
            ) {
                val palette = LocalKizunaPalette.current
                if (installed.isEmpty()) {
                    Text(
                        "No extensions installed yet. Install one below, then it will appear in the Sources tab.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.cardTextSoft
                    )
                } else {
                    val ctx = LocalContext.current
                    installed.forEach { ext ->
                        val apkIcon = remember(ext.packageName) {
                            runCatching {
                                ctx.packageManager.getApplicationIcon(ext.packageName).toBitmap(128, 128).asImageBitmap()
                            }.getOrNull()
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (apkIcon != null) Paper else Mist)
                                    .border(2.dp, palette.border, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (apkIcon != null) {
                                    Image(
                                        bitmap = apkIcon,
                                        contentDescription = ext.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Default.Extension, null, tint = Ink, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    ext.name,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.cardText
                                )
                                Text(
                                    "v${ext.versionName} · ${ext.sources.size} source${if (ext.sources.size == 1) "" else "s"} · ${ext.packageName}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = palette.cardTextSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ext.error != null) {
                                    Text(
                                        "load failed · ${ext.error.take(240)}",
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 7.sp,
                                        color = PinkHot
                                    )
                                }
                            }
                            PixelButton("remove", accent = PinkHot) {
                                vm.uninstallExtension(ext.packageName)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("reload installed", accent = Mist) { vm.reloadExtensions() }
                    PixelButton("refresh repos", icon = Icons.Default.Refresh) { vm.fetchAvailableExtensions() }
                }
                if (installed.any { it.error != null } || repoStatus.any { it.error != null }) {
                    Spacer(Modifier.height(6.dp))
                    val clipboard = LocalClipboardManager.current
                    PixelButton("copy errors", accent = Mist) {
                        val text = buildString {
                            installed.filter { it.error != null }.forEach { ext ->
                                appendLine("${ext.name} (${ext.packageName}): ${ext.error}")
                            }
                            repoStatus.filter { it.error != null }.forEach { status ->
                                appendLine("repo ${status.url}: ${status.error}")
                            }
                        }
                        clipboard.setText(AnnotatedString(text))
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    "available extensions",
                    fontFamily = ChangoFamily,
                    fontSize = 22.sp,
                    color = Paper
                )
                Text(
                    "${visible.size} shown · ${settings.repositoryUrls.size} repositories",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = Lilac
                )
                Spacer(Modifier.height(8.dp))
                PixelTextField(
                    value = extQuery,
                    onValueChange = { extQuery = it },
                    placeholder = "search extensions or sources...",
                    leadingIcon = Icons.Default.Search,
                    trailing = {
                        if (extQuery.isNotEmpty()) {
                            Icon(
                                Icons.Default.Close,
                                "Clear",
                                tint = InkSoft,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { extQuery = "" }
                            )
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KizunaChip("all", selected = extFilter == "all") { extFilter = "all" }
                    KizunaChip("installed", selected = extFilter == "installed") { extFilter = "installed" }
                    KizunaChip("updates", selected = extFilter == "updates") { extFilter = "updates" }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        if (loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = PinkHot,
                        trackColor = Lilac.copy(alpha = 0.35f),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("reading repositories...", fontFamily = QuicksandFamily, fontSize = 12.sp, color = Lilac)
                }
            }
        }

        if (!loading && visible.isEmpty()) {
            item {
                WindowCard(title = "no.extensions", badge = "empty", modifier = Modifier.fillMaxWidth()) {
                    val failures = repoStatus.filter { it.error != null }
                    Text(
                        when {
                            settings.repositoryUrls.isEmpty() ->
                                "Add a repository URL above. Kizuna reads both the full Keiyoushi index and minimal extension indexes."
                            failures.isNotEmpty() ->
                                "Couldn't read ${failures.size} repositor${if (failures.size == 1) "y" else "ies"}. Check the error below, then tap “refresh repos”."
                            extQuery.isNotBlank() || extFilter != "all" ->
                                "No extensions matched this search or filter."
                            else ->
                                "No extensions matched. Tap “refresh repos” to fetch the latest list."
                        },
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = InkSoft
                    )
                    failures.forEach { status ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${hostOf(status.url)} · ${status.error}",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            lineHeight = 12.sp,
                            color = PinkHot
                        )
                    }
                    if (settings.repositoryUrls.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        PixelButton("add keiyoushi repo", icon = Icons.Default.Add) {
                            vm.addRepository("https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json")
                        }
                    }
                }
            }
        }

        itemsIndexed(visible, key = { index, ext -> "${ext.repoUrl}#${ext.packageName}@${ext.apkUrl}#$index" }) { _, ext ->
            ExtensionRow(
                ext = ext,
                installedVersion = installed.firstOrNull { it.packageName == ext.packageName }?.versionCode ?: 0L,
                onInstall = { vm.installExtension(ext) }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            WindowCard(title = "repos.txt", badge = "how-to", modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Repositories are just index.json URLs. Keiyoushi works out of the box. Add any Tachiyomi/Mihon-compatible repo, refresh, then install. Kizuna opens Android's package installer for each extension.",
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = InkSoft
                )
            }
        }
    }
}

@Composable
private fun RepositoriesCard(
    vm: KizunaViewModel,
    repos: List<String>,
    repoStatus: List<ExtensionManager.RepoStatus>,
    loading: Boolean,
    lastRefresh: Long
) {
    var newRepo by remember { mutableStateOf("") }
    WindowCard(
        title = "repositories",
        badge = "${repos.size}",
        titleIcon = Icons.Default.Storage,
        modifier = Modifier.fillMaxWidth()
    ) {
        val palette = LocalKizunaPalette.current
        if (repos.isEmpty()) {
            Text(
                "No repositories. Add the Keiyoushi index or your own index.json below.",
                fontFamily = QuicksandFamily,
                fontSize = 12.sp,
                color = palette.cardTextSoft
            )
        }
        repos.forEach { url ->
            val status = repoStatus.firstOrNull { it.url == url }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        hostOf(url),
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.cardText
                    )
                    Text(
                        url,
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = palette.cardTextSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (status != null) {
                        Text(
                            if (status.error != null) "error · ${status.error.take(240)}"
                            else "${status.count} extensions",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            lineHeight = 11.sp,
                            color = if (status.error != null) PinkHot else Orchid
                        )
                    }
                }
                IconButtonPixel(
                    icon = Icons.Default.Delete,
                    contentDescription = "Remove repository",
                    accent = PinkHot,
                    size = 30.dp,
                    onClick = { vm.removeRepository(url) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelTextField(
                value = newRepo,
                onValueChange = { newRepo = it },
                placeholder = "add repository index.json url...",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            PixelButton("add") {
                if (newRepo.isNotBlank()) {
                    vm.addRepository(newRepo)
                    newRepo = ""
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("refresh", icon = Icons.Default.Refresh) { vm.fetchAvailableExtensions() }
            PixelButton("reload installed", accent = Mist) { vm.reloadExtensions() }
        }
        if (lastRefresh > 0L) {
            Spacer(Modifier.height(6.dp))
            Text(
                "last checked ${relativeTime(lastRefresh)}",
                fontFamily = SilkscreenFamily,
                fontSize = 7.sp,
                color = InkSoft
            )
        }
    }
}

@Composable
private fun ExtensionRow(
    ext: ExtensionManager.AvailableExtension,
    installedVersion: Long,
    onInstall: () -> Unit
) {
    val hasUpdate = installedVersion > 0L && ext.versionCode > installedVersion
    val isInstalled = installedVersion > 0L
    val languages = remember(ext) {
        ext.sources.map { it.lang.ifBlank { "all" } }.distinct().take(4).joinToString(", ").uppercase()
    }

    Box(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        val palette = LocalKizunaPalette.current
        val ctx = LocalContext.current
        val installedApkIcon = remember(ext.packageName, isInstalled) {
            if (!isInstalled) null else runCatching {
                ctx.packageManager.getApplicationIcon(ext.packageName).toBitmap(128, 128).asImageBitmap()
            }.getOrNull()
        }
        var remoteIconFailed by remember(ext.iconUrl) { mutableStateOf(false) }
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(palette.cardBg)
                .border(2.5.dp, palette.border, RoundedCornerShape(13.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        when {
                            installedApkIcon != null || (!ext.iconUrl.isNullOrBlank() && !remoteIconFailed) -> Paper
                            hasUpdate -> LocalAccent.current
                            else -> Mist
                        }
                    )
                    .border(2.dp, palette.border, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    installedApkIcon != null -> {
                        Image(
                            bitmap = installedApkIcon,
                            contentDescription = ext.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    !ext.iconUrl.isNullOrBlank() && !remoteIconFailed -> {
                        AsyncImage(
                            model = ext.iconUrl,
                            contentDescription = ext.name,
                            contentScale = ContentScale.Crop,
                            onError = { remoteIconFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        Icon(Icons.Default.Extension, null, tint = Ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ext.name,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "v${ext.versionName} · ${ext.sources.size} source${if (ext.sources.size == 1) "" else "s"}" +
                        if (languages.isBlank()) "" else " · $languages",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    hostOf(ext.repoUrl),
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Orchid,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                hasUpdate -> PixelButton("update", accent = LocalAccent.current) { onInstall() }
                isInstalled -> Text(
                    "installed",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Mist)
                        .border(1.5.dp, Ink, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                )
                else -> PixelButton("install", icon = Icons.Default.Download) { onInstall() }
            }
        }
    }
}

private fun hostOf(url: String): String {
    return runCatching {
        val cleaned = url.substringAfter("://").substringBefore("/")
        cleaned.ifBlank { url }
    }.getOrDefault(url)
}

// ------------------------------------------------------------- remote cards

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RemoteCard(
    item: RemoteManga,
    isNovel: Boolean = false,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onOpen: () -> Unit,
    onAdd: () -> Unit
) {
    Column(
        modifier
            .combinedClickable(onClick = onOpen, onLongClick = onLongClick)
            .padding(bottom = 2.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .padding(bottom = 5.dp)
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(top = 5.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ink.copy(alpha = 0.9f))
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(InkSoft)
                    .border(
                        if (selected) 3.5.dp else 3.dp,
                        if (selected) PinkHot else Ink,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                CoverArt(item.coverUrl, Modifier.fillMaxSize(), item.title)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Transparent, Ink.copy(alpha = 0.92f))
                            )
                        )
                )
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(PinkHot.copy(alpha = 0.22f))
                    )
                }
                MediaTypeBadge(
                    isNovel = isNovel,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    if (selectionMode) {
                        Box(
                            Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) PinkHot else Ink.copy(alpha = 0.72f))
                                .border(2.dp, Paper, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, null, tint = Paper, modifier = Modifier.size(15.dp))
                            }
                        }
                    } else {
                        IconButtonPixel(
                            icon = Icons.Default.Add,
                            contentDescription = "Add to shelf",
                            accent = LocalAccent.current,
                            size = 30.dp,
                            onClick = onAdd
                        )
                    }
                }
                Column(Modifier.align(Alignment.BottomStart).padding(9.dp)) {
                    Text(
                        item.title,
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        color = Paper,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.author.ifBlank { "unknown author" },
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Lilac,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RemoteDetailDialog(
    item: RemoteManga,
    sourceId: String,
    badge: String,
    vm: KizunaViewModel,
    onDismiss: () -> Unit,
    onOpenReader: (String, String) -> Unit = { _, _ -> },
    onOpenWebView: (String, String) -> Unit = { _, _ -> },
    onAdd: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    var preview by remember(sourceId, item.id) { mutableStateOf(RemotePreviewInfo(loading = true)) }
    var retryTick by remember(sourceId, item.id) { mutableIntStateOf(0) }
    var newestFirst by remember(sourceId, item.id) { mutableStateOf(false) }
    LaunchedEffect(sourceId, item.id, retryTick) {
        preview = RemotePreviewInfo(loading = true)
        preview = vm.fetchRemotePreview(sourceId, item, forceRefresh = retryTick > 0)
    }
    val displayAuthor = preview.author ?: item.author
    val displayDesc = preview.description ?: item.description
    val previewManga = preview.previewManga
    val previewChapters = remember(previewManga, newestFirst) {
        val ordered = previewManga?.readingOrderChapters.orEmpty()
        if (newestFirst) ordered.reversed() else ordered
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = "manga.info",
                badge = badge,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier.heightIn(max = 620.dp)
                ) {
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                    Row {
                        Box(
                            Modifier
                                .width(104.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(3.dp, palette.border, RoundedCornerShape(12.dp))
                        ) {
                            CoverArt(item.coverUrl, Modifier.fillMaxSize(), item.title)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                fontFamily = ChangoFamily,
                                fontSize = 23.sp,
                                lineHeight = 25.sp,
                                color = palette.cardText,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onDismiss()
                                        vm.searchAcrossSources(item.title, isTagSearch = false)
                                    }
                            )
                            if (displayAuthor.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "by $displayAuthor",
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = palette.cardTextSoft,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            onDismiss()
                                            vm.searchAcrossSources(displayAuthor, isTagSearch = false)
                                        }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                when {
                                    preview.loading -> "checking chapters..."
                                    preview.chapterCount != null -> {
                                        val c = preview.chapterCount ?: 0
                                        "$c chapter${if (c == 1) "" else "s"}"
                                    }
                                    else -> "chapters unavailable"
                                },
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = Ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (preview.chapterCount != null) LocalAccent.current else Mist)
                                    .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                            preview.latestChapter?.takeIf { it.isNotBlank() }?.let { latest ->
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "latest: $latest",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 11.sp,
                                    color = palette.cardTextSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val metaLine = listOfNotNull(
                                item.publicationStatus.replaceFirstChar { it.uppercase() }
                                    .takeIf { it.isNotBlank() },
                                item.year.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (metaLine.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    metaLine,
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = Orchid
                                )
                            }
                            if (item.tags.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    item.tags.take(6).forEach { tag ->
                                        Text(
                                            tag,
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 7.sp,
                                            color = Ink,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Mist)
                                                .border(1.5.dp, palette.border, RoundedCornerShape(5.dp))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        displayDesc.ifBlank { "No synopsis yet. Still looks interesting though." },
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        color = palette.cardTextSoft
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "chapters (${previewChapters.size})",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardText,
                            modifier = Modifier.weight(1f)
                        )
                        if (previewChapters.size > 1) {
                            KizunaChip(
                                text = if (newestFirst) "newest ↑" else "oldest ↓",
                                selected = newestFirst
                            ) { newestFirst = !newestFirst }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    when {
                        preview.loading -> {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                KizunaLoadingMascot(size = 44.dp, showBar = false)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "loading chapters...",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = palette.cardTextSoft
                                )
                            }
                        }
                        previewChapters.isEmpty() -> {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    preview.errorMessage
                                        ?: "No chapters returned by $badge yet. Try Retry or verify in WebView.",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = if (preview.error) PinkHot else palette.cardTextSoft
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PixelButton("retry", icon = Icons.Default.Refresh, accent = LocalAccent.current) {
                                        retryTick++
                                    }
                                    val wvUrl = preview.webViewUrl ?: vm.sourceWebUrlFor(sourceId, item.id)
                                    if (!wvUrl.isNullOrBlank()) {
                                        PixelButton("webview", icon = Icons.Default.Language, accent = Mist) {
                                            onDismiss()
                                            onOpenWebView(wvUrl, badge)
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                items(previewChapters, key = { it.id }) { ch ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.chipBg)
                                            .border(1.5.dp, palette.border, RoundedCornerShape(9.dp))
                                            .clickable {
                                                val targetManga = previewManga ?: return@clickable
                                                vm.setPreviewManga(targetManga)
                                                onOpenReader(targetManga.id, ch.id)
                                            }
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            ch.number.ifBlank { "•" },
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 8.sp,
                                            color = Ink,
                                            maxLines = 1,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(LocalAccent.current)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            ch.title,
                                            fontFamily = QuicksandFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = palette.cardText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Default.PlayArrow,
                                            contentDescription = "Preview chapter",
                                            tint = palette.cardTextSoft,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                    Spacer(Modifier.height(12.dp))
                    PixelButton(
                        text = "add to shelf",
                        icon = Icons.Default.Add,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onAdd
                    )
                }
            }
        }
    }
}

@Composable
internal fun AddToShelfCategoryDialog(
    titleLabel: String,
    categories: List<Category>,
    suggestManga: Boolean,
    suggestNovel: Boolean,
    onCreateCategory: (String, (Category) -> Unit) -> Unit,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val initialSelected = remember(categories, suggestManga, suggestNovel) {
        buildSet {
            if (suggestManga) {
                categories.firstOrNull { it.name.equals("Manga", ignoreCase = true) }?.let { add(it.id) }
            }
            if (suggestNovel) {
                categories.firstOrNull {
                    it.name.equals("Novels", ignoreCase = true) || it.name.equals("Novel", ignoreCase = true)
                }?.let { add(it.id) }
            }
        }
    }
    var selectedIds by remember(initialSelected) { mutableStateOf(initialSelected) }
    var newCatName by remember { mutableStateOf("") }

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
                title = "choose.categories",
                badge = if (selectedIds.isEmpty()) "all only" else "${selectedIds.size} picked",
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                if (titleLabel.isNotBlank()) {
                    Text(
                        "Adding “$titleLabel”",
                        fontFamily = QuicksandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = palette.cardText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (categories.isEmpty()) {
                    Text(
                        "No categories yet. Create one below or add directly to All.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        color = palette.cardTextSoft
                    )
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            val checked = cat.id in selectedIds
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (checked) LocalAccent.current.copy(alpha = 0.22f) else palette.chipBg)
                                    .border(
                                        2.dp,
                                        if (checked) LocalAccent.current else palette.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        selectedIds = if (checked) selectedIds - cat.id else selectedIds + cat.id
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (checked) LocalAccent.current else palette.cardBg)
                                        .border(1.5.dp, palette.border, RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (checked) {
                                        Icon(Icons.Default.Check, null, tint = Ink, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    cat.name,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.cardText,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        placeholder = "new category...",
                        modifier = Modifier.weight(1f),
                        onDone = {
                            val clean = newCatName.trim()
                            if (clean.isNotBlank()) {
                                newCatName = ""
                                onCreateCategory(clean) { created ->
                                    selectedIds = selectedIds + created.id
                                }
                            }
                        }
                    )
                    IconButtonPixel(
                        icon = Icons.Default.Add,
                        contentDescription = "Create category",
                        accent = LocalAccent.current,
                        size = 40.dp
                    ) {
                        val clean = newCatName.trim()
                        if (clean.isNotBlank()) {
                            newCatName = ""
                            onCreateCategory(clean) { created ->
                                selectedIds = selectedIds + created.id
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("cancel", accent = Mist, modifier = Modifier.weight(1f), onClick = onDismiss)
                    PixelButton("add to shelf", icon = Icons.Default.Add, modifier = Modifier.weight(1f)) {
                        onConfirm(selectedIds.toList())
                    }
                }
            }
        }
    }
}
