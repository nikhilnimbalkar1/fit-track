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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    DayNav(Day.label(day, today) + if (offset > 1) " · " + Day.short(day) else "", offset > 0, offset < 13, { offset-- }, { offset++ })
                }
                IconButton(onClick = { nav.push("library") }) { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Exercise library") }
            }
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
                Column {
                    Text("Workout $letter", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    val total = lifts.sumOf { it.sets }
                    val done = lifts.sumOf { minOf(setsDone(p, it), it.sets) }
                    Text("${lifts.size} exercises · $done of $total sets done" + if (fin != null) " · ${fin.minutes}-min finisher" else "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (phase != null) {
                        Text(
                            "Week ${phase.week} of 12 · ${phase.name}",
                            style = MaterialTheme.typography.labelLarge, color = if (phase.deload) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (phase.deload || phase.build || phase.strength) Text(phase.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!isToday) {
                        Text("Ticking anything here makes this today's workout, and the plan after it moves along.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            item {
                UpNext(
                    w, letter, next, anims,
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
                )
            }
            item { SectionTitle("Warm-up") }
            items(WARM, key = { it.id }) { wu ->
                val done = wu.id in p.warm
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { changeW { toggleWarm(it, letter, wu.id, today) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = done, onCheckedChange = { changeW { toggleWarm(it, letter, wu.id, today) } })
                    Text(wu.name, modifier = Modifier.weight(1f), textDecoration = if (wu.id in p.skipped) TextDecoration.LineThrough else null)
                    Text(wu.amount, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 4.dp))
                    if (wu.ex != null) IconButton(onClick = { nav.push("ex/${wu.ex}") }) { Icon(Icons.Filled.Info, contentDescription = "How to do ${wu.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else Spacer(Modifier.width(48.dp))
                }
            }
            item {
                SectionTitle("Exercises") {
                    TextButton(onClick = { addFor = letter }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Add")
                    }
                }
            }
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
                Button(onClick = { confirmFinish = letter }, enabled = anyDone(p), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Text("  Finish workout $letter")
                }
            }
        }
        item { SectionTitle("Coming up") }
        item { PlanStrip(w, today, offset) { offset = it } }
        val recent = w.sessions.takeLast(8).reversed()
        if (recent.isNotEmpty()) {
            item { SectionTitle("Done lately") }
            items(recent, key = { "s" + it.t }) { s ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { sessionDetail = s }.padding(vertical = 8.dp)) {
                    Text(Day.label(s.day, today), modifier = Modifier.width(110.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Workout ${s.letter}", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("${s.sets} sets · ${s.minutes} min")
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
    w: WorkoutState, letter: String, next: Next, anims: Map<String, Anim>,
    onDone: (SetLog?) -> Unit, onSkip: () -> Unit, onFinish: () -> Unit, onMoreRest: () -> Unit, onStopRest: () -> Unit, onHowTo: (String) -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val restEnd = w.restEnd ?: 0L
    LaunchedEffect(restEnd) {
        while (System.currentTimeMillis() < restEnd) {
            now = System.currentTimeMillis()
            delay(200)
        }
        now = System.currentTimeMillis()
    }
    val resting = restEnd > now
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
    ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            if (resting) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rest", style = MaterialTheme.typography.labelLarge, color = on)
                        Text(clock(restEnd - now), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = on)
                    }
                    FilledTonalButton(onClick = onMoreRest) { Text("+30 s") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = onStopRest, colors = ButtonDefaults.outlinedButtonColors(contentColor = on), border = BorderStroke(1.dp, on.copy(alpha = 0.5f))) { Text("Skip") }
                }
                Text("Then", style = MaterialTheme.typography.labelLarge, color = on, modifier = Modifier.padding(top = 12.dp))
            } else {
                Text("Up next", style = MaterialTheme.typography.labelLarge, color = on)
            }
            val (title, sub, note) = when (next) {
                is Next.WarmUp -> Triple(next.warm.name, "Warm-up · ${next.warm.amount}", "")
                is Next.Lifting -> Triple(
                    next.lift.name,
                    "Set ${next.setNo} of ${next.lift.sets} · ${next.lift.reps} reps" + (next.lift.load ?: next.lift.kg).let { if (it > 0) " · ${kg1(it)} kg" else "" },
                    listOfNotNull(next.partner?.let { "${next.lift.group}: then ${it.name}" }, next.lift.tip.ifEmpty { null }).joinToString("\n"),
                )
                is Next.Fin -> Triple("Finisher", "${next.finisher.minutes} min · " + next.finisher.moves, "")
                Next.Done -> Triple("All done", "Finish the workout to log it.", "")
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = on)
                    Text(sub, style = MaterialTheme.typography.bodyLarge, color = on)
                    if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = on, modifier = Modifier.padding(top = 6.dp))
                }
                if (anim != null) {
                    Spacer(Modifier.width(12.dp))
                    Box {
                        AnimBox(anim, Modifier.size(if (resting) 96.dp else 120.dp))
                        if (exId != null) {
                            Surface(
                                onClick = { onHowTo(exId) }, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp),
                            ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Info, contentDescription = "How to do $title", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp)) } }
                        }
                    }
                }
            }
            val l = log
            if (next is Next.Lifting && l != null) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Reps", style = MaterialTheme.typography.labelMedium, color = on)
                        Stepper("${l.reps}", { log = l.copy(reps = (l.reps - 1).coerceAtLeast(1)) }, { log = l.copy(reps = (l.reps + 1).coerceAtMost(99)) }, "reps", minusEnabled = l.reps > 1)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("kg", style = MaterialTheme.typography.labelMedium, color = on)
                        Stepper(kg1(l.kg), { log = l.copy(kg = roundKg((l.kg - w.step).coerceAtLeast(0.0))) }, { log = l.copy(kg = roundKg(l.kg + w.step)) }, "kg", minusEnabled = l.kg > 0)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (next == Next.Done) {
                    Button(onClick = onFinish, modifier = Modifier.weight(1f).height(48.dp)) { Text("Finish workout") }
                } else {
                    Button(onClick = { onDone(log) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Text(if (next is Next.Fin) "  Mark done" else if (next is Next.Lifting) "  Log set" else "  Done")
                    }
                    OutlinedButton(
                        onClick = onSkip, modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = on), border = BorderStroke(1.dp, on.copy(alpha = 0.5f)),
                    ) { Text("Skip") }
                }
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
    OutlinedCard(border = BorderStroke(if (current) 2.dp else 1.dp, if (current) c.primary else c.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (anim != null) {
                    AnimBox(anim, Modifier.size(56.dp).then(if (onHowTo != null) Modifier.clickable(onClick = onHowTo) else Modifier), still = 0.5f, background = c.surfaceContainerHigh)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(lift.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textDecoration = if (skipped) TextDecoration.LineThrough else null)
                    Text("${lift.sets} × ${lift.reps}" + if (skipped) " · skipped" else if (done >= lift.sets) " · done" else "", color = c.onSurfaceVariant)
                }
                if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Remove ${lift.name}") }
            }
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in 1..lift.sets) {
                    val on = k <= done
                    val s = logs.getOrNull(k - 1)
                    Box(
                        Modifier.heightIn(min = 40.dp).widthIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.primary else c.surfaceVariant)
                            .clickable { onSet(k) }
                            .semantics { contentDescription = "${lift.name}, set $k, " + if (on) "done" + (s?.let { ", " + setText(it) } ?: "") + ". Edit" else "not done" }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            on && s != null -> Text(setText(s), style = MaterialTheme.typography.labelLarge, color = c.onPrimary)
                            on -> Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                            else -> Text("$k", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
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
    OutlinedCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Finisher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${fin.minutes} min", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(fin.moves, modifier = Modifier.padding(top = 4.dp))
            if (fin.parts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fin.parts.forEach { m ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(enabled = m.ex != null) { m.ex?.let(onHowTo) }, horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimBox(anims[m.anim], Modifier.fillMaxWidth().aspectRatio(1f), background = MaterialTheme.colorScheme.surfaceContainerHigh)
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
    ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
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
                if (s.lifts.isEmpty()) Text("Reps and weights are logged from version 1.1 on.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.lifts.forEach { l ->
                    Column {
                        Text(l.name, fontWeight = FontWeight.SemiBold)
                        Text(l.sets.joinToString("  ·  ") { setText(it) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
