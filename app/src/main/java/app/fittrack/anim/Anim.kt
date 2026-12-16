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
 * Exercise animations. Each is a few key poses: where the hips, hands and feet are and how the torso leans.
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
    /** Dumbbell style: "end", "bar" or "none". */
    val db: String,
    val goblet: Boolean,
    /** Seconds for one full repetition. */
    val period: Float,
    /** "pingpong" plays the poses there and back; "cycle" goes round. */
    val loop: String,
    val frames: List<Pose>,
    /** What's in the hands: db, bb, ez, kb, mb, plate, wheel, stone, cable, band, rope, strap, machine or none. */
    val eq: String = if (db == "none") "none" else "db",
    /** Where a cable or band runs to (and the second hand's, for crossovers). */
    val anchor: Pair<Float, Float>? = null,
    val anchor2: Pair<Float, Float>? = null,
    /** Both hands on one object (a plate, a ball): the second hand follows the first. */
    val pair: Boolean = false,
    /** Body parts lit as the working muscles: chest, front_delt, triceps, biceps, forearms, abs, lats, lower_back, traps, quads, hamstrings, glutes, calves. */
    val lit: Set<String> = emptySet(),
    /**
     * For a ping-pong: share of the rep spent going from the first pose to the last, and whether that way is the lift
     * (null when neither way is: a stretch or a hold). The lift is quick and the lowering slow, as in real training.
     */
    val out: Float = 0.5f,
    val outIsLift: Boolean? = null,
)

/** The library's muscle names, as the body parts the figure lights up. */
fun litFor(muscles: List<String>): Set<String> = muscles.mapNotNull {
    when (it) {
        "chest" -> "chest"; "shoulders" -> "front_delt"; "triceps" -> "triceps"; "biceps" -> "biceps"; "forearms" -> "forearms"
        "abdominals" -> "abs"; "lats", "middle back" -> "lats"; "lower back" -> "lower_back"; "traps", "neck" -> "traps"
        "quadriceps", "adductors", "abductors" -> "quads"; "hamstrings" -> "hamstrings"; "glutes" -> "glutes"; "calves" -> "calves"
        else -> null
    }
}.toSet()

object Anims {
    @Volatile private var cache: Map<String, Anim>? = null

    suspend fun load(context: Context): Map<String, Anim> = cache ?: withContext(Dispatchers.IO) {
        cache ?: parse(context.assets.open("anims.json").bufferedReader().use { it.readText() }).also { cache = it }
    }

    fun cached(): Map<String, Anim>? = cache

    /** Motions, then equipment variants: a variant names its "base" motion and changes only what's in the hands. */
    fun parse(text: String): Map<String, Anim> {
        val objs = Json.parseToJsonElement(text).jsonArray.map { it.jsonObject }
        val base = objs.filter { it["base"] == null }.associate { o -> o["key"]!!.jsonPrimitive.content to withTempo(parseOne(o)) }
        val out = LinkedHashMap(base)
        for (o in objs) {
            val b = o["base"]?.jsonPrimitive?.content ?: continue
            val m = base[b] ?: continue
            out[o["key"]!!.jsonPrimitive.content] = withTempo(m.copy(
                key = o["key"]!!.jsonPrimitive.content,
                eq = o["eq"]?.jsonPrimitive?.content ?: m.eq,
                anchor = pt(o, "anchor"),
                anchor2 = pt(o, "anchor2"),
                pair = o["pair"]?.jsonPrimitive?.boolean ?: false,
                lit = lit(o) ?: m.lit,
            ))
        }
        return out
    }

    private fun num(o: JsonObject, k: String): Float? = o[k]?.jsonPrimitive?.double?.toFloat()
    private fun pt(o: JsonObject, k: String): Pair<Float, Float>? = (o[k] as? JsonArray)?.let { it[0].jsonPrimitive.double.toFloat() to it[1].jsonPrimitive.double.toFloat() }
    private fun lit(o: JsonObject): Set<String>? = (o["lit"] as? JsonArray)?.map { it.jsonPrimitive.content }?.toSet()

    private fun parseOne(o: JsonObject): Anim {
        val front = o["view"]?.jsonPrimitive?.content == "front"
        val frames = o["frames"]!!.jsonArray.map { f -> pose(f.jsonObject, front) }
        val props = (o["props"] as? JsonArray).orEmpty().map { p ->
            val po = p.jsonObject
            val xs = po["p"]!!.jsonArray.map { it.jsonPrimitive.double.toFloat() }
            Prop(po["t"]!!.jsonPrimitive.content, xs[0], xs[1], xs[2], xs[3])
        }
        val db = o["db"]?.jsonPrimitive?.content ?: "end"
        return Anim(
            key = o["key"]!!.jsonPrimitive.content,
            name = o["name"]?.jsonPrimitive?.content ?: "",
            front = front,
            props = props,
            db = db,
            goblet = o["goblet"]?.jsonPrimitive?.boolean ?: false,
            period = num(o, "period") ?: 2f,
            loop = o["loop"]?.jsonPrimitive?.content ?: "pingpong",
            frames = frames,
            eq = o["eq"]?.jsonPrimitive?.content ?: if (db == "none") "none" else "db",
            anchor = pt(o, "anchor"),
            anchor2 = pt(o, "anchor2"),
            pair = o["pair"]?.jsonPrimitive?.boolean ?: false,
            lit = lit(o).orEmpty(),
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

/** Ease in and out with zero speed and acceleration at both ends. */
private fun smoother(t: Float) = t * t * t * (t * (t * 6 - 15) + 10)

private const val HOLD = 0.12f

/** Share of a rep for the lift; the lowering takes the rest, so it's about twice as slow. */
private const val LIFT_SHARE = 0.36f

/**
 * Works out which way the move lifts: the hands, shoulders, hips and feet rising (in a curl, a squat, a pull-up),
 * or for a cable or band the hands moving away from where it's anchored. A move that barely rises or falls either
 * way, such as a stretch or a hold, keeps an even pace.
 */
fun withTempo(a: Anim): Anim {
    if (a.loop != "pingpong" || a.frames.size < 2 || a.key.startsWith("stretch")) return a
    val first = skeleton(a, a.frames.first())
    val last = skeleton(a, a.frames.last())
    val anchor = a.anchor
    val rise: Float = if (anchor != null && a.eq in setOf("cable", "band", "rope", "strap")) {
        // Away from the anchor is the work.
        fun reach(k: Skeleton) = hypot(k.x(Skeleton.W1) - anchor.first, k.y(Skeleton.W1) - anchor.second)
        reach(last) - reach(first)
    } else {
        val joints = listOf(Skeleton.W1, Skeleton.W2, Skeleton.SH, Skeleton.HIP, Skeleton.A1, Skeleton.A2)
        val weights = if (a.eq == "none") listOf(1f, 1f, 1.5f, 1.5f, 1f, 1f) else listOf(2.5f, 2.5f, 1f, 1f, 0.5f, 0.5f)
        // Screen y grows downward, so rising is first minus last.
        joints.indices.sumOf { i -> ((first.y(joints[i]) - last.y(joints[i])) * weights[i]).toDouble() }.toFloat() / weights.sum()
    }
    if (abs(rise) < 2.5f) return a
    val lift = rise > 0
    return a.copy(out = if (lift) LIFT_SHARE else 1 - LIFT_SHARE, outIsLift = lift)
}

/** Where [u] falls in a ping-pong: going out (true) or coming back, and how far through that half (0..1). */
private fun halfOf(a: Anim, w: Float): Pair<Boolean, Float> =
    if (w < a.out) true to w / a.out else false to (1 - (w - a.out) / (1 - a.out))

/**
 * The pose at [u] (0..1) of one repetition. Ping-pong pauses briefly at each end, then eases across: quickly on the
 * lift, slowly on the way back down. Cycles run at an even speed.
 */
fun poseAt(a: Anim, u: Float): Pose {
    val fr = a.frames
    if (fr.size == 1) return fr[0]
    val w = u - floor(u)
    if (a.loop == "cycle") {
        val pos = w * fr.size
        val i = floor(pos).toInt().coerceIn(0, fr.size - 1)
        return fr[i].mix(fr[(i + 1) % fr.size], pos - i)
    }
    val half = halfOf(a, w).second
    val h = ((half - HOLD) / (1 - 2 * HOLD)).coerceIn(0f, 1f)
    val pos = smoother(h) * (fr.size - 1)
    val i = floor(pos).toInt().coerceIn(0, fr.size - 2)
    return fr[i].mix(fr[i + 1], pos - i)
}

/**
 * How hard the working muscles are working at [u], 0..1, for how brightly they glow: most on the lift, still a lot
 * at the bottom and on the way down, least resting at the top. Steady for cycles and stretches.
 */
fun effortAt(a: Anim, u: Float): Float {
    val lift = a.outIsLift ?: return 0.7f
    if (a.loop != "pingpong") return 0.7f
    val w = u - floor(u)
    val (going, t) = halfOf(a, w)
    // t runs 0 at the first pose to 1 at the last, both ways.
    val lifting = going == lift
    // t is 0 at the first pose and 1 at the last; the lift ends at the top.
    val towardTop = if (lift) t else 1 - t
    val low = 1 - towardTop
    return if (lifting) 0.3f + 0.7f * low else 0.3f + 0.55f * low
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

/** Where every joint is for one pose: shoulders, hips, knees, ankles, toes, elbows and wrists, near (1) and far (2) side. */
class Skeleton(val v: FloatArray, val front: Boolean, val torso: Float) {
    companion object {
        val NAMES = listOf("hip", "sh", "head", "sh1", "sh2", "hp1", "hp2", "k1", "a1", "t1", "k2", "a2", "t2", "e1", "w1", "e2", "w2")
        const val HIP = 0; const val SH = 1; const val HEAD = 2; const val SH1 = 3; const val SH2 = 4; const val HP1 = 5; const val HP2 = 6
        const val K1 = 7; const val A1 = 8; const val T1 = 9; const val K2 = 10; const val A2 = 11; const val T2 = 12
        const val E1 = 13; const val W1 = 14; const val E2 = 15; const val W2 = 16
    }
    fun x(j: Int) = v[j * 2]
    fun y(j: Int) = v[j * 2 + 1]
}

fun skeleton(a: Anim, p: Pose): Skeleton {
    val v = FloatArray(Skeleton.NAMES.size * 2)
    fun set(j: Int, x: Float, y: Float) { v[j * 2] = x; v[j * 2 + 1] = y }
    val hx = p[Pose.HIP_X]
    val hy = p[Pose.HIP_Y]
    val t = p[Pose.TORSO]
    val (tx, ty) = dir(t)
    val sx = hx + Bones.TORSO * tx
    val sy = hy + Bones.TORSO * ty
    val (nx, ny) = dir(t + p[Pose.HEAD])
    set(Skeleton.HIP, hx, hy)
    set(Skeleton.SH, sx, sy)
    set(Skeleton.HEAD, sx + (Bones.NECK + Bones.HEAD) * nx, sy + (Bones.NECK + Bones.HEAD) * ny)
    var sh1x = sx; var sh1y = sy; var sh2x = sx; var sh2y = sy
    var hp1x = hx; var hp1y = hy; var hp2x = hx; var hp2y = hy
    if (a.front) {
        val (px, py) = dir(t + 90)
        val shrug = p[Pose.SHRUG]
        sh1x = sx + 7 * px; sh1y = sy + 7 * py - shrug
        sh2x = sx - 7 * px; sh2y = sy - 7 * py - shrug
        hp1x = hx + 4 * px; hp1y = hy + 4 * py
        hp2x = hx - 4 * px; hp2y = hy - 4 * py
        if (sh1x > sh2x) {
            sh1x = sh2x.also { sh2x = sh1x }; sh1y = sh2y.also { sh2y = sh1y }
            hp1x = hp2x.also { hp2x = hp1x }; hp1y = hp2y.also { hp2y = hp1y }
        }
    }
    set(Skeleton.SH1, sh1x, sh1y); set(Skeleton.SH2, sh2x, sh2y); set(Skeleton.HP1, hp1x, hp1y); set(Skeleton.HP2, hp2x, hp2y)
    val l2 = ik(hp2x, hp2y, p[Pose.FOOT2_X], p[Pose.FOOT2_Y], Bones.THIGH, Bones.SHIN, p[Pose.KNEE2])
    val l1 = ik(hp1x, hp1y, p[Pose.FOOT_X], p[Pose.FOOT_Y], Bones.THIGH, Bones.SHIN, p[Pose.KNEE])
    val handX = p[Pose.HAND_X]; val handY = p[Pose.HAND_Y]
    val hand2X = if (a.pair) handX else p[Pose.HAND2_X]
    val hand2Y = if (a.pair) handY else p[Pose.HAND2_Y]
    val e2 = ik(sh2x, sh2y, hand2X, hand2Y, Bones.UPPER, Bones.FORE, if (a.pair) p[Pose.ELBOW] else p[Pose.ELBOW2])
    val e1 = ik(sh1x, sh1y, handX, handY, Bones.UPPER, Bones.FORE, p[Pose.ELBOW])
    set(Skeleton.K1, l1[0], l1[1]); set(Skeleton.A1, l1[2], l1[3])
    set(Skeleton.K2, l2[0], l2[1]); set(Skeleton.A2, l2[2], l2[3])
    set(Skeleton.E1, e1[0], e1[1]); set(Skeleton.W1, e1[2], e1[3])
    set(Skeleton.E2, e2[0], e2[1]); set(Skeleton.W2, e2[2], e2[3])
    if (a.front) {
        set(Skeleton.T1, l1[2] - 4, l1[3] + 1)
        set(Skeleton.T2, l2[2] + 4, l2[3] + 1)
    } else {
        val (fx, fy) = dir(p[Pose.TOE])
        set(Skeleton.T1, l1[2] + Bones.FOOT * fx, l1[3] + Bones.FOOT * fy)
        val (gx, gy) = dir(p[Pose.TOE2])
        set(Skeleton.T2, l2[2] + Bones.FOOT * gx, l2[3] + Bones.FOOT * gy)
    }
    return Skeleton(v, a.front, t)
}
