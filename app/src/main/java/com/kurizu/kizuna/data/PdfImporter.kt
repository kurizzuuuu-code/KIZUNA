package com.kurizu.kizuna.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Hybrid PDF importer:
 * - Light Novel PDFs (selectable text): extracts clean paragraphs, preserves full-page
 *   illustrations via PdfRenderer as inline [[IMG:...]] blocks, splits into chapters, and
 *   imports as a Light Novel ("epub" reader mode).
 * - Scanned / Manga PDFs (image-only): renders each page crisply via Android's PdfRenderer
 *   into local chapter pages so it opens in the Manga Reader.
 */
object PdfImporter {

    private val CHAPTER_HEADING_REGEX = Regex(
        """^(?:chapter\s+\d+|ch\.?\s*\d+|prologue|epilogue|interlude|afterword|part\s+\d+|act\s+\d+)\b.*$""",
        RegexOption.IGNORE_CASE
    )

    fun importPdf(context: Context, uri: Uri, fallbackTitle: String): Manga? {
        val temp = File(context.cacheDir, "kizuna_pdf_${System.currentTimeMillis()}.pdf")
        var mangaDir: File? = null
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> temp.outputStream().use { dst -> src.copyTo(dst) } }
            if (temp.length() <= 0L) return null

            PDFBoxResourceLoader.init(context.applicationContext)

            val mangaId = UUID.randomUUID().toString()
            val dir = File(context.filesDir, "library/$mangaId").apply { mkdirs() }
            mangaDir = dir

            val pfd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            if (pageCount <= 0) {
                renderer.close()
                pfd.close()
                dir.deleteRecursively()
                return null
            }

            // Render page 0 as book cover
            val coverFile = File(dir, "cover.jpg")
            val coverPath = if (renderPageToJpg(renderer, 0, coverFile, maxWidth = 900)) {
                coverFile.absolutePath
            } else ""

            var title = fallbackTitle
            var author = ""
            val pageTexts = ArrayList<String>(pageCount)
            var nonEmptyTextPages = 0
            var totalChars = 0

            PDDocument.load(temp).use { pdDoc ->
                val info = pdDoc.documentInformation
                info?.title?.trim()?.takeIf { it.length in 2..100 }?.let { title = it }
                info?.author?.trim()?.takeIf { it.length in 2..100 }?.let { author = it }

                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                    lineSeparator = "\n"
                }
                val docPages = pdDoc.numberOfPages.coerceAtMost(pageCount)
                for (p in 1..docPages) {
                    stripper.startPage = p
                    stripper.endPage = p
                    val raw = runCatching { stripper.getText(pdDoc) }.getOrDefault("").trim()
                    pageTexts += raw
                    if (raw.length >= 60) {
                        nonEmptyTextPages++
                        totalChars += raw.length
                    }
                }
            }

            val avgChars = if (nonEmptyTextPages > 0) totalChars / nonEmptyTextPages else 0
            val isTextNovel = nonEmptyTextPages >= (pageCount * 0.25f).coerceAtLeast(1f) && avgChars >= 80
            val now = System.currentTimeMillis()

            val result = if (isTextNovel) {
                buildNovelFromPdf(
                    mangaId = mangaId,
                    dir = dir,
                    title = title,
                    author = author,
                    coverPath = coverPath,
                    renderer = renderer,
                    pageTexts = pageTexts,
                    now = now
                )
            } else {
                buildVisualMangaFromPdf(
                    mangaId = mangaId,
                    dir = dir,
                    title = title,
                    author = author,
                    coverPath = coverPath,
                    renderer = renderer,
                    pageCount = pageCount,
                    now = now
                )
            }

            renderer.close()
            pfd.close()

            if (result == null) {
                dir.deleteRecursively()
            }
            result
        } catch (_: Throwable) {
            mangaDir?.deleteRecursively()
            null
        } finally {
            temp.delete()
        }
    }

    private fun buildNovelFromPdf(
        mangaId: String,
        dir: File,
        title: String,
        author: String,
        coverPath: String,
        renderer: PdfRenderer,
        pageTexts: List<String>,
        now: Long
    ): Manga? {
        val textDir = File(dir, "epub").apply { mkdirs() }
        val imagesDir = File(dir, "images").apply { mkdirs() }
        var imgIdx = 0

        data class ChapterDraft(var title: String, val blocks: MutableList<String>)
        val drafts = mutableListOf<ChapterDraft>()
        var current = ChapterDraft("Chapter 1", mutableListOf())
        var pagesInCurrent = 0

        for (pageIdx in pageTexts.indices) {
            val raw = pageTexts[pageIdx]
            // Skip page 0 cover if it's purely the cover image (already shown as cover)
            if (pageIdx == 0 && raw.length < 40) continue

            if (raw.length < 40) {
                // Full-page illustration inside the Light Novel PDF!
                imgIdx++
                val imgFile = File(imagesDir, "img_%04d.jpg".format(Locale.US, imgIdx))
                if (renderPageToJpg(renderer, pageIdx, imgFile, maxWidth = 1280)) {
                    current.blocks += "[[IMG:${imgFile.absolutePath}]]"
                    pagesInCurrent++
                }
                continue
            }

            val lines = raw.replace("\r\n", "\n").split('\n').map { it.trim() }
            val firstNonBlank = lines.firstOrNull { it.isNotBlank() }.orEmpty()
            val looksLikeHeading = firstNonBlank.length in 3..80 && CHAPTER_HEADING_REGEX.matches(firstNonBlank)

            if (looksLikeHeading && current.blocks.size >= 3) {
                drafts += current
                current = ChapterDraft(firstNonBlank, mutableListOf())
                pagesInCurrent = 0
            } else if (pagesInCurrent >= 18 && current.blocks.size >= 10) {
                // Fallback section split for PDFs with no chapter headings so chapters stay snappy
                drafts += current
                current = ChapterDraft("Part ${drafts.size + 1}", mutableListOf())
                pagesInCurrent = 0
            }

            // Reconstruct clean paragraphs from PDF hard-wrapped lines
            val paraBuf = StringBuilder()
            fun flushPara() {
                val p = paraBuf.toString().replace(Regex("\\s+"), " ").trim()
                if (p.isNotBlank()) current.blocks += p
                paraBuf.clear()
            }
            lines.forEachIndexed { idx, line ->
                if (idx == 0 && looksLikeHeading && current.title == line) return@forEachIndexed
                if (line.isBlank()) {
                    flushPara()
                } else {
                    if (paraBuf.isNotEmpty()) {
                        val prev = paraBuf.last()
                        val endsSentence = prev == '.' || prev == '!' || prev == '?' || prev == '”' || prev == '"'
                        if (endsSentence && line.length < 48 && idx < lines.lastIndex) {
                            flushPara()
                        } else if (prev == '-') {
                            paraBuf.deleteCharAt(paraBuf.length - 1)
                        } else {
                            paraBuf.append(' ')
                        }
                    }
                    paraBuf.append(line)
                }
            }
            flushPara()
            pagesInCurrent++
        }
        if (current.blocks.isNotEmpty()) drafts += current

        val chapters = drafts.mapIndexedNotNull { idx, draft ->
            if (draft.blocks.isEmpty()) return@mapIndexedNotNull null
            val chNum = idx + 1
            val outFile = File(textDir, "ch_%04d.txt".format(Locale.US, chNum))
            outFile.writeText(draft.blocks.joinToString("\n\n"), Charsets.UTF_8)
            Chapter(
                id = UUID.randomUUID().toString(),
                title = draft.title,
                number = chNum.toString(),
                pages = listOf(outFile.absolutePath),
                pageCountHint = draft.blocks.size,
                addedAt = now + chNum
            )
        }
        if (chapters.isEmpty()) return null

        return Manga(
            id = mangaId,
            title = title.take(100),
            author = author.take(100),
            cover = coverPath,
            source = "epub",
            status = "reading",
            tags = listOf("Light Novel", "PDF"),
            chapters = chapters,
            addedAt = now,
            latestAt = now
        )
    }

    private fun buildVisualMangaFromPdf(
        mangaId: String,
        dir: File,
        title: String,
        author: String,
        coverPath: String,
        renderer: PdfRenderer,
        pageCount: Int,
        now: Long
    ): Manga? {
        val pagesDir = File(dir, "ch_0001").apply { mkdirs() }
        val savedPages = mutableListOf<String>()
        val limit = pageCount.coerceAtMost(400)
        for (i in 0 until limit) {
            val out = File(pagesDir, "page_%04d.jpg".format(Locale.US, i + 1))
            if (renderPageToJpg(renderer, i, out, maxWidth = 1400)) {
                savedPages += out.absolutePath
            }
        }
        if (savedPages.isEmpty()) return null

        val chapter = Chapter(
            id = UUID.randomUUID().toString(),
            title = title.take(80),
            number = "1",
            pages = savedPages,
            pageCountHint = savedPages.size,
            addedAt = now
        )
        return Manga(
            id = mangaId,
            title = title.take(100),
            author = author.take(100),
            cover = coverPath.ifBlank { savedPages.first() },
            source = "local",
            status = "reading",
            tags = listOf("PDF"),
            chapters = listOf(chapter),
            addedAt = now,
            latestAt = now
        )
    }

    private fun renderPageToJpg(
        renderer: PdfRenderer,
        index: Int,
        dest: File,
        maxWidth: Int
    ): Boolean = runCatching {
        renderer.openPage(index).use { page ->
            val scale = (maxWidth.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
            val w = (page.width * scale).toInt().coerceAtLeast(1)
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                dest.outputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                dest.length() > 0L
            } finally {
                bmp.recycle()
            }
        }
    }.getOrDefault(false)
}
