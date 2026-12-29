package app.fittrack.data

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object Day {
    fun today(): String = LocalDate.now().toString()

    /** The day [ms] falls on, here. */
    fun of(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    fun add(day: String, n: Long): String = LocalDate.parse(day).plusDays(n).toString()
    fun between(from: String, to: String): Long = ChronoUnit.DAYS.between(LocalDate.parse(from), LocalDate.parse(to))
    private fun fmt(day: String, pattern: String) = LocalDate.parse(day).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    fun label(day: String, today: String = today()): String = when (between(today, day)) {
        0L -> "Today"
        1L -> "Tomorrow"
        -1L -> "Yesterday"
        else -> fmt(day, "EEE d MMM")
    }
    fun short(day: String) = fmt(day, "d MMM")
    fun weekday(day: String) = fmt(day, "EEE")
    fun initial(day: String) = fmt(day, "EEEEE")
    fun monthYear(day: String) = fmt(day, "MMM yyyy")
}

private val numberFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale("en", "IN"))
fun fmt(n: Number): String = numberFormat.format(n.toDouble().roundToInt())
fun kg1(x: Double): String = if (x == Math.floor(x)) x.toInt().toString() else String.format(Locale.US, "%.1f", x)
/** 0.25 → "0.25", 0.5 → "0.5", 1.0 → "1". */
fun dec2(x: Double): String = String.format(Locale.US, "%.2f", x).trimEnd('0').trimEnd('.')

val MEALS = listOf("breakfast", "lunch", "snack", "dinner")
val MEAL_NAMES = mapOf("breakfast" to "Breakfast", "lunch" to "Lunch", "snack" to "Snacks", "dinner" to "Dinner")

fun mealNow(): String {
    val h = LocalTime.now().hour
    return when {
        h < 11 -> "breakfast"
        h < 16 -> "lunch"
        h < 19 -> "snack"
        else -> "dinner"
    }
}

private var lastId = 0L
@Synchronized
fun newId(): Long {
    val now = System.currentTimeMillis() * 1000
    lastId = if (now > lastId) now else lastId + 1
    return lastId
}

/** The daily target, worked out as on the calorie page. */
data class Plan(
    val kcal: Int, val calc: Int, val prot: Int, val fat: Int, val carb: Int,
    val bmr: Int, val tdee: Int, val deficit: Int, val floor: Int, val cur: Double, val setup: Boolean,
)

fun currentKg(d: AppData): Double = d.weights.maxByOrNull { it.day }?.kg ?: d.profile.startKg

fun plan(d: AppData): Plan {
    val p = d.profile
    val cur = currentKg(d)
    val female = p.sex == "f"
    val age = p.age ?: 30
    val bmr = 10 * cur + 6.25 * p.heightCm - 5 * age + if (female) -161 else 5
    val tdee = bmr * p.activity
    val deficit = p.rate * 7700 / 7
    val floor = if (female) 1200 else 1500
    val calc = max(floor, ((tdee - deficit) / 10).roundToInt() * 10)
    val kcal = p.ownKcal?.takeIf { it > 0 } ?: calc
    val prot = (p.goalKg * 1.8 / 5).roundToInt() * 5
    val fat = (kcal * 0.27 / 9).roundToInt()
    val carb = max(0, ((kcal - prot * 4 - fat * 9) / 4.0).roundToInt())
    return Plan(kcal, calc, prot, fat, carb, bmr.roundToInt(), tdee.roundToInt(), deficit.roundToInt(), floor, cur, p.sex.isNotEmpty() && p.age != null)
}

data class Totals(val kcal: Int, val p: Int, val c: Int, val f: Int)

fun totals(foods: List<Food>) = Totals(foods.sumOf { it.kcal }, foods.sumOf { it.p ?: 0 }, foods.sumOf { it.c ?: 0 }, foods.sumOf { it.f ?: 0 })
fun dayLog(d: AppData, day: String): DayLog = d.days[day] ?: DayLog()
fun burned(d: AppData, day: String): Int = dayLog(d, day).act.sumOf { it.kcal } + stepBurn(d, day)

/** Calories from the day's steps beyond everyday walking, when steps count toward calories. */
fun stepBurn(d: AppData, day: String): Int {
    if (!d.steps.on || !d.steps.toCalories) return 0
    val kg = d.weights.lastOrNull { it.day <= day }?.kg ?: d.profile.startKg
    return stepKcal(stepsOn(d.steps, day) ?: 0, kg)
}
fun target(d: AppData, day: String, pl: Plan = plan(d)): Int = pl.kcal + (burned(d, day) * d.profile.eatBack).roundToInt()

fun AppData.withDay(day: String, change: (DayLog) -> DayLog): AppData {
    val next = change(dayLog(this, day))
    return copy(days = if (next.food.isEmpty() && next.act.isEmpty() && next.water == 0) days - day else days + (day to next))
}

fun addWater(d: AppData, day: String, glasses: Int): AppData = d.withDay(day) { it.copy(water = (it.water + glasses).coerceIn(0, 40)) }

/** Logs every part of a saved meal as its own entry. */
fun logMeal(d: AppData, day: String, m: SavedMeal, meal: String, now: Long = System.currentTimeMillis()): AppData =
    d.withDay(day) { l -> l.copy(food = l.food + m.parts.mapIndexed { i, p -> Food(newId(), p.n, p.kcal, p.p, p.c, p.f, meal, now + i, emptyList(), "meal") }) }

fun mealFrom(name: String, foods: List<Food>): SavedMeal =
    SavedMeal(newId(), name.trim(), foods.sortedBy { it.t }.map { FoodItem(it.name, "", it.kcal, it.p ?: 0, it.c ?: 0, it.f ?: 0) })

/**
 * Trend weight: an exponential moving average that smooths out day-to-day water swings.
 * Each day moves the trend 10% of the way to the scale; gaps count as several days.
 */
fun trend(weights: List<Weigh>): List<Weigh> {
    val ws = weights.sortedBy { it.day }
    if (ws.isEmpty()) return emptyList()
    var t = ws.first().kg
    var prev = ws.first().day
    return ws.map { w ->
        val gap = Day.between(prev, w.day).coerceAtLeast(0)
        val a = 1 - Math.pow(0.9, gap.toDouble().coerceAtLeast(1.0))
        if (w.day != ws.first().day) t += a * (w.kg - t)
        prev = w.day
        Weigh(w.day, (t * 100).roundToInt() / 100.0)
    }
}

/** kg per week from the trend over the last [days] days (least squares); null with too little data. */
fun trendRate(tr: List<Weigh>, today: String, days: Int = 21): Double? {
    val pts = tr.filter { Day.between(it.day, today) in 0..days.toLong() }
    if (pts.size < 3 || Day.between(pts.first().day, pts.last().day) < 6) return null
    val xs = pts.map { Day.between(pts.first().day, it.day).toDouble() }
    val ys = pts.map { it.kg }
    val mx = xs.average()
    val my = ys.average()
    val den = xs.sumOf { (it - mx) * (it - mx) }
    if (den == 0.0) return null
    return xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den * 7
}

/** Workout types with their MET for easy, moderate and hard, as on the page. */
data class WType(val name: String, val easy: Double, val mod: Double, val hard: Double)

val WORKOUT_TYPES = linkedMapOf(
    "walk" to WType("Walk", 2.8, 3.5, 5.0),
    "run" to WType("Run", 7.0, 9.0, 11.5),
    "cycle" to WType("Cycle", 4.0, 6.8, 10.0),
    "gym" to WType("Gym", 3.5, 5.0, 6.0),
    "yoga" to WType("Yoga", 2.5, 3.0, 4.0),
    "swim" to WType("Swim", 5.0, 7.0, 9.8),
    "sport" to WType("Sport", 4.5, 6.5, 8.0),
    "other" to WType("Other", 3.5, 5.0, 7.0),
)
val INTENSITY_NAMES = mapOf("easy" to "Easy", "mod" to "Moderate", "hard" to "Hard")

fun metKcal(type: String, intensity: String, minutes: Int, kg: Double): Int {
    val t = WORKOUT_TYPES[type] ?: WORKOUT_TYPES.getValue("other")
    val met = when (intensity) { "easy" -> t.easy; "hard" -> t.hard; else -> t.mod }
    return (max(0.0, met - 1) * kg * minutes / 60 / 5).roundToInt() * 5
}

/** Quick add: only the foods the person starred as favourites. */
data class Quick(val name: String, val kcal: Int, val p: Int?, val c: Int?, val f: Int?, val regularId: Long?, val items: List<FoodItem> = emptyList())

@Suppress("UNUSED_PARAMETER")
fun quickList(d: AppData, today: String): List<Quick> = d.regulars.map { Quick(it.name, it.kcal, it.p, it.c, it.f, it.id) }

fun isRegular(d: AppData, name: String) = d.regulars.any { it.name.trim().equals(name.trim(), ignoreCase = true) }

/** "Banana 105 kcal" or "250": logged as typed, no AI needed. */
fun quickParse(text: String): Pair<String, Int>? {
    val t = text.trim()
    Regex("^(\\d{2,4})\\s*(k?cals?)?$", RegexOption.IGNORE_CASE).find(t)?.let { return "Quick add" to it.groupValues[1].toInt() }
    Regex("^(.+?)[\\s,:-]+(\\d{2,4})\\s*(k?cals?|kcal)$", RegexOption.IGNORE_CASE).find(t)?.let { return it.groupValues[1].trim() to it.groupValues[2].toInt() }
    return null
}

/**
 * Days trained in a row, up to today. A day the weekly schedule rests on doesn't break the row, nor does today while
 * it's still open; training on a rest day counts.
 */
fun streak(w: WorkoutState, today: String): Int {
    val days = w.sessions.map { it.day }.toSet()
    val first = days.minOrNull() ?: return 0
    val ls = letters(w)
    fun planned(day: String) = !w.scheduleOn || w.schedule[weekday(day)].let { it != null && (w.turns || it in ls) }
    var d = today
    var n = 0
    while (d >= first) {
        if (d in days) n++ else if (d != today && planned(d)) break
        d = Day.add(d, -1)
    }
    return n
}

/** The first day anything was logged. */
fun firstDay(d: AppData): String? =
    (d.days.keys + d.weights.map { it.day } + d.workout.sessions.map { it.day }).minOrNull()

fun bmi(kg: Double, heightCm: Double): Double = if (heightCm <= 0) 0.0 else kg / ((heightCm / 100) * (heightCm / 100))

fun greeting(hour: Int = LocalTime.now().hour): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}
