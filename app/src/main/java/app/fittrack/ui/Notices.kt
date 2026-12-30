package app.fittrack.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableLongStateOf
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.provider.Settings
import android.os.SystemClock
import android.os.Build
import android.content.pm.PackageManager
import android.content.Intent
import android.content.ContextWrapper
import android.app.Activity
import android.Manifest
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
    // With large text or on a small phone the button goes under the words.
    val under = narrowScreen() || LocalDensity.current.fontScale > 1.3f
    val button: @Composable (Modifier) -> Unit = { m -> Button(onClick = n.run, modifier = m.heightIn(min = 48.dp)) { Text(n.action) } }
    FitCard(modifier, color = c.errorContainer, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(n.icon, tint = c.onError, background = c.error)
            Column(Modifier.weight(1f).padding(start = 14.dp, end = if (under) 0.dp else 14.dp)) {
                Text(n.title, style = MaterialTheme.typography.titleMedium, color = c.onErrorContainer)
                Text(n.detail, style = MaterialTheme.typography.bodyMedium, color = c.onErrorContainer)
            }
            if (!under) button(Modifier)
        }
        if (under) button(Modifier.padding(top = 12.dp).fillMaxWidth())
    }
}

/** Goes up each time the app comes to the front: permissions and Android's settings change outside it, so they're read again then. */
@Composable
fun rememberReturns(): Int {
    var n by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        n++
        onPauseOrDispose { }
    }
    return n
}

/** An answer sooner than this came from Android itself, without asking the person. */
private const val UNASKED_MS = 1500L

private fun Context.activity(): Activity? = generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

/**
 * Asks to allow notifications. After two refusals Android doesn't ask any more, and they can also be off in its settings:
 * those open instead.
 */
@Composable
fun rememberAskNotify(onAnswer: () -> Unit = {}): () -> Unit {
    val ctx = LocalContext.current
    var asked by remember { mutableLongStateOf(0L) }
    fun settings() {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val mayAsk = Build.VERSION.SDK_INT >= 33 && ctx.activity()?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
        if (!ok && !mayAsk && SystemClock.elapsedRealtime() - asked < UNASKED_MS) settings()
        onAnswer()
    }
    return {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            asked = SystemClock.elapsedRealtime()
            runCatching { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else settings()
    }
}

/** What needs the person now, for the top of Today: data that can't be saved, daily backups that stopped, a gate that can't show. */
@Composable
fun rememberNotices(d: AppData): List<Notice> {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val back = rememberReturns()
    val store by Store.problem.collectAsStateWithLifecycle()
    val s = d.settings
    val gate = remember(back, s.gateOn, s.gateApps) { gateNotice(ctx, d) }
    return listOfNotNull(
        when (store) {
            StoreProblem.Full -> Notice(Icons.Filled.SdCardAlert, "Can't save", "Free some space on the phone.", "Try again") { nav.scope.launch { Store.retry(ctx) } }
            StoreProblem.Damaged -> damagedNotice { nav.push("settings/backup") }
            null -> null
        },
        if (AutoBackup.stopped(s)) Notice(Icons.Filled.Backup, "Daily backup stopped", "The folder can't be written to.", "Fix") { nav.push("settings/backup") } else null,
        gate?.let { Notice(Icons.Filled.Lock, "App gate isn't working", it, "Fix") { nav.push("settings/ignore") } },
    )
}

/** The data file was damaged and there was no good copy: said on the welcome page the app then starts with, and on Today. */
fun damagedNotice(onRestore: () -> Unit) = Notice(Icons.Filled.SdCardAlert, "Your data couldn't be read", "The damaged file is kept.", "Restore", onRestore)

/** Why the app gate can't show, in a few words; null when it can, or is off. */
fun gateNotice(context: Context, d: AppData): String? = when (Gate.problem(context, d)) {
    GateProblem.Permission -> "A permission is off."
    GateProblem.Battery -> "Battery use is restricted."
    null -> null
}
