package app.fittrack.anim

import kotlin.math.hypot
import kotlin.math.atan2
import kotlin.math.acos
import kotlin.math.PI
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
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

data class AnimColors(
    val figure: Color, val back: Color, val lit: Color, val litBack: Color,
    val iron: Color, val ironBack: Color, val plate: Color, val plateBack: Color, val steel: Color,
    val pad: Color, val bench: Color, val box: Color, val floor: Color, val tower: Color,
    val band: Color, val water: Color, val stone: Color, val ball: Color,
) {
    /** For the play button over a paused animation. */
    val bell: Color get() = lit
}

/** The working muscles glow in this warm orange whatever the theme, as in the preview the user picked. */
/** The orange of working muscles, in the animations and the muscle map. */
val LIT = Color(0xFFFF6B1A)

@Composable
fun animColors(background: Color): AnimColors {
    val c = MaterialTheme.colorScheme
    return animColorsFor(background, c.onSurface, c.onSurfaceVariant)
}

/** The figure's colours on [background], from the theme's text colours. */
fun animColorsFor(background: Color, onSurface: Color, onSurfaceVariant: Color): AnimColors {
    val dark = background.luminance() < 0.4f
    val c = object { val onSurface = onSurface; val onSurfaceVariant = onSurfaceVariant }
    return AnimColors(
        figure = lerp(background, c.onSurface, 0.92f),
        back = lerp(background, c.onSurface, 0.38f),
        lit = LIT,
        litBack = lerp(background, LIT, 0.55f),
        iron = lerp(background, c.onSurface, if (dark) 0.6f else 0.82f),
        ironBack = lerp(background, c.onSurface, 0.4f),
        plate = lerp(background, c.onSurface, if (dark) 0.45f else 0.66f),
        plateBack = lerp(background, c.onSurface, 0.3f),
        steel = lerp(background, c.onSurfaceVariant, 0.6f),
        pad = lerp(background, c.onSurfaceVariant, 0.62f),
        bench = lerp(background, c.onSurfaceVariant, 0.45f),
        box = lerp(background, c.onSurfaceVariant, 0.25f),
        floor = lerp(background, c.onSurfaceVariant, 0.22f),
        tower = lerp(background, c.onSurfaceVariant, 0.16f),
        band = Color(0xFF26A69A),
        water = Color(0xFF64A8F0).copy(alpha = 0.22f),
        stone = lerp(background, c.onSurfaceVariant, 0.5f),
        ball = Color(0xFF8A5A3C),
    )
}

/**
 * Plays [anim] in a loop. Tap to pause. With system animations off it starts paused.
 * [still] shows one fixed moment (0..1) instead. A thumbnail that isn't [interactive] plays without a pause control,
 * so the card under it takes the tap; with system animations off it shows a still.
 */
@Composable
fun ExerciseAnimation(anim: Anim, background: Color, modifier: Modifier = Modifier, still: Float? = null, label: String = anim.name, interactive: Boolean = true, lit: Set<String>? = null) {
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
        Canvas(Modifier.matchParentSize()) { drawAnim(anim, poseAt(anim, u), colors, lit ?: anim.lit) }
        if (still == null && !playing && interactive) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.bell, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(28.dp))
        }
    }
}

private fun capsule(ax: Float, ay: Float, bx: Float, by: Float, ra: Float, rb: Float): Path {
    val dx = bx - ax
    val dy = by - ay
    val dist = hypot(dx, dy).coerceAtLeast(0.001f)
    val ang = atan2(dy, dx)
    val off = acos(((ra - rb) / dist).coerceIn(-1f, 1f))
    fun deg(r: Float) = Math.toDegrees(r.toDouble()).toFloat()
    return Path().apply {
        arcTo(Rect(ax - ra, ay - ra, ax + ra, ay + ra), deg(ang + off), deg((2 * PI).toFloat() - 2 * off), forceMoveTo = true)
        arcTo(Rect(bx - rb, by - rb, bx + rb, by + rb), deg(ang - off), deg(2 * off), forceMoveTo = false)
        close()
    }
}

/** A closed curve through the midpoints of [pts], with each point as its control: a rounded, organic outline. */
private fun smoothPath(pts: List<Offset>): Path = Path().apply {
    val n = pts.size
    val mids = List(n) { i -> (pts[i] + pts[(i + 1) % n]) / 2f }
    moveTo(mids[n - 1].x, mids[n - 1].y)
    for (i in 0 until n) cubicTo(pts[i].x, pts[i].y, pts[i].x, pts[i].y, mids[i].x, mids[i].y)
    close()
}

private fun dirOf(deg: Float): Offset {
    val r = Math.toRadians(deg.toDouble())
    return Offset(cos(r).toFloat(), sin(r).toFloat())
}

/**
 * Draws one pose in view-box units (x 0..100, y -6..96): props behind, the far limbs paler, the torso and head, the near
 * limbs, and what's in the hands. Body parts in [lit] glow as the working muscles.
 */
fun DrawScope.drawAnim(a: Anim, p: Pose, colors: AnimColors, lit: Set<String> = a.lit) {
    val s = min(size.width / 100f, size.height / 102f)
    val ox = (size.width - 100f * s) / 2
    val oy = (size.height - 102f * s) / 2
    withTransform({
        translate(ox, oy + 6f * s)
        scale(s, s, pivot = Offset.Zero)
    }) {
        drawFigureScene(a, p, colors, lit)
    }
}

private fun DrawScope.drawFigureScene(a: Anim, p: Pose, c: AnimColors, lit: Set<String>) {
    val k = skeleton(a, p)
    fun o(j: Int) = Offset(k.x(j), k.y(j))
    // Floor and the props behind the figure.
    drawLine(c.floor, Offset(2f, 92.2f), Offset(98f, 92.2f), 0.8f)
    if (a.eq == "cable") listOfNotNull(a.anchor, a.anchor2).forEach { (x, _) -> drawLine(c.tower, Offset(x, -6f), Offset(x, 91f), 2.2f) }
    drawProps(a, c, behind = true)
    drawProps(a, c, behind = false)
    // Soft shadow under the feet.
    val cx = (k.x(Skeleton.A1) + k.x(Skeleton.A2)) / 2
    withTransform({ scale(1f, 0.18f, pivot = Offset(cx, 91.5f)) }) {
        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), Offset(cx, 91.5f), 22f), 22f, Offset(cx, 91.5f))
    }
    val legLit = "quads" in lit || "hamstrings" in lit
    fun leg(hp: Int, kn: Int, an: Int, toe: Int, near: Boolean) {
        val col = if (near) c.figure else c.back
        drawPath(capsule(k.x(hp), k.y(hp), k.x(kn), k.y(kn), 4.9f, 3.6f), if (legLit) (if (near) c.lit else c.litBack) else col)
        drawPath(capsule(k.x(kn), k.y(kn), k.x(an), k.y(an), 3.6f, 2.4f), if ("calves" in lit) (if (near) c.lit else c.litBack) else col)
        drawPath(capsule(k.x(an), k.y(an), k.x(toe), k.y(toe), 2.2f, 1.7f), col)
    }
    fun arm(sh: Int, el: Int, wr: Int, near: Boolean) {
        val col = if (near) c.figure else c.back
        val upper = "biceps" in lit || "triceps" in lit
        drawPath(capsule(k.x(sh), k.y(sh), k.x(el), k.y(el), 3.4f, 2.7f), if (upper) (if (near) c.lit else c.litBack) else col)
        drawPath(capsule(k.x(el), k.y(el), k.x(wr), k.y(wr), 2.7f, 2.0f), if ("forearms" in lit) (if (near) c.lit else c.litBack) else col)
        drawCircle(col, 2.3f, o(wr))
        if ("front_delt" in lit) drawCircle(if (near) c.lit else c.litBack, 3.6f, o(sh))
    }
    leg(Skeleton.HP2, Skeleton.K2, Skeleton.A2, Skeleton.T2, false)
    arm(Skeleton.SH2, Skeleton.E2, Skeleton.W2, false)
    drawEquipment(a, k, c, near = false)
    if (k.front) drawTorsoFront(k, c, lit) else drawTorsoSide(k, c, lit)
    drawPath(capsule(k.x(Skeleton.SH), k.y(Skeleton.SH), k.x(Skeleton.HEAD), k.y(Skeleton.HEAD), 2.3f, 2.3f), c.figure)
    drawCircle(c.figure, Bones.HEAD, o(Skeleton.HEAD))
    leg(Skeleton.HP1, Skeleton.K1, Skeleton.A1, Skeleton.T1, true)
    arm(Skeleton.SH1, Skeleton.E1, Skeleton.W1, true)
    drawEquipment(a, k, c, near = true)
}

private fun DrawScope.drawTorsoSide(k: Skeleton, c: AnimColors, lit: Set<String>) {
    val hip = Offset(k.x(Skeleton.HIP), k.y(Skeleton.HIP))
    val axis = Offset(k.x(Skeleton.SH), k.y(Skeleton.SH)) - hip
    val n = dirOf(k.torso + 90) // toward the front of the body
    fun at(f: Float, w: Float) = hip + axis * f + n * w
    drawPath(smoothPath(listOf(at(0f, 4.5f), at(0.35f, 3.8f), at(0.7f, 6.2f), at(0.95f, 5.0f), at(0.95f, -4.6f), at(0.7f, -5.0f), at(0.35f, -4.0f), at(0f, -6.0f))), c.figure)
    if ("chest" in lit) drawPath(smoothPath(listOf(at(0.55f, 0.2f), at(0.7f, 6.0f), at(0.93f, 4.8f), at(0.9f, 0.2f))), c.lit)
    if ("abs" in lit) drawPath(smoothPath(listOf(at(0.12f, 0.5f), at(0.18f, 4.0f), at(0.5f, 3.8f), at(0.5f, 0.5f))), c.lit)
    if ("lats" in lit || "traps" in lit) drawPath(smoothPath(listOf(at(0.5f, -0.2f), at(0.92f, -0.2f), at(0.92f, -4.4f), at(0.7f, -4.8f), at(0.5f, -4.2f))), c.lit)
    if ("lower_back" in lit) drawPath(smoothPath(listOf(at(0.12f, -0.5f), at(0.5f, -0.5f), at(0.5f, -4.0f), at(0.3f, -4.0f), at(0.12f, -5.0f))), c.lit)
    if ("glutes" in lit) drawCircle(c.lit, 4.6f, hip - n * 2.6f)
}

private fun DrawScope.drawTorsoFront(k: Skeleton, c: AnimColors, lit: Set<String>) {
    val sc = (Offset(k.x(Skeleton.SH1), k.y(Skeleton.SH1)) + Offset(k.x(Skeleton.SH2), k.y(Skeleton.SH2))) / 2f
    val hc = Offset(k.x(Skeleton.HIP), k.y(Skeleton.HIP))
    val axis = sc - hc
    val len = axis.getDistance().coerceAtLeast(0.001f)
    val px = Offset(-axis.y / len, axis.x / len)
    fun at(f: Float, w: Float) = hc + axis * f + px * w
    drawPath(smoothPath(listOf(at(1.04f, 6f), at(0.98f, 9f), at(0.62f, 6.6f), at(0.25f, 5.2f), at(-0.06f, 6f), at(-0.06f, -6f), at(0.25f, -5.2f), at(0.62f, -6.6f), at(0.98f, -9f), at(1.04f, -6f))), c.figure)
    if ("chest" in lit) drawPath(smoothPath(listOf(at(0.62f, 5.5f), at(0.92f, 7f), at(0.92f, -7f), at(0.62f, -5.5f))), c.lit)
    if ("abs" in lit) drawPath(smoothPath(listOf(at(0.18f, 3.6f), at(0.55f, 4f), at(0.55f, -4f), at(0.18f, -3.6f))), c.lit)
    if ("lats" in lit) for (sg in listOf(1f, -1f)) drawPath(smoothPath(listOf(at(0.45f, sg * 4.8f), at(0.9f, sg * 8f), at(0.62f, sg * 6.4f))), c.lit)
    if ("traps" in lit) drawPath(smoothPath(listOf(at(1.02f, 5f), at(1.12f, 2f), at(1.12f, -2f), at(1.02f, -5f), at(0.95f, 0f))), c.lit)
    if ("quads" in lit || "glutes" in lit) Unit
}

private fun DrawScope.drawProps(a: Anim, c: AnimColors, behind: Boolean) {
    for (pr in a.props) {
        val back = pr.type in setOf("water", "wall", "ring", "line", "leg")
        if (back != behind) continue
        when (pr.type) {
            "pad" -> drawLine(c.pad, Offset(pr.x1, pr.y1 + 2.8f), Offset(pr.x2, pr.y2 + 2.8f), 5.5f, StrokeCap.Round)
            "leg" -> {
                drawLine(c.bench, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 2.4f, StrokeCap.Round)
                drawLine(c.bench, Offset(pr.x2 - 4, pr.y2), Offset(pr.x2 + 4, pr.y2), 2.4f, StrokeCap.Round)
            }
            "line" -> drawLine(c.bench, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 2f, StrokeCap.Round)
            "box" -> drawRoundRect(c.box, Offset(pr.x1, pr.y1), Size(pr.x2 - pr.x1, pr.y2 - pr.y1), CornerRadius(2f, 2f))
            "bar" -> drawCircle(c.iron, 1.8f, Offset(pr.x1, pr.y1))
            "ring" -> drawCircle(c.bench, pr.x2, Offset(pr.x1, pr.y1), style = Stroke(1.8f))
            "circle" -> drawCircle(c.pad, pr.x2, Offset(pr.x1, pr.y1))
            "wall" -> drawLine(c.tower, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 3f)
            "water" -> drawRect(c.water, Offset(pr.x1, pr.y1), Size(pr.x2 - pr.x1, pr.y2 - pr.y1))
        }
    }
}

private fun DrawScope.drawEquipment(a: Anim, k: Skeleton, c: AnimColors, near: Boolean) {
    val w1 = Offset(k.x(Skeleton.W1), k.y(Skeleton.W1))
    val w2 = Offset(k.x(Skeleton.W2), k.y(Skeleton.W2))
    val w = if (near) w1 else w2
    val mid = (w1 + w2) / 2f
    val together = (w1 - w2).getDistance() < 4f
    val iron = if (near) c.iron else c.ironBack
    val plate = if (near) c.plate else c.plateBack
    when (a.eq) {
        "none" -> {}
        "db" -> when {
            a.goblet -> if (near) {
                drawRect(c.steel, mid + Offset(-0.9f, -6f), Size(1.8f, 12f))
                for (sy in listOf(-6.5f, 6.5f)) drawRect(c.iron, mid + Offset(-4f, sy - 1.6f), Size(8f, 3.2f))
            }
            a.db == "none" -> {}
            a.db == "bar" -> {
                drawRect(c.steel, w + Offset(-5.5f, -0.9f), Size(11f, 1.8f))
                for (sx in listOf(-5f, 5f)) drawRect(iron, w + Offset(sx - 1.4f, -3.8f), Size(2.8f, 7.6f))
            }
            else -> {
                drawCircle(iron, 4.2f, w); drawCircle(plate, 2.8f, w); drawCircle(c.steel, 1f, w)
            }
        }
        "bb", "ez" -> if (near) {
            val r = if (a.eq == "bb") 7.5f else 5.2f
            if (k.front) {
                val d = w2 - w1
                val u = d / d.getDistance().coerceAtLeast(0.001f)
                val e1 = w1 - u * 16f
                val e2 = w2 + u * 16f
                drawLine(c.steel, e1, e2, 1.6f)
                val ang = Math.toDegrees(atan2(u.y, u.x).toDouble()).toFloat()
                for (e in listOf(e1, e2)) rotate(ang, pivot = e) { drawRect(c.iron, e + Offset(-1.6f, -r), Size(3.2f, 2 * r)) }
            } else {
                drawCircle(c.iron, r, w1); drawCircle(c.plate, r * 0.62f, w1); drawCircle(c.steel, 1.3f, w1)
            }
        }
        "kb" -> {
            val one = together || a.goblet
            if (!one || near) {
                val at = if (one) mid else w
                drawArc(iron, 180f, 180f, false, at + Offset(-2f, 0f), Size(4f, 4f), style = Stroke(1.3f))
                drawCircle(iron, 4f, at + Offset(0f, 5.6f))
            }
        }
        "mb" -> if (near) drawCircle(c.ball, 5.6f, mid)
        "plate" -> if (near) { drawCircle(c.iron, 7f, mid); drawCircle(c.steel, 1.6f, mid) }
        "wheel" -> if (near) { drawCircle(c.iron, 4.2f, mid + Offset(0f, 1f)); drawCircle(c.steel, 1.4f, mid + Offset(0f, 1f)) }
        "stone" -> if (near) drawCircle(c.stone, 8.5f, mid + Offset(0f, -2f))
        "cable", "band", "rope", "strap" -> {
            val anchor = if (!near && a.anchor2 != null) a.anchor2 else a.anchor
            val src = if (a.anchor2 != null || !together) w else mid
            if (!near && a.anchor2 == null && together) return
            if (anchor != null) {
                val an = Offset(anchor.first, anchor.second)
                when (a.eq) {
                    "rope" -> {
                        val ctrl = Offset((src.x + an.x) / 2, maxOf(src.y, an.y) + 8f)
                        drawPath(Path().apply { moveTo(src.x, src.y); cubicTo(ctrl.x, ctrl.y, ctrl.x, ctrl.y, an.x, an.y) }, c.iron, style = Stroke(1.8f))
                    }
                    "band" -> drawLine(c.band, src, an, 1.6f)
                    else -> drawLine(c.iron, src, an, 0.9f)
                }
                if (a.eq != "rope") drawCircle(c.iron, 2f, an)
            }
            drawCircle(c.iron, 1.8f, src)
        }
        "machine" -> drawCircle(iron, 2f, w)
    }
}
