package app.fittrack.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import app.fittrack.data.Day
import app.fittrack.data.Settings
import app.fittrack.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes a dated backup (without the API key) into a folder the person picked, once a day, keeping the last 14. */
object AutoBackup {
    const val KEEP = 14

    /** Its own files, and nothing else in the folder: a backup the person exported there is never deleted. */
    private val DAILY = Regex("fittrack-daily-\\d{4}-\\d{2}-\\d{2}( ?\\(\\d+\\))?\\.json")

    fun fileName(day: String) = "fittrack-daily-$day.json"

    fun isDaily(name: String?) = name != null && DAILY.matches(name)

    /** Whether the daily backup is on but can't write to its folder. */
    fun stopped(s: Settings): Boolean = s.backupUri != null && s.backupFailedOn != null

    /** The file name written, or null when there's no folder, it already ran today, or it failed, which is then remembered. */
    suspend fun run(context: Context, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val d = Store.load(context)
        val uri = d.settings.backupUri ?: return@withContext null
        val today = Day.today()
        if (!force && d.settings.lastBackup == today) return@withContext null
        val name = runCatching { write(context, uri, fileName(today), Store.export(d)) }.getOrNull()
        Store.update(context) {
            val s = it.settings
            it.copy(settings = if (name != null) s.copy(lastBackup = today, backupFailedOn = null) else s.copy(backupFailedOn = s.backupFailedOn ?: today))
        }
        name
    }

    private fun write(context: Context, uri: String, name: String, text: String): String {
        val dir = DocumentFile.fromTreeUri(context, Uri.parse(uri)) ?: error("no folder")
        if (!dir.canWrite()) error("can't write")
        val old = dir.findFile(name)
        val f = old ?: dir.createFile("application/json", name) ?: error("can't create")
        fun save(mode: String) = context.contentResolver.openOutputStream(f.uri, mode)?.use { it.write(text.toByteArray()) } ?: error("can't open")
        // Today's file is written over, cut to its new length; a few apps only know plain writing.
        runCatching { save("wt") }.getOrElse { save("w") }
        dir.listFiles().filter { isDaily(it.name) }.sortedByDescending { it.name }.drop(KEEP).forEach { it.delete() }
        return f.name ?: name
    }
}
