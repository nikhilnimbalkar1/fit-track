package app.fittrack

import app.fittrack.anim.Anims
import app.fittrack.anim.Op
import app.fittrack.anim.geometry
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
            assertEquals("${l.name} links the right animation", l.anim, exercises.first { it.id == l.ex }.a)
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
        assertEquals(43, anims.size)
        assertEquals(887, exercises.size)
        assertEquals(ids.size, exercises.size)
    }

    @Test
    fun geometryMatchesThePreviewRenderer() {
        val ref = Json.parseToJsonElement(File("src/test/resources/anim_geometry.json").readText()).jsonArray
        assertEquals(anims.values.sumOf { it.frames.size }, ref.size)
        for (r in ref) {
            val o = r.jsonObject
            val a = anims.getValue(o["key"]!!.jsonPrimitive.content)
            val f = o["frame"]!!.jsonPrimitive.int
            val ops = geometry(a, a.frames[f])
            val want = o["ops"]!!.jsonArray
            assertEquals("${a.key} #$f", want.size, ops.size)
            want.zip(ops).forEachIndexed { i, (w, got) ->
                val x = w.jsonArray
                val n = { k: Int -> x[k].jsonPrimitive.double.toFloat() }
                val where = "${a.key} #$f op $i"
                when (x[0].jsonPrimitive.content) {
                    "line" -> {
                        got as Op.Line
                        listOf(got.x1 to n(1), got.y1 to n(2), got.x2 to n(3), got.y2 to n(4), got.width to n(5)).forEach { (g, e) -> assertEquals(where, e, g, 0.01f) }
                        assertEquals(where, x[6].jsonPrimitive.boolean, got.back)
                    }
                    "head" -> {
                        got as Op.Head
                        assertEquals(where, n(1), got.x, 0.01f); assertEquals(where, n(2), got.y, 0.01f)
                    }
                    else -> {
                        got as Op.Bell
                        assertEquals(where, n(1), got.x, 0.01f); assertEquals(where, n(2), got.y, 0.01f); assertEquals(where, n(3), got.angle, 0.01f)
                        assertEquals(where, x[4].jsonPrimitive.boolean, got.bar)
                        assertEquals(where, x[5].jsonPrimitive.boolean, got.back)
                    }
                }
            }
        }
    }

    @Test
    fun limbsKeepTheirLengthThroughEveryMove() {
        for (a in anims.values) {
            var u = 0f
            while (u < 1f) {
                for (op in geometry(a, poseAt(a, u))) {
                    if (op !is Op.Line) continue
                    listOf(op.x1, op.y1, op.x2, op.y2).forEach { assertFalse("${a.key} at $u", it.isNaN()) }
                    assertTrue("${a.key} at $u x", op.x1 in -15f..115f && op.x2 in -15f..115f)
                    assertTrue("${a.key} at $u y", op.y1 in -15f..100f && op.y2 in -15f..100f)
                    val len = hypot(op.x2 - op.x1, op.y2 - op.y1)
                    when (op.width) {
                        4.6f -> assertTrue("${a.key} at $u upper bone $len", abs(len - 14f) < 0.02f || abs(len - 19f) < 0.02f)
                        4.2f -> assertTrue("${a.key} at $u lower bone $len", abs(len - 13f) < 0.02f || abs(len - 19f) < 0.02f)
                    }
                }
                u += 0.05f
            }
        }
    }

    @Test
    fun loopsStartAndTurnOnTheirKeyPoses() {
        for (a in anims.values) {
            assertTrue(a.key, a.frames[0].v.contentEquals(poseAt(a, 0f).v))
            if (a.loop == "pingpong") {
                val mid = poseAt(a, 0.5f).v
                a.frames.last().v.forEachIndexed { i, x -> assertEquals(a.key, x, mid[i], 1e-3f) }
            }
            assertTrue(a.key, a.period in 0.5f..5f)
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
