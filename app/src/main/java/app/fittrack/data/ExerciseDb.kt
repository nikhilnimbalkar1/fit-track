package app.fittrack.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** An exercise from the open exercise list (free-exercise-db, public domain), with the key of its animation if it has one. */
@Serializable
data class ExEntry(
    val id: String,
    val n: String,
    val eq: String = "other",
    val cat: String = "",
    val lvl: String = "",
    val pm: List<String> = emptyList(),
    val sm: List<String> = emptyList(),
    val ins: List<String> = emptyList(),
    val f: String? = null,
    val a: String? = null,
)

val GEAR: Map<String, Set<String>> = linkedMapOf(
    "Your gear" to setOf("dumbbell", "body only", "kettlebells"),
    "All" to emptySet(),
    "Dumbbell" to setOf("dumbbell"),
    "Bodyweight" to setOf("body only"),
    "Barbell" to setOf("barbell", "e-z curl bar"),
    "Cable & machine" to setOf("cable", "machine"),
    "Other" to setOf("bands", "medicine ball", "exercise ball", "foam roll", "other", "kettlebells"),
)

val MUSCLES: Map<String, Set<String>> = linkedMapOf(
    "Chest" to setOf("chest"),
    "Back" to setOf("lats", "middle back", "lower back", "traps"),
    "Shoulders" to setOf("shoulders", "neck"),
    "Arms" to setOf("biceps", "triceps", "forearms"),
    "Legs" to setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors"),
    "Core" to setOf("abdominals"),
)

fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

fun gearName(eq: String) = when (eq) {
    "body only" -> "Bodyweight"
    "kettlebells" -> "Kettlebell (or a dumbbell)"
    "e-z curl bar" -> "EZ bar"
    else -> cap(eq)
}

object ExerciseDb {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cache: List<ExEntry>? = null

    fun parse(text: String): List<ExEntry> = json.decodeFromString(ListSerializer(ExEntry.serializer()), text)

    suspend fun load(context: Context): List<ExEntry> = cache ?: withContext(Dispatchers.IO) {
        cache ?: parse(context.assets.open("exercises.json").bufferedReader().use { it.readText() }).also { cache = it }
    }

    fun cached(): List<ExEntry>? = cache
}

/** Filters by gear and muscle, then ranks by how well the name matches; animated ones first when there's no query. */
fun findExercises(all: List<ExEntry>, query: String, gear: String, muscle: String?, animatedOnly: Boolean): List<ExEntry> {
    val g = GEAR[gear].orEmpty()
    val m = muscle?.let { MUSCLES[it] }.orEmpty()
    val q = normWords(query)
    return all.asSequence()
        .filter { g.isEmpty() || it.eq in g }
        .filter { m.isEmpty() || it.pm.any { p -> p in m } }
        .filter { !animatedOnly || it.a != null }
        .mapNotNull { e ->
            if (q.isEmpty()) e to 0 else {
                val nw = normWords(e.n)
                val s = when {
                    nw == q -> 100
                    q.all { w -> nw.any { it.startsWith(w) } } -> 70 - (nw.size - q.size).coerceAtLeast(0)
                    q.all { w -> (e.pm + e.sm + e.eq).any { it.contains(w) } } -> 30
                    else -> 0
                }
                if (s > 0) e to s else null
            }
        }
        .sortedWith(compareByDescending<Pair<ExEntry, Int>> { it.second }.thenBy { if (it.first.a != null) 0 else 1 }.thenBy { it.first.n })
        .map { it.first }
        .toList()
}
