package app.fittrack.ui

import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import app.fittrack.data.DEFAULT_FALLBACK_MODEL
import app.fittrack.data.Day
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.programWeek
import app.fittrack.system.AutoBackup
import app.fittrack.system.Notify
import app.fittrack.system.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private fun hhmm(min: Int) = String.format(Locale.US, "%d:%02d", min / 60, min % 60)

private fun reminderCount(s: Settings) = listOf(s.remindMeals, s.remindWorkout, s.remindWater, s.remindWeigh, s.remindReport).count { it }

private fun folderName(uri: String) = Uri.parse(uri).lastPathSegment?.substringAfterLast(':')?.ifEmpty { null } ?: "your folder"

/** Settings, in sections like recent Android apps: a list of areas, each opening its own page. */
@Composable
fun SettingsScreen(d: AppData, snack: SnackbarHostState, section: String?) {
    when (section) {
        "appearance" -> AppearancePage(d)
        "notifications" -> NotificationsPage(d)
        "workouts" -> WorkoutsPage(d, snack)
        "food" -> FoodPage(d, snack)
        "backup" -> BackupPage(d, snack)
        "ai" -> AiPage(d, snack)
        "about" -> AboutPage()
        else -> SettingsHome(d)
    }
}

@Composable
private fun SettingsHome(d: AppData) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val s = d.settings
    val w = d.workout
    val c = MaterialTheme.colorScheme
    val canNotify = remember { Notify.allowed(ctx) }
    ScreenScaffold("Settings", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            FitCard(onClick = { nav.push("goals") }, padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(d.profile.name, 52.dp)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(d.profile.name.ifBlank { "Your profile" }, style = MaterialTheme.typography.titleMedium)
                        Text("Profile, goals and daily target", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Group {
                row {
                    ListRow(
                        it, "Appearance",
                        (THEMES.firstOrNull { t -> t.key == s.theme }?.name ?: "Wallpaper") + " · " + (MODES.firstOrNull { m -> m.first == s.mode }?.second ?: "System") + if (s.black) " · pure black" else "",
                        icon = Icons.Filled.Palette, iconTint = c.onPrimaryContainer, iconBg = c.primaryContainer, onClick = { nav.push("settings/appearance") },
                    )
                }
                row {
                    ListRow(
                        it, "Notifications",
                        if (!canNotify) "Off for FitTrack" else when (val n = reminderCount(s)) { 0 -> "No reminders yet"; 1 -> "1 reminder on"; else -> "$n reminders on" },
                        icon = if (canNotify) Icons.Filled.Notifications else Icons.Filled.NotificationsOff, iconTint = c.onTertiaryContainer, iconBg = c.tertiaryContainer, onClick = { nav.push("settings/notifications") },
                    )
                }
                row {
                    ListRow(
                        it, "Workouts",
                        (if (w.programOn) "Week ${programWeek(w, Day.today())} of 12" else "Program off") + " · ${dec2(w.step)} kg steps",
                        icon = Icons.Filled.FitnessCenter, iconTint = c.onPrimary, iconBg = c.primary, onClick = { nav.push("settings/workouts") },
                    )
                }
                row {
                    ListRow(
                        it, "Food and water",
                        "${s.waterGoal} glasses of ${s.glassMl} ml" + if (d.meals.isNotEmpty()) " · ${d.meals.size} saved meal" + (if (d.meals.size == 1) "" else "s") else "",
                        icon = Icons.Filled.Restaurant, iconTint = c.onTertiary, iconBg = c.tertiary, onClick = { nav.push("settings/food") },
                    )
                }
            }
        }
        item {
            Group {
                row {
                    ListRow(
                        it, "Backup and restore",
                        s.backupUri?.let { u -> "Daily to \"${folderName(u)}\"" + (s.lastBackup?.let { b -> " · last ${Day.label(b).lowercase()}" } ?: "") } ?: "Not set up",
                        icon = Icons.Filled.Backup, iconTint = c.onSecondary, iconBg = c.secondary, onClick = { nav.push("settings/backup") },
                    )
                }
                row { ListRow(it, "AI assistant", if (d.apiKey.isNotBlank()) "Gemini key saved · ${d.model}" else "Add a Gemini key for photos and tips", icon = Icons.Filled.AutoAwesome, iconTint = c.onPrimaryContainer, iconBg = c.primaryContainer, onClick = { nav.push("settings/ai") }) }
                row { ListRow(it, "About", "Version 1.5 · data sources", icon = Icons.Filled.Info, onClick = { nav.push("settings/about") }) }
            }
        }
        item {
            Group {
                row {
                    ListRow(it, "Guided setup", "Walk through the setup again, or start fresh", icon = Icons.Filled.Explore, onClick = {
                        nav.scope.launch { Store.update(ctx) { x -> x.copy(setupDone = false) } }
                    })
                }
            }
        }
    }
}

/** Saves a settings change and resets the reminders to match. */
private class Saver(val run: ((Settings) -> Settings) -> Unit)

@Composable
private fun rememberSaver(): Saver {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    return remember {
        Saver { change ->
            nav.scope.launch {
                val nd = Store.update(ctx) { it.copy(settings = change(it.settings)) }
                Reminders.reschedule(ctx, nd)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage(d: AppData) {
    val nav = LocalNav.current
    val set = rememberSaver()
    val s = d.settings
    val c = MaterialTheme.colorScheme
    ScreenScaffold("Appearance", onBack = nav.pop, edgeToEdgeBottom = true) {
        item { Header("Colour") }
        item {
            FitCard {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    THEMES.forEach { t ->
                        val selected = s.theme == t.key
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
                            Box(
                                Modifier.size(56.dp).clip(CircleShape)
                                    .background(t.seed?.let { Color(it) } ?: c.secondaryContainer)
                                    .border(BorderStroke(if (selected) 3.dp else 0.dp, c.onSurface), CircleShape)
                                    .clickable(role = Role.RadioButton) { set.run { it.copy(theme = t.key) } }
                                    .semantics { contentDescription = t.name + " theme"; this.selected = selected },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (t.seed != null) Color.White else c.onSecondaryContainer)
                                else if (t.seed == null) Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = c.onSecondaryContainer)
                            }
                            Text(t.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                if (s.theme == "dynamic" && Build.VERSION.SDK_INT < 31) Text("Wallpaper colours need Android 12; Ember is used instead.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            Group(title = "Dark theme") {
                MODES.forEach { (k, label) ->
                    row {
                        GroupItem(it, onClick = { set.run { x -> x.copy(mode = k) } }, role = Role.RadioButton) {
                            Text(if (k == "system") "Follow the phone" else label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            RadioButton(selected = s.mode == k, onClick = null)
                        }
                    }
                }
            }
        }
        item {
            Group {
                row { SwitchItem(it, "Pure black", "Black backgrounds in dark mode; saves battery on AMOLED screens", s.black, Icons.Filled.DarkMode) { v -> set.run { x -> x.copy(black = v) } } }
            }
        }
        item { Text("The home-screen widgets use the same colours.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun NotificationsPage(d: AppData) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val set = rememberSaver()
    val s = d.settings
    val c = MaterialTheme.colorScheme
    var tick by remember { mutableIntStateOf(0) }
    val canNotify = remember(tick) { Notify.allowed(ctx) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    fun ask() {
        if (Build.VERSION.SDK_INT >= 33) runCatching { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    fun remind(change: (Settings) -> Settings) {
        if (!canNotify) ask()
        set.run(change)
    }
    ScreenScaffold("Notifications", onBack = nav.pop, edgeToEdgeBottom = true) {
        if (!canNotify) {
            item {
                FitCard(color = c.errorContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = c.onErrorContainer)
                        Text("Notifications are off for FitTrack, so reminders and the rest timer can't alert you.", color = c.onErrorContainer, modifier = Modifier.padding(start = 12.dp).weight(1f))
                    }
                    Button(onClick = { ask() }, modifier = Modifier.padding(top = 12.dp)) { Text("Allow notifications") }
                }
            }
        }
        item {
            Group(title = "Meals") {
                row { SwitchItem(it, "Meal reminders", "Only if that meal isn't logged yet", s.remindMeals) { v -> remind { x -> x.copy(remindMeals = v) } } }
                if (s.remindMeals) {
                    row { TimeItem(it, "Breakfast", s.breakfastAt) { m -> set.run { x -> x.copy(breakfastAt = m) } } }
                    row { TimeItem(it, "Lunch", s.lunchAt) { m -> set.run { x -> x.copy(lunchAt = m) } } }
                    row { TimeItem(it, "Dinner", s.dinnerAt) { m -> set.run { x -> x.copy(dinnerAt = m) } } }
                }
            }
        }
        item {
            Group(title = "Training") {
                row { SwitchItem(it, "Workout reminder", "Only if today's workout isn't done", s.remindWorkout) { v -> remind { x -> x.copy(remindWorkout = v) } } }
                if (s.remindWorkout) row { TimeItem(it, "Time", s.workoutAt) { m -> set.run { x -> x.copy(workoutAt = m) } } }
            }
        }
        item {
            Group(title = "Habits") {
                row { SwitchItem(it, "Water", "Every 2 hours, 10:00–20:00, until you reach your goal", s.remindWater) { v -> remind { x -> x.copy(remindWater = v) } } }
                row { SwitchItem(it, "Weigh-in", "Monday mornings at 7:30", s.remindWeigh) { v -> remind { x -> x.copy(remindWeigh = v) } } }
                row { SwitchItem(it, "Weekly report", "Sunday evenings at 20:00", s.remindReport) { v -> remind { x -> x.copy(remindReport = v) } } }
            }
        }
        item { Text("The rest and finisher timers always alert you when they end, even with the screen off.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun TimeItem(shape: androidx.compose.ui.graphics.Shape, label: String, min: Int, onChange: (Int) -> Unit) {
    GroupItem(shape) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Stepper(hhmm(min), { onChange((min - 30 + 1440) % 1440) }, { onChange((min + 30) % 1440) }, "$label time")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkoutsPage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val w = d.workout
    fun change(f: (app.fittrack.data.WorkoutState) -> app.fittrack.data.WorkoutState) = nav.scope.launch { Store.update(ctx, undoable = true) { it.copy(workout = f(it.workout)) } }
    ScreenScaffold("Workouts", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Group(title = "Program") {
                row {
                    SwitchItem(
                        it, "12-week program",
                        if (w.programOn) "Week ${programWeek(w, Day.today())} of 12" + if (w.programStart == null) ", starting with your next finished workout" else "" else "Off: the same plan every week",
                        w.programOn, Icons.Filled.FitnessCenter,
                    ) { v -> change { x -> x.copy(programOn = v) } }
                }
                if (w.programOn && w.programStart != null) {
                    row {
                        ListRow(it, "Start again at week 1", "From today", onClick = {
                            nav.scope.launch {
                                Store.update(ctx, undoable = true) { x -> x.copy(workout = x.workout.copy(programStart = Day.today())) }
                                snack.undoable(ctx, "Back to week 1")
                            }
                        })
                    }
                }
            }
        }
        item {
            val set = rememberSaver()
            Group(title = "During a workout") {
                row { SwitchItem(it, "Time each set", "Start a stopwatch for every set; set times show in Progress", d.settings.timeSets, Icons.Filled.Timer) { v -> set.run { x -> x.copy(timeSets = v) } } }
                row { SwitchItem(it, "Keep screen on", "While a set, rest or finisher timer runs", d.settings.keepScreenOn, Icons.Filled.LightMode) { v -> set.run { x -> x.copy(keepScreenOn = v) } } }
                row { SwitchItem(it, "Sounds", "Clicks, 3-2-1 beeps and a chime for each set. Also on the speaker in Up next.", d.settings.sounds, Icons.AutoMirrored.Filled.VolumeUp) { v -> set.run { x -> x.copy(sounds = v) } } }
                row { SwitchItem(it, "Clock ticking", "A soft tick each second while a timer runs", d.settings.ticks, Icons.Filled.Timer) { v -> set.run { x -> x.copy(ticks = v) } } }
            }
        }
        item {
            Text(
                "Weeks 1–3 build the base, 5–7 add a set to the main lifts, 9–11 go heavier at 6–8 reps. Weeks 4, 8 and 12 are lighter so your body catches up.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            Group(title = "Weights") {
                row {
                    GroupItem(it) {
                        Column(Modifier.weight(1f)) {
                            Text("Smallest weight jump", style = MaterialTheme.typography.titleMedium)
                            Text("Steppers and heavier-weight suggestions move by this much", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.5, 1.0, 2.0, 2.5).forEach { st -> FilterChip(selected = w.step == st, onClick = { change { x -> x.copy(step = st) } }, label = { Text("${dec2(st)} kg") }) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodPage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val set = rememberSaver()
    val s = d.settings
    fun remove(message: String, f: (AppData) -> AppData) = nav.scope.launch {
        Store.update(ctx, undoable = true, change = f)
        snack.undoable(ctx, message)
    }
    ScreenScaffold("Food and water", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Group(title = "Water") {
                row {
                    GroupItem(it) {
                        Text("Daily goal, glasses", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Stepper("${s.waterGoal}", { set.run { x -> x.copy(waterGoal = (x.waterGoal - 1).coerceAtLeast(1)) } }, { set.run { x -> x.copy(waterGoal = (x.waterGoal + 1).coerceAtMost(20)) } }, "water goal", minusEnabled = s.waterGoal > 1)
                    }
                }
                row {
                    GroupItem(it) {
                        Column(Modifier.weight(1f)) {
                            Text("Glass size", style = MaterialTheme.typography.bodyLarge)
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(200, 250, 300, 500).forEach { ml -> FilterChip(selected = s.glassMl == ml, onClick = { set.run { x -> x.copy(glassMl = ml) } }, label = { Text("$ml ml") }) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Group(title = "Saved meals") {
                if (d.meals.isEmpty()) row { ListRow(it, "None yet", "Save a meal from its card on the Food tab") }
                d.meals.forEach { m ->
                    row {
                        ListRow(it, m.name, m.parts.joinToString(", ") { p -> p.n } + " · ${fmt(m.parts.sumOf { p -> p.kcal })} kcal", trailing = {
                            IconButton(onClick = { remove("Removed ${m.name}") { x -> x.copy(meals = x.meals.filter { y -> y.id != m.id }) } }) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${m.name}") }
                        })
                    }
                }
            }
        }
        item {
            Group(title = "Favourite foods") {
                if (d.regulars.isEmpty()) row { ListRow(it, "None yet", "Star a food to keep it here and on the Food tab") }
                d.regulars.forEach { r ->
                    row {
                        ListRow(it, r.name, "${fmt(r.kcal)} kcal", trailing = {
                            IconButton(onClick = { remove("Removed ${r.name}") { x -> x.copy(regulars = x.regulars.filter { y -> y.id != r.id }) } }) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${r.name}") }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupPage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = nav.scope
    val set = rememberSaver()
    val s = d.settings
    var pendingImport by remember { mutableStateOf<String?>(null) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            scope.launch {
                val nd = Store.update(ctx) { it.copy(settings = it.settings.copy(backupUri = u.toString(), lastBackup = null)) }
                Reminders.reschedule(ctx, nd)
                val name = AutoBackup.run(ctx, force = true)
                snack.say(if (name != null) "Backed up: $name" else "Couldn't write to that folder")
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(u)?.use { it.write(Store.export(d).toByteArray()) } }.isSuccess }
            snack.say(if (ok) "Backup saved" else "Couldn't save the backup")
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            pendingImport = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(u)?.use { it.bufferedReader().readText() } }.getOrNull() }
            if (pendingImport == null) snack.say("Couldn't read that file")
        }
    }
    ScreenScaffold("Backup and restore", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            FitCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    "Everything stays on this phone. Uninstalling the app deletes its data, so keep a backup somewhere safe. Backups never include your Gemini key.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            Group(title = "Automatic") {
                if (s.backupUri == null) {
                    row { ListRow(it, "Back up every day", "Pick a folder; the last ${AutoBackup.KEEP} days are kept", icon = Icons.Filled.Backup, onClick = { runCatching { folder.launch(null) } }) }
                } else {
                    row { ListRow(it, "Daily backup", "To \"${folderName(s.backupUri)}\"" + (s.lastBackup?.let { b -> " · last ${Day.label(b).lowercase()}" } ?: ""), icon = Icons.Filled.Backup) }
                    row { ListRow(it, "Back up now", null, onClick = { scope.launch { val n = AutoBackup.run(ctx, force = true); snack.say(if (n != null) "Backed up: $n" else "Couldn't write to the folder. Pick it again.") } }) }
                    row { ListRow(it, "Change folder", null, onClick = { runCatching { folder.launch(null) } }) }
                    row { ListRow(it, "Turn off", null, onClick = { set.run { x -> x.copy(backupUri = null) } }) }
                }
            }
        }
        item {
            Group(title = "Files") {
                row { ListRow(it, "Export a backup file", "Save it anywhere, such as Drive", onClick = { exporter.launch("fittrack-backup-${Day.today()}.json") }) }
                row { ListRow(it, "Restore from a file", "Replaces everything in the app", onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) }
            }
        }
    }
    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace your data?") },
            text = { Text("Everything in the app is replaced by this backup. Your Gemini key stays.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val ok = runCatching { Store.import(ctx, text) }.isSuccess
                        if (ok) Reminders.reschedule(ctx, Store.load(ctx))
                        snack.say(if (ok) "Backup restored" else "That file isn't a FitTrack backup")
                    }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AiPage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    var key by remember(d.apiKey) { mutableStateOf(d.apiKey) }
    var model by remember(d.model) { mutableStateOf(d.model) }
    var backup by remember(d.fallbackModel) { mutableStateOf(d.fallbackModel) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    ScreenScaffold("AI assistant", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            FitCard(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    "Food photos, estimates and coach tips use Google's Gemini API with your own key. The key is kept only on this phone and sent only to Google. The food list and barcodes work without it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        key, { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (showKey) "Hide key" else "Show key") } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(model, { model = it.trim() }, label = { Text("Model") }, supportingText = { Text("Default: $DEFAULT_MODEL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(backup, { backup = it.trim() }, label = { Text("Backup model") }, supportingText = { Text("Used when the main one is busy. Default: $DEFAULT_FALLBACK_MODEL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = {
                            nav.scope.launch {
                                Store.update(ctx) { it.copy(apiKey = key, model = model.ifBlank { DEFAULT_MODEL }, fallbackModel = backup) }
                                snack.say("Saved")
                            }
                        }, modifier = Modifier.weight(1f)) { Text("Save") }
                        OutlinedButton(enabled = key.isNotBlank() && !testing, onClick = {
                            testing = true
                            nav.scope.launch {
                                try {
                                    val t0 = System.currentTimeMillis()
                                    Gemini.ask(d.copy(apiKey = key, model = model.ifBlank { DEFAULT_MODEL }, fallbackModel = backup), "Reply with only this JSON: {\"ok\":true}")
                                    val secs = (System.currentTimeMillis() - t0) / 100 / 10.0
                                    snack.say("Gemini works: answered in $secs s" + (Gemini.lastModel?.let { m -> " by $m" } ?: ""))
                                } catch (x: AiError) {
                                    snack.say(x.message ?: "Gemini didn't answer")
                                } finally {
                                    testing = false
                                }
                            }
                        }, modifier = Modifier.weight(1f)) { Text(if (testing) "Testing…" else "Test") }
                    }
                }
            }
        }
        item {
            Group(title = "Speed") {
                listOf(
                    Triple("fastest", "Fastest", "Lite model first, no thinking. Quickest, a little less precise"),
                    Triple("fast", "Fast", "Your model, with thinking turned down. Recommended"),
                    Triple("thorough", "Thorough", "Your model thinks as long as it likes. Slowest"),
                ).forEach { (k, title, sub) ->
                    row { shape ->
                        GroupItem(shape, onClick = { nav.scope.launch { Store.update(ctx) { it.copy(aiSpeed = k) } } }, role = androidx.compose.ui.semantics.Role.RadioButton) {
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            RadioButton(selected = d.aiSpeed == k, onClick = null)
                        }
                    }
                }
            }
        }
        item {
            FitCard {
                Text("When Gemini is busy", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Google sometimes answers \"overloaded\" (error 503) or \"out of quota\" (429) for one model. FitTrack then waits and retries, switches to your backup model, and if needed to another Flash model your key can use. Keys on a paid Google tier get far fewer of these.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        item {
            Group {
                row { ListRow(it, "Get a key", "aistudio.google.com", trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) }, onClick = { runCatching { uri.openUri("https://aistudio.google.com/apikey") } }) }
            }
        }
    }
}

@Composable
private fun AboutPage() {
    val nav = LocalNav.current
    val uri = LocalUriHandler.current
    fun open(u: String) { runCatching { uri.openUri(u) } }
    val link: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) }
    ScreenScaffold("About", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                IconBadge(Icons.Filled.FitnessCenter, size = 72.dp)
                Text("FitTrack", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
                Text("Version 1.5 · your data stays on this phone", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Group(title = "Made with") {
                row { ListRow(it, "free-exercise-db", "Exercise list and how-tos · public domain", icon = Icons.Filled.FitnessCenter, trailing = link, onClick = { open("https://github.com/yuhonas/free-exercise-db") }) }
                row { ListRow(it, "Open Food Facts", "Barcode lookups · Open Database License", icon = Icons.Filled.Restaurant, trailing = link, onClick = { open("https://world.openfoodfacts.org") }) }
                row { ListRow(it, "Plus Jakarta Sans", "Headings font · SIL Open Font License", icon = Icons.Filled.Palette, trailing = link, onClick = { open("https://github.com/tokotype/PlusJakartaSans") }) }
                row { ListRow(it, "Food list and animations", "Made for this app", icon = Icons.Filled.MonitorWeight) }
            }
        }
        item {
            Group {
                row { ListRow(it, "Source code", "github.com/nikhilnimbalkar1/fit-track", icon = Icons.Filled.Code, trailing = link, onClick = { open("https://github.com/nikhilnimbalkar1/fit-track") }) }
            }
        }
    }
}
