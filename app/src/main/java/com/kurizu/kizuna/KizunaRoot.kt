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
import com.kurizu.kizuna.ui.components.KizunaTaskbar
import com.kurizu.kizuna.ui.components.LoadingOverlay
import com.kurizu.kizuna.ui.components.PixelButton
import com.kurizu.kizuna.ui.screens.BrowseScreen
import com.kurizu.kizuna.ui.screens.DetailScreen
import com.kurizu.kizuna.ui.screens.DownloadsScreen
import com.kurizu.kizuna.ui.screens.HistoryScreen
import com.kurizu.kizuna.ui.screens.LibraryScreen
import com.kurizu.kizuna.ui.screens.MoreScreen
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

private val mainRoutes = setOf("library", "updates", "downloads", "history", "browse", "more")

@Composable
fun KizunaRoot(vm: KizunaViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTaskbar = route in mainRoutes
    val context = LocalContext.current
    val startDestination = remember { state.settings.startScreen.takeIf { it in mainRoutes } ?: "library" }

    var toast by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(showLaunchSplash) {
        if (showLaunchSplash) {
            delay(1500)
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

    fun openManga(id: String) = nav.navigate("detail/$id")

    fun openReader(mangaId: String, chapterId: String) =
        nav.navigate("reader/$mangaId/$chapterId")

    fun openWebView(url: String, title: String = "webview") {
        val encUrl = android.net.Uri.encode(url)
        val encTitle = android.net.Uri.encode(title)
        nav.navigate("webview?url=$encUrl&title=$encTitle")
    }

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
                                onImportFolder = { folderPicker.launch(null) },
                                onDeleteMangas = { ids -> vm.deleteMangas(ids) },
                                onDeleteDownloads = { ids -> vm.deleteDownloadsForMangas(ids) }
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
                                onSearchTag = { tag ->
                                    vm.searchTagAcrossSources(tag)
                                    goTab("browse")
                                },
                                onOpenWebView = ::openWebView,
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
                            WebViewScreen(
                                url = backEntry.arguments?.getString("url").orEmpty(),
                                title = backEntry.arguments?.getString("title").orEmpty(),
                                onBack = { nav.popBackStack() }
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
                                }
                            )
                        }
                    }
                }
                if (showTaskbar) {
                    KizunaTaskbar(
                        currentRoute = route ?: "library",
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
