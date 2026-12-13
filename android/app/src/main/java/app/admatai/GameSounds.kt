package app.admatai

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool

/** Preload once, then play short overlapping UI cues on the game stream. */
class GameSounds(context: Context) {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val prefs = context.getSharedPreferences("state", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("gameSounds", true)
        set(value) { prefs.edit().putBoolean("gameSounds", value).apply() }
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val clips = listOf("slide","pop","pick","start","win","back").associateWith { name ->
        runCatching { context.assets.openFd("tablecloth/$name.wav").use { pool.load(it,1) } }.getOrDefault(0)
    }
    fun play(name: String, pitch: Float = 1f) {
        val clip = clips[name] ?: return
        if (enabled && clip != 0 && manager.ringerMode == AudioManager.RINGER_MODE_NORMAL)
            pool.play(clip,.55f,.55f,1,0,pitch)
    }
    fun close() = pool.release()
}
