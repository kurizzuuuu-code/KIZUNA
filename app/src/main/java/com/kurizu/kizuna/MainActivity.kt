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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kurizu.kizuna.ui.theme.KizunaTheme

class MainActivity : ComponentActivity() {

    private var pendingImport by mutableStateOf<Uri?>(null)
    private var pendingOpenUpdate by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        pendingImport = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data
        pendingOpenUpdate = intent?.getBooleanExtra(com.kurizu.kizuna.data.AppUpdater.EXTRA_OPEN_UPDATE, false) == true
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
                    vm.importCbz(uri)
                }
            }
            LaunchedEffect(pendingOpenUpdate) {
                if (pendingOpenUpdate) {
                    pendingOpenUpdate = false
                    vm.checkForAppUpdate(silent = false)
                }
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) vm.reloadExtensions()
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            KizunaTheme(
                accentName = state.settings.accent,
                themeMode = state.settings.themeMode
            ) {
                KizunaRoot(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) pendingImport = intent.data
        if (intent.getBooleanExtra(com.kurizu.kizuna.data.AppUpdater.EXTRA_OPEN_UPDATE, false)) {
            pendingOpenUpdate = true
        }
    }
}