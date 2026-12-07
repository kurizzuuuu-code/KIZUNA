package eu.kanade.tachiyomi

import com.kurizu.kizuna.BuildConfig

/**
 * Host app information exposed to extensions.
 *
 * Several extensions (MangaDex among them) put this in their User-Agent, so the class and
 * `getVersionName()` accessor must exist with the same shape as Mihon's.
 */
object AppInfo {
    const val NAME = "Kizuna"

    val versionName: String = BuildConfig.VERSION_NAME
    val versionCode: Long = BuildConfig.VERSION_CODE.toLong()
    val buildTime: Long = 0L
    val isPreview: Boolean = false
}
