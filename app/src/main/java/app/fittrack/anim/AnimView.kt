package app.fittrack.anim

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.abs
import kotlin.math.sign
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
    /** The lit edge of each body part, as if the light came from the top left. */
    val hi: Color = figure, val backHi: Color = back,
    val shoe: Color = figure, val sole: Color = floor, val padTop: Color = pad,
    val shadow: Color = Color.Black.copy(alpha = 0.16f),
) {
    /** For the play button over a paused animation. */
    val bell: Color get() = lit
}

/** The orange of working muscles, in the animations and the muscle map. */
val LIT = Color(0xFFFF6B1A)

/** The bright middle of a working muscle's glow. */
private val LIT_CORE = Color(0xFFFF9A52)

@Composable
fun animColors(background: Color): AnimColors {
    val c = MaterialTheme.colorScheme
    return animColorsFor(background, c.onSurface, c.onSurfaceVariant)
}

/** The figure's colours on [background], from the theme's text colours: a slate figure by day, a pale one at night. */
fun animColorsFor(background: Color, onSurface: Color, onSurfaceVariant: Color): AnimColors {
    val dark = background.luminance() < 0.4f
    val figure = lerp(background, onSurface, 0.92f)
    val back = lerp(background, onSurface, 0.34f)
    val pad = lerp(background, onSurface, if (dark) 0.4f else 0.8f)
    val iron = lerp(background, onSurface, if (dark) 0.78f else 0.96f)
    return AnimColors(
        figure = figure,
        back = back,
        lit = LIT,
        litBack = lerp(background, LIT, 0.55f),
        iron = iron,
        ironBack = lerp(background, onSurface, 0.32f),
        plate = lerp(iron, background, 0.22f),
        plateBack = lerp(background, onSurface, 0.24f),
        steel = lerp(background, onSurfaceVariant, if (dark) 0.75f else 0.42f),
        pad = pad,
        bench = lerp(background, onSurfaceVariant, 0.38f),
        box = lerp(background, onSurfaceVariant, 0.25f),
        floor = lerp(background, onSurfaceVariant, 0.2f),
        tower = lerp(background, onSurfaceVariant, 0.16f),
        band = Color(0xFF26A69A),
        water = Color(0xFF64A8F0).copy(alpha = 0.22f),
        stone = lerp(background, onSurfaceVariant, 0.5f),
        ball = Color(0xFF8A5A3C),
        hi = if (dark) lerp(figure, Color.White, 0.6f) else lerp(figure, background, 0.14f),
        backHi = if (dark) lerp(back, Color.White, 0.12f) else lerp(back, background, 0.22f),
        shoe = onSurface,
        sole = lerp(background, onSurfaceVariant, 0.28f),
        padTop = if (dark) lerp(pad, Color.White, 0.14f) else lerp(pad, background, 0.2f),
        shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.16f),
    )
}

/** True under an open page: nothing is seen there, so nothing needs to move. */
val LocalCovered = compositionLocalOf { false }

/**
 * Plays [anim] in a loop. Tap to pause. With system animations off it starts paused.
 * [still] shows one fixed moment (0..1) instead. A thumbnail that isn't [interactive] plays without a pause control,
 * so the card under it takes the tap; with system animations off it shows a still.
 * [lit] glows as the working muscles (the animation's own by default); [faint] glows softly as the helpers.
 */
@Composable
fun ExerciseAnimation(
    anim: Anim, background: Color, modifier: Modifier = Modifier, still: Float? = null, label: String = anim.name,
    interactive: Boolean = true, lit: Set<String>? = null, faint: Set<String> = emptySet(),
) {
    val ctx = LocalContext.current
    val motionOff = remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    var playing by remember(anim.key) { mutableStateOf(still == null && !motionOff) }
    var u by remember(anim.key) { mutableFloatStateOf(still ?: 0.5f) }
    val held = LocalInspectionMode.current || LocalCovered.current
    LaunchedEffect(anim.key, playing, held) {
        if (!playing || held) return@LaunchedEffect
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
    val main = lit ?: anim.lit
    val helpers = faint - main
    Box(modifier.then(tappable).semantics { contentDescription = "Animation of $label" }) {
        Canvas(Modifier.matchParentSize()) { drawAnim(anim, poseAt(anim, u), colors, main, helpers, if (playing) effortAt(anim, u) else 0.7f) }
        if (still == null && !playing && interactive) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.bell, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(28.dp))
        }
    }
}

// ---------- Shapes ----------

private operator fun Offset.times(f: Float) = Offset(x * f, y * f)
private fun unitOf(v: Offset): Offset { val l = v.getDistance().coerceAtLeast(1e-4f); return Offset(v.x / l, v.y / l) }
private fun perp(u: Offset) = Offset(-u.y, u.x)
private fun dirOf(deg: Float): Offset {
    val r = Math.toRadians(deg.toDouble())
    return Offset(cos(r).toFloat(), sin(r).toFloat())
}

/** How far [q] lies to one side of the line a→b, signed: which side a bend folds toward. */
private fun sideOf(a: Offset, b: Offset, q: Offset): Float { val u = unitOf(b - a); val p = perp(u); val d = q - a; return d.x * p.x + d.y * p.y }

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

/** A closed, soft curve through every point (Catmull-Rom): the outline of a body part. */
private fun spline(pts: List<Offset>): Path = Path().apply {
    val n = pts.size
    fun p(i: Int) = pts[((i % n) + n) % n]
    moveTo(p(0).x, p(0).y)
    for (i in 0 until n) {
        val p0 = p(i - 1); val p1 = p(i); val p2 = p(i + 1); val p3 = p(i + 2)
        cubicTo(p1.x + (p2.x - p0.x) / 6, p1.y + (p2.y - p0.y) / 6, p2.x - (p3.x - p1.x) / 6, p2.y - (p3.y - p1.y) / 6, p2.x, p2.y)
    }
    close()
}

/**
 * An arm or leg segment from [a] to [b], [r0] wide at the root, [rm] at the muscle belly and [r1] at the end, with
 * [bulge] more on [side] (+1 or -1 of the line a→b): biceps inside the elbow's bend, calves inside the knee's.
 */
private fun limbPath(a: Offset, b: Offset, r0: Float, rm: Float, r1: Float, side: Float, bulge: Float): Path {
    val u = unitOf(b - a)
    val p = perp(u)
    val len = (b - a).getDistance()
    fun at(f: Float, w: Float) = a + u * (len * f) + p * w
    val plus = if (side > 0) bulge else 0f
    val minus = if (side < 0) bulge else 0f
    return spline(listOf(
        a - u * (r0 * 0.85f), at(0f, r0), at(0.38f, rm + plus), at(0.78f, (rm + r1) / 2 + plus * 0.3f), at(1f, r1), b + u * (r1 * 0.85f),
        at(1f, -r1), at(0.78f, -(rm + r1) / 2 - minus * 0.3f), at(0.38f, -rm - minus), at(0f, -r0),
    ))
}

/** Fills [path] lit from the top left: its colour, with a thin lighter rim along the upper edges. */
private fun DrawScope.shaded(path: Path, base: Color, hi: Color) {
    drawPath(path, hi)
    clipPath(path) { translate(0.55f, 0.75f) { drawPath(path, base) } }
}

/** A working muscle inside a limb: an orange glow, brightest at [center], kept within the limb's outline. */
private fun DrawScope.glowIn(limb: Path, center: Offset, radius: Float, strength: Float) {
    if (strength <= 0.02f) return
    clipPath(limb) { drawCircle(Brush.radialGradient(listOf(LIT.copy(alpha = strength.coerceAtMost(1f)), LIT.copy(alpha = 0f)), center, radius), radius, center) }
}

/** A working muscle on the torso: a soft halo spilling past the body, then the muscle's own shape. */
private fun DrawScope.glowShape(shape: Path, center: Offset, radius: Float, strength: Float) {
    if (strength <= 0.02f) return
    val halo = radius * 2.1f
    drawCircle(Brush.radialGradient(listOf(LIT.copy(alpha = 0.34f * strength), LIT.copy(alpha = 0f)), center, halo), halo, center)
    drawPath(shape, Brush.radialGradient(listOf(LIT_CORE, LIT), center, radius), alpha = (0.4f + 0.6f * strength).coerceAtMost(1f))
}

// ---------- The figure ----------

/**
 * Draws one pose in view-box units (x 0..100, y -6..96): a soft shadow, props, the far limbs paler, the torso and
 * head, the near limbs, and what's in the hands. Muscles in [lit] glow with [effort] (0..1); [faint] ones glow softly.
 */
fun DrawScope.drawAnim(a: Anim, p: Pose, colors: AnimColors, lit: Set<String> = a.lit, faint: Set<String> = emptySet(), effort: Float = 0.7f) {
    val s = min(size.width / 100f, size.height / 102f)
    val ox = (size.width - 100f * s) / 2
    val oy = (size.height - 102f * s) / 2
    withTransform({
        translate(ox, oy + 6f * s)
        scale(s, s, pivot = Offset.Zero)
    }) {
        drawFigureScene(a, p, colors, lit, faint, effort)
    }
}

private fun DrawScope.drawFigureScene(a: Anim, p: Pose, c: AnimColors, lit: Set<String>, faint: Set<String>, effort: Float) {
    val k = skeleton(a, p)
    fun o(j: Int) = Offset(k.x(j), k.y(j))
    val strong = 0.35f + 0.65f * effort
    // From the front nothing hides the other side, so it's drawn nearly as strong; side on it's the far, paler side.
    val farBase = if (k.front) lerp(c.figure, c.back, 0.18f) else c.back
    val farHi = if (k.front) lerp(c.hi, c.backHi, 0.18f) else c.backHi
    fun glow(m: String, near: Boolean = true): Float {
        val g = when (m) { in lit -> strong; in faint -> 0.42f * effort; else -> 0f }
        return if (near || k.front) g else g * 0.5f
    }
    // The floor, a soft shadow under the figure and its bench, then the props.
    drawRect(c.floor, Offset(2f, 91.6f), Size(96f, 0.7f))
    if (a.eq == "cable") listOfNotNull(a.anchor, a.anchor2).forEach { (x, _) -> drawLine(c.tower, Offset(x, -6f), Offset(x, 91f), 2.2f) }
    run {
        val xs = mutableListOf(k.x(Skeleton.A1), k.x(Skeleton.A2), k.x(Skeleton.HIP))
        for (pr in a.props) if (pr.type in setOf("pad", "leg", "box")) { xs += pr.x1; xs += pr.x2 }
        val lo = xs.min()
        val hi = xs.max()
        val cx = (lo + hi) / 2
        val rx = ((hi - lo) / 2 + 9f).coerceIn(14f, 44f)
        withTransform({ scale(1f, 0.09f, pivot = Offset(cx, 91.9f)) }) {
            drawCircle(Brush.radialGradient(listOf(c.shadow, Color.Transparent), Offset(cx, 91.9f), rx), rx, Offset(cx, 91.9f))
        }
    }
    drawProps(a, c, behind = true)
    drawProps(a, c, behind = false)
    val front = dirOf(k.torso + 90) // toward the front of the body

    fun leg(hp: Int, kn: Int, an: Int, toe: Int, near: Boolean) {
        val base = if (near) c.figure else farBase
        val hi = if (near) c.hi else farHi
        val h = o(hp); val kk = o(kn); val an_ = o(an)
        // Quads on the front of the thigh, away from the fold of the knee; a straight leg takes the body's front.
        val fold = sideOf(h, kk, an_)
        val quadSide = if (abs(fold) > 1.2f) -sign(fold) else sign(sideOf(h, kk, h + front * 4f)).takeIf { it != 0f } ?: 1f
        val thigh = limbPath(h, kk, 4.7f, 4.9f, 3.4f, quadSide, 0.5f)
        shaded(thigh, base, hi)
        val tu = unitOf(kk - h); val tp = perp(tu)
        val tMid = h + (kk - h) * 0.45f
        glowIn(thigh, tMid + tp * (2.4f * quadSide), 6f, glow("quads", near))
        glowIn(thigh, tMid - tp * (2.4f * quadSide), 6f, glow("hamstrings", near))
        // Calf inside the knee's bend, toward the thigh.
        val bend = sideOf(kk, an_, h)
        val calfSide = if (abs(bend) > 1.2f) sign(bend) else -quadSide
        val shin = limbPath(kk, an_, 3.3f, 3.0f, 2.1f, calfSide, 1.1f)
        shaded(shin, base, hi)
        glowIn(shin, kk + (an_ - kk) * 0.32f + perp(unitOf(an_ - kk)) * (2f * calfSide), 4.5f, glow("calves", near))
        shoe(an_, o(toe), kk, near || k.front, c)
    }

    fun arm(sh: Int, el: Int, wr: Int, near: Boolean) {
        val base = if (near) c.figure else farBase
        val hi = if (near) c.hi else farHi
        val s0 = o(sh); val e = o(el); val w = o(wr)
        // Biceps inside the elbow's bend, triceps outside; a straight arm takes the body's front for the biceps.
        val bend = sideOf(s0, e, w)
        val inside = if (abs(bend) > 1.2f) sign(bend) else sign(sideOf(s0, e, s0 + front * 4f)).takeIf { it != 0f } ?: 1f
        val upper = limbPath(s0, e, 3.6f, 3.8f, 2.8f, inside, 0.4f)
        shaded(upper, base, hi)
        val up = perp(unitOf(e - s0))
        val uMid = s0 + (e - s0) * 0.52f
        glowIn(upper, uMid + up * (2.2f * inside), 4.8f, glow("biceps", near))
        glowIn(upper, uMid - up * (2.2f * inside), 4.8f, glow("triceps", near))
        val fore = limbPath(e, w, 2.9f, 3.1f, 2.0f, inside, 0.3f)
        shaded(fore, base, hi)
        glowIn(fore, e + (w - e) * 0.35f, 4f, glow("forearms", near))
        val fu = unitOf(w - e)
        val fist = w + fu * 1.2f
        val ang = Math.toDegrees(atan2(fu.y, fu.x).toDouble()).toFloat()
        rotate(ang, pivot = fist) { drawOval(base, fist - Offset(2.5f, 2.2f), Size(5f, 4.4f)) }
    }

    leg(Skeleton.HP2, Skeleton.K2, Skeleton.A2, Skeleton.T2, false)
    arm(Skeleton.SH2, Skeleton.E2, Skeleton.W2, false)
    drawEquipment(a, k, c, near = false)
    if (k.front) drawTorsoFront(k, c, ::glow) else drawTorsoSide(k, c, ::glow)
    leg(Skeleton.HP1, Skeleton.K1, Skeleton.A1, Skeleton.T1, true)
    arm(Skeleton.SH1, Skeleton.E1, Skeleton.W1, true)
    // The shoulder cap over the top of the near arm, glowing when the front delts work.
    run {
        val sh = o(Skeleton.SH1)
        val e = o(Skeleton.E1)
        val cap = sh + (e - sh) * 0.14f
        val ang = Math.toDegrees(atan2((e - sh).y, (e - sh).x).toDouble()).toFloat()
        val path = Path().apply { addOval(Rect(cap.x - 4.5f, cap.y - 3.9f, cap.x + 4.5f, cap.y + 3.9f)) }
        rotate(ang, pivot = cap) {
            shaded(path, c.figure, c.hi)
            glowIn(path, cap, 4.6f, glow("front_delt"))
        }
    }
    drawEquipment(a, k, c, near = true)
}

/** A trainer, side on or from the front: heel, toe and a light sole line, set by the shin so it never flips over. */
private fun DrawScope.shoe(ankle: Offset, toe: Offset, knee: Offset, near: Boolean, c: AnimColors) {
    val len = (toe - ankle).getDistance().coerceAtLeast(0.5f)
    val d = unitOf(toe - ankle)
    var up = perp(d)
    if ((knee - ankle).let { it.x * up.x + it.y * up.y } < 0) up = up * -1f
    val sc = len / Bones.FOOT
    fun f(x: Float, y: Float) = ankle + d * (x * sc) + up * y
    drawPath(spline(listOf(f(-2.1f, -1.2f), f(-2.3f, 1.4f), f(0.4f, 2.5f), f(3.2f, 1.6f), f(6.3f, 0.5f), f(7.2f, -0.6f), f(6.4f, -1.3f), f(1.5f, -1.35f))), if (near) c.shoe else c.back)
    if (near) drawLine(c.sole, f(-1.9f, -1.0f), f(6.6f, -1.0f), 0.55f, StrokeCap.Round)
}

/** The torso side on: glutes, lower back, ribs and chest, then neck and head in profile, facing the chest's way. */
private fun DrawScope.drawTorsoSide(k: Skeleton, c: AnimColors, glow: (String, Boolean) -> Float) {
    val hip = Offset(k.x(Skeleton.HIP), k.y(Skeleton.HIP))
    val sh = Offset(k.x(Skeleton.SH), k.y(Skeleton.SH))
    val axis = sh - hip
    val n = dirOf(k.torso + 90)
    fun at(f: Float, w: Float) = hip + axis * f + n * w
    val torso = spline(listOf(
        at(-0.05f, 4.1f), at(0.18f, 3.7f), at(0.38f, 4.1f), at(0.58f, 5.3f), at(0.75f, 6.9f), at(0.91f, 6.3f), at(1.03f, 4.0f), at(1.1f, 1.4f), at(1.08f, -2.2f),
        at(1.0f, -5.0f), at(0.82f, -5.5f), at(0.56f, -4.8f), at(0.33f, -4.0f), at(0.13f, -4.7f), at(-0.02f, -6.1f), at(-0.13f, -3.6f),
    ))
    shaded(torso, c.figure, c.hi)
    glowShape(spline(listOf(at(0.56f, 1.0f), at(0.66f, 5.2f), at(0.75f, 6.6f), at(0.9f, 6.0f), at(0.99f, 3.7f), at(0.93f, 1.0f))), at(0.78f, 4.2f), 5.5f, glow("chest", true))
    glowShape(spline(listOf(at(0.12f, 0.6f), at(0.16f, 3.6f), at(0.36f, 3.9f), at(0.52f, 4.6f), at(0.54f, 0.6f))), at(0.33f, 2.6f), 5f, glow("abs", true))
    glowShape(spline(listOf(at(0.5f, -0.4f), at(0.92f, -0.4f), at(0.96f, -4.4f), at(0.8f, -5.2f), at(0.55f, -4.5f))), at(0.75f, -3f), 5.5f, maxOf(glow("lats", true), glow("traps", true)))
    glowShape(spline(listOf(at(0.1f, -0.6f), at(0.42f, -0.6f), at(0.4f, -3.9f), at(0.2f, -4.3f), at(0.08f, -5.2f))), at(0.25f, -3f), 4.5f, glow("lower_back", true))
    glowShape(spline(listOf(at(-0.11f, -3.4f), at(0.0f, -0.8f), at(0.13f, -1.6f), at(0.12f, -4.6f), at(-0.01f, -6f))), at(0.0f, -3.8f), 4.4f, glow("glutes", true))
    // Neck, then the head in profile: crown, brow, nose, chin, jaw and the back of the skull.
    val head = Offset(k.x(Skeleton.HEAD), k.y(Skeleton.HEAD))
    val hu = unitOf(head - sh)
    val hn = perp(hu).let { if (it.x * n.x + it.y * n.y < 0) it * -1f else it }
    shaded(capsule(sh.x, sh.y, sh.x + hu.x * 5f, sh.y + hu.y * 5f, 2.5f, 2.3f), c.figure, c.hi)
    fun hd(a: Float, b: Float) = head + hu * a + hn * b
    shaded(spline(listOf(hd(6f, 0.6f), hd(4.7f, 4.1f), hd(2.4f, 5.2f), hd(1.4f, 6.3f), hd(0.4f, 5.5f), hd(-1.6f, 5.3f), hd(-3.6f, 4.6f), hd(-5f, 2f), hd(-5.2f, -2.4f), hd(-2.2f, -5.5f), hd(2.2f, -5.8f), hd(5.2f, -3.4f))), c.figure, c.hi)
}

/** The torso from the front: broad shoulders, chest and waist, shoulder caps, then neck and head. */
private fun DrawScope.drawTorsoFront(k: Skeleton, c: AnimColors, glow: (String, Boolean) -> Float) {
    val s1 = Offset(k.x(Skeleton.SH1), k.y(Skeleton.SH1))
    val s2 = Offset(k.x(Skeleton.SH2), k.y(Skeleton.SH2))
    val sc = (s1 + s2) * 0.5f
    val hc = Offset(k.x(Skeleton.HIP), k.y(Skeleton.HIP))
    val axis = sc - hc
    val px = perp(unitOf(axis))
    fun at(f: Float, w: Float) = hc + axis * f + px * w
    val torso = spline(listOf(at(1.05f, 5.4f), at(0.98f, 8.8f), at(0.78f, 7.6f), at(0.55f, 6.0f), at(0.3f, 5.3f), at(0.08f, 5.9f), at(-0.08f, 5.6f), at(-0.1f, 0f),
        at(-0.08f, -5.6f), at(0.08f, -5.9f), at(0.3f, -5.3f), at(0.55f, -6.0f), at(0.78f, -7.6f), at(0.98f, -8.8f), at(1.05f, -5.4f)))
    shaded(torso, c.figure, c.hi)
    for (sd in listOf(1f, -1f)) {
        glowShape(spline(listOf(at(0.62f, sd * 0.6f), at(0.66f, sd * 5.8f), at(0.86f, sd * 7.4f), at(0.94f, sd * 3.6f), at(0.9f, sd * 0.6f))), at(0.78f, sd * 3.6f), 4.6f, glow("chest", true))
        glowShape(spline(listOf(at(0.42f, sd * 5f), at(0.86f, sd * 8.2f), at(0.66f, sd * 6.4f))), at(0.66f, sd * 6.2f), 3.6f, glow("lats", true))
    }
    glowShape(spline(listOf(at(0.16f, 3.4f), at(0.55f, 3.9f), at(0.55f, -3.9f), at(0.16f, -3.4f))), at(0.36f, 0f), 5f, glow("abs", true))
    glowShape(spline(listOf(at(1.02f, 5f), at(1.12f, 2f), at(1.12f, -2f), at(1.02f, -5f), at(0.95f, 0f))), at(1.04f, 0f), 4.5f, glow("traps", true))
    for (s in listOf(s1, s2)) {
        val cap = Path().apply { addOval(Rect(s.x - 3.9f, s.y - 3.9f, s.x + 3.9f, s.y + 3.9f)) }
        shaded(cap, c.figure, c.hi)
        glowIn(cap, s, 4f, glow("front_delt", true))
    }
    val head = Offset(k.x(Skeleton.HEAD), k.y(Skeleton.HEAD))
    val hu = unitOf(head - sc)
    val hp = perp(hu)
    shaded(capsule(sc.x, sc.y, sc.x + hu.x * 5f, sc.y + hu.y * 5f, 2.6f, 2.4f), c.figure, c.hi)
    fun hd(a: Float, b: Float) = head + hu * a + hp * b
    shaded(spline(listOf(hd(6f, 0f), hd(4.6f, 4.4f), hd(0.5f, 5.3f), hd(-3.2f, 4.3f), hd(-5.6f, 1.6f), hd(-5.6f, -1.6f), hd(-3.2f, -4.3f), hd(0.5f, -5.3f), hd(4.6f, -4.4f))), c.figure, c.hi)
}

/** Benches, boxes and the rest: padded tops with a light edge, frames with feet. */
private fun DrawScope.drawProps(a: Anim, c: AnimColors, behind: Boolean) {
    for (pr in a.props) {
        val back = pr.type in setOf("water", "wall", "ring", "line", "leg")
        if (back != behind) continue
        when (pr.type) {
            "pad" -> {
                val p1 = Offset(pr.x1, pr.y1 + 2.8f)
                val p2 = Offset(pr.x2, pr.y2 + 2.8f)
                drawPath(capsule(p1.x, p1.y, p2.x, p2.y, 3.0f, 3.0f), c.pad)
                val u = unitOf(p2 - p1)
                var n = perp(u)
                if (n.y > 0) n = n * -1f
                drawLine(c.padTop, p1 + u * 1.2f + n * 1.6f, p2 - u * 1.2f + n * 1.6f, 1.3f, StrokeCap.Round)
            }
            "leg" -> {
                drawLine(c.bench, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 2.3f, StrokeCap.Round)
                drawLine(c.bench, Offset(pr.x2 - 4.5f, pr.y2), Offset(pr.x2 + 4.5f, pr.y2), 2.1f, StrokeCap.Round)
            }
            "line" -> drawLine(c.bench, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 2f, StrokeCap.Round)
            "box" -> {
                drawRoundRect(c.box, Offset(pr.x1, pr.y1), Size(pr.x2 - pr.x1, pr.y2 - pr.y1), CornerRadius(2f, 2f))
                drawRoundRect(lerp(c.box, c.bench, 0.35f), Offset(pr.x1 + 0.8f, pr.y1 + 0.6f), Size(pr.x2 - pr.x1 - 1.6f, 1.3f), CornerRadius(0.65f, 0.65f))
            }
            "bar" -> drawCircle(c.iron, 1.8f, Offset(pr.x1, pr.y1))
            "ring" -> drawCircle(c.bench, pr.x2, Offset(pr.x1, pr.y1), style = Stroke(1.8f))
            "circle" -> drawCircle(c.pad, pr.x2, Offset(pr.x1, pr.y1))
            "wall" -> drawLine(c.tower, Offset(pr.x1, pr.y1), Offset(pr.x2, pr.y2), 3f)
            "water" -> drawRect(c.water, Offset(pr.x1, pr.y1), Size(pr.x2 - pr.x1, pr.y2 - pr.y1))
        }
    }
}

/** A hex dumbbell seen end on: the plate, its face, the handle's end, and a glint. */
private fun DrawScope.hexEnd(at: Offset, plate: Color, face: Color, hub: Color, glint: Boolean) {
    fun hex(r: Float) = Path().apply {
        for (i in 0 until 6) {
            val a = PI / 6 + i * PI / 3
            val x = at.x + r * cos(a).toFloat()
            val y = at.y + r * sin(a).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    translate(0.5f, 0.5f) { drawPath(hex(4.9f), plate) }
    drawPath(hex(4.9f), plate)
    drawPath(hex(3.7f), face)
    drawCircle(hub, 1.25f, at)
    if (glint) drawArc(Color.White.copy(alpha = 0.18f), 189f, 90f, false, at - Offset(4.1f, 4.1f), Size(8.2f, 8.2f), style = Stroke(0.5f))
}

/** A hex dumbbell side on: handle and two plates, along [angle] degrees. */
private fun DrawScope.hexSide(at: Offset, angle: Float, plate: Color, face: Color, steel: Color) {
    rotate(angle, pivot = at) {
        drawRoundRect(steel, at + Offset(-5.5f, -0.9f), Size(11f, 1.8f), CornerRadius(0.9f, 0.9f))
        for (sx in listOf(-5.2f, 5.2f)) {
            drawRoundRect(plate, at + Offset(sx - 1.6f, -4.3f), Size(3.2f, 8.6f), CornerRadius(1.1f, 1.1f))
            drawRoundRect(face, at + Offset(sx - 0.7f, -3.3f), Size(1.4f, 6.6f), CornerRadius(0.7f, 0.7f))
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
            a.goblet -> if (near) hexSide(mid, 90f, c.iron, c.plate, c.steel)
            a.db == "none" -> {}
            // From the front both dumbbells are in plain view, so both are drawn full strength.
            a.db == "bar" -> if (near || k.front) hexSide(w, 0f, c.iron, c.plate, c.steel) else hexSide(w, 0f, c.ironBack, c.plateBack, c.steel)
            else -> if (near || k.front) hexEnd(w, c.iron, c.plate, c.steel, near) else hexEnd(w, c.ironBack, c.plateBack, c.ironBack, false)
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
                drawCircle(c.iron, r, w1); drawCircle(c.plate, r * 0.78f, w1); drawCircle(c.iron, r * 0.5f, w1); drawCircle(c.steel, 1.3f, w1)
                drawArc(Color.White.copy(alpha = 0.16f), 190f, 85f, false, w1 - Offset(r * 0.88f, r * 0.88f), Size(r * 1.76f, r * 1.76f), style = Stroke(0.6f))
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
