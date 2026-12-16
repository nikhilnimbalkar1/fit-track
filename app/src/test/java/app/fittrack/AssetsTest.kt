package app.fittrack

import app.fittrack.anim.skeleton
import app.fittrack.anim.Skeleton
import app.fittrack.anim.Anims
import app.fittrack.anim.poseAt
import app.fittrack.data.BASE
import app.fittrack.data.ExerciseDb
import app.fittrack.data.FINISHERS
import app.fittrack.data.WARM
import app.fittrack.data.findExercises
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

class AssetsTest {
    private val anims = Anims.parse(File("src/main/assets/anims.json").readText())
    private val exercises = ExerciseDb.parse(File("src/main/assets/exercises.json").readText())
    private val ids = exercises.map { it.id }.toSet()

    @Test
    fun everyPlanMoveHasAnAnimationAndAHowTo() {
        for (l in BASE.values.flatten() + app.fittrack.data.TEMPLATES.flatMap { it.lifts } + app.fittrack.data.WARM_MOVES.map { app.fittrack.data.Lift(it.id, it.name, 1, it.amount, 0.0, anim = it.anim, ex = it.ex) }.filter { it.ex != null }) {
            assertNotNull(l.name, anims[l.anim])
            assertTrue(l.name, l.ex in ids)
            // The same motion as the library exercise; a plan may pick its no-equipment variant ("lunge@none").
            assertEquals("${l.name} links the right animation", l.anim?.substringBefore("@"), exercises.first { it.id == l.ex }.a?.substringBefore("@"))
        }
        for (w in WARM) {
            assertNotNull(w.name, anims[w.anim])
            if (w.ex != null) assertTrue(w.name, w.ex in ids)
        }
        for (m in FINISHERS.values.flatMap { it.parts }) {
            assertNotNull(m.name, anims[m.anim])
            assertTrue(m.name, m.ex in ids)
        }
        for (e in exercises) if (e.a != null) assertNotNull(e.n, anims[e.a])
        assertEquals(178, anims.values.count { "@" !in it.key })
        assertEquals(887, exercises.size)
        assertEquals(ids.size, exercises.size)
    }

    @Test
    fun skeletonMatchesThePreviewRenderer() {
        val ref = Json.parseToJsonElement(File("src/test/resources/anim_geometry.json").readText()).jsonArray
        assertEquals(anims.values.sumOf { it.frames.size }, ref.size)
        for (r in ref) {
            val o = r.jsonObject
            val a = anims.getValue(o["key"]!!.jsonPrimitive.content)
            val f = o["frame"]!!.jsonPrimitive.int
            val k = skeleton(a, a.frames[f])
            val want = o["j"]!!.jsonArray.map { it.jsonPrimitive.double.toFloat() }
            assertEquals(want.size, k.v.size)
            want.forEachIndexed { i, w -> assertEquals("${a.key} #$f ${Skeleton.NAMES[i / 2]}", w, k.v[i], 0.01f) }
        }
    }

    @Test
    fun limbsKeepTheirLengthThroughEveryMove() {
        val bones = listOf(
            Triple(Skeleton.HP1, Skeleton.K1, 19f), Triple(Skeleton.K1, Skeleton.A1, 19f), Triple(Skeleton.HP2, Skeleton.K2, 19f), Triple(Skeleton.K2, Skeleton.A2, 19f),
            Triple(Skeleton.SH1, Skeleton.E1, 14f), Triple(Skeleton.E1, Skeleton.W1, 13f), Triple(Skeleton.SH2, Skeleton.E2, 14f), Triple(Skeleton.E2, Skeleton.W2, 13f),
        )
        for (a in anims.values) {
            var u = 0f
            while (u < 1f) {
                val k = skeleton(a, poseAt(a, u))
                k.v.forEach { assertFalse("${a.key} at $u", it.isNaN()) }
                for (j in Skeleton.NAMES.indices) {
                    assertTrue("${a.key} at $u x ${Skeleton.NAMES[j]}", k.x(j) in -20f..120f)
                    assertTrue("${a.key} at $u y ${Skeleton.NAMES[j]}", k.y(j) in -20f..100f)
                }
                for ((p, q, len) in bones) {
                    val d = hypot(k.x(q) - k.x(p), k.y(q) - k.y(p))
                    assertTrue("${a.key} at $u bone ${Skeleton.NAMES[p]}-${Skeleton.NAMES[q]} $d", abs(d - len) < 0.02f)
                }
                u += 0.05f
            }
        }
    }

    @Test
    fun everyExerciseHasAnAnimationWithItsEquipment() {
        assertTrue(exercises.all { it.a != null && anims[it.a] != null })
        val byName = exercises.associateBy { it.n }
        fun eq(n: String) = anims.getValue(byName.getValue(n).a!!).eq
        assertEquals("bb", eq("Barbell Squat"))
        assertEquals("kb", eq("One-Arm Kettlebell Swings"))
        assertEquals("cable", eq("Triceps Pushdown"))
        assertEquals("band", eq("Band Pull Apart"))
        assertEquals("none", eq("Pullups"))
        assertTrue(anims.getValue(byName.getValue("Front Plate Raise").a!!).pair)
        assertEquals("pull_up", byName.getValue("Chin-Up").a)
        assertEquals("lunge@bb", byName.getValue("Barbell Walking Lunge").a)
        assertTrue(anims.getValue(byName.getValue("Barbell Bench Press - Medium Grip").a!!).lit.contains("chest"))
        assertEquals(setOf("quads", "glutes"), app.fittrack.anim.litFor(listOf("quadriceps", "glutes")))
    }

    @Test
    fun loopsStartAndTurnOnTheirKeyPoses() {
        for (a in anims.values) {
            assertTrue(a.key, a.frames[0].v.contentEquals(poseAt(a, 0f).v))
            if (a.loop == "pingpong") {
                // The turn comes after the lift (quick) or the lowering (slow), whichever goes first.
                val mid = poseAt(a, a.out).v
                a.frames.last().v.forEachIndexed { i, x -> assertEquals(a.key, x, mid[i], 1e-3f) }
            }
            assertTrue(a.key, a.period in 0.5f..5f)
        }
    }

    @Test
    fun liftsAreQuickAndLoweringIsSlow() {
        fun lifts(key: String) = anims.getValue(key).outIsLift
        // Away from the first pose: lowering in a press or squat, lifting in a curl or pull-up.
        assertEquals(false, lifts("bench_press"))
        assertEquals(false, lifts("bodyweight_squat"))
        assertEquals(false, lifts("back_squat@bb"))
        assertEquals(true, lifts("biceps_curl"))
        assertEquals(true, lifts("lateral_raise"))
        assertEquals(true, lifts("calf_raise"))
        // Cables: pulling away from the pulley is the work, whichever way it points.
        assertEquals(true, lifts("lat_pulldown@cable"))
        assertEquals(true, lifts("triceps_pushdown@cable"))
        assertEquals(true, lifts("seated_row@cable"))
        // Holds and stretches keep an even pace.
        assertEquals(null, lifts("stretch_toe_touch"))
        for (a in anims.values) if (a.outIsLift != null) {
            val liftShare = if (a.outIsLift == true) a.out else 1 - a.out
            assertTrue(a.key, liftShare < 0.45f)
            // The muscles work harder lifting than lowering through the same point.
            val (up, down) = if (a.outIsLift == true) 0.25f * a.out to a.out + 0.75f * (1 - a.out) else a.out + 0.25f * (1 - a.out) to 0.75f * a.out
            assertTrue(a.key, app.fittrack.anim.effortAt(a, up) > app.fittrack.anim.effortAt(a, down))
        }
    }

    @Test
    fun librarySearch() {
        val yours = findExercises(exercises, "", "Your gear", null, false)
        assertTrue(yours.size > 300)
        assertTrue(yours.all { it.eq in setOf("dumbbell", "body only", "kettlebells") })
        assertTrue("animated first", yours.first().a != null)
        val bench = findExercises(exercises, "bench press", "Your gear", null, false)
        assertTrue(bench.take(3).any { it.id == "Dumbbell_Bench_Press" })
        val chest = findExercises(exercises, "", "All", "Chest", true)
        assertTrue(chest.isNotEmpty() && chest.all { it.a != null && "chest" in it.pm })
        assertTrue(findExercises(exercises, "zzzz", "All", null, false).isEmpty())
    }
}
