package app.fittrack.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Backup
import app.fittrack.data.Change
import app.fittrack.data.Store
import app.fittrack.data.backupLine
import app.fittrack.data.readBackup
import app.fittrack.system.Gate
import app.fittrack.system.LockScreen
import app.fittrack.system.Reminders
import app.fittrack.system.StepCounter
import app.fittrack.system.Timers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sets alarms, the app gate, steps and the lock screen to match data that was just put in place of the old. */
suspend fun settle(context: Context, d: AppData) {
    listOf(Timers.REST, Timers.FINISHER, Timers.SET).forEach { Timers.cancel(context, it) }
    Reminders.reschedule(context, d)
    Gate.sync(context, d)
    StepCounter.schedule(context, d.steps.on)
    LockScreen.update(context)
}

/**
 * Restoring from a file: returns what opens the file picker. The file is read first: one that isn't a FitTrack backup
 * is refused, and the person sees what's in it before it replaces anything. [onDone] gets the change, to offer Undo.
 */
@Composable
fun rememberRestore(onDone: suspend (Change) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val scope = LocalNav.current.scope
    var found by remember { mutableStateOf<Backup?>(null) }
    var refused by remember { mutableStateOf(false) }
    fun put(b: Backup) = scope.launch {
        val change = Store.restore(ctx, b)
        settle(ctx, change.after)
        onDone(change)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)?.use { it.bufferedReader().readText() } }.getOrNull() }
            val b = text?.let { withContext(Dispatchers.Default) { readBackup(it) } }
            if (b == null) refused = true else found = b
        }
    }
    found?.let { b ->
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text("Replace your data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(backupLine(b), style = MaterialTheme.typography.titleMedium)
                    Text("This replaces everything in the app.")
                }
            },
            confirmButton = { TextButton(onClick = { found = null; put(b) }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { found = null }) { Text("Cancel") } },
        )
    }
    if (refused) AlertDialog(
        onDismissRequest = { refused = false },
        title = { Text("Not a FitTrack backup") },
        text = { Text("Nothing was changed.") },
        confirmButton = { TextButton(onClick = { refused = false }) { Text("OK") } },
    )
    return { runCatching { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) } }
}
