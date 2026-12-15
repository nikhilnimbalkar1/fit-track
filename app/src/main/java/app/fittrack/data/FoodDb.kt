package app.fittrack.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.math.floor
import kotlin.math.roundToInt

/** A food in the app's own offline list: one typical serving with its calories and macros. */
@Serializable
data class FoodRef(
    val n: String,
    val cat: String = "",
    /** Serving, as shown: "1 medium (40 g)". */
    val s: String,
    /** How many [unit]s one serving is. */
    val u: Double = 1.0,
    val unit: String = "serving",
    /** Grams (or ml) in one serving. */
    val g: Double = 100.0,
    val k: Int,
    val p: Double = 0.0,
    val cb: Double = 0.0,
    val f: Double = 0.0,
    val a: List<String> = emptyList(),
)

private val lenient = Json { ignoreUnknownKeys = true }

object FoodDb {
    @Volatile private var cache: FoodSearch? = null

    fun parse(text: String): List<FoodRef> = lenient.decodeFromString(ListSerializer(FoodRef.serializer()), text)

    suspend fun load(context: Context): FoodSearch = cache ?: withContext(Dispatchers.IO) {
        cache ?: FoodSearch(parse(context.assets.open("foods.json").bufferedReader().use { it.readText() })).also { cache = it }
    }
}

private fun singular(w: String): String = when {
    w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
    w.length > 4 && (w.endsWith("ches") || w.endsWith("shes") || w.endsWith("sses") || w.endsWith("xes") || w.endsWith("oes")) -> w.dropLast(2)
    w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
    else -> w
}

fun normWords(s: String): List<String> = s.lowercase().replace(Regex("[^a-z0-9 ]"), " ").split(' ').filter { it.isNotBlank() }.map(::singular)

data class Parsed(val food: FoodRef, val mult: Double, val text: String) {
    fun item(): FoodItem = FoodItem(food.n, portion(food, mult), (food.k * mult).roundToInt(), (food.p * mult).roundToInt(), (food.cb * mult).roundToInt(), (food.f * mult).roundToInt())
}

data class ParseResult(val items: List<Parsed>, val unknown: List<String>)

private fun plural(unit: String, n: Double): String = if (n <= 1.0 + 1e-9) unit else when {
    unit.endsWith("ch") || unit.endsWith("ss") -> unit + "es"
    unit == "serving" -> "servings"
    else -> unit + "s"
}

private fun num(x: Double): String = when {
    x == floor(x) -> x.toInt().toString()
    kotlin.math.abs(x - 0.5) < 1e-9 -> "½"
    else -> dec2((x * 100).roundToInt() / 100.0)
}

/** "2 pieces · 80 g", "1 bowl · 150 g", "200 g". */
fun portion(f: FoodRef, m: Double): String {
    val liquid = f.unit == "ml" || f.s.contains(" ml")
    val amount = "${(f.g * m).roundToInt()} ${if (liquid) "ml" else "g"}"
    if (f.unit == "g" || f.unit == "ml") return amount
    val count = f.u * m
    return "${num(count)} ${plural(f.unit, count)} · $amount"
}

/** Words that don't change which food it is: "homemade dal" is still dal. */
private val FILLER = setOf("homemade", "home", "made", "fresh", "hot", "cold", "plain", "some", "desi", "simple", "cooked", "style", "indian", "my", "the", "of", "little", "bit", "freshly")

/** Search and plain-words parsing over the food list. */
class FoodSearch(val foods: List<FoodRef>) {
    private val names: List<Pair<FoodRef, List<List<String>>>> = foods.map { f -> f to (listOf(f.n) + f.a).map { normWords(it) }.filter { it.isNotEmpty() } }

    private fun score(q: List<String>, nm: List<String>): Int {
        if (q.isEmpty() || nm.isEmpty()) return 0
        if (q == nm) return 100
        if (nm.size > q.size && nm.subList(0, q.size) == q) return 85 - (nm.size - q.size)
        if (q.all { w -> nm.any { it.startsWith(w) } }) return 70 - (nm.size - q.size).coerceAtLeast(0)
        if (nm.all { w -> w in q } && q.all { it in nm || it in FILLER }) return 60 + nm.size * 2 - (q.size - nm.size)
        val qs = q.joinToString(" ")
        if (qs.length >= 3 && nm.joinToString(" ").contains(qs)) return 40
        return 0
    }

    private fun scored(query: String): List<Pair<FoodRef, Int>> {
        val q = normWords(query)
        return names.map { (f, ns) -> f to ns.maxOf { score(q, it) } }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<FoodRef, Int>> { it.second }.thenBy { it.first.n.length })
    }

    fun search(query: String, limit: Int = 8): List<FoodRef> = scored(query).take(limit).map { it.first }

    fun best(query: String): FoodRef? = scored(query).firstOrNull()?.takeIf { it.second >= 58 }?.first

    fun byName(name: String): FoodRef? = foods.firstOrNull { it.n.equals(name, ignoreCase = true) }

    /** Reads "2 rotis, dal and a bowl of curd" into food-list items; parts it can't place go to [ParseResult.unknown]. */
    fun parse(text: String): ParseResult {
        val parts = text.lowercase()
            .replace(Regex("\\s+(and|with|plus|&)\\s+"), ",")
            .split(Regex("[,;+\\n]"))
            .map { it.trim().trimEnd('.') }
            .filter { it.isNotEmpty() }
        val items = mutableListOf<Parsed>()
        val unknown = mutableListOf<String>()
        for (part in parts) {
            val p = parsePart(part)
            if (p == null) unknown += part else items += p
        }
        return ParseResult(items, unknown)
    }

    private val words = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0,
        "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "half" to 0.5, "quarter" to 0.25, "dozen" to 12.0,
        "couple" to 2.0, "few" to 3.0, "½" to 0.5, "¼" to 0.25, "¾" to 0.75,
    )
    private val gramUnits = setOf("g", "gm", "gms", "gram", "grams", "ml")
    private val sizes = mapOf("small" to 0.7, "medium" to 1.0, "large" to 1.3, "big" to 1.3)
    private val unitRe = Regex(
        "^(bowls?|katoris?|cups?|plates?|glass(?:es)?|pieces?|pcs|slices?|tbsps?|tablespoons?|tsps?|teaspoons?|spoons?|scoops?|g|gm|gms|grams?|ml|small|medium|large|big|cans?|bottles?|pegs?|packs?|packets?|handful|serving|servings)\\b\\s*(of\\s+)?",
    )
    private val countable = setOf("piece", "pieces", "pc", "pcs")
    /** Teaspoons in each spoon unit. */
    private val spoons = mapOf("tsp" to 1.0, "teaspoon" to 1.0, "tbsp" to 3.0, "tablespoon" to 3.0)

    private fun parsePart(part: String): Parsed? {
        var rest = part
        var qty: Double? = null
        var unit: String? = null
        Regex("^(\\d+(?:\\.\\d+)?)\\s*(g|gm|gms|grams?|ml)\\b\\s*(of\\s+)?").find(rest)?.let {
            qty = it.groupValues[1].toDouble(); unit = "g"; rest = rest.substring(it.range.last + 1)
        }
        if (qty == null) {
            Regex("^(\\d+)\\s*/\\s*(\\d+)\\s*").find(rest)?.let {
                val d = it.groupValues[2].toDouble()
                if (d > 0) { qty = it.groupValues[1].toDouble() / d; rest = rest.substring(it.range.last + 1) }
            }
        }
        if (qty == null) {
            Regex("^(\\d+(?:\\.\\d+)?)\\s*(x\\s+)?").find(rest)?.let { qty = it.groupValues[1].toDouble(); rest = rest.substring(it.range.last + 1) }
        }
        if (qty == null) {
            Regex("^([a-z½¼¾]+)\\s+(of\\s+)?").find(rest)?.let { m -> words[m.groupValues[1]]?.let { qty = it; rest = rest.substring(m.range.last + 1) } }
        }
        var size = 1.0
        repeat(2) {
            unitRe.find(rest)?.let { m ->
                val u = m.groupValues[1]
                if (u in sizes) size = sizes.getValue(u) else if (unit == null) unit = if (u in gramUnits) "g" else singular(u)
                rest = rest.substring(m.range.last + 1)
            }
        }
        val name = rest.trim()
        if (name.isEmpty()) return null
        val food = best(name) ?: return null
        val q = qty
        val gramsLike = food.unit == "g" || food.unit == "ml"
        val m = when {
            unit == "g" -> (q ?: food.g) / food.g
            q == null -> 1.0
            gramsLike -> if (q <= 5) q else q / food.g
            unit in spoons && food.unit in spoons -> q * spoons.getValue(unit!!) / (spoons.getValue(food.unit) * food.u)
            unit == null || unit == food.unit || unit in countable || singular(food.unit) == unit -> q / food.u
            else -> q
        } * size
        return Parsed(food, ((m * 100).roundToInt() / 100.0).coerceIn(0.05, 30.0), part)
    }
}
