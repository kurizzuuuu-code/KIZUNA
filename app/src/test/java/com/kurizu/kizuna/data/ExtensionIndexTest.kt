package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExtensionIndexTest {

    private val repo = "https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.json"

    @Test
    fun `parses keiyoushi nested resources`() {
        val text = """
            {
              "name": "Keiyoushi",
              "extensionList": {
                "extensions": [
                  {
                    "name": "AchyManga",
                    "packageName": "eu.kanade.tachiyomi.extension.all.achymanga",
                    "resources": {
                      "apkUrl": "https://example.com/tachiyomi-all.achymanga-v1.6.1.apk",
                      "iconUrl": "https://example.com/achymanga.png"
                    },
                    "versionCode": "106001",
                    "versionName": "1.6.1",
                    "contentWarning": "CONTENT_WARNING_MIXED",
                    "sources": [
                      {
                        "id": "9124545289113350724",
                        "name": "AchyManga",
                        "language": "es",
                        "homeUrl": "https://achymanga.online"
                      }
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = ExtensionIndex.parse(repo, text)

        assertEquals(1, parsed.size)
        val ext = parsed.single()
        assertEquals("AchyManga", ext.name)
        assertEquals("eu.kanade.tachiyomi.extension.all.achymanga", ext.packageName)
        assertEquals("https://example.com/tachiyomi-all.achymanga-v1.6.1.apk", ext.apkUrl)
        assertEquals("https://example.com/achymanga.png", ext.iconUrl)
        assertEquals(106001L, ext.versionCode)
        assertEquals(1, ext.contentWarning)
        assertEquals(1, ext.sources.size)
        assertEquals("es", ext.sources.single().lang)
        assertEquals("https://achymanga.online", ext.sources.single().baseUrl)
        assertEquals(repo, ext.repoUrl)
    }

    @Test
    fun `maps content warning labels`() {
        fun warning(value: String): Int {
            val text = """
                {"extensionList":{"extensions":[{
                  "name":"x","packageName":"x.y",
                  "resources":{"apkUrl":"https://example.com/x.apk"},
                  "contentWarning":"$value"
                }]}}
            """.trimIndent()
            return ExtensionIndex.parse(repo, text).single().contentWarning
        }

        assertEquals(0, warning("CONTENT_WARNING_SAFE"))
        assertEquals(1, warning("CONTENT_WARNING_MIXED"))
        assertEquals(2, warning("CONTENT_WARNING_NSFW"))
    }

    @Test
    fun `parses legacy flat array index`() {
        val text = """
            [
              {
                "name": "Legacy",
                "pkg": "eu.kanade.tachiyomi.extension.en.legacy",
                "apk": "legacy-v1.apk",
                "version": "1.0",
                "code": 42,
                "nsfw": 0,
                "sources": [{"id": "1", "name": "Legacy", "lang": "en", "baseUrl": "https://legacy.test"}]
              }
            ]
        """.trimIndent()

        val parsed = ExtensionIndex.parse("https://example.com/repo", text)

        assertEquals(1, parsed.size)
        assertEquals("https://example.com/repo/legacy-v1.apk", parsed.single().apkUrl)
        assertEquals(42L, parsed.single().versionCode)
        assertEquals("https://example.com/repo/icon/eu.kanade.tachiyomi.extension.en.legacy.png", parsed.single().iconUrl)
    }

    @Test
    fun `ignores unusable entries`() {
        val text = """
            {"extensions":[{"name":"No APK","packageName":"x.y"}]}
        """.trimIndent()

        assertEquals(0, ExtensionIndex.parse(repo, text).size)
        assertEquals(0, ExtensionIndex.parse(repo, "not json").size)
    }

    @Test
    fun `strips index json filename when resolving relative min index apks`() {
        val text = """
            [
              {
                "name": "Legacy",
                "pkg": "eu.kanade.tachiyomi.extension.en.legacy",
                "apk": "legacy-v1.apk",
                "version": "1.0",
                "code": 42
              }
            ]
        """.trimIndent()

        val parsed = ExtensionIndex.parse("https://example.com/repo/index.min.json", text)

        assertEquals(1, parsed.size)
        assertEquals("https://example.com/repo/legacy-v1.apk", parsed.single().apkUrl)
    }

    @Test
    fun `handles null and unexpected field types without crashing`() {
        val text = """
            {
              "extensionList": {
                "extensions": [
                  {
                    "name": "SafeNulls",
                    "packageName": "eu.kanade.tachiyomi.extension.en.safenulls",
                    "apkUrl": "https://example.com/safe.apk",
                    "resources": null,
                    "sources": null,
                    "contentWarning": {}
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = ExtensionIndex.parse(repo, text)

        assertEquals(1, parsed.size)
        assertEquals(0, parsed.single().sources.size)
        assertEquals(0, parsed.single().contentWarning)
        assertEquals(0, ExtensionIndex.parse(repo, """{"extensionList":null}""").size)
    }

    @Test
    fun `normalizes and migrates repository urls`() {
        assertEquals(
            ExtensionManager.KEIYOUSHI_INDEX_URL,
            ExtensionManager.canonicalRepoUrl("https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.min.json")
        )
        assertEquals(
            ExtensionManager.KEIYOUSHI_INDEX_URL,
            ExtensionManager.canonicalRepoUrl("https://raw.githubusercontent.com/keiyoushi/extensions/repo/index.pb")
        )
        assertEquals(
            ExtensionManager.KEIYOUSHI_INDEX_URL,
            ExtensionManager.canonicalRepoUrl("https://github.com/keiyoushi/extensions/raw/repo/index.pb")
        )
        assertEquals(
            "https://example.com/repo/index.json",
            ExtensionManager.normalizeRepoUrl("example.com/repo")
        )
        assertEquals(
            "https://example.com/repo/index.json?raw=1",
            ExtensionManager.normalizeRepoUrl("https://example.com/repo/index.pb?raw=1")
        )
    }
}
