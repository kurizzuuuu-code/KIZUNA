package com.kurizu.kizuna.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kurizu.kizuna.KizunaViewModel
import com.kurizu.kizuna.data.Category
import com.kurizu.kizuna.data.PersistedState
import com.kurizu.kizuna.ui.components.CoverArt
import com.kurizu.kizuna.ui.components.ColorWheelDialog
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.KizunaChip
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.PixelTextField
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.components.Sticker
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.components.relativeTime
import com.kurizu.kizuna.ui.theme.ChangoFamily
import com.kurizu.kizuna.ui.theme.Coral
import com.kurizu.kizuna.ui.theme.Cyan
import com.kurizu.kizuna.ui.theme.GaeguFamily
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.InkSoft
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.Lime
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mint
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Orchid
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.Peach
import com.kurizu.kizuna.ui.theme.Pink
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import com.kurizu.kizuna.ui.theme.Sky
import com.kurizu.kizuna.ui.theme.Yellow
import com.kurizu.kizuna.ui.theme.accentColor
import com.kurizu.kizuna.ui.theme.parseHexColor

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoreScreen(
    state: PersistedState,
    storage: Long,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenReader: (String, String) -> Unit = { _, _ -> },
    vm: KizunaViewModel
) {
    val palette = LocalKizunaPalette.current
    val settings = state.settings
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val installedExts by vm.installedExtensions.collectAsStateWithLifecycle()
    val availableExts by vm.availableExtensions.collectAsStateWithLifecycle()
    val checkingAppUpdate by vm.checkingAppUpdate.collectAsStateWithLifecycle()
    val appUpdateStatus by vm.appUpdateStatus.collectAsStateWithLifecycle()
    var confirmDeleteImports by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var renameCategory by remember { mutableStateOf<Category?>(null) }
    var deleteCategoryTarget by remember { mutableStateOf<Category?>(null) }
    var newCategory by remember { mutableStateOf("") }
    var autoBackups by remember { mutableStateOf(vm.listAutoBackups()) }
    var restoreAutoTarget by remember { mutableStateOf<java.io.File?>(null) }
    var showAccentWheel by remember { mutableStateOf(false) }
    var showThemeWheel by remember { mutableStateOf(false) }

    val localCount = remember(state.library) { state.library.count { it.source == "local" } }
    val offlineChapters = remember(state.library) {
        state.library
            .filter { it.source == "mangadex" || it.source.startsWith("ext:") || it.source.startsWith("novel:") }
            .sumOf { manga -> manga.chapters.count { it.pages.isNotEmpty() } }
    }
    val updateCount = remember(availableExts, installedExts) {
        availableExts.count { ext ->
            val installed = installedExts.firstOrNull { it.packageName == ext.packageName }
            installed != null && ext.versionCode > installed.versionCode
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(title = "settings", subtitle = "everything, mihon-style")
        }

        item {
            val activeDl = downloads
            WindowCard(
                title = "downloads.sys",
                badge = if (activeDl != null) "${activeDl.completedChapters}/${activeDl.totalChapters}" else "$offlineChapters saved",
                titleIcon = Icons.Default.Download,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (activeDl != null) {
                                "downloading ${activeDl.currentChapterTitle}"
                            } else if (offlineChapters > 0) {
                                "$offlineChapters offline chapter${if (offlineChapters == 1) "" else "s"} ready"
                            } else {
                                "Offline chapters & download queue"
                            },
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.cardText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (activeDl != null) {
                                "${activeDl.completedChapters}/${activeDl.totalChapters} chapters · tap to manage"
                            } else {
                                "${vm.formatBytes(storage)} stored offline"
                            },
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                    }
                    PixelButton(
                        text = "open",
                        icon = Icons.Default.Download,
                        onClick = onOpenDownloads
                    )
                }
            }
        }

        item {
            val totalManga = remember(state.library) { state.library.count { !it.isNovel } }
            val totalNovels = remember(state.library) { state.library.count { it.isNovel } }
            val chaptersRead = remember(state.library) { state.library.sumOf { it.readCount } }
            val readingStreak = remember(state.dailyReadingSeconds, state.history) {
                val map = state.dailyReadingSeconds.toMutableMap()
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                state.history.forEach { entry ->
                    val k = fmt.format(java.util.Date(entry.at))
                    if ((map[k] ?: 0L) <= 0L) map[k] = 60L
                }
                com.kurizu.kizuna.data.KizunaRepository.computeCurrentStreakDays(map)
            }
            val topGenres = remember(state.library) {
                state.library
                    .flatMap { it.tags }
                    .map { it.trim() }
                    .filter { it.isNotBlank() && !it.equals("Light Novel", true) && !it.equals("Original", true) }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
                    .take(4)
            }
            WindowCard(
                title = "reading.stats",
                badge = if (readingStreak > 0) "$readingStreak d streak" else "${state.library.size} titles",
                titleIcon = Icons.Default.BarChart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile(label = "manga", value = "$totalManga", modifier = Modifier.weight(1f))
                    StatTile(label = "novels", value = "$totalNovels", modifier = Modifier.weight(1f))
                    StatTile(label = "ch read", value = "$chaptersRead", modifier = Modifier.weight(1f))
                    StatTile(label = "saved", value = "${state.bookmarks.size}", modifier = Modifier.weight(1f))
                }
                if (topGenres.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "top genres",
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = palette.cardTextSoft
                    )
                    Spacer(Modifier.height(4.dp))
                    val maxCount = topGenres.first().value.coerceAtLeast(1)
                    topGenres.forEach { (genre, count) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                genre,
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = palette.cardText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(86.dp)
                            )
                            PixelProgress(
                                progress = count.toFloat() / maxCount,
                                height = 8.dp,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "$count",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = Orchid
                            )
                        }
                    }
                }
            }
        }

        item {
            WindowCard(
                title = "bookmarks.txt",
                badge = "${state.bookmarks.size}",
                titleIcon = Icons.Default.Bookmark,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.bookmarks.isEmpty()) {
                    Text(
                        "Tap the bookmark icon inside the Manga or Novel reader to save favorite pages and quotes here.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = palette.cardTextSoft
                    )
                } else {
                    state.bookmarks.take(12).forEach { bm ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.chipBg)
                                .border(1.5.dp, palette.border, RoundedCornerShape(9.dp))
                                .clickable { onOpenReader(bm.mangaId, bm.chapterId) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    bm.mangaTitle,
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = palette.cardText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${bm.chapterTitle} · ${if (bm.isNovel) "¶${bm.page + 1}" else "p.${bm.page + 1}"}",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = Orchid,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (bm.snippet.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "“${bm.snippet}”",
                                        fontFamily = QuicksandFamily,
                                        fontSize = 11.sp,
                                        color = palette.cardTextSoft,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            IconButtonPixel(
                                icon = Icons.Default.Delete,
                                contentDescription = "Remove bookmark",
                                accent = Mist,
                                size = 28.dp
                            ) {
                                vm.removeBookmark(bm.id)
                            }
                        }
                    }
                    if (state.bookmarks.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        PixelButton("clear bookmarks", accent = Mist, modifier = Modifier.fillMaxWidth()) {
                            vm.clearBookmarks()
                        }
                    }
                }
            }
        }

        item {
            WindowCard(
                title = "about-me.txt",
                badge = "hi",
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Mist)
                            .border(3.dp, Ink, RoundedCornerShape(16.dp))
                    ) {
                        CoverArt(
                            "asset:demo/about/avatar.png",
                            Modifier.fillMaxSize(),
                            "kurizu",
                            ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("kurizu", fontFamily = ChangoFamily, fontSize = 24.sp, color = palette.cardText)
                        Text(
                            "artist · developer · night owl",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = palette.cardTextSoft
                        )
                        Spacer(Modifier.height(6.dp))
                        Sticker("♡ pixel hearts forever", rotate = -2f)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Kizuna keeps the purple pixel windows and adds Mihon's controls: sources, extensions, categories, a real reader, downloads and backups.",
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(10.dp))
                val currentVer = com.kurizu.kizuna.data.AppUpdater.normalizeVersion(com.kurizu.kizuna.BuildConfig.VERSION_NAME)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.chipBg)
                        .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "current version: v$currentVer",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardText
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            when {
                                checkingAppUpdate -> "checking GitHub Releases..."
                                !appUpdateStatus.isNullOrBlank() -> appUpdateStatus.orEmpty()
                                else -> "tap below to check for updates"
                            },
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (appUpdateStatus?.startsWith("✓") == true) Orchid else palette.cardTextSoft
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                PixelButton(
                    text = if (checkingAppUpdate) "checking..." else "check for updates",
                    icon = Icons.Default.Refresh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    vm.checkForAppUpdate(silent = false)
                }
            }
        }

        // ------------------------------------------------------------- general
        item {
            WindowCard(
                title = "general.cfg",
                badge = "general",
                titleIcon = Icons.Default.Tune,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Theme
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "theme",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = palette.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        settings.themeMode,
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = LocalAccent.current
                    )
                }
                Spacer(Modifier.height(6.dp))
                ChipRow(
                    options = listOf(
                        "light" to "light",
                        "dark" to "dark",
                        "pink" to "pink",
                        "amoled" to "amoled",
                        "matcha" to "matcha",
                        "ocean" to "ocean",
                        "custom" to "custom"
                    ),
                    selected = settings.themeMode,
                    onSelect = { value -> vm.updateSettings { it.copy(themeMode = value) } }
                )
                if (settings.themeMode == "custom") {
                    Spacer(Modifier.height(8.dp))
                    val customSwatch = parseHexColor(settings.customThemeColor) ?: Orchid
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.chipBg)
                            .border(1.5.dp, palette.border.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showThemeWheel = true }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(customSwatch)
                                    .border(2.dp, palette.border, CircleShape)
                            )
                            Column {
                                Text(
                                    "base color",
                                    fontFamily = QuicksandFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.cardText
                                )
                                Text(
                                    settings.customThemeColor,
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = palette.cardTextSoft
                                )
                            }
                        }
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.cardBgDim)
                                .border(1.5.dp, palette.border, RoundedCornerShape(8.dp))
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(true to "dark", false to "light").forEach { (isDarkChoice, lbl) ->
                                val active = settings.customThemeDark == isDarkChoice
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) LocalAccent.current else androidx.compose.ui.graphics.Color.Transparent)
                                        .clickable { vm.updateSettings { it.copy(customThemeDark = isDarkChoice) } }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        lbl,
                                        fontFamily = SilkscreenFamily,
                                        fontSize = 7.sp,
                                        color = if (active) Ink else palette.cardTextSoft
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = palette.border.copy(alpha = 0.14f), thickness = 1.dp)
                Spacer(Modifier.height(12.dp))

                // Accent color
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "accent color",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = palette.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        settings.accent.lowercase(),
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = LocalAccent.current
                    )
                }
                Spacer(Modifier.height(8.dp))
                val presetAccents = listOf(
                    "pink" to Pink,
                    "coral" to Coral,
                    "peach" to Peach,
                    "yellow" to Yellow,
                    "lime" to Lime,
                    "mint" to Mint,
                    "cyan" to Cyan,
                    "sky" to Sky,
                    "orchid" to Orchid
                )
                val isCustomAccent = settings.accent.startsWith("#")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                androidx.compose.ui.graphics.Brush.sweepGradient(
                                    listOf(PinkHot, Yellow, Lime, Cyan, Orchid, PinkHot)
                                )
                            )
                            .border(
                                if (isCustomAccent) 3.dp else 2.dp,
                                if (isCustomAccent) palette.border else Lilac,
                                CircleShape
                            )
                            .clickable { showAccentWheel = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (isCustomAccent) accentColor(settings.accent) else Paper)
                                .border(1.5.dp, Ink, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ColorLens,
                                contentDescription = "Custom color wheel",
                                tint = Ink,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    presetAccents.forEach { (name, color) ->
                        AccentDot(name = name, color = color, selected = settings.accent == name) {
                            vm.updateSettings { it.copy(accent = name) }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = palette.border.copy(alpha = 0.14f), thickness = 1.dp)
                Spacer(Modifier.height(12.dp))

                // Start screen
                SettingLabel("start screen")
                ChipRow(
                    options = listOf(
                        "library" to "shelf",
                        "updates" to "updates",
                        "history" to "history",
                        "browse" to "browse",
                        "more" to "settings"
                    ),
                    selected = settings.startScreen,
                    onSelect = { value -> vm.updateSettings { it.copy(startScreen = value) } }
                )

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.border.copy(alpha = 0.14f), thickness = 1.dp)
                Spacer(Modifier.height(6.dp))

                SettingToggle(
                    title = "reduce motion",
                    subtitle = "stops the twinkling pixel background",
                    checked = settings.reduceMotion
                ) { vm.updateSettings { it.copy(reduceMotion = !it.reduceMotion) } }
                SettingToggle(
                    title = "confirm before exiting",
                    subtitle = "asks before closing Kizuna from the shelf",
                    checked = settings.confirmExit
                ) { vm.updateSettings { it.copy(confirmExit = !it.confirmExit) } }
            }
        }

        // ------------------------------------------------------- cozy ambience
        item {
            WindowCard(
                title = "ambience.cfg",
                badge = if (settings.ambientEnabled) settings.ambientTrack else "off",
                titleIcon = Icons.Default.MusicNote,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingToggle(
                    title = "cozy ambience",
                    subtitle = "play soft rain, cafe, or lo-fi loops while using Kizuna",
                    checked = settings.ambientEnabled
                ) { vm.updateSettings { it.copy(ambientEnabled = !it.ambientEnabled) } }

                if (settings.ambientEnabled) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = palette.border.copy(alpha = 0.14f), thickness = 1.dp)
                    Spacer(Modifier.height(10.dp))
                    SettingLabel("soundscape")
                    ChipRow(
                        options = listOf(
                            "rain" to "rain",
                            "cafe" to "cafe",
                            "lofi" to "lo-fi"
                        ),
                        selected = settings.ambientTrack,
                        onSelect = { track -> vm.updateSettings { it.copy(ambientTrack = track) } }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "volume",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardTextSoft,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(settings.ambientVolume * 100).toInt()}%",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = LocalAccent.current
                        )
                    }
                    Slider(
                        value = settings.ambientVolume.coerceIn(0.05f, 1f),
                        onValueChange = { v -> vm.updateSettings { it.copy(ambientVolume = v) } },
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = LocalAccent.current,
                            activeTrackColor = LocalAccent.current,
                            inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                        )
                    )
                }
            }
        }

        // ------------------------------------------------------------- library
        item {
            WindowCard(
                title = "library.cfg",
                badge = "${state.library.size} titles",
                titleIcon = Icons.Default.MenuBook,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingLabel("layout")
                ChipRow(
                    options = listOf("grid" to "grid", "compact" to "compact", "list" to "list"),
                    selected = settings.libraryLayout,
                    onSelect = { value -> vm.updateSettings { it.copy(libraryLayout = value) } }
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("sort by")
                ChipRow(
                    options = listOf(
                        "lastRead" to "last read",
                        "added" to "date added",
                        "title" to "title",
                        "unread" to "unread"
                    ),
                    selected = settings.librarySort,
                    onSelect = { value -> vm.updateSettings { it.copy(librarySort = value) } }
                )
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "ascending order",
                    subtitle = "flip the sort direction",
                    checked = settings.librarySortAscending
                ) { vm.updateSettings { it.copy(librarySortAscending = !it.librarySortAscending) } }
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "unread badges",
                    subtitle = "show the chapter count on covers",
                    checked = settings.showLibraryBadges
                ) { vm.updateSettings { it.copy(showLibraryBadges = !it.showLibraryBadges) } }
                SettingToggle(
                    title = "continue reading card",
                    subtitle = "resume the last title at the top of the shelf",
                    checked = settings.showContinueReading
                ) { vm.updateSettings { it.copy(showContinueReading = !it.showContinueReading) } }
                SettingToggle(
                    title = "titles on covers",
                    subtitle = "hide text if you prefer clean art",
                    checked = settings.showTitlesInGrid
                ) { vm.updateSettings { it.copy(showTitlesInGrid = !it.showTitlesInGrid) } }
                Spacer(Modifier.height(14.dp))
                SettingToggle(
                    title = "automatic background updates",
                    subtitle = "check manga & novels in the background (battery-safe)",
                    checked = settings.autoUpdateLibrary
                ) { vm.updateSettings { it.copy(autoUpdateLibrary = !it.autoUpdateLibrary) } }
                SettingToggle(
                    title = "live update scanner",
                    subtitle = "auto-scan active titles when you open Kizuna (15m cooldown)",
                    checked = settings.liveUpdateScanner
                ) { vm.updateSettings { it.copy(liveUpdateScanner = !it.liveUpdateScanner) } }
                SettingToggle(
                    title = "chapter update notifications",
                    subtitle = "notify when new manga or novel chapters drop",
                    checked = settings.notifyChapterUpdates
                ) { vm.updateSettings { it.copy(notifyChapterUpdates = !it.notifyChapterUpdates) } }
                Spacer(Modifier.height(8.dp))
                SettingLabel("background scan interval")
                ChipRow(
                    options = listOf(
                        "manual" to "manual",
                        "3h" to "3 hours",
                        "6h" to "6 hours",
                        "12h" to "12 hours",
                        "24h" to "daily"
                    ),
                    selected = settings.updateInterval,
                    onSelect = { value -> vm.updateSettings { it.copy(updateInterval = value) } }
                )
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "skip completed & dropped",
                    subtitle = "only scan ongoing manga & novels (saves data & battery)",
                    checked = settings.updateOnlyUnread
                ) { vm.updateSettings { it.copy(updateOnlyUnread = !it.updateOnlyUnread) } }
                SettingToggle(
                    title = "auto-update on wi-fi only",
                    subtitle = "avoid using mobile data for automatic scans",
                    checked = settings.updateWifiOnly
                ) { vm.updateSettings { it.copy(updateWifiOnly = !it.updateWifiOnly) } }
            }
        }

        // ---------------------------------------------------------- categories
        item {
            WindowCard(
                title = "categories.cfg",
                badge = "${state.categories.size}",
                modifier = Modifier.fillMaxWidth()
            ) {
                val sortedCats = state.categories.sortedBy { it.order }
                if (sortedCats.isEmpty()) {
                    Text(
                        "No categories yet. Make shelves like “Manga”, “Novels”, or “Favorites”.",
                        fontFamily = QuicksandFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.cardTextSoft
                    )
                }
                sortedCats.forEachIndexed { idx, category ->
                    val count = state.library.count { category.id in it.categoryIds }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .combinedClickable(
                                onClick = { renameCategory = category },
                                onLongClick = { deleteCategoryTarget = category }
                            )
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                category.name,
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = palette.cardText
                            )
                            Text(
                                "$count title${if (count == 1) "" else "s"} · tap rename · hold delete",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = palette.cardTextSoft
                            )
                        }
                        if (sortedCats.size > 1) {
                            IconButtonPixel(
                                icon = Icons.Default.ArrowUpward,
                                contentDescription = "Move up",
                                accent = if (idx > 0) Mist else palette.chipBg,
                                size = 26.dp,
                                onClick = { if (idx > 0) vm.moveCategory(category.id, -1) }
                            )
                            IconButtonPixel(
                                icon = Icons.Default.ArrowDownward,
                                contentDescription = "Move down",
                                accent = if (idx < sortedCats.lastIndex) Mist else palette.chipBg,
                                size = 26.dp,
                                onClick = { if (idx < sortedCats.lastIndex) vm.moveCategory(category.id, 1) }
                            )
                        }
                        IconButtonPixel(
                            icon = Icons.Default.Delete,
                            contentDescription = "Delete category",
                            accent = PinkHot,
                            size = 28.dp,
                            onClick = { deleteCategoryTarget = category }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.border.copy(alpha = 0.14f), thickness = 1.dp)
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "ask category when adding",
                    subtitle = "show category picker whenever you add a manga or novel",
                    checked = settings.askCategoryOnAdd
                ) { vm.updateSettings { it.copy(askCategoryOnAdd = !it.askCategoryOnAdd) } }
                if (!settings.askCategoryOnAdd) {
                    Spacer(Modifier.height(6.dp))
                    SettingLabel("default category for 1-tap add")
                    val defaultOpts = buildList {
                        add("" to "auto (manga/novels)")
                        add("none" to "all only")
                        sortedCats.forEach { add(it.id to it.name.lowercase()) }
                    }
                    ChipRow(
                        options = defaultOpts,
                        selected = settings.defaultCategoryId,
                        onSelect = { id -> vm.updateSettings { it.copy(defaultCategoryId = id) } }
                    )
                }
                val hasMangaCat = state.categories.any { it.name.equals("Manga", ignoreCase = true) }
                val hasNovelsCat = state.categories.any {
                    it.name.equals("Novels", ignoreCase = true) || it.name.equals("Novel", ignoreCase = true)
                }
                if (!hasMangaCat || !hasNovelsCat) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "restore:",
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = palette.cardTextSoft
                        )
                        if (!hasMangaCat) {
                            KizunaChip(text = "+ manga", selected = false) {
                                vm.restoreBuiltInCategory("manga")
                            }
                        }
                        if (!hasNovelsCat) {
                            KizunaChip(text = "+ novels", selected = false) {
                                vm.restoreBuiltInCategory("novels")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        placeholder = "new category name...",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    PixelButton("add") {
                        if (newCategory.isNotBlank()) {
                            vm.addCategory(newCategory)
                            newCategory = ""
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Assign categories from a title's ⋮ menu on its detail page.",
                    fontFamily = GaeguFamily,
                    fontSize = 15.sp,
                    color = palette.cardTextSoft
                )
            }
        }

        // -------------------------------------------------------------- reader
        item {
            WindowCard(
                title = "reader.cfg",
                badge = settings.readerMode,
                titleIcon = Icons.Default.MenuBook,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingLabel("reading mode")
                ChipRow(
                    options = listOf("paged" to "paged", "vertical" to "vertical"),
                    selected = settings.readerMode,
                    onSelect = { value -> vm.updateSettings { it.copy(readerMode = value) } }
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("direction")
                ChipRow(
                    options = listOf("ltr" to "left to right", "rtl" to "right to left"),
                    selected = settings.readingDirection,
                    onSelect = { value -> vm.updateSettings { it.copy(readingDirection = value) } }
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("background")
                ChipRow(
                    options = listOf("black" to "black", "gray" to "gray", "white" to "white"),
                    selected = settings.readerBackground,
                    onSelect = { value -> vm.updateSettings { it.copy(readerBackground = value) } }
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("color filter")
                ChipRow(
                    options = listOf(
                        "none" to "none",
                        "grayscale" to "grayscale",
                        "sepia" to "sepia",
                        "invert" to "invert",
                        "warm" to "warm night"
                    ),
                    selected = settings.readerColorFilter,
                    onSelect = { value -> vm.updateSettings { it.copy(readerColorFilter = value) } }
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("warm blue-light filter · ${(settings.readerWarmTint * 100).toInt()}%")
                Slider(
                    value = settings.readerWarmTint.coerceIn(0f, 0.7f),
                    onValueChange = { value -> vm.updateSettings { it.copy(readerWarmTint = value) } },
                    valueRange = 0f..0.7f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalAccent.current,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                    )
                )
                Spacer(Modifier.height(14.dp))
                SettingLabel("page gap · ${settings.readerPageGap}dp")
                Slider(
                    value = settings.readerPageGap.toFloat(),
                    onValueChange = { value -> vm.updateSettings { it.copy(readerPageGap = value.toInt()) } },
                    valueRange = 0f..24f,
                    steps = 11,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalAccent.current,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = Lilac
                    )
                )
                SettingLabel("brightness · ${(settings.readerBrightness * 100).toInt()}%")
                Slider(
                    value = settings.readerBrightness,
                    onValueChange = { value -> vm.updateSettings { it.copy(readerBrightness = value) } },
                    valueRange = 0.3f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = LocalAccent.current,
                        activeTrackColor = LocalAccent.current,
                        inactiveTrackColor = Lilac
                    )
                )
                SettingToggle(
                    title = "keep screen on",
                    subtitle = "no dimming while you read",
                    checked = settings.keepScreenOn
                ) { vm.updateSettings { it.copy(keepScreenOn = !it.keepScreenOn) } }
                SettingToggle(
                    title = "show page number",
                    subtitle = "page count + slider in the reader",
                    checked = settings.showPageNumber
                ) { vm.updateSettings { it.copy(showPageNumber = !it.showPageNumber) } }
                SettingToggle(
                    title = "fullscreen",
                    subtitle = "hide status and navigation bars",
                    checked = settings.readerFullscreen
                ) { vm.updateSettings { it.copy(readerFullscreen = !it.readerFullscreen) } }
                SettingToggle(
                    title = "tap zones",
                    subtitle = "tap left/right to turn pages",
                    checked = settings.readerTapZones
                ) { vm.updateSettings { it.copy(readerTapZones = !it.readerTapZones) } }
                SettingToggle(
                    title = "double tap zoom",
                    subtitle = "zoom into a page, double tap to reset",
                    checked = settings.readerDoubleTapZoom
                ) { vm.updateSettings { it.copy(readerDoubleTapZoom = !it.readerDoubleTapZoom) } }
                SettingToggle(
                    title = "volume keys turn pages",
                    subtitle = "handy for one-handed reading",
                    checked = settings.readerVolumeKeys
                ) { vm.updateSettings { it.copy(readerVolumeKeys = !it.readerVolumeKeys) } }
                SettingToggle(
                    title = "auto-crop borders",
                    subtitle = "smartly trims white or black scan margins without cutting artwork",
                    checked = settings.readerCropBorders
                ) { vm.updateSettings { it.copy(readerCropBorders = !it.readerCropBorders) } }
                SettingToggle(
                    title = "double-page spread (landscape)",
                    subtitle = "shows two manga pages side-by-side when rotated or on tablets",
                    checked = settings.readerDoublePage
                ) { vm.updateSettings { it.copy(readerDoublePage = !it.readerDoublePage) } }
                Spacer(Modifier.height(8.dp))
                SettingLabel("preload pages")
                ChipRow(
                    options = listOf("1" to "1", "3" to "3", "5" to "5"),
                    selected = settings.readerPreload.toString(),
                    onSelect = { value ->
                        vm.updateSettings { it.copy(readerPreload = value.toIntOrNull() ?: 3) }
                    }
                )
                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "auto-open next chapter",
                    subtitle = "starts the next chapter after a short countdown",
                    checked = settings.readerAutoNextChapter
                ) { vm.updateSettings { it.copy(readerAutoNextChapter = !it.readerAutoNextChapter) } }
            }
        }

        // ----------------------------------------------------------- downloads
        item {
            WindowCard(
                title = "downloads.cfg",
                badge = "$offlineChapters saved",
                titleIcon = Icons.Default.Download,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingToggle(
                    title = "download only on wifi",
                    subtitle = "protect mobile data",
                    checked = settings.downloadOnlyOnWifi
                ) { vm.updateSettings { it.copy(downloadOnlyOnWifi = !it.downloadOnlyOnWifi) } }
                SettingToggle(
                    title = "auto-download new chapters",
                    subtitle = "save new chapters after a library update",
                    checked = settings.autoDownloadNewChapters
                ) { vm.updateSettings { it.copy(autoDownloadNewChapters = !it.autoDownloadNewChapters) } }
                SettingToggle(
                    title = "remove after reading",
                    subtitle = "delete downloaded pages when a chapter is finished",
                    checked = settings.removeAfterRead
                ) { vm.updateSettings { it.copy(removeAfterRead = !it.removeAfterRead) } }
                Spacer(Modifier.height(10.dp))
                SettingLabel("parallel downloads")
                ChipRow(
                    options = listOf("1" to "1", "2" to "2", "3" to "3", "4" to "4"),
                    selected = settings.concurrentDownloads.toString(),
                    onSelect = { value ->
                        vm.updateSettings { it.copy(concurrentDownloads = value.toIntOrNull() ?: 3) }
                    }
                )
                Spacer(Modifier.height(10.dp))
                PixelButton(
                    text = "manage downloads ($offlineChapters)",
                    icon = Icons.Default.Download,
                    accent = Mist,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenDownloads
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Downloads live in app storage under library/<title>/offline. Use the download icon on a chapter to save it.",
                    fontFamily = QuicksandFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = palette.cardTextSoft
                )
            }
        }

        // ------------------------------------------------------------ tracking
        item {
            val trackerCtx = androidx.compose.ui.platform.LocalContext.current
            var trackerConnectService by remember { mutableStateOf<String?>(null) }
            var tokenDraft by remember { mutableStateOf("") }
            var clientIdDraft by remember { mutableStateOf("") }
            val connectedCount = listOf(settings.aniListToken.isNotBlank(), settings.malToken.isNotBlank()).count { it }

            WindowCard(
                title = "tracking.cfg",
                badge = if (connectedCount > 0) "$connectedCount linked" else if (settings.trackingAuto) "auto" else "manual",
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Connect AniList or MyAnimeList to search, bind shelf titles, and auto-sync chapters as you read.",
                    fontFamily = QuicksandFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(10.dp))

                // AniList Account Row
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardBgDim)
                        .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "AniList",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.cardText
                        )
                        Text(
                            if (settings.aniListToken.isNotBlank()) {
                                "connected as @${settings.aniListUsername.ifBlank { "user" }}"
                            } else {
                                "not connected · GraphQL sync"
                            },
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = if (settings.aniListToken.isNotBlank()) LocalAccent.current else palette.cardTextSoft
                        )
                    }
                    if (settings.aniListToken.isNotBlank()) {
                        KizunaChip(text = "disconnect", selected = false) { vm.disconnectAniList() }
                    } else {
                        KizunaChip(text = "connect", selected = true) {
                            tokenDraft = ""
                            clientIdDraft = settings.aniListClientId
                            trackerConnectService = com.kurizu.kizuna.data.TrackerManager.SERVICE_ANILIST
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // MyAnimeList Account Row
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.cardBgDim)
                        .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "MyAnimeList",
                            fontFamily = QuicksandFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.cardText
                        )
                        Text(
                            if (settings.malToken.isNotBlank()) {
                                "connected as @${settings.malUsername.ifBlank { "user" }}"
                            } else {
                                "not connected · MAL v2 API sync"
                            },
                            fontFamily = SilkscreenFamily,
                            fontSize = 7.sp,
                            color = if (settings.malToken.isNotBlank()) LocalAccent.current else palette.cardTextSoft
                        )
                    }
                    if (settings.malToken.isNotBlank()) {
                        KizunaChip(text = "disconnect", selected = false) { vm.disconnectMal() }
                    } else {
                        KizunaChip(text = "connect", selected = true) {
                            tokenDraft = ""
                            clientIdDraft = settings.malClientId
                            trackerConnectService = com.kurizu.kizuna.data.TrackerManager.SERVICE_MAL
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                SettingToggle(
                    title = "automatic tracking",
                    subtitle = "push progress to linked AniList / MAL titles when a chapter finishes",
                    checked = settings.trackingAuto
                ) { vm.updateSettings { it.copy(trackingAuto = !it.trackingAuto) } }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Open any manga or light novel on your shelf -> menu (⋮) -> track (AniList / MAL) to bind it.",
                    fontFamily = QuicksandFamily,
                    fontSize = 11.sp,
                    color = palette.cardTextSoft
                )
            }

            trackerConnectService?.let { svc ->
                val isMal = svc == com.kurizu.kizuna.data.TrackerManager.SERVICE_MAL
                val label = if (isMal) "MyAnimeList" else "AniList"
                val redirectHint = if (isMal) com.kurizu.kizuna.data.TrackerManager.REDIRECT_URI_MAL
                else com.kurizu.kizuna.data.TrackerManager.REDIRECT_URI_ANILIST
                AlertDialog(
                    onDismissRequest = { trackerConnectService = null },
                    containerColor = palette.cardBg,
                    title = {
                        Text(
                            "connect $label",
                            fontFamily = ChangoFamily,
                            fontSize = 20.sp,
                            color = palette.cardText
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Paste an access token directly, or enter your free $label OAuth Client ID (redirect URI: $redirectHint) to sign in via browser.",
                                fontFamily = QuicksandFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = palette.cardTextSoft
                            )
                            PixelTextField(
                                value = clientIdDraft,
                                onValueChange = { clientIdDraft = it },
                                placeholder = "$label Client ID (optional for OAuth)",
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (clientIdDraft.trim().isNotBlank()) {
                                PixelButton(
                                    text = "sign in via browser",
                                    accent = Mist,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val cid = clientIdDraft.trim()
                                    val authUrl = if (isMal) {
                                        vm.updateSettings { it.copy(malClientId = cid) }
                                        val verifier = com.kurizu.kizuna.data.TrackerManager.generatePkceVerifier()
                                        com.kurizu.kizuna.data.TrackerManager.malAuthUrl(cid, verifier)
                                    } else {
                                        vm.updateSettings { it.copy(aniListClientId = cid) }
                                        com.kurizu.kizuna.data.TrackerManager.aniListAuthUrl(cid)
                                    }
                                    trackerConnectService = null
                                    runCatching {
                                        trackerCtx.startActivity(
                                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(authUrl))
                                        )
                                    }
                                }
                            }
                            PixelTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                placeholder = "or paste $label access token...",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = tokenDraft.trim().length >= 10,
                            onClick = {
                                val tok = tokenDraft.trim()
                                val cid = clientIdDraft.trim()
                                trackerConnectService = null
                                if (isMal) vm.connectMalToken(tok, cid) else vm.connectAniListToken(tok, cid)
                            }
                        ) {
                            Text("CONNECT", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = LocalAccent.current)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { trackerConnectService = null }) {
                            Text("CANCEL", fontFamily = SilkscreenFamily, fontSize = 9.sp, color = palette.cardTextSoft)
                        }
                    }
                )
            }
        }

        // ---------------------------------------------------------- extensions
        item {
            WindowCard(
                title = "extensions.sys",
                badge = "${installedExts.size} installed",
                titleIcon = Icons.Default.Extension,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${settings.repositoryUrls.size}",
                        fontFamily = ChangoFamily,
                        fontSize = 30.sp,
                        color = palette.cardText
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "repositories · ${availableExts.size} extensions available · $updateCount update${if (updateCount == 1) "" else "s"}",
                        fontFamily = QuicksandFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = palette.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "manage extensions",
                        icon = Icons.Default.Extension,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenExtensions
                    )
                    PixelButton(
                        text = "refresh",
                        icon = Icons.Default.Refresh,
                        accent = Mist,
                        onClick = { vm.fetchAvailableExtensions() }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Add, remove and browse repositories from Browse → Extensions.",
                    fontFamily = GaeguFamily,
                    fontSize = 15.sp,
                    color = palette.cardTextSoft
                )
            }
        }

        // ------------------------------------------------------------ advanced
        item {
            WindowCard(
                title = "advanced.cfg",
                badge = "danger zone",
                titleIcon = Icons.Default.Storage,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingToggle(
                    title = "incognito mode",
                    subtitle = "read without writing history or progress",
                    checked = settings.incognito
                ) { vm.updateSettings { it.copy(incognito = !it.incognito) } }
                SettingToggle(
                    title = "show NSFW results",
                    subtitle = "MangaDex adult content ratings",
                    checked = settings.showNsfw
                ) { vm.updateSettings { it.copy(showNsfw = !it.showNsfw) } }
                SettingToggle(
                    title = "show NSFW extensions",
                    subtitle = "adult sources in the extension list",
                    checked = settings.showNsfwSources
                ) { vm.updateSettings { it.copy(showNsfwSources = !it.showNsfwSources) } }
                SettingToggle(
                    title = "extension update checks",
                    subtitle = "flag newer extension versions",
                    checked = settings.extensionUpdates
                ) { vm.updateSettings { it.copy(extensionUpdates = !it.extensionUpdates) } }
                Spacer(Modifier.height(14.dp))
                SettingLabel("auto-backup (local rotation)")
                ChipRow(
                    options = listOf(
                        "off" to "off",
                        "daily" to "daily",
                        "weekly" to "weekly"
                    ),
                    selected = settings.autoBackupInterval,
                    onSelect = { value -> vm.updateSettings { it.copy(autoBackupInterval = value) } }
                )
                if (settings.autoBackupInterval != "off") {
                    Spacer(Modifier.height(6.dp))
                    ChipRow(
                        options = listOf("3" to "keep 3", "5" to "keep 5"),
                        selected = settings.autoBackupMaxFiles.toString(),
                        onSelect = { v ->
                            vm.updateSettings { it.copy(autoBackupMaxFiles = v.toIntOrNull() ?: 5) }
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "auto-backup now",
                        icon = Icons.Default.Backup,
                        accent = Mist,
                        modifier = Modifier.weight(1f)
                    ) {
                        vm.runAutoBackupNow { freshList -> autoBackups = freshList }
                    }
                }
                if (autoBackups.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    autoBackups.take(5).forEach { file ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.chipBg)
                                .border(1.5.dp, palette.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    file.name.removePrefix("kizuna-auto-").removeSuffix(".json"),
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 7.sp,
                                    color = palette.cardText
                                )
                                Text(
                                    "${vm.formatBytes(file.length())} · ${relativeTime(file.lastModified())}",
                                    fontFamily = QuicksandFamily,
                                    fontSize = 11.sp,
                                    color = palette.cardTextSoft
                                )
                            }
                            KizunaChip(text = "restore", selected = false) {
                                restoreAutoTarget = file
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SettingLabel("manual backup & restore")
                Text(
                    if (state.lastBackupAt > 0L) "Last backup ${relativeTime(state.lastBackupAt)}"
                    else "No backup yet. A JSON backup includes your shelf, categories, history and settings.",
                    fontFamily = QuicksandFamily,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "backup",
                        icon = Icons.Default.Backup,
                        modifier = Modifier.weight(1f),
                        onClick = onBackup
                    )
                    PixelButton(
                        text = "restore",
                        icon = Icons.Default.Restore,
                        accent = Mist,
                        modifier = Modifier.weight(1f),
                        onClick = { confirmRestore = true }
                    )
                }
                Spacer(Modifier.height(14.dp))
                SettingLabel("storage")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(vm.formatBytes(storage), fontFamily = ChangoFamily, fontSize = 26.sp, color = palette.cardText)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$localCount local import${if (localCount == 1) "" else "s"} · $offlineChapters chapter${if (offlineChapters == 1) "" else "s"} offline",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        lineHeight = 12.sp,
                        color = palette.cardTextSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "clear cache",
                        icon = Icons.Default.Delete,
                        accent = Mist,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.clearCache() }
                    )
                    PixelButton(
                        text = "delete imports",
                        icon = Icons.Default.Delete,
                        accent = PinkHot,
                        modifier = Modifier.weight(1f),
                        onClick = { confirmDeleteImports = true }
                    )
                }
            }
        }

        // --------------------------------------------------------------- about
        item {
            val verLabel = com.kurizu.kizuna.data.AppUpdater.normalizeVersion(com.kurizu.kizuna.BuildConfig.VERSION_NAME)
            WindowCard(
                title = "kizuna.exe",
                badge = "v$verLabel",
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Mist)
                            .border(3.dp, Ink, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        CoverArt(
                            "asset:demo/about/mascot.png",
                            Modifier.fillMaxSize().padding(4.dp),
                            "Kizuna mascot",
                            ContentScale.Fit
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("kizuna", fontFamily = ChangoFamily, fontSize = 28.sp, color = palette.cardText)
                        Text(
                            "Japanese for bond — the thread between people and the stories they love.",
                            fontFamily = QuicksandFamily,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = palette.cardTextSoft
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                PixelProgress(1f, height = 8.dp, accent = LocalAccent.current)
                Spacer(Modifier.height(10.dp))
                Text(
                    "version · v$verLabel (Mihon-style)\nfonts · chango / quicksand / silkscreen / gaegu\nsources · local cbz + epub + pdf + mangadex + extensions\nextensions · tachiyomix 1.6 compatible",
                    fontFamily = SilkscreenFamily,
                    fontSize = 7.sp,
                    lineHeight = 13.sp,
                    color = palette.cardTextSoft
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        text = "clear history",
                        icon = Icons.Default.Delete,
                        onClick = { vm.clearHistory() }
                    )
                }
            }
        }

        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Sticker("♡ thank you for reading", rotate = -2f, accent = Pink)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "kizuna 1.0.0 · built for kurizu",
                        fontFamily = SilkscreenFamily,
                        fontSize = 7.sp,
                        color = Lilac,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    renameCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { renameCategory = null },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("rename category", fontFamily = ChangoFamily, fontSize = 22.sp, color = palette.cardText) },
            text = {
                var value by remember(category.id) { mutableStateOf(category.name) }
                PixelTextField(
                    value = value,
                    onValueChange = { value = it },
                    placeholder = "category name"
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("save") {
                        vm.renameCategory(category.id, value)
                        renameCategory = null
                    }
                    PixelButton("cancel", accent = Mist) { renameCategory = null }
                }
            },
            confirmButton = {}
        )
    }

    deleteCategoryTarget?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleteCategoryTarget = null },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("delete “${cat.name}”?", fontFamily = ChangoFamily, fontSize = 20.sp, color = palette.cardText) },
            text = {
                Text(
                    "Remove this category tab? All your titles stay safe in All, and you can put Manga or Novels back anytime.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteCategory(cat.id)
                        deleteCategoryTarget = null
                    }
                ) {
                    Text("delete", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCategoryTarget = null }) {
                    Text("cancel", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }

    restoreAutoTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { restoreAutoTarget = null },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("restore auto-backup?", fontFamily = ChangoFamily, fontSize = 20.sp, color = palette.cardText) },
            text = {
                Text(
                    "Replace your current library and settings with ${file.name}?",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.restoreAutoBackup(file)
                        restoreAutoTarget = null
                    }
                ) {
                    Text("restore", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreAutoTarget = null }) {
                    Text("cancel", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }

    if (showAccentWheel) {
        ColorWheelDialog(
            title = "accent.wheel",
            initialColor = accentColor(settings.accent),
            onSelect = { hex ->
                vm.updateSettings { it.copy(accent = hex) }
                showAccentWheel = false
            },
            onDismiss = { showAccentWheel = false }
        )
    }

    if (showThemeWheel) {
        ColorWheelDialog(
            title = "theme.wheel",
            initialColor = parseHexColor(settings.customThemeColor) ?: Orchid,
            onSelect = { hex ->
                vm.updateSettings { it.copy(themeMode = "custom", customThemeColor = hex) }
                showThemeWheel = false
            },
            onDismiss = { showThemeWheel = false }
        )
    }

    if (confirmDeleteImports) {
        AlertDialog(
            onDismissRequest = { confirmDeleteImports = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("delete every import?", fontFamily = ChangoFamily, fontSize = 22.sp, color = palette.cardText) },
            text = {
                Text(
                    "This removes all locally imported titles and their copied pages. Online entries stay.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteImports = false
                        vm.deleteAllImports()
                    }
                ) {
                    Text("delete", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteImports = false }) {
                    Text("keep", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            containerColor = palette.cardBg,
            titleContentColor = palette.cardText,
            textContentColor = palette.cardTextSoft,
            title = { Text("restore a backup?", fontFamily = ChangoFamily, fontSize = 22.sp, color = palette.cardText) },
            text = {
                Text(
                    "Restoring replaces your current shelf, categories, history and settings with the backup file. This cannot be undone.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRestore = false
                        onRestore()
                    }
                ) {
                    Text("choose file", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) {
                    Text("cancel", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(
        text,
        fontFamily = SilkscreenFamily,
        fontSize = 8.sp,
        color = LocalKizunaPalette.current.cardTextSoft
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun ChipRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (value, label) ->
            KizunaChip(label, selected = selected == value) { onSelect(value) }
        }
    }
}

@Composable
private fun SettingToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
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
                subtitle,
                fontFamily = QuicksandFamily,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = palette.cardTextSoft
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = LocalAccent.current,
                checkedBorderColor = Ink,
                uncheckedThumbColor = Paper,
                uncheckedTrackColor = Lilac,
                uncheckedBorderColor = Ink
            )
        )
    }
}

@Composable
private fun AccentDot(
    name: String,
    color: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 3.dp else 2.dp, if (selected) Ink else Lilac, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = name, tint = Ink, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalKizunaPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.chipBg)
            .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value,
            fontFamily = ChangoFamily,
            fontSize = 18.sp,
            color = palette.cardText,
            maxLines = 1
        )
        Text(
            label,
            fontFamily = SilkscreenFamily,
            fontSize = 6.sp,
            color = Orchid,
            maxLines = 1
        )
    }
}
