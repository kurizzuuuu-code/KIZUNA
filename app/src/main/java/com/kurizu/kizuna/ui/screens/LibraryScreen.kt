package com.kurizu.kizuna.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kurizu.kizuna.data.Category
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.data.Manga
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.EmptyState
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.KizunaTopBar
import com.kurizu.kizuna.ui.components.MangaCard
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.PixelTextField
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
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.Pink
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: PersistedState,
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenManga: (String) -> Unit,
    onOpenReader: (String, String) -> Unit,
    onBrowse: () -> Unit,
    onImportCbz: () -> Unit,
    onImportEpub: () -> Unit = {},
    onImportPdf: () -> Unit = {},
    onImportFolder: () -> Unit,
    onWriteNovel: () -> Unit = {},
    onChangeSort: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteMangas: (Set<String>) -> Unit,
    onDeleteDownloads: (Set<String>) -> Unit
) {
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("all") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmAction by remember { mutableStateOf<String?>(null) } // "manga" or "chapters"

    val library = state.library
    val settings = state.settings
    val validIds = remember(library) { library.map { it.id }.toSet() }
    val activeSelected = remember(selectedIds, validIds) { selectedIds.intersect(validIds) }
    val selectionMode = activeSelected.isNotEmpty()

    BackHandler(enabled = selectionMode) {
        selectedIds = emptySet()
    }

    fun toggleSelect(mangaId: String) {
        selectedIds = if (mangaId in activeSelected) activeSelected - mangaId else activeSelected + mangaId
    }
    val novelCount = remember(library) { library.count { it.isNovel } }
    val mangaCount = remember(library) { library.count { !it.isNovel } }
    val visible = remember(library, query, typeFilter, filter, categoryFilter, settings.librarySort, settings.librarySortAscending) {
        val filtered = library.filter { manga ->
            val matchesType = when (typeFilter) {
                "manga" -> !manga.isNovel
                "novels" -> manga.isNovel
                else -> true
            }
            val matchesQuery = query.isBlank() ||
                manga.title.contains(query, ignoreCase = true) ||
                manga.author.contains(query, ignoreCase = true) ||
                manga.tags.any { it.contains(query, ignoreCase = true) }
            val matchesFilter = when (filter) {
                "reading" -> manga.status == "reading" || manga.readCount > 0
                "unread" -> manga.unreadCount > 0
                "completed" -> manga.status == "completed" ||
                    (manga.chapters.isNotEmpty() && manga.unreadCount == 0)
                else -> true
            }
            val matchesCategory = categoryFilter == null || categoryFilter in manga.categoryIds
            matchesType && matchesQuery && matchesFilter && matchesCategory
        }
        val base = when (settings.librarySort) {
            "title" -> filtered.sortedByDescending { it.title.lowercase() }
            "added" -> filtered.sortedByDescending { it.addedAt }
            "unread" -> filtered.sortedByDescending { it.unreadCount }
            else -> filtered.sortedByDescending { if (it.lastReadAt > 0L) it.lastReadAt else it.addedAt }
        }
        if (settings.librarySortAscending) base.reversed() else base
    }

    val resume = remember(library) {
        library.filter { it.lastReadAt > 0L }.maxByOrNull { it.lastReadAt }
    }
    val resumeChapter = remember(resume) {
        resume?.currentChapter?.takeIf { !it.read }
            ?: resume?.nextChapter
            ?: resume?.chapters?.firstOrNull()
    }

    val columns = when (settings.libraryLayout) {
        "list" -> GridCells.Fixed(1)
        "compact" -> GridCells.Adaptive(minSize = 104.dp)
        else -> GridCells.Adaptive(minSize = 138.dp)
    }

    val hasExtraFilters = filter != "all" || categoryFilter != null

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Box {
                KizunaTopBar(
                    onSearch = { searchOpen = !searchOpen },
                    onFilter = { showFilterSheet = true },
                    filterActive = hasExtraFilters,
                    onAdd = { menuOpen = true }
                )
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopEnd
                ) {
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        ShelfMenuItem(Icons.Default.Edit, "write a novel") {
                            menuOpen = false
                            onWriteNovel()
                        }
                        ShelfMenuItem(Icons.Default.InsertDriveFile, "import a cbz file") {
                            menuOpen = false
                            onImportCbz()
                        }
                        ShelfMenuItem(Icons.Default.MenuBook, "import an epub (light novel)") {
                            menuOpen = false
                            onImportEpub()
                        }
                        ShelfMenuItem(Icons.Default.InsertDriveFile, "import a pdf (novel / manga)") {
                            menuOpen = false
                            onImportPdf()
                        }
                        ShelfMenuItem(Icons.Default.FolderOpen, "import a folder") {
                            menuOpen = false
                            onImportFolder()
                        }
                        ShelfMenuItem(Icons.Default.Explore, "browse sources") {
                            menuOpen = false
                            onBrowse()
                        }
                    }
                }
            }
            if (selectionMode) {
                Spacer(Modifier.height(8.dp))
                val selectedDownloadedChapters = remember(library, activeSelected) {
                    library
                        .filter { it.id in activeSelected && (it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:")) }
                        .sumOf { m -> m.chapters.count { it.pages.isNotEmpty() } }
                }
                val allVisibleSelected = visible.isNotEmpty() && visible.all { it.id in activeSelected }
                WindowCard(
                    title = "shelf.select",
                    badge = "${activeSelected.size} selected",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${activeSelected.size} title${if (activeSelected.size == 1) "" else "s"} · $selectedDownloadedChapters dl ch",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = LocalKizunaPalette.current.cardText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButtonPixel(
                            icon = Icons.Default.SelectAll,
                            contentDescription = if (allVisibleSelected) "Deselect all" else "Select all",
                            accent = if (allVisibleSelected) LocalAccent.current else Mist,
                            size = 32.dp,
                            onClick = {
                                selectedIds = if (allVisibleSelected) emptySet() else visible.map { it.id }.toSet()
                            }
                        )
                        IconButtonPixel(
                            icon = Icons.Default.Close,
                            contentDescription = "Cancel selection",
                            accent = Mist,
                            size = 32.dp,
                            onClick = { selectedIds = emptySet() }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = "delete chapters",
                            icon = Icons.Default.DeleteSweep,
                            accent = Mist,
                            enabled = selectedDownloadedChapters > 0,
                            modifier = Modifier.weight(1f),
                            onClick = { confirmAction = "chapters" }
                        )
                        PixelButton(
                            text = "delete manga",
                            icon = Icons.Default.Delete,
                            accent = PinkHot,
                            modifier = Modifier.weight(1f),
                            onClick = { confirmAction = "manga" }
                        )
                    }
                }
            }
            if (searchOpen) {
                Spacer(Modifier.height(8.dp))
                PixelTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "search your shelf...",
                    leadingIcon = Icons.Default.Search,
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
            }
            if (!selectionMode) {
                Spacer(Modifier.height(8.dp))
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
                        Triple("all", "all", library.size),
                        Triple("manga", "manga", mangaCount),
                        Triple("novels", "novels", novelCount)
                    ).forEach { (key, label, count) ->
                        val active = typeFilter == key
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) LocalAccent.current else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { typeFilter = key }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$label ($count)",
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = if (active) Ink else palette.chipText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyVerticalGrid(
                columns = columns,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasExtraFilters) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (filter != "all") {
                                KizunaChip(
                                    text = if (filter == "completed") "done ×" else "$filter ×",
                                    selected = true
                                ) { filter = "all" }
                            }
                            categoryFilter?.let { catId ->
                                val catName = state.categories.firstOrNull { it.id == catId }?.name ?: "category"
                                KizunaChip(text = "$catName ×", selected = true) { categoryFilter = null }
                            }
                        }
                    }
                }

        if (resume != null && resumeChapter != null && query.isBlank() && filter == "all" &&
            categoryFilter == null && settings.showContinueReading
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    ContinueCard(resume, resumeChapter) {
                        onOpenReader(resume.id, resumeChapter.id)
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${visible.size} title${if (visible.size == 1) "" else "s"} on your shelf",
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = Lilac,
                    letterSpacing = 0.5.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (selectionMode) "tap to select" else "hold to select ♡",
                    fontFamily = GaeguFamily,
                    fontSize = 15.sp,
                    color = Pink
                )
            }
        }

        items(visible, key = { it.id }) { manga ->
            val isSelected = manga.id in activeSelected
            if (settings.libraryLayout == "list") {
                LibraryListRow(
                    manga = manga,
                    modifier = Modifier.padding(bottom = 2.dp),
                    selected = isSelected,
                    selectionMode = selectionMode,
                    onLongClick = { toggleSelect(manga.id) },
                    onClick = {
                        if (selectionMode) toggleSelect(manga.id) else onOpenManga(manga.id)
                    }
                )
            } else {
                MangaCard(
                    manga = manga,
                    modifier = Modifier.padding(bottom = 2.dp),
                    showBadge = settings.showLibraryBadges,
                    showTitle = settings.showTitlesInGrid,
                    selected = isSelected,
                    selectionMode = selectionMode,
                    onLongClick = { toggleSelect(manga.id) }
                ) {
                    if (selectionMode) toggleSelect(manga.id) else onOpenManga(manga.id)
                }
            }
        }

        if (visible.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = if (library.isEmpty()) "shelf.exe is empty" else "no matches",
                    body = if (library.isEmpty()) {
                        "Import a CBZ, point Kizuna at a folder of images, or grab something from MangaDex."
                    } else {
                        "Nothing matched that search. Try a different word or filter."
                    },
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    PixelButton("browse mangadex", icon = Icons.Default.Explore, onClick = onBrowse)
                }
            }
        }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Sticker("♡ made by kurizu · local first", rotate = -2f)
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ShelfFilterDialog(
            statusFilter = filter,
            categoryFilter = categoryFilter,
            categories = state.categories,
            sort = settings.librarySort,
            ascending = settings.librarySortAscending,
            onStatusChange = { filter = it },
            onCategoryChange = { categoryFilter = it },
            onSortChange = onChangeSort,
            onReset = {
                filter = "all"
                categoryFilter = null
                onChangeSort("lastRead", false)
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (confirmAction != null && activeSelected.isNotEmpty()) {
        val palette = LocalKizunaPalette.current
        val deletingManga = confirmAction == "manga"
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = palette.cardBg,
            title = {
                Text(
                    if (deletingManga) "delete ${activeSelected.size} manga?" else "delete downloaded chapters?",
                    fontFamily = ChangoFamily,
                    fontSize = 20.sp,
                    color = palette.cardText
                )
            },
            text = {
                Text(
                    if (deletingManga) {
                        "This removes the selected title${if (activeSelected.size == 1) "" else "s"}, reading history, and any downloaded chapters from your shelf."
                    } else {
                        "This deletes offline downloaded chapters for the selected title${if (activeSelected.size == 1) "" else "s"} while keeping them on your shelf."
                    },
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val targets = activeSelected
                    confirmAction = null
                    selectedIds = emptySet()
                    if (deletingManga) onDeleteMangas(targets) else onDeleteDownloads(targets)
                }) {
                    Text(
                        if (deletingManga) "delete" else "delete chapters",
                        fontFamily = SilkscreenFamily,
                        fontSize = 10.sp,
                        color = PinkHot
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("cancel", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
}

@Composable
private fun ShelfMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                label,
                fontFamily = QuicksandFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        },
        leadingIcon = { Icon(icon, null, tint = Lilac) },
        onClick = onClick
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryListRow(
    manga: Manga,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.shadow)
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) Pink.copy(alpha = 0.25f) else palette.cardBg)
                .border(
                    if (selected) 3.dp else 2.5.dp,
                    if (selected) PinkHot else palette.border,
                    RoundedCornerShape(12.dp)
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (selected) PinkHot else Mist)
                        .border(2.dp, palette.border, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(Icons.Default.Check, "Selected", tint = Paper, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            Box(
                Modifier
                    .size(54.dp, 76.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(2.dp, palette.border, RoundedCornerShape(9.dp))
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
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
                Text(
                    listOfNotNull(
                        manga.author.takeIf { it.isNotBlank() },
                        manga.source,
                        relativeTime(manga.lastReadAt).takeIf { manga.lastReadAt > 0L }
                    ).joinToString(" · "),
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                PixelProgress(manga.progress, height = 8.dp)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${manga.readCount}/${manga.chapters.size} chapters · ${manga.unreadCount} unread",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = palette.cardTextSoft
                )
            }
            if (manga.unreadCount > 0) {
                Text(
                    "${manga.unreadCount}",
                    fontFamily = SilkscreenFamily,
                    fontSize = 9.sp,
                    color = Ink,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(LocalAccent.current)
                        .border(2.dp, Ink, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(
    manga: Manga,
    chapter: Chapter,
    onResume: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    WindowCard(
        title = "continue.exe",
        badge = relativeTime(manga.lastReadAt),
        titleIcon = Icons.Default.PlayArrow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp, 78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(2.5.dp, palette.border, RoundedCornerShape(10.dp))
            ) {
                CoverArt(manga.cover, Modifier.fillMaxSize(), manga.title)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    manga.title,
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = palette.cardText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    chapter.title,
                    fontFamily = SilkscreenFamily,
                    fontSize = 8.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(7.dp))
                PixelProgress(chapter.progress, height = 10.dp)
                Spacer(Modifier.height(5.dp))
                Text(
                    if (manga.isNovel) {
                        "${manga.readCount}/${manga.chapters.size} chapters done"
                    } else {
                        "${chapter.pageCount} pages · ${manga.readCount}/${manga.chapters.size} chapters done"
                    },
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    color = palette.cardTextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            IconButtonPixel(
                icon = Icons.Default.PlayArrow,
                contentDescription = "Resume",
                accent = LocalAccent.current,
                size = 44.dp,
                onClick = onResume
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfFilterDialog(
    statusFilter: String,
    categoryFilter: String?,
    categories: List<Category>,
    sort: String,
    ascending: Boolean,
    onStatusChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onSortChange: (String, Boolean) -> Unit,
    onReset: () -> Unit,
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
                title = "shelf.filter",
                badge = "sort & filter",
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Text("status", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "all" to "all",
                        "reading" to "reading",
                        "unread" to "unread",
                        "completed" to "done"
                    ).forEach { (key, label) ->
                        KizunaChip(label, selected = statusFilter == key) { onStatusChange(key) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("sort by", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "lastRead" to "last read",
                        "title" to "title",
                        "added" to "added",
                        "unread" to "unread"
                    ).forEach { (key, label) ->
                        KizunaChip(label, selected = sort == key) { onSortChange(key, ascending) }
                    }
                    KizunaChip(
                        text = if (ascending) "asc ↑" else "desc ↓",
                        selected = ascending
                    ) { onSortChange(sort, !ascending) }
                }
                if (categories.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("category", fontFamily = SilkscreenFamily, fontSize = 8.sp, color = palette.cardTextSoft)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        KizunaChip("all categories", selected = categoryFilter == null) {
                            onCategoryChange(null)
                        }
                        categories.forEach { cat ->
                            KizunaChip(cat.name, selected = categoryFilter == cat.id) {
                                onCategoryChange(if (categoryFilter == cat.id) null else cat.id)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("reset", accent = Mist, modifier = Modifier.weight(1f), onClick = onReset)
                    PixelButton("done", modifier = Modifier.weight(1f), onClick = onDismiss)
                }
            }
        }
    }
}
