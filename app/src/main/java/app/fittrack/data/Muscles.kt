package app.fittrack.data

/**
 * The parts the muscle map shades, in the order they're listed: the front of the body, then the back.
 * The keys are the same as the animations' lit parts.
 */
val MUSCLE_PARTS: Map<String, String> = linkedMapOf(
    "chest" to "Chest", "front_delt" to "Shoulders", "biceps" to "Biceps", "forearms" to "Forearms", "abs" to "Abs", "quads" to "Quads",
    "traps" to "Traps", "lats" to "Back", "triceps" to "Triceps", "lower_back" to "Lower back", "glutes" to "Glutes", "hamstrings" to "Hamstrings", "calves" to "Calves",
)

/** A library muscle name ("quadriceps", "middle back") as a part of the map. */
fun musclePart(m: String): String? = when (m) {
    "chest" -> "chest"; "shoulders" -> "front_delt"; "triceps" -> "triceps"; "biceps" -> "biceps"; "forearms" -> "forearms"
    "abdominals" -> "abs"; "lats", "middle back" -> "lats"; "lower back" -> "lower_back"; "traps", "neck" -> "traps"
    "quadriceps", "adductors", "abductors" -> "quads"; "hamstrings" -> "hamstrings"; "glutes" -> "glutes"; "calves" -> "calves"
    else -> null
}

/** The library exercise a logged lift was: through its plan exercise's link, else by the same name. */
private fun exerciseOf(w: WorkoutState, liftId: String, name: String, byId: Map<String, ExEntry>, byName: Map<String, ExEntry>): ExEntry? {
    val lift = plansOf(w).firstNotNullOfOrNull { p -> p.lifts.firstOrNull { it.id == liftId } }
        ?: KNOWN_LIFTS[liftId]
        ?: w.custom.values.flatten().firstOrNull { it.id == liftId }
    return lift?.ex?.let { byId[it] } ?: byName[name.lowercase()] ?: lift?.name?.lowercase()?.let { byName[it] }
}

/**
 * How many sets each part got from workouts finished on days [from]..[to]: every set counts in full for the
 * exercise's main muscles and as half for the ones that help. A part counts once per exercise however many of its
 * muscles the exercise names.
 */
fun muscleSets(w: WorkoutState, exercises: List<ExEntry>, from: String, to: String): Map<String, Double> {
    val byId = exercises.associateBy { it.id }
    val byName = exercises.associateBy { it.n.lowercase() }
    val out = HashMap<String, Double>()
    for (s in w.sessions) {
        if (s.day < from || s.day > to) continue
        for (l in s.lifts) {
            val n = l.sets.count { it.type != SetType.Warmup }.toDouble()
            if (n == 0.0) continue
            val e = exerciseOf(w, l.id, l.name, byId, byName) ?: continue
            val main = e.pm.mapNotNull(::musclePart).toSet()
            val help = e.sm.mapNotNull(::musclePart).toSet() - main
            main.forEach { out[it] = (out[it] ?: 0.0) + n }
            help.forEach { out[it] = (out[it] ?: 0.0) + n / 2 }
        }
    }
    return out
}

/** 0 for none, then 1, 2 and 3 for under 6, under 12 and 12 or more sets: how dark the map shades a part. */
fun muscleLevel(sets: Double): Int = when {
    sets < 0.5 -> 0
    sets < 6 -> 1
    sets < 12 -> 2
    else -> 3
}
