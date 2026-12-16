package app.fittrack.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.recordSteps
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** The phone's step counter: steps since the last restart, counted by a low-power chip, with no app running. */
object StepCounter {
    private const val WORK = "steps"

    fun available(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    /** Android 10 and later ask before an app may count steps. */
    fun permitted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    const val PERMISSION = Manifest.permission.ACTIVITY_RECOGNITION

    /** One reading of the counter, or null when there's no counter, no permission, or no answer in 10 seconds. */
    suspend fun read(context: Context): Long? {
        if (!permitted(context)) return null
        val sm = context.getSystemService(SensorManager::class.java) ?: return null
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
        return withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { cont ->
                val l = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(e.values[0].toLong())
                    }
                    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
                }
                sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sm.unregisterListener(l) }
            }
        }
    }

    /** Readings as steps are taken, while the app is open; returns what stops them. */
    fun listen(context: Context, onReading: (Long) -> Unit): () -> Unit {
        if (!permitted(context)) return {}
        val sm = context.getSystemService(SensorManager::class.java) ?: return {}
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return {}
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) = onReading(e.values[0].toLong())
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        return { sm.unregisterListener(l) }
    }

    /** Saves a reading for today, if steps are on. */
    suspend fun record(context: Context, reading: Long) {
        Store.update(context) { d -> if (!d.steps.on) d else d.copy(steps = recordSteps(d.steps, reading, Day.today())) }
    }

    /** Takes a reading every 15 minutes or so, so each day's steps close near midnight even when the app is shut. */
    fun schedule(context: Context, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (on) wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<StepWorker>(15, TimeUnit.MINUTES).build())
        else wm.cancelUniqueWork(WORK)
    }
}

class StepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val d = Store.load(applicationContext)
        if (!d.steps.on) return Result.success()
        StepCounter.read(applicationContext)?.let { StepCounter.record(applicationContext, it) }
        return Result.success()
    }
}
