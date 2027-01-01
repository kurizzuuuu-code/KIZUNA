package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TallImageTilingTest {

    @Test
    fun detectsTallWebtoonStripsForTiling() {
        assertTrue(TallImageTiling.shouldTile(800, 16000, "image/jpeg"))
        assertTrue(TallImageTiling.shouldTile(720, 5000, "image/webp"))
        assertTrue(TallImageTiling.shouldTile(900, 3600, "image/png"))
        assertTrue(TallImageTiling.shouldTile(800, 2400, "image/jpeg"))
    }

    @Test
    fun skipsTilingForNormalPagesSpreadsAndAnimatedGifs() {
        assertFalse(TallImageTiling.shouldTile(1200, 1800, "image/jpeg"))
        assertFalse(TallImageTiling.shouldTile(1600, 2400, "image/png"))
        assertFalse(TallImageTiling.shouldTile(3200, 2200, "image/jpeg"))
        assertFalse(TallImageTiling.shouldTile(800, 12000, "image/gif"))
        assertFalse(TallImageTiling.shouldTile(0, 5000, "image/jpeg"))
    }

    @Test
    fun slicesCoverFullStripWithoutGapsOrOverlaps() {
        val width = 800
        val height = 16000
        val slices = TallImageTiling.computeSlices(width, height)

        assertEquals(8, slices.size)
        assertEquals(0, slices.first().top)
        assertEquals(height, slices.last().bottom)

        for (i in slices.indices) {
            val s = slices[i]
            assertEquals(1, s.sampleSize)
            assertTrue("Tile height must fit GPU texture cap", s.height <= TallImageTiling.MAX_TILE_HEIGHT)
            if (i > 0) {
                assertEquals("Tiles must be contiguous", slices[i - 1].bottom, s.top)
            }
        }
    }

    @Test
    fun onlySubsamplesExtremelyWideStrips() {
        assertEquals(1, TallImageTiling.computeSampleSizeForWidth(800))
        assertEquals(1, TallImageTiling.computeSampleSizeForWidth(1600))
        assertEquals(1, TallImageTiling.computeSampleSizeForWidth(2560))
        assertEquals(2, TallImageTiling.computeSampleSizeForWidth(3600))
        assertEquals(4, TallImageTiling.computeSampleSizeForWidth(7200))
    }

    @Test
    fun slicesPreserveExactAspectRatioForUltraTallStrips() {
        val width = 720
        val height = 18000 // ratio 0.04 (previously truncated at 0.05!)
        val slices = TallImageTiling.computeSlices(width, height)
        val totalRenderedHeightPerUnitWidth = slices.sumOf { (1.0 / it.aspectRatio) }
        val expected = height.toDouble() / width.toDouble()
        assertEquals(expected, totalRenderedHeightPerUnitWidth, 1e-4)
    }
}
