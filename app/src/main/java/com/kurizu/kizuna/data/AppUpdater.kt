package com.kurizu.kizuna.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.kurizu.kizuna.MainActivity
import com.kurizu.kizuna.R
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val version: String,
    val tag: String,
    val releaseNotes: String,
    val apkUrl: String,
    val htmlUrl: String,
    val sizeBytes: Long = 0L
)

object AppUpdater {
    const val GITHUB_OWNER = "kurizzuuuu-code"
    const val GITHUB_REPO = "KIZUNA"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    private const val CHANNEL_ID = "kizuna_app_updates"
    private const val NOTIF_ID = 4102
    const val EXTRA_OPEN_UPDATE = "kizuna_open_app_update"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun checkLatestRelease(currentVersionName: String): AppUpdateInfo? {
        val req = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Kizuna-Android/$currentVersionName")
            .build()
        client.newCall(req).execute().use { res ->
            if (res.code == 404) return null // No releases published yet
            if (!res.isSuccessful) throw IOException("GitHub returned HTTP ${res.code}.")
            val json = JSONObject(res.body?.string().orEmpty())
            if (json.optBoolean("draft", false)) return null
            val tag = json.optString("tag_name").trim()
            val cleanVersion = normalizeVersion(tag)
            if (cleanVersion.isBlank() || !isNewer(cleanVersion, currentVersionName)) return null

            val notes = json.optString("body").trim()
            val htmlUrl = json.optString("html_url").ifBlank {
                "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
            }
            var apkUrl = ""
            var sizeBytes = 0L
            val preferDebug = currentVersionName.contains("debug", ignoreCase = true)
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                var bestScore = -1
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").lowercase()
                    if (!name.endsWith(".apk")) continue
                    val url = asset.optString("browser_download_url")
                    val isDebugApk = name.contains("debug")
                    val score = when {
                        preferDebug && isDebugApk -> 3
                        !preferDebug && !isDebugApk -> 3
                        name.contains("kizuna") -> 1
                        else -> 0
                    }
                    if (score > bestScore) {
                        bestScore = score
                        apkUrl = url
                        sizeBytes = asset.optLong("size", 0L)
                    }
                }
            }
            return AppUpdateInfo(
                version = cleanVersion,
                tag = tag,
                releaseNotes = notes,
                apkUrl = apkUrl,
                htmlUrl = htmlUrl,
                sizeBytes = sizeBytes
            )
        }
    }

    fun downloadApk(
        context: Context,
        url: String,
        onProgress: (Float) -> Unit
    ): File {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Kizuna-Android")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw IOException("Download failed (HTTP ${res.code}).")
            val body = res.body ?: throw IOException("Empty APK response.")
            val total = body.contentLength()
            val dest = File(context.cacheDir, "kizuna-update.apk")
            val tmp = File(context.cacheDir, "kizuna-update.apk.part")
            body.byteStream().use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(32_768)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        readTotal += n
                        if (total > 0L) {
                            onProgress((readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            onProgress(1f)
            return dest
        }
    }

    fun launchInstaller(context: Context, apkFile: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun postMascotUpdateNotification(context: Context, update: AppUpdateInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Kizuna App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Playful alerts from Kizuna when a fresh app update drops ♡"
                enableLights(true)
                lightColor = 0xFFFF6EB4.toInt()
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }

        val mascotBitmap = runCatching {
            context.assets.open("splash_mascot_frame0.png").use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: runCatching {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        }.getOrNull()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            NOTIF_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notesPreview = update.releaseNotes
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(5)
            .joinToString("\n")
            .ifBlank { "• fresh polish, fixes & cozy upgrades!" }

        val bigBody = buildString {
            appendLine("hey night owl~ a shiny new kizuna (v${update.version}) just dropped! ♡")
            appendLine()
            appendLine(notesPreview)
            appendLine()
            append("tap to update in one click — your shelf, novels & downloads stay safe ✨")
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setColor(0xFFFF6EB4.toInt())
            .setContentTitle("psst~ kizuna v${update.version} is here! ♡")
            .setContentText("new goodies are waiting! tap to update without losing your shelf ✨")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .apply { if (mascotBitmap != null) setLargeIcon(mascotBitmap) }
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID, notif) }
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').trim()

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        val r = normalizeVersion(remoteVersion).split('.').mapNotNull { it.toIntOrNull() }
        val c = normalizeVersion(currentVersion).split('.').mapNotNull { it.toIntOrNull() }
        if (r.isEmpty()) return false
        val maxLen = maxOf(r.size, c.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }
}
