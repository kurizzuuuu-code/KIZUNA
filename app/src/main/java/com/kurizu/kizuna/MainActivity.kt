package com.kurizu.kizuna

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurizu.kizuna.ui.theme.KizunaTheme

class MainActivity : ComponentActivity() {

    private var pendingImport by mutableStateOf<Uri?>(null)
    private var pendingAuthUri by mutableStateOf<Uri?>(null)
    private var pendingOpenUpdate by mutableStateOf(false)
    private var openUpdatesTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            val vm: KizunaViewModel = viewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            val notifPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            LaunchedEffect(pendingImport) {
                pendingImport?.let { uri ->
                    pendingImport = null
                    vm.importFileUri(uri)
                }
            }
            LaunchedEffect(pendingAuthUri) {
                pendingAuthUri?.let { uri ->
                    pendingAuthUri = null
                    vm.handleTrackerAuthUri(uri)
                }
            }
            LaunchedEffect(pendingOpenUpdate) {
                if (pendingOpenUpdate) {
                    pendingOpenUpdate = false
                    vm.checkForAppUpdate(silent = false)
                }
            }
            LaunchedEffect(
                state.settings.ambientEnabled,
                state.settings.ambientTrack,
                state.settings.ambientVolume
            ) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.kurizu.kizuna.data.AmbientAudioPlayer.sync(
                        context = this@MainActivity,
                        enabled = state.settings.ambientEnabled,
                        track = state.settings.ambientTrack,
                        volume = state.settings.ambientVolume
                    )
                }
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> {
                            vm.onAppResumed()
                            com.kurizu.kizuna.data.AmbientAudioPlayer.setForeground(this@MainActivity, true)
                        }
                        Lifecycle.Event.ON_STOP -> {
                            com.kurizu.kizuna.data.AmbientAudioPlayer.setForeground(this@MainActivity, false)
                            com.kurizu.kizuna.data.KizunaRepository.get(this@MainActivity).flushPersistAsync()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    com.kurizu.kizuna.data.AmbientAudioPlayer.release()
                }
            }
            KizunaTheme(
                accentName = state.settings.accent,
                themeMode = state.settings.themeMode,
                customThemeColor = state.settings.customThemeColor,
                customThemeDark = state.settings.customThemeDark
            ) {
                KizunaRoot(vm, openUpdatesTick = openUpdatesTick)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW) {
            val data = intent.data
            if (data != null && data.scheme == "kizuna" && data.host == "auth") {
                pendingAuthUri = data
            } else if (data != null) {
                pendingImport = data
            }
        }
        if (intent.getBooleanExtra(com.kurizu.kizuna.data.AppUpdater.EXTRA_OPEN_UPDATE, false)) {
            pendingOpenUpdate = true
        }
        if (intent.getBooleanExtra(com.kurizu.kizuna.data.LibraryUpdateWorker.EXTRA_OPEN_UPDATES, false)) {
            openUpdatesTick++
        }
    }
}