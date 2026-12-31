package app.fittrack.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.anim.rememberAnims
import app.fittrack.data.AppData
import app.fittrack.data.GATE_SQUATS
import app.fittrack.data.GATE_WAIT_MS
import app.fittrack.data.Next
import app.fittrack.data.anyDone
import app.fittrack.data.nextUp
import app.fittrack.data.planName
import app.fittrack.data.progressOf
import app.fittrack.data.streak
import app.fittrack.data.todayLetter
import app.fittrack.data.waitLeft
import app.fittrack.system.SquatSensor
import kotlinx.coroutines.delay

private enum class GateStep { Choose, Squats, Wait }

/** The app gate: start the workout, do ten squats, or wait 30 seconds. [app] is the name of the app being opened. */
@Composable
fun GateScreen(d: AppData, app: String, canSquat: Boolean, onStart: () -> Unit, onSquats: () -> Unit, onWaited: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(GateStep.Choose) }
    var count by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf((GATE_WAIT_MS / 1000).toInt()) }
    val squatsDone by rememberUpdatedState(onSquats)
    val waited by rememberUpdatedState(onWaited)
    KeepAwake(step != GateStep.Choose)
    if (step == GateStep.Squats) DisposableEffect(Unit) {
        count = 0
        val stop = SquatSensor.listen(ctx) { n ->
            count = n
            if (n == GATE_SQUATS) squatsDone()
        }
        onDispose { stop() }
    }
    if (step == GateStep.Wait) LaunchedEffect(Unit) {
        val from = SystemClock.elapsedRealtime()
        while (true) {
            left = waitLeft(from, SystemClock.elapsedRealtime())
            if (left == 0) break
            delay(200)
        }
        waited()
    }
    val squats = if (canSquat) ({ step = GateStep.Squats }) else null
    when (step) {
        GateStep.Choose -> GateChoose(d, app, onStart, squats) { step = GateStep.Wait }
        GateStep.Squats -> GateSquats(count) { step = GateStep.Choose }
        GateStep.Wait -> GateWait(d, app, left, onStart, squats)
    }
}

@Composable
private fun KeepAwake(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/** A small phone: the page keeps less space around its words and ring, so its buttons stay on the screen. */
@Composable
private fun short(): Boolean = LocalConfiguration.current.screenHeightDp < 700

/** Fills the screen with [top] and pins [bottom] below it; scrolls when there isn't room for both. */
@Composable
private fun GatePage(color: Color, top: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(color)) {
        val h = maxHeight
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = h), verticalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.fillMaxWidth()) { top() }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) { bottom() }
        }
    }
}

/** The page of a phone on its side: two halves next to each other, as there's no height to put one under the other. [panel] lies behind the left one. */
@Composable
private fun GateHalves(color: Color, left: @Composable () -> Unit, right: @Composable () -> Unit, panel: Color = color) {
    // The phone's camera hole and buttons are left and right now.
    val safe = WindowInsets.safeDrawing
    Row(Modifier.fillMaxSize().background(color)) {
        GateHalf(
            Modifier.weight(1f).clip(RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)).background(panel)
                .windowInsetsPadding(safe.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)),
            left,
        )
        GateHalf(Modifier.weight(1f).windowInsetsPadding(safe.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)), right)
    }
}

@Composable
private fun GateHalf(modifier: Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val h = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = h).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun workoutName(d: AppData): String = todayLetter(d.workout, today())?.let { planName(d.workout, it) } ?: "Today's workout"

@Composable
private fun Actions(d: AppData, onStart: () -> Unit, onSquats: (() -> Unit)?) {
    val going = todayLetter(d.workout, today())?.let { anyDone(progressOf(d.workout, it)) } == true
    BigButton(if (going) "Continue workout" else "Start workout", onStart, icon = Icons.Filled.FitnessCenter)
    if (onSquats != null) BigButton("Do $GATE_SQUATS squats", onSquats, tonal = true)
}

@Composable
private fun Quiet(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun GateChoose(d: AppData, app: String, onStart: () -> Unit, onSquats: (() -> Unit)?, onWait: () -> Unit) = Domain(Tab.Workout) {
    val t = tabColors()
    val clay = tabColors(Tab.Today)
    val today = today()
    val days = streak(d.workout, today)
    val head = @Composable { modifier: Modifier ->
        Column(modifier.fillMaxWidth()) {
            Text("Before $app", style = MaterialTheme.typography.titleSmall, color = t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BigName(workoutName(d), t.onBand)
            if (days > 0) Box(Modifier.padding(top = 14.dp)) { Pill("$days-day streak", clay.soft, clay.onSoft, Icons.Filled.LocalFireDepartment) }
        }
    }
    val ways = @Composable {
        Actions(d, onStart, onSquats)
        Quiet("Wait 30 seconds", onClick = onWait)
    }
    val c = MaterialTheme.colorScheme
    if (sideways()) GateHalves(c.background, panel = t.band, left = { head(Modifier); UpNext(d, today, Modifier) }, right = ways)
    else GatePage(
        c.background,
        top = {
            head(
                Modifier.clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(t.band)
                    .statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = if (short()) 40.dp else 72.dp, bottom = 28.dp),
            )
            UpNext(d, today, Modifier.padding(horizontal = 20.dp, vertical = 20.dp))
        },
        bottom = ways,
    )
}

/** The workout's name, large. Large text makes it grow less than the rest, so the buttons stay on the screen. */
@Composable
private fun BigName(text: String, color: Color, align: TextAlign = TextAlign.Start) = Tight(1.2f) {
    Fit(text, MaterialTheme.typography.headlineLarge.copy(fontSize = 42.sp, lineHeight = 46.sp, textAlign = align), Modifier.padding(top = 6.dp), color, lines = 2)
}

@Composable
private fun UpNext(d: AppData, today: String, modifier: Modifier) {
    val letter = todayLetter(d.workout, today) ?: return
    val anims = rememberAnims()
    val c = MaterialTheme.colorScheme
    val (title, anim) = when (val n = nextUp(d.workout, letter, today)) {
        is Next.WarmUp -> n.warm.name to n.warm.anim
        is Next.Lifting -> n.lift.name to n.lift.anim
        is Next.Fin -> "Finisher" to n.finisher.parts.firstOrNull()?.anim
        Next.Done -> return
    }
    FitCard(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            anims[anim]?.let { AnimBox(it, Modifier.padding(end = 16.dp).size(80.dp), background = c.surfaceContainerHighest, interactive = false) }
            Column(Modifier.weight(1f)) {
                Text("Up next", style = MaterialTheme.typography.labelLarge, color = c.primary)
                Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A small label and a big serif title, centred. */
@Composable
private fun GateTitle(label: String, title: String, color: Color) {
    val place = if (sideways()) Modifier.padding(bottom = 12.dp) else Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = if (short()) 28.dp else 56.dp)
    Column(Modifier.fillMaxWidth().then(place), horizontalAlignment = Alignment.CenterHorizontally) {
        Fit(label, MaterialTheme.typography.titleSmall, color = tabColors().label)
        BigName(title, color, TextAlign.Center)
    }
}

@Composable
private fun BigRing(share: Float, number: String, unit: String, most: Dp, color: Color, track: Color, ink: Color) {
    val low = sideways()
    val size = if (low) minOf(most, (LocalConfiguration.current.screenHeightDp - 88).dp) else if (short()) most - 30.dp else most
    Box(Modifier.fillMaxWidth().padding(vertical = if (low) 0.dp else if (short()) 24.dp else 40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val s = 20.dp.toPx()
            val tl = Offset(s / 2, s / 2)
            val sz = Size(this.size.width - s, this.size.height - s)
            drawArc(track, 0f, 360f, false, topLeft = tl, size = sz, style = Stroke(s))
            if (share > 0f) drawArc(color, -90f, 360f * share, false, topLeft = tl, size = sz, style = Stroke(s, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // The ring doesn't grow with the phone's text size, so what's in it hardly does.
            Tight(1f) { Text(number, style = MaterialTheme.typography.displayLarge.copy(fontSize = 104.sp, lineHeight = 108.sp, letterSpacing = (-3).sp), color = ink) }
            Tight(1.2f) { Text(unit, style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = ink.copy(alpha = 0.75f)) }
        }
    }
}

@Composable
internal fun GateSquats(count: Int, onBack: () -> Unit) = Domain(Tab.Workout) {
    val t = tabColors()
    val share by animateFloatAsState(count.toFloat() / GATE_SQUATS, label = "squats")
    GateCount(
        t.band,
        title = { GateTitle("Hold the phone to your chest", "Squats", t.onBand) },
        ring = { BigRing(share, "$count", "of $GATE_SQUATS", 290.dp, t.accent, MaterialTheme.colorScheme.background, t.onBand) },
        ways = { Quiet("Back", onClick = onBack) },
    )
}

/** A page that counts: the ring under its title, or beside it on a phone on its side. */
@Composable
private fun GateCount(color: Color, title: @Composable () -> Unit, ring: @Composable () -> Unit, ways: @Composable () -> Unit) {
    if (sideways()) GateHalves(color, left = ring, right = { title(); ways() })
    else GatePage(color, top = { title(); ring() }, bottom = ways)
}

@Composable
internal fun GateWait(d: AppData, app: String, left: Int, onStart: () -> Unit, onSquats: (() -> Unit)?) = Domain(Tab.Workout) {
    val c = MaterialTheme.colorScheme
    GateCount(
        c.background,
        title = { GateTitle("Before $app", workoutName(d), c.onBackground) },
        ring = { BigRing(left * 1000f / GATE_WAIT_MS, "$left", if (left == 1) "second" else "seconds", 250.dp, tabColors(Tab.Today).accent, c.surfaceContainerHighest, c.onBackground) },
        ways = { Actions(d, onStart, onSquats) },
    )
}
