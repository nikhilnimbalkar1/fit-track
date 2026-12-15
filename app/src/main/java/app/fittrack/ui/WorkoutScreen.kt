package app.fittrack.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.fittrack.anim.Anim
import app.fittrack.anim.ExerciseAnimation
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.FINISHERS
import app.fittrack.data.Finisher
import app.fittrack.data.Lift
import app.fittrack.data.Next
import app.fittrack.data.Progress
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Store
import app.fittrack.data.WARM
import app.fittrack.data.WorkoutState
import app.fittrack.data.addCustom
import app.fittrack.data.anyDone
import app.fittrack.data.applySuggestion
import app.fittrack.data.baseIdOf
import app.fittrack.data.blocks
import app.fittrack.data.defaultSet
import app.fittrack.data.dismissSuggestion
import app.fittrack.data.editSet
import app.fittrack.data.finishWorkout
import app.fittrack.data.kg1
import app.fittrack.data.letterOn
import app.fittrack.data.letters
import app.fittrack.data.liftLogs
import app.fittrack.data.liftsOf
import app.fittrack.data.newRecords
import app.fittrack.data.nextLabel
import app.fittrack.data.nextLetter
import app.fittrack.data.nextUp
import app.fittrack.data.phaseOn
import app.fittrack.data.progressOf
import app.fittrack.data.removeCustom
import app.fittrack.data.restAfter
import app.fittrack.data.roundKg
import app.fittrack.data.setFinisherDone
import app.fittrack.data.setKg
import app.fittrack.data.setRounds
import app.fittrack.data.setsDone
import app.fittrack.data.skip
import app.fittrack.data.swapLift
import app.fittrack.data.startSet
import app.fittrack.data.mmss
import app.fittrack.data.workSeconds
import app.fittrack.data.tick
import app.fittrack.data.tickSetsTo
import app.fittrack.data.todayLetter
import app.fittrack.data.toggleSkip
import app.fittrack.data.toggleWarm
import app.fittrack.data.untickFrom
import app.fittrack.system.Timers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private fun clock(ms: Long): String {
    val s = ((ms + 999) / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

/** "12 × 10" — kg × reps; bodyweight sets show reps only. */
fun setText(s: SetLog) = if (s.kg > 0) "${kg1(s.kg)} × ${s.reps}" else "${s.reps} reps"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(d: AppData, snack: SnackbarHostState) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val anims = rememberAnims()
    val today = Day.today()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val day = Day.add(today, offset.toLong())
    val w = d.workout
    val letter = letterOn(w, day, today)
    var addFor by remember { mutableStateOf<String?>(null) }
    var confirmFinish by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Pair<Lift, Int>?>(null) }
    var sessionDetail by remember { mutableStateOf<Session?>(null) }
    var askedNotify by remember { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun change(message: String = "", f: (AppData) -> AppData) {
        scope.launch {
            Store.update(ctx, undoable = true, change = f)
            if (message.isNotEmpty()) snack.undoable(ctx, message)
        }
    }
    fun changeW(message: String = "", f: (WorkoutState) -> WorkoutState) = change(message) { it.copy(workout = f(it.workout)) }

    fun askNotifications() {
        if (askedNotify || Build.VERSION.SDK_INT < 33) return
        askedNotify = true
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    fun startRest(seconds: Int, label: String) {
        val end = System.currentTimeMillis() + seconds * 1000L
        askNotifications()
        Timers.start(ctx, Timers.REST, end, "Resting", "Rest's over", label)
        scope.launch { Store.update(ctx) { it.copy(workout = it.workout.copy(restEnd = end, restLabel = label)) } }
    }
    fun stopRest() {
        Timers.cancel(ctx, Timers.REST)
        scope.launch { Store.update(ctx) { it.copy(workout = it.workout.copy(restEnd = null)) } }
    }

    ScreenScaffold(
        "Workout",
        actions = {
            IconButton(onClick = { nav.push("library") }) { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Exercise library") }
            ProfileAction(d)
        },
    ) {
        item {
            val days = (0..13).map { Day.add(today, it.toLong()) }
            DateStrip(days, day, today, onPick = { offset = Day.between(today, it).toInt() }, badge = { letterOn(w, it, today) ?: "✓" })
        }
        if (letter == null) {
            val s = w.sessions.lastOrNull { it.day == today }
            item { DoneCard(s, letterOn(w, Day.add(today, 1), today) ?: "A", onTomorrow = { offset = 1 }) }
        } else {
            val p = progressOf(w, letter)
            val lifts = liftsOf(w, letter, day)
            val next = nextUp(w, letter, day)
            val fin = FINISHERS[letter]
            val isToday = offset == 0 || letter == todayLetter(w, today)
            val phase = phaseOn(w, day)
            item {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                    val total = lifts.sumOf { it.sets }
                    val done = lifts.sumOf { minOf(setsDone(p, it), it.sets) }
                    Text("Workout $letter", style = MaterialTheme.typography.headlineSmall)
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (phase != null) Pill("Week ${phase.week} · ${phase.name}", if (phase.deload) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer, if (phase.deload) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer)
                        Pill("$done / $total sets")
                    }
                    if (phase != null && (phase.deload || phase.build || phase.strength)) Text(phase.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    if (!isToday) {
                        Text("Ticking anything here makes this today's workout, and the plan after it moves along.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            item {
                UpNext(
                    w, letter, next, anims, d.settings.timeSets,
                    onDone = { log ->
                        val after = tick(w, letter, today, log)
                        val label = nextLabel(nextUp(after, letter, today))
                        if (next is Next.Lifting) {
                            val rest = restAfter(p, next)
                            if (rest > 0) startRest(rest, label)
                        }
                        changeW { tick(it, letter, today, log) }
                    },
                    onSkip = { changeW("Skipped") { skip(it, letter, today) } },
                    onFinish = { confirmFinish = letter },
                    onMoreRest = { w.restEnd?.let { e -> startRest(((e - System.currentTimeMillis()) / 1000 + 30).toInt().coerceAtLeast(30), w.restLabel) } },
                    onStopRest = { stopRest() },
                    onHowTo = { id -> nav.push("ex/$id") },
                    onStartSet = { askNotifications(); changeW { startSet(it) } },
                    onCancelSet = { changeW { it.copy(setStart = null) } },
                )
            }
            item { Header("Warm-up", action = "${p.warm.size} of ${WARM.size} done") }
            item {
                Group {
                    WARM.forEach { wu ->
                        row { shape ->
                            val done = wu.id in p.warm
                            GroupItem(shape, onClick = { changeW { toggleWarm(it, letter, wu.id, today) } }, role = androidx.compose.ui.semantics.Role.Checkbox) {
                                Checkbox(checked = done, onCheckedChange = null)
                                Text(wu.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 8.dp), textDecoration = if (wu.id in p.skipped) TextDecoration.LineThrough else null)
                                Text(wu.amount, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (wu.ex != null) IconButton(onClick = { nav.push("ex/${wu.ex}") }) { Icon(Icons.Filled.Info, contentDescription = "How to do ${wu.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                else Spacer(Modifier.width(48.dp))
                            }
                        }
                    }
                }
            }
            item { Header("Exercises", action = "Add", onAction = { addFor = letter }) }
            blocks(lifts).forEach { block ->
                if (block.size > 1) {
                    item(key = "g-" + block.first().id) {
                        Text(
                            "${block.first().group}: one set of each in turn, then rest",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                items(block, key = { it.id }) { lift ->
                    val base = baseIdOf(lift.id)
                    LiftCard(
                        lift = lift,
                        anim = lift.anim?.let { anims[it] },
                        logs = p.logs[lift.id].orEmpty(),
                        done = setsDone(p, lift),
                        skipped = lift.id in p.skipped,
                        current = next is Next.Lifting && next.lift.id == lift.id,
                        suggest = w.suggest[lift.id],
                        swapped = lift.id != base,
                        step = w.step,
                        onSet = { k -> if (k <= setsDone(p, lift)) editing = lift to k else changeW { tickSetsTo(it, letter, lift, k, today) } },
                        onKg = { kg -> changeW { setKg(it, lift.id, kg) } },
                        onSkip = { changeW { toggleSkip(it, letter, lift.id, today) } },
                        onUseSuggestion = { changeW("${lift.name}: ${kg1(w.suggest[lift.id] ?: lift.kg)} kg from now on") { applySuggestion(it, lift.id) } },
                        onDismissSuggestion = { changeW { dismissSuggestion(it, lift.id) } },
                        onHowTo = lift.ex?.let { id -> { nav.push("ex/$id") } },
                        onSwap = if (lift.custom) null else ({ nav.push("library/swap/$base/${seg(lift.name)}") }),
                        onUnswap = if (lift.id != base) ({ changeW("Back to the plan's exercise") { swapLift(it, base, null) } }) else null,
                        onDelete = if (lift.custom) ({ changeW("Removed ${lift.name}") { removeCustom(it, letter, lift.id) } }) else null,
                    )
                }
            }
            if (fin != null) {
                item {
                    FinisherCard(
                        fin, p, w.finisherEnd, anims,
                        onStart = {
                            val end = System.currentTimeMillis() + fin.minutes * 60_000L
                            askNotifications()
                            Timers.start(ctx, Timers.FINISHER, end, "Finisher", "Finisher's done", "Log how many rounds you did.")
                            changeW { it.copy(finisherEnd = end) }
                        },
                        onStop = { Timers.cancel(ctx, Timers.FINISHER); changeW { it.copy(finisherEnd = null) } },
                        onRounds = { n -> changeW { setRounds(it, letter, n, today) } },
                        onDone = { v -> changeW { setFinisherDone(it, letter, v, today) } },
                        onHowTo = { id -> nav.push("ex/$id") },
                    )
                }
            }
            item {
                BigButton("Finish workout $letter", { confirmFinish = letter }, Modifier.padding(top = 8.dp), icon = Icons.Filled.Check, enabled = anyDone(p))
            }
        }
        val recent = w.sessions.takeLast(6).reversed()
        if (recent.isNotEmpty()) {
            item { Header("Done lately") }
            item {
                Group {
                    recent.forEach { s ->
                        row {
                            ListRow(
                                it, "Workout ${s.letter} · ${Day.label(s.day, today)}", "${s.sets} sets · ${s.minutes} min" + if (s.rounds > 0) " · ${s.rounds} finisher rounds" else "",
                                icon = Icons.Filled.CheckCircle, iconTint = MaterialTheme.colorScheme.onPrimaryContainer, iconBg = MaterialTheme.colorScheme.primaryContainer,
                                onClick = { sessionDetail = s },
                            )
                        }
                    }
                }
            }
        }
    }

    addFor?.let { start ->
        AddExerciseDialog(
            w, start, onDismiss = { addFor = null },
            onLibrary = { l -> addFor = null; nav.push("library/add/$l") },
        ) { l, name, sets, reps, kg ->
            addFor = null
            changeW("Added $name to workout $l") { addCustom(it, l, name, sets, reps, kg) }
        }
    }
    editing?.let { (lift, k) ->
        val l = letter ?: return@let
        val cur = progressOf(w, l).logs[lift.id]?.getOrNull(k - 1) ?: defaultSet(w, l, lift, k)
        SetDialog(
            title = "${lift.name} · set $k", start = cur, step = w.step,
            onDismiss = { editing = null },
            onSave = { s -> editing = null; changeW { editSet(it, l, lift, k, s, today) } },
            onUntick = { editing = null; changeW { untickFrom(it, l, lift, k, today) } },
        )
    }
    sessionDetail?.let { s -> SessionDialog(s, today) { sessionDetail = null } }
    confirmFinish?.let { l ->
        val nextL = letters(w).let { ls -> ls[(ls.indexOf(l).coerceAtLeast(0) + 1) % ls.size] }
        AlertDialog(
            onDismissRequest = { confirmFinish = null },
            title = { Text("Finish workout $l?") },
            text = { Text("It's saved, added to today's calories as a workout, and tomorrow moves on to workout $nextL.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = null
                    offset = 0
                    val records = newRecords(w.sessions, liftLogs(w, l, today))
                    Timers.cancel(ctx, Timers.REST)
                    Timers.cancel(ctx, Timers.FINISHER)
                    change("Workout $l done" + if (records.isNotEmpty()) " · New best: " + records.joinToString(", ") else "") { finishWorkout(it, l, today) }
                }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = null }) { Text("Not yet") } },
        )
    }
}

@Composable
fun AnimBox(anim: Anim?, modifier: Modifier = Modifier, still: Float? = null, background: Color = MaterialTheme.colorScheme.surfaceContainerLowest) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(background)) {
        if (anim != null) ExerciseAnimation(anim, background, Modifier.fillMaxSize().padding(4.dp), still = still)
    }
}

@Composable
private fun UpNext(
    w: WorkoutState, letter: String, next: Next, anims: Map<String, Anim>, timeSets: Boolean,
    onDone: (SetLog?) -> Unit, onSkip: () -> Unit, onFinish: () -> Unit, onMoreRest: () -> Unit, onStopRest: () -> Unit, onHowTo: (String) -> Unit,
    onStartSet: () -> Unit, onCancelSet: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val restEnd = w.restEnd ?: 0L
    val setStart = w.setStart
    LaunchedEffect(restEnd, setStart) {
        while (System.currentTimeMillis() < restEnd || setStart != null) {
            now = System.currentTimeMillis()
            delay(200)
        }
        now = System.currentTimeMillis()
    }
    val resting = restEnd > now
    val timing = setStart != null && next is Next.Lifting
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    val anim = when (next) {
        is Next.WarmUp -> next.warm.anim
        is Next.Lifting -> next.lift.anim
        is Next.Fin -> next.finisher.parts.firstOrNull()?.anim
        Next.Done -> null
    }?.let { anims[it] }
    val exId = when (next) {
        is Next.WarmUp -> next.warm.ex
        is Next.Lifting -> next.lift.ex
        else -> null
    }
    var log by remember(next) { mutableStateOf((next as? Next.Lifting)?.let { defaultSet(w, letter, it.lift, it.setNo) }) }
    val quiet = ButtonDefaults.textButtonColors(contentColor = on)
    FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
        if (resting) {
            Text("REST", style = MaterialTheme.typography.titleSmall, color = on)
            Text(clock(restEnd - now), style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 84.sp), color = on)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("+30 s", onMoreRest, Modifier.weight(1f), tonal = true, height = 56.dp)
                BigButton("Skip rest", onStopRest, Modifier.weight(1f), tonal = true, height = 56.dp)
            }
            Spacer(Modifier.height(16.dp))
            Text("THEN", style = MaterialTheme.typography.titleSmall, color = on)
        } else {
            Text(if (timing) "SET IN PROGRESS" else "UP NEXT", style = MaterialTheme.typography.titleSmall, color = on)
        }
        val (title, sub, note) = when (next) {
            is Next.WarmUp -> Triple(next.warm.name, "Warm-up · ${next.warm.amount}", "")
            is Next.Lifting -> Triple(
                next.lift.name,
                "Set ${next.setNo} of ${next.lift.sets} · ${next.lift.reps} reps",
                next.partner?.let { "${next.lift.group}: then ${it.name}" }.orEmpty(),
            )
            is Next.Fin -> Triple("Finisher", "${next.finisher.minutes} min · " + next.finisher.moves, "")
            Next.Done -> Triple("All done", "Finish the workout to log it.", "")
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = on)
                Text(sub, style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 2.dp))
                if (note.isNotEmpty() && !resting) Text(note, style = MaterialTheme.typography.bodyMedium, color = on, modifier = Modifier.padding(top = 6.dp))
            }
            if (anim != null) {
                Spacer(Modifier.width(12.dp))
                Box {
                    AnimBox(anim, Modifier.size(if (resting) 88.dp else 112.dp))
                    if (exId != null) {
                        Surface(
                            onClick = { onHowTo(exId) }, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(36.dp),
                        ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Info, contentDescription = "How to do $title", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp)) } }
                    }
                }
            }
        }
        val l = log
        if (next is Next.Lifting && l != null) {
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BigStepper("Reps", "${l.reps}", { log = l.copy(reps = (l.reps - 1).coerceAtLeast(1)) }, { log = l.copy(reps = (l.reps + 1).coerceAtMost(99)) }, minusEnabled = l.reps > 1)
                BigStepper("kg", kg1(l.kg), { log = l.copy(kg = roundKg((l.kg - w.step).coerceAtLeast(0.0))) }, { log = l.copy(kg = roundKg(l.kg + w.step)) }, minusEnabled = l.kg > 0)
            }
        }
        if (timing && setStart != null) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = on, modifier = Modifier.size(28.dp))
                Text(clock(now - setStart), style = MaterialTheme.typography.displayMedium, color = on, modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text("SET TIME", style = MaterialTheme.typography.titleSmall, color = on)
            }
        }
        Spacer(Modifier.height(16.dp))
        when {
            next == Next.Done -> BigButton("Finish workout", onFinish, icon = Icons.Filled.Check)
            next is Next.Lifting && timing -> BigButton("Done · log set", { onDone(log) }, icon = Icons.Filled.Check)
            next is Next.Lifting && timeSets -> BigButton("Start set", onStartSet, icon = Icons.Filled.PlayArrow)
            next is Next.Lifting -> BigButton("Log set", { onDone(log) }, icon = Icons.Filled.Check)
            next is Next.Fin -> BigButton("Mark done", { onDone(log) }, icon = Icons.Filled.Check)
            else -> BigButton("Done", { onDone(log) }, icon = Icons.Filled.Check)
        }
        if (next != Next.Done) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                when {
                    next is Next.Lifting && timing -> TextButton(onClick = onCancelSet, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop timer", style = MaterialTheme.typography.titleSmall) }
                    next is Next.Lifting && timeSets -> TextButton(onClick = { onDone(log) }, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Log without timing", style = MaterialTheme.typography.titleSmall) }
                    else -> Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onSkip, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip", style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

@Composable
private fun LiftCard(
    lift: Lift, anim: Anim?, logs: List<SetLog>, done: Int, skipped: Boolean, current: Boolean, suggest: Double?, swapped: Boolean, step: Double,
    onSet: (Int) -> Unit, onKg: (Double) -> Unit, onSkip: () -> Unit, onUseSuggestion: () -> Unit, onDismissSuggestion: () -> Unit,
    onHowTo: (() -> Unit)?, onSwap: (() -> Unit)?, onUnswap: (() -> Unit)?, onDelete: (() -> Unit)?,
) {
    val c = MaterialTheme.colorScheme
    FitCard(border = if (current) BorderStroke(2.dp, c.primary) else null, padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (anim != null) {
                    AnimBox(anim, Modifier.size(64.dp).then(if (onHowTo != null) Modifier.clickable(onClick = onHowTo) else Modifier), still = 0.5f, background = c.surfaceContainerHighest)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(lift.name, style = MaterialTheme.typography.titleMedium, textDecoration = if (skipped) TextDecoration.LineThrough else null)
                    Text("${lift.sets} × ${lift.reps}" + if (skipped) " · skipped" else if (done >= lift.sets) " · done" else "", color = c.onSurfaceVariant)
                }
                if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${lift.name}") }
            }
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in 1..lift.sets) {
                    val on = k <= done
                    val s = logs.getOrNull(k - 1)
                    Box(
                        Modifier.heightIn(min = 52.dp).widthIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(if (on) c.primary else c.surfaceContainerHighest)
                            .clickable { onSet(k) }
                            .semantics { contentDescription = "${lift.name}, set $k, " + if (on) "done" + (s?.let { ", " + setText(it) } ?: "") + ". Edit" else "not done" }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            on && s != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(setText(s), style = MaterialTheme.typography.titleSmall, color = c.onPrimary)
                                if (s.sec != null) Text(mmss(s.sec), style = MaterialTheme.typography.labelSmall, color = c.onPrimary)
                            }
                            on -> Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                            else -> Text("$k", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                        }
                    }
                }
            }
            if (suggest != null && !skipped) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(c.tertiaryContainer).padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = c.onTertiaryContainer, modifier = Modifier.size(20.dp))
                    Text("  Ready for ${kg1(suggest)} kg", color = c.onTertiaryContainer, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onUseSuggestion) { Text("Use it") }
                    IconButton(onClick = onDismissSuggestion) { Icon(Icons.Filled.Close, contentDescription = "Not yet", tint = c.onTertiaryContainer) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Stepper(kg1(lift.kg) + " kg", { onKg(lift.kg - step) }, { onKg(lift.kg + step) }, "weight for ${lift.name}", minusEnabled = lift.kg > 0)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSkip) { Text(if (skipped) "Unskip" else "Skip") }
            }
            if (lift.load != null) {
                Text("Deload week: use about ${kg1(lift.load)} kg", style = MaterialTheme.typography.bodySmall, color = c.tertiary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            }
            if (lift.tip.isNotEmpty()) Text(lift.tip, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            if (onHowTo != null || onSwap != null || onUnswap != null) {
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onHowTo != null) TextButton(onClick = onHowTo) { Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp)); Text(" How to") }
                    if (onUnswap != null) TextButton(onClick = onUnswap) { Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)); Text(" Put back") }
                    else if (onSwap != null) TextButton(onClick = onSwap) { Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)); Text(" Swap") }
                }
            }
            if (swapped) Text("Swapped in for the plan's exercise", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun FinisherCard(
    fin: Finisher, p: Progress, end: Long?, anims: Map<String, Anim>,
    onStart: () -> Unit, onStop: () -> Unit, onRounds: (Int) -> Unit, onDone: (Boolean) -> Unit, onHowTo: (String) -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(end) {
        while (end != null && System.currentTimeMillis() < end) {
            now = System.currentTimeMillis()
            delay(250)
        }
        now = System.currentTimeMillis()
    }
    val running = end != null && end > now
    FitCard(padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Finisher", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${fin.minutes} min", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(fin.moves, modifier = Modifier.padding(top = 4.dp))
            if (fin.parts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fin.parts.forEach { m ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(enabled = m.ex != null) { m.ex?.let(onHowTo) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimBox(anims[m.anim], Modifier.fillMaxWidth().aspectRatio(1f), background = MaterialTheme.colorScheme.surfaceContainerHighest)
                            Text(m.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (running) {
                    Text(clock(end!! - now), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onStop) { Text("Stop") }
                } else {
                    Button(onClick = onStart) {
                        Icon(Icons.Filled.Timer, contentDescription = null)
                        Text("  Start ${fin.minutes}:00")
                    }
                    if (end != null) Text("  Time's up", fontWeight = FontWeight.SemiBold)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Rounds", modifier = Modifier.weight(1f))
                Stepper("${p.rounds}", { onRounds(p.rounds - 1) }, { onRounds(p.rounds + 1) }, "rounds", minusEnabled = p.rounds > 0)
            }
            Row(Modifier.fillMaxWidth().clickable { onDone(!p.fin) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = p.fin, onCheckedChange = { onDone(it) })
                Text("Finisher done")
            }
        }
    }
}

@Composable
private fun DoneCard(s: Session?, nextLetter: String, onTomorrow: () -> Unit) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = on, modifier = Modifier.size(40.dp))
            Text(if (s != null) "Workout ${s.letter} done" else "Done for today", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = on, modifier = Modifier.padding(top = 8.dp))
            if (s != null) Text("${s.minutes} min · ${s.sets} sets" + if (s.rounds > 0) " · ${s.rounds} finisher rounds" else "", color = on)
            Text("Tomorrow: workout $nextLetter", style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 12.dp))
            TextButton(onClick = onTomorrow, colors = ButtonDefaults.textButtonColors(contentColor = on)) { Text("See tomorrow's workout", fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun PlanStrip(w: WorkoutState, today: String, offset: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0..6) {
            val day = Day.add(today, i.toLong())
            val l = letterOn(w, day, today)
            val selected = i == offset
            val c = MaterialTheme.colorScheme
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (selected) c.secondaryContainer else c.surfaceVariant.copy(alpha = 0.5f))
                    .clickable { onPick(i) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (i == 0) "Today" else Day.weekday(day), style = MaterialTheme.typography.labelSmall)
                Text(l ?: "✓", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SetDialog(title: String, start: SetLog, step: Double, onDismiss: () -> Unit, onSave: (SetLog) -> Unit, onUntick: (() -> Unit)?) {
    var s by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Reps", modifier = Modifier.weight(1f))
                    Stepper("${s.reps}", { s = s.copy(reps = (s.reps - 1).coerceAtLeast(1)) }, { s = s.copy(reps = (s.reps + 1).coerceAtMost(99)) }, "reps", minusEnabled = s.reps > 1)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("kg", modifier = Modifier.weight(1f))
                    Stepper(kg1(s.kg), { s = s.copy(kg = roundKg((s.kg - step).coerceAtLeast(0.0))) }, { s = s.copy(kg = roundKg(s.kg + step)) }, "kg", minusEnabled = s.kg > 0)
                }
                if (onUntick != null) TextButton(onClick = onUntick) { Text("Untick this set") }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(s) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SessionDialog(s: Session, today: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workout ${s.letter} · ${Day.label(s.day, today)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${s.minutes} min · ${s.sets} sets" + (if (s.rounds > 0) " · ${s.rounds} finisher rounds" else "") + (s.week?.let { " · week $it" } ?: ""))
                workSeconds(s).takeIf { it > 0 }?.let { Text("${mmss(it)} of timed sets", fontWeight = FontWeight.SemiBold) }
                if (s.lifts.isEmpty()) Text("Reps and weights are logged from version 1.1 on.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.lifts.forEach { l ->
                    Column {
                        Text(l.name, fontWeight = FontWeight.SemiBold)
                        Text(l.sets.joinToString("  ·  ") { setText(it) + (it.sec?.let { t -> " in " + mmss(t) } ?: "") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun AddExerciseDialog(w: WorkoutState, start: String, onDismiss: () -> Unit, onLibrary: (String) -> Unit, onAdd: (String, String, Int, String, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var sets by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("10–12") }
    var kg by remember { mutableStateOf("") }
    val existing = letters(w)
    val options = existing + nextLetter(w)
    var letter by remember { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add exercise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Add to", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { l ->
                        FilterChip(selected = letter == l, onClick = { letter = l }, label = { Text(if (l in existing) "Workout $l" else "New workout $l") })
                    }
                }
                AssistChip(
                    onClick = { onLibrary(letter) },
                    label = { Text("Pick from the exercise library") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
                Text("Or type your own", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sets, { sets = digits(it, 2) }, label = { Text("Sets") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(reps, { reps = it.take(14) }, label = { Text("Reps") }, singleLine = true, modifier = Modifier.weight(1.3f))
                    OutlinedTextField(kg, { kg = decimal(it, 5) }, label = { Text("kg") }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onAdd(letter, name.trim(), sets.toIntOrNull() ?: 3, reps, kg.toDoubleOrNull() ?: 0.0) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
