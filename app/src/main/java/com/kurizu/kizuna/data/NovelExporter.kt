package com.kurizu.kizuna.data

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports a Kizuna Novel Writer project (or local novel) to Markdown (.md),
 * Plain Text (.txt), or Microsoft Word / Google Docs (.docx).
 */
object NovelExporter {

    private fun readChapterText(ch: Chapter): String {
        val raw = ch.pages.firstOrNull()?.let { File(it) }
            ?.takeIf { it.isFile }
            ?.let { runCatching { it.readText(Charsets.UTF_8) }.getOrDefault("") }
            .orEmpty()
        return raw.replace("\r\n", "\n")
    }

    private fun cleanParagraphs(raw: String): List<String> {
        val blocks = raw.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotBlank() }
        return blocks.mapNotNull { block ->
            if (block.startsWith("[[IMG:") && block.endsWith("]]")) null
            else block
        }
    }

    fun exportMarkdown(manga: Manga, output: OutputStream) {
        val sb = StringBuilder()
        sb.append("# ").append(manga.title).append("\n\n")
        if (manga.author.isNotBlank()) {
            sb.append("*By ").append(manga.author).append("*\n\n")
        }
        if (manga.description.isNotBlank()) {
            sb.append("> ").append(manga.description.trim().replace("\n", "\n> ")).append("\n\n")
        }
        if (manga.tags.isNotEmpty()) {
            sb.append("**Tags:** ").append(manga.tags.joinToString(", ")).append("\n\n")
        }
        sb.append("---\n\n")
        manga.readingOrderChapters.forEachIndexed { idx, ch ->
            val heading = ch.title.ifBlank { "Chapter ${ch.number.ifBlank { (idx + 1).toString() }}" }
            sb.append("## ").append(heading).append("\n\n")
            val paras = cleanParagraphs(readChapterText(ch))
            if (paras.isEmpty()) {
                sb.append("*(Empty draft)*\n\n")
            } else {
                paras.forEach { p ->
                    sb.append(p).append("\n\n")
                }
            }
            sb.append("---\n\n")
        }
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    /**
     * Generates a standards-compliant OOXML `.docx` file that opens cleanly in
     * Microsoft Word, Google Docs, LibreOffice Writer, and Apple Pages.
     */
    fun exportDocx(manga: Manga, output: OutputStream) {
        ZipOutputStream(output).use { zos ->
            writeEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""
            )
            writeEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "word/_rels/document.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "word/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:pPr><w:spacing w:after="160" w:line="320" w:lineRule="auto"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:sz w:val="24"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Title">
    <w:name w:val="Title"/>
    <w:pPr><w:jc w:val="center"/><w:spacing w:after="200"/></w:pPr>
    <w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:b/><w:sz w:val="48"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:pPr><w:spacing w:before="360" w:after="200"/><w:keepNext/></w:pPr>
    <w:rPr><w:rFonts w:ascii="Georgia" w:hAnsi="Georgia"/><w:b/><w:sz w:val="32"/></w:rPr>
  </w:style>
</w:styles>"""
            )

            val docXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
                // Title page header
                append("""<w:p><w:pPr><w:pStyle w:val="Title"/></w:pPr><w:r><w:t xml:space="preserve">""")
                append(escXml(manga.title))
                append("""</w:t></w:r></w:p>""")
                if (manga.author.isNotBlank()) {
                    append("""<w:p><w:pPr><w:jc w:val="center"/><w:spacing w:after="320"/></w:pPr><w:r><w:rPr><w:i/></w:rPr><w:t xml:space="preserve">By """)
                    append(escXml(manga.author))
                    append("""</w:t></w:r></w:p>""")
                }
                if (manga.description.isNotBlank()) {
                    manga.description.trim().split("\n").filter { it.isNotBlank() }.forEach { line ->
                        append("""<w:p><w:r><w:rPr><w:i/></w:rPr><w:t xml:space="preserve">""")
                        append(escXml(line.trim()))
                        append("""</w:t></w:r></w:p>""")
                    }
                }

                manga.readingOrderChapters.forEachIndexed { idx, ch ->
                    // Start each chapter on a fresh page
                    append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                    val heading = ch.title.ifBlank { "Chapter ${ch.number.ifBlank { (idx + 1).toString() }}" }
                    append("""<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t xml:space="preserve">""")
                    append(escXml(heading))
                    append("""</w:t></w:r></w:p>""")
                    val paras = cleanParagraphs(readChapterText(ch))
                    paras.forEach { para ->
                        append("""<w:p>""")
                        val lines = para.split("\n")
                        lines.forEachIndexed { lIdx, line ->
                            if (lIdx > 0) append("""<w:r><w:br/></w:r>""")
                            append("""<w:r><w:t xml:space="preserve">""")
                            append(escXml(line))
                            append("""</w:t></w:r>""")
                        }
                        append("""</w:p>""")
                    }
                }
                append("""<w:sectPr><w:pgSz w:w="12240" w:h="15840"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/></w:sectPr>""")
                append("""</w:body></w:document>""")
            }
            writeEntry(zos, "word/document.xml", docXml)
        }
    }

    private fun writeEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun escXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
