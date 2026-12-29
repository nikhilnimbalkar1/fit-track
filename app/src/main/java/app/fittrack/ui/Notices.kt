package app.fittrack.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SdCardAlert
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fittrack.data.AppData
import app.fittrack.data.Store
import app.fittrack.data.StoreProblem
import app.fittrack.system.AutoBackup
import app.fittrack.system.Gate
import app.fittrack.system.GateProblem
import kotlinx.coroutines.launch

/** Something that stopped working and needs the person: what it is, why, and the one button that puts it right. */
class Notice(val icon: ImageVector, val title: String, val detail: String, val action: String, val run: () -> Unit)

@Composable
fun NoticeCard(n: Notice, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    FitCard(modifier, color = c.errorContainer, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(n.icon, tint = c.onError, background = c.error)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(n.title, style = MaterialTheme.typography.titleMedium, color = c.onErrorContainer)
                Text(n.detail, style = MaterialTheme.typography.bodyMedium, color = c.onErrorContainer)
            }
            Button(onClick = n.run, modifier = Modifier.heightIn(min = 48.dp)) { Text(n.action) }
        }
    }
}

/** What needs the person now, for the top of Today: data that can't be saved, daily backups that stopped, a gate that can't show. */
@Composable
fun rememberNotices(d: AppData): List<Notice> {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    // Permissions and battery settings change outside the app, so they're read again on coming back.
    var back by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        back++
        onPauseOrDispose { }
    }
    val store by Store.problem.collectAsStateWithLifecycle()
    val s = d.settings
    val gate = remember(back, s.gateOn, s.gateApps) { gateNotice(ctx, d) }
    return listOfNotNull(
        when (store) {
            StoreProblem.Full -> Notice(Icons.Filled.SdCardAlert, "Can't save", "Free some space on the phone.", "Try again") { nav.scope.launch { Store.retry(ctx) } }
            StoreProblem.Damaged -> Notice(Icons.Filled.SdCardAlert, "Your data couldn't be read", "The damaged file is kept.", "Restore") { nav.push("settings/backup") }
            null -> null
        },
        if (AutoBackup.stopped(s)) Notice(Icons.Filled.Backup, "Daily backup stopped", "The folder can't be written to.", "Fix") { nav.push("settings/backup") } else null,
        gate?.let { Notice(Icons.Filled.Lock, "App gate isn't working", it, "Fix") { nav.push("settings/ignore") } },
    )
}

/** Why the app gate can't show, in a few words; null when it can, or is off. */
fun gateNotice(context: Context, d: AppData): String? = when (Gate.problem(context, d)) {
    GateProblem.Permission -> "A permission is off."
    GateProblem.Battery -> "Battery use is restricted."
    null -> null
}
