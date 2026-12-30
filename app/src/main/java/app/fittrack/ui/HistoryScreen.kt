package app.fittrack.ui

import app.fittrack.data.with
import app.fittrack.data.inSeconds
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.LiftLog
import app.fittrack.data.Ranges
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.SetType
import app.fittrack.data.Store
import app.fittrack.data.WorkoutState
import app.fittrack.data.canReopen
import app.fittrack.data.deleteSession
import app.fittrack.data.editSession
import app.fittrack.data.reopenSession
import app.fittrack.data.sessionName
import kotlinx.coroutines.launch

/** Every finished workout, the newest first, a block for each month. */
@Composable
fun HistoryScreen(d: AppData) = Domain(Tab.Workout) {
    val nav = LocalNav.current
    val today = today()
    val w = d.workout
    ScreenScaffold("Finished workouts", onBack = nav.pop, edgeToEdgeBottom = true) {
        if (w.sessions.isEmpty()) item { Empty(Icons.Filled.FitnessCenter, "No finished workouts yet") }
        w.sessions.sortedWith(compareByDescending<Session> { it.day }.thenByDescending { it.t }).groupBy { it.day.take(7) }.forEach { (month, all) ->
            item(key = month) {
                Group(title = Day.monthYear(all.first().day)) { all.forEach { s -> row { SessionRow(it, w, s, today) { nav.push("history/${s.t}") } } } }
            }
        }
    }
}

@Composable
fun SessionRow(shape: Shape, w: WorkoutState, s: Session, today: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ListRow(
        shape, sessionName(w, s), Day.label(s.day, today),
        icon = Icons.Filled.CheckCircle, iconTint = c.onPrimaryContainer, iconBg = c.primaryContainer,
        onClick = onClick,
        trailing = { Text("${s.minutes} min", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, maxLines = 1) },
    )
}

/** One finished workout: its length, rounds and sets to correct, going on with it if it's today's, and deleting it. */
@Composable
fun SessionScreen(d: AppData, snack: SnackbarHostState, t: Long) = Domain(Tab.Workout) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val today = today()
    val w = d.workout
    val s = w.sessions.firstOrNull { it.t == t }
    // The set being changed: its exercise's place and its own.
    var editing by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
    if (s == null) {
        ScreenScaffold("Workout", onBack = nav.pop) { item { Empty(Icons.Filled.FitnessCenter, "Workout deleted") } }
        return@Domain
    }
    val name = sessionName(w, s)
    fun change(message: String? = null, f: (Session) -> Session) = nav.scope.launch {
        val x = Store.change(ctx) { editSession(it, t, f) }
        if (message != null) snack.undoable(ctx, message, x, long = true)
    }
    fun sets(message: String? = null, i: Int, f: (List<SetLog>) -> List<SetLog>) =
        change(message) { x -> x.copy(lifts = x.lifts.mapIndexed { n, l -> if (n == i) l.with(f(l.sets)) else l }) }

    val c = MaterialTheme.colorScheme
    ScreenScaffold(name, onBack = nav.pop, edgeToEdgeBottom = true) {
        item { Text(Day.label(s.day, today), style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp)) }
        item {
            FitCard(padding = 16.dp) {
                BigStepper(
                    "Minutes", "${s.minutes}", { change { it.copy(minutes = it.minutes - 1) } }, { change { it.copy(minutes = it.minutes + 1) } },
                    minusEnabled = s.minutes > 1, typed = Typed(Ranges.MINUTES, "minutes", whole = true) { v -> change { it.copy(minutes = v.toInt()) } },
                )
                if (s.rounds > 0) BigStepper(
                    "Rounds", "${s.rounds}", { change { it.copy(rounds = it.rounds - 1) } }, { change { it.copy(rounds = it.rounds + 1) } }, Modifier.padding(top = 12.dp),
                )
            }
        }
        if (s.lifts.isEmpty() && s.sets > 0) item { FitCard { Stats(listOf("${s.sets}" to if (s.sets == 1) "set" else "sets")) } }
        s.lifts.forEachIndexed { i, l ->
            item(key = "l-$i-${l.id}") {
                LoggedLift(
                    l, onSet = { k -> editing = i to k },
                    onRemove = { k -> sets("Set removed", i) { x -> x.filterIndexed { n, _ -> n != k } } },
                    onAdd = { sets(i = i) { x -> if (x.size < 20) x + x.last().copy(type = SetType.Normal, sec = null) else x } },
                )
            }
        }
        if (canReopen(w, s, today)) item {
            BigButton("Go on with it", {
                nav.scope.launch {
                    Store.change(ctx) { reopenSession(it, t, today) }
                    nav.tab(TAB_WORKOUT)
                }
            }, icon = Icons.Filled.PlayArrow, tonal = true, height = 56.dp)
        }
        item {
            TextButton(onClick = {
                nav.pop()
                nav.scope.launch { snack.undoable(ctx, "Deleted $name", Store.change(ctx) { deleteSession(it, t, today) }, long = true) }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = c.error)
                Text("Delete workout", style = MaterialTheme.typography.titleMedium, color = c.error, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
    editing?.let { (i, k) ->
        val log = s.lifts.getOrNull(i)?.sets?.getOrNull(k) ?: return@let
        SetDialog(
            s.lifts[i].name, log, w.step, timed = s.lifts[i].inSeconds, onDismiss = { editing = null },
            onSave = { x -> editing = null; sets(i = i) { all -> all.mapIndexed { n, o -> if (n == k) x else o } } },
            // The time a set took belongs to the set as it was.
            onUntick = null,
        )
    }
}

/** An exercise of a finished workout with a row for each set: tap one to change it, the cross takes it out. */
@Composable
private fun LoggedLift(l: LiftLog, onSet: (Int) -> Unit, onRemove: (Int) -> Unit, onAdd: () -> Unit) {
    val c = MaterialTheme.colorScheme
    FitCard(padding = 14.dp) {
        Text(l.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            l.sets.forEachIndexed { k, s ->
                // Its number among the ordinary sets, or the letter of its type.
                val badge = s.type.letter.ifEmpty { "${l.sets.take(k + 1).count { it.type == SetType.Normal }}" }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = "Change this set", role = Role.Button) { onSet(k) }.padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(c.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Text(badge, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    }
                    Text(setText(s, l.inSeconds), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    IconButton(onClick = { onRemove(k) }) { Icon(Icons.Filled.Close, contentDescription = "Remove set ${k + 1} of ${l.name}", tint = c.onSurfaceVariant) }
                }
            }
        }
        if (l.sets.size < 20) TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add a set of ${l.name}" }) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(22.dp))
            Text("Set", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 6.dp))
        }
    }
}
