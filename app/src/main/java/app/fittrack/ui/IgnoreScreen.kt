package app.fittrack.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.fittrack.data.AppData
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.system.Gate
import app.fittrack.system.LockScreen
import app.fittrack.system.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opens this app's page in one of Android's settings, or the whole list where the phone has no page per app. */
private fun openAccess(context: Context, action: String) {
    val own = Intent(action, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(own) }.isFailure) runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Asks to leave the app out of battery saving; with battery use set to "Restricted" only the app's battery page can change that. */
private fun openBattery(context: Context) {
    val pages = listOf("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", ACTION_APPLICATION_DETAILS_SETTINGS)
        .let { if (Gate.batteryRestricted(context)) it else listOf(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) + it }
    for (p in pages) {
        val i = Intent(p, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(i) }.isSuccess) return
    }
}

/** Settings > Hard to ignore: the app gate and the lock screen status, each with its own switch. */
@Composable
internal fun IgnorePage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val s = d.settings
    // Permissions are given on Android's own pages, so they're read again on coming back.
    var back by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        back++
        nav.scope.launch { Gate.sync(ctx, Store.load(ctx)) }
        onPauseOrDispose { }
    }
    val usage = remember(back) { Gate.usageAllowed(ctx) }
    val overlay = remember(back) { Gate.overlayAllowed(ctx) }
    val runs = remember(back) { Gate.alwaysRuns(ctx) }
    // Whether Android is known to lock the two permissions, or one is still off after trying to give it.
    var tried by rememberSaveable { mutableStateOf(false) }
    val locked = remember(back) { Gate.locked(ctx) } || (tried && Build.VERSION.SDK_INT >= 35)
    var confirm by rememberSaveable { mutableStateOf(false) }
    fun allow(action: String) {
        tried = true
        openAccess(ctx, action)
    }

    fun set(change: (Settings) -> Settings) = nav.scope.launch {
        val nd = Store.update(ctx) { it.copy(settings = change(it.settings)) }
        Gate.sync(ctx, nd)
        Reminders.reschedule(ctx, nd)
        LockScreen.update(ctx)
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) nav.scope.launch { if (LockScreen.savePhoto(ctx, uri)) LockScreen.update(ctx) else snack.say("Couldn't open that photo") }
    }

    ScreenScaffold("Hard to ignore", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Group(title = "App gate") {
                row { SwitchItem(it, "App gate", null, s.gateOn, Icons.Filled.Lock) { v -> set { x -> x.copy(gateOn = v) } } }
                if (s.gateOn) row { ListRow(it, "Apps", if (s.gateApps.isEmpty()) "None yet" else "${s.gateApps.size} chosen", icon = Icons.Filled.Apps, onClick = { nav.push("settings/gateapps") }) }
            }
        }
        if (s.gateOn && locked && !(usage && overlay)) item {
            UnlockCard(
                onSwitch = { allow(if (usage) ACTION_MANAGE_OVERLAY_PERMISSION else ACTION_USAGE_ACCESS_SETTINGS) },
                onInfo = { openAccess(ctx, ACTION_APPLICATION_DETAILS_SETTINGS) },
            )
        }
        if (s.gateOn) item {
            Group(title = "It needs these") {
                row { AccessRow(it, "Usage access", Icons.Filled.History, usage) { allow(ACTION_USAGE_ACCESS_SETTINGS) } }
                row { AccessRow(it, "Display over other apps", Icons.Filled.Layers, overlay) { allow(ACTION_MANAGE_OVERLAY_PERMISSION) } }
                row { AccessRow(it, "Always run in background", Icons.Filled.BatteryFull, runs) { openBattery(ctx) } }
            }
        }
        item {
            Group(title = "Lock screen") {
                row { SwitchItem(it, "Status on lock screen", null, s.lockOn, Icons.Filled.Wallpaper) { v -> if (v) { confirm = true } else { set { x -> x.copy(lockOn = false) } } } }
                if (s.lockOn) {
                    row {
                        ListRow(it, if (s.lockPhoto == null) "Choose a photo" else "Change photo", null, icon = Icons.Filled.Image, onClick = {
                            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        })
                    }
                    if (s.lockPhoto != null) row {
                        ListRow(it, "Remove photo", null, icon = Icons.Filled.Delete, onClick = {
                            nav.scope.launch { LockScreen.setPhoto(ctx, null); LockScreen.update(ctx) }
                        })
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Replace your lock screen?") },
        text = { Text("Your current wallpaper there won't come back.") },
        confirmButton = { TextButton(onClick = { confirm = false; set { x -> x.copy(lockOn = true) } }) { Text("Replace") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

/** One of Android's permissions: a tick once it's given, or a button to its page. */
@Composable
private fun AccessRow(shape: Shape, title: String, icon: ImageVector, allowed: Boolean, onAllow: () -> Unit) {
    ListRow(shape, title, null, icon = icon, trailing = {
        if (allowed) Icon(Icons.Filled.Check, contentDescription = "Allowed", tint = MaterialTheme.colorScheme.primary)
        else FilledTonalButton(onClick = onAllow) { Text("Allow") }
    })
}

/**
 * How to unlock the two permissions, which Android 15 and newer keep locked for an app from a downloaded file. The
 * menu in step 2 only shows up once the grey switch of step 1 was tapped.
 */
@Composable
internal fun UnlockCard(onSwitch: () -> Unit, onInfo: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FitCard(color = c.secondaryContainer, padding = 18.dp) {
        Text("Android locks these at first", style = MaterialTheme.typography.titleLarge, color = c.onSecondaryContainer)
        UnlockStep(1, "Tap the grey switch", onSwitch)
        UnlockStep(2, "Tap ⋮, then Allow restricted settings", onInfo)
        UnlockStep(3, "Allow the two below", null)
    }
}

@Composable
private fun UnlockStep(n: Int, text: String, onOpen: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.secondary), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.titleMedium, color = c.onSecondary)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.onSecondaryContainer, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        if (onOpen != null) Button(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Open step $n" }) { Text("Open") }
    }
}

private class Launchable(val id: String, val name: String, val icon: ImageBitmap?)

/** Every app with an icon in the app drawer except this one, the chosen ones first. */
@Suppress("DEPRECATION")
private fun launchable(context: Context, chosen: Set<String>): List<Launchable> {
    val pm = context.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo }.filter { it.packageName != context.packageName }.distinctBy { it.packageName }
        .map { a -> Launchable(a.packageName, a.applicationInfo.loadLabel(pm).toString(), runCatching { a.applicationInfo.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()) }
        .sortedWith(compareBy({ it.id !in chosen }, { it.name.lowercase() }))
}

/** Picks the apps behind the gate. */
@Composable
internal fun GateAppsPage(d: AppData) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val chosen = d.settings.gateApps
    // The order is set on opening, so a row doesn't jump away as it's ticked.
    val apps by produceState(emptyList<Launchable>()) { value = withContext(Dispatchers.IO) { launchable(ctx, chosen) } }
    ScreenScaffold("Apps", onBack = nav.pop, edgeToEdgeBottom = true, spacing = 2.dp) {
        items(apps.size, key = { apps[it].id }) { i ->
            val a = apps[i]
            GroupItem(groupShape(i, apps.size), role = Role.Checkbox, onClick = {
                nav.scope.launch {
                    val nd = Store.update(ctx) { x -> x.copy(settings = x.settings.copy(gateApps = if (a.id in x.settings.gateApps) x.settings.gateApps - a.id else x.settings.gateApps + a.id)) }
                    Gate.sync(ctx, nd)
                }
            }) {
                if (a.icon != null) Image(a.icon, contentDescription = null, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(16.dp))
                Text(a.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Checkbox(checked = a.id in chosen, onCheckedChange = null)
            }
        }
    }
}
