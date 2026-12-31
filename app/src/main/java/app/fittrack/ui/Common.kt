package app.fittrack.ui

import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import kotlin.math.max
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.data.STORE_JSON
import app.fittrack.data.kg1
import app.fittrack.system.Sounds
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun DayNav(label: String, canBack: Boolean, canForward: Boolean, onBack: () -> Unit, onForward: () -> Unit, step: String = "day") {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, enabled = canBack) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous $step") }
        Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onForward, enabled = canForward) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next $step") }
    }
}

/** Minus, value, plus: 48 dp buttons so they're easy to hit mid-workout. With [typed] a tap on the value types it. */
@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, what: String, minusEnabled: Boolean = true, plusEnabled: Boolean = true, typed: Typed? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(Icons.Filled.Remove, "Less $what", onMinus, Modifier.size(48.dp), minusEnabled)
        StepValue(value, what, typed, MaterialTheme.typography.titleLarge, Modifier.widthIn(min = 72.dp))
        StepButton(Icons.Filled.Add, "More $what", onPlus, Modifier.size(48.dp), plusEnabled)
    }
}

/** A label (with the target under it, such as "8–12"), then a big value between big round buttons: for reps and kg during a set. */
@Composable
fun BigStepper(
    label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier,
    minusEnabled: Boolean = true, hint: String? = null, typed: Typed? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Tight(1.3f) {
                // One word is made smaller rather than broken in two.
                val quiet = LocalContentColor.current.copy(alpha = 0.8f)
                Fit(label.uppercase(), MaterialTheme.typography.titleSmall, color = quiet, lines = if (' ' in label) 2 else 1)
            }
            if (!hint.isNullOrEmpty()) Fit(hint, MaterialTheme.typography.bodyMedium, color = LocalContentColor.current.copy(alpha = 0.8f))
        }
        StepButton(Icons.Filled.Remove, "Less ${label.lowercase()}", onMinus, Modifier.size(56.dp), minusEnabled, big = true)
        StepValue(value, label.lowercase(), typed, MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 40.sp), Modifier.widthIn(min = if (narrowScreen()) 64.dp else 88.dp))
        StepButton(Icons.Filled.Add, "More ${label.lowercase()}", onPlus, Modifier.size(56.dp), big = true)
    }
}

/** How long a button is held before it starts to repeat, and the longest and shortest wait between two steps. */
private const val HOLD_MS = 400L
private const val STEP_SLOW_MS = 160L
private const val STEP_FAST_MS = 50L

/** A round button that steps once on a tap, and goes on stepping, faster and faster, while it's held. */
@Composable
fun StepButton(icon: ImageVector, says: String, onStep: () -> Unit, modifier: Modifier, enabled: Boolean = true, big: Boolean = false, plain: Boolean = false) {
    val step by rememberUpdatedState(onStep)
    val can by rememberUpdatedState(enabled)
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    // Letting go after a hold isn't one more tap.
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(held) {
        if (!held) {
            delay(STEP_FAST_MS)
            repeated = false
            return@LaunchedEffect
        }
        delay(HOLD_MS)
        var wait = STEP_SLOW_MS
        while (can) {
            repeated = true
            step()
            delay(wait)
            wait = (wait * 9 / 10).coerceAtLeast(STEP_FAST_MS)
        }
    }
    val tap = { if (repeated) repeated = false else { Sounds.click(); onStep() } }
    val content: @Composable () -> Unit = { Icon(icon, contentDescription = says, modifier = if (big) Modifier.size(28.dp) else Modifier) }
    if (plain) IconButton(tap, modifier, enabled, interactionSource = source, content = content)
    else FilledTonalIconButton(tap, modifier, enabled, interactionSource = source, content = content)
}

/** How a stepper's number is typed in: what it can be, and where it goes. */
class Typed(val range: ClosedFloatingPointRange<Double>, val unit: String = "", val whole: Boolean = false, val set: (Double) -> Unit)

/** A stepper's number. With [typed] it's underlined, and a tap opens a box to type another one. */
@Composable
fun StepValue(value: String, what: String, typed: Typed?, style: TextStyle, modifier: Modifier = Modifier) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val line = LocalContentColor.current.copy(alpha = 0.35f)
    Box(
        modifier.then(if (typed != null) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Type the $what", role = Role.Button) { typing = true } else Modifier)
            .heightIn(min = 44.dp).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Tight(1.3f) {
            Fit(
                value, style.copy(textAlign = TextAlign.Center),
                if (typed == null) Modifier else Modifier.drawBehind {
                    val y = size.height - 1.dp.toPx()
                    drawLine(line, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                },
            )
        }
    }
    if (typing && typed != null) TypeDialog(what, value, typed) { typing = false }
}

/** Types a number, with the old one selected so the first key replaces it. */
@Composable
private fun TypeDialog(what: String, start: String, typed: Typed, onDismiss: () -> Unit) {
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(start.filter { it.isDigit() || it == '.' }.let { TextFieldValue(it, TextRange(0, it.length)) }) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val save = {
        if (inRange(text.text, typed.range)) {
            onDismiss()
            typed.set(text.text.toDouble())
        } else tried = true
    }
    val wrong = tried && !inRange(text.text, typed.range)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (what == "kg") "Weight, kg" else what.replaceFirstChar { it.uppercase() }) },
        text = {
            OutlinedTextField(
                text, { v -> text = v.copy(text = if (typed.whole) digits(v.text, wholeDigits(typed.range)) else decimal(v.text, 6)) }, singleLine = true, isError = wrong,
                supportingText = if (wrong) ({ Text(rangeText(typed.range, typed.unit)) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = if (typed.whole) KeyboardType.Number else KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = what },
            )
        },
        confirmButton = { TextButton(onClick = save) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** Asked when a page is left with changes that aren't saved yet. */
@Composable
fun SaveChanges(onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save your changes?") },
        confirmButton = { TextButton(onClick = { onDismiss(); onSave() }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { onDismiss(); onDiscard() }) { Text("Discard") } },
    )
}

/** A full-width, tall pill: the one main action of a card or page. */
@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, tonal: Boolean = false, height: Dp = 64.dp) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Fit(text, MaterialTheme.typography.titleMedium)
    }
    val tap = { Sounds.click(); onClick() }
    if (tonal) FilledTonalButton(onClick = tap, enabled = enabled, modifier = modifier.fillMaxWidth().height(height), shape = CircleShape, content = content)
    else Button(onClick = tap, enabled = enabled, modifier = modifier.fillMaxWidth().height(height), shape = CircleShape, content = content)
}

@Composable
fun MacroBar(name: String, value: Int, target: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) = Tight {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.labelMedium)
        Fit("$value / $target g", MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
        LinearProgressIndicator(
            progress = { if (target > 0) (value.toFloat() / target).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = color,
            drawStopIndicator = {},
        )
    }
}

@Composable
fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(key, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

fun digits(s: String, max: Int = 4) = s.filter { it.isDigit() }.take(max)
fun decimal(s: String, max: Int = 6) = s.replace(',', '.').filter { it.isDigit() || it == '.' }.take(max)

/** Lets one tap through and ignores the next on the same thing for a moment, so a quick double tap doesn't log twice. */
class Taps {
    private var last = 0L
    private var on: Any? = null

    operator fun invoke(what: Any = Unit, run: () -> Unit) {
        val now = SystemClock.uptimeMillis()
        if (what == on && now - last < GAP_MS) return
        last = now
        on = what
        run()
    }

    companion object {
        /** Tests set this to 0: they tap faster than people do. */
        var GAP_MS = 600L
    }
}

@Composable
fun rememberTaps(): Taps = remember { Taps() }

/** The smallest phones, a larger display size, or half a screen: two things side by side may have to go under each other. */
@Composable
fun narrowScreen(): Boolean = LocalConfiguration.current.screenWidthDp - (if (lowScreen()) RAIL else 0) < 340

/** What the tabs take of the width when they stand at the side. */
private const val RAIL = 80

/** A window with little height, such as a phone on its side: headers and bars take less of it. */
@Composable
fun lowScreen(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** A phone on its side has width to spare and no height, so what's stacked elsewhere stands side by side. Half a screen has neither. */
@Composable
fun sideways(): Boolean = lowScreen() && LocalConfiguration.current.screenWidthDp >= 560

/** Keeps [T] as JSON when the phone is turned or Android closes the app in the background. */
internal inline fun <reified T> jsonSaver(): Saver<T, String> = Saver(
    save = { STORE_JSON.encodeToString(it) },
    restore = { runCatching { STORE_JSON.decodeFromString<T>(it) }.getOrNull() },
)

/** Whether [text] is a number in [range]; [optional] fields may stay empty. */
fun inRange(text: String, range: ClosedFloatingPointRange<Double>, optional: Boolean = false): Boolean =
    if (text.isBlank()) optional else text.toDoubleOrNull()?.let { it in range } ?: false

/** "25 to 350 kg", for under a field that holds something else. */
fun rangeText(range: ClosedFloatingPointRange<Double>, unit: String): String = "${kg1(range.start)} to ${kg1(range.endInclusive)} $unit".trim()

/**
 * A field for a number that has to be in [range]. A wrong one is told under the field once the person has left it, or
 * after they tried to save ([tried]), never while they're still typing the first digits.
 */
@Composable
fun NumberField(
    label: String, value: String, onChange: (String) -> Unit, range: ClosedFloatingPointRange<Double>, unit: String, modifier: Modifier = Modifier,
    whole: Boolean = false, optional: Boolean = false, tried: Boolean = false, placeholder: String? = null, focus: FocusRequester? = null, onDone: (() -> Unit)? = null,
) {
    var typing by remember { mutableStateOf(false) }
    val wrong = !inRange(value, range, optional) && (tried || (!typing && value.isNotBlank()))
    OutlinedTextField(
        value, { onChange(if (whole) digits(it, wholeDigits(range)) else decimal(it, 5)) }, label = { Text(label) }, singleLine = true, isError = wrong,
        placeholder = placeholder?.let { { Text(it) } }, supportingText = if (wrong) ({ Text(rangeText(range, unit)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = if (whole) KeyboardType.Number else KeyboardType.Decimal, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
        modifier = modifier.then(if (focus != null) Modifier.focusRequester(focus) else Modifier).onFocusChanged { typing = it.isFocused },
    )
}

/** How many digits to let through: enough to see that a number is too big, rather than have it cut to one that isn't. */
private fun wholeDigits(range: ClosedFloatingPointRange<Double>) = max(4, "${range.endInclusive.toInt()}".length)

/**
 * Text that's made smaller, down to [SMALLEST] of its size, where its words wouldn't show whole: on one line when it
 * wouldn't fit, on up to [lines] when a word would be broken in two. Large text and small phones stay readable that way.
 */
@Composable
fun Fit(text: String, style: TextStyle = LocalTextStyle.current, modifier: Modifier = Modifier, color: Color = LocalContentColor.current, lines: Int = 1) {
    val one = lines == 1
    BasicText(
        text, modifier, style.copy(color = color), overflow = if (one) TextOverflow.Clip else TextOverflow.Ellipsis, softWrap = !one, maxLines = lines,
        autoSize = if (one) TextAutoSize.StepBased(minFontSize = style.fontSize * SMALLEST, maxFontSize = style.fontSize, stepSize = 0.5.sp) else WholeWords(style.fontSize),
    )
}

private const val SMALLEST = 0.6f

/** The largest size at which no word is broken in two. */
private data class WholeWords(val most: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var share = 1f
        while (share > SMALLEST) {
            if (!performLayout(constraints, text, most * share).breaksAWord()) return most * share
            share -= 0.05f
        }
        return most * SMALLEST
    }

    private fun TextLayoutResult.breaksAWord(): Boolean {
        val t = layoutInput.text.text
        return (0 until lineCount - 1).any { i -> getLineEnd(i).let { it in 1 until t.length && t[it - 1].isLetterOrDigit() && t[it].isLetterOrDigit() } }
    }
}

/** Text in a narrow place, such as a row of seven days or three tiles side by side, grows less than the rest: whole words matter more there. */
@Composable
fun Tight(max: Float = 1.15f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides if (d.fontScale > max) Density(d.density, max) else d, content = content)
}
