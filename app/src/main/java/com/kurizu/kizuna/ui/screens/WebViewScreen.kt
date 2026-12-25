package com.kurizu.kizuna.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kurizu.kizuna.ui.components.IconButtonPixel
import com.kurizu.kizuna.ui.components.ScreenHeader
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalAccent
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.PinkHot
import eu.kanade.tachiyomi.ExtensionHost
import eu.kanade.tachiyomi.network.MemoryCookieJar

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    url: String,
    title: String,
    userAgent: String? = null,
    onBack: () -> Unit
) {
    var currentUrl by remember(url) { mutableStateOf(url) }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun syncCookies(targetUrl: String) {
        val jar = ExtensionHost.network.cookieJar as? MemoryCookieJar ?: return
        jar.syncFromWebView(targetUrl)
        if (targetUrl != url && url.isNotBlank()) {
            jar.syncFromWebView(url)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            syncCookies(currentUrl)
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
    ) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader(
                title = title.ifBlank { "webview" },
                subtitle = currentUrl.substringAfter("://").substringBefore("/").ifBlank { "solve check then tap ✓" },
                onBack = {
                    syncCookies(currentUrl)
                    onBack()
                },
                actions = {
                    IconButtonPixel(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Reload page",
                        accent = Mist,
                        onClick = { webViewRef?.reload() }
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButtonPixel(
                        icon = Icons.Default.Check,
                        contentDescription = "Done",
                        accent = LocalAccent.current,
                        onClick = {
                            syncCookies(currentUrl)
                            onBack()
                        }
                    )
                }
            )
        }
        if (loading) {
            LinearProgressIndicator(
                progress = { (progress / 100f).coerceIn(0.05f, 1f) },
                color = PinkHot,
                trackColor = Lilac.copy(alpha = 0.25f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.userAgentString = userAgent?.takeIf { it.isNotBlank() }
                        ?: ExtensionHost.network.defaultUserAgentProvider()
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            return false
                        }

                        override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
                            loading = true
                            if (!startedUrl.isNullOrBlank()) currentUrl = startedUrl
                        }

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            loading = false
                            if (!finishedUrl.isNullOrBlank()) {
                                currentUrl = finishedUrl
                                syncCookies(finishedUrl)
                            }
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                            loading = newProgress < 100
                        }
                    }
                    loadUrl(url)
                    webViewRef = this
                }
            }
        )
    }
}
