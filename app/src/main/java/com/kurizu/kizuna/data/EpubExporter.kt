package com.kurizu.kizuna.data

import java.io.File
import java.io.OutputStream
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Packages a Kizuna Novel Writer project (or EPUB/local novel) into a valid EPUB 3 file
 * complete with cover image, stylesheet, navigation TOC, and XHTML chapters.
 */
object EpubExporter {

    fun export(manga: Manga, output: OutputStream) {
        val chapters = manga.readingOrderChapters
        val coverFile = manga.cover.takeIf { it.isNotBlank() && !it.startsWith("http") }
            ?.let { File(it) }
            ?.takeIf { it.isFile && it.length() > 0L }
        val coverExt = coverFile?.extension?.lowercase(Locale.US)?.takeIf { it in setOf("jpg", "jpeg", "png", "webp") }
        val coverMime = when (coverExt) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        ZipOutputStream(output).use { zos ->
            // 1. Uncompressed mimetype must be the very first entry in an EPUB
            val mimeBytes = "application/epub+zip".toByteArray(Charsets.US_ASCII)
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                crc = CRC32().apply { update(mimeBytes) }.value
            }
            zos.putNextEntry(mimeEntry)
            zos.write(mimeBytes)
            zos.closeEntry()

            // 2. META-INF/container.xml
            writeTextEntry(
                zos,
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>
"""
            )

            // 3. OEBPS/style.css
            writeTextEntry(
                zos,
                "OEBPS/style.css",
                """body {
  font-family: Georgia, serif;
  line-height: 1.65;
  margin: 1.2em;
}
h1, h2 {
  font-weight: bold;
  margin-bottom: 0.8em;
}
p {
  margin: 0 0 1em 0;
  text-indent: 0;
}
.cover {
  text-align: center;
  margin: 0;
}
.cover img {
  max-width: 100%;
  max-height: 95vh;
}
.illus {
  text-align: center;
  margin: 1.2em 0;
}
.illus img {
  max-width: 100%;
  height: auto;
}
"""
            )

            // 4. Optional cover image & cover page
            if (coverFile != null && coverExt != null) {
                zos.putNextEntry(ZipEntry("OEBPS/cover.$coverExt"))
                coverFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()

                writeTextEntry(
                    zos,
                    "OEBPS/cover.xhtml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml">
<head>
  <title>Cover</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body class="cover">
  <img src="cover.$coverExt" alt="${esc(manga.title)}"/>
</body>
</html>
"""
                )
            }

            // 5. Chapters XHTML + embedded inline illustrations
            val embeddedImages = LinkedHashMap<String, Triple<String, String, String>>() // absPath -> (id, href, mime)
            var illCounter = 0

            val chapterFiles = chapters.mapIndexed { idx, ch ->
                val filename = "ch_%04d.xhtml".format(Locale.US, idx + 1)
                val rawText = ch.pages.firstOrNull()?.let { File(it) }
                    ?.takeIf { it.isFile }
                    ?.readText(Charsets.UTF_8)
                    .orEmpty()
                    .replace("\r\n", "\n")
                val paragraphs = rawText.split(Regex("\\n\\s*\\n"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .let { byBlank ->
                        if (byBlank.size <= 1 && rawText.contains('\n')) {
                            rawText.split('\n').map { it.trim() }.filter { it.isNotBlank() }
                        } else byBlank
                    }
                val bodyHtml = if (paragraphs.isEmpty()) {
                    "<p></p>"
                } else {
                    paragraphs.joinToString("\n") { p ->
                        if (p.startsWith("[[IMG:") && p.endsWith("]]")) {
                            val imgPath = p.removePrefix("[[IMG:").removeSuffix("]]").trim()
                            val imgFile = File(imgPath)
                            if (imgFile.isFile && imgFile.length() > 0L) {
                                val meta = embeddedImages.getOrPut(imgPath) {
                                    illCounter++
                                    val ext = imgFile.extension.lowercase(Locale.US)
                                        .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") } ?: "jpg"
                                    val mime = when (ext) {
                                        "png" -> "image/png"
                                        "webp" -> "image/webp"
                                        "gif" -> "image/gif"
                                        else -> "image/jpeg"
                                    }
                                    val href = "images/ill_%04d.%s".format(Locale.US, illCounter, ext)
                                    zos.putNextEntry(ZipEntry("OEBPS/$href"))
                                    imgFile.inputStream().use { it.copyTo(zos) }
                                    zos.closeEntry()
                                    Triple("ill$illCounter", href, mime)
                                }
                                """  <div class="illus"><img src="${meta.second}" alt="Illustration"/></div>"""
                            } else {
                                ""
                            }
                        } else {
                            val escaped = esc(p).replace("\n", "<br/>")
                            "  <p>$escaped</p>"
                        }
                    }
                }
                writeTextEntry(
                    zos,
                    "OEBPS/$filename",
                    """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml">
<head>
  <title>${esc(ch.title)}</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body>
  <h1>${esc(ch.title)}</h1>
$bodyHtml
</body>
</html>
"""
                )
                Triple(filename, ch.title, "ch${idx + 1}")
            }

            // 6. OEBPS/nav.xhtml (EPUB 3 TOC)
            val navItems = chapterFiles.joinToString("\n") { (file, title, _) ->
                """      <li><a href="$file">${esc(title)}</a></li>"""
            }
            writeTextEntry(
                zos,
                "OEBPS/nav.xhtml",
                """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
<head>
  <title>Table of Contents</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body>
  <nav epub:type="toc" id="toc">
    <h1>${esc(manga.title)}</h1>
    <ol>
$navItems
    </ol>
  </nav>
</body>
</html>
"""
            )

            // 7. OEBPS/toc.ncx (EPUB 2 compatibility)
            val ncxPoints = chapterFiles.mapIndexed { idx, (file, title, id) ->
                """    <navPoint id="$id" playOrder="${idx + 1}">
      <navLabel><text>${esc(title)}</text></navLabel>
      <content src="$file"/>
    </navPoint>"""
            }.joinToString("\n")
            writeTextEntry(
                zos,
                "OEBPS/toc.ncx",
                """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <head>
    <meta name="dtb:uid" content="kizuna-${esc(manga.id)}"/>
  </head>
  <docTitle><text>${esc(manga.title)}</text></docTitle>
  <navMap>
$ncxPoints
  </navMap>
</ncx>
"""
            )

            // 8. OEBPS/content.opf
            val manifestItems = buildString {
                appendLine("""    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""")
                appendLine("""    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""")
                appendLine("""    <item id="css" href="style.css" media-type="text/css"/>""")
                if (coverFile != null && coverExt != null) {
                    appendLine("""    <item id="cover-image" href="cover.$coverExt" media-type="$coverMime" properties="cover-image"/>""")
                    appendLine("""    <item id="cover-page" href="cover.xhtml" media-type="application/xhtml+xml"/>""")
                }
                embeddedImages.values.forEach { (id, href, mime) ->
                    appendLine("""    <item id="$id" href="$href" media-type="$mime"/>""")
                }
                chapterFiles.forEach { (file, _, id) ->
                    appendLine("""    <item id="$id" href="$file" media-type="application/xhtml+xml"/>""")
                }
            }
            val spineItems = buildString {
                if (coverFile != null && coverExt != null) {
                    appendLine("""    <itemref idref="cover-page"/>""")
                }
                chapterFiles.forEach { (_, _, id) ->
                    appendLine("""    <itemref idref="$id"/>""")
                }
            }
            val subjects = manga.tags.joinToString("\n") { tag ->
                "    <dc:subject>${esc(tag)}</dc:subject>"
            }
            writeTextEntry(
                zos,
                "OEBPS/content.opf",
                """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="bookid">kizuna-${esc(manga.id)}</dc:identifier>
    <dc:title>${esc(manga.title)}</dc:title>
    <dc:creator>${esc(manga.author.ifBlank { "Unknown" })}</dc:creator>
    <dc:language>en</dc:language>
    <dc:description>${esc(manga.description)}</dc:description>
$subjects
  </metadata>
  <manifest>
$manifestItems
  </manifest>
  <spine toc="ncx">
$spineItems
  </spine>
</package>
"""
            )
        }
    }

    private fun writeTextEntry(zos: ZipOutputStream, name: String, text: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(text.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun esc(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
