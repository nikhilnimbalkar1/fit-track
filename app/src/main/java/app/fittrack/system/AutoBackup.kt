package app.fittrack.system

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import app.fittrack.data.Day
import app.fittrack.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes a dated backup (without the API key) into a folder the person picked, once a day, keeping the last 14. */
object AutoBackup {
    const val KEEP = 14

    /** The file name written, or null when there's no folder, it already ran today, or it failed. */
    suspend fun run(context: Context, force: Boolean = false): String? = withContext(Dispatchers.IO) {
        val d = Store.load(context)
        val uri = d.settings.backupUri ?: return@withContext null
        val today = Day.today()
        if (!force && d.settings.lastBackup == today) return@withContext null
        val name = runCatching {
            val dir = DocumentFile.fromTreeUri(context, Uri.parse(uri)) ?: error("no folder")
            if (!dir.canWrite()) error("can't write")
            val fileName = "fittrack-$today.json"
            dir.findFile(fileName)?.delete()
            val f = dir.createFile("application/json", fileName) ?: error("can't create")
            context.contentResolver.openOutputStream(f.uri)?.use { it.write(Store.export(d).toByteArray()) } ?: error("can't open")
            dir.listFiles()
                .filter { it.name?.let { n -> n.startsWith("fittrack-") && n.endsWith(".json") } == true }
                .sortedByDescending { it.name }
                .drop(KEEP)
                .forEach { it.delete() }
            f.name ?: fileName
        }.getOrNull() ?: return@withContext null
        Store.update(context) { it.copy(settings = it.settings.copy(lastBackup = today)) }
        name
    }
}
