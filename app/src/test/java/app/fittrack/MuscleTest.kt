package app.fittrack

import app.fittrack.data.BASE
import app.fittrack.data.ExerciseDb
import app.fittrack.data.Lift
import app.fittrack.data.LiftLog
import app.fittrack.data.MUSCLE_PARTS
import app.fittrack.data.Session
import app.fittrack.data.SetLog
import app.fittrack.data.WorkoutState
import app.fittrack.data.musclePart
import app.fittrack.data.muscleLevel
import app.fittrack.data.muscleSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MuscleTest {
    private val exercises = ExerciseDb.parse(File("src/main/assets/exercises.json").readText())
    private fun sets(n: Int) = List(n) { SetLog(10, 12.0) }
    private fun session(day: String, vararg lifts: LiftLog) = Session(day, "A", 40, lifts.sumOf { it.sets.size }, 0, 0L, lifts.toList())

    @Test
    fun setsCountFullyForMainMusclesAndHalfForHelpers() {
        val bench = BASE.getValue("A").first { it.ex == "Dumbbell_Bench_Press" }
        val e = exercises.first { it.id == "Dumbbell_Bench_Press" }
        val w = WorkoutState(sessions = listOf(session("2026-12-14", LiftLog(bench.id, bench.name, sets(4)))))
        val m = muscleSets(w, exercises, "2026-12-14", "2026-12-20")
        e.pm.mapNotNull(::musclePart).forEach { assertEquals(it, 4.0, m.getValue(it), 0.0) }
        (e.sm.mapNotNull(::musclePart).toSet() - e.pm.mapNotNull(::musclePart).toSet()).forEach { assertEquals(it, 2.0, m.getValue(it), 0.0) }
        assertEquals(4.0, m.getValue("chest"), 0.0)
        // Outside the week, nothing counts.
        assertTrue(muscleSets(w, exercises, "2026-12-07", "2026-12-13").isEmpty())
    }

    @Test
    fun liftsAreFoundByLinkOrByName() {
        // A custom exercise added from the library keeps its link; one typed by hand is matched by its name.
        val linked = Lift("c1", "My curls", 3, "10", 6.0, custom = true, ex = "Dumbbell_Bicep_Curl")
        val w = WorkoutState(
            custom = mapOf("A" to listOf(linked)),
            sessions = listOf(session("2026-12-15", LiftLog("c1", "My curls", sets(3)), LiftLog("c2", "Hammer Curls", sets(2)), LiftLog("c3", "Something odd", sets(5)))),
        )
        val m = muscleSets(w, exercises, "2026-12-14", "2026-12-20")
        assertEquals(5.0, m.getValue("biceps"), 0.0)
        assertTrue(m.keys.all { it in MUSCLE_PARTS })
    }

    @Test
    fun levelsAndParts() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3), listOf(0.0, 1.0, 5.5, 6.0, 11.5, 12.0, 30.0).map(::muscleLevel))
        assertEquals("quads", musclePart("quadriceps"))
        assertEquals("lats", musclePart("middle back"))
        assertNull(musclePart("forehead"))
        // Every part the map shades is one the library's muscles map to.
        val all = exercises.flatMap { it.pm + it.sm }.mapNotNull(::musclePart).toSet()
        assertEquals(MUSCLE_PARTS.keys, all)
    }
}
