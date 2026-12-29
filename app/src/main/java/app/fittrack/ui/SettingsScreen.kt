package app.fittrack.ui

import androidx.compose.material.icons.filled.Explore
import app.fittrack.system.Crashes
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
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
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import app.fittrack.data.DEFAULT_FALLBACK_MODEL
import app.fittrack.data.Day
import app.fittrack.data.Dishes
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.readBackup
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
        "ignore" -> IgnorePage(d, snack)
        "gateapps" -> GateAppsPage(d)
        "food" -> FoodPage(d, snack)
        "backup" -> BackupPage(d, snack)
        "ai" -> AiPage(d, snack)
        "about" -> AboutPage()
        "exits" -> ExitsPage(snack)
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
                    }
                }
            }
        }
        item {
            Group {
                row {
                    ListRow(
                        it, "Appearance",
                        null,
                        icon = Icons.Filled.Palette, iconTint = c.onPrimaryContainer, iconBg = c.primaryContainer, onClick = { nav.push("settings/appearance") },
                    )
                }
                row {
                    ListRow(
                        it, "Notifications",
                        if (!canNotify) "Off" else null,
                        icon = if (canNotify) Icons.Filled.Notifications else Icons.Filled.NotificationsOff, iconTint = c.onTertiaryContainer, iconBg = c.tertiaryContainer, onClick = { nav.push("settings/notifications") },
                    )
                }
                row {
                    ListRow(
                        it, "Hard to ignore",
                        null,
                        icon = Icons.Filled.Lock, iconTint = c.onTertiaryContainer, iconBg = c.tertiaryContainer, onClick = { nav.push("settings/ignore") },
                    )
                }
                row {
                    ListRow(
                        it, "Workouts",
                        null,
                        icon = Icons.Filled.FitnessCenter, iconTint = c.onPrimary, iconBg = c.primary, onClick = { nav.push("settings/workouts") },
                    )
                }
                row {
                    ListRow(
                        it, "Food and water",
                        null,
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
                        if (s.backupUri == null) "Off" else null,
                        icon = Icons.Filled.Backup, iconTint = c.onSecondary, iconBg = c.secondary, onClick = { nav.push("settings/backup") },
                    )
                }
                row { ListRow(it, "AI assistant", if (d.apiKey.isBlank()) "Off" else null, icon = Icons.Filled.AutoAwesome, iconTint = c.onPrimaryContainer, iconBg = c.primaryContainer, onClick = { nav.push("settings/ai") }) }
                row { ListRow(it, "About", null, icon = Icons.Filled.Info, onClick = { nav.push("settings/about") }) }
            }
        }
        item {
            Group {
                row {
                    ListRow(it, "Guided setup", null, icon = Icons.Filled.Explore, onClick = {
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
                row { SwitchItem(it, "Pure black", null, s.black, Icons.Filled.DarkMode) { v -> set.run { x -> x.copy(black = v) } } }
            }
        }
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
                        Text("Notifications are off", color = c.onErrorContainer, modifier = Modifier.padding(start = 12.dp).weight(1f))
                    }
                    Button(onClick = { ask() }, modifier = Modifier.padding(top = 12.dp)) { Text("Allow notifications") }
                }
            }
        }
        item {
            Group(title = "Meals") {
                row { SwitchItem(it, "Meal reminders", null, s.remindMeals) { v -> remind { x -> x.copy(remindMeals = v) } } }
                if (s.remindMeals) {
                    row { TimeItem(it, "Breakfast", s.breakfastAt) { m -> set.run { x -> x.copy(breakfastAt = m) } } }
                    row { TimeItem(it, "Lunch", s.lunchAt) { m -> set.run { x -> x.copy(lunchAt = m) } } }
                    row { TimeItem(it, "Dinner", s.dinnerAt) { m -> set.run { x -> x.copy(dinnerAt = m) } } }
                }
            }
        }
        item {
            Group(title = "Training") {
                row { SwitchItem(it, "Workout reminder", null, s.remindWorkout) { v -> remind { x -> x.copy(remindWorkout = v) } } }
                if (s.remindWorkout) row { TimeItem(it, "Time", s.workoutAt) { m -> set.run { x -> x.copy(workoutAt = m) } } }
            }
        }
        item {
            Group(title = "Habits") {
                row { SwitchItem(it, "Water", "Every 2 hours", s.remindWater) { v -> remind { x -> x.copy(remindWater = v) } } }
                row { SwitchItem(it, "Weigh-in", "Monday 7:30", s.remindWeigh) { v -> remind { x -> x.copy(remindWeigh = v) } } }
                row { SwitchItem(it, "Weekly report", "Sunday 20:00", s.remindReport) { v -> remind { x -> x.copy(remindReport = v) } } }
            }
        }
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
                        if (w.programOn) "Week ${programWeek(w, Day.today())} of 12" else null,
                        w.programOn, Icons.Filled.FitnessCenter,
                    ) { v -> change { x -> x.copy(programOn = v) } }
                }
                if (w.programOn && w.programStart != null) {
                    row {
                        ListRow(it, "Start again at week 1", null, onClick = {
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
                row { SwitchItem(it, "Time each set", null, d.settings.timeSets, Icons.Filled.Timer) { v -> set.run { x -> x.copy(timeSets = v) } } }
                row { SwitchItem(it, "Keep screen on", null, d.settings.keepScreenOn, Icons.Filled.LightMode) { v -> set.run { x -> x.copy(keepScreenOn = v) } } }
                row { SwitchItem(it, "Sounds", null, d.settings.sounds, Icons.AutoMirrored.Filled.VolumeUp) { v -> set.run { x -> x.copy(sounds = v) } } }
                row { SwitchItem(it, "Clock ticking", null, d.settings.ticks, Icons.Filled.Timer) { v -> set.run { x -> x.copy(ticks = v) } } }
            }
        }
        item {
            Group(title = "Weights") {
                row {
                    GroupItem(it) {
                        Column(Modifier.weight(1f)) {
                            Text("Smallest weight jump", style = MaterialTheme.typography.titleMedium)
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0.5, 1.0, 2.0, 2.5).forEach { st -> FilterChip(selected = w.step == st, onClick = { change { x -> x.copy(step = st) } }, label = { Text("${dec2(st)} kg") }) }
                            }
                        }
                    }
                }
            }
        }
        if (app.fittrack.system.StepCounter.available(ctx)) item {
            val start = rememberStepsStarter()
            val st = d.steps
            fun steps(f: (app.fittrack.data.StepState) -> app.fittrack.data.StepState) = nav.scope.launch { Store.update(ctx) { it.copy(steps = f(it.steps)) } }
            Group(title = "Steps") {
                row {
                    SwitchItem(it, "Count steps", null, st.on, Icons.AutoMirrored.Filled.DirectionsWalk) { v ->
                        if (v) start() else { steps { x -> x.copy(on = false) }; app.fittrack.system.StepCounter.schedule(ctx, false) }
                    }
                }
                if (st.on) {
                    row {
                        GroupItem(it) {
                            Text("Daily goal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            FilledTonalIconButton(onClick = { steps { x -> x.copy(goal = (x.goal - 500).coerceAtLeast(1000)) } }, modifier = Modifier.size(44.dp)) { Icon(Icons.Filled.Remove, contentDescription = "Lower step goal") }
                            Text(fmt(st.goal), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 72.dp))
                            FilledTonalIconButton(onClick = { steps { x -> x.copy(goal = (x.goal + 500).coerceAtMost(40000)) } }, modifier = Modifier.size(44.dp)) { Icon(Icons.Filled.Add, contentDescription = "Raise step goal") }
                        }
                    }
                    row { SwitchItem(it, "Add to calories burned", "Steps over 5,000 a day", st.toCalories, Icons.Filled.LocalFireDepartment) { v -> steps { x -> x.copy(toCalories = v) } } }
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
            Group(title = "Dish widths") {
                row {
                    GroupItem(it) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WidthField("Plate", s.dishes.plateCm, Modifier.weight(1f)) { v -> set.run { x -> x.copy(dishes = x.dishes.copy(plateCm = v)) } }
                            WidthField("Thali", s.dishes.thaliCm, Modifier.weight(1f)) { v -> set.run { x -> x.copy(dishes = x.dishes.copy(thaliCm = v)) } }
                            WidthField("Bowl", s.dishes.bowlCm, Modifier.weight(1f)) { v -> set.run { x -> x.copy(dishes = x.dishes.copy(bowlCm = v)) } }
                        }
                    }
                }
            }
        }
        item {
            Group(title = "Saved meals") {
                if (d.meals.isEmpty()) row { ListRow(it, "None yet") }
                d.meals.forEach { m ->
                    row {
                        ListRow(it, m.name, "${fmt(m.parts.sumOf { p -> p.kcal })} kcal", trailing = {
                            IconButton(onClick = { remove("Removed ${m.name}") { x -> x.copy(meals = x.meals.filter { y -> y.id != m.id }) } }) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${m.name}") }
                        })
                    }
                }
            }
        }
        item {
            Group(title = "Favourite foods") {
                if (d.regulars.isEmpty()) row { ListRow(it, "None yet") }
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

/** A dish's width in cm, saved as it's typed. Blank, or a width no dish has (shown as an error), saves none. */
@Composable
private fun WidthField(label: String, cm: Int?, modifier: Modifier, onChange: (Int?) -> Unit) {
    var text by remember { mutableStateOf(cm?.toString().orEmpty()) }
    fun width(t: String) = t.toIntOrNull()?.takeIf { it in Dishes.WIDTHS }
    OutlinedTextField(
        text, { v -> text = digits(v, 2); onChange(width(text)) },
        label = { Text(label) }, suffix = { Text("cm") }, singleLine = true,
        isError = text.isNotEmpty() && width(text) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

@Composable
private fun BackupPage(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = nav.scope
    val set = rememberSaver()
    val s = d.settings
    val stopped = AutoBackup.stopped(s)
    // The two files that may be kept in the app's own storage: the data before the last restore, and data that couldn't be read.
    var files by remember { mutableIntStateOf(0) }
    val before = remember(files) { Store.beforeRestore(ctx).takeIf { it.exists() }?.let { Day.of(it.lastModified()) } }
    val damaged = remember(files) { Store.damaged(ctx).exists() }
    fun backUp() = scope.launch {
        val n = AutoBackup.run(ctx, force = true)
        snack.say(if (n != null) "Backed up" else "Couldn't write to that folder")
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            scope.launch {
                val nd = Store.update(ctx) { it.copy(settings = it.settings.copy(backupUri = u.toString(), lastBackup = null, backupFailedOn = null)) }
                Reminders.reschedule(ctx, nd)
                backUp()
            }
        }
    }
    fun save(u: Uri, text: () -> String) = scope.launch {
        val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(u)!!.use { it.write(text().toByteArray()) } }.isSuccess }
        snack.say(if (ok) "Backup saved" else "Couldn't save the backup")
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) save(u) { Store.export(Store.data.value ?: d) }
    }
    val rescue = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) save(u) { Store.damaged(ctx).readText() }
    }
    val restore = rememberRestore { change ->
        files++
        if (snack.undoable(ctx, "Backup restored", change, long = true)) settle(ctx, Store.load(ctx))
    }
    ScreenScaffold("Backup and restore", onBack = nav.pop, edgeToEdgeBottom = true) {
        if (stopped) item {
            NoticeCard(Notice(Icons.Filled.Backup, "Daily backup stopped", "The folder can't be written to.", "Choose folder") { runCatching { folder.launch(null) } })
        }
        item {
            Group(title = "Automatic") {
                if (s.backupUri == null) {
                    row { ListRow(it, "Back up every day", null, icon = Icons.Filled.Backup, onClick = { runCatching { folder.launch(null) } }) }
                } else {
                    row { ListRow(it, "Daily backup", folderName(s.backupUri), icon = Icons.Filled.Backup, trailing = s.lastBackup?.let { b -> { Text(Day.label(b, today()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) } }) }
                    row { ListRow(it, "Back up now", null, onClick = { backUp() }) }
                    row { ListRow(it, "Change folder", null, onClick = { runCatching { folder.launch(null) } }) }
                    row { ListRow(it, "Turn off", null, onClick = { set.run { x -> x.copy(backupUri = null, backupFailedOn = null) } }) }
                }
            }
        }
        item {
            Group(title = "Files") {
                row { ListRow(it, "Export a backup file", null, onClick = { runCatching { exporter.launch("fittrack-backup-${Day.today()}.json") } }) }
                row { ListRow(it, "Restore from a file", null, onClick = restore) }
                if (before != null) row {
                    ListRow(it, "Undo the last restore", Day.label(before, today()), onClick = {
                        scope.launch {
                            val old = withContext(Dispatchers.IO) { runCatching { readBackup(Store.beforeRestore(ctx).readText()) }.getOrNull() }
                            if (old == null) snack.say("Couldn't read it")
                            else {
                                // Swaps the two, so this can be undone the same way.
                                settle(ctx, Store.restore(ctx, old).after)
                                files++
                                snack.say("Your data is back")
                            }
                        }
                    })
                }
                if (damaged) row { ListRow(it, "Save the damaged file", null, onClick = { runCatching { rescue.launch("fittrack-damaged.json") } }) }
            }
        }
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
            FitCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        key, { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (showKey) "Hide key" else "Show key") } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(model, { model = it.trim() }, label = { Text("Model") }, placeholder = { Text(DEFAULT_MODEL) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(backup, { backup = it.trim() }, label = { Text("Backup model") }, placeholder = { Text(DEFAULT_FALLBACK_MODEL) }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                    Triple("fastest", "Fastest", ""),
                    Triple("fast", "Fast", "Recommended"),
                    Triple("thorough", "Thorough", ""),
                ).forEach { (k, title, sub) ->
                    row { shape ->
                        GroupItem(shape, onClick = { nav.scope.launch { Store.update(ctx) { it.copy(aiSpeed = k) } } }, role = androidx.compose.ui.semantics.Role.RadioButton) {
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            RadioButton(selected = d.aiSpeed == k, onClick = null)
                        }
                    }
                }
            }
        }
        item {
            Group {
                row { ListRow(it, "Get a key", null, trailing = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) }, onClick = { runCatching { uri.openUri("https://aistudio.google.com/apikey") } }) }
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
                Text("Version 2.5.2", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Group(title = "Made with") {
                row { ListRow(it, "free-exercise-db", "Public domain", icon = Icons.Filled.FitnessCenter, trailing = link, onClick = { open("https://github.com/yuhonas/free-exercise-db") }) }
                row { ListRow(it, "Open Food Facts", "Open Database License", icon = Icons.Filled.Restaurant, trailing = link, onClick = { open("https://world.openfoodfacts.org") }) }
                row { ListRow(it, "Newsreader", "SIL Open Font License", icon = Icons.Filled.Palette, trailing = link, onClick = { open("https://github.com/productiontype/Newsreader") }) }
                row { ListRow(it, "Instrument Sans", "SIL Open Font License", icon = Icons.Filled.Palette, trailing = link, onClick = { open("https://github.com/Instrument/instrument-sans") }) }
                row { ListRow(it, "Food list and animations", "Made for this app", icon = Icons.Filled.MonitorWeight) }
            }
        }
        item {
            Group {
                row { ListRow(it, "Source code", null, icon = Icons.Filled.Code, trailing = link, onClick = { open("https://github.com/nikhilnimbalkar1/fit-track") }) }
                row { ListRow(it, "App exits", null, icon = Icons.Filled.History, onClick = { nav.push("settings/exits") }) }
            }
        }
    }
}

/** The last times the app closed and why, with any error it recorded, to copy into a bug report. */
@Composable
private fun ExitsPage(snack: SnackbarHostState) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val exits = remember { Crashes.exits(ctx) }
    val errors = remember { Crashes.errors(ctx).split(Regex("\n(?=\\d{1,2} \\w{3}, \\d{2}:\\d{2}  )")).filter { it.isNotBlank() } }
    ScreenScaffold("App exits", onBack = nav.pop, edgeToEdgeBottom = true) {
        item {
            Group(title = "Recent exits") {
                if (exits.isEmpty()) row { ListRow(it, "None recorded", null, icon = Icons.Filled.History) }
                exits.forEach { e -> row { ListRow(it, e.reason, Crashes.stamp(e.time) + if (e.detail.isNotBlank()) "  ${Crashes.short(e.detail, 28)}" else "", icon = Icons.Filled.History) } }
            }
        }
        if (errors.isNotEmpty()) item {
            Group(title = "Errors") {
                errors.take(5).forEach { e ->
                    val lines = e.trim().lines()
                    row { ListRow(it, Crashes.short(lines.first(), 40), lines.getOrNull(1)?.substringAfterLast('.')?.let { l -> Crashes.short(l, 40) }, icon = Icons.Filled.BugReport) }
                }
            }
        }
        item {
            BigButton("Copy details", {
                val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("FitTrack app exits", Crashes.report(ctx, v)))
                scope.launch { snack.showSnackbar("Copied") }
            }, Modifier.fillMaxWidth().padding(top = 8.dp), icon = Icons.Filled.ContentCopy, tonal = true, height = 56.dp)
        }
    }
}
