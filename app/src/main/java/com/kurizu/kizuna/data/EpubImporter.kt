package com.kurizu.kizuna.data

import android.content.Context
import android.net.Uri
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.File
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipFile

/**
 * Lightweight EPUB 2/3 importer for Light Novels.
 * Extracts metadata, cover art, and clean reading-order text chapters into app storage.
 */
object EpubImporter {

    fun importEpub(context: Context, uri: Uri, fallbackTitle: String): Manga? {
        val temp = File(context.cacheDir, "kizuna_epub_${System.currentTimeMillis()}.epub")
        var mangaDir: File? = null
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> temp.outputStream().use { dst -> src.copyTo(dst) } }

            val mangaId = UUID.randomUUID().toString()
            val dir = File(context.filesDir, "library/$mangaId/epub").apply { mkdirs() }
            mangaDir = File(context.filesDir, "library/$mangaId")

            ZipFile(temp).use { zip ->
                val entriesByPath = HashMap<String, java.util.zip.ZipEntry>()
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (!e.isDirectory) {
                        entriesByPath[normalizeZipPath(e.name)] = e
                    }
                }

                fun readEntryText(path: String): String? {
                    val entry = entriesByPath[normalizeZipPath(path)] ?: return null
                    return runCatching {
                        zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }.getOrNull()
                }

                // 1. Locate OPF package path from META-INF/container.xml (or fallback scan)
                val opfPath = readEntryText("META-INF/container.xml")
                    ?.let { xml ->
                        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
                        doc.selectFirst("rootfile[full-path]")?.attr("full-path")
                    }
                    ?: entriesByPath.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
                    ?: return null

                val opfDir = opfPath.substringBeforeLast('/', "")
                val opfText = readEntryText(opfPath) ?: return null
                val opfDoc = Jsoup.parse(opfText, "", Parser.xmlParser())

                val title = opfDoc.selectFirst("metadata > title, dc|title, title")
                    ?.text()?.trim()?.takeIf { it.isNotBlank() }
                    ?: fallbackTitle
                val author = opfDoc.select("metadata > creator, dc|creator, creator")
                    .mapNotNull { it.text().trim().takeIf { s -> s.isNotBlank() } }
                    .distinct()
                    .joinToString(", ")
                val rawDesc = opfDoc.selectFirst("metadata > description, dc|description, description")
                    ?.text()?.trim().orEmpty()
                val description = if (rawDesc.contains('<')) Jsoup.parse(rawDesc).text().trim() else rawDesc
                val tags = (listOf("Light Novel") + opfDoc.select("metadata > subject, dc|subject, subject")
                    .mapNotNull { it.text().trim().takeIf { s -> s.isNotBlank() } })
                    .distinct()
                    .take(10)

                // 2. Build manifest id -> (href, mediaType, properties)
                data class ManifestItem(val href: String, val mediaType: String, val properties: String)
                val manifest = LinkedHashMap<String, ManifestItem>()
                opfDoc.select("manifest > item").forEach { item ->
                    val id = item.attr("id")
                    val href = item.attr("href")
                    if (id.isNotBlank() && href.isNotBlank()) {
                        manifest[id] = ManifestItem(
                            href = resolveRelative(opfDir, decodeHref(href)),
                            mediaType = item.attr("media-type"),
                            properties = item.attr("properties")
                        )
                    }
                }

                // 3. Extract cover image if present
                val coverMetaId = opfDoc.selectFirst("metadata > meta[name=cover]")?.attr("content").orEmpty()
                val coverManifest = manifest[coverMetaId]
                    ?: manifest.values.firstOrNull { it.properties.contains("cover-image", ignoreCase = true) }
                    ?: manifest.entries.firstOrNull { (id, item) ->
                        item.mediaType.startsWith("image/") &&
                            (id.contains("cover", ignoreCase = true) || item.href.contains("cover", ignoreCase = true))
                    }?.value
                    ?: manifest.values.firstOrNull { it.mediaType.startsWith("image/") }

                var coverPath = ""
                if (coverManifest != null) {
                    val coverEntry = entriesByPath[normalizeZipPath(coverManifest.href)]
                    if (coverEntry != null) {
                        val ext = coverManifest.href.substringAfterLast('.', "jpg")
                            .lowercase(Locale.US)
                            .takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
                        val coverFile = File(mangaDir, "cover.$ext")
                        runCatching {
                            zip.getInputStream(coverEntry).use { src ->
                                coverFile.outputStream().use { dst -> src.copyTo(dst) }
                            }
                        }.onSuccess {
                            if (coverFile.length() > 0L) coverPath = coverFile.absolutePath
                        }
                    }
                }

                // 4. Parse optional TOC (NCX or EPUB3 nav) for nicer chapter titles
                val tocTitles = HashMap<String, String>()
                val ncxItem = manifest.values.firstOrNull {
                    it.mediaType.contains("dtbncx", ignoreCase = true) || it.href.endsWith(".ncx", ignoreCase = true)
                }
                if (ncxItem != null) {
                    val ncxDir = ncxItem.href.substringBeforeLast('/', "")
                    readEntryText(ncxItem.href)?.let { ncxText ->
                        val ncxDoc = Jsoup.parse(ncxText, "", Parser.xmlParser())
                        ncxDoc.select("navPoint").forEach { np ->
                            val label = np.selectFirst("navLabel > text")?.text()?.trim().orEmpty()
                            val src = np.selectFirst("content")?.attr("src")?.substringBefore('#').orEmpty()
                            if (label.isNotBlank() && src.isNotBlank()) {
                                val resolved = normalizeZipPath(resolveRelative(ncxDir, decodeHref(src)))
                                tocTitles.putIfAbsent(resolved, label)
                            }
                        }
                    }
                }
                val navItem = manifest.values.firstOrNull { it.properties.contains("nav", ignoreCase = true) }
                if (navItem != null) {
                    val navDir = navItem.href.substringBeforeLast('/', "")
                    readEntryText(navItem.href)?.let { navText ->
                        val navDoc = Jsoup.parse(navText)
                        navDoc.select("nav a[href]").forEach { a ->
                            val label = a.text().trim()
                            val src = a.attr("href").substringBefore('#')
                            if (label.isNotBlank() && src.isNotBlank()) {
                                val resolved = normalizeZipPath(resolveRelative(navDir, decodeHref(src)))
                                tocTitles.putIfAbsent(resolved, label)
                            }
                        }
                    }
                }

                // 5. Extract spine HTML chapters in order
                val spineRefs = opfDoc.select("spine > itemref").mapNotNull { it.attr("idref").takeIf { id -> id.isNotBlank() } }
                val spinePaths = if (spineRefs.isNotEmpty()) {
                    spineRefs.mapNotNull { manifest[it]?.href }
                } else {
                    manifest.values
                        .filter { it.mediaType.contains("html", ignoreCase = true) || it.href.endsWith(".xhtml", true) || it.href.endsWith(".html", true) }
                        .map { it.href }
                }

                val now = System.currentTimeMillis()
                val chapters = mutableListOf<Chapter>()
                val imagesDir = File(mangaDir, "images").apply { mkdirs() }
                val extractedImages = HashMap<String, String>()
                var imgCounter = 0
                var chapterIndex = 0

                fun extractZipImage(chapterDir: String, rawSrc: String): String? {
                    val clean = rawSrc.substringBefore('#').substringBefore('?').trim()
                    if (clean.isBlank() || clean.startsWith("data:", true) || clean.startsWith("http", true)) return null
                    val zipPath = normalizeZipPath(resolveRelative(chapterDir, decodeHref(clean)))
                    extractedImages[zipPath]?.let { return it }
                    val entry = entriesByPath[zipPath] ?: return null
                    val ext = zipPath.substringAfterLast('.', "jpg")
                        .lowercase(Locale.US)
                        .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") } ?: "jpg"
                    imgCounter++
                    val dest = File(imagesDir, "img_%04d.%s".format(Locale.US, imgCounter, ext))
                    return runCatching {
                        zip.getInputStream(entry).use { src ->
                            dest.outputStream().use { dst -> src.copyTo(dst) }
                        }
                        if (dest.length() > 0L) {
                            extractedImages[zipPath] = dest.absolutePath
                            dest.absolutePath
                        } else null
                    }.getOrNull()
                }

                spinePaths.forEach { rawPath ->
                    val normPath = normalizeZipPath(rawPath)
                    val chapterDir = normPath.substringBeforeLast('/', "")
                    val html = readEntryText(normPath) ?: return@forEach
                    val doc = Jsoup.parse(html)
                    val paragraphs = extractParagraphs(doc) { rawSrc -> extractZipImage(chapterDir, rawSrc) }
                    if (paragraphs.isEmpty()) return@forEach

                    chapterIndex++
                    val heading = doc.selectFirst("h1, h2, h3")?.text()?.trim()?.takeIf { it.length in 1..120 }
                    val docTitle = doc.title().trim().takeIf { it.length in 1..120 && !it.equals("unknown", true) }
                    val chTitle = tocTitles[normPath] ?: heading ?: docTitle ?: "Chapter $chapterIndex"

                    val outFile = File(dir, "ch_%04d.txt".format(Locale.US, chapterIndex))
                    outFile.writeText(paragraphs.joinToString("\n\n"), Charsets.UTF_8)

                    chapters += Chapter(
                        id = UUID.randomUUID().toString(),
                        title = chTitle,
                        number = chapterIndex.toString(),
                        pages = listOf(outFile.absolutePath),
                        pageCountHint = paragraphs.size,
                        addedAt = now + chapterIndex
                    )
                }

                if (chapters.isEmpty()) {
                    mangaDir?.deleteRecursively()
                    return null
                }

                Manga(
                    id = mangaId,
                    title = title.take(100),
                    author = author.take(100),
                    description = description.take(2000),
                    cover = coverPath,
                    source = "epub",
                    status = "reading",
                    tags = tags,
                    chapters = chapters,
                    addedAt = now,
                    latestAt = now
                )
            }
        } catch (_: Throwable) {
            mangaDir?.deleteRecursively()
            null
        } finally {
            temp.delete()
        }
    }

    private fun extractParagraphs(
        doc: Document,
        resolveImage: (String) -> String?
    ): List<String> {
        doc.select("script, style, nav, head").remove()
        val body = doc.body() ?: return emptyList()
        val result = mutableListOf<String>()
        val emittedImgs = HashSet<String>()

        fun emitText(raw: String) {
            val cleaned = raw
                .replace('\u00A0', ' ')
                .replace(Regex("[ \\t\\r]+"), " ")
                .trim()
            if (cleaned.isNotBlank()) result += cleaned
        }

        fun emitImg(el: Element) {
            val src = el.attr("src").ifBlank {
                el.attr("xlink:href").ifBlank { el.attr("href") }
            }
            val saved = resolveImage(src) ?: return
            if (emittedImgs.add(saved)) {
                result += "[[IMG:$saved]]"
            }
        }

        val blocks = body.select("h1, h2, h3, h4, p, li, blockquote, pre, img, image")
        if (blocks.isNotEmpty()) {
            blocks.forEach { el ->
                val tag = el.tagName().lowercase(Locale.US)
                if (tag == "img" || tag == "image") {
                    emitImg(el)
                    return@forEach
                }
                if (el.parents().any { it.tagName() in setOf("p", "li", "blockquote", "pre") }) return@forEach
                // Emit any inline images inside this block in order
                el.select("img, image").forEach { emitImg(it) }
                val text = elementTextWithBreaks(el)
                text.split('\n').forEach { emitText(it) }
            }
        }
        if (result.isEmpty()) {
            body.select("img, image").forEach { emitImg(it) }
            elementTextWithBreaks(body).split('\n').forEach { emitText(it) }
        }
        return result
    }

    private fun elementTextWithBreaks(el: Element): String {
        val clone = el.clone()
        clone.select("br").after("\\n")
        return clone.text().replace("\\n", "\n")
    }

    private fun decodeHref(href: String): String =
        runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)

    private fun resolveRelative(baseDir: String, rel: String): String {
        val cleanRel = rel.trimStart('/')
        val combined = if (baseDir.isBlank()) cleanRel else "$baseDir/$cleanRel"
        val parts = ArrayDeque<String>()
        combined.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(part)
            }
        }
        return parts.joinToString("/")
    }

    private fun normalizeZipPath(path: String): String =
        path.replace('\\', '/').trimStart('/')
}
