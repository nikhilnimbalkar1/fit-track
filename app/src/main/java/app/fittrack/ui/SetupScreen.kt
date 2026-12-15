package app.fittrack.ui

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.PROGRAMS
import app.fittrack.data.Profile
import app.fittrack.data.Store
import app.fittrack.data.Weigh
import app.fittrack.data.applyProgram
import app.fittrack.data.dec2
import app.fittrack.data.fmt
import app.fittrack.data.kg1
import app.fittrack.data.letters
import app.fittrack.data.plan
import app.fittrack.data.planName
import app.fittrack.data.plansOf
import app.fittrack.system.Reminders
import app.fittrack.system.Sounds
import app.fittrack.system.Timers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val STEPS = 7

/** True when there's anything worth keeping: logs, weigh-ins, finished workouts or a name. */
fun hasData(d: AppData) = d.days.isNotEmpty() || d.weights.isNotEmpty() || d.workout.sessions.isNotEmpty() || d.profile.name.isNotBlank()

/**
 * The guided first-time setup: welcome (start fresh or keep data), you, your goal, training plan and days,
 * daily habits, look and sounds, the AI key, and a short tour. Nothing is saved until the last step.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(d: AppData, startStep: Int = 0) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    var step by rememberSaveable { mutableIntStateOf(startStep) }
    val p = d.profile
    val fresh = !hasData(d)
    // The draft, prefilled from what's there.
    var name by rememberSaveable { mutableStateOf(p.name) }
    var sex by rememberSaveable { mutableStateOf(p.sex) }
    var age by rememberSaveable { mutableStateOf(p.age?.toString() ?: "") }
    var height by rememberSaveable { mutableStateOf(if (fresh) "" else kg1(p.heightCm)) }
    var weight by rememberSaveable { mutableStateOf(if (fresh) "" else kg1(d.weights.maxByOrNull { it.day }?.kg ?: p.startKg)) }
    var goal by rememberSaveable { mutableStateOf(if (fresh) "" else kg1(p.goalKg)) }
    var rate by rememberSaveable { mutableStateOf(p.rate) }
    var act by rememberSaveable { mutableStateOf(p.activity) }
    val hasPlans = d.workout.plans != null && letters(d.workout).isNotEmpty() && !fresh
    var program by rememberSaveable { mutableStateOf(if (hasPlans) "keep" else "ab") }
    var days by rememberSaveable { mutableStateOf(listOf(1, 3, 5)) }
    var rotate by rememberSaveable { mutableStateOf(false) }
    var water by rememberSaveable { mutableIntStateOf(d.settings.waterGoal) }
    var remindMeals by rememberSaveable { mutableStateOf(d.settings.remindMeals) }
    var remindWorkout by rememberSaveable { mutableStateOf(d.settings.remindWorkout) }
    var remindWater by rememberSaveable { mutableStateOf(d.settings.remindWater) }
    var remindWeigh by rememberSaveable { mutableStateOf(d.settings.remindWeigh) }
    var theme by rememberSaveable { mutableStateOf(d.settings.theme) }
    var mode by rememberSaveable { mutableStateOf(d.settings.mode) }
    var sounds by rememberSaveable { mutableStateOf(d.settings.sounds) }
    var ticks by rememberSaveable { mutableStateOf(d.settings.ticks) }
    var screenOn by rememberSaveable { mutableStateOf(d.settings.keepScreenOn) }
    var key by rememberSaveable { mutableStateOf(d.apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var wiping by remember { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val profile = Profile(
        name = name.trim().take(40), sex = sex, age = age.toIntOrNull()?.takeIf { it in 13..99 },
        heightCm = height.toDoubleOrNull()?.takeIf { it in 100.0..250.0 } ?: p.heightCm,
        startKg = weight.toDoubleOrNull()?.takeIf { it in 25.0..350.0 } ?: p.startKg,
        goalKg = goal.toDoubleOrNull()?.takeIf { it in 25.0..350.0 } ?: p.goalKg,
        activity = act, rate = rate, ownKcal = p.ownKcal, eatBack = p.eatBack,
    )
    val canNext = when (step) {
        1 -> name.isNotBlank() && sex.isNotEmpty() && height.toDoubleOrNull()?.let { it in 100.0..250.0 } == true
        2 -> weight.toDoubleOrNull()?.let { it in 25.0..350.0 } == true && goal.toDoubleOrNull()?.let { it in 25.0..350.0 } == true
        3 -> program in listOf("keep", "empty") || rotate || days.isNotEmpty()
        else -> true
    }

    fun finish() {
        nav.scope.launch {
            val today = Day.today()
            val nd = Store.update(ctx) { cur ->
                val w = if (program == "keep") cur.workout.let { if (rotate) it.copy(scheduleOn = false) else it }
                else applyProgram(cur.workout, program, if (rotate) null else days)
                val kg = profile.startKg
                cur.copy(
                    profile = if (fresh || cur.weights.isEmpty()) profile.copy(startKg = kg) else profile.copy(startKg = cur.profile.startKg),
                    weights = if (cur.weights.none { it.day == today }) (cur.weights + Weigh(today, kg)).sortedBy { it.day } else cur.weights,
                    workout = w,
                    settings = cur.settings.copy(
                        waterGoal = water, remindMeals = remindMeals, remindWorkout = remindWorkout, remindWater = remindWater, remindWeigh = remindWeigh,
                        theme = theme, mode = mode, sounds = sounds, ticks = ticks, keepScreenOn = screenOn,
                    ),
                    apiKey = key.trim(),
                    setupDone = true,
                )
            }
            Reminders.reschedule(ctx, nd)
            if ((remindMeals || remindWorkout || remindWater || remindWeigh) && Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
            nav.tab(TAB_TODAY)
        }
    }

    BackHandler(enabled = step > 0) { step-- }
    val c = MaterialTheme.colorScheme
    Surface(color = c.surface, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            if (step > 0) {
                Row(Modifier.padding(start = 4.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { step-- }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    LinearProgressIndicator(
                        progress = { step / STEPS.toFloat() }, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                        modifier = Modifier.weight(1f).height(8.dp),
                    )
                    Text("$step of $STEPS", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp))
                }
            }
            AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "setup", modifier = Modifier.weight(1f)) { s ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (s) {
                        0 -> {
                            Spacer(Modifier.height(32.dp))
                            Box(Modifier.size(88.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = c.onPrimaryContainer, modifier = Modifier.size(44.dp))
                            }
                            Text("Welcome to FitTrack", style = MaterialTheme.typography.displaySmall)
                            Text(
                                "Workouts with big, easy controls, and a food log that mostly works without AI. Let's set it up; it takes about a minute, and everything stays on this phone.",
                                style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant,
                            )
                            if (!fresh) {
                                Text("You already have data in the app", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                                Choice("Start fresh", "Delete all logs, workouts, weigh-ins and settings, then set up from scratch", Icons.Filled.DeleteForever, false) { wiping = true }
                                Choice("Keep my data", "Walk through the setup with what's already there", Icons.Filled.Inventory2, false) { step = 1 }
                            }
                        }
                        1 -> {
                            Title("About you", "For your calorie target. Only on this phone.")
                            OutlinedTextField(name, { name = it.take(40) }, label = { Text("Your name") }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth())
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf("m" to "Male", "f" to "Female").forEachIndexed { i, (k, label) ->
                                    SegmentedButton(selected = sex == k, onClick = { sex = k }, shape = SegmentedButtonDefaults.itemShape(i, 2), modifier = Modifier.heightIn(min = 52.dp)) { Text(label) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(age, { age = digits(it, 2) }, label = { Text("Age") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(height, { height = decimal(it, 5) }, label = { Text("Height, cm") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            }
                        }
                        2 -> {
                            Title("Your goal", "We'll work out a daily calorie and protein target.")
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(weight, { weight = decimal(it, 5) }, label = { Text("Weight now, kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                                OutlinedTextField(goal, { goal = decimal(it, 5) }, label = { Text("Goal, kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            }
                            Text("Pace", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PACES.forEach { r -> FilterChip(selected = rate == r, onClick = { rate = r }, label = { Text("${dec2(r)} kg a week") }, modifier = Modifier.heightIn(min = 44.dp)) }
                            }
                            Text("How active you are outside workouts", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ACTIVITY.forEach { (v, label) -> FilterChip(selected = act == v, onClick = { act = v }, label = { Text(label) }, modifier = Modifier.heightIn(min = 44.dp)) }
                            }
                            if (canNext) {
                                val pl = plan(d.copy(profile = profile, weights = emptyList()))
                                FitCard(color = c.primaryContainer) {
                                    Text("Your daily target", style = MaterialTheme.typography.labelLarge, color = c.onPrimaryContainer)
                                    Text("${fmt(pl.kcal)} kcal", style = MaterialTheme.typography.displaySmall, color = c.onPrimaryContainer)
                                    Text("Protein ${pl.prot} g · Carbs ${pl.carb} g · Fat ${pl.fat} g", style = MaterialTheme.typography.bodyMedium, color = c.onPrimaryContainer)
                                }
                            }
                        }
                        3 -> {
                            Title("Your training", "Pick a plan. You can rename, change or delete any workout later in Plan.")
                            if (hasPlans) Choice("Keep my workouts", plansOf(d.workout).joinToString(", ") { planName(it) }, Icons.Filled.Inventory2, program == "keep") { program = "keep" }
                            PROGRAMS.forEach { pr -> Choice(pr.name, pr.about, Icons.Filled.FitnessCenter, program == pr.key) { program = pr.key } }
                            if (program != "empty" && program != "keep") {
                                Text("Training days", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    (1..7).forEach { dow ->
                                        FilterChip(
                                            selected = !rotate && dow in days, enabled = !rotate,
                                            onClick = { days = if (dow in days) days - dow else (days + dow).sorted() },
                                            label = { Text(DayOfWeek.of(dow).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) },
                                            modifier = Modifier.heightIn(min = 44.dp),
                                        )
                                    }
                                }
                                SwitchRow("Every day instead", "No rest days: the workouts take turns daily", rotate) { rotate = it }
                            }
                        }
                        4 -> {
                            Title("Daily habits", "Reminders stay quiet if you've already done the thing.")
                            FitCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Water goal", style = MaterialTheme.typography.titleMedium)
                                        Text("${dec2(water * d.settings.glassMl / 1000.0)} L a day", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                                    }
                                    Stepper("$water", { water = (water - 1).coerceAtLeast(1) }, { water = (water + 1).coerceAtMost(20) }, "glasses", minusEnabled = water > 1)
                                }
                            }
                            SwitchRow("Meal reminders", "Breakfast, lunch and dinner", remindMeals) { remindMeals = it }
                            SwitchRow("Workout reminder", "In the evening on training days", remindWorkout) { remindWorkout = it }
                            SwitchRow("Water reminders", "Every few hours while you're behind", remindWater) { remindWater = it }
                            SwitchRow("Monday weigh-in", "A nudge to step on the scale", remindWeigh) { remindWeigh = it }
                        }
                        5 -> {
                            Title("Look and sound", "Change any of this later in Settings.")
                            Text("Colours", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                THEMES.forEach { t -> FilterChip(selected = theme == t.key, onClick = { theme = t.key }, label = { Text(t.name) }, modifier = Modifier.heightIn(min = 44.dp)) }
                            }
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                MODES.forEachIndexed { i, (k, label) -> SegmentedButton(selected = mode == k, onClick = { mode = k }, shape = SegmentedButtonDefaults.itemShape(i, MODES.size), modifier = Modifier.heightIn(min = 52.dp)) { Text(label) } }
                            }
                            SwitchRow("Sounds", "Clicks, 3-2-1 beeps and a chime for each set", sounds) { sounds = it; Sounds.on = it; if (it) Sounds.click() }
                            SwitchRow("Clock ticking", "A soft tick each second while a timer runs", ticks) { ticks = it; Sounds.ticks = it; Sounds.tick() }
                            SwitchRow("Keep screen on", "While a set, rest or finisher timer runs", screenOn) { screenOn = it }
                        }
                        6 -> {
                            Title("AI help (optional)", "Gemini estimates calories from a photo or a description, and gives coach tips. The food list and barcodes work without it.")
                            OutlinedTextField(
                                key, { key = it.trim() }, label = { Text("Gemini API key") }, singleLine = true,
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (showKey) "Hide key" else "Show key") } },
                                supportingText = { Text(if (key.isNotBlank()) "Kept only on this phone, sent only to Google" else "Free from aistudio.google.com/apikey. You can add it later in Settings.") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (key.isNotBlank()) TextButton(onClick = { key = "" }) { Text("Remove the key") }
                        }
                        else -> {
                            Title("You're set", "Three things to know:")
                            Tip(Icons.Filled.Home, "Today", "Calories left, today's workout and quick buttons to log food, an activity or your weight.")
                            Tip(Icons.Filled.PlayArrow, "Workout", "Up next has big buttons and the timers. Tap ▶ on any exercise to do it now, in any order. Change swaps today's workout.")
                            Tip(Icons.Filled.Restaurant, "Food", "Type, say, photograph or scan what you ate. Star a food to keep it in Favourites.")
                            if (key.isNotBlank()) Tip(Icons.Filled.AutoAwesome, "AI", "Photo estimates are on. Settings → AI assistant has a speed choice.")
                        }
                    }
                }
            }
            if (step > 0 || fresh) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (step == 6 && key.isBlank()) BigButton("Skip", { step++ }, Modifier.weight(1f), tonal = true)
                    BigButton(
                        when (step) { 0 -> "Let's go"; STEPS -> "Start using FitTrack"; else -> "Next" },
                        { if (step == STEPS) finish() else step++ },
                        Modifier.weight(1f),
                        icon = if (step == STEPS) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.ArrowForward,
                        enabled = canNext,
                    )
                }
            }
        }
    }
    if (wiping) {
        AlertDialog(
            onDismissRequest = { wiping = false },
            title = { Text("Delete everything?") },
            text = { Text("All food logs, workouts, weigh-ins and settings on this phone are deleted, and this can't be undone. Backup files in your backup folder aren't touched. Your Gemini key stays; you can remove it in a later step.") },
            confirmButton = {
                TextButton(onClick = {
                    wiping = false
                    nav.scope.launch {
                        Timers.cancel(ctx, Timers.REST)
                        Timers.cancel(ctx, Timers.FINISHER)
                        Store.reset(ctx)
                        Reminders.reschedule(ctx, AppData())
                        name = ""; sex = ""; age = ""; height = ""; weight = ""; goal = ""; program = "ab"
                        step = 1
                    }
                }) { Text("Delete everything") }
            },
            dismissButton = { TextButton(onClick = { wiping = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Title(title: String, sub: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(sub, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A big card to choose; the chosen one is outlined. */
@Composable
private fun Choice(title: String, sub: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FitCard(onClick = onClick, color = if (selected) c.primaryContainer else c.surfaceContainer, border = if (selected) BorderStroke(2.dp, c.primary) else null, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) IconBadge(icon, tint = c.onPrimary, background = c.primary) else IconBadge(icon)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) c.onPrimaryContainer else c.onSurface)
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = if (selected) c.onPrimaryContainer else c.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = "Chosen", tint = c.onPrimaryContainer)
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Group { row { SwitchItem(it, title, sub, on, onChange = onChange) } }
}

@Composable
private fun Tip(icon: ImageVector, title: String, text: String) {
    FitCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.Top) {
            IconBadge(icon)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.width(0.dp))
}
