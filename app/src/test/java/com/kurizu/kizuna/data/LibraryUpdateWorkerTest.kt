package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryUpdateWorkerTest {

    @Test
    fun selectsCaughtUpOngoingMangaAndNovelsWhileSkippingCompletedAndLocal() {
        val caughtUpOngoingManga = Manga(
            id = "m-ongoing",
            title = "One Punch Man",
            source = "ext:12345",
            remoteId = "/manga/opm",
            status = "reading",
            publicationStatus = "ongoing",
            lastReadAt = 2000L,
            chapters = listOf(Chapter(id = "c1", title = "Ch 200", number = "200", read = true))
        )
        val caughtUpOngoingNovel = Manga(
            id = "n-ongoing",
            title = "Shadow Slave",
            source = "novel:novelbin",
            remoteId = "https://novelbin.com/b/shadow-slave",
            status = "reading",
            publicationStatus = "ongoing",
            lastReadAt = 3000L,
            chapters = listOf(Chapter(id = "n1", title = "Ch 1500", number = "1500", read = true))
        )
        val completedManga = Manga(
            id = "m-done",
            title = "Finished Classic",
            source = "mangadex",
            remoteId = "uuid-done",
            status = "reading",
            publicationStatus = "completed",
            chapters = listOf(Chapter(id = "d1", title = "Ch 100", number = "100", read = false))
        )
        val droppedNovel = Manga(
            id = "n-drop",
            title = "Dropped Novel",
            source = "novel:novelbin",
            remoteId = "https://novelbin.com/b/dropped",
            status = "dropped",
            publicationStatus = "ongoing",
            chapters = listOf(Chapter(id = "dr1", title = "Ch 1", number = "1", read = false))
        )
        val localEpub = Manga(
            id = "e-local",
            title = "Local EPUB",
            source = "epub",
            remoteId = null
        )

        val selected = LibraryUpdateWorker.selectUpdateCandidates(
            library = listOf(caughtUpOngoingManga, caughtUpOngoingNovel, completedManga, droppedNovel, localEpub),
            skipCompleted = true
        )

        assertEquals(2, selected.size)
        // Recently read novel comes first, then recently read manga — BOTH caught up (`unreadCount == 0`)!
        assertEquals("n-ongoing", selected[0].id)
        assertEquals("m-ongoing", selected[1].id)
        assertFalse(selected.any { it.id == "m-done" })
        assertFalse(selected.any { it.id == "n-drop" })
        assertFalse(selected.any { it.id == "e-local" })
    }

    @Test
    fun mergeRemoteChaptersPreservesScanlatorAndReadProgress() {
        val existing = listOf(
            Chapter(id = "c1", title = "Chapter 1", number = "1", remoteId = "/ch-1", read = true, lastPage = 12)
        )
        val incoming = listOf(
            Chapter(id = "c1-new", title = "Chapter 1", number = "1", remoteId = "/ch-1", scanlator = "Asura"),
            Chapter(id = "c2", title = "Chapter 2", number = "2", remoteId = "/ch-2", scanlator = "Asura")
        )

        val (merged, addedCount) = mergeRemoteChapters(existing, incoming)
        assertEquals(1, addedCount)
        assertEquals(2, merged.size)
        val ch1 = merged.first { it.number == "1" }
        assertTrue(ch1.read)
        assertEquals(12, ch1.lastPage)
        assertEquals("Asura", ch1.scanlator)
    }

    @Test
    fun mergeRemoteChaptersDoesNotReportFalseNewCountWhenSourceHasDuplicateScanlations() {
        val existing = listOf(
            Chapter(id = "mdx-a", title = "Chapter 120", number = "120", remoteId = "uuid-a", scanlator = "Group A")
        )
        // Sources like MangaDex & Comick often return 2+ scanlations for the exact same chapter number.
        val incoming = listOf(
            Chapter(id = "mdx-a", title = "Chapter 120", number = "120", remoteId = "uuid-a", scanlator = "Group A"),
            Chapter(id = "mdx-b", title = "Chapter 120", number = "120", remoteId = "uuid-b", scanlator = "Group B")
        )

        val (merged, addedCount) = mergeRemoteChapters(existing, incoming)
        assertEquals(0, addedCount)
        assertEquals(1, merged.size)
    }

    @Test
    fun mergeRemoteChaptersDetailedStampsNewChaptersWithMidnightDatesAsNewest() {
        val existing = listOf(
            Chapter(id = "c50", title = "Chapter 50", number = "50", remoteId = "/ch-50", addedAt = 1_700_000_500_000L)
        )
        // Site returns midnight/older timestamp for brand-new chapters 51 & 52
        val incoming = listOf(
            Chapter(id = "c52", title = "Chapter 52", number = "52", remoteId = "/ch-52", addedAt = 1_700_000_000_000L),
            Chapter(id = "c51", title = "Chapter 51", number = "51", remoteId = "/ch-51", addedAt = 1_700_000_000_000L),
            Chapter(id = "c50", title = "Chapter 50", number = "50", remoteId = "/ch-50", addedAt = 1_699_900_000_000L)
        )

        val result = mergeRemoteChaptersDetailed(existing, incoming, now = 1_700_001_000_000L)
        assertEquals(2, result.addedCount)
        assertEquals("Chapter 52", result.newestAddedChapter?.title)
        val ch50 = result.chapters.first { it.number == "50" }
        val ch52 = result.chapters.first { it.number == "52" }
        assertTrue("New chapter addedAt must exceed existing max", ch52.addedAt > ch50.addedAt)
    }

    @Test
    fun mergeRemoteChaptersPreservesOfflinePagesAndReadStateDuringConcurrentScan() {
        val liveExisting = listOf(
            Chapter(
                id = "c1",
                title = "Chapter 1",
                number = "1",
                remoteId = "/ch-1",
                pages = listOf("/offline/p1.jpg", "/offline/p2.jpg"),
                read = true,
                lastPage = 1
            )
        )
        val incoming = listOf(
            Chapter(id = "c1-fresh", title = "Chapter 1", number = "1", remoteId = "/ch-1"),
            Chapter(id = "c2-fresh", title = "Chapter 2", number = "2", remoteId = "/ch-2")
        )

        val result = mergeRemoteChaptersDetailed(liveExisting, incoming)
        assertEquals(1, result.addedCount)
        val ch1 = result.chapters.first { it.number == "1" }
        assertEquals(listOf("/offline/p1.jpg", "/offline/p2.jpg"), ch1.pages)
        assertTrue(ch1.read)
        assertEquals(1, ch1.lastPage)
    }
}
