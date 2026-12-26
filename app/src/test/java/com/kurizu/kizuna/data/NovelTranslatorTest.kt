package com.kurizu.kizuna.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelTranslatorTest {

    @Test
    fun fixesSubjectVerbAndWebnovelTerms() {
        val blueLine = NovelTranslator.postProcessEnglish("\"... But why is you picking me up?\"")
        assertEquals("\"... But why are you picking me up?\"", blueLine)

        val orangeLine = NovelTranslator.postProcessEnglish(
            "\"Steward said Omega's Felimon is very dangerous. Whether it is Beta or alpha, he did not agree, from yesterday, there is no water.\""
        )
        assertTrue(orangeLine.contains("pheromone"))
        assertTrue(orangeLine.contains("Alpha"))
        assertTrue(orangeLine.contains("hasn't even had a drop of water since yesterday"))

        val bracketLine = NovelTranslator.postProcessEnglish("<I have my own Omega. >")
        assertEquals("<I have my own Omega.>", bracketLine)

        val narrationLine = NovelTranslator.postProcessEnglish("He said, \"This is your fault!\" Then he stepped back.")
        assertEquals("He said, \"This is your fault!\" Then he stepped back.", narrationLine)
    }

    @Test
    fun detectsKoreanAndChineseScripts() {
        assertEquals(
            NovelTranslator.LANG_KOREAN,
            NovelTranslator.detectLanguage(listOf("그의 페로몬은 매우 위험했다."))
        )
        assertEquals(
            NovelTranslator.LANG_CHINESE,
            NovelTranslator.detectLanguage(listOf("他从昨天开始滴水未进，信息素非常危险。"))
        )
    }
}
