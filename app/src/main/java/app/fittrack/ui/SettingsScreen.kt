package app.fittrack.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.fittrack.ai.AiError
import app.fittrack.ai.Gemini
import app.fittrack.data.AppData
import app.fittrack.data.DEFAULT_MODEL
import app.fittrack.data.Day
import app.fittrack.data.Settings
import app.fittrack.data.Store
import app.fittrack.data.dec2
import app.fittrack.data.programWeek
import app.fittrack.system.AutoBackup
import app.fittrack.system.Notify
import app.fittrack.system.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private fun hhmm(min: Int) = String.format(Locale.US, "%d:%02d", min / 60, min % 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = nav.scope
    val uri = LocalUriHandler.current
    val s = d.settings
    val w = d.workout
    var key by remember(d.apiKey) { mutableStateOf(d.apiKey) }
    var model by remember(d.model) { mutableStateOf(d.model) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var notifyTick by remember { mutableIntStateOf(0) }
    val canNotify = remember(notifyTick) { Notify.allowed(ctx) }

    fun set(change: (Settings) -> Settings) {
        scope.launch {
            val nd = Store.update(ctx) { it.copy(settings = change(it.settings)) }
            Reminders.reschedule(ctx, nd)
        }
    }

    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifyTick++ }
    fun remind(change: (Settings) -> Settings) {
        if (!canNotify && Build.VERSION.SDK_INT >= 33) runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        set(change)
    }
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

    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack = nav.pop)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Look")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                THEMES.forEach { t ->
                    val selected = s.theme == t.key
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(t.seed?.let { Color(it) } ?: MaterialTheme.colorScheme.secondaryContainer)
                                .border(BorderStroke(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                                .clickable(role = Role.RadioButton) { set { it.copy(theme = t.key) } }
                                .semantics { contentDescription = t.name + " theme"; this.selected = selected },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = if (t.seed != null) Color.White else MaterialTheme.colorScheme.onSecondaryContainer)
                            else if (t.seed == null) Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Text(t.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            if (s.theme == "dynamic" && Build.VERSION.SDK_INT < 31) Text("Wallpaper colours need Android 12; Ember is used instead.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MODES.forEachIndexed { i, (k, label) ->
                    SegmentedButton(selected = s.mode == k, onClick = { set { it.copy(mode = k) } }, shape = SegmentedButtonDefaults.itemShape(i, MODES.size)) { Text(label) }
                }
            }
            SwitchRow("Pure black in dark mode", "Saves battery on AMOLED screens", s.black) { v -> set { it.copy(black = v) } }

            SectionTitle("Reminders")
            if (!canNotify) {
                Text("Notifications are off for FitTrack, so reminders and the rest-timer alert can't show.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = {
                    if (Build.VERSION.SDK_INT >= 33) runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    else runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Allow notifications") }
            }
            SwitchRow("Meals", "If a meal isn't logged by then", s.remindMeals) { v -> remind { it.copy(remindMeals = v) } }
            if (s.remindMeals) {
                TimeRow("Breakfast", s.breakfastAt) { m -> set { it.copy(breakfastAt = m) } }
                TimeRow("Lunch", s.lunchAt) { m -> set { it.copy(lunchAt = m) } }
                TimeRow("Dinner", s.dinnerAt) { m -> set { it.copy(dinnerAt = m) } }
            }
            SwitchRow("Workout", "If today's isn't done yet", s.remindWorkout) { v -> remind { it.copy(remindWorkout = v) } }
            if (s.remindWorkout) TimeRow("At", s.workoutAt) { m -> set { it.copy(workoutAt = m) } }
            SwitchRow("Water", "Every 2 hours, 10:00–20:00, until you reach your goal", s.remindWater) { v -> remind { it.copy(remindWater = v) } }
            SwitchRow("Weigh-in", "Monday mornings", s.remindWeigh) { v -> remind { it.copy(remindWeigh = v) } }
            SwitchRow("Weekly report", "Sunday evenings", s.remindReport) { v -> remind { it.copy(remindReport = v) } }

            SectionTitle("Workouts")
            SwitchRow(
                "12-week program",
                if (w.programOn) "Week ${programWeek(w, Day.today())} of 12" + if (w.programStart == null) ", starting with your next finished workout" else "" else "Off: the same plan every week",
                w.programOn,
            ) { v -> scope.launch { Store.update(ctx, undoable = true) { it.copy(workout = it.workout.copy(programOn = v)) } } }
            if (w.programOn && w.programStart != null) {
                TextButton(onClick = {
                    scope.launch {
                        Store.update(ctx, undoable = true) { it.copy(workout = it.workout.copy(programStart = Day.today())) }
                        snack.undoable(ctx, "Back to week 1")
                    }
                }) { Text("Start again at week 1") }
            }
            Text("Smallest weight jump", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5, 1.0, 2.0, 2.5).forEach { st ->
                    FilterChip(selected = w.step == st, onClick = { scope.launch { Store.update(ctx) { it.copy(workout = it.workout.copy(step = st)) } } }, label = { Text("${dec2(st)} kg") })
                }
            }

            SectionTitle("Water")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily goal, glasses", modifier = Modifier.weight(1f))
                Stepper("${s.waterGoal}", { set { it.copy(waterGoal = (it.waterGoal - 1).coerceAtLeast(1)) } }, { set { it.copy(waterGoal = (it.waterGoal + 1).coerceAtMost(20)) } }, "water goal", minusEnabled = s.waterGoal > 1)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(200, 250, 300, 500).forEach { ml -> FilterChip(selected = s.glassMl == ml, onClick = { set { it.copy(glassMl = ml) } }, label = { Text("$ml ml glass") }) }
            }

            SectionTitle("Backup")
            Text(
                "Everything stays on this phone. Backups don't include your Gemini key. Uninstalling the app deletes its data, so keep a backup somewhere safe.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (s.backupUri == null) {
                Button(onClick = { runCatching { folder.launch(null) } }, modifier = Modifier.fillMaxWidth()) { Text("Back up every day to a folder") }
            } else {
                val name = Uri.parse(s.backupUri).lastPathSegment?.substringAfterLast(':')?.ifEmpty { null } ?: "your folder"
                Text("Daily backup to \"$name\"" + (s.lastBackup?.let { " · last ${Day.label(it)}" } ?: ""), fontWeight = FontWeight.SemiBold)
                Text("Keeps the last ${AutoBackup.KEEP} days.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { scope.launch { val n = AutoBackup.run(ctx, force = true); snack.say(if (n != null) "Backed up: $n" else "Couldn't write to the folder. Pick it again.") } }, modifier = Modifier.weight(1f)) { Text("Back up now") }
                    OutlinedButton(onClick = { set { it.copy(backupUri = null) } }, modifier = Modifier.weight(1f)) { Text("Turn off") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { exporter.launch("fittrack-backup-${Day.today()}.json") }, modifier = Modifier.weight(1f)) { Text("Export file") }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.weight(1f)) { Text("Restore file") }
            }

            SectionTitle("AI (Gemini)")
            Text(
                "Food photos, estimates and coach tips use Google's Gemini API with your own key. It's kept only on this phone and sent only to Google. Foods from the food list and barcodes don't use it.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                key, { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (showKey) "Hide key" else "Show key") } },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(model, { model = it.trim() }, label = { Text("Model") }, supportingText = { Text("Default: $DEFAULT_MODEL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    scope.launch {
                        Store.update(ctx) { it.copy(apiKey = key, model = model.ifBlank { DEFAULT_MODEL }) }
                        snack.say("Saved")
                    }
                }, modifier = Modifier.weight(1f)) { Text("Save key") }
                OutlinedButton(enabled = key.isNotBlank() && !testing, onClick = {
                    testing = true
                    scope.launch {
                        try {
                            Gemini.ask(d.copy(apiKey = key, model = model.ifBlank { DEFAULT_MODEL }), "Reply with only this JSON: {\"ok\":true}")
                            snack.say("Gemini works")
                        } catch (x: AiError) {
                            snack.say(x.message ?: "Gemini didn't answer")
                        } finally {
                            testing = false
                        }
                    }
                }, modifier = Modifier.weight(1f)) { Text(if (testing) "Testing…" else "Test") }
            }
            TextButton(onClick = { runCatching { uri.openUri("https://aistudio.google.com/apikey") } }) { Text("Get a key at aistudio.google.com") }

            SectionTitle("About")
            Text(
                "FitTrack 1.1. Exercise list: free-exercise-db (public domain). Barcodes: Open Food Facts (Open Database License). The food list and animations are made for this app.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 24.dp),
            )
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
private fun SwitchRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!value) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = value, onCheckedChange = null)
    }
}

@Composable
private fun TimeRow(label: String, min: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Stepper(hhmm(min), { onChange((min - 30 + 1440) % 1440) }, { onChange((min + 30) % 1440) }, "$label time")
    }
}
