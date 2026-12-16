package app.fittrack.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

data class WeekReport(
    val start: String,
    val end: String,
    val daysLogged: Int,
    val avgKcal: Int,
    val target: Int,
    val onTarget: Int,
    val avgProtein: Int,
    val proteinTarget: Int,
    val workouts: Int,
    val sets: Int,
    val minutes: Int,
    val burned: Int,
    val records: List<String>,
    val trendStart: Double?,
    val trendEnd: Double?,
    val waterAvg: Double,
    val waterGoal: Int,
    /** Seconds of timed sets. */
    val workSec: Int = 0,
) {
    /** From the rounded start and end, so it matches the numbers shown. */
    val trendChange: Double? get() = if (trendStart != null && trendEnd != null) ((trendEnd * 10).roundToInt() - (trendStart * 10).roundToInt()) / 10.0 else null
}

/** Monday of the week that holds [day]. */
fun weekStart(day: String): String = LocalDate.parse(day).with(DayOfWeek.MONDAY).toString()

/** The week from Monday [start] to Sunday, or to [today] if the week is still running. */
fun weekReport(d: AppData, start: String, today: String = Day.today()): WeekReport {
    val endFull = Day.add(start, 6)
    val end = if (endFull > today) today else endFull
    val days = generateSequence(start) { Day.add(it, 1) }.takeWhile { it <= end }.toList()
    val pl = plan(d)
    val logged = days.filter { dayLog(d, it).food.isNotEmpty() }
    val kcals = logged.map { totals(dayLog(d, it).food).kcal }
    val prots = logged.map { totals(dayLog(d, it).food).p }
    val sessions = d.workout.sessions.filter { it.day in days }
    val records = mutableListOf<String>()
    for (s in sessions) {
        val before = d.workout.sessions.takeWhile { it !== s }
        records += newRecords(before, s.lifts).filter { it !in records }
    }
    val acts = days.flatMap { dayLog(d, it).act }
    val tr = trend(d.weights)
    val waterDays = days.filter { dayLog(d, it).water > 0 }
    return WeekReport(
        start = start,
        end = end,
        daysLogged = logged.size,
        avgKcal = if (kcals.isEmpty()) 0 else kcals.average().roundToInt(),
        target = pl.kcal,
        onTarget = logged.count { totals(dayLog(d, it).food).kcal <= target(d, it, pl) },
        avgProtein = if (prots.isEmpty()) 0 else prots.average().roundToInt(),
        proteinTarget = pl.prot,
        workouts = maxOf(acts.size, sessions.size),
        sets = sessions.sumOf { it.sets },
        minutes = maxOf(acts.sumOf { it.min }, sessions.sumOf { it.minutes }),
        burned = days.sumOf { burned(d, it) },
        records = records,
        trendStart = tr.lastOrNull { it.day < start }?.kg ?: tr.firstOrNull { it.day <= end }?.kg,
        trendEnd = tr.lastOrNull { it.day <= end }?.kg,
        waterAvg = if (waterDays.isEmpty()) 0.0 else waterDays.sumOf { dayLog(d, it).water }.toDouble() / days.size,
        waterGoal = d.settings.waterGoal,
        workSec = sessions.sumOf { workSeconds(it) },
    )
}

/** One line for the Sunday notification. */
fun reportLine(r: WeekReport): String = listOfNotNull(
    if (r.daysLogged > 0) "${fmt(r.avgKcal)} kcal a day" else null,
    "${r.workouts} workout" + if (r.workouts == 1) "" else "s",
    r.trendChange?.let { (if (it > 0) "+" else if (it < 0) "−" else "±") + kg1(kotlin.math.abs(it)) + " kg trend" },
    if (r.records.isNotEmpty()) "${r.records.size} new best" + if (r.records.size == 1) "" else "s" else null,
).joinToString(", ")
