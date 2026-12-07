package com.kurizu.kizuna.data

import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import com.kurizu.kizuna.BuildConfig
import com.kurizu.kizuna.data.ExtensionManager.AvailableExtension
import eu.kanade.tachiyomi.ExtensionHost
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class ExtensionManager(private val app: Application) {

    data class AvailableSource(
        val id: String,
        val name: String,
        val lang: String,
        val baseUrl: String
    )

    data class AvailableExtension(
        val name: String,
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val apkUrl: String,
        val iconUrl: String?,
        val contentWarning: Int,
        val sources: List<AvailableSource>,
        val repoUrl: String
    )

    data class InstalledExtension(
        val name: String,
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val sources: List<Source>,
        val apkPath: String,
        val error: String? = null
    )

    data class RepoStatus(
        val url: String,
        val count: Int = 0,
        val error: String? = null
    )

    private val _installed = MutableStateFlow<List<InstalledExtension>>(emptyList())
    val installed: StateFlow<List<InstalledExtension>> = _installed.asStateFlow()

    private val _available = MutableStateFlow<List<AvailableExtension>>(emptyList())
    val available: StateFlow<List<AvailableExtension>> = _available.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Reuse loaded sources so repeated ON_RESUME reloads don't create new class loaders. */
    private val sourceCache = ConcurrentHashMap<String, List<Source>>()
    private val reloadMutex = Mutex()
    private val fetchMutex = Mutex()

    private val repoClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(2, TimeUnit.MINUTES)
            .retryOnConnectionFailure(true)
            .build()
    }

    suspend fun reloadInstalled() = reloadMutex.withLock {
        withContext(Dispatchers.IO) {
            val pm = app.packageManager
            val packages = runCatching {
                pm.getInstalledPackages(PackageManager.GET_META_DATA)
            }.getOrElse {
                _installed.value = emptyList()
                return@withContext
            }
            val result = mutableListOf<InstalledExtension>()
            for (pkg in packages) {
                val appInfo = pkg.applicationInfo ?: continue
                val meta = appInfo.metaData ?: continue
                val className = meta.getString("tachiyomi.extension.class") ?: continue
                val paths = listOfNotNull(appInfo.sourceDir, appInfo.publicSourceDir) +
                    (appInfo.splitSourceDirs?.toList() ?: emptyList())
                val primaryPath = appInfo.sourceDir ?: paths.firstOrNull() ?: continue
                val versionCode = runCatching { PackageInfoCompat.getLongVersionCode(pkg) }.getOrDefault(0L)
                val cacheKey = "${pkg.packageName}@$versionCode"
                val cached = sourceCache[cacheKey]
                val load = if (cached != null) {
                    Result.success(cached)
                } else {
                    runCatching { loadSources(paths, appInfo.nativeLibraryDir, className, pkg.packageName) }
                        .onSuccess { sourceCache[cacheKey] = it }
                }
                val sources = load.getOrDefault(emptyList())
                val loadError = if (sources.isEmpty()) describe(load.exceptionOrNull()) else null
                if (loadError != null) {
                    Log.w("KizunaExt", "Failed ${pkg.packageName}: $loadError", load.exceptionOrNull())
                } else {
                    Log.i("KizunaExt", "Loaded ${pkg.packageName} (${sources.size} sources)")
                }
                val name = meta.getString("tachiyomix.name")
                    ?: meta.getString("tachiyomi.extension.name")
                    ?: runCatching { appInfo.loadLabel(pm)?.toString() }.getOrNull()
                    ?: pkg.packageName
                result += InstalledExtension(
                    name = name,
                    packageName = pkg.packageName,
                    versionName = pkg.versionName ?: "",
                    versionCode = versionCode,
                    sources = sources,
                    apkPath = primaryPath,
                    error = loadError
                )
            }
            sourceCache.keys.retainAll(result.map { "${it.packageName}@${it.versionCode}" }.toSet())
            _installed.value = result.sortedBy { it.name.lowercase() }
        }
    }

    /**
     * Mirrors Mihon's loader: the manifest value may list several classes separated by `;`,
     * names may be relative to the package (leading `.`), and each class is either a single
     * [Source] (most extensions) or a [SourceFactory] (multi-language extensions).
     */
    private fun loadSources(paths: List<String>, nativeLibDir: String?, className: String, packageName: String): List<Source> {
        val classPath = paths.filter { it.isNotBlank() }.distinct().joinToString(java.io.File.pathSeparator)
        val classLoader = dalvik.system.PathClassLoader(classPath, nativeLibDir, ExtensionHost::class.java.classLoader)
        val sources = className.split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { if (it.startsWith(".")) packageName + it else it }
            .flatMap { name ->
                when (val obj = Class.forName(name, false, classLoader).getDeclaredConstructor().newInstance()) {
                    is Source -> listOf(obj)
                    is SourceFactory -> obj.createSources()
                    else -> throw IllegalStateException(
                        "$name is neither a Source nor a SourceFactory (${obj.javaClass.superclass?.name})."
                    )
                }
            }
        if (sources.isEmpty()) {
            throw IllegalStateException("$className created no sources.")
        }
        return sources
    }

    private fun describe(error: Throwable?): String {
        if (error == null) return "No sources were created by this extension."
        val chain = generateSequence(error) { it.cause }.take(6).toList()
        val root = chain.last()
        val type = root.javaClass.simpleName.ifBlank { root.javaClass.name.substringAfterLast('.') }
        val message = root.message?.take(280)?.takeIf { it.isNotBlank() }
        val where = error.stackTrace.firstOrNull()?.let { " at ${it.className.substringAfterLast('.')}.${it.methodName}(${it.fileName}:${it.lineNumber})" } ?: ""
        return if (message != null) "$type: $message$where" else "$type$where"
    }

    fun allSources(): List<Source> = _installed.value
        .sortedByDescending { it.versionCode }
        .flatMap { it.sources }
        .distinctBy { it.id }

    fun sourceById(id: Long): Source? = allSources().firstOrNull { it.id == id }

    suspend fun fetchAvailable(repoUrls: List<String>): List<RepoStatus> = fetchMutex.withLock {
        _loading.value = true
        val all = mutableListOf<AvailableExtension>()
        val statuses = mutableListOf<RepoStatus>()
        try {
            withContext(Dispatchers.IO) {
                for (repoUrl in repoUrls) {
                    runCatching {
                        val canonical = canonicalRepoUrl(repoUrl)
                        val wasProtobuf = canonical.substringBefore('#').substringBefore('?').endsWith(".pb", ignoreCase = true)
                        val normalized = normalizeRepoUrl(canonical)
                        val request = Request.Builder()
                            .url(normalized)
                            .header("Accept", "application/json, text/plain, */*")
                            .header("User-Agent", "Kizuna/${BuildConfig.VERSION_NAME} (Android)")
                            .build()
                        val text = repoClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                if (wasProtobuf && response.code == 404) {
                                    throw IOException("Protobuf (.pb) repository indexes aren't supported. Use the repository's index.json URL.")
                                }
                                throw IOException("HTTP ${response.code} from repository")
                            }
                            response.body?.string().orEmpty()
                        }
                        if (text.isBlank()) {
                            throw IOException("The repository returned an empty file.")
                        }
                        val parsed = ExtensionIndex.parse(repoUrl, text)
                        if (parsed.isEmpty()) {
                            throw IOException(
                                "Index format not recognized (${text.length} bytes). " +
                                    "Use the repository's index.json, not a webpage."
                            )
                        }
                        all += parsed
                        statuses += RepoStatus(repoUrl, parsed.size, null)
                    }.onFailure { error ->
                        val msg = describe(error)
                        Log.w("KizunaExt", "Repo failed $repoUrl: $msg", error)
                        statuses += RepoStatus(repoUrl, 0, msg)
                    }
                }
            }
        } finally {
            _available.value = all.distinctBy { Triple(it.repoUrl, it.packageName, it.apkUrl) }
            _loading.value = false
        }
        statuses
    }

    suspend fun downloadApk(url: String): File = withContext(Dispatchers.IO) {
        repoClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Extension download failed (HTTP ${response.code}). Try refreshing the repository.")
            }
            val dir = File(app.cacheDir, "extensions").apply { mkdirs() }
            val rawName = url.substringBefore('#').substringBefore('?').substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "extension.apk" }
            val fileName = if (rawName.endsWith(".apk", ignoreCase = true)) rawName else "$rawName.apk"
            val file = File(dir, fileName)
            response.body?.byteStream()?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            if (!file.exists() || file.length() < 1024L) {
                file.delete()
                throw IOException("The repository returned an empty extension file.")
            }
            file
        }
    }

    companion object {
        const val KEIYOUSHI_INDEX_URL = "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json"

        /**
         * Normalizes user-entered repository URLs and migrates deprecated Keiyoushi
         * `index.min.json` / `.pb` URLs to the supported `index.json` endpoint.
         */
        fun canonicalRepoUrl(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return ""
            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val clean = withScheme.substringBefore('#').substringBefore('?')
            val lower = clean.lowercase()
            val isDeprecatedKeiyoushi =
                lower == "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.min.json" ||
                    lower == "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb" ||
                    lower == "https://github.com/keiyoushi/extensions/raw/repo/index.min.json" ||
                    lower == "https://github.com/keiyoushi/extensions/raw/repo/index.pb" ||
                    lower == "https://github.com/keiyoushi/extensions/raw/repo/index.json" ||
                    lower.startsWith("https://keiyoushi.github.io/extensions")
            return if (isDeprecatedKeiyoushi) KEIYOUSHI_INDEX_URL else withScheme
        }

        internal fun normalizeRepoUrl(url: String): String {
            val canonical = canonicalRepoUrl(url)
            if (canonical.isBlank()) return ""
            val basePart = canonical.substringBefore('#').substringBefore('?')
            val suffix = canonical.removePrefix(basePart)
            return when {
                basePart.endsWith(".json", ignoreCase = true) -> canonical
                basePart.endsWith(".pb", ignoreCase = true) -> {
                    val parent = if (basePart.contains('/')) basePart.substringBeforeLast('/') else basePart
                    "$parent/index.json$suffix"
                }
                basePart.endsWith("/") -> "${basePart}index.json$suffix"
                else -> "$basePart/index.json$suffix"
            }
        }
    }
}
