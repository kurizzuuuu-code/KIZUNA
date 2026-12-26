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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveDone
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    onAddCategory: (String, (Category) -> Unit) -> Unit = { _, _ -> },
    onRestoreBuiltInCategory: (String, (Category) -> Unit) -> Unit = { _, _ -> },
    onRenameCategory: (String, String) -> Unit = { _, _ -> },
    onMoveCategory: (String, Int) -> Unit = { _, _ -> },
    onDeleteCategory: (String) -> Unit = {},
    onSetCategories: (Set<String>, Set<String>, Set<String>) -> Unit = { _, _, _ -> },
    onMarkRead: (Set<String>) -> Unit = {},
    onMarkUnread: (Set<String>) -> Unit = {},
    onDownloadMangas: (Set<String>) -> Unit = {},
    onDeleteMangas: (Set<String>) -> Unit,
    onDeleteDownloads: (Set<String>) -> Unit,
    onSelectionModeChange: (Boolean) -> Unit = {}
) {
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var categoryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmAction by remember { mutableStateOf<String?>(null) } // "manga" or "chapters"

    val sortedCategories = remember(state.categories) { state.categories.sortedBy { it.order } }
    val activeCategoryFilter = categoryFilter?.takeIf { id -> sortedCategories.any { it.id == id } }

    val library = state.library
    val settings = state.settings
    val validIds = remember(library) { library.map { it.id }.toSet() }
    val activeSelected = remember(selectedIds, validIds) { selectedIds.intersect(validIds) }
    val selectionMode = activeSelected.isNotEmpty()

    BackHandler(enabled = selectionMode) {
        selectedIds = emptySet()
    }

    LaunchedEffect(selectionMode) {
        onSelectionModeChange(selectionMode)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionModeChange(false) }
    }

    fun toggleSelect(mangaId: String) {
        selectedIds = if (mangaId in activeSelected) activeSelected - mangaId else activeSelected + mangaId
    }
    val categoryCounts = remember(library) {
        val counts = HashMap<String, Int>()
        library.forEach { manga ->
            manga.categoryIds.forEach { catId ->
                counts[catId] = (counts[catId] ?: 0) + 1
            }
        }
        counts
    }
    val visible = remember(library, query, filter, activeCategoryFilter, settings.librarySort, settings.librarySortAscending) {
        val filtered = library.filter { manga ->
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
            val matchesCategory = activeCategoryFilter == null || activeCategoryFilter in manga.categoryIds
            matchesQuery && matchesFilter && matchesCategory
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

    val hasExtraFilters = filter != "all"

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            if (selectionMode) {
                val palette = LocalKizunaPalette.current
                val allVisibleSelected = visible.isNotEmpty() && visible.all { it.id in activeSelected }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButtonPixel(
                        icon = Icons.Default.Close,
                        contentDescription = "Cancel selection",
                        accent = Mist,
                        size = 34.dp,
                        onClick = { selectedIds = emptySet() }
                    )
                    Text(
                        "${activeSelected.size} selected",
                        fontFamily = ChangoFamily,
                        fontSize = 19.sp,
                        color = Paper,
                        modifier = Modifier.weight(1f)
                    )
                    IconButtonPixel(
                        icon = Icons.Default.SelectAll,
                        contentDescription = if (allVisibleSelected) "Deselect all" else "Select all",
                        accent = if (allVisibleSelected) LocalAccent.current else Mist,
                        size = 34.dp,
                        onClick = {
                            selectedIds = if (allVisibleSelected) emptySet() else visible.map { it.id }.toSet()
                        }
                    )
                }
            } else {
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
            }
            if (searchOpen && !selectionMode) {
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
                        .horizontalScroll(rememberScrollState())
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allActive = activeCategoryFilter == null
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (allActive) LocalAccent.current else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { categoryFilter = null }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "all (${library.size})",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = if (allActive) Ink else palette.chipText,
                            maxLines = 1
                        )
                    }
                    sortedCategories.forEach { cat ->
                        val catCount = categoryCounts[cat.id] ?: 0
                        val active = activeCategoryFilter == cat.id
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) LocalAccent.current else androidx.compose.ui.graphics.Color.Transparent)
                                .combinedClickable(
                                    onClick = { categoryFilter = cat.id },
                                    onLongClick = { editingCategory = cat }
                                )
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${cat.name.lowercase()} ($catCount)",
                                fontFamily = SilkscreenFamily,
                                fontSize = 8.sp,
                                color = if (active) Ink else palette.chipText,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { showNewCategoryDialog = true }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Add category tab",
                            tint = palette.chipText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        val gridState = rememberLazyGridState()
        val gridScrollScope = rememberCoroutineScope()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                state = gridState,
                columns = columns,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 22.dp, top = 4.dp, bottom = 26.dp),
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
                        }
                    }
                }

        if (resume != null && resumeChapter != null && query.isBlank() && filter == "all" &&
            activeCategoryFilter == null && settings.showContinueReading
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

            val totalGridItems by remember { derivedStateOf { gridState.layoutInfo.totalItemsCount } }
            val gridScrollFraction by remember {
                derivedStateOf {
                    val info = gridState.layoutInfo
                    val maxIdx = (info.totalItemsCount - info.visibleItemsInfo.size).coerceAtLeast(1)
                    (gridState.firstVisibleItemIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                }
            }
            val gridScrollLabel by remember(visible.size) {
                derivedStateOf {
                    val pos = gridState.firstVisibleItemIndex.coerceIn(0, visible.size)
                    if (visible.isEmpty()) "" else "${(pos + 1).coerceAtMost(visible.size)} / ${visible.size}"
                }
            }
            com.kurizu.kizuna.ui.components.VerticalFastScroller(
                fraction = gridScrollFraction,
                visible = visible.size >= 10 && totalGridItems > 10,
                bubbleLabel = gridScrollLabel,
                onFractionChange = { f ->
                    val maxIdx = (totalGridItems - 1).coerceAtLeast(0)
                    val target = (f * maxIdx).toInt().coerceIn(0, maxIdx)
                    gridScrollScope.launch { gridState.scrollToItem(target) }
                },
                modifier = Modifier.align(Alignment.CenterEnd)
            )
            }
        }

        if (selectionMode) {
            val palette = LocalKizunaPalette.current
            val selectedDownloadedChapters = remember(library, activeSelected) {
                library
                    .filter { it.id in activeSelected && (it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:")) }
                    .sumOf { m -> m.chapters.count { it.pages.isNotEmpty() } }
            }
            val selectedUndownloadedChapters = remember(library, activeSelected) {
                library
                    .filter { it.id in activeSelected }
                    .sumOf { m ->
                        m.chapters.count { ch ->
                            ch.pages.isEmpty() && (
                                (m.source == "mangadex" && ch.remoteId != null) ||
                                    m.source.startsWith("ext:") ||
                                    (m.source.startsWith("novel:") && ch.remoteId != null)
                                )
                        }
                    }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(palette.cardBg)
                    .border(2.dp, palette.border)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelectionActionChip(
                    icon = Icons.AutoMirrored.Filled.Label,
                    label = "cat",
                    accent = LocalAccent.current,
                    modifier = Modifier.weight(1f)
                ) { showCategoryDialog = true }
                SelectionActionChip(
                    icon = Icons.Default.DoneAll,
                    label = "read",
                    accent = Mist,
                    modifier = Modifier.weight(1f)
                ) {
                    val targets = activeSelected
                    selectedIds = emptySet()
                    onMarkRead(targets)
                }
                SelectionActionChip(
                    icon = Icons.Default.RemoveDone,
                    label = "unread",
                    accent = Mist,
                    modifier = Modifier.weight(1f)
                ) {
                    val targets = activeSelected
                    selectedIds = emptySet()
                    onMarkUnread(targets)
                }
                SelectionActionChip(
                    icon = Icons.Default.Download,
                    label = "dl",
                    accent = Mist,
                    enabled = selectedUndownloadedChapters > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    val targets = activeSelected
                    selectedIds = emptySet()
                    onDownloadMangas(targets)
                }
                SelectionActionChip(
                    icon = Icons.Default.DeleteSweep,
                    label = "del dl",
                    accent = Mist,
                    enabled = selectedDownloadedChapters > 0,
                    modifier = Modifier.weight(1f)
                ) { confirmAction = "chapters" }
                SelectionActionChip(
                    icon = Icons.Default.Delete,
                    label = "delete",
                    accent = PinkHot,
                    modifier = Modifier.weight(1f)
                ) { confirmAction = "manga" }
            }
        }
    }

    if (showCategoryDialog && activeSelected.isNotEmpty()) {
        val selectedMangas = remember(library, activeSelected) {
            library.filter { it.id in activeSelected }
        }
        BatchCategorizeDialog(
            selectedCount = selectedMangas.size,
            categories = sortedCategories,
            selectedMangas = selectedMangas,
            onCreateCategory = { name, onCreated -> onAddCategory(name, onCreated) },
            onApply = { addIds, removeIds ->
                val targets = activeSelected
                showCategoryDialog = false
                selectedIds = emptySet()
                onSetCategories(targets, addIds, removeIds)
            },
            onDismiss = { showCategoryDialog = false }
        )
    }

    if (showNewCategoryDialog) {
        val hasMangaCat = sortedCategories.any { it.name.equals("Manga", ignoreCase = true) }
        val hasNovelsCat = sortedCategories.any {
            it.name.equals("Novels", ignoreCase = true) || it.name.equals("Novel", ignoreCase = true)
        }
        NewCategoryDialog(
            showRestoreManga = !hasMangaCat,
            showRestoreNovels = !hasNovelsCat,
            onRestoreBuiltIn = { kind ->
                onRestoreBuiltInCategory(kind) { created ->
                    categoryFilter = created.id
                }
                showNewCategoryDialog = false
            },
            onCreate = { name ->
                onAddCategory(name) { created ->
                    categoryFilter = created.id
                }
                showNewCategoryDialog = false
            },
            onDismiss = { showNewCategoryDialog = false }
        )
    }

    editingCategory?.let { cat ->
        val idx = sortedCategories.indexOfFirst { it.id == cat.id }
        EditCategoryTabDialog(
            category = cat,
            canMoveLeft = idx > 0,
            canMoveRight = idx in 0 until sortedCategories.lastIndex,
            onMove = { delta -> onMoveCategory(cat.id, delta) },
            onRename = { newName ->
                onRenameCategory(cat.id, newName)
                editingCategory = null
            },
            onDelete = {
                if (categoryFilter == cat.id) categoryFilter = null
                onDeleteCategory(cat.id)
                editingCategory = null
            },
            onDismiss = { editingCategory = null }
        )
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
                        com.kurizu.kizuna.ui.components.rememberSourceLabel(manga.source),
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

@Composable
private fun SelectionActionChip(
    icon: ImageVector,
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (enabled) accent else palette.chipBg)
            .border(1.5.dp, palette.border, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) Ink else palette.cardTextSoft,
            modifier = Modifier.size(16.dp)
        )
        Text(
            label,
            fontFamily = SilkscreenFamily,
            fontSize = 6.sp,
            color = if (enabled) Ink else palette.cardTextSoft,
            maxLines = 1
        )
    }
}

@Composable
private fun BatchCategorizeDialog(
    selectedCount: Int,
    categories: List<Category>,
    selectedMangas: List<Manga>,
    onCreateCategory: (String, (Category) -> Unit) -> Unit,
    onApply: (Set<String>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    // Map categoryId -> checked state (true = add to all, false = remove from all, null = unchanged/partial)
    val initialChecked = remember(categories, selectedMangas) {
        categories.associate { cat ->
            val count = selectedMangas.count { cat.id in it.categoryIds }
            cat.id to when {
                count == selectedMangas.size && selectedMangas.isNotEmpty() -> true
                count == 0 -> false
                else -> null
            }
        }
    }
    var states by remember(initialChecked) { mutableStateOf(initialChecked) }
    var newName by remember { mutableStateOf("") }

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
                title = "set.categories",
                badge = "$selectedCount title${if (selectedCount == 1) "" else "s"}",
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                if (categories.isEmpty()) {
                    Text(
                        "No custom categories yet. Create one below (like Manhwa, Favorites, or Reading) and it will appear as a tab on your shelf!",
                        fontFamily = QuicksandFamily,
                        fontSize = 13.sp,
                        color = palette.cardTextSoft
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            val st = states[cat.id]
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (st == true) LocalAccent.current.copy(alpha = 0.22f) else palette.chipBg)
                                    .border(
                                        2.dp,
                                        if (st == true) LocalAccent.current else palette.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        val next = if (st == true) false else true
                                        states = states + (cat.id to next)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            when (st) {
                                                true -> LocalAccent.current
                                                null -> Lilac
                                                false -> palette.cardBg
                                            }
                                        )
                                        .border(1.5.dp, palette.border, RoundedCornerShape(5.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (st == true) {
                                        Icon(Icons.Default.Check, null, tint = Ink, modifier = Modifier.size(13.dp))
                                    } else if (st == null) {
                                        Text("–", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = Ink)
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
                                if (st == null) {
                                    Text(
                                        "some",
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 7.sp,
                                        color = palette.cardTextSoft
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = "new category (e.g. manhwa)...",
                        modifier = Modifier.weight(1f),
                        onDone = {
                            val clean = newName.trim()
                            if (clean.isNotBlank()) {
                                newName = ""
                                onCreateCategory(clean) { created ->
                                    states = states + (created.id to true)
                                }
                            }
                        }
                    )
                    IconButtonPixel(
                        icon = Icons.Default.Add,
                        contentDescription = "Add category",
                        accent = LocalAccent.current,
                        size = 40.dp
                    ) {
                        val clean = newName.trim()
                        if (clean.isNotBlank()) {
                            newName = ""
                            onCreateCategory(clean) { created ->
                                states = states + (created.id to true)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("cancel", accent = Mist, modifier = Modifier.weight(1f), onClick = onDismiss)
                    PixelButton("save", modifier = Modifier.weight(1f)) {
                        val toAdd = states.filterValues { it == true }.keys
                        val toRemove = states.filterValues { it == false }.keys
                        onApply(toAdd, toRemove)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewCategoryDialog(
    showRestoreManga: Boolean = false,
    showRestoreNovels: Boolean = false,
    onRestoreBuiltIn: (String) -> Unit = {},
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    var name by remember { mutableStateOf("") }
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
                title = "new.category",
                badge = "tab",
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    "Add a new shelf tab (hold any tab later to rename or delete it).",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = palette.cardTextSoft
                )
                if (showRestoreManga || showRestoreNovels) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "put back:",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                        if (showRestoreManga) {
                            KizunaChip(text = "+ manga", selected = false) {
                                onRestoreBuiltIn("manga")
                            }
                        }
                        if (showRestoreNovels) {
                            KizunaChip(text = "+ novels", selected = false) {
                                onRestoreBuiltIn("novels")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PixelTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "category name...",
                    onDone = {
                        if (name.trim().isNotBlank()) onCreate(name.trim())
                    }
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("cancel", accent = Mist, modifier = Modifier.weight(1f), onClick = onDismiss)
                    PixelButton("add tab", enabled = name.trim().isNotBlank(), modifier = Modifier.weight(1f)) {
                        onCreate(name.trim())
                    }
                }
            }
        }
    }
}

@Composable
private fun EditCategoryTabDialog(
    category: Category,
    canMoveLeft: Boolean = false,
    canMoveRight: Boolean = false,
    onMove: (Int) -> Unit = {},
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    var name by remember(category.id) { mutableStateOf(category.name) }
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
                title = "edit.category",
                badge = "tab",
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    "Rename, reorder, or delete “${category.name}”. Your titles stay safe in All.",
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(10.dp))
                PixelTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "category name...",
                    onDone = {
                        if (name.trim().isNotBlank()) onRename(name.trim())
                    }
                )
                if (canMoveLeft || canMoveRight) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelButton(
                            text = "← move left",
                            accent = Mist,
                            enabled = canMoveLeft,
                            modifier = Modifier.weight(1f)
                        ) { onMove(-1) }
                        PixelButton(
                            text = "move right →",
                            accent = Mist,
                            enabled = canMoveRight,
                            modifier = Modifier.weight(1f)
                        ) { onMove(1) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("delete", icon = Icons.Default.Delete, accent = PinkHot, modifier = Modifier.weight(1f)) {
                        onDelete()
                    }
                    PixelButton("save", enabled = name.trim().isNotBlank(), modifier = Modifier.weight(1f)) {
                        onRename(name.trim())
                    }
                }
                Spacer(Modifier.height(6.dp))
                PixelButton("cancel", accent = Mist, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
            }
        }
    }
}
