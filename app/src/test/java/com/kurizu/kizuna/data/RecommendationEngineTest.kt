package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    @Test
    fun ranksShelfBySharedGenresAndMedium() {
        val target = Manga(
            id = "m1",
            title = "Solo Dungeon Hunter",
            author = "Chugong",
            source = "mangadex",
            tags = listOf("Action", "Fantasy", "Adventure", "Ongoing")
        )
        val strongMatch = Manga(
            id = "m2",
            title = "Tower of Shadows",
            author = "Other",
            source = "mangadex",
            tags = listOf("Action", "Fantasy", "Adventure")
        )
        val weakMatch = Manga(
            id = "m3",
            title = "Coffee Shop Days",
            author = "Other",
            source = "mangadex",
            tags = listOf("Slice of Life", "Comedy")
        )
        val novelPartial = Manga(
            id = "n1",
            title = "Arcane Chronicle",
            author = "Writer",
            source = "novel:novelbin",
            tags = listOf("Fantasy")
        )

        val recs = RecommendationEngine.recommendFromShelf(
            target = target,
            library = listOf(target, weakMatch, novelPartial, strongMatch)
        )

        assertEquals(2, recs.size)
        assertEquals("m2", recs[0].manga.id)
        assertEquals(3, recs[0].sharedGenres.size)
        assertEquals("n1", recs[1].manga.id)
    }

    @Test
    fun infersGenresForTaglessEpubNovels() {
        val epub1 = Manga(
            id = "e1",
            title = "The Apothecary's Poison Mystery",
            description = "Inside the imperial palace, a clever apothecary investigates a royal poison mystery.",
            source = "epub",
            tags = emptyList()
        )
        val epub2 = Manga(
            id = "e2",
            title = "Court Detective of the Dynasty",
            description = "A detective uncovers a murder and palace secret in the ancient empire.",
            source = "epub",
            tags = emptyList()
        )

        val recs = RecommendationEngine.recommendFromShelf(epub1, listOf(epub1, epub2))
        assertEquals(1, recs.size)
        assertTrue(recs[0].sharedGenres.any { it.equals("Mystery", ignoreCase = true) })
        assertTrue(recs[0].sharedGenres.any { it.equals("Historical", ignoreCase = true) })
    }
}
