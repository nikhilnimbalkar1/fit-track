package app.fittrack.ui

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Edit
import app.fittrack.data.*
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
fun WorkoutScreen(d: AppData, snack: SnackbarHostState, request: String? = null, onRequestHandled: () -> Unit = {}) {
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
    var liftEdit by remember { mutableStateOf<Pair<String, Lift>?>(null) }
    var activitySheet by remember { mutableStateOf(false) }
    var actDetail by remember { mutableStateOf<Activity?>(null) }
    LaunchedEffect(request) {
        if (request == "activity") { offset = 0; activitySheet = true }
        if (request != null) onRequestHandled()
    }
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

    val plans = plansOf(w)
    val past = day < today
    ScreenScaffold(
        "Workout",
        actions = {
            IconButton(onClick = { nav.push("plan") }) { Icon(Icons.Filled.EditCalendar, contentDescription = "Plan your workouts") }
            IconButton(onClick = { nav.push("library") }) { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Exercise library") }
            ProfileAction(d)
        },
    ) {
        item {
            val days = (-7..13).map { Day.add(today, it.toLong()) }
            DateStrip(days, day, today, onPick = { offset = Day.between(today, it).toInt() }, badge = { x -> dayBadge(w, x, today) })
        }
        if (offset == 0) {
            item {
                WorkoutPicker(
                    plans, current = letter,
                    onPick = { id -> if (id != letter) changeW("Today: ${planName(w, id)}") { pickWorkout(it, id, today) } },
                    onPlan = { nav.push("plan") },
                )
            }
        }
        when {
            past -> {
                val done = w.sessions.filter { it.day == day }
                if (done.isEmpty() && d.days[day]?.act.isNullOrEmpty()) item { Empty(Icons.Filled.SelfImprovement, "No workout logged", "Log a walk or anything else you did below.") }
                if (done.isNotEmpty()) {
                    item { Header("Workouts") }
                    item { Group { done.forEach { s -> row { SessionRow(it, w, s, today) { sessionDetail = s } } } } }
                }
            }
            letter == null && isRestDay(w, day, today) -> item {
                RestCard(nextLine(w, today, day), isToday = offset == 0) { nextPlanned(w, today, day)?.let { (x, _) -> offset = Day.between(today, x).toInt() } }
            }
            letter == null -> {
                val s = w.sessions.lastOrNull { it.day == today }
                item { DoneCard(s?.let { planName(w, it.letter) }, s, nextLine(w, today)) { nextPlanned(w, today)?.let { (x, _) -> offset = Day.between(today, x).toInt() } } }
            }
            else -> {
                val p = progressOf(w, letter)
                val lifts = liftsOf(w, letter, day)
                val next = nextUp(w, letter, day)
                val fin = finisherOf(w, letter)
                val isToday = offset == 0 || letter == todayLetter(w, today)
                val phase = phaseOn(w, day)
                val name = planName(w, letter)
                item {
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                        val total = lifts.sumOf { it.sets }
                        val done = lifts.sumOf { minOf(setsDone(p, it), it.sets) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { nav.push("plan/$letter") }) { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp)); Text(" Edit") }
                        }
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (phase != null) Pill("Week ${phase.week} · ${phase.name}", if (phase.deload) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer, if (phase.deload) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer)
                            Pill("$done / $total sets")
                        }
                        if (phase != null && (phase.deload || phase.build || phase.strength)) Text(phase.note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        if (!isToday) {
                            Text("Ticking anything here makes this today's workout.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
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
                if (hasWarmup(w, letter)) {
                    item { Header("Warm-up", action = "${WARM.count { it.id in p.warm }} of ${WARM.size} done") }
                    items(WARM, key = { "w-" + it.id }) { wu ->
                        WarmCard(
                            wu, wu.anim?.let { anims[it] }, done = wu.id in p.warm, skipped = wu.id in p.skipped,
                            current = next is Next.WarmUp && next.warm.id == wu.id,
                            onToggle = { changeW { toggleWarm(it, letter, wu.id, today) } },
                            onHowTo = wu.ex?.let { id -> { nav.push("ex/$id") } },
                        )
                    }
                }
                item { Header("Exercises", action = "Add", onAction = { addFor = letter }) }
                if (lifts.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No exercises yet", "Add some from the exercise library.") }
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
                        val canSwap = BASE.values.any { l -> l.any { it.id == base } }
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
                            extra = p.extra[lift.id] ?: 0,
                            onSet = { k -> if (k <= setsDone(p, lift)) editing = lift to k else changeW { tickSetsTo(it, letter, lift, k, today) } },
                            onKg = { kg -> changeW { setKg(it, lift.id, kg) } },
                            onSkip = { changeW { toggleSkip(it, letter, lift.id, today) } },
                            onUseSuggestion = { changeW("${lift.name}: ${kg1(w.suggest[lift.id] ?: lift.kg)} kg from now on") { applySuggestion(it, lift.id) } },
                            onDismissSuggestion = { changeW { dismissSuggestion(it, lift.id) } },
                            onHowTo = lift.ex?.let { id -> { nav.push("ex/$id") } },
                            onSwap = if (canSwap) ({ nav.push("library/swap/$base/${seg(lift.name)}") }) else null,
                            onUnswap = if (lift.id != base) ({ changeW("Back to the plan's exercise") { swapLift(it, base, null) } }) else null,
                            onDelete = { changeW("Removed ${lift.name} from $name") { removeCustom(it, letter, lift.id) } },
                            onEdit = { liftEdit = letter to (planOf(w, letter)?.lifts?.firstOrNull { it.id == lift.id } ?: lift) },
                            onExtra = { by -> changeW(if (by > 0) "One more set of ${lift.name} today" else "") { extraSet(it, letter, lift.id, by, today) } },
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
                    BigButton("Finish workout", { confirmFinish = letter }, Modifier.padding(top = 8.dp), icon = Icons.Filled.Check, enabled = anyDone(p))
                }
            }
        }
        if (day <= today) {
            item { Header("Activity", action = d.days[day]?.act?.takeIf { it.isNotEmpty() }?.let { "${fmt(it.sumOf { a -> a.kcal })} kcal burned" }) }
            item { ActivityCard(d.days[day]?.act.orEmpty(), onOpen = { actDetail = it }, onAdd = { activitySheet = true }) }
        }
        val recent = w.sessions.filter { it.day != day || !past }.takeLast(6).reversed()
        if (recent.isNotEmpty() && !past) {
            item { Header("Done lately") }
            item { Group { recent.forEach { s -> row { SessionRow(it, w, s, today) { sessionDetail = s } } } } }
        }
    }

    if (activitySheet) ActivitySheet(d, day.coerceAtMost(today), nav.scope, snack, onClose = { activitySheet = false })
    actDetail?.let { a ->
        ActivityDialog(
            a, onDismiss = { actDetail = null },
            onAgain = {
                actDetail = null
                val copy = a.copy(id = newId(), t = System.currentTimeMillis(), src = "again")
                change("${a.name} · ${fmt(a.kcal)} kcal burned") { it.withDay(today) { l -> l.copy(act = l.act + copy) } }
            },
            onDelete = {
                actDetail = null
                change("Deleted ${a.name}") { it.withDay(day) { l -> l.copy(act = l.act.filter { x -> x.id != a.id }) } }
            },
        )
    }
    liftEdit?.let { (l, lift) ->
        LiftEditDialog(lift, onDismiss = { liftEdit = null }) { sets, reps, rest ->
            liftEdit = null
            changeW("${lift.name}: $sets × $reps saved to ${planName(w, l)}") { editLift(it, l, lift.id, sets, reps, rest) }
        }
    }
    addFor?.let { start ->
        AddExerciseDialog(
            w, start, onDismiss = { addFor = null },
            onLibrary = { l -> addFor = null; nav.push("library/add/$l") },
        ) { l, name, sets, reps, kg ->
            addFor = null
            changeW("Added $name to ${planName(w, l)}") { addCustom(it, l, name, sets, reps, kg) }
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
        val name = planName(w, l)
        val then = remember(w, l) { nextLine(finishWorkout(d, l, today).workout, today) }
        AlertDialog(
            onDismissRequest = { confirmFinish = null },
            title = { Text("Finish $name?") },
            text = { Text("It's saved and added to today's calories as a workout." + (then?.let { " Next: $it." } ?: "")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = null
                    offset = 0
                    val records = newRecords(w.sessions, liftLogs(w, l, today))
                    Timers.cancel(ctx, Timers.REST)
                    Timers.cancel(ctx, Timers.FINISHER)
                    change("$name done" + if (records.isNotEmpty()) " · New best: " + records.joinToString(", ") else "") { finishWorkout(it, l, today) }
                }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = null }) { Text("Not yet") } },
        )
    }
}

@Composable
fun AnimBox(anim: Anim?, modifier: Modifier = Modifier, still: Float? = null, background: Color = MaterialTheme.colorScheme.surfaceContainerLowest, interactive: Boolean = true) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(background)) {
        if (anim != null) ExerciseAnimation(anim, background, Modifier.fillMaxSize().padding(4.dp), still = still, interactive = interactive)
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
    lift: Lift, anim: Anim?, logs: List<SetLog>, done: Int, skipped: Boolean, current: Boolean, suggest: Double?, swapped: Boolean, step: Double, extra: Int,
    onSet: (Int) -> Unit, onKg: (Double) -> Unit, onSkip: () -> Unit, onUseSuggestion: () -> Unit, onDismissSuggestion: () -> Unit,
    onHowTo: (() -> Unit)?, onSwap: (() -> Unit)?, onUnswap: (() -> Unit)?, onDelete: () -> Unit, onEdit: () -> Unit, onExtra: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    FitCard(border = if (current) BorderStroke(2.dp, c.primary) else null, padding = 16.dp) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimBox(
                    anim, Modifier.size(72.dp).then(if (onHowTo != null) Modifier.clickable(onClickLabel = "How to do ${lift.name}", onClick = onHowTo) else Modifier),
                    background = c.surfaceContainerHighest, interactive = false,
                )
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(lift.name, style = MaterialTheme.typography.titleMedium, textDecoration = if (skipped) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${lift.sets} × ${lift.reps}" + (if (lift.rest > 0) " · ${lift.rest} s rest" else "") + if (skipped) " · skipped" else if (done >= lift.sets) " · done" else "",
                        style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }, Modifier.size(48.dp)) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${lift.name}") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Sets, reps and rest") }, leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }, onClick = { menu = false; onEdit() })
                        if (onHowTo != null) DropdownMenuItem(text = { Text("How to do it") }, leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) }, onClick = { menu = false; onHowTo() })
                        if (onUnswap != null) DropdownMenuItem(text = { Text("Put the plan's exercise back") }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) }, onClick = { menu = false; onUnswap() })
                        else if (onSwap != null) DropdownMenuItem(text = { Text("Swap for another exercise") }, leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null) }, onClick = { menu = false; onSwap() })
                        if (extra > 0 && done < lift.sets) DropdownMenuItem(text = { Text("One set less today") }, leadingIcon = { Icon(Icons.Filled.Remove, contentDescription = null) }, onClick = { menu = false; onExtra(-1) })
                        DropdownMenuItem(text = { Text(if (skipped) "Unskip" else "Skip today") }, leadingIcon = { Icon(Icons.Filled.SkipNext, contentDescription = null) }, onClick = { menu = false; onSkip() })
                        DropdownMenuItem(text = { Text("Remove from this workout") }, leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                if (lift.sets < 20) {
                    Box(
                        Modifier.heightIn(min = 52.dp).widthIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).border(1.5.dp, c.outline, RoundedCornerShape(26.dp))
                            .clickable(onClickLabel = "Add a set today") { onExtra(1) }
                            .semantics { contentDescription = "One more set of ${lift.name} today" }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                            Text("Set", style = MaterialTheme.typography.titleSmall, color = c.primary)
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
                Text("Weight", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                Stepper(kg1(lift.kg) + " kg", { onKg(lift.kg - step) }, { onKg(lift.kg + step) }, "weight for ${lift.name}", minusEnabled = lift.kg > 0)
            }
            if (lift.load != null) {
                Text("Deload week: use about ${kg1(lift.load)} kg", style = MaterialTheme.typography.bodySmall, color = c.tertiary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            }
            if (lift.tip.isNotEmpty()) Text(lift.tip, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            if (swapped) Text("Swapped in for the plan's exercise", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A warm-up move as a card like the exercises: moving picture, name, amount and a big tick. */
@Composable
private fun WarmCard(wu: Warm, anim: Anim?, done: Boolean, skipped: Boolean, current: Boolean, onToggle: () -> Unit, onHowTo: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    FitCard(border = if (current) BorderStroke(2.dp, c.primary) else null, padding = 12.dp, onClick = onToggle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimBox(
                anim, Modifier.size(64.dp).then(if (onHowTo != null) Modifier.clickable(onClickLabel = "How to do ${wu.name}", onClick = onHowTo) else Modifier),
                background = c.surfaceContainerHighest, interactive = false,
            )
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(wu.name, style = MaterialTheme.typography.titleMedium, textDecoration = if (skipped) TextDecoration.LineThrough else null)
                Text(wu.amount + if (skipped) " · skipped" else "", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(if (done) c.primary else Color.Transparent)
                    .then(if (done) Modifier else Modifier.border(2.dp, c.outline, CircleShape))
                    .semantics { contentDescription = if (done) "${wu.name} done" else "${wu.name} not done" },
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(26.dp))
            }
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

/** What the date strip shows under a day: the workout's letter, "Rest", or a tick once done. */
fun dayBadge(w: WorkoutState, day: String, today: String): String? = when {
    day < today -> if (w.sessions.any { it.day == day }) "✓" else null
    else -> letterOn(w, day, today) ?: if (day == today && doneToday(w, today)) "✓" else "Rest"
}

/** All saved workouts as big chips: tap one to do it today, in any order. */
@Composable
private fun WorkoutPicker(plans: List<WorkoutPlan>, current: String?, onPick: (String) -> Unit, onPlan: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column {
        Text("Today's workout", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        val state = rememberLazyListState(initialFirstVisibleItemIndex = plans.indexOfFirst { it.id == current }.coerceAtLeast(0))
        LaunchedEffect(current) { plans.indexOfFirst { it.id == current }.takeIf { it >= 0 }?.let { state.animateScrollToItem(it) } }
        LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(plans, key = { it.id }) { p ->
                val on = p.id == current
                Surface(
                    onClick = { onPick(p.id) }, shape = RoundedCornerShape(24.dp),
                    color = if (on) c.primaryContainer else c.surfaceContainer,
                    border = if (on) BorderStroke(2.dp, c.primary) else null,
                    modifier = Modifier.heightIn(min = 64.dp).semantics { selected = on },
                ) {
                    Row(Modifier.padding(start = 10.dp, end = 18.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        PlanBadge(p.id, selected = on)
                        Column(Modifier.padding(start = 10.dp).widthIn(max = 160.dp)) {
                            Text(planName(p), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (on) c.onPrimaryContainer else c.onSurface)
                            Text(if (p.lifts.isEmpty()) "Empty" else "${p.lifts.size} exercises", style = MaterialTheme.typography.bodySmall, color = if (on) c.onPrimaryContainer else c.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            item(key = "plan") {
                Surface(onClick = onPlan, shape = RoundedCornerShape(24.dp), color = c.surfaceContainer, modifier = Modifier.heightIn(min = 64.dp)) {
                    Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EditCalendar, contentDescription = null, tint = c.primary)
                        Text("  Plan", style = MaterialTheme.typography.titleSmall, color = c.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun RestCard(next: String?, isToday: Boolean, onNext: () -> Unit) {
    val on = MaterialTheme.colorScheme.onSecondaryContainer
    FitCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.SelfImprovement, contentDescription = null, tint = on, modifier = Modifier.size(40.dp))
            Text("Rest day", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = on, modifier = Modifier.padding(top = 8.dp))
            Text(if (isToday) "Muscles grow while you recover. Want to train anyway? Pick a workout above." else "Nothing planned for this day.", color = on)
            if (next != null) {
                Text("Next: $next", style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 12.dp))
                TextButton(onClick = onNext, colors = ButtonDefaults.textButtonColors(contentColor = on)) { Text("See that workout", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun DoneCard(name: String?, s: Session?, next: String?, onNext: () -> Unit) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = on, modifier = Modifier.size(40.dp))
            Text(if (name != null) "$name done" else "Done for today", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = on, modifier = Modifier.padding(top = 8.dp))
            if (s != null) Text("${s.minutes} min · ${s.sets} sets" + if (s.rounds > 0) " · ${s.rounds} finisher rounds" else "", color = on)
            Text("Up for more? Pick another workout above.", color = on, modifier = Modifier.padding(top = 4.dp))
            if (next != null) {
                Text("Next: $next", style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 12.dp))
                TextButton(onClick = onNext, colors = ButtonDefaults.textButtonColors(contentColor = on)) { Text("See that workout", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun SessionRow(shape: Shape, w: WorkoutState, s: Session, today: String, onClick: () -> Unit) {
    ListRow(
        shape, planName(w, s.letter) + " · " + Day.label(s.day, today), "${s.sets} sets · ${s.minutes} min" + if (s.rounds > 0) " · ${s.rounds} finisher rounds" else "",
        icon = Icons.Filled.CheckCircle, iconTint = MaterialTheme.colorScheme.onPrimaryContainer, iconBg = MaterialTheme.colorScheme.primaryContainer,
        onClick = onClick,
    )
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
        title = { Text(Day.label(s.day, today)) },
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
                        FilterChip(selected = letter == l, onClick = { letter = l }, label = { Text(if (l in existing) planName(w, l) else "New workout") })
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
