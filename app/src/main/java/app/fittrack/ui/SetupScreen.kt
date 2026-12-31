package app.fittrack.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fittrack.data.StoreProblem
import app.fittrack.system.Notify
import app.fittrack.data.withProgram
import app.fittrack.data.withKit
import app.fittrack.data.setupDraft
import app.fittrack.data.profile
import app.fittrack.data.prefill
import app.fittrack.data.goalWay
import app.fittrack.data.hasWorkouts
import app.fittrack.data.hasData
import app.fittrack.data.applySetup
import app.fittrack.data.SetupDraft
import app.fittrack.data.Ranges
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.unit.sp
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.PROGRAMS
import androidx.compose.material.icons.filled.Add
import app.fittrack.data.Store
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.plan
import app.fittrack.system.Reminders
import app.fittrack.system.Sounds
import kotlinx.coroutines.launch

private const val STEPS = 7

/**
 * The guided setup: welcome (start fresh, keep the data or restore a backup), you, your goal, training plan and days, daily
 * habits, look and sounds, and the AI key. Nothing is saved until the last step. The first time, what's filled in is kept
 * when the app closes; opened from Settings it has [onClose] and leaves everything as it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(d: AppData, snack: SnackbarHostState? = null, startStep: Int? = null, onClose: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val fresh = !hasData(d)
    val start = remember { (if (onClose == null) setupDraft(d) else prefill(d)).let { if (startStep == null) it else it.copy(step = startStep) } }
    var s by rememberSaveable(stateSaver = jsonSaver<SetupDraft>()) { mutableStateOf(start) }
    val step = s.step
    var tried by rememberSaveable(step) { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var wiping by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val damaged = Store.problem.collectAsStateWithLifecycle().value == StoreProblem.Damaged
    val restore = rememberRestore { change ->
        nav.tab(TAB_TODAY)
        if (fresh) snack?.say("Backup restored")
        else if (snack?.undoable(ctx, "Backup restored", change, long = true) == true) settle(ctx, Store.load(ctx))
    }

    // The first time there's nothing to go back to, so what's filled in is kept if the app closes halfway.
    fun keep() {
        if (onClose == null) nav.scope.launch { Store.update(ctx) { if (it.setupDone) it else it.copy(setup = s) } }
    }
    LaunchedEffect(step) { if (step > 0) keep() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (step > 0) keep() }

    val profile = s.profile(d.profile)
    val canNext = when (step) {
        1 -> s.name.isNotBlank() && s.sex.isNotEmpty() && inRange(s.age, Ranges.AGE, optional = true) && inRange(s.height, Ranges.HEIGHT)
        2 -> inRange(s.weight, Ranges.KG) && inRange(s.goal, Ranges.KG)
        3 -> !s.readyMade || s.everyDay || s.days.isNotEmpty()
        else -> true
    }

    fun finish() {
        // Asked while this page is still there to get the answer.
        if ((s.remindMeals || s.remindWorkout || s.remindWater || s.remindWeigh) && Build.VERSION.SDK_INT >= 33 && !Notify.allowed(ctx)) {
            runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
        nav.scope.launch {
            val x = Store.change(ctx) { applySetup(it, s, Day.today()) }
            nav.tab(TAB_TODAY)
            // A new plan ends the timers of the one before.
            if (x.after.workout != x.before.workout) settle(ctx, x.after) else Reminders.reschedule(ctx, x.after)
            if (!fresh && snack?.undoable(ctx, "Saved", x, long = true) == true) settle(ctx, Store.load(ctx))
        }
    }

    fun next() {
        if (!canNext) tried = true
        else if (step == STEPS) finish()
        else s = s.copy(step = step + 1)
    }

    /** Out of the setup with everything as it was. */
    fun leave() {
        Sounds.on = d.settings.sounds
        Sounds.ticks = d.settings.ticks
        if (onClose != null) onClose() else nav.scope.launch { Store.update(ctx) { it.copy(setupDone = true, setup = null) } }
    }
    val canLeave = onClose != null || !fresh
    val close = { if (s.copy(step = 0) != prefill(d)) leaving = true else leave() }

    BackHandler(enabled = step > 0) { s = s.copy(step = step - 1) }
    val c = MaterialTheme.colorScheme
    val low = lowScreen()
    Surface(color = c.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            if (step > 0 || canLeave) {
                Row(Modifier.padding(horizontal = 4.dp).padding(top = if (low) 0.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (step > 0) {
                        IconButton(onClick = { s = s.copy(step = step - 1) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                        LinearProgressIndicator(
                            progress = { step / STEPS.toFloat() }, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                            modifier = Modifier.weight(1f).height(8.dp),
                        )
                        Text("$step of $STEPS", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp))
                    } else Spacer(Modifier.weight(1f))
                    if (canLeave) IconButton(onClick = close) { Icon(Icons.Filled.Close, contentDescription = "Leave the setup") }
                }
            }
            AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "setup", modifier = Modifier.weight(1f)) { at ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (at) {
                        0 -> {
                            if (!low) {
                                Spacer(Modifier.height(if (canLeave) 8.dp else 32.dp))
                                BigIcon(Icons.Filled.FitnessCenter)
                            }
                            BigTitle("Welcome to FitTrack")
                            if (damaged) NoticeCard(damagedNotice(restore))
                            if (!fresh) {
                                Text("You already have data in the app", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                                Choice("Keep my data", null, Icons.Filled.Inventory2, false) { s = s.copy(step = 1) }
                                Choice("Start fresh", "Deletes all data", Icons.Filled.DeleteForever, false) { wiping = true }
                            }
                            if (!damaged) Choice("Restore a backup", null, Icons.Filled.SettingsBackupRestore, false, restore)
                        }
                        1 -> {
                            Title("About you")
                            OutlinedTextField(
                                s.name, { s = s.copy(name = it.take(40)) }, label = { Text("Your name") }, singleLine = true, isError = tried && s.name.isBlank(),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth(),
                            )
                            Column {
                                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                    listOf("m" to "Male", "f" to "Female").forEachIndexed { i, (k, label) ->
                                        SegmentedButton(selected = s.sex == k, onClick = { s = s.copy(sex = k) }, shape = SegmentedButtonDefaults.itemShape(i, 2), modifier = Modifier.heightIn(min = 52.dp)) { Fit(label) }
                                    }
                                }
                                if (tried && s.sex.isEmpty()) Wrong("Choose one")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                NumberField("Age", s.age, { s = s.copy(age = it) }, Ranges.AGE, "", Modifier.weight(1f), whole = true, optional = true, tried = tried)
                                NumberField("Height, cm", s.height, { s = s.copy(height = it) }, Ranges.HEIGHT, "cm", Modifier.weight(1f), tried = tried)
                            }
                        }
                        2 -> {
                            Title("Your goal")
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                NumberField("Weight now, kg", s.weight, { s = s.copy(weight = it) }, Ranges.KG, "kg", Modifier.weight(1f), tried = tried)
                                NumberField("Goal, kg", s.goal, { s = s.copy(goal = it) }, Ranges.KG, "kg", Modifier.weight(1f), tried = tried)
                            }
                            if (inRange(s.weight, Ranges.KG) && inRange(s.goal, Ranges.KG)) PaceChips(goalWay(profile, profile.startKg), profile) { s = s.copy(rate = it) }
                            Text("Activity outside workouts", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ACTIVITY.forEach { (v, label) -> FilterChip(selected = s.activity == v, onClick = { s = s.copy(activity = v) }, label = { Text(label) }, modifier = Modifier.heightIn(min = 44.dp)) }
                            }
                            if (inRange(s.weight, Ranges.KG) && inRange(s.goal, Ranges.KG)) {
                                val pl = plan(d.copy(profile = profile, weights = emptyList()))
                                FitCard(color = c.primaryContainer) {
                                    Text("Your daily target", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryContainer)
                                    Text("${fmt(pl.kcal)} kcal", style = MaterialTheme.typography.displaySmall, color = c.onPrimaryContainer)
                                    Stats(listOf("${pl.prot} g" to "protein", "${pl.carb} g" to "carbs", "${pl.fat} g" to "fat"), Modifier.padding(top = 8.dp), color = c.onPrimaryContainer, soft = c.onPrimaryContainer)
                                }
                            }
                        }
                        3 -> {
                            Title("Your training")
                            if (hasWorkouts(d)) Choice("Keep my workouts", null, Icons.Filled.Inventory2, s.program == SetupDraft.KEEP) { s = s.copy(program = SetupDraft.KEEP) }
                            Text("What can you train with?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                            KitChips(s.kit, { s = s.withKit(it) })
                            PROGRAMS.filter { it.kit == s.kit }.forEach { pr -> ProgramCard(pr, s.program == pr.key) { s = s.withProgram(pr) } }
                            Choice("I'll build my own", null, Icons.Filled.Add, s.program == SetupDraft.EMPTY) { s = s.copy(program = SetupDraft.EMPTY) }
                            if (s.readyMade) {
                                Text("Training days", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                                DayChips(s.days, { s = s.copy(days = it) }, enabled = !s.everyDay)
                                if (tried && !canNext) Wrong("Choose at least one day")
                                SwitchRow("Every day instead", s.everyDay) { s = s.copy(everyDay = it) }
                            }
                        }
                        4 -> {
                            Title("Daily habits")
                            FitCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Water goal", style = MaterialTheme.typography.titleMedium)
                                        Text("${dec2(s.water * d.settings.glassMl / 1000.0)} L a day", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                                    }
                                    Stepper(
                                        "${s.water}", { s = s.copy(water = (s.water - 1).coerceAtLeast(1)) }, { s = s.copy(water = (s.water + 1).coerceAtMost(20)) }, "glasses",
                                        minusEnabled = s.water > 1, plusEnabled = s.water < 20, typed = Typed(Ranges.WATER, "glasses", whole = true) { s = s.copy(water = it.toInt()) },
                                    )
                                }
                            }
                            Group {
                                row { SwitchItem(it, "Meal reminders", null, s.remindMeals) { v -> s = s.copy(remindMeals = v) } }
                                row { SwitchItem(it, "Workout reminder", null, s.remindWorkout) { v -> s = s.copy(remindWorkout = v) } }
                                row { SwitchItem(it, "Water reminders", null, s.remindWater) { v -> s = s.copy(remindWater = v) } }
                                row { SwitchItem(it, "Monday weigh-in", null, s.remindWeigh) { v -> s = s.copy(remindWeigh = v) } }
                            }
                        }
                        5 -> {
                            Title("Look and sound")
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                MODES.forEachIndexed { i, (k, label) -> SegmentedButton(selected = s.mode == k, onClick = { s = s.copy(mode = k) }, shape = SegmentedButtonDefaults.itemShape(i, MODES.size), modifier = Modifier.heightIn(min = 52.dp)) { Fit(label) } }
                            }
                            Group {
                                row { SwitchItem(it, "Sounds", null, s.sounds) { v -> s = s.copy(sounds = v); Sounds.on = v; if (v) Sounds.click() } }
                                row { SwitchItem(it, "Clock ticking", null, s.ticks) { v -> s = s.copy(ticks = v); Sounds.ticks = v; Sounds.tick() } }
                                row { SwitchItem(it, "Keep screen on", null, s.keepScreenOn) { v -> s = s.copy(keepScreenOn = v) } }
                            }
                        }
                        6 -> {
                            Title("Gemini key (optional)")
                            OutlinedTextField(
                                s.key, { s = s.copy(key = it.trim()) }, label = { Text("Gemini API key") }, singleLine = true,
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (showKey) "Hide key" else "Show key") } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (s.key.isNotBlank()) TextButton(onClick = { s = s.copy(key = "") }) { Text("Remove the key") }
                        }
                        else -> {
                            if (!low) {
                                Spacer(Modifier.height(32.dp))
                                BigIcon(Icons.Filled.CheckCircle)
                            }
                            BigTitle("You're set")
                        }
                    }
                }
            }
            if (step > 0 || fresh) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (low) 8.dp else 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val tall = if (low) 48.dp else 64.dp
                    if (step == 6 && s.key.isBlank()) BigButton("Skip", ::next, Modifier.weight(1f), tonal = true, height = tall)
                    BigButton(
                        when {
                            step == 0 -> "Let's go"
                            step < STEPS -> "Next"
                            onClose == null -> "Start using FitTrack"
                            else -> "Save"
                        },
                        ::next, Modifier.weight(1f), icon = if (step == STEPS) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.ArrowForward, height = tall,
                    )
                }
            }
        }
    }
    if (wiping) {
        AlertDialog(
            onDismissRequest = { wiping = false },
            title = { Text("Delete everything?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    wiping = false
                    nav.scope.launch {
                        Store.reset(ctx)
                        val now = Store.load(ctx)
                        settle(ctx, now)
                        s = prefill(now).copy(step = 1)
                    }
                }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { wiping = false }) { Text("Cancel") } },
        )
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("Leave the setup?") },
            text = { Text("Your changes aren't saved.") },
            confirmButton = { TextButton(onClick = { leaving = false; leave() }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text("Stay") } },
        )
    }
}

@Composable
private fun BigIcon(icon: ImageVector) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(88.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(44.dp))
    }
}

@Composable
private fun BigTitle(title: String) = Tight { Text(title, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 40.sp, lineHeight = 46.sp)) }

/** What's still missing, under the choice it belongs to. */
@Composable
private fun Wrong(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 16.dp, top = 4.dp))

@Composable
private fun Title(title: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
}

/** A big card to choose; the chosen one is outlined. */
@Composable
private fun Choice(title: String, sub: String?, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FitCard(onClick = onClick, color = if (selected) c.primaryContainer else c.surfaceContainer, border = if (selected) BorderStroke(2.dp, c.primary) else null, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) IconBadge(icon, tint = c.onPrimary, background = c.primary) else IconBadge(icon)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) c.onPrimaryContainer else c.onSurface)
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = if (selected) c.onPrimaryContainer else c.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = c.onPrimaryContainer)
        }
    }
}

@Composable
private fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Group { row { SwitchItem(it, title, null, on, onChange = onChange) } }
}

