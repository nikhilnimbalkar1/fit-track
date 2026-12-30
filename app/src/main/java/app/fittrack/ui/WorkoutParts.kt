package app.fittrack.ui

import app.fittrack.data.Ranges
import androidx.compose.material3.ButtonDefaults
import app.fittrack.system.Sounds
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import app.fittrack.data.logOf
import app.fittrack.data.setBadge
import app.fittrack.data.setIsDone
import app.fittrack.data.setTitle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fittrack.anim.Anim
import app.fittrack.data.Lift
import app.fittrack.data.Phase
import app.fittrack.data.Progress
import app.fittrack.data.Session
import app.fittrack.data.Warm
import app.fittrack.data.WorkoutPlan
import app.fittrack.data.kg1
import app.fittrack.data.mmss
import app.fittrack.data.planName

enum class MoveState { Todo, Now, Done, Skipped }

/**
 * One move as a short row: moving picture, name, one line of detail, and one round button on the right.
 * Tapping the row opens its details; the button does it now (or shows that it's done or under way).
 */
@Composable
fun MoveRow(
    title: String, meta: String, anim: Anim?, state: MoveState,
    onClick: () -> Unit, onAction: () -> Unit, actionLabel: String,
    progress: Float? = null, weight: String? = null,
) {
    val c = MaterialTheme.colorScheme
    FitCard(onClick = onClick, border = if (state == MoveState.Now) BorderStroke(2.dp, c.primary) else null, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimBox(anim, Modifier.size(56.dp), background = c.surfaceContainerHighest, interactive = false)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (state == MoveState.Skipped) TextDecoration.LineThrough else null,
                    color = if (state == MoveState.Done || state == MoveState.Skipped) c.onSurfaceVariant else c.onSurface,
                )
                if (state == MoveState.Skipped) Text("Skipped", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                else Facts(meta, weight)
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress }, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp),
                    )
                }
            }
            when (state) {
                MoveState.Done -> Box(Modifier.size(48.dp).clip(CircleShape).background(c.primary).semantics { contentDescription = "$title done" }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(26.dp))
                }
                MoveState.Now -> Box(Modifier.heightIn(min = 32.dp).clip(CircleShape).background(c.primary).padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Text("Now", style = MaterialTheme.typography.labelLarge, color = c.onPrimary)
                }
                else -> FilledTonalIconButton(onClick = { Sounds.click(); onAction() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = actionLabel, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

/** The warm-up folded into one card; it opens while it's under way, and any time you tap it. */
@Composable
fun WarmupCard(moves: List<Warm>, p: Progress, anims: Map<String, Anim>, current: String?, onToggle: (String) -> Unit, onHowTo: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val done = moves.count { it.id in p.warm }
    val all = done == moves.size
    var open by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val expanded = open ?: (current != null)
    FitCard(padding = 12.dp) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = if (expanded) "Fold the warm-up" else "Show the warm-up") { open = !expanded }
                .semantics { stateDescription = if (expanded) "Open" else "Folded" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(if (all) c.primary else c.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                Icon(if (all) Icons.Filled.Check else Icons.Filled.SelfImprovement, contentDescription = null, tint = if (all) c.onPrimary else c.primary, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Warm-up", style = MaterialTheme.typography.titleMedium)
                Text(if (all) "Done" else if (done > 0) "$done of ${moves.size}" else "${moves.size} moves", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = c.onSurfaceVariant)
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                moves.forEach { wu ->
                    val on = wu.id in p.warm
                    val now = wu.id == current
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (now) c.primaryContainer else c.surfaceContainer)
                            .clickable(onClickLabel = if (on) "Mark ${wu.name} not done" else "Mark ${wu.name} done") { if (on) Sounds.click() else Sounds.done(); onToggle(wu.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimBox(
                            wu.anim?.let { anims[it] },
                            Modifier.size(56.dp).then(if (wu.ex != null) Modifier.clickable(onClickLabel = "How to do ${wu.name}") { onHowTo(wu.ex) } else Modifier),
                            background = c.surfaceContainerHighest, interactive = false,
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(wu.name, style = MaterialTheme.typography.titleMedium, color = if (on) c.onSurfaceVariant else c.onSurface)
                            Text(if (wu.id in p.skipped) "Skipped" else wu.amount, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(if (on) c.primary else c.surface)
                                .then(if (on) Modifier else Modifier.border(2.dp, c.outline, CircleShape))
                                .semantics { contentDescription = if (on) "${wu.name} done" else "${wu.name} not done" },
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(24.dp)) }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
    }
}

/** Today's workout name with a Change button, and one line of progress. */
/** Under the workout's name in the band: how many sets are done, a lighter week, and Change. */
@Composable
fun WorkoutBandExtra(phase: Phase?, done: Int, total: Int, onChange: () -> Unit, views: @Composable (Modifier) -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = tabColors()
    // On its side a phone has width to spare and no height, so everything shares one row.
    val low = lowScreen()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("$done / $total sets", style = MaterialTheme.typography.titleSmall, color = t.label)
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else done / total.toFloat() }, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
                color = c.primary, trackColor = c.surfaceContainer.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(8.dp),
            )
        }
        if (low) views(Modifier.padding(start = 16.dp).weight(1.2f))
        FilledTonalButton(
            onClick = onChange, modifier = Modifier.padding(start = 16.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = c.surfaceContainer, contentColor = c.primary),
        ) {
            Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(" Change")
        }
    }
    // Only a lighter week is worth a word: the numbers already show every other change.
    if (phase?.deload == true) Box(Modifier.padding(top = 10.dp)) { Pill("Deload week", c.tertiaryContainer, c.onTertiaryContainer) }
    if (!low) views(Modifier.padding(top = 14.dp).fillMaxWidth())
}

/** Pick today's workout from the saved ones; the planned one is marked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutSwitcher(plans: List<WorkoutPlan>, current: String?, planned: String?, onPick: (String) -> Unit, onPlan: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Choose today's workout", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
            plans.forEach { p ->
                val on = p.id == current
                FitCard(
                    onClick = { onPick(p.id) }, color = if (on) c.primaryContainer else c.surfaceContainer,
                    border = if (on) BorderStroke(2.dp, c.primary) else null, padding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlanBadge(p.id, selected = on)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(planName(p), style = MaterialTheme.typography.titleMedium)
                            Text(planSummary(p), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                        if (p.id == planned) Pill("Planned", c.secondaryContainer, c.onSecondaryContainer)
                    }
                }
            }
            TextButton(onClick = onPlan, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.EditCalendar, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("  Edit plan")
            }
        }
    }
}

@Composable
fun RestCard(next: String?, onChoose: () -> Unit) {
    val on = MaterialTheme.colorScheme.onSecondaryContainer
    FitCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.SelfImprovement, contentDescription = null, tint = on, modifier = Modifier.size(40.dp))
            Text("Rest day", style = MaterialTheme.typography.headlineMedium, color = on, modifier = Modifier.padding(top = 8.dp))
            if (next != null) Text("Next: $next", style = MaterialTheme.typography.bodyLarge, color = on, modifier = Modifier.padding(top = 4.dp))
            BigButton("Train anyway", onChoose, Modifier.padding(top = 16.dp), icon = Icons.Filled.PlayArrow, tonal = true, height = 56.dp)
        }
    }
}

@Composable
fun DoneCard(name: String?, s: Session?, next: String?, onChoose: () -> Unit, onOpen: (Long) -> Unit) {
    val on = MaterialTheme.colorScheme.onPrimaryContainer
    FitCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = on, modifier = Modifier.size(40.dp))
                Spacer(Modifier.weight(1f))
                if (s != null) TextButton(onClick = { onOpen(s.t) }, colors = ButtonDefaults.textButtonColors(contentColor = on), modifier = Modifier.heightIn(min = 48.dp)) { Text("Edit") }
            }
            Text(if (name != null) "$name done" else "Done for today", style = MaterialTheme.typography.headlineMedium, color = on, modifier = Modifier.padding(top = 8.dp))
            if (s != null) Stats(sessionStats(s), Modifier.padding(top = 12.dp), color = on, soft = on)
            if (next != null) Text("Next: $next", style = MaterialTheme.typography.bodyLarge, color = on, modifier = Modifier.padding(top = 12.dp))
            BigButton("Do another workout", onChoose, Modifier.padding(top = 16.dp), icon = Icons.Filled.Add, tonal = true, height = 56.dp)
        }
    }
}

/** Everything about one exercise, one tap away: do it now, its sets, weight, and changes to the plan. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExerciseSheet(
    lift: Lift, anim: Anim?, p: Progress, done: Int, skipped: Boolean, current: Boolean, suggest: Double?, swapped: Boolean, step: Double,
    onDismiss: () -> Unit, onDoNow: () -> Unit,
    onSet: (Int) -> Unit, onKg: (Double) -> Unit, onSkip: () -> Unit, onUseSuggestion: () -> Unit, onDismissSuggestion: () -> Unit,
    onHowTo: (() -> Unit)?, onSwap: (() -> Unit)?, onUnswap: (() -> Unit)?, onDelete: () -> Unit, onEdit: () -> Unit, onExtra: () -> Unit, onType: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimBox(anim, Modifier.size(112.dp), background = c.surfaceContainerHighest)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(lift.name, style = MaterialTheme.typography.headlineSmall)
                    Facts(liftMeta(lift), if (lift.rest > 0) "${lift.rest} s rest" else null, style = MaterialTheme.typography.bodyLarge)
                    if (onHowTo != null) TextButton(onClick = onHowTo, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp)); Text(" How to") }
                }
            }
            if (!current && done < lift.sets) BigButton(if (skipped) "Unskip and do it now" else "Do this now", onDoNow, icon = Icons.Filled.PlayArrow)
            if (suggest != null && !skipped) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.tertiaryContainer).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = c.onTertiaryContainer, modifier = Modifier.size(20.dp))
                    Text("  Ready for ${kg1(suggest)} kg", color = c.onTertiaryContainer, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onUseSuggestion, modifier = Modifier.heightIn(min = 48.dp)) { Text("Use it") }
                    IconButton(onClick = onDismissSuggestion) { Icon(Icons.Filled.Close, contentDescription = "Not yet", tint = c.onTertiaryContainer) }
                }
            }
            Column {
                Text("Sets", style = MaterialTheme.typography.titleSmall, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in 1..lift.sets) {
                        val on = setIsDone(p, lift.id, k)
                        val s = logOf(p, lift.id, k)
                        Box(
                            Modifier.heightIn(min = 56.dp).widthIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).background(if (on) c.primary else c.surfaceContainerHighest)
                                .combinedClickable(onLongClickLabel = "Change set type", onLongClick = { onType(k) }) { Sounds.click(); onSet(k) }
                                .semantics { contentDescription = "${setTitle(lift, k)}, " + if (on) "done" + (s?.let { ", " + setText(it) } ?: "") + ". Edit" else "not done. Mark done" }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                on && s != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(setText(s), style = MaterialTheme.typography.titleSmall, color = c.onPrimary)
                                    if (s.sec != null) Text(mmss(s.sec), style = MaterialTheme.typography.labelSmall, color = c.onPrimary)
                                }
                                on -> Icon(Icons.Filled.Check, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(20.dp))
                                else -> Text(setBadge(lift, k), style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                            }
                        }
                    }
                    if (lift.sets < 20) {
                        Box(
                            Modifier.heightIn(min = 56.dp).widthIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).border(1.5.dp, c.outline, RoundedCornerShape(28.dp))
                                .clickable(onClickLabel = "Add a set today") { onExtra() }.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                                Text("Set", style = MaterialTheme.typography.titleSmall, color = c.primary)
                            }
                        }
                    }
                }
            }
            BigStepper(if (lift.kg > 0) "Weight (kg)" else "Added weight (kg)", kg1(lift.kg), { onKg(lift.kg - step) }, { onKg(lift.kg + step) }, minusEnabled = lift.kg > 0, typed = Typed(Ranges.LOAD, "kg", set = onKg))
            if (lift.load != null) Text("Deload week: use about ${kg1(lift.load)} kg", style = MaterialTheme.typography.bodyMedium, color = c.tertiary, fontWeight = FontWeight.SemiBold)
            if (lift.tip.isNotEmpty()) Text(lift.tip, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Group {
                row { ListRow(it, "Sets, reps and rest", null, icon = Icons.Filled.Edit, onClick = onEdit) }
                if (onUnswap != null) row { ListRow(it, "Put the plan's exercise back", null, icon = Icons.Filled.SwapHoriz, onClick = onUnswap) }
                else if (onSwap != null) row { ListRow(it, "Swap for another exercise", null, icon = Icons.Filled.SwapHoriz, onClick = onSwap) }
                row { ListRow(it, if (skipped) "Unskip" else "Skip today", null, icon = Icons.Filled.SkipNext, onClick = onSkip) }
                row { ListRow(it, "Remove from today", null, icon = Icons.Filled.Delete, onClick = onDelete) }
            }
        }
    }
}
