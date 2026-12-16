package app.fittrack.ui

import androidx.compose.ui.unit.sp
import app.fittrack.system.Sounds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun DayNav(label: String, canBack: Boolean, canForward: Boolean, onBack: () -> Unit, onForward: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, enabled = canBack) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day") }
        Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onForward, enabled = canForward) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day") }
    }
}

/** Minus, value, plus: 48 dp buttons so they're easy to hit mid-workout. */
@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, what: String, minusEnabled: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { Sounds.click(); onMinus() }, enabled = minusEnabled, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Remove, contentDescription = "Less $what") }
        Text(value, modifier = Modifier.widthIn(min = 72.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        FilledTonalIconButton(onClick = { Sounds.click(); onPlus() }, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.Add, contentDescription = "More $what") }
    }
}

/** A label (with the target under it, such as "8–12"), then a big value between big round buttons: for reps and kg during a set. */
@Composable
fun BigStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, minusEnabled: Boolean = true, hint: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), style = MaterialTheme.typography.titleSmall, color = LocalContentColor.current.copy(alpha = 0.8f))
            if (!hint.isNullOrEmpty()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = LocalContentColor.current.copy(alpha = 0.8f), maxLines = 1)
        }
        FilledTonalIconButton(onClick = { Sounds.click(); onMinus() }, enabled = minusEnabled, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.Remove, contentDescription = "Less ${label.lowercase()}", modifier = Modifier.size(28.dp)) }
        Text(value, modifier = Modifier.widthIn(min = 88.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = 40.sp), maxLines = 1)
        FilledTonalIconButton(onClick = { Sounds.click(); onPlus() }, modifier = Modifier.size(56.dp)) { Icon(Icons.Filled.Add, contentDescription = "More ${label.lowercase()}", modifier = Modifier.size(28.dp)) }
    }
}

/** A full-width, tall pill: the one main action of a card or page. */
@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, tonal: Boolean = false, height: Dp = 64.dp) {
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val tap = { Sounds.click(); onClick() }
    if (tonal) FilledTonalButton(onClick = tap, enabled = enabled, modifier = modifier.fillMaxWidth().height(height), shape = CircleShape, content = content)
    else Button(onClick = tap, enabled = enabled, modifier = modifier.fillMaxWidth().height(height), shape = CircleShape, content = content)
}

@Composable
fun MacroBar(name: String, value: Int, target: Int, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(name, style = MaterialTheme.typography.labelMedium)
        Text("$value / $target g", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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
