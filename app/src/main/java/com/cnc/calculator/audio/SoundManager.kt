package com.cnc.calculator.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.cnc.calculator.R
import com.cnc.calculator.model.KeySoundType
import java.util.Collections

class SoundManager(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var audioManager: AudioManager? = null

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var softClickId: Int = 0

    @Volatile
    private var clearClickId: Int = 0

    @Volatile
    private var equalClickId: Int = 0

    @Volatile
    private var released = false

    private val loadedIds = Collections.synchronizedSet(mutableSetOf<Int>())

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    var volumeLevel: Int = 1

    /**
     * Must be called from Dispatchers.IO so cold start never blocks the main thread.
     */
    @Synchronized
    fun initAsync() {
        if (released || soundPool != null) return
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val pool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            }
        }

        val soft = pool.load(appContext, R.raw.click_soft, 1)
        val clear = pool.load(appContext, R.raw.click_clear, 1)
        val equal = pool.load(appContext, R.raw.click_equal, 1)

        if (released) {
            pool.release()
            return
        }

        audioManager = am
        softClickId = soft
        clearClickId = clear
        equalClickId = equal
        soundPool = pool
    }

    fun play(type: KeySoundType) {
        if (!isEnabled || released) return
        val pool = soundPool ?: return
        val am = audioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return

        val (soundId, volume, rate) = when (type) {
            KeySoundType.DIGIT -> Triple(softClickId, 0.42f, 1.0f)
            KeySoundType.CLEAR -> Triple(clearClickId, 0.46f, 0.96f)
            KeySoundType.EQUAL -> Triple(equalClickId, 0.40f, 1.0f)
        }

        val mult = when (volumeLevel) {
            0 -> 0.50f
            2 -> 1.45f
            else -> 1.0f
        }
        val finalVol = (volume * mult).coerceIn(0.05f, 1.0f)
        if (soundId != 0 && loadedIds.contains(soundId)) {
            pool.play(soundId, finalVol, finalVol, 1, 0, rate)
        }
    }

    @Synchronized
    fun release() {
        released = true
        soundPool?.release()
        soundPool = null
    }
}
