package com.kurizu.kizuna.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.kurizu.kizuna.R

/**
 * Lightweight offline loop player for Kizuna's cozy ambience tracks (rain, cafe, lo-fi).
 * Controlled exclusively from Settings and automatically pauses when the app backgrounds.
 */
object AmbientAudioPlayer {
    private var player: MediaPlayer? = null
    private var currentTrack: String? = null
    private var isForeground: Boolean = true
    private var desiredEnabled: Boolean = false
    private var desiredTrack: String = "rain"
    private var desiredVolume: Float = 0.45f

    private fun resIdFor(track: String): Int = when (track) {
        "cafe" -> R.raw.ambient_cafe
        "lofi" -> R.raw.ambient_lofi
        else -> R.raw.ambient_rain
    }

    @Synchronized
    fun sync(context: Context, enabled: Boolean, track: String, volume: Float) {
        desiredEnabled = enabled
        desiredTrack = track
        desiredVolume = volume.coerceIn(0.05f, 1.0f)
        applyState(context.applicationContext)
    }

    @Synchronized
    fun setForeground(context: Context, foreground: Boolean) {
        isForeground = foreground
        applyState(context.applicationContext)
    }

    @Synchronized
    fun release() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        currentTrack = null
    }

    private fun applyState(appContext: Context) {
        if (!desiredEnabled) {
            release()
            return
        }
        if (!isForeground) {
            runCatching {
                if (player?.isPlaying == true) player?.pause()
            }
            return
        }

        if (player == null || currentTrack != desiredTrack) {
            release()
            val resId = resIdFor(desiredTrack)
            val mp = runCatching {
                MediaPlayer.create(appContext, resId)?.apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    isLooping = true
                    setVolume(desiredVolume, desiredVolume)
                    start()
                }
            }.getOrNull()
            player = mp
            currentTrack = if (mp != null) desiredTrack else null
        } else {
            runCatching {
                player?.setVolume(desiredVolume, desiredVolume)
                if (player?.isPlaying == false) player?.start()
            }
        }
    }
}
