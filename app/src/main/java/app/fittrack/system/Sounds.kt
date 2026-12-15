package app.fittrack.system

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import app.fittrack.R

/**
 * Short in-app sounds: clicks on the big controls, the clock ticking, a countdown and a chime when a set is logged.
 * [on] covers everything; [ticks] is the clock alone. Both follow Settings and the speaker button in the Up next card.
 */
object Sounds {
    @Volatile var on = true
    @Volatile var ticks = true
    private var pool: SoundPool? = null
    private val ids = mutableMapOf<String, Int>()

    fun init(context: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .build()
        val app = context.applicationContext
        ids["tick"] = p.load(app, R.raw.tick, 1)
        ids["click"] = p.load(app, R.raw.click, 1)
        ids["beep"] = p.load(app, R.raw.beep, 1)
        ids["go"] = p.load(app, R.raw.go, 1)
        ids["done"] = p.load(app, R.raw.done, 1)
        pool = p
    }

    private fun play(name: String, volume: Float) {
        if (!on) return
        val id = ids[name] ?: return
        runCatching { pool?.play(id, volume, volume, 1, 0, 1f) }
    }

    fun click() = play("click", 0.5f)
    fun tick() { if (ticks) play("tick", 0.35f) }
    fun beep() = play("beep", 0.8f)
    fun go() = play("go", 0.9f)
    fun done() = play("done", 0.7f)
}
