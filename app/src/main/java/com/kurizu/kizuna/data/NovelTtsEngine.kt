package com.kurizu.kizuna.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight offline Light Novel Audiobook engine powered by Android's built-in TextToSpeech.
 * Speaks paragraph-by-paragraph with live highlight tracking, speed/pitch controls, and auto-advance.
 */
class NovelTtsEngine(
    context: Context,
    private val onBlockChange: (Int) -> Unit,
    private val onPlayingChange: (Boolean) -> Unit,
    private val onChapterDone: () -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var tts: TextToSpeech? = null
    private var ready = false
    private var released = false

    private var rate = 1.0f
    private var pitch = 1.0f
    private var playing = false
    private var blocks: List<String> = emptyList()
    private var currentIdx = 0
    private var pendingStart: Pair<List<String>, Int>? = null
    private val sessionToken = AtomicInteger(0)

    private fun ensureInitialized() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            mainHandler.post {
                if (released) return@post
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@post
                    val langRes = engine.setLanguage(Locale.getDefault())
                    if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                    engine.setSpeechRate(rate)
                    engine.setPitch(pitch)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            val parts = utteranceId?.split(":") ?: return
                            val tok = parts.getOrNull(0)?.toIntOrNull() ?: return
                            val idx = parts.getOrNull(1)?.toIntOrNull() ?: return
                            mainHandler.post {
                                if (playing && tok == sessionToken.get()) {
                                    speakFrom(idx + 1)
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                playing = false
                                onPlayingChange(false)
                                onError("System TTS could not speak this paragraph.")
                            }
                        }
                    })
                    ready = true
                    pendingStart?.let { (b, start) ->
                        pendingStart = null
                        play(b, start)
                    }
                } else {
                    onError("Android Text-to-Speech is not available on this device.")
                }
            }
        }
    }

    fun setRate(newRate: Float) {
        val clamped = newRate.coerceIn(0.6f, 2.0f)
        if (kotlin.math.abs(rate - clamped) < 0.01f) return
        rate = clamped
        tts?.setSpeechRate(rate)
        if (playing) {
            speakFrom(currentIdx)
        }
    }

    fun setPitch(newPitch: Float) {
        val clamped = newPitch.coerceIn(0.7f, 1.4f)
        if (kotlin.math.abs(pitch - clamped) < 0.01f) return
        pitch = clamped
        tts?.setPitch(pitch)
        if (playing) {
            speakFrom(currentIdx)
        }
    }

    fun play(chapterBlocks: List<String>, startIndex: Int) {
        blocks = chapterBlocks
        val safeStart = startIndex.coerceIn(0, (chapterBlocks.lastIndex).coerceAtLeast(0))
        ensureInitialized()
        if (!ready) {
            pendingStart = chapterBlocks to safeStart
            return
        }
        playing = true
        onPlayingChange(true)
        speakFrom(safeStart)
    }

    fun pause() {
        playing = false
        sessionToken.incrementAndGet()
        runCatching { tts?.stop() }
        onPlayingChange(false)
    }

    fun stop() {
        playing = false
        sessionToken.incrementAndGet()
        runCatching { tts?.stop() }
        onPlayingChange(false)
        onBlockChange(-1)
    }

    fun skipNext() {
        if (blocks.isEmpty()) return
        val next = (currentIdx + 1).coerceAtMost(blocks.lastIndex)
        if (playing) speakFrom(next) else {
            currentIdx = next
            onBlockChange(next)
        }
    }

    fun skipPrev() {
        if (blocks.isEmpty()) return
        val prev = (currentIdx - 1).coerceAtLeast(0)
        if (playing) speakFrom(prev) else {
            currentIdx = prev
            onBlockChange(prev)
        }
    }

    private fun isSpeakable(block: String): Boolean {
        val t = block.trim()
        if (t.isBlank()) return false
        if (t.startsWith("[[IMG:") && t.endsWith("]]")) return false
        return t.any { it.isLetterOrDigit() }
    }

    private fun speakFrom(index: Int) {
        var idx = index
        while (idx < blocks.size && !isSpeakable(blocks[idx])) {
            idx++
        }
        if (idx >= blocks.size) {
            playing = false
            onPlayingChange(false)
            onBlockChange(-1)
            onChapterDone()
            return
        }
        currentIdx = idx
        onBlockChange(idx)
        val token = sessionToken.incrementAndGet()
        val text = blocks[idx].trim().take(3800)
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "$token:$idx")
        }.onFailure {
            playing = false
            onPlayingChange(false)
            onError("System TTS playback failed.")
        }
    }

    fun shutdown() {
        released = true
        playing = false
        sessionToken.incrementAndGet()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }
}
