package app.fittrack.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.VibrationEffect
import android.os.Vibrator
import app.fittrack.data.SquatCounter
import app.fittrack.data.vertical

/** Feeds the phone's motion sensors to a [SquatCounter]. */
object SquatSensor {
    fun available(context: Context): Boolean {
        val sm = context.getSystemService(SensorManager::class.java) ?: return false
        return sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null && sm.getDefaultSensor(Sensor.TYPE_GRAVITY) != null
    }

    /** Calls [onSquat] with the count after each squat, with a short buzz; returns what stops it. */
    fun listen(context: Context, onSquat: (Int) -> Unit): () -> Unit {
        val sm = context.getSystemService(SensorManager::class.java) ?: return {}
        val motion = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) ?: return {}
        val down = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: return {}
        val counter = SquatCounter()
        val g = FloatArray(3)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = e.values
                if (e.sensor.type == Sensor.TYPE_GRAVITY) {
                    v.copyInto(g, 0, 0, 3)
                } else if (counter.add(e.timestamp / 1_000_000, vertical(v[0], v[1], v[2], g[0], g[1], g[2]))) {
                    buzz(context)
                    onSquat(counter.count)
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, down, SensorManager.SENSOR_DELAY_GAME)
        sm.registerListener(l, motion, SensorManager.SENSOR_DELAY_GAME)
        return { sm.unregisterListener(l) }
    }

    private fun buzz(context: Context) {
        runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }
}
