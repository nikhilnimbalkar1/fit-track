package app.fittrack.data

import android.content.Context
import app.fittrack.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/** All data lives in one JSON file in the app's private storage, on the phone only. */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    private val mutex = Mutex()
    private val state = MutableStateFlow<AppData?>(null)
    val data: StateFlow<AppData?> = state
    private val history = ArrayDeque<AppData>()

    private fun file(context: Context) = File(context.applicationContext.filesDir, "fittrack.json")

    private fun read(context: Context): AppData {
        state.value?.let { return it }
        val f = file(context)
        val d = if (f.exists()) runCatching { json.decodeFromString(AppData.serializer(), f.readText()) }.getOrNull() ?: AppData() else AppData()
        state.value = d
        return d
    }

    private fun write(context: Context, d: AppData) {
        val f = file(context)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), d))
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
        state.value = d
    }

    suspend fun load(context: Context): AppData = withContext(Dispatchers.IO) { mutex.withLock { read(context) } }

    /** Changes the data; with [undoable] the old state can come back with [undo]. */
    suspend fun update(context: Context, undoable: Boolean = false, change: (AppData) -> AppData): AppData {
        val result = withContext(Dispatchers.IO) {
            mutex.withLock {
                val cur = read(context)
                val next = change(cur)
                if (next != cur) {
                    if (undoable) {
                        history.addLast(cur)
                        while (history.size > 20) history.removeFirst()
                    }
                    write(context, next)
                }
                next
            }
        }
        Widgets.refresh(context)
        return result
    }

    suspend fun undo(context: Context): Boolean {
        val done = withContext(Dispatchers.IO) {
            mutex.withLock {
                val prev = history.removeLastOrNull() ?: return@withLock false
                val cur = read(context)
                write(context, prev.copy(apiKey = cur.apiKey, model = cur.model))
                true
            }
        }
        if (done) Widgets.refresh(context)
        return done
    }

    /**
     * Deletes everything (logs, workouts, weigh-ins, settings and the undo history) so the guided setup starts again.
     * The Gemini key and model names stay unless [keepKey] is false.
     */
    suspend fun reset(context: Context, keepKey: Boolean = true) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val cur = read(context)
                history.clear()
                write(context, if (keepKey) AppData(apiKey = cur.apiKey, model = cur.model, fallbackModel = cur.fallbackModel) else AppData())
            }
        }
        Widgets.refresh(context)
    }

    /** A backup without the API key. */
    fun export(d: AppData): String = json.encodeToString(AppData.serializer(), d.copy(apiKey = ""))

    suspend fun import(context: Context, text: String) {
        val d = json.decodeFromString(AppData.serializer(), text)
        update(context) { cur -> d.copy(apiKey = cur.apiKey, model = cur.model) }
    }
}
