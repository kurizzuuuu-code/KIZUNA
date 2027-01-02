package com.kurizu.kizuna.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import eu.kanade.tachiyomi.ExtensionHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Full-resolution manga/novel page export helpers:
 * - Saves directly to the user's Gallery (`Pictures/Kizuna/`) using MediaStore (no storage permission on Android 10+).
 * - Shares via FileProvider (`ACTION_SEND` image intent).
 */
object PageExportHelper {

    @OptIn(ExperimentalCoilApi::class)
    private fun resolveBytesAndExt(context: Context, src: String): Pair<ByteArray, String> {
        val clean = src.trim()
        if (clean.isBlank()) throw IOException("No image source to export.")
        val rawBytes: ByteArray = when {
            clean.startsWith("asset:") -> {
                context.assets.open(clean.removePrefix("asset:")).use { it.readBytes() }
            }
            clean.startsWith("http", ignoreCase = true) -> {
                // Fast path: reuse Coil's disk cache snapshot if already downloaded
                val cached = runCatching {
                    Coil.imageLoader(context).diskCache?.openSnapshot(clean)?.use { snap ->
                        snap.data.toFile().readBytes()
                    }
                }.getOrNull()
                if (cached != null && cached.size >= 12) {
                    cached
                } else {
                    val extra = ImageHeaders.headersFor(clean)
                    val reqBuilder = Request.Builder().url(clean)
                    extra.forEach { (k, v) -> reqBuilder.header(k, v) }
                    if (!extra.containsKey("user-agent")) {
                        reqBuilder.header("User-Agent", ExtensionHost.network.defaultUserAgentProvider())
                    }
                    ExtensionHost.network.client.newCall(reqBuilder.build()).execute().use { res ->
                        if (!res.isSuccessful) throw IOException("Download failed (HTTP ${res.code}).")
                        res.body?.bytes() ?: throw IOException("Empty image body.")
                    }
                }
            }
            else -> {
                val file = File(clean)
                if (!file.isFile) throw IOException("Image file no longer exists.")
                file.readBytes()
            }
        }
        if (rawBytes.size < 12) throw IOException("Image data is empty.")
        return rawBytes to detectExtension(rawBytes)
    }

    private fun detectExtension(bytes: ByteArray): String {
        fun at(idx: Int, vararg b: Int): Boolean =
            bytes.size > idx + b.lastIndex && b.indices.all { (bytes[idx + it].toInt() and 0xFF) == b[it] }
        return when {
            at(0, 0x89, 0x50, 0x4E, 0x47) -> "png"
            at(0, 0x52, 0x49, 0x46, 0x46) && at(8, 0x57, 0x45, 0x42, 0x50) -> "webp"
            at(0, 0x47, 0x49, 0x46, 0x38) -> "gif"
            else -> "jpg"
        }
    }

    private fun mimeForExt(ext: String): String = when (ext.lowercase(Locale.US)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        else -> "image/jpeg"
    }

    private fun safeFileName(titleHint: String, ext: String): String {
        val base = titleHint.replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "kizuna_page" }
        return "${base}_${System.currentTimeMillis()}.$ext"
    }

    suspend fun savePageToGallery(
        context: Context,
        src: String,
        titleHint: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val (bytes, ext) = resolveBytesAndExt(context, src)
            val fileName = safeFileName(titleHint, ext)
            val mime = mimeForExt(ext)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kizuna")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("Could not create gallery entry.")
                try {
                    resolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                        ?: throw IOException("Could not write to gallery.")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                "Pictures/Kizuna/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Kizuna"
                ).apply { mkdirs() }
                val dest = File(dir, fileName)
                dest.writeBytes(bytes)
                "Pictures/Kizuna/$fileName"
            }
        }
    }

    suspend fun sharePageImage(
        context: Context,
        src: String,
        titleHint: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val (bytes, ext) = resolveBytesAndExt(context, src)
            val shareDir = File(context.cacheDir, "shared_pages").apply { mkdirs() }
            // Keep share cache tidy
            shareDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
            val file = File(shareDir, safeFileName(titleHint, ext))
            file.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeForExt(ext)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share page").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }
}
