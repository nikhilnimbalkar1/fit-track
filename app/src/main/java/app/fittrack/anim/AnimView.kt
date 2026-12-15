package app.fittrack.anim

import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** The animations, loaded once from assets. Empty until loaded. */
@Composable
fun rememberAnims(): Map<String, Anim> {
    val ctx = LocalContext.current
    val ready = Anims.cached()
    val state = produceState(ready ?: emptyMap()) { if (ready == null) value = runCatching { Anims.load(ctx) }.getOrDefault(emptyMap()) }
    return state.value
}

data class AnimColors(val figure: Color, val back: Color, val bell: Color, val bellBack: Color, val prop: Color, val floor: Color)

@Composable
fun animColors(background: Color): AnimColors {
    val c = MaterialTheme.colorScheme
    return AnimColors(
        figure = c.onSurface,
        back = lerp(background, c.onSurface, 0.38f),
        bell = c.primary,
        bellBack = lerp(background, c.primary, 0.5f),
        prop = lerp(background, c.onSurfaceVariant, 0.45f),
        floor = lerp(background, c.onSurfaceVariant, 0.3f),
    )
}

/**
 * Plays [anim] in a loop. Tap to pause. With system animations off it starts paused.
 * [still] shows one fixed moment (0..1) instead. A thumbnail that isn't [interactive] plays without a pause control,
 * so the card under it takes the tap; with system animations off it shows a still.
 */
@Composable
fun ExerciseAnimation(anim: Anim, background: Color, modifier: Modifier = Modifier, still: Float? = null, label: String = anim.name, interactive: Boolean = true) {
    val ctx = LocalContext.current
    val motionOff = remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    var playing by remember(anim.key) { mutableStateOf(still == null && !motionOff) }
    var u by remember(anim.key) { mutableFloatStateOf(still ?: 0.5f) }
    val inPreview = LocalInspectionMode.current
    LaunchedEffect(anim.key, playing) {
        if (!playing || inPreview) return@LaunchedEffect
        val from = u
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (start < 0) start = now
                u = (from + (now - start) / 1e9f / anim.period) % 1f
            }
        }
    }
    val colors = animColors(background)
    val tappable = if (still == null && interactive) Modifier.clickable(role = Role.Button, onClickLabel = if (playing) "Pause" else "Play") { playing = !playing } else Modifier
    Box(modifier.then(tappable).semantics { contentDescription = "Animation of $label" }) {
        Canvas(Modifier.matchParentSize()) { drawAnim(anim, poseAt(anim, u), colors) }
        if (still == null && !playing && interactive) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.bell, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(28.dp))
        }
    }
}

fun DrawScope.drawAnim(a: Anim, p: Pose, colors: AnimColors) {
    val s = min(size.width / 100f, size.height / 102f)
    val ox = (size.width - 100f * s) / 2
    val oy = (size.height - 102f * s) / 2
    fun X(x: Float) = ox + x * s
    fun Y(y: Float) = oy + (y + 6f) * s
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float, c: Color) =
        drawLine(c, Offset(X(x1), Y(y1)), Offset(X(x2), Y(y2)), w * s, cap = StrokeCap.Round)

    line(4f, 91.5f, 96f, 91.5f, 1.5f, colors.floor)
    for (pr in a.props) {
        val pad = pr.type == "pad"
        val dy = if (pad) 2.5f else 0f
        line(pr.x1, pr.y1 + dy, pr.x2, pr.y2 + dy, if (pad) 4f else 2f, colors.prop)
    }
    for (op in geometry(a, p)) when (op) {
        is Op.Line -> line(op.x1, op.y1, op.x2, op.y2, op.width, if (op.back) colors.back else colors.figure)
        is Op.Head -> drawCircle(colors.figure, op.r * s, Offset(X(op.x), Y(op.y)))
        is Op.Bell -> {
            val c = if (op.back) colors.bellBack else colors.bell
            if (!op.bar) {
                drawCircle(c, 3.6f * s, Offset(X(op.x), Y(op.y)))
            } else {
                val r = Math.toRadians(op.angle.toDouble())
                val bx = cos(r).toFloat()
                val by = sin(r).toFloat()
                line(op.x - 6 * bx, op.y - 6 * by, op.x + 6 * bx, op.y + 6 * by, 2f, c)
                for (k in listOf(-1f, 1f)) {
                    val cx = op.x + k * 5 * bx
                    val cy = op.y + k * 5 * by
                    line(cx + 3.5f * by, cy - 3.5f * bx, cx - 3.5f * by, cy + 3.5f * bx, 3.5f, c)
                }
            }
        }
    }
}
