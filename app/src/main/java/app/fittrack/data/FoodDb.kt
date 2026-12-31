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

private val PORTION = Regex("^(½|\\d+(?:\\.\\d+)?) ([a-z]+)(?: · (\\d+) (g|ml))?$")
private val TIMES = Regex("^(½|\\d+(?:\\.\\d+)?)× (.+)$")

private fun half(s: String): Double = if (s == "½") 0.5 else s.toDouble()

/** An amount in words made [by] times as much: "2 pieces · 80 g" once and a half is "3 pieces · 120 g". */
fun timesAmount(q: String, by: Double): String {
    if (by == 1.0 || q.isBlank()) return q
    PORTION.find(q)?.destructured?.let { (n, unit, g, gu) ->
        val count = half(n) * by
        if (unit == "g" || unit == "ml") return "${count.roundToInt()} $unit"
        return "${num(count)} ${plural(singular(unit), count)}" + if (g.isEmpty()) "" else " · ${(g.toDouble() * by).roundToInt()} $gu"
    }
    val (n, rest) = TIMES.find(q)?.destructured?.let { (n, rest) -> half(n) to rest } ?: (1.0 to q)
    return if (n * by == 1.0) rest else "${num(n * by)}× $rest"
}

/** [by] times as much of a logged food. */
fun timesFood(x: Food, by: Double): Food = if (by == 1.0) x else x.copy(
    kcal = (x.kcal * by).roundToInt(), p = x.p?.let { (it * by).roundToInt() }, c = x.c?.let { (it * by).roundToInt() }, f = x.f?.let { (it * by).roundToInt() },
    items = x.items.map { i -> FoodItem(i.n, timesAmount(i.q, by), (i.kcal * by).roundToInt(), (i.p * by).roundToInt(), (i.c * by).roundToInt(), (i.f * by).roundToInt()) },
)

/** A logged food with its calories put right; the macros follow in proportion, and the amount stays as it was. */
fun withKcal(x: Food, kcal: Int): Food {
    if (kcal == x.kcal) return x
    if (x.kcal <= 0) return x.copy(kcal = kcal)
    val scaled = timesFood(x, kcal.toDouble() / x.kcal)
    return scaled.copy(kcal = kcal, items = scaled.items.mapIndexed { i, it -> it.copy(q = x.items[i].q) })
}

/** Words that don't change which food it is: "homemade dal" is still dal. */
private val FILLER = setOf("homemade", "home", "made", "fresh", "hot", "cold", "plain", "some", "desi", "simple", "cooked", "style", "indian", "my", "the", "of", "little", "bit", "freshly")

/** Words that join foods, and also stand inside some names: "mac and cheese", "roti with ghee". */
private val JOINERS = setOf("and", "with", "n")

private fun nameWords(s: String) = normWords(s).filter { it !in JOINERS }

/** Search and plain-words parsing over the food list. */
class FoodSearch(val foods: List<FoodRef>) {
    private val names: List<Pair<FoodRef, List<List<String>>>> = foods.map { f -> f to (listOf(f.n) + f.a).map { nameWords(it) }.filter { it.isNotEmpty() } }

    /** How well a name fits. While typing, the start of a word is enough; for a food read from a sentence only [whole] words count, so "water" isn't watermelon. */
    private fun score(q: List<String>, nm: List<String>, whole: Boolean): Int {
        if (q.isEmpty() || nm.isEmpty()) return 0
        if (q == nm) return 100
        if (q.joinToString("") == nm.joinToString("")) return 95
        // One word stands for a longer name only as its last word: "soda" for lime soda, but not "lemon" for lemon rice.
        if (whole && q.size == 1 && nm.size > 1 && nm.last() != q[0]) return 0
        if (nm.size > q.size && nm.subList(0, q.size) == q) return 85 - (nm.size - q.size)
        if (q.all { w -> nm.any { if (whole) it == w else it.startsWith(w) } }) return 70 - (nm.size - q.size).coerceAtLeast(0)
        if (nm.all { w -> w in q } && q.all { it in nm || it in FILLER }) return 60 + nm.size * 2 - (q.size - nm.size)
        val qs = q.joinToString(" ")
        if (!whole && qs.length >= 3 && nm.joinToString(" ").contains(qs)) return 40
        return 0
    }

    private fun scored(query: String, whole: Boolean): List<Pair<FoodRef, Int>> {
        val q = nameWords(query)
        return names.map { (f, ns) -> f to ns.maxOf { score(q, it, whole) } }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<FoodRef, Int>> { it.second }.thenBy { it.first.n.length })
    }

    fun search(query: String, limit: Int = 8): List<FoodRef> = scored(query, whole = false).take(limit).map { it.first }

    fun best(query: String): FoodRef? = scored(query, whole = true).firstOrNull()?.takeIf { it.second >= 58 }?.first

    fun byName(name: String): FoodRef? = foods.firstOrNull { it.n.equals(name, ignoreCase = true) }

    private fun exact(name: String): FoodRef? = nameWords(name).let { q -> names.firstOrNull { (_, ns) -> q in ns }?.first }

    /** Reads "2 rotis, dal and a bowl of curd" into food-list items; parts it can't place go to [ParseResult.unknown]. */
    fun parse(text: String): ParseResult {
        val items = mutableListOf<Parsed>()
        val unknown = mutableListOf<String>()
        val tidy = text.lowercase()
            .replace(Regex("(\\d),(?=\\d{3}\\b)"), "$1")
            .replace(Regex("\\b(\\d+|[a-z]+)\\s+and\\s+(?:a\\s+)?(half|quarter)\\b")) { m ->
                val n = m.groupValues[1].let { it.toDoubleOrNull() ?: counts[it] }
                if (n == null) m.value else "${n + parts.getValue(m.groupValues[2])}"
            }
        for (chunk in tidy.split(Regex("[,;+\\n]|\\bplus\\b"))) {
            val said = chunk.split(Regex("\\s+(?:and|with|n)\\s+|\\s*&\\s*")).map { it.trim().trimEnd('.') }.filter { it.isNotEmpty() }
            var i = 0
            while (i < said.size) {
                // First the longest run that is one food's own name, such as "roti with ghee"; then the part by itself.
                val run = (said.size - i downTo 2).firstNotNullOfOrNull { n ->
                    val words = said.subList(i, i + n).joinToString(" ")
                    read(words, ::exact)?.let { n to it }
                }
                val one = run?.second ?: read(said[i], ::best)
                if (one == null) unknown += said[i] else items += one
                i += run?.first ?: 1
            }
        }
        return ParseResult(items, unknown)
    }

    private val counts = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0,
        "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "eleven" to 11.0, "twelve" to 12.0,
    )
    private val parts = mapOf("half" to 0.5, "quarter" to 0.25, "½" to 0.5, "¼" to 0.25, "¾" to 0.75, "⅓" to 1 / 3.0, "⅔" to 2 / 3.0)

    /** Words that multiply the number before them, or stand for one alone: "two dozen", "a few", "half". */
    private val times = mapOf("dozen" to 12.0, "couple" to 2.0, "few" to 3.0) + parts.filterKeys { it.length > 1 }

    /** Grams or millilitres in one of each. */
    private val weights = mapOf(
        "g" to 1.0, "gm" to 1.0, "gms" to 1.0, "gram" to 1.0, "grams" to 1.0, "ml" to 1.0, "kg" to 1000.0, "kgs" to 1000.0, "kilo" to 1000.0, "kilos" to 1000.0,
        "l" to 1000.0, "ltr" to 1000.0, "litre" to 1000.0, "litres" to 1000.0, "liter" to 1000.0, "liters" to 1000.0, "oz" to 28.35, "lb" to 453.6, "lbs" to 453.6,
    )
    private val weightRe = Regex("^(${weights.keys.sortedByDescending { it.length }.joinToString("|")})\\b\\s*(?:of\\s+)?")
    private val sizes = mapOf("small" to 0.7, "medium" to 1.0, "large" to 1.3, "big" to 1.3)
    private val unitRe = Regex(
        "^(bowls?|katoris?|cups?|mugs?|plates?|glass(?:es)?|pieces?|pcs?|slices?|tbsps?|tablespoons?|tsps?|teaspoons?|spoons?|scoops?|small|medium|large|big|cans?|bottles?|pegs?|packs?|packets?|bars?|rolls?|handfuls?|servings?)\\b\\s*(?:of\\s+)?",
    )
    private val countable = setOf("piece", "pieces", "pc", "pcs")

    /** Teaspoons in each spoon unit. */
    private val spoons = mapOf("tsp" to 1.0, "teaspoon" to 1.0, "tbsp" to 3.0, "tablespoon" to 3.0)

    /** A number at the start and what follows it: "2 rotis", "1 1/2 cups", "1½", "a dozen eggs", "half a plate". */
    private fun number(text: String): Pair<Double, String>? {
        var rest = text
        var q: Double? = null
        fun take(re: String, value: (MatchResult) -> Double?): Boolean {
            val m = Regex("^(?:$re)").find(rest) ?: return false
            q = value(m) ?: return false
            rest = rest.substring(m.range.last + 1)
            return true
        }
        fun share(a: String, b: String) = b.toDouble().takeIf { it > 0 }?.let { a.toDouble() / it }
        take("(\\d+)\\s+(\\d+)\\s*/\\s*(\\d+)\\b\\s*") { m -> share(m.groupValues[2], m.groupValues[3])?.let { m.groupValues[1].toDouble() + it } } ||
            take("(\\d+)\\s*/\\s*(\\d+)\\b\\s*") { m -> share(m.groupValues[1], m.groupValues[2]) } ||
            take("(\\d*)\\s*([½¼¾⅓⅔])\\s*") { m -> (m.groupValues[1].toDoubleOrNull() ?: 0.0) + parts.getValue(m.groupValues[2]) } ||
            take("(\\d+(?:\\.\\d+)?|\\.\\d+)\\s*(?:x\\b\\s*)?") { m -> m.groupValues[1].toDouble() } ||
            take("([a-z]+)\\s+") { m -> counts[m.groupValues[1]] }
        while (true) {
            val m = Regex("^(?:an?\\s+)?([a-z]+)\\b\\s*(?:of\\s+)?").find(rest) ?: break
            q = (q ?: 1.0) * (times[m.groupValues[1]] ?: break)
            rest = rest.substring(m.range.last + 1)
        }
        return q?.let { it to rest.replace(Regex("^(?:an?|of)\\s+"), "") }
    }

    /** The amount at the start of [part] and the food after it, or the other way round: "chicken 200 g", "roti x2". */
    private fun read(part: String, find: (String) -> FoodRef?): Parsed? {
        amount(part)?.let { a -> find(a.name)?.let { return parsed(it, a, part) } }
        val m = Regex("^(.*?[a-z)])[\\s(]+(?:x\\s*)?((?:\\d|[½¼¾⅓⅔]|half\\b|one\\b|two\\b|three\\b|four\\b).*?)\\)?$").find(part) ?: return null
        val a = amount(m.groupValues[2] + " " + m.groupValues[1]) ?: return null
        return find(a.name)?.let { parsed(it, a, part) }
    }

    /** How much of what: [grams] when it was given by weight, or [count] of [unit]. */
    private class Amount(val name: String, val count: Double?, val unit: String?, val grams: Double?, val size: Double)

    private fun amount(text: String): Amount? {
        val n = number(text)
        var rest = n?.second ?: text
        var unit: String? = null
        var size = 1.0
        val w = weightRe.find(rest)?.takeIf { n != null }
        if (w != null) rest = rest.substring(w.range.last + 1)
        else repeat(2) {
            unitRe.find(rest)?.let { m ->
                val u = m.groupValues[1]
                if (u in sizes) size = sizes.getValue(u) else if (unit == null) unit = singular(u)
                rest = rest.substring(m.range.last + 1)
            }
        }
        val name = rest.trim()
        if (name.isEmpty()) return null
        return Amount(name, n?.first, unit, w?.let { n!!.first * weights.getValue(it.groupValues[1]) }, size)
    }

    private fun parsed(food: FoodRef, a: Amount, text: String): Parsed? {
        val q = a.count
        val m = when {
            a.grams != null -> a.grams / food.g
            q == null -> 1.0
            food.unit == "g" || food.unit == "ml" -> if (q <= 5) q else q / food.g
            a.unit in spoons && food.unit in spoons -> q * spoons.getValue(a.unit!!) / (spoons.getValue(food.unit) * food.u)
            a.unit == null || a.unit == food.unit || a.unit in countable || singular(food.unit) == a.unit -> q / food.u
            else -> q
        } * a.size
        // Nothing, or more than anyone eats, is a slip of the finger: better asked about than changed without a word.
        if (m <= 0 || m > MOST) return null
        return Parsed(food, ((m * 1000).roundToInt() / 1000.0).coerceAtLeast(0.01), text)
    }
}

/** The most servings of one food that the parser believes. */
private const val MOST = 200.0
