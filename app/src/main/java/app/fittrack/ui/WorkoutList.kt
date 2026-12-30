package app.fittrack.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import app.fittrack.data.Ranges
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.anim.Anim
import app.fittrack.data.Lift
import app.fittrack.data.PlanChange
import app.fittrack.data.Progress
import app.fittrack.data.SetLog
import app.fittrack.data.SetType
import app.fittrack.data.WorkoutState
import app.fittrack.data.isBodyweight
import app.fittrack.data.isTimed
import app.fittrack.data.kg1
import app.fittrack.data.logOf
import app.fittrack.data.defaultSet
import app.fittrack.data.previousSet
import app.fittrack.data.repsAt
import app.fittrack.data.roundKg
import app.fittrack.data.rowAt
import app.fittrack.data.setBadge
import app.fittrack.data.setIsDone
import app.fittrack.data.setTitle
import app.fittrack.data.setsDone
import app.fittrack.system.Sounds

/** Ring or list: how today's workout is shown. The choice is remembered. */
@Composable
fun ViewSwitch(list: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.clip(CircleShape).background(c.surfaceContainer).padding(4.dp)) {
        listOf(Triple(false, "Ring", Icons.Filled.DataUsage), Triple(true, "List", Icons.AutoMirrored.Filled.FormatListBulleted)).forEach { (v, label, icon) ->
            val on = v == list
            Row(
                Modifier.weight(1f).height(44.dp).clip(CircleShape).background(if (on) c.primary else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { if (!on) { Sounds.click(); onChange(v) } },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = if (on) c.onPrimary else c.primary, modifier = Modifier.size(20.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, color = if (on) c.onPrimary else c.primary, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/** A set's type or number in a circle: W is saffron, D lavender and F clay; tapping it changes the type. */
@Composable
fun SetBadge(lift: Lift, k: Int, onClick: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    val t = when (rowAt(lift, k).type) {
        SetType.Normal -> null
        SetType.Warmup -> tabColors(Tab.Food)
        SetType.Drop -> tabColors(Tab.Progress)
        SetType.Failure -> tabColors(Tab.Today)
    }
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(t?.soft ?: c.surfaceContainerHighest)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Change set type", role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = setTitle(lift, k) },
        contentAlignment = Alignment.Center,
    ) { Text(setBadge(lift, k), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = t?.onSoft ?: c.onSurface) }
}

/** A logged or planned set in a few characters: "12 kg × 10", "10 reps" or "30 s". */
private fun rowText(lift: Lift, k: Int, s: SetLog) = if (isTimed(repsAt(lift, k))) "${s.reps} s" else setText(s)

/** The same, shorter still, for last time's set beside it. */
private fun shortText(lift: Lift, k: Int, s: SetLog) = when {
    isTimed(repsAt(lift, k)) -> "${s.reps} s"
    s.kg > 0 -> "${kg1(s.kg)} × ${s.reps}"
    else -> "${s.reps}"
}

/** Minus, value and plus in one pill, narrow enough for kg and reps to sit side by side. */
@Composable
private fun PillStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, minusEnabled: Boolean = true, typed: Typed? = null) {
    val c = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(60.dp).clip(CircleShape).background(c.surfaceContainerHighest), verticalAlignment = Alignment.CenterVertically) {
            StepButton(Icons.Filled.Remove, "Less ${label.lowercase()}", onMinus, Modifier.size(46.dp, 60.dp), minusEnabled, plain = true)
            StepValue(value, label.lowercase(), typed, MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp, lineHeight = 30.sp), Modifier.weight(1f))
            StepButton(Icons.Filled.Add, "More ${label.lowercase()}", onPlus, Modifier.size(46.dp, 60.dp), plain = true)
        }
    }
}

/**
 * One exercise in the list. Folded it is its name and a dash per set; open it has a row for every set, and the set to do
 * now ([current], from 1) is a box with its kg, reps and Done. Any other row can be ticked, unticked or changed.
 */
@Composable
fun SetListCard(
    w: WorkoutState, letter: String, lift: Lift, p: Progress, anims: Map<String, Anim>, current: Int?, open: Boolean, draft: SetLog?, stopwatch: Boolean, into: BringIntoViewRequester,
    onDraft: (SetLog) -> Unit, onOpen: () -> Unit, onFold: () -> Unit, onMore: () -> Unit, onChoose: (Int) -> Unit, onTick: (Int, SetLog) -> Unit,
    onUntick: (Int) -> Unit, onEdit: (Int) -> Unit, onType: (Int) -> Unit, onAdd: () -> Unit,
    onStartTimed: (Int, Int) -> Unit, onStartSet: (Int) -> Unit, onStopTimer: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val done = setsDone(p, lift)
    val skipped = lift.id in p.skipped
    val all = done >= lift.sets
    FitCard(padding = 12.dp) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .then(if (!open) Modifier.clickable(onClickLabel = "Show the sets", onClick = onOpen) else if (current == null) Modifier.clickable(onClickLabel = "Fold the sets", onClick = onFold) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimBox(lift.anim?.let { anims[it] }, Modifier.size(if (open) 48.dp else 52.dp), background = c.surfaceContainerHighest, interactive = false)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    lift.name, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    color = if (!open && (all || skipped)) c.onSurfaceVariant else c.onSurface, textDecoration = if (skipped) TextDecoration.LineThrough else null,
                )
                if (!open) SetDashes(lift, p)
            }
            if (open) IconButton(onClick = onMore) { Icon(Icons.Filled.MoreVert, contentDescription = "More for ${lift.name}", tint = c.onSurfaceVariant) }
            if (!open && all) Icon(Icons.Filled.Check, contentDescription = "${lift.name} done", tint = c.primary, modifier = Modifier.padding(horizontal = 12.dp))
            else if (!open || current == null) Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = c.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp))
        }
        if (open) Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (k in 1..lift.sets) {
                if (k == current && draft != null) CurrentSet(
                    w, lift, k, draft, stopwatch, Modifier.bringIntoViewRequester(into), onDraft, onType = { onType(k) }, onDone = { onTick(k, it) },
                    onStartTimed = { onStartTimed(k, it) }, onStartSet = { onStartSet(k) }, onStopTimer = onStopTimer,
                ) else {
                    val on = setIsDone(p, lift.id, k)
                    val planned = defaultSet(w, letter, lift, k)
                    val s = if (on) logOf(p, lift.id, k) ?: planned else planned
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.primaryContainer else Color.Transparent)
                            .clickable(onClickLabel = if (on) "Edit this set" else "Do this set now") { Sounds.click(); if (on) onEdit(k) else onChoose(k) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SetBadge(lift, k) { onType(k) }
                        Fit(rowText(lift, k, s), MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), Modifier.weight(1f).padding(horizontal = 12.dp), if (on) c.onPrimaryContainer else c.onSurface)
                        if (!on) previousSet(w, lift, k)?.let { Text(shortText(lift, k, it), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(end = 12.dp)) }
                        Tick(on, setTitle(lift, k)) { if (on) { Sounds.click(); onUntick(k) } else onTick(k, planned) }
                    }
                }
            }
            if (lift.sets < 20) TextButton(onClick = { Sounds.click(); onAdd() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                Text("Set", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

/** A dash for each set, solid once it's done. */
@Composable
private fun SetDashes(lift: Lift, p: Progress) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 8.dp).semantics { contentDescription = "${setsDone(p, lift)} of ${lift.sets} sets done" }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (k in 1..lift.sets) Box(Modifier.weight(1f, fill = false).size(20.dp, 5.dp).clip(CircleShape).background(if (setIsDone(p, lift.id, k)) c.primary else c.surfaceContainerHighest))
    }
}

@Composable
private fun Tick(on: Boolean, title: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(if (on) c.primary else Color.Transparent)
            .then(if (on) Modifier else Modifier.border(2.dp, c.outline, CircleShape))
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = if (on) "$title done" else "Mark ${title.replaceFirstChar { it.lowercase() }} done" },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Check, contentDescription = null, tint = if (on) c.onPrimary else c.outline, modifier = Modifier.size(24.dp)) }
}

/** The set to do now: last time's numbers, kg and reps to change, and one big button. Timed moves count down here. */
@Composable
private fun CurrentSet(
    w: WorkoutState, lift: Lift, k: Int, draft: SetLog, stopwatch: Boolean, modifier: Modifier, onDraft: (SetLog) -> Unit, onType: () -> Unit, onDone: (SetLog) -> Unit,
    onStartTimed: (Int) -> Unit, onStartSet: () -> Unit, onStopTimer: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val t = rememberTime(w)
    val timed = isTimed(repsAt(lift, k))
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).border(2.dp, c.primary, RoundedCornerShape(20.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SetBadge(lift, k, onType)
            Fit(if (rowAt(lift, k).type == SetType.Normal) "Set ${setBadge(lift, k)}" else setTitle(lift, k), MaterialTheme.typography.titleMedium, Modifier.padding(horizontal = if (narrowScreen()) 6.dp else 12.dp))
            Spacer(Modifier.weight(0.01f))
            when {
                t.countdown -> Text(if (t.readying) "${t.readyLeft}" else clock(w.setEnd!! - t.now), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Sans, fontFeatureSettings = "tnum"), color = c.primary)
                t.timing -> Text(clock(t.setSec * 1000L), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Sans, fontFeatureSettings = "tnum"), color = c.primary)
                else -> previousSet(w, lift, k)?.let { Fit("Last ${shortText(lift, k, it)}", MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End), Modifier.weight(1f), c.onSurfaceVariant) }
            }
            if (t.timing) TextButton(onClick = onStopTimer, modifier = Modifier.heightIn(min = 48.dp)) { Text("Stop") }
            else if (stopwatch && !timed) IconButton(onClick = onStartSet) { Icon(Icons.Filled.Timer, contentDescription = "Time this set", tint = c.primary) }
        }
        // Side by side on most phones; under each other where that would leave no room for the numbers.
        val narrow = narrowScreen()
        if (!t.countdown) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = if (narrow) 1 else 2) {
            if (!isBodyweight(lift) || draft.kg > 0) PillStepper(
                "kg", kg1(draft.kg), { onDraft(draft.copy(kg = roundKg((draft.kg - w.step).coerceAtLeast(0.0)))) }, { onDraft(draft.copy(kg = roundKg(draft.kg + w.step))) },
                Modifier.weight(1f), minusEnabled = draft.kg > 0, typed = Typed(Ranges.LOAD, "kg") { onDraft(draft.copy(kg = roundKg(it))) },
            )
            val by = if (timed) 5 else 1
            PillStepper(
                if (timed) "Seconds" else "Reps", "${draft.reps}", { onDraft(draft.copy(reps = (draft.reps - by).coerceAtLeast(1))) },
                { onDraft(draft.copy(reps = (draft.reps + by).coerceAtMost(if (timed) 600 else 99))) }, Modifier.weight(1f), minusEnabled = draft.reps > 1,
                typed = Typed(if (timed) Ranges.SECONDS else Ranges.REPS, whole = true) { onDraft(draft.copy(reps = it.toInt())) },
            )
        }
        when {
            t.countdown -> BigButton(if (t.readying) "Get ready" else "Done at ${t.elapsed} s", { onDone(draft.copy(reps = t.elapsed, sec = t.elapsed)) }, icon = Icons.Filled.Check, enabled = !t.readying, height = 56.dp)
            timed -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                BigButton("Start ${draft.reps} s", { onStartTimed(draft.reps) }, Modifier.weight(1f), icon = Icons.Filled.Timer, height = 56.dp)
                Tick(false, setTitle(lift, k)) { onDone(draft) }
            }
            else -> BigButton("Done", { onDone(draft) }, icon = Icons.Filled.Check, height = 56.dp)
        }
    }
}

/** Pinned under the list: the rest counting down, or after an exercise a rest to take before the next ([first] seconds). */
@Composable
fun RestBar(w: WorkoutState, first: Int, onMore: () -> Unit, onSkip: () -> Unit, onRest: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val t = rememberTime(w)
    if (!t.resting && (first <= 0 || t.timing)) return
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 72.dp).clip(CircleShape).background(c.inverseSurface)
            .then(if (t.resting) Modifier else Modifier.clickable { Sounds.click(); onRest(first) }).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides c.inverseOnSurface) {
            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(24.dp))
            if (t.resting) {
                Text(clock(w.restEnd!! - t.now), style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp, lineHeight = 34.sp, fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.weight(1f).padding(start = 10.dp))
                BarButton("+30 s", onMore)
                Spacer(Modifier.width(8.dp))
                BarButton("Skip", onSkip, "Skip rest")
            } else Text("Rest ${clock(first * 1000L)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

@Composable
private fun BarButton(text: String, onClick: () -> Unit, says: String = text) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(LocalContentColor.current.copy(alpha = 0.16f)).clickable(role = Role.Button) { Sounds.click(); onClick() }
            .semantics { contentDescription = says }.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

/** What set [k] is: ordinary, warm-up, drop set or to failure; and taking it out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetTypeSheet(lift: Lift, k: Int, onDismiss: () -> Unit, onPick: (SetType) -> Unit, onRemove: (() -> Unit)?) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { SetTypeContent(lift, k, onPick, onRemove) }
}

@Composable
fun SetTypeContent(lift: Lift, k: Int, onPick: (SetType) -> Unit, onRemove: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(setTitle(lift, k), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp))
        SetType.entries.forEach { type ->
            val on = rowAt(lift, k).type == type
            FitCard(onClick = { Sounds.click(); onPick(type) }, color = if (on) c.primaryContainer else c.surfaceContainer, border = if (on) BorderStroke(2.dp, c.primary) else null, padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The badge as it would look with this type.
                    SetBadge(lift.copy(rows = List(lift.sets) { i -> if (i == k - 1) app.fittrack.data.SetSpec(type) else rowAt(lift, i + 1) }), k, null)
                    Text(type.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    if (on) Icon(Icons.Filled.Check, contentDescription = "Chosen", tint = c.primary, modifier = Modifier.padding(end = 10.dp))
                }
            }
        }
        if (onRemove != null) TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 56.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = null, tint = c.tertiary)
            Text("Remove set", style = MaterialTheme.typography.titleMedium, color = c.tertiary, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** Asked on finishing when something was done differently: which of it to keep in the workout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishSheet(name: String, changes: List<PlanChange>, left: Int, anims: Map<String, Anim>, onDismiss: () -> Unit, onSave: (Set<String>) -> Unit, onToday: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { FinishContent(name, changes, left, anims, onSave, onToday) }
}

@Composable
fun FinishContent(name: String, changes: List<PlanChange>, left: Int, anims: Map<String, Anim>, onSave: (Set<String>) -> Unit, onToday: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var off by remember { mutableStateOf(emptySet<String>()) }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        Text("Save to $name?", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp))
        if (left > 0) Text(leftText(left), style = MaterialTheme.typography.titleMedium, color = c.error, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        Spacer(Modifier.height(16.dp))
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            changes.forEach { x ->
                val on = x.key !in off
                FitCard(onClick = { off = if (on) off + x.key else off - x.key }, padding = 10.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimBox(x.anim?.let { anims[it] }, Modifier.size(52.dp), background = c.surfaceContainerHighest, interactive = false)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(x.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                buildAnnotatedString {
                                    if (x.from != null) append("${x.from} to ")
                                    withStyle(SpanStyle(color = c.primary, fontWeight = FontWeight.Bold)) { append(x.to) }
                                },
                                style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant,
                            )
                        }
                        Switch(checked = on, onCheckedChange = { off = if (on) off + x.key else off - x.key }, modifier = Modifier.semantics { contentDescription = "Keep ${x.name}, ${x.to}" })
                    }
                }
            }
        }
        BigButton("Save changes", { onSave(changes.map { it.key }.toSet() - off) }, Modifier.padding(top = 20.dp), icon = Icons.Filled.Check, enabled = off.size < changes.size, height = 60.dp)
        BigButton("Only today", onToday, Modifier.padding(top = 10.dp), tonal = true, height = 56.dp)
    }
}
