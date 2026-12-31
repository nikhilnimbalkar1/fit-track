package app.fittrack.system

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.work.Configuration
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * The widgets and the step readings run on WorkManager, which keeps its list of work in a database of its own. On a
 * full phone that can't be opened, and WorkManager then closes the whole app. With this, only that piece of work is
 * left out, and it runs again once there's space.
 */
object BackgroundWork {
    fun configuration(): Configuration =
        Configuration.Builder().setExecutor(Forgiving(pool())).setTaskExecutor(Forgiving(pool())).build()

    /** As many threads as WorkManager gives itself. */
    private fun pool() = Executors.newFixedThreadPool((Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4))

    internal class Forgiving(private val pool: Executor) : Executor {
        override fun execute(work: Runnable) = pool.execute {
            try {
                work.run()
            } catch (e: RuntimeException) {
                if (e !is SQLiteException && e.cause !is SQLiteException) throw e
                Log.w("FitTrack", "Background work left out", e)
            }
        }
    }
}
