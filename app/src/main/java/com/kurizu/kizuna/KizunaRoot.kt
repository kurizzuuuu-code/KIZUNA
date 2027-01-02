package com.kurizu.kizuna

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kurizu.kizuna.ui.components.KizunaBackground
import com.kurizu.kizuna.ui.components.KizunaLoadingMascot
import com.kurizu.kizuna.ui.components.KizunaTaskbar
import com.kurizu.kizuna.ui.components.LoadingOverlay
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.components.PixelProgress
import com.kurizu.kizuna.ui.components.WindowCard
import com.kurizu.kizuna.ui.screens.BrowseScreen
import com.kurizu.kizuna.ui.screens.DetailScreen
import com.kurizu.kizuna.ui.screens.DownloadsScreen
import com.kurizu.kizuna.ui.screens.HistoryScreen
import com.kurizu.kizuna.ui.screens.LibraryScreen
import com.kurizu.kizuna.ui.screens.MoreScreen
import com.kurizu.kizuna.ui.screens.NewNovelDialog
import com.kurizu.kizuna.ui.screens.NovelWriterScreen
import com.kurizu.kizuna.ui.screens.ReaderScreen
import com.kurizu.kizuna.ui.screens.UpdatesScreen
import com.kurizu.kizuna.ui.screens.WebViewScreen
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.PinkHot
import com.kurizu.kizuna.ui.theme.QuicksandFamily
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val mainRoutes = setOf("library", "updates", "history", "browse", "more")

@Composable
fun KizunaRoot(vm: KizunaViewModel, openUpdatesTick: Int = 0) {
    val state by vm.state.collectAsStateWithLifecycle()
    val repoLoaded by vm.repoLoaded.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val updateScan by vm.updateScanState.collectAsStateWithLifecycle()
    val unseenUpdates by vm.unseenUpdatesCount.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val appUpdate by vm.appUpdate.collectAsStateWithLifecycle()
    val appUpdateProgress by vm.appUpdateProgress.collectAsStateWithLifecycle()
    val installedExtensions by vm.installedExtensions.collectAsStateWithLifecycle()
    val extensionSourceNames = remember(installedExtensions) {
        buildMap {
            installedExtensions.forEach { ext ->
                ext.sources.forEach { src ->
                    if (src.name.isNotBlank()) put(src.id, src.name)
                }
            }
        }
    }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var shelfSelectionActive by remember { mutableStateOf(false) }
    val showTaskbar = route in mainRoutes && !(route == "library" && shelfSelectionActive)
    val context = LocalContext.current
    val startDestination = remember { state.settings.startScreen.takeIf { it in mainRoutes } ?: "library" }

    var toast by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showNewNovelDialog by remember { mutableStateOf(false) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    var minSplashElapsed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (showLaunchSplash) {
            delay(1200)
            minSplashElapsed = true
        }
    }
    LaunchedEffect(minSplashElapsed, repoLoaded) {
        if (showLaunchSplash && minSplashElapsed && repoLoaded) {
            showLaunchSplash = false
        }
    }

    LaunchedEffect(Unit) {
        vm.message.collect { toast = it }
    }
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2800)
            toast = null
        }
    }

    BackHandler(enabled = state.settings.confirmExit && route in mainRoutes) {
        showExitDialog = true
    }

    val cbzPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importCbz(it) }
    }
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importEpub(it) }
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importPdf(it) }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { vm.importTree(it) }
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { vm.backupTo(it) }
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.restoreFrom(it) }
    }

    fun goTab(tab: String) {
        nav.navigate(tab) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(openUpdatesTick) {
        if (openUpdatesTick > 0) {
            goTab("updates")
        }
    }
    LaunchedEffect(route) {
        vm.setViewingUpdates(route == "updates")
    }

    fun openManga(id: String) = nav.navigate("detail/$id")

    fun openReader(mangaId: String, chapterId: String) =
        nav.navigate("reader/$mangaId/$chapterId")

    fun openWriter(mangaId: String, chapterId: String) =
        nav.navigate("writer/$mangaId/$chapterId")

    fun openWebView(url: String, title: String = "webview") {
        val encUrl = android.net.Uri.encode(url)
        val encTitle = android.net.Uri.encode(title)
        nav.navigate("webview?url=$encUrl&title=$encTitle")
    }

    CompositionLocalProvider(
        com.kurizu.kizuna.ui.components.LocalExtensionSourceNames provides extensionSourceNames
    ) {
    Box(Modifier.fillMaxSize()) {
        KizunaBackground(animate = !state.settings.reduceMotion) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    NavHost(
                        navController = nav,
                        startDestination = startDestination,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable("library") {
                            LibraryScreen(
                                state = state,
                                refreshing = refreshing,
                                onRefresh = { vm.refreshAllRemote() },
                                onOpenManga = ::openManga,
                                onOpenReader = ::openReader,
                                onBrowse = { goTab("browse") },
                                onImportCbz = {
                                    cbzPicker.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/vnd.comicbook+zip",
                                            "application/x-cbz",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                                onImportEpub = {
                                    epubPicker.launch(
                                        arrayOf(
                                            "application/epub+zip",
                                            "application/octet-stream",
                                            "*/*"
                                        )
                                    )
                                },
                                onImportPdf = {
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                },
                                onImportFolder = { folderPicker.launch(null) },
                                onWriteNovel = { showNewNovelDialog = true },
                                onChangeSort = { sort, asc ->
                                    vm.updateSettings { it.copy(librarySort = sort, librarySortAscending = asc) }
                                },
                                onAddCategory = { name, onCreated -> vm.addCategory(name, onCreated) },
                                onRestoreBuiltInCategory = { kind, onCreated -> vm.restoreBuiltInCategory(kind, onCreated) },
                                onRenameCategory = { id, name -> vm.renameCategory(id, name) },
                                onMoveCategory = { id, delta -> vm.moveCategory(id, delta) },
                                onDeleteCategory = { id -> vm.deleteCategory(id) },
                                onSetCategories = { ids, add, remove -> vm.setMangasCategories(ids, add, remove) },
                                onMarkRead = { ids -> vm.markMangasRead(ids, true) },
                                onMarkUnread = { ids -> vm.markMangasRead(ids, false) },
                                onDownloadMangas = { ids -> vm.downloadMangas(ids) },
                                onDeleteMangas = { ids -> vm.deleteMangas(ids) },
                                onDeleteDownloads = { ids -> vm.deleteDownloadsForMangas(ids) },
                                onSelectionModeChange = { active -> shelfSelectionActive = active }
                            )
                        }
                        composable("updates") {
                            UpdatesScreen(
                                state = state,
                                onOpenManga = ::openManga,
                                onOpenReader = ::openReader,
                                onBrowse = { goTab("browse") },
                                vm = vm
                            )
                        }
                        composable("downloads") {
                            DownloadsScreen(
                                state = state,
                                vm = vm,
                                onBack = { nav.popBackStack() },
                                onOpenManga = ::openManga,
                                onOpenReader = ::openReader,
                                onBrowse = { goTab("browse") }
                            )
                        }
                        composable("history") {
                            HistoryScreen(
                                state = state,
                                onOpenReader = ::openReader,
                                onBrowse = { goTab("library") },
                                vm = vm
                            )
                        }
                        composable("browse") {
                            BrowseScreen(
                                vm = vm,
                                onOpenManga = ::openManga,
                                onOpenReader = ::openReader,
                                onOpenWebView = ::openWebView
                            )
                        }
                        composable("more") {
                            MoreScreen(
                                state = state,
                                storage = storage,
                                onBackup = {
                                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                    backupPicker.launch("kizuna-backup-$stamp.json")
                                },
                                onRestore = {
                                    restorePicker.launch(
                                        arrayOf("application/json", "text/plain", "application/octet-stream")
                                    )
                                },
                                onOpenExtensions = {
                                    vm.setBrowseTab("extensions")
                                    goTab("browse")
                                },
                                onOpenDownloads = { nav.navigate("downloads") },
                                onOpenReader = ::openReader,
                                vm = vm
                            )
                        }
                        composable(
                            "detail/{mangaId}",
                            arguments = listOf(navArgument("mangaId") { type = NavType.StringType })
                        ) { backEntry ->
                            DetailScreen(
                                state = state,
                                mangaId = backEntry.arguments?.getString("mangaId").orEmpty(),
                                onBack = { nav.popBackStack() },
                                onOpenReader = ::openReader,
                                onOpenWriter = ::openWriter,
                                onSearchTag = { tag ->
                                    vm.searchTagAcrossSources(tag)
                                    goTab("browse")
                                },
                                onSearchQuery = { query ->
                                    vm.searchAcrossSources(query, isTagSearch = false)
                                    goTab("browse")
                                },
                                onOpenWebView = ::openWebView,
                                onOpenManga = { targetId ->
                                    if (targetId.isNotBlank() && targetId != backEntry.arguments?.getString("mangaId")) {
                                        nav.navigate("detail/$targetId")
                                    }
                                },
                                vm = vm
                            )
                        }
                        composable(
                            "webview?url={url}&title={title}",
                            arguments = listOf(
                                navArgument("url") { type = NavType.StringType; defaultValue = "" },
                                navArgument("title") { type = NavType.StringType; defaultValue = "webview" }
                            )
                        ) { backEntry ->
                            val targetUrl = backEntry.arguments?.getString("url").orEmpty()
                            val matchedUa = remember(targetUrl) { vm.userAgentForWebView(targetUrl) }
                            WebViewScreen(
                                url = targetUrl,
                                title = backEntry.arguments?.getString("title").orEmpty(),
                                userAgent = matchedUa,
                                onBack = {
                                    vm.clearRemotePreviewCache()
                                    nav.popBackStack()
                                }
                            )
                        }
                        composable(
                            "reader/{mangaId}/{chapterId}",
                            arguments = listOf(
                                navArgument("mangaId") { type = NavType.StringType },
                                navArgument("chapterId") { type = NavType.StringType }
                            )
                        ) { backEntry ->
                            ReaderScreen(
                                mangaId = backEntry.arguments?.getString("mangaId").orEmpty(),
                                chapterId = backEntry.arguments?.getString("chapterId").orEmpty(),
                                state = state,
                                vm = vm,
                                onBack = { nav.popBackStack() },
                                onOpenReader = { mId, cId ->
                                    nav.navigate("reader/$mId/$cId") {
                                        popUpTo("reader/{mangaId}/{chapterId}") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenWriter = ::openWriter
                            )
                        }
                        composable(
                            "writer/{mangaId}/{chapterId}",
                            arguments = listOf(
                                navArgument("mangaId") { type = NavType.StringType },
                                navArgument("chapterId") { type = NavType.StringType }
                            )
                        ) { backEntry ->
                            NovelWriterScreen(
                                mangaId = backEntry.arguments?.getString("mangaId").orEmpty(),
                                initialChapterId = backEntry.arguments?.getString("chapterId").orEmpty(),
                                state = state,
                                vm = vm,
                                onBack = { nav.popBackStack() },
                                onPreviewReader = ::openReader
                            )
                        }
                    }
                }
                if (showTaskbar) {
                    KizunaTaskbar(
                        currentRoute = route ?: "library",
                        updatesBadgeCount = unseenUpdates,
                        updatesScanning = updateScan.scanning,
                        onNavigate = { tab ->
                            if (tab == (route ?: "library")) {
                                // re-tapping the current tab is a no-op
                            } else {
                                goTab(tab)
                            }
                        }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = if (showTaskbar) 92.dp else 28.dp
                )
        ) {
            val palette = LocalKizunaPalette.current
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.cardBg)
                    .border(2.5.dp, palette.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("♡", color = PinkHot, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    toast.orEmpty(),
                    fontFamily = QuicksandFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = palette.cardText
                )
            }
        }

        if (busy != null) {
            LoadingOverlay(message = busy.orEmpty())
        }

        appUpdate?.let { update ->
            val palette = LocalKizunaPalette.current
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { if (appUpdateProgress == null) vm.dismissAppUpdate() },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    WindowCard(
                        title = "update.exe",
                        badge = "v${update.version}",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            KizunaLoadingMascot(size = 86.dp, showBar = false)
                            Spacer(Modifier.height(6.dp))
                            val currentClean = com.kurizu.kizuna.data.AppUpdater.normalizeVersion(BuildConfig.VERSION_NAME)
                            Text(
                                "psst~ kizuna v${update.version} just dropped! ♡",
                                fontFamily = QuicksandFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.cardText
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "current: v$currentClean  →  latest: v${update.version}",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = palette.cardTextSoft
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "your shelf, novels & downloads stay completely safe ✨",
                                fontFamily = SilkscreenFamily,
                                fontSize = 7.sp,
                                color = PinkHot
                            )
                            if (update.releaseNotes.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.chipBg)
                                        .border(1.5.dp, palette.border, RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        update.releaseNotes.take(420),
                                        fontFamily = QuicksandFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = palette.cardTextSoft
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (appUpdateProgress != null) {
                                val pct = ((appUpdateProgress ?: 0f) * 100).toInt()
                                PixelProgress(appUpdateProgress ?: 0f, height = 12.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "downloading kizuna v${update.version}... $pct%",
                                    fontFamily = SilkscreenFamily,
                                    fontSize = 8.sp,
                                    color = palette.cardTextSoft
                                )
                            } else {
                                PixelButton(
                                    text = if (update.apkUrl.isNotBlank()) "update now ♡" else "open release ♡",
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    vm.downloadAndInstallAppUpdate()
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { vm.dismissAppUpdate(skipVersion = true) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            "skip v${update.version}",
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 8.sp,
                                            color = palette.cardTextSoft
                                        )
                                    }
                                    TextButton(
                                        onClick = { vm.dismissAppUpdate(skipVersion = false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            "later",
                                            fontFamily = SilkscreenFamily,
                                            fontSize = 8.sp,
                                            color = PinkHot
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showNewNovelDialog) {
            NewNovelDialog(
                onDismiss = { showNewNovelDialog = false },
                onCreate = { title, author, desc, tags, coverUri ->
                    showNewNovelDialog = false
                    vm.createStudioNovel(
                        title = title,
                        author = author,
                        description = desc,
                        tags = tags,
                        coverUri = coverUri
                    ) { mId, cId ->
                        openWriter(mId, cId)
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = showLaunchSplash,
            enter = androidx.compose.animation.EnterTransition.None,
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val splashReq = remember(context) {
                ImageRequest.Builder(context)
                    .data("file:///android_asset/splash_mascot.gif")
                    .crossfade(false)
                    .build()
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ink),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = splashReq,
                    contentDescription = "Kizuna",
                    placeholder = painterResource(R.drawable.splash_mascot_frame0),
                    error = painterResource(R.drawable.splash_mascot_frame0),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(190.dp)
                )
                Column(
                    Modifier
                        .align(Alignment.Center)
                        .padding(top = 250.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "kizuna",
                            fontFamily = com.kurizu.kizuna.ui.theme.ChangoFamily,
                            fontSize = 36.sp,
                            color = Paper
                        )
                        Text(
                            ".",
                            fontFamily = com.kurizu.kizuna.ui.theme.ChangoFamily,
                            fontSize = 36.sp,
                            color = PinkHot
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "manga, but make it yours",
                        fontFamily = SilkscreenFamily,
                        fontSize = 8.sp,
                        color = com.kurizu.kizuna.ui.theme.Lilac
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        val palette = LocalKizunaPalette.current
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            containerColor = palette.cardBg,
            title = {
                Text(
                    "leave kizuna?",
                    fontFamily = com.kurizu.kizuna.ui.theme.ChangoFamily,
                    fontSize = 22.sp,
                    color = palette.cardText
                )
            },
            text = {
                Text(
                    "Your shelf and reading progress are already saved.",
                    fontFamily = QuicksandFamily,
                    fontSize = 13.sp,
                    color = palette.cardTextSoft
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    (context as? android.app.Activity)?.finish()
                }) {
                    Text("exit", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = PinkHot)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("stay", fontFamily = SilkscreenFamily, fontSize = 10.sp, color = palette.cardTextSoft)
                }
            }
        )
    }
    }
}
