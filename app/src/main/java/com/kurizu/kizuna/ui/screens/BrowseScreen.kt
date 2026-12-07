package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.ExtensionManager
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.data.RemoteManga
import com.kurizu.kizuna.data.Settings
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.MangaCard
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
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

@Composable
fun BrowseScreen(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit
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
            else -> SourcesTab(vm, onOpenManga, activeSourceId)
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
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) LocalAccent.current else Paper)
            .border(2.5.dp, Ink, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(15.dp))
        Text(
            label,
            fontFamily = SilkscreenFamily,
            fontSize = 8.sp,
            color = Ink
        )
    }
}

// -------------------------------------------------------------------- sources

private data class SourceEntry(
    val id: String,
    val name: String,
    val language: String,
    val subtitle: String,
    val badge: String
)

@Composable
private fun SourcesTab(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit,
    activeSourceId: String?
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val installedExts by vm.installedExtensions.collectAsStateWithLifecycle()

    if (activeSourceId == null) {
        SourceList(vm, state, installedExts, onOpenManga)
    } else {
        SourceBrowser(vm, onOpenManga, activeSourceId, state, installedExts)
    }
}

@Composable
private fun SourceList(
    vm: KizunaViewModel,
    state: PersistedState,
    installedExts: List<ExtensionManager.InstalledExtension>,
    onOpenManga: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var langFilter by rememberSaveable { mutableStateOf("en") }
    var selectedGlobal by remember { mutableStateOf<Pair<com.kurizu.kizuna.SourceSearchResult, RemoteManga>?>(null) }
    val globalSearch by vm.globalSearch.collectAsStateWithLifecycle()
    val pinned = state.settings.pinnedSourceIds

    val entries = remember(installedExts) {
        buildList {
            add(SourceEntry("mangadex", "MangaDex", "en", "Global scanlation catalogue · official API", "built-in"))
            add(SourceEntry("local", "Local files", "—", "CBZ files and image folders imported on this device", "local"))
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
                                badge = "extension"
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

    val visible = remember(entries, query, langFilter, pinned) {
        entries
            .filter { entry ->
                val matchesLang = when {
                    query.isNotBlank() -> true
                    langFilter == "all" -> true
                    entry.id in pinned -> true
                    entry.badge == "local" || entry.badge == "built-in" -> true
                    else -> entry.language.equals(langFilter, ignoreCase = true) ||
                        entry.language.equals("all", ignoreCase = true)
                }
                val matchesQuery = query.isBlank() ||
                    entry.name.contains(query, ignoreCase = true) ||
                    entry.subtitle.contains(query, ignoreCase = true) ||
                    entry.language.contains(query, ignoreCase = true)
                matchesLang && matchesQuery
            }
            .sortedWith(
                compareByDescending<SourceEntry> { it.id in pinned }
                    .thenBy { it.name.lowercase() }
                    .thenBy { it.language.lowercase() }
            )
    }

    val searchableOnline = remember(entries, langFilter, pinned) {
        entries.filter { it.id != "local" }
    }

    val pinnedOnline = remember(searchableOnline, pinned) {
        searchableOnline.filter { it.id in pinned }
    }

    val searchTargets = remember(searchableOnline, pinnedOnline, langFilter) {
        val base = if (pinnedOnline.isNotEmpty()) {
            pinnedOnline
        } else {
            searchableOnline.filter { entry ->
                langFilter == "all" ||
                    entry.badge == "built-in" ||
                    entry.language.equals(langFilter, ignoreCase = true) ||
                    entry.language.equals("all", ignoreCase = true)
            }
        }
        base.map { Triple(it.id, it.name, it.language) }
    }

    fun submitGlobalSearch() {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            vm.clearGlobalSearch()
        } else {
            vm.globalSearch(trimmed, searchTargets, usingPinned = pinnedOnline.isNotEmpty())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isBlank() && globalSearch.active) vm.clearGlobalSearch()
                    },
                    placeholder = if (pinnedOnline.isNotEmpty()) {
                        "search ${pinnedOnline.size} pinned source${if (pinnedOnline.size == 1) "" else "s"}..."
                    } else {
                        "search manga across all sources..."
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
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (pinnedOnline.isNotEmpty()) {
                        "★ search uses ${pinnedOnline.size} pinned source${if (pinnedOnline.size == 1) "" else "s"} only"
                    } else {
                        "no pinned sources · search scans all ${searchTargets.size} sources"
                    },
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = Lilac,
                    modifier = Modifier.weight(1f)
                )
                if (pinned.isNotEmpty()) {
                    KizunaChip(
                        text = "clear pins",
                        selected = false,
                        onClick = { vm.clearPinnedSources() }
                    )
                }
            }
        }

        if (globalSearch.active) {
            item {
                WindowCard(
                    title = "global.search",
                    badge = if (globalSearch.usingPinned) "pinned (${globalSearch.totalCount})" else "all (${globalSearch.totalCount})",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (globalSearch.searching) {
                            CircularProgressIndicator(
                                color = PinkHot,
                                trackColor = Lilac.copy(alpha = 0.35f),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "“${globalSearch.query}”",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Ink,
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
                                color = InkSoft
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

            val withMatches = globalSearch.results.filter { it.items.isNotEmpty() }
            if (withMatches.isEmpty() && !globalSearch.searching) {
                item {
                    WindowCard(title = "nothing.found", modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No matches for “${globalSearch.query}” in the searched sources. Try another spelling, or unpin sources to scan everything.",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            color = InkSoft
                        )
                    }
                }
            }

            itemsIndexed(withMatches, key = { idx, res -> "gs:${res.sourceId}#$idx" }) { _, res ->
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { vm.openSource(res.sourceId) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                            "${res.language.uppercase()} · ${res.items.size}",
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
                        itemsIndexed(res.items.take(15), key = { idx, item -> "${res.sourceId}:${item.id}#$idx" }) { _, item ->
                            RemoteCard(
                                item = item,
                                modifier = Modifier.width(128.dp),
                                onOpen = { selectedGlobal = res to item },
                                onAdd = {
                                    if (res.sourceId == "mangadex") {
                                        vm.addRemote(item) { id -> onOpenManga(id) }
                                    } else {
                                        val sid = res.sourceId.removePrefix("ext:").toLongOrNull()
                                        if (sid != null) {
                                            vm.addExtensionManga(sid, item) { id -> onOpenManga(id) }
                                        }
                                    }
                                }
                            )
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
                            text = if (lang == "all") "all langs" else lang.uppercase(),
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
                            color = InkSoft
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
                        color = InkSoft
                    )
                }
            }
        }
    }

    selectedGlobal?.let { (res, item) ->
        RemoteDetailDialog(
            item = item,
            badge = res.sourceName,
            onDismiss = { selectedGlobal = null },
            onAdd = {
                selectedGlobal = null
                if (res.sourceId == "mangadex") {
                    vm.addRemote(item) { id -> onOpenManga(id) }
                } else {
                    val sid = res.sourceId.removePrefix("ext:").toLongOrNull()
                    if (sid != null) {
                        vm.addExtensionManga(sid, item) { id -> onOpenManga(id) }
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
                .background(Ink.copy(alpha = 0.9f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Paper)
                .border(2.5.dp, Ink, RoundedCornerShape(13.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (entry.id.startsWith("ext:")) Mist else LocalAccent.current)
                    .border(2.dp, Ink, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    entry.name.take(2).uppercase(),
                    fontFamily = ChangoFamily,
                    fontSize = 15.sp,
                    color = Ink
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    entry.subtitle,
                    fontFamily = QuicksandFamily,
                    fontSize = 11.sp,
                    color = InkSoft,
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
            Icon(Icons.Default.ChevronRight, null, tint = InkSoft, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SourceBrowser(
    vm: KizunaViewModel,
    onOpenManga: (String) -> Unit,
    activeSourceId: String,
    state: PersistedState,
    installedExts: List<ExtensionManager.InstalledExtension>
) {
    val extensionMode = activeSourceId.startsWith("ext:")
    val sourceId = activeSourceId.removePrefix("ext:").toLongOrNull()
    val sourceName = when {
        activeSourceId == "mangadex" -> "MangaDex"
        activeSourceId == "local" -> "Local files"
        else -> installedExts
            .flatMap { it.sources }
            .firstOrNull { it.id == sourceId }
            ?.name
            ?: "Source"
    }
    val sourceLang = installedExts
        .flatMap { it.sources }
        .firstOrNull { it.id == sourceId }
        ?.lang
        ?.uppercase()
        .orEmpty()
    val browseState = if (extensionMode) vm.extensionBrowse.collectAsStateWithLifecycle().value else vm.browse.collectAsStateWithLifecycle().value
    val localTitles = remember(state.library) { state.library.filter { it.source == "local" } }
    var query by rememberSaveable(activeSourceId) { mutableStateOf("") }
    var selected by remember { mutableStateOf<RemoteManga?>(null) }

    LaunchedEffect(activeSourceId) {
        if (activeSourceId == "mangadex") vm.loadPopular()
        if (extensionMode) vm.loadExtensionPopular()
    }

    if (activeSourceId == "local") {
        LocalSourceGrid(vm, localTitles, onOpenManga)
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 138.dp),
        modifier = Modifier.fillMaxSize(),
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
                            if (sourceLang.isBlank()) "online source" else "$sourceLang · online source",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = Lilac
                        )
                    }
                    IconButtonPixel(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        accent = Mist,
                        onClick = {
                            if (query.isBlank()) {
                                if (extensionMode) vm.loadExtensionPopular(force = true) else vm.loadPopular(force = true)
                            } else {
                                if (extensionMode) vm.searchExtension(query) else vm.searchRemote(query)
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
                            if (extensionMode) vm.searchExtension(query) else vm.searchRemote(query)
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
                        if (extensionMode) vm.searchExtension(query) else vm.searchRemote(query)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KizunaChip(
                        text = "popular now",
                        selected = browseState.query.isBlank(),
                        onClick = {
                            query = ""
                            if (extensionMode) vm.loadExtensionPopular(force = true) else vm.loadPopular(force = true)
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (browseState.query.isBlank()) {
                        "Most-followed titles from $sourceName."
                    } else {
                        "Results for “${browseState.query}”."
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
                WindowCard(title = "net.load", badge = sourceName, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = PinkHot,
                            trackColor = Lilac.copy(alpha = 0.35f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "asking $sourceName for something good...",
                            fontFamily = QuicksandFamily,
                            fontSize = 13.sp,
                            color = Ink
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
                        color = Ink
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton("retry", icon = Icons.Default.Refresh) {
                            if (browseState.query.isBlank()) {
                                if (extensionMode) vm.loadExtensionPopular(force = true) else vm.loadPopular(force = true)
                            } else {
                                if (extensionMode) vm.searchExtension(browseState.query) else vm.searchRemote(browseState.query)
                            }
                        }
                        PixelButton("popular", accent = Mist) {
                            query = ""
                            if (extensionMode) vm.loadExtensionPopular(force = true) else vm.loadPopular(force = true)
                        }
                    }
                }
            }
        }

        itemsIndexed(browseState.items, key = { index, item -> "${item.id}#$index" }) { _, item ->
            RemoteCard(
                item = item,
                onOpen = { selected = item },
                onAdd = {
                    if (extensionMode && sourceId != null) {
                        vm.addExtensionManga(sourceId, item) { id -> onOpenManga(id) }
                    } else {
                        vm.addRemote(item) { id -> onOpenManga(id) }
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
                        color = InkSoft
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
                        CircularProgressIndicator(
                            color = PinkHot,
                            trackColor = Lilac.copy(alpha = 0.35f),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else if (!browseState.endReached) {
                        PixelButton("load more", icon = Icons.Default.Add) {
                            if (extensionMode) vm.loadMoreExtension() else vm.loadMoreRemote()
                        }
                    } else {
                        Sticker("that's the whole shelf ♡", rotate = -2f)
                    }
                }
            }
        }
    }

    selected?.let { item ->
        RemoteDetailDialog(
            item = item,
            badge = sourceName,
            onDismiss = { selected = null },
            onAdd = {
                val target = item
                selected = null
                if (extensionMode && sourceId != null) {
                    vm.addExtensionManga(sourceId, target) { id -> onOpenManga(id) }
                } else {
                    vm.addRemote(target) { id -> onOpenManga(id) }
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
                if (installed.isEmpty()) {
                    Text(
                        "No extensions installed yet. Install one below, then it will appear in the Sources tab.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = InkSoft
                    )
                } else {
                    installed.forEach { ext ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    ext.name,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = Ink
                                )
                                Text(
                                    "v${ext.versionName} · ${ext.sources.size} source${if (ext.sources.size == 1) "" else "s"} · ${ext.packageName}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = InkSoft,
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
        if (repos.isEmpty()) {
            Text(
                "No repositories. Add the Keiyoushi index or your own index.json below.",
                fontFamily = QuicksandFamily,
                fontSize = 12.sp,
                color = InkSoft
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
                        color = Ink
                    )
                    Text(
                        url,
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = InkSoft,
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
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Ink.copy(alpha = 0.9f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Paper)
                .border(2.5.dp, Ink, RoundedCornerShape(13.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (hasUpdate) LocalAccent.current else Mist)
                    .border(2.dp, Ink, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Extension, null, tint = Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    ext.name,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "v${ext.versionName} · ${ext.sources.size} source${if (ext.sources.size == 1) "" else "s"}" +
                        if (languages.isBlank()) "" else " · $languages",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = InkSoft,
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

@Composable
private fun RemoteCard(
    item: RemoteManga,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onAdd: () -> Unit
) {
    Column(
        modifier
            .clickable(onClick = onOpen)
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
                    .border(3.dp, Ink, RoundedCornerShape(14.dp))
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
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) {
                    IconButtonPixel(
                        icon = Icons.Default.Add,
                        contentDescription = "Add to shelf",
                        accent = LocalAccent.current,
                        size = 30.dp,
                        onClick = onAdd
                    )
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
private fun RemoteDetailDialog(
    item: RemoteManga,
    badge: String,
    onDismiss: () -> Unit,
    onAdd: () -> Unit
) {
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
                    Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Row {
                        Box(
                            Modifier
                                .width(104.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(3.dp, Ink, RoundedCornerShape(12.dp))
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
                                color = Ink
                            )
                            if (item.author.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "by ${item.author}",
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = InkSoft
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                listOfNotNull(
                                    item.publicationStatus.replaceFirstChar { it.uppercase() }
                                        .takeIf { it.isNotBlank() },
                                    item.year.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = Orchid
                            )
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
                                                .border(1.5.dp, Ink, RoundedCornerShape(5.dp))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        item.description.ifBlank { "No synopsis yet. Still looks interesting though." },
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = InkSoft
                    )
                    Spacer(Modifier.height(16.dp))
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
