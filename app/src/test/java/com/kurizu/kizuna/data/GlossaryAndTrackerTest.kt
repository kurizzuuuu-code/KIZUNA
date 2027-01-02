package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlossaryAndTrackerTest {

    @Test
    fun glossaryPlaceholdersLockKoreanAndChineseNamesLongestFirst() {
        val sorted = listOf(
            "김독자 컴퍼니" to "Kim Dokja's Company",
            "김독자" to "Kim Dokja",
            "萧炎" to "Xiao Yan"
        )
        val (tokenized, used) = NovelTranslator.applyGlossaryPlaceholders(
            "김독자 컴퍼니의 리더 김독자와 萧炎가 만났다.",
            sorted
        )
        assertTrue(tokenized.contains("KIZGL0Z"))
        assertTrue(tokenized.contains("KIZGL1Z"))
        assertTrue(tokenized.contains("KIZGL2Z"))

        val simulatedTranslated = "The leader of KIZGL0Z, kizgl1z, met KIZGL2Z."
        val restored = NovelTranslator.restoreGlossaryPlaceholders(simulatedTranslated, used)
        assertEquals("The leader of Kim Dokja's Company, Kim Dokja, met Xiao Yan.", restored)
    }

    @Test
    fun trackerStatusMappingsMatchAniListAndMalSpecs() {
        assertEquals("CURRENT", TrackerManager.mapStatusToAniList("reading"))
        assertEquals("COMPLETED", TrackerManager.mapStatusToAniList("completed"))
        assertEquals("PLANNING", TrackerManager.mapStatusToAniList("plan"))
        assertEquals("PAUSED", TrackerManager.mapStatusToAniList("hold"))
        assertEquals("DROPPED", TrackerManager.mapStatusToAniList("dropped"))

        assertEquals("reading", TrackerManager.mapStatusToMal("reading"))
        assertEquals("completed", TrackerManager.mapStatusToMal("completed"))
        assertEquals("plan_to_read", TrackerManager.mapStatusToMal("plan"))
        assertEquals("on_hold", TrackerManager.mapStatusToMal("hold"))
        assertEquals("dropped", TrackerManager.mapStatusToMal("dropped"))
    }

    @Test
    fun oauthUrlsContainExpectedRedirectAndClientId() {
        val alUrl = TrackerManager.aniListAuthUrl("12345")
        assertTrue(alUrl.contains("client_id=12345"))
        assertTrue(alUrl.contains("response_type=token"))

        val verifier = TrackerManager.generatePkceVerifier()
        assertEquals(64, verifier.length)
        val malUrl = TrackerManager.malAuthUrl("abc99", verifier)
        assertTrue(malUrl.contains("client_id=abc99"))
        assertTrue(malUrl.contains("code_challenge=$verifier"))
        assertTrue(malUrl.contains("redirect_uri=kizuna"))
    }
}
