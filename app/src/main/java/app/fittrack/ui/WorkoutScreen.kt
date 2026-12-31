package app.fittrack.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextAlign
import app.fittrack.data.setsLeft
import app.fittrack.data.sessionOf
import app.fittrack.data.sessionName
import app.fittrack.data.forToday
import app.fittrack.data.Swap
import app.fittrack.data.Ranges
import app.fittrack.anim.litFor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.outlined.Info
import app.fittrack.data.lastSet
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import app.fittrack.data.setsText
import app.fittrack.system.Sounds
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.FitnessCenter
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.fittrack.anim.Anim
import app.fittrack.anim.ExerciseAnimation
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.Finisher
import app.fittrack.data.Lift
import app.fittrack.data.Next
import app.fittrack.data.Progress
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.Store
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
import app.fittrack.data.liftLogs
import app.fittrack.data.liftsOf
import app.fittrack.data.newRecords
import app.fittrack.data.nextLabel
import app.fittrack.data.nextUp
import app.fittrack.data.phaseOn
import app.fittrack.data.progressOf
import app.fittrack.data.removeCustom
import app.fittrack.data.restNow
import app.fittrack.data.roundKg
import app.fittrack.data.setFinisherDone
import app.fittrack.data.setKg
import app.fittrack.data.setRounds
import app.fittrack.data.setsDone
import app.fittrack.data.skip
import app.fittrack.data.swapLift
import app.fittrack.data.startSet
import app.fittrack.data.tick
import app.fittrack.data.todayLetter
import app.fittrack.data.toggleSkip
import app.fittrack.data.toggleWarm
import app.fittrack.system.Timers
import kotlinx.coroutines.launch
import java.util.Locale

internal fun clock(ms: Long): String {
    val s = ((ms + 999) / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

/** "12 kg × 10", "10 reps", or for a move done for time "30 s". */
fun setText(s: SetLog, timed: Boolean = false): String {
    val n = if (timed) "${s.reps} s" else "${s.reps}"
    return if (s.kg > 0) "${kg1(s.kg)} kg × $n" else if (timed) n else if (s.reps == 1) "1 rep" else "$n reps"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutScreen(d: AppData, snack: SnackbarHostState, request: String? = null, onRequestHandled: () -> Unit = {}) = Domain(Tab.Workout) { WorkoutScreenIn(d, snack, request, onRequestHandled) }

/** WorkoutScreen in its part's colour; [Domain] above sets it. */
@Composable
private fun WorkoutScreenIn(d: AppData, snack: SnackbarHostState, request: String?, onRequestHandled: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val anims = rememberAnims()
    val today = today()
    val w = d.workout
    val letter = todayLetter(w, today)
    val list = rememberLazyListState()
    // Going to the "Up next" card shows the band above it too, unless the phone is on its side and has no room for both.
    val top = if (lowScreen()) 1 else 0
    val once = rememberTaps()
    var addFor by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmFinish by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Pair<Lift, Int>?>(null) }
    var typing by remember { mutableStateOf<Pair<Lift, Int>?>(null) }
    val listMode = d.settings.workoutList
    var actDetail by remember { mutableStateOf<Activity?>(null) }
    var switching by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(request) {
        if (request == "activity") nav.push("activity")
        if (request != null) onRequestHandled()
    }
    var askedNotify by remember { mutableStateOf(false) }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun change(message: String = "", long: Boolean = false, f: (AppData) -> AppData) {
        scope.launch {
            val x = Store.change(ctx, f)
            if (message.isNotEmpty()) snack.undoable(ctx, message, x, long)
        }
    }
    fun changeW(message: String = "", long: Boolean = false, f: (WorkoutState) -> WorkoutState) = change(message, long) { it.copy(workout = f(it.workout)) }

    fun askNotifications() {
        if (askedNotify || Build.VERSION.SDK_INT < 33) return
        askedNotify = true
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    fun startRest(seconds: Int, label: String, from: Long? = null) {
        val now = System.currentTimeMillis()
        val end = now + seconds * 1000L
        askNotifications()
        Timers.start(ctx, Timers.REST, end, "Resting", "Rest's over", label)
        scope.launch { Store.update(ctx) { it.copy(workout = it.workout.copy(restEnd = end, restStart = from ?: now, restLabel = label)) } }
    }
    fun stopRest() {
        Timers.cancel(ctx, Timers.REST)
        scope.launch { Store.update(ctx) { it.copy(workout = it.workout.copy(restEnd = null)) } }
    }
    /** A timed move: a few seconds to get ready, then a countdown that rings when it's over, even with the screen off. */
    fun startTimed(secs: Int, name: String, first: (WorkoutState) -> WorkoutState = { it }) {
        askNotifications()
        Timers.cancel(ctx, Timers.REST)
        val now = System.currentTimeMillis()
        Timers.start(ctx, Timers.SET, now + (GET_READY + secs) * 1000L, name, "Time's up", "$name: $secs seconds done")
        changeW { startTimedSet(first(it), secs, now) }
    }
    /**
     * Logs what's next once [aim] has chosen it, and starts the rest. Mid-exercise the rest starts by itself; after an
     * exercise's last set the workout waits for the person, and a rest still counting down from an earlier set ends.
     */
    fun finish(l: String, log: SetLog?, aim: (WorkoutState) -> WorkoutState = { it }) {
        Timers.cancel(ctx, Timers.SET)
        Sounds.done()
        val before = aim(w)
        val n = nextUp(before, l, today)
        val after = tick(before, l, today, log)
        val over = progressOf(after, l).hold != null || nextUp(after, l, today) == Next.Done
        val rest = restNow(before, after, l, n, today)
        if (rest > 0) startRest(rest, nextLabel(nextUp(after, l, today)))
        if (over && w.restEnd != null) Timers.cancel(ctx, Timers.REST)
        changeW { tick(aim(it), l, today, log).let { x -> if (over) x.copy(restEnd = null) else x } }
    }
    /** More rest keeps when it began, so the ring shrinks back instead of starting over. */
    fun moreRest() {
        w.restEnd?.let { e -> startRest(((e - System.currentTimeMillis()) / 1000 + 30).toInt().coerceAtLeast(30), w.restLabel, w.restStart?.takeIf { e > System.currentTimeMillis() }) }
    }
    /** Makes [id] the move to do now and scrolls up to the "Up next" card. */
    fun doNow(l: String, id: String) {
        changeW { focusOn(it, l, id, today) }
        scope.launch { list.animateScrollToItem(top) }
    }

    // The set to do now and its reps and kg, kept here so the pinned button and a countdown can log them wherever the page is scrolled.
    val upNow = letter?.let { nextUp(w, it, today) }
    val cur = if (listMode) letter?.let { nextLift(w, it, today) } else upNow as? Next.Lifting
    var draft by remember(cur) { mutableStateOf(cur?.let { defaultSet(w, letter!!, it.lift, it.setNo) }) }
    var peek by remember(cur?.lift?.id) { mutableStateOf<String?>(null) }
    if (letter != null && upNow != null) ListClock(w, upNow) { secs -> finish(letter, draft?.copy(reps = secs, sec = secs)) }

    // In the list the set to do now stays in view as sets are ticked off; a workout not begun yet opens at its top.
    val into = remember { BringIntoViewRequester() }
    var followed by remember(listMode, letter) { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(listMode, letter, cur?.lift?.id, cur?.setNo) {
        if (!listMode || letter == null || cur == null) return@LaunchedEffect
        val now = cur.lift.id to cur.setNo
        val move = if (followed == null) anyDone(progressOf(w, letter)) else followed != now
        followed = now
        if (!move) return@LaunchedEffect
        if (list.layoutInfo.visibleItemsInfo.none { it.key == cur.lift.id }) list.animateScrollToItem(listPlace(w, letter, cur.lift.id, today))
        withFrameNanos { }
        into.bringIntoView()
    }

    /** Goes on after an exercise is finished: starts the next move, and its clock if it has one. */
    fun goOn(l: String) {
        Timers.cancel(ctx, Timers.REST)
        val n = nextUp(w, l, today)
        val lift = (n as? Next.Lifting)?.lift
        if (lift != null && isTimed(repsAt(lift, n.setNo))) {
            // A timed move starts its get-ready countdown straight away.
            startTimed(defaultSet(w, l, lift, n.setNo).reps, lift.name) { resume(it, l, today) }
        } else {
            val timeIt = d.settings.timeSets && lift != null
            if (timeIt) askNotifications()
            changeW { resume(it, l, today).let { r -> if (timeIt) startSet(r.copy(restEnd = null)) else r.copy(restEnd = null) } }
        }
        scope.launch { list.animateScrollToItem(top) }
    }
    fun startFinisher(f: Finisher) {
        val end = System.currentTimeMillis() + f.minutes * 60_000L
        askNotifications()
        Timers.start(ctx, Timers.FINISHER, end, "Finisher", "Finisher's done", "Log how many rounds you did.")
        changeW { it.copy(finisherEnd = end) }
    }

    // Skipping, choosing another exercise or finishing during a timed move stops its alarm too.
    LaunchedEffect(w.setStart) { if (w.setStart == null) Timers.cancel(ctx, Timers.SET) }

    // With a workout today, its name heads the sage band, with the sets done and Change under it.
    val bandName = letter?.takeIf { plansOf(w).isNotEmpty() }?.let { planName(w, it) }
    ScreenScaffold(
        bandName ?: "Workout",
        listState = list,
        actions = {
            if (listMode && letter != null && anyDone(progressOf(w, letter))) {
                FilledTonalButton(
                    onClick = { confirmFinish = letter }, modifier = Modifier.heightIn(min = 44.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.primary),
                ) { Text("Finish") }
            }
            IconButton(onClick = { nav.push("plan") }) { Icon(Icons.Filled.EditCalendar, contentDescription = "Plan your workouts") }
        },
        onMenu = nav.menu,
        label = if (bandName != null) "TODAY" else null,
        onTitle = if (bandName != null) "Edit $bandName" to { nav.push("plan/$letter") } else null,
        headerExtra = if (bandName != null && letter != null) {
            {
                val bandLifts = liftsOf(w, letter, today)
                val bandP = progressOf(w, letter)
                WorkoutBandExtra(phaseOn(w, today), bandLifts.sumOf { minOf(setsDone(bandP, it), it.sets) }, bandLifts.sumOf { it.sets }, onChange = { switching = true }) { m ->
                    ViewSwitch(listMode, m) { v -> scope.launch { Store.update(ctx) { it.copy(settings = it.settings.copy(workoutList = v)) } } }
                }
            }
        } else null,
        bottomBar = if (letter != null && upNow != null && (upNow != Next.Done || anyDone(progressOf(w, letter)))) {
            {
                val h = progressOf(w, letter).hold
                Column {
                    if (listMode) RestBar(
                        w, first = liftsOf(w, letter, today).firstOrNull { it.id == h }?.rest?.takeIf { cur != null } ?: 0,
                        onMore = { moreRest() }, onSkip = { stopRest() }, onRest = { secs -> startRest(secs, nextLabel(nextUp(w, letter, today))) },
                    )
                    // The list has a button of its own in the set to do now.
                    if (!listMode || upNow is Next.Fin || upNow == Next.Done) NextBar(
                        w, upNow, held = h != null, log = draft, timeSets = d.settings.timeSets,
                        onDone = { log -> once { finish(letter, log) } }, onResume = { goOn(letter) },
                        onStartSet = { askNotifications(); Timers.cancel(ctx, Timers.REST); changeW { startSet(it) } },
                        onStartTimed = { secs -> startTimed(secs, cur?.lift?.name ?: "Timed set") },
                        onStartFinisher = { f -> startFinisher(f) }, onFinish = { confirmFinish = letter },
                    )
                }
            }
        } else null,
    ) {
        if (plansOf(w).isEmpty()) {
            item {
                FitCard {
                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Text("No workouts yet", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
                    BigButton("Pick a ready-made plan", { nav.push("plan"); nav.push("programs") }, Modifier.padding(top = 16.dp), icon = Icons.Filled.FitnessCenter, height = 56.dp)
                    BigButton("Make my own", { nav.push("plan") }, Modifier.padding(top = 8.dp), icon = Icons.Filled.EditCalendar, tonal = true, height = 56.dp)
                }
            }
        } else if (letter == null) {
            if (isRestDay(w, today, today)) {
                item { RestCard(nextLine(w, today), onChoose = { switching = true }) }
            } else {
                val s = w.sessions.lastOrNull { it.day == today }
                item { DoneCard(s?.let { sessionName(w, it) }, s, nextLine(w, today), onChoose = { switching = true }, onOpen = { t -> nav.push("history/$t") }) }
            }
        } else {
            val p = progressOf(w, letter)
            val lifts = liftsOf(w, letter, today)
            val next = nextUp(w, letter, today)
            val fin = finisherOf(w, letter)
            val phase = phaseOn(w, today)
            val name = planName(w, letter)
            val held = p.hold?.takeIf { next != Next.Done }
            val upNext: @Composable () -> Unit = {
                UpNext(
                    w, letter, next, anims, d.settings.timeSets, p, d.settings.sounds, log = draft, onLog = { draft = it },
                    held = held?.let { heldName(lifts, it) },
                    restFirst = held?.let { h -> lifts.firstOrNull { it.id == h }?.rest } ?: 0,
                    onToggleSound = {
                        val v = !d.settings.sounds
                        Sounds.on = v
                        scope.launch { Store.update(ctx) { it.copy(settings = it.settings.copy(sounds = v)) } }
                        scope.launch { snack.showSnackbar(if (v) "Sounds on" else "Sounds off") }
                    },
                    onDone = { log -> once { finish(letter, log) } },
                    onRestFirst = { secs -> startRest(secs, nextLabel(next)) },
                    onSkip = { changeW("Skipped") { skip(it, letter, today) } },
                    onMoreRest = { moreRest() },
                    onStopRest = { stopRest() },
                    onHowTo = { id -> nav.push("ex/$id") },
                    onCancelSet = { Timers.cancel(ctx, Timers.SET); changeW { it.copy(setStart = null, setEnd = null) } },
                    onStopFinisher = { Timers.cancel(ctx, Timers.FINISHER); changeW { it.copy(finisherEnd = null) } },
                    onRounds = { n -> changeW { setRounds(it, letter, n, today) } },
                )
            }
            if (!listMode && (next != Next.Done || anyDone(p))) item { upNext() }
            if (hasWarmup(w, letter)) {
                item(key = "warm") {
                    WarmupCard(
                        warmOf(w, letter), p, anims, current = (next as? Next.WarmUp)?.warm?.id,
                        onToggle = { id -> changeW { toggleWarm(it, letter, id, today) } },
                        onHowTo = { id -> nav.push("ex/$id") },
                    )
                }
            }
            item { Header("Exercises", action = "Add", onAction = { addFor = letter }) }
            if (lifts.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No exercises yet") }
            blocks(lifts).forEach { block ->
                if (block.size > 1) {
                    item(key = "g-" + block.first().id) {
                        Text(
                            blockName(block.size),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        )
                    }
                }
                items(block, key = { it.id }) { lift ->
                    if (listMode) {
                        SetListCard(
                            w, letter, lift, p, anims, cur?.takeIf { it.lift.id == lift.id }?.setNo, open = lift.id == (peek ?: cur?.lift?.id), draft = draft,
                            stopwatch = d.settings.timeSets, into = into, onDraft = { draft = it },
                            onOpen = {
                                if (cur?.lift?.id == lift.id) peek = null
                                else if (setsDone(p, lift) >= lift.sets) peek = lift.id
                                else { peek = null; scope.launch { Store.update(ctx) { it.copy(workout = focusSet(it.workout, letter, lift.id, firstOpen(progressOf(it.workout, letter), lift), today)) } } }
                            },
                            onFold = { peek = null },
                            onMore = { opened = lift.id },
                            onChoose = { k -> scope.launch { Store.update(ctx) { it.copy(workout = focusSet(it.workout, letter, lift.id, k, today)) } } },
                            onTick = { k, log -> once(lift.id to k) { finish(letter, log) { x -> aim(x, letter, lift.id, k, today) } } },
                            onUntick = { k -> once(lift.id to k) { changeW { untickSet(it, letter, lift, k, today) } } },
                            onEdit = { k -> editing = lift to k },
                            onType = { k -> typing = lift to k },
                            onAdd = { changeW { addSetToday(it, letter, lift.id, today) } },
                            onStartTimed = { k, secs -> startTimed(secs, lift.name) { x -> aim(x, letter, lift.id, k, today) } },
                            onStartSet = { k -> askNotifications(); Timers.cancel(ctx, Timers.REST); changeW { startSet(aim(it, letter, lift.id, k, today)) } },
                            onStopTimer = { Timers.cancel(ctx, Timers.SET); changeW { it.copy(setStart = null, setEnd = null) } },
                        )
                        return@items
                    }
                    val done = setsDone(p, lift)
                    val state = when {
                        lift.id in p.skipped -> MoveState.Skipped
                        done >= lift.sets -> MoveState.Done
                        held == null && next is Next.Lifting && next.lift.id == lift.id -> MoveState.Now
                        else -> MoveState.Todo
                    }
                    MoveRow(
                        lift.name, liftMeta(lift), lift.anim?.let { anims[it] }, state,
                        progress = if (done > 0 && state != MoveState.Done) done / lift.sets.toFloat() else null,
                        onClick = { opened = lift.id },
                        onAction = { doNow(letter, lift.id) },
                        actionLabel = "Do ${lift.name} now",
                        weight = liftWeight(lift),
                    )
                }
            }
            if (fin != null) {
                item(key = "fin") {
                    if (listMode && next is Next.Fin) { upNext(); return@item }
                    val state = when {
                        p.fin -> MoveState.Done
                        "fin" in p.skipped -> MoveState.Skipped
                        held == null && next is Next.Fin -> MoveState.Now
                        else -> MoveState.Todo
                    }
                    MoveRow(
                        "Finisher", "${fin.minutes} min",
                        fin.parts.firstOrNull()?.anim?.let { anims[it] }, state,
                        onClick = { if (p.fin) changeW { setFinisherDone(it, letter, false, today) } else doNow(letter, "fin") },
                        onAction = { doNow(letter, "fin") },
                        actionLabel = "Do the finisher now",
                        weight = if (p.rounds > 0) "${p.rounds} " + (if (p.rounds == 1) "round" else "rounds") else null,
                    )
                }
            }
            if (anyDone(p) && next != Next.Done) {
                item { BigButton("Finish workout", { confirmFinish = letter }, Modifier.padding(top = 8.dp), icon = Icons.Filled.Check, tonal = true, height = 56.dp) }
            }
        }
        val acts = d.days[today]?.act.orEmpty()
        item { Header("Activity", action = acts.takeIf { it.isNotEmpty() }?.let { "${fmt(it.sumOf { a -> a.kcal })} kcal" }) }
        item { ActivityCard(acts, onOpen = { a -> sessionOf(w, a)?.let { nav.push("history/${it.t}") } ?: run { actDetail = a } }, onAdd = { nav.push("activity") }) }
        val recent = w.sessions.takeLast(3).reversed()
        if (recent.isNotEmpty()) {
            item { Header("Recent workouts", action = "All", onAction = { nav.push("history") }) }
            item { Group { recent.forEach { s -> row { SessionRow(it, w, s, today) { nav.push("history/${s.t}") } } } } }
        }
    }

    if (switching) {
        WorkoutSwitcher(
            plansOf(w), current = letter, planned = letterOn(w.copy(picked = null, pickedDay = null), today, today),
            onPick = { id -> switching = false; if (id != letter) changeW("Today: ${planName(w, id)}") { pickWorkout(it, id, today) } },
            onPlan = { switching = false; nav.push("plan") },
            onDismiss = { switching = false },
        )
    }
    val l0 = letter
    val openLift = opened?.let { id -> l0?.let { liftsOf(w, it, today).firstOrNull { x -> x.id == id } } }
    if (l0 != null && openLift != null) {
        val p = progressOf(w, l0)
        val next = nextUp(w, l0, today)
        val base = baseIdOf(openLift.id)
        // What the plan has here: the one before today's swap, or for an older swap the built-in exercise.
        val planned = p.base?.firstOrNull { baseIdOf(it.id) == base }?.takeIf { it.id != openLift.id }
        val back = if (planned == null || planned.id == base) null else Swap(planned.name, planned.ex, planned.anim)
        val canGoBack = (planned != null || openLift.id != base) && liftsOf(w, l0, today).none { it.id == (planned?.id ?: base) }
        ExerciseSheet(
            lift = openLift, anim = openLift.anim?.let { anims[it] }, p = p, done = setsDone(p, openLift),
            skipped = openLift.id in p.skipped, current = next is Next.Lifting && next.lift.id == openLift.id,
            suggest = w.suggest[openLift.id], swapped = openLift.id != base, step = w.step,
            onDismiss = { opened = null },
            onDoNow = { opened = null; doNow(l0, openLift.id) },
            onSet = { k -> if (setIsDone(p, openLift.id, k)) editing = openLift to k else changeW { editSet(it, l0, openLift, k, defaultSet(it, l0, openLift, k), today) } },
            onType = { k -> typing = openLift to k },
            onKg = { kg -> changeW { setKg(it, openLift.id, kg) } },
            onSkip = { changeW { toggleSkip(it, l0, openLift.id, today) } },
            onUseSuggestion = { changeW("${openLift.name}: ${kg1(w.suggest[openLift.id] ?: openLift.kg)} kg from now on") { applySuggestion(it, openLift.id) } },
            onDismissSuggestion = { changeW { dismissSuggestion(it, openLift.id) } },
            onHowTo = openLift.ex?.let { id -> { opened = null; nav.push("ex/$id") } },
            onSwap = if (BASE.values.any { ls -> ls.any { it.id == base } }) ({ opened = null; nav.push("library/swap/${seg(openLift.id)}/${seg(openLift.name)}") }) else null,
            onUnswap = if (canGoBack) ({ changeW("Back to the plan's exercise") { swapLift(forToday(it, l0, today), openLift.id, back) } }) else null,
            onDelete = { opened = null; changeW("Removed ${openLift.name}", long = true) { removeCustom(forToday(it, l0, today), l0, openLift.id) } },
            onEdit = { opened = null; nav.push("plan/$l0/${seg(openLift.id)}") },
            onExtra = { changeW { addSetToday(it, l0, openLift.id, today) } },
        )
    }
    actDetail?.let { a ->
        ActivityDialog(
            a, onDismiss = { actDetail = null },
            onAgain = {
                actDetail = null
                val copy = a.copy(id = newId(), t = System.currentTimeMillis(), src = "again")
                change("${a.name} logged") { it.withDay(today) { l -> l.copy(act = l.act + copy) } }
            },
            onDelete = {
                actDetail = null
                change("Deleted ${a.name}", long = true) { it.withDay(today) { l -> l.copy(act = l.act.filter { x -> x.id != a.id }) } }
            },
        )
    }
    typing?.let { (lift, k) ->
        val l = letter ?: return@let
        SetTypeSheet(
            lift, k, onDismiss = { typing = null },
            onPick = { t -> typing = null; changeW { setTypeToday(it, l, lift.id, k, t, today) } },
            onRemove = if (lift.sets > 1) ({ typing = null; changeW("Set removed", long = true) { removeSetToday(it, l, lift.id, k, today) } }) else null,
        )
    }
    addFor?.let { start ->
        AddLiftDialog(
            w, null, start, fixed = false, onDismiss = { addFor = null },
            onLibrary = { l -> addFor = null; nav.push("library/add/$l/today") },
        ) { n ->
            addFor = null
            changeW("Added ${n.name} to ${planName(w, n.letter)}") { addCustom(forToday(it, n.letter, today), n.letter, n.name, n.sets, n.reps, n.kg) }
        }
    }
    editing?.let { (lift, k) ->
        val l = letter ?: return@let
        val log = logOf(progressOf(w, l), lift.id, k) ?: defaultSet(w, l, lift, k)
        SetDialog(
            title = setTitle(lift, k), start = log, step = w.step, timed = isTimed(repsAt(lift, k)),
            onDismiss = { editing = null },
            onSave = { s -> editing = null; changeW { editSet(it, l, lift, k, s, today) } },
            onUntick = { editing = null; changeW { untickSet(it, l, lift, k, today) } },
        )
    }
    confirmFinish?.let { l ->
        val name = planName(w, l)
        val changes = remember(w, l) { planChanges(w, l, today) }
        fun finishNow(keep: Set<String>) {
            confirmFinish = null
            val records = newRecords(w.sessions, liftLogs(w, l, today))
            Timers.cancel(ctx, Timers.REST)
            Timers.cancel(ctx, Timers.FINISHER)
            once { change(if (records.isNotEmpty()) "New best: " + records.joinToString(", ") else "$name done", long = true) { finishKeeping(it, l, today, keep) } }
        }
        val left = setsLeft(w, l, today)
        if (changes.isNotEmpty()) {
            FinishSheet(name, changes, left, anims, onDismiss = { confirmFinish = null }, onSave = { finishNow(it) }, onToday = { finishNow(emptySet()) })
            return@let
        }
        val then = remember(w, l) { nextLine(finishWorkout(d, l, today).workout, today) }
        AlertDialog(
            onDismissRequest = { confirmFinish = null },
            title = { Text("Finish $name?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (left > 0) Text(leftText(left), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    if (then != null) Text("Next: $then")
                }
            },
            confirmButton = {
                TextButton(onClick = { finishNow(emptySet()) }) { Text("Finish") }
            },
            dismissButton = { TextButton(onClick = { confirmFinish = null }) { Text("Not yet") } },
        )
    }
}

/** "4 × 6–10"; the weight goes beside it (see [liftWeight]) and the sets done show as a bar. */
fun liftMeta(l: Lift): String = if (l.rows == null) "${l.sets} × ${l.reps}" else setsText(l.sets)

/** "10 kg", or nothing for a bodyweight move. */
fun liftWeight(l: Lift): String? = (l.load ?: l.kg).takeIf { it > 0 }?.let { "${kg1(it)} kg" }

/** A finished workout's minutes, sets and finisher rounds, for [Stats]. */
fun sessionStats(s: Session): List<Pair<String, String>> =
    listOfNotNull("${s.minutes}" to "min", "${s.sets}" to if (s.sets == 1) "set" else "sets", if (s.rounds > 0) "${s.rounds}" to (if (s.rounds == 1) "round" else "rounds") else null)

@Composable
fun AnimBox(anim: Anim?, modifier: Modifier = Modifier, still: Float? = null, background: Color = MaterialTheme.colorScheme.surfaceContainerLowest, interactive: Boolean = true, lit: Set<String>? = null, faint: Set<String> = emptySet()) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(background)) {
        if (anim != null) ExerciseAnimation(anim, background, Modifier.fillMaxSize().padding(4.dp), still = still, interactive = interactive, lit = lit, faint = faint)
    }
}

/** "3 sets left", for a workout finished before the end. */
fun leftText(sets: Int) = if (sets == 1) "1 set left" else "$sets sets left"

/** Where an exercise is on the page in the list view, after the header, the warm-up and the names of supersets. */
private fun listPlace(w: WorkoutState, letter: String, liftId: String, today: String): Int {
    var i = if (hasWarmup(w, letter)) 3 else 2
    for (block in blocks(liftsOf(w, letter, today))) {
        if (block.size > 1) i++
        val k = block.indexOfFirst { it.id == liftId }
        if (k >= 0) return i + k
        i += block.size
    }
    return 0
}

/** The muscles that help in exercise [id] (its secondary muscles), to glow softly beside the main ones. */
@Composable
fun helpersOf(id: String?): Set<String> {
    val all = rememberExercises()
    return remember(all, id) { all?.firstOrNull { it.id == id }?.let { litFor(it.sm) }.orEmpty() }
}

/** What the workout asks for next, pinned under the page so it never has to be scrolled to. */
@Composable
private fun NextBar(
    w: WorkoutState, next: Next, held: Boolean, log: SetLog?, timeSets: Boolean, onDone: (SetLog?) -> Unit, onResume: () -> Unit,
    onStartSet: () -> Unit, onStartTimed: (Int) -> Unit, onStartFinisher: (Finisher) -> Unit, onFinish: () -> Unit,
) {
    val t = rememberTime(w, next is Next.Lifting)
    val low = lowScreen()
    @Composable
    fun Main(text: String, icon: ImageVector, enabled: Boolean = true, run: () -> Unit) =
        BigButton(text, run, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), icon = icon, enabled = enabled, height = if (low) 48.dp else 60.dp)
    val seconds = log?.reps ?: 30
    when {
        next == Next.Done -> Main("Finish workout", Icons.Filled.Check, run = onFinish)
        held -> Main("Start " + when (next) { is Next.WarmUp -> next.warm.name; is Next.Lifting -> next.lift.name; else -> "finisher" }, Icons.Filled.PlayArrow, run = onResume)
        next is Next.Fin -> if (w.finisherEnd == null) Main("Start ${next.finisher.minutes}:00 timer", Icons.Filled.Timer) { onStartFinisher(next.finisher) } else Main("Mark done", Icons.Filled.Check) { onDone(null) }
        next is Next.WarmUp -> Main("Done", Icons.Filled.Check) { onDone(null) }
        t.countdown -> Main(if (t.readying) "Get ready" else "Done at ${t.elapsed} s", Icons.Filled.Check, enabled = !t.readying) { onDone(log?.copy(reps = t.elapsed, sec = t.elapsed)) }
        t.timing -> Main("Log set", Icons.Filled.Check) { onDone(log) }
        next is Next.Lifting && isTimed(repsAt(next.lift, next.setNo)) -> Main("Start $seconds s", Icons.Filled.Timer) { onStartTimed(seconds) }
        timeSets -> Main("Start set", Icons.Filled.PlayArrow, run = onStartSet)
        else -> Main("Log set", Icons.Filled.Check) { onDone(log) }
    }
}

@Composable
private fun UpNext(
    w: WorkoutState, letter: String, next: Next, anims: Map<String, Anim>, timeSets: Boolean, p: Progress, soundOn: Boolean,
    log: SetLog?, onLog: (SetLog) -> Unit, held: String?, restFirst: Int, onToggleSound: () -> Unit, onRestFirst: (Int) -> Unit,
    onDone: (SetLog?) -> Unit, onSkip: () -> Unit, onMoreRest: () -> Unit, onStopRest: () -> Unit, onHowTo: (String) -> Unit,
    onCancelSet: () -> Unit, onStopFinisher: () -> Unit, onRounds: (Int) -> Unit,
) {
    val time = rememberTime(w, next is Next.Lifting)
    val now = time.now
    val restEnd = w.restEnd ?: 0L
    val finEnd = w.finisherEnd ?: 0L
    val setStart = w.setStart
    val setEnd = w.setEnd
    val resting = time.resting
    val timing = time.timing
    val countdown = time.countdown
    val readying = time.readying
    val readyLeft = time.readyLeft
    val restLeft = time.restLeft
    val timedMove = next is Next.Lifting && isTimed(repsAt(next.lift, next.setNo))
    val on = MaterialTheme.colorScheme.onSurface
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
    val quiet = ButtonDefaults.textButtonColors(contentColor = on)
    // A lift gets the ring: one arc per set around the move, with whichever clock is running beside it.
    val ringMode = next is Next.Lifting && held == null
    // On its side the ring and the steppers stand next to each other, so both fit on the screen.
    val low = sideways()
    val steppers: @Composable (Modifier) -> Unit = steppers@{ m ->
        val l = log
        if (next !is Next.Lifting || l == null || held != null) return@steppers
        Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Timed moves count seconds in fives; bodyweight moves have no weight to step.
            val by = if (timedMove) 5 else 1
            if (!countdown) BigStepper(
                if (timedMove) "Seconds" else "Reps", "${l.reps}",
                onMinus = { onLog(l.copy(reps = (l.reps - by).coerceAtLeast(1))) },
                onPlus = { onLog(l.copy(reps = (l.reps + by).coerceAtMost(if (timedMove) 600 else 99))) },
                minusEnabled = l.reps > 1, typed = Typed(if (timedMove) Ranges.SECONDS else Ranges.REPS, whole = true) { onLog(l.copy(reps = it.toInt())) },
                hint = Regex("\\s*(s|sec|secs|seconds)\\b").replace(repsAt(next.lift, next.setNo), ""),
            )
            if (!isBodyweight(next.lift) || l.kg > 0) BigStepper(
                "kg", kg1(l.kg), { onLog(l.copy(kg = roundKg((l.kg - w.step).coerceAtLeast(0.0)))) }, { onLog(l.copy(kg = roundKg(l.kg + w.step))) },
                minusEnabled = l.kg > 0, typed = Typed(Ranges.LOAD, "kg") { onLog(l.copy(kg = roundKg(it))) },
            )
        }
    }
    FitCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (resting) "REST" else if (readying) "GET READY" else if (countdown) "GO" else if (timing) "SET IN PROGRESS" else if (held != null) "DONE" else if (next == Next.Done) "" else "UP NEXT", style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp), color = MaterialTheme.colorScheme.primary, modifier = if (low && ringMode) Modifier.padding(end = 16.dp) else Modifier.weight(1f))
            if (low && next is Next.Lifting && ringMode) {
                Text(next.lift.name, style = MaterialTheme.typography.headlineSmall, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (exId != null) IconButton(onClick = { onHowTo(exId) }) { Icon(Icons.Outlined.Info, contentDescription = "How to do ${next.lift.name}", tint = on) }
            }
            IconButton(onClick = onToggleSound, modifier = Modifier.size(40.dp)) {
                Icon(if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, contentDescription = if (soundOn) "Turn sounds off" else "Turn sounds on", tint = on)
            }
        }
        if (ringMode) {
            val lift = (next as Next.Lifting).lift
            val setNo = next.setNo
            if (!low) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(lift.name, style = MaterialTheme.typography.headlineMedium, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (exId != null) IconButton(onClick = { onHowTo(exId) }) { Icon(Icons.Outlined.Info, contentDescription = "How to do ${lift.name}", tint = on) }
            }
            next.partner?.let { if (!resting) Text("Then ${it.name}", style = MaterialTheme.typography.titleSmall, color = on, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            val restFrom = w.restStart?.takeIf { it < restEnd } ?: (restEnd - restLeft * 1000L)
            val fill = when {
                resting || readying -> 0f
                countdown -> ((now - setStart!!).toFloat() / (setEnd!! - setStart).coerceAtLeast(1)).coerceIn(0f, 1f)
                else -> 1f
            }
            val inner = when {
                resting -> ((restEnd - now).toFloat() / (restEnd - restFrom).coerceAtLeast(1)).coerceIn(0f, 1f)
                readying -> ((setStart!! - now).toFloat() / (GET_READY * 1000f)).coerceIn(0f, 1f)
                else -> null
            }
            Row(Modifier.fillMaxWidth().padding(top = if (low) 4.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                SetRing(lift.sets, done = setNo - 1, doneSets = (1..lift.sets).filter { setIsDone(p, lift.id, it) }.toSet(), current = setNo, fill = fill, inner = inner, anim = anim, filling = countdown && !readying, faint = helpersOf(exId))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    val big = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum")
                    val of = setTitle(lift, setNo)
                    val plainSet = rowAt(lift, setNo).type == SetType.Normal
                    when {
                        resting -> {
                            Fit(clock(restEnd - now), big, color = on)
                            Text(if (plainSet) "Set ${setBadge(lift, setNo)} next" else "$of next", style = MaterialTheme.typography.titleMedium, color = on)
                        }
                        readying -> {
                            Text("$readyLeft", style = big, color = on)
                            Text(of, style = MaterialTheme.typography.titleMedium, color = on)
                        }
                        countdown -> {
                            Fit(clock(setEnd!! - now), big, color = on)
                            Text(of, style = MaterialTheme.typography.titleMedium, color = on)
                        }
                        timing -> {
                            Fit(clock(now - setStart!!), big, color = on)
                            Text(of, style = MaterialTheme.typography.titleMedium, color = on)
                        }
                        else -> {
                            Text(if (plainSet) "SET" else of.uppercase(), style = MaterialTheme.typography.labelLarge, color = on)
                            Text(setBadge(lift, setNo), style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.Bold), color = on)
                            if (plainSet) Text("of ${rowsOf(lift).count { it.type == SetType.Normal }}", style = MaterialTheme.typography.titleMedium, color = on)
                            lastSet(w, letter, lift, setNo)?.let { s ->
                                Fit("Last " + setText(s, timedMove), MaterialTheme.typography.bodyMedium, Modifier.padding(top = 6.dp), on)
                            }
                        }
                    }
                }
                if (low) steppers(Modifier.weight(2f).padding(start = 16.dp))
            }
            if (resting) Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("+30 s", onMoreRest, Modifier.weight(1f), tonal = true, height = 56.dp)
                BigButton("Skip rest", onStopRest, Modifier.weight(1f), tonal = true, height = 56.dp)
            }
        } else if (resting) {
            Text(clock(restEnd - now), style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 84.sp), color = on)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton("+30 s", onMoreRest, Modifier.weight(1f), tonal = true, height = 56.dp)
                BigButton("Skip rest", onStopRest, Modifier.weight(1f), tonal = true, height = 56.dp)
            }
            Spacer(Modifier.height(16.dp))
            Text("THEN", style = MaterialTheme.typography.titleSmall, color = on)
        } else if (countdown) {
            Text(if (readying) "$readyLeft" else clock(setEnd!! - now), style = MaterialTheme.typography.displayLarge.copy(fontSize = 80.sp, lineHeight = 84.sp), color = on)
            val total = (setEnd!! - setStart!!).coerceAtLeast(1)
            LinearProgressIndicator(
                progress = { if (readying) 0f else ((now - setStart).toFloat() / total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = on, trackColor = on.copy(alpha = 0.2f), drawStopIndicator = {},
            )
            Text(if (readying) "Get into position" else "Keep going", style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(16.dp))
        } else if (held != null) {
            // The exercise is finished: say so, show what's next, and wait for the person to start it.
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = on, modifier = Modifier.size(32.dp))
                Text(held, style = MaterialTheme.typography.headlineSmall, color = on, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp).weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Text("NEXT", style = MaterialTheme.typography.titleSmall, color = on)
        }
        val (title, sub, note) = when (next) {
            is Next.WarmUp -> Triple(next.warm.name, next.warm.amount, "")
            is Next.Lifting -> Triple(
                next.lift.name,
                setTitle(next.lift, next.setNo),
                next.partner?.let { "Then ${it.name}" }.orEmpty(),
            )
            is Next.Fin -> Triple("Finisher", "${next.finisher.minutes} min, as many rounds as you can", "")
            Next.Done -> Triple("All done", "Finish the workout to log it.", "")
        }
        if (!ringMode) Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = on)
                Text(sub, style = MaterialTheme.typography.titleMedium, color = on, modifier = Modifier.padding(top = 2.dp))
                if (note.isNotEmpty() && !resting) Text(note, style = MaterialTheme.typography.bodyMedium, color = on, modifier = Modifier.padding(top = 6.dp))
                if (exId != null && !resting && !countdown) {
                    OutlinedButton(
                        onClick = { onHowTo(exId) }, modifier = Modifier.padding(top = 10.dp).heightIn(min = 44.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = on), border = BorderStroke(1.dp, on.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  How to", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            if (anim != null && next !is Next.Fin) {
                Spacer(Modifier.width(12.dp))
                AnimBox(anim, Modifier.size(if (resting || held != null || countdown) 88.dp else 112.dp), interactive = false)
            }
        }
        if (!low) steppers(Modifier.padding(top = 16.dp))
        if (next is Next.Fin && !resting && held == null) {
            val f = next.finisher
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                f.parts.forEach { m ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = m.ex != null, onClickLabel = "How to do ${m.name}") { m.ex?.let(onHowTo) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AnimBox(anims[m.anim], Modifier.fillMaxWidth().aspectRatio(1f), interactive = false)
                        Tight { Text(m.name, style = MaterialTheme.typography.labelLarge, color = on, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
                    }
                }
            }
            val running = finEnd > now
            if (running) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = on, modifier = Modifier.size(28.dp))
                    Text(clock(finEnd - now), style = MaterialTheme.typography.displayMedium, color = on, modifier = Modifier.padding(start = 8.dp).weight(1f))
                    TextButton(onClick = onStopFinisher, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop", style = MaterialTheme.typography.titleSmall) }
                }
            }
            BigStepper("Rounds", "${p.rounds}", { onRounds(p.rounds - 1) }, { onRounds(p.rounds + 1) }, Modifier.padding(top = 12.dp), minusEnabled = p.rounds > 0, typed = Typed(0.0..99.0, whole = true) { onRounds(it.toInt()) })
        }
        if (timing && setStart != null && !countdown && !ringMode) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = on, modifier = Modifier.size(28.dp))
                Text(clock(now - setStart), style = MaterialTheme.typography.displayMedium, color = on, modifier = Modifier.padding(start = 8.dp).weight(1f))
                Text("SET TIME", style = MaterialTheme.typography.titleSmall, color = on)
            }
        }
        if (held != null && !resting) {
            FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (restFirst > 0) TextButton(onClick = { onRestFirst(restFirst) }, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Rest ${clock(restFirst * 1000L)} first", style = MaterialTheme.typography.titleSmall)
                } else Spacer(Modifier.width(1.dp))
                TextButton(onClick = onSkip, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip it", style = MaterialTheme.typography.titleSmall) }
            }
        }
        if (next != Next.Done && !resting && held == null) {
            FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                when {
                    next is Next.Lifting && timing -> TextButton(onClick = onCancelSet, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop timer", style = MaterialTheme.typography.titleSmall) }
                    next is Next.Lifting && (timeSets || timedMove) -> TextButton(onClick = { onDone(log) }, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Log without timing", style = MaterialTheme.typography.titleSmall) }
                    next is Next.Fin && w.finisherEnd == null -> TextButton(onClick = { onDone(null) }, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Mark done", style = MaterialTheme.typography.titleSmall) }
                    else -> Spacer(Modifier.width(1.dp))
                }
                TextButton(onClick = onSkip, colors = quiet, modifier = Modifier.heightIn(min = 48.dp)) { Text("Skip", style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

/**
 * The current lift's sets as a ring of arcs around its move: done arcs solid, the set now thick in the accent colour,
 * the rest faint. [fill] is how much of the current arc is lit (a timed move fills as it runs); [inner] is a thin
 * ring inside that empties as a rest or a get-ready counts down.
 */
@Composable
fun SetRing(sets: Int, done: Int, current: Int, fill: Float, inner: Float?, anim: Anim?, size: Dp = 156.dp, filling: Boolean = false, faint: Set<String> = emptySet(), doneSets: Set<Int> = (1..done).toSet()) {
    val on = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size).semantics { contentDescription = "Set $current of $sets" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val thin = 8.dp.toPx()
            val thick = 14.dp.toPx()
            val r = (this.size.minDimension - thick) / 2
            val n = sets.coerceAtLeast(1)
            val each = 360f / n
            val gap = if (n == 1) 0f else minOf(14f, each * 0.3f)
            fun arc(color: Color, startDeg: Float, sweepDeg: Float, width: Float) {
                // Round ends stick out past the arc, so pull them in by half the line's width.
                val cap = if (n == 1) 0f else Math.toDegrees((width / 2 / r).toDouble()).toFloat()
                val s = sweepDeg - 2 * cap
                if (s <= 0.5f && n > 1) return
                drawArc(color, startDeg + cap, s.coerceAtLeast(0.5f), false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(width, cap = StrokeCap.Round))
            }
            for (i in 1..n) {
                val start = -90f + (i - 1) * each + gap / 2
                val sweep = each - gap
                when {
                    i in doneSets -> arc(on, start, sweep, thin)
                    i == current -> {
                        arc(on.copy(alpha = 0.22f), start, sweep, thick)
                        if (fill > 0f) {
                            val cap = Math.toDegrees((thick / 2 / r).toDouble()).toFloat()
                            // A set under way fills in the colour of done sets; a set waiting to start is the accent.
                            arc(if (filling) on else accent, start, (sweep - 2 * cap) * fill + 2 * cap, thick)
                        }
                    }
                    else -> arc(on.copy(alpha = 0.28f), start, sweep, thin)
                }
            }
            if (inner != null) {
                val w = 4.dp.toPx()
                val ri = r - thick / 2 - 7.dp.toPx()
                drawCircle(on.copy(alpha = 0.16f), ri, style = Stroke(w))
                if (inner > 0f) drawArc(accent, -90f, 360f * inner, false, Offset(center.x - ri, center.y - ri), Size(2 * ri, 2 * ri), style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        if (anim != null) AnimBox(anim, Modifier.size(size - 56.dp).clip(CircleShape), interactive = false, faint = faint)
    }
}


/** What was just finished: the warm-up, one exercise, or a superset's exercises. */
fun heldName(lifts: List<Lift>, id: String): String {
    if (id == "warm") return "Warm-up"
    val block = blocks(lifts).firstOrNull { b -> b.any { it.id == id } }
    return block?.joinToString(" + ") { it.name } ?: lifts.firstOrNull { it.id == id }?.name ?: "Exercise"
}

/** What the date strip shows under a day: the workout's letter, "Rest", or a tick once done. */
fun dayBadge(w: WorkoutState, day: String, today: String): String? = when {
    day < today -> if (w.sessions.any { it.day == day }) "✓" else null
    else -> letterOn(w, day, today) ?: if (day == today && doneToday(w, today)) "✓" else "Rest"
}

@Composable
fun SetDialog(title: String, start: SetLog, step: Double, onDismiss: () -> Unit, onSave: (SetLog) -> Unit, onUntick: (() -> Unit)?, timed: Boolean = false) {
    var s by rememberSaveable(stateSaver = jsonSaver<SetLog>()) { mutableStateOf(start) }
    val what = if (timed) "Seconds" else "Reps"
    val by = if (timed) 5 else 1
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(what, modifier = Modifier.weight(1f))
                    Stepper("${s.reps}", { s = s.copy(reps = (s.reps - by).coerceAtLeast(1)) }, { s = s.copy(reps = (s.reps + by).coerceAtMost(600)) }, what.lowercase(), minusEnabled = s.reps > 1, typed = Typed(Ranges.SECONDS, whole = true) { s = s.copy(reps = it.toInt()) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("kg", modifier = Modifier.weight(1f))
                    Stepper(kg1(s.kg), { s = s.copy(kg = roundKg((s.kg - step).coerceAtLeast(0.0))) }, { s = s.copy(kg = roundKg(s.kg + step)) }, "kg", minusEnabled = s.kg > 0, typed = Typed(Ranges.LOAD, "kg") { s = s.copy(kg = roundKg(it)) })
                }
                if (onUntick != null) TextButton(onClick = onUntick) { Text("Untick this set") }
            }
        },
        // A timed set lasted as long as it now says.
        confirmButton = { TextButton(onClick = { onSave(if (timed && s.sec != null) s.copy(sec = s.reps) else s) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
