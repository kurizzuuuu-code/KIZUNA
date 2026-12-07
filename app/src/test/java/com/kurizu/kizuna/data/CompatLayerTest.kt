package com.kurizu.kizuna.data

import eu.kanade.tachiyomi.network.interceptor.rateLimit
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.FullTypeReference
import uy.kohesive.injekt.api.TypeReference
import java.util.concurrent.TimeUnit

class CompatLayerTest {

    @Test
    fun `full type reference implements type reference`() {
        val ref = object : FullTypeReference<String>() {}
        val asTypeRef: TypeReference = ref
        assertEquals(String::class.java, asTypeRef.type)

        Injekt.register(String::class.java, "ok")
        assertEquals("ok", Injekt.getInstance(asTypeRef.type))
    }

    @Test
    fun `rateLimit builder extension attaches interceptor`() {
        val client = OkHttpClient.Builder()
            .rateLimit(permits = 2)
            .rateLimit(permits = 3, period = 500, unit = TimeUnit.MILLISECONDS)
            .build()

        assertEquals(2, client.interceptors.size)
    }

    @Test
    fun `extracts chapter numbers from titles`() {
        assertEquals("23", extractChapterNumber("Chapter 23"))
        assertEquals("100.5", extractChapterNumber("Chapter 100.5 - Bonus"))
        assertEquals("7", extractChapterNumber("Ep. 7"))
    }
}
