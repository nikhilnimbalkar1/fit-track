package app.fittrack.ui

import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.Store
import app.fittrack.data.fmt
import app.fittrack.data.stepBurn
import app.fittrack.data.stepsOn
import app.fittrack.system.StepCounter
import kotlinx.coroutines.launch

/**
 * Turns step counting on: asks for the permission Android needs, starts the readings every 15 minutes, and takes
 * the first one. Returns the function to call from a button.
 */
@Composable
fun rememberStepsStarter(): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun start() = scope.launch {
        Store.update(ctx) { it.copy(steps = it.steps.copy(on = true)) }
        StepCounter.schedule(ctx, true)
        StepCounter.read(ctx)?.let { StepCounter.record(ctx, it) }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) start() }
    return { if (StepCounter.permitted(ctx)) start() else ask.launch(StepCounter.PERMISSION) }
}

/** Reads the counter as steps are taken while this is on screen, saving at most every 10 seconds. */
@Composable
fun LiveSteps(on: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    DisposableEffect(on) {
        if (!on) return@DisposableEffect onDispose {}
        var saved = 0L
        val stop = StepCounter.listen(ctx) { reading ->
            val now = System.currentTimeMillis()
            if (now - saved >= 10_000) { saved = now; scope.launch { StepCounter.record(ctx, reading) } }
        }
        onDispose { stop() }
    }
}

/** Today's steps against the goal, or a button to start counting. Hidden on a phone with no step counter. */
@Composable
fun StepsCard(d: AppData, today: String) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val available = remember { StepCounter.available(ctx) }
    if (!available) return
    val start = rememberStepsStarter()
    val s = d.steps
    val allowed = StepCounter.permitted(ctx)
    LiveSteps(s.on && allowed)
    FitCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
            Text(" Steps", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
            val kcal = stepBurn(d, today)
            if (s.on && kcal > 0) Text("$kcal kcal", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        }
        if (!s.on || !allowed) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (s.on) "Not allowed" else "Off", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = start, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (s.on) "Allow" else "Count steps") }
            }
        } else {
            val n = stepsOn(s, today) ?: 0
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text(fmt(n), style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp, lineHeight = 32.sp))
                Text(" / ${fmt(s.goal)}", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 2.dp))
            }
            val share = if (s.goal > 0) (n.toFloat() / s.goal).coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(6.dp).clip(CircleShape).background(c.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(share).height(6.dp).clip(CircleShape).background(c.primary))
            }
        }
    }
}

/** The last seven days' steps as bars, with the goal as the full height. */
@Composable
fun StepsWeekCard(d: AppData, today: String) {
    val c = MaterialTheme.colorScheme
    val s = d.steps
    val week = (6 downTo 0).map { Day.add(today, -it.toLong()) }
    val counts = week.map { stepsOn(s, it) ?: 0 }
    val top = maxOf(s.goal, counts.maxOrNull() ?: 0).coerceAtLeast(1)
    FitCard {
        Text("Steps", style = MaterialTheme.typography.titleMedium)
        val logged = counts.filter { it > 0 }
        Stats(listOfNotNull(if (logged.isNotEmpty()) fmt(logged.average().toInt()) to "average" else null, fmt(s.goal) to "goal"), Modifier.padding(top = 12.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            week.forEachIndexed { i, day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val n = counts[i]
                    Text(if (n >= 1000) "${n / 1000}.${(n % 1000) / 100}k" else if (n > 0) "$n" else "", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, maxLines = 1)
                    Box(
                        Modifier.padding(top = 2.dp).fillMaxWidth().height((80f * n / top).dp.coerceAtLeast(4.dp))
                            .clip(RoundedCornerShape(6.dp)).background(if (n >= s.goal) c.primary else c.primary.copy(alpha = 0.45f)),
                    )
                    Text(Day.initial(day), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
