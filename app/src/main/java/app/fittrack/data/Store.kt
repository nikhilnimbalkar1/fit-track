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
import java.io.FileOutputStream
import java.io.IOException

internal val STORE_JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

/** Why the data can't be kept safely: the phone is full, or the saved file couldn't be read and there was no good copy of it. */
enum class StoreProblem { Full, Damaged }

/** One change to the data, to take back on its own with [Store.undo]. */
class Change internal constructor(val before: AppData, val after: AppData)

/** All data lives in one JSON file in the app's private storage, on the phone only, with the version before it as a spare. */
object Store {
    private val mutex = Mutex()
    private val state = MutableStateFlow<AppData?>(null)
    val data: StateFlow<AppData?> = state
    private val trouble = MutableStateFlow<StoreProblem?>(null)

    /** What keeps the data from being saved or read, until it's solved. */
    val problem: StateFlow<StoreProblem?> = trouble

    /** The last change made with Undo offered; null when it changed nothing. */
    @Volatile var lastChange: Change? = null
        private set

    private fun file(context: Context, end: String = "") = File(context.applicationContext.filesDir, "fittrack.json$end")

    /** The file that couldn't be read, kept to take out by hand. */
    fun damaged(context: Context) = File(context.applicationContext.filesDir, "fittrack-damaged.json")

    /** The data as it was before the last restore, so that can be taken back later too. */
    fun beforeRestore(context: Context) = File(context.applicationContext.filesDir, "fittrack-before-restore.json")

    private fun open(f: File): AppData? =
        if (f.length() == 0L) null else runCatching { upgrade(STORE_JSON.decodeFromString(AppData.serializer(), f.readText())) }.getOrNull()

    private fun read(context: Context): AppData {
        state.value?.let { return it }
        val f = file(context)
        // Cut off between two renames, the newest data is in the temporary file; the spare is one change older.
        val d = open(f) ?: run {
            if (f.length() > 0) runCatching { f.copyTo(damaged(context), overwrite = true) }
            val copy = (if (f.exists()) null else open(file(context, TMP))) ?: open(file(context, SPARE))
            if (copy == null && f.length() > 0) trouble.value = StoreProblem.Damaged
            copy ?: AppData()
        }
        state.value = d
        return d
    }

    /**
     * Saves [d]. The screen shows it at once. If the phone is full it stays in memory, the person is told, and the next
     * change or [retry] saves it.
     */
    private fun write(context: Context, d: AppData): Boolean {
        state.value = d
        val f = file(context)
        val tmp = file(context, TMP)
        return try {
            FileOutputStream(tmp).use {
                it.write(STORE_JSON.encodeToString(AppData.serializer(), d).toByteArray())
                it.fd.sync()
            }
            if (f.exists()) f.renameTo(file(context, SPARE))
            if (!tmp.renameTo(f)) throw IOException("couldn't rename")
            if (trouble.value == StoreProblem.Full) trouble.value = null
            true
        } catch (e: IOException) {
            // Whatever happened, the last good data must be where it's looked for first.
            tmp.delete()
            if (!f.exists()) runCatching { file(context, SPARE).copyTo(f) }
            trouble.value = StoreProblem.Full
            false
        }
    }

    suspend fun load(context: Context): AppData = withContext(Dispatchers.IO) { mutex.withLock { read(context) } }

    /** Changes the data; with [undoable] the change can be taken back with [undo]. */
    suspend fun update(context: Context, undoable: Boolean = false, change: (AppData) -> AppData): AppData {
        val c = change(context, change)
        if (undoable) lastChange = c.takeIf { it.before != it.after }
        return c.after
    }

    /** Changes the data and returns the change, to show with Undo. */
    suspend fun change(context: Context, change: (AppData) -> AppData): Change {
        val result = withContext(Dispatchers.IO) {
            mutex.withLock {
                val cur = read(context)
                val next = change(cur)
                if (next != cur) write(context, next)
                Change(cur, next)
            }
        }
        Widgets.refresh(context)
        return result
    }

    /** Takes back one change, by default the last undoable one. Everything changed since stays. False when there's nothing to take back. */
    suspend fun undo(context: Context, change: Change? = lastChange): Boolean {
        if (change == null || change.before == change.after) return false
        if (change === lastChange) lastChange = null
        update(context) { now -> undone(change, now) }
        return true
    }

    /** Tries again to save what couldn't be saved. */
    suspend fun retry(context: Context): Boolean = withContext(Dispatchers.IO) { mutex.withLock { write(context, read(context)) } }

    /**
     * Deletes everything (logs, workouts, weigh-ins, settings and the undo history) so the guided setup starts again.
     * The Gemini key and model names stay unless [keepKey] is false.
     */
    suspend fun reset(context: Context, keepKey: Boolean = true) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val cur = read(context)
                lastChange = null
                val new = AppData()
                write(context, if (keepKey) new.copy(apiKey = cur.apiKey, model = cur.model, fallbackModel = cur.fallbackModel) else new)
                // Nothing of the old data stays behind.
                listOf(file(context, SPARE), damaged(context), beforeRestore(context)).forEach { it.delete() }
            }
        }
        Widgets.refresh(context)
    }

    /** A backup without the API key, which a half-filled setup can hold too. */
    fun export(d: AppData): String = STORE_JSON.encodeToString(AppData.serializer(), d.copy(apiKey = "", setup = null))

    /**
     * Replaces the data with a backup, and returns the change so it can be taken back. What belongs to this phone stays:
     * the Gemini key, the backup folder and the lock screen photo. The data before it is also kept in a file.
     */
    suspend fun restore(context: Context, b: Backup): Change {
        withContext(Dispatchers.IO) { runCatching { beforeRestore(context).writeText(export(load(context))) } }
        val c = change(context) { cur ->
            b.data.copy(
                apiKey = cur.apiKey, model = cur.model,
                // A backup is someone's data already, also one from before there was a guided setup.
                setupDone = true, setup = null,
                settings = b.data.settings.copy(backupUri = cur.settings.backupUri, lastBackup = cur.settings.lastBackup, backupFailedOn = cur.settings.backupFailedOn, lockPhoto = cur.settings.lockPhoto),
            )
        }
        if (trouble.value == StoreProblem.Damaged) {
            trouble.value = null
            damaged(context).delete()
        }
        return c
    }

    private const val TMP = ".tmp"
    private const val SPARE = ".bak"
}

/** [now] without [c], and with everything that was changed after it. */
internal fun undone(c: Change, now: AppData): AppData {
    if (now == c.after) return c.before
    fun tree(d: AppData) = STORE_JSON.encodeToJsonElement(AppData.serializer(), d)
    return STORE_JSON.decodeFromJsonElement(AppData.serializer(), revert(tree(c.before), tree(c.after), tree(now)))
}
