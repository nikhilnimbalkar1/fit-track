package app.fittrack.anim

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Stick-figure exercise animations. Each is a few key poses: where the hips, hands and feet are and how the torso leans.
 * Arms and legs are solved with two-bone IK, so a pose only needs end points. View box: x 0..100, y -6..96, floor at y 91.
 * The preview renderer (tools: render.py) uses the same geometry.
 */
object Bones {
    const val TORSO = 26f
    const val NECK = 3f
    const val HEAD = 6f
    const val UPPER = 14f
    const val FORE = 13f
    const val THIGH = 19f
    const val SHIN = 19f
    const val FOOT = 6f
}

/** All values of one pose, so poses can be mixed number by number. */
class Pose(val v: FloatArray) {
    companion object {
        const val HIP_X = 0; const val HIP_Y = 1; const val TORSO = 2; const val HEAD = 3; const val SHRUG = 4
        const val HAND_X = 5; const val HAND_Y = 6; const val HAND2_X = 7; const val HAND2_Y = 8; const val ELBOW = 9; const val ELBOW2 = 10
        const val FOOT_X = 11; const val FOOT_Y = 12; const val FOOT2_X = 13; const val FOOT2_Y = 14; const val KNEE = 15; const val KNEE2 = 16
        const val TOE = 17; const val TOE2 = 18
        const val SIZE = 19
    }

    operator fun get(i: Int) = v[i]

    fun mix(o: Pose, t: Float): Pose = Pose(FloatArray(SIZE) { v[it] + (o.v[it] - v[it]) * t })
}

data class Prop(val type: String, val x1: Float, val y1: Float, val x2: Float, val y2: Float)

data class Anim(
    val key: String,
    val name: String,
    val front: Boolean,
    val props: List<Prop>,
    /** "end", "bar" or "none". */
    val db: String,
    val goblet: Boolean,
    /** Seconds for one full repetition. */
    val period: Float,
    /** "pingpong" plays the poses there and back; "cycle" goes round. */
    val loop: String,
    val frames: List<Pose>,
)

object Anims {
    @Volatile private var cache: Map<String, Anim>? = null

    suspend fun load(context: Context): Map<String, Anim> = cache ?: withContext(Dispatchers.IO) {
        cache ?: parse(context.assets.open("anims.json").bufferedReader().use { it.readText() }).also { cache = it }
    }

    fun cached(): Map<String, Anim>? = cache

    fun parse(text: String): Map<String, Anim> =
        Json.parseToJsonElement(text).jsonArray.map { parseOne(it.jsonObject) }.associateBy { it.key }

    private fun num(o: JsonObject, k: String): Float? = o[k]?.jsonPrimitive?.double?.toFloat()
    private fun pt(o: JsonObject, k: String): Pair<Float, Float>? = (o[k] as? JsonArray)?.let { it[0].jsonPrimitive.double.toFloat() to it[1].jsonPrimitive.double.toFloat() }

    private fun parseOne(o: JsonObject): Anim {
        val front = o["view"]?.jsonPrimitive?.content == "front"
        val frames = o["frames"]!!.jsonArray.map { f -> pose(f.jsonObject, front) }
        val props = (o["props"] as? JsonArray).orEmpty().map { p ->
            val po = p.jsonObject
            val xs = po["p"]!!.jsonArray.map { it.jsonPrimitive.double.toFloat() }
            Prop(po["t"]!!.jsonPrimitive.content, xs[0], xs[1], xs[2], xs[3])
        }
        return Anim(
            key = o["key"]!!.jsonPrimitive.content,
            name = o["name"]?.jsonPrimitive?.content ?: "",
            front = front,
            props = props,
            db = o["db"]?.jsonPrimitive?.content ?: "end",
            goblet = o["goblet"]?.jsonPrimitive?.boolean ?: false,
            period = num(o, "period") ?: 2f,
            loop = o["loop"]?.jsonPrimitive?.content ?: "pingpong",
            frames = frames,
        )
    }

    /** Fills in the defaults the preview renderer uses, so every pose has every value. */
    private fun pose(f: JsonObject, front: Boolean): Pose {
        val v = FloatArray(Pose.SIZE)
        val hip = pt(f, "hip")!!
        val hand = pt(f, "hand")!!
        val hand2 = pt(f, "hand2") ?: hand
        val foot = pt(f, "foot")!!
        val foot2 = pt(f, "foot2") ?: foot
        v[Pose.HIP_X] = hip.first; v[Pose.HIP_Y] = hip.second
        v[Pose.TORSO] = num(f, "torso")!!
        v[Pose.HEAD] = num(f, "head") ?: 0f
        v[Pose.SHRUG] = num(f, "shrug") ?: 0f
        v[Pose.HAND_X] = hand.first; v[Pose.HAND_Y] = hand.second
        v[Pose.HAND2_X] = hand2.first; v[Pose.HAND2_Y] = hand2.second
        v[Pose.ELBOW] = num(f, "elbow") ?: 1f
        v[Pose.ELBOW2] = num(f, "elbow2") ?: num(f, "elbow") ?: 1f
        v[Pose.FOOT_X] = foot.first; v[Pose.FOOT_Y] = foot.second
        v[Pose.FOOT2_X] = foot2.first; v[Pose.FOOT2_Y] = foot2.second
        v[Pose.KNEE] = num(f, "knee") ?: -1f
        v[Pose.KNEE2] = num(f, "knee2") ?: num(f, "knee") ?: -1f
        v[Pose.TOE] = num(f, "toe") ?: 0f
        v[Pose.TOE2] = num(f, "toe2") ?: num(f, "toe") ?: if (front) 90f else 0f
        return Pose(v)
    }
}

private fun smooth(t: Float) = t * t * (3 - 2 * t)

/** The pose at [u] (0..1) of one repetition. Ping-pong eases in and out at both ends; cycles run at an even speed. */
fun poseAt(a: Anim, u: Float): Pose {
    val fr = a.frames
    if (fr.size == 1) return fr[0]
    val w = u - floor(u)
    if (a.loop == "cycle") {
        val pos = w * fr.size
        val i = floor(pos).toInt().coerceIn(0, fr.size - 1)
        return fr[i].mix(fr[(i + 1) % fr.size], pos - i)
    }
    val half = if (w < 0.5f) w * 2 else (1 - w) * 2
    val pos = smooth(half) * (fr.size - 1)
    val i = floor(pos).toInt().coerceIn(0, fr.size - 2)
    return fr[i].mix(fr[i + 1], pos - i)
}

/** Draw operations in view-box units. Back limbs come first and are drawn paler. */
sealed interface Op {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float, val back: Boolean) : Op
    data class Head(val x: Float, val y: Float, val r: Float) : Op
    /** A dumbbell: "end" is seen end-on (a disc), "bar" from the side. */
    data class Bell(val x: Float, val y: Float, val angle: Float, val bar: Boolean, val back: Boolean) : Op
}

private fun dir(deg: Float): Pair<Float, Float> {
    val r = Math.toRadians(deg.toDouble())
    return cos(r).toFloat() to sin(r).toFloat()
}

/** Two-bone IK from [rx],[ry] to the target; [sign] picks which way the middle joint bends. Returns joint and end. */
fun ik(rx: Float, ry: Float, tx: Float, ty: Float, l1: Float, l2: Float, sign: Float): FloatArray {
    val dx = tx - rx
    val dy = ty - ry
    val dist = hypot(dx, dy).coerceIn(abs(l1 - l2) + 0.01f, l1 + l2 - 0.01f)
    val base = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    val c = ((l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist)).coerceIn(-1f, 1f)
    val a = Math.toDegrees(acos(c.toDouble())).toFloat()
    val (jx, jy) = dir(base + sign * a)
    val (ex, ey) = dir(base)
    val px = rx + l1 * jx
    val py = ry + l1 * jy
    // At a key pose (sign ±1) the end lands exactly on the target. While the bend flips between poses the sign is
    // fractional; pointing the lower bone at the target then keeps both bones their true length.
    val qx = rx + dist * ex - px
    val qy = ry + dist * ey - py
    val q = hypot(qx, qy).coerceAtLeast(1e-4f)
    return floatArrayOf(px, py, px + l2 * qx / q, py + l2 * qy / q)
}

fun geometry(a: Anim, p: Pose): List<Op> {
    val ops = ArrayList<Op>(24)
    val hx = p[Pose.HIP_X]
    val hy = p[Pose.HIP_Y]
    val t = p[Pose.TORSO]
    val (tx, ty) = dir(t)
    val sx = hx + Bones.TORSO * tx
    val sy = hy + Bones.TORSO * ty
    val shrug = p[Pose.SHRUG]
    val (nx, ny) = dir(t + p[Pose.HEAD])
    val headX = sx + (Bones.NECK + Bones.HEAD) * nx
    val headY = sy + (Bones.NECK + Bones.HEAD) * ny
    var sh1x = sx; var sh1y = sy; var sh2x = sx; var sh2y = sy
    var hp1x = hx; var hp1y = hy; var hp2x = hx; var hp2y = hy
    if (a.front) {
        val (px, py) = dir(t + 90)
        sh1x = sx + 7 * px; sh1y = sy + 7 * py - shrug
        sh2x = sx - 7 * px; sh2y = sy - 7 * py - shrug
        hp1x = hx + 4 * px; hp1y = hy + 4 * py
        hp2x = hx - 4 * px; hp2y = hy - 4 * py
        if (sh1x > sh2x) {
            sh1x = sh2x.also { sh2x = sh1x }; sh1y = sh2y.also { sh2y = sh1y }
            hp1x = hp2x.also { hp2x = hp1x }; hp1y = hp2y.also { hp2y = hp1y }
        }
    }
    val backLayer = !a.front

    fun limb(rx: Float, ry: Float, txx: Float, tyy: Float, l1: Float, l2: Float, sign: Float, back: Boolean): FloatArray {
        val r = ik(rx, ry, txx, tyy, l1, l2, sign)
        ops += Op.Line(rx, ry, r[0], r[1], 4.6f, back)
        ops += Op.Line(r[0], r[1], r[2], r[3], 4.2f, back)
        return r
    }

    val f2 = limb(hp2x, hp2y, p[Pose.FOOT2_X], p[Pose.FOOT2_Y], Bones.THIGH, Bones.SHIN, p[Pose.KNEE2], backLayer)
    if (a.front) ops += Op.Line(f2[2], f2[3], f2[2] + 4, f2[3] + 1, 3.6f, backLayer)
    else dir(p[Pose.TOE2]).let { (fx, fy) -> ops += Op.Line(f2[2], f2[3], f2[2] + Bones.FOOT * fx, f2[3] + Bones.FOOT * fy, 3.6f, backLayer) }
    val h2 = limb(sh2x, sh2y, p[Pose.HAND2_X], p[Pose.HAND2_Y], Bones.UPPER, Bones.FORE, p[Pose.ELBOW2], backLayer)
    if (a.front) {
        ops += Op.Line((sh1x + sh2x) / 2, (sh1y + sh2y) / 2, hx, hy, 7.5f, false)
        ops += Op.Line(sh1x, sh1y, sh2x, sh2y, 5f, false)
        ops += Op.Line(hp1x, hp1y, hp2x, hp2y, 5f, false)
    } else {
        ops += Op.Line(hx, hy, sx, sy, 7.5f, false)
    }
    ops += Op.Head(headX, headY, Bones.HEAD)
    val f1 = limb(hp1x, hp1y, p[Pose.FOOT_X], p[Pose.FOOT_Y], Bones.THIGH, Bones.SHIN, p[Pose.KNEE], false)
    if (a.front) ops += Op.Line(f1[2], f1[3], f1[2] - 4, f1[3] + 1, 3.6f, false)
    else dir(p[Pose.TOE]).let { (fx, fy) -> ops += Op.Line(f1[2], f1[3], f1[2] + Bones.FOOT * fx, f1[3] + Bones.FOOT * fy, 3.6f, false) }
    val h1 = limb(sh1x, sh1y, p[Pose.HAND_X], p[Pose.HAND_Y], Bones.UPPER, Bones.FORE, p[Pose.ELBOW], false)
    when {
        a.goblet -> ops += Op.Bell((h1[2] + h2[2]) / 2, (h1[3] + h2[3]) / 2, 90f, bar = true, back = false)
        a.db != "none" -> {
            ops += Op.Bell(h2[2], h2[3], 0f, a.db == "bar", back = true)
            ops += Op.Bell(h1[2], h1[3], 0f, a.db == "bar", back = false)
        }
    }
    return ops
}
