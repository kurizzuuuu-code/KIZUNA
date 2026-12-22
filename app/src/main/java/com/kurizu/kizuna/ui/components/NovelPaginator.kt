package com.kurizu.kizuna.ui.components

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kurizu.kizuna.data.Chapter
import com.kurizu.kizuna.ui.screens.parseInlineImage
import com.kurizu.kizuna.ui.theme.SilkscreenFamily

sealed class NovelPageSlice {
    data class ChapterHeader(
        val mangaTitle: String,
        val chapterTitle: String
    ) : NovelPageSlice()

    data class TextSlice(
        val chapterId: String,
        val blockIndex: Int,
        val text: String,
        val fullParagraph: String
    ) : NovelPageSlice()

    data class ImageSlice(
        val chapterId: String,
        val blockIndex: Int,
        val src: String
    ) : NovelPageSlice()

    data object EmptySlice : NovelPageSlice()
}

data class NovelPage(
    val pageIndex: Int,
    val chapter: Chapter,
    val slices: List<NovelPageSlice>,
    val firstBlockIndex: Int,
    val lastBlockIndex: Int
)

/**
 * Paginates a novel chapter into screen-fitted [NovelPage]s using Compose's [TextMeasurer]
 * so lines are never clipped mid-height and long paragraphs split cleanly on exact line breaks.
 */
fun paginateNovelChapter(
    mangaTitle: String,
    chapter: Chapter,
    blocks: List<String>,
    textMeasurer: TextMeasurer,
    density: Density,
    contentWidthPx: Int,
    contentHeightPx: Int,
    fontFamily: FontFamily,
    fontSizeSp: Int,
    lineHeightSp: Int,
    paraGapDp: Int,
    textAlign: TextAlign
): List<NovelPage> {
    if (contentWidthPx <= 40 || contentHeightPx <= 80) {
        return listOf(
            NovelPage(
                pageIndex = 0,
                chapter = chapter,
                slices = listOf(NovelPageSlice.ChapterHeader(mangaTitle, chapter.title)),
                firstBlockIndex = 0,
                lastBlockIndex = 0
            )
        )
    }

    val paraGapPx = with(density) { paraGapDp.dp.roundToPx() }
    val headerExtraPx = with(density) { 22.dp.roundToPx() }
    val widthConstraints = Constraints(maxWidth = contentWidthPx)

    val bodyStyle = TextStyle(
        fontFamily = fontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = lineHeightSp.sp,
        textAlign = textAlign
    )
    val labelStyle = TextStyle(
        fontFamily = SilkscreenFamily,
        fontSize = 8.sp
    )
    val titleStyle = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = (fontSizeSp + 5).sp,
        lineHeight = ((fontSizeSp + 5) * 1.3f).sp
    )

    val pages = mutableListOf<NovelPage>()
    var currentSlices = mutableListOf<NovelPageSlice>()
    var usedHeight = 0
    var pageFirstBlock = -1
    var pageLastBlock = 0

    fun flushPage() {
        if (currentSlices.isEmpty()) return
        val first = if (pageFirstBlock >= 0) pageFirstBlock else 0
        pages += NovelPage(
            pageIndex = pages.size,
            chapter = chapter,
            slices = currentSlices.toList(),
            firstBlockIndex = first,
            lastBlockIndex = pageLastBlock.coerceAtLeast(first)
        )
        currentSlices = mutableListOf()
        usedHeight = 0
        pageFirstBlock = -1
    }

    fun trackBlock(blockIndex: Int) {
        if (pageFirstBlock < 0) pageFirstBlock = blockIndex
        pageLastBlock = blockIndex
    }

    // Chapter header on page 0
    val labelHeight = textMeasurer.measure(
        text = mangaTitle,
        style = labelStyle,
        maxLines = 1,
        constraints = widthConstraints
    ).size.height
    val titleHeight = textMeasurer.measure(
        text = chapter.title,
        style = titleStyle,
        constraints = widthConstraints
    ).size.height
    currentSlices += NovelPageSlice.ChapterHeader(mangaTitle, chapter.title)
    usedHeight = labelHeight + titleHeight + headerExtraPx + paraGapPx

    if (blocks.isEmpty()) {
        currentSlices += NovelPageSlice.EmptySlice
        flushPage()
        return pages
    }

    val imageTargetHeightPx = (contentHeightPx * 0.56f).toInt().coerceAtLeast(180)

    for (bIdx in blocks.indices) {
        val rawBlock = blocks[bIdx]
        val imgSrc = parseInlineImage(rawBlock)
        if (imgSrc != null) {
            val needed = imageTargetHeightPx + paraGapPx
            if (usedHeight + needed > contentHeightPx && currentSlices.isNotEmpty()) {
                flushPage()
            }
            currentSlices += NovelPageSlice.ImageSlice(chapter.id, bIdx, imgSrc)
            trackBlock(bIdx)
            usedHeight += imageTargetHeightPx + paraGapPx
            continue
        }

        val paragraph = rawBlock.trim()
        if (paragraph.isEmpty()) continue

        var remainingText = paragraph
        var safety = 0
        while (remainingText.isNotEmpty() && safety < 60) {
            safety++
            val layout = textMeasurer.measure(
                text = remainingText,
                style = bodyStyle,
                constraints = widthConstraints
            )
            val gapBefore = if (currentSlices.isEmpty()) 0 else paraGapPx
            val available = contentHeightPx - usedHeight - gapBefore

            if (layout.size.height <= available) {
                currentSlices += NovelPageSlice.TextSlice(
                    chapterId = chapter.id,
                    blockIndex = bIdx,
                    text = remainingText,
                    fullParagraph = paragraph
                )
                trackBlock(bIdx)
                usedHeight += gapBefore + layout.size.height
                remainingText = ""
            } else {
                // Find the last line whose bottom fits within available height
                var lastFitLine = -1
                for (line in 0 until layout.lineCount) {
                    if (layout.getLineBottom(line) <= available.toFloat()) {
                        lastFitLine = line
                    } else {
                        break
                    }
                }

                // Avoid ugly 1-line orphan at the bottom of a page if page already has content
                val minLinesToKeep = if (currentSlices.isNotEmpty() && layout.lineCount > 2) 2 else 1
                if (lastFitLine + 1 >= minLinesToKeep) {
                    val splitEnd = layout.getLineEnd(lastFitLine, visibleEnd = false)
                        .coerceIn(1, remainingText.length)
                    val head = remainingText.substring(0, splitEnd).trimEnd()
                    val tail = remainingText.substring(splitEnd).trimStart()
                    if (head.isNotEmpty()) {
                        currentSlices += NovelPageSlice.TextSlice(
                            chapterId = chapter.id,
                            blockIndex = bIdx,
                            text = head,
                            fullParagraph = paragraph
                        )
                        trackBlock(bIdx)
                    }
                    flushPage()
                    remainingText = tail
                } else if (currentSlices.isNotEmpty()) {
                    // Doesn't fit on this page; move entire remainder to fresh page
                    flushPage()
                } else {
                    // Single line taller than viewport (extreme font size): force at least 1 line
                    val splitEnd = layout.getLineEnd(0, visibleEnd = false)
                        .coerceIn(1, remainingText.length)
                    val head = remainingText.substring(0, splitEnd).trimEnd()
                    val tail = remainingText.substring(splitEnd).trimStart()
                    if (head.isNotEmpty()) {
                        currentSlices += NovelPageSlice.TextSlice(
                            chapterId = chapter.id,
                            blockIndex = bIdx,
                            text = head,
                            fullParagraph = paragraph
                        )
                        trackBlock(bIdx)
                    }
                    flushPage()
                    remainingText = tail
                }
            }
        }
    }

    flushPage()
    return pages.ifEmpty {
        listOf(
            NovelPage(
                pageIndex = 0,
                chapter = chapter,
                slices = listOf(
                    NovelPageSlice.ChapterHeader(mangaTitle, chapter.title),
                    NovelPageSlice.EmptySlice
                ),
                firstBlockIndex = 0,
                lastBlockIndex = 0
            )
        )
    }
}

fun findPageForBlock(pages: List<NovelPage>, blockIndex: Int): Int {
    if (pages.isEmpty()) return 0
    val exact = pages.indexOfFirst { blockIndex in it.firstBlockIndex..it.lastBlockIndex }
    if (exact >= 0) return exact
    val nearest = pages.indexOfLast { it.firstBlockIndex <= blockIndex }
    return nearest.coerceIn(0, pages.lastIndex)
}
