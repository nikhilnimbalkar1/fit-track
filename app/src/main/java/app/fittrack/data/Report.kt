package app.fittrack.data

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/** What was logged on some days: on how many of them, how many of those met the target, and the average protein and water. */
data class Eaten(val days: Int = 0, val logged: Int = 0, val onTarget: Int = 0, val protein: Int = 0, val water: Double = 0.0)

data class WeekReport(
    val start: String,
    val end: String,
    val daysLogged: Int,
    val avgKcal: Int,
    val target: Int,
    val onTarget: Int,
    val avgProtein: Int,
    val proteinTarget: Int,
    /** Workouts from the plan, and gym sessions logged by hand. */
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
    /** Walks, runs and other sport, which aren't workouts, and their minutes. */
    val activities: Int = 0,
    val activeMin: Int = 0,
    val way: GoalWay = GoalWay.Lose,
    /** How many workouts the days that are over had room for: the plan's own days, or three a week. */
    val planned: Int = 0,
    /** The days that are over, for the tips: one that's still going looks like too little of everything. */
    val over: Eaten = Eaten(),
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
    // A finished workout is also one of its day's activities; what's left was logged by hand.
    val byHand = days.flatMap { day ->
        dayLog(d, day).act.filter { a -> a.src != "workout" && sessions.none { s -> s.day == day && (s.t == a.t || (s.minutes == a.min && sessionName(d.workout, s) == a.name)) } }
    }
    val (gym, other) = byHand.partition { it.type == "gym" }
    val over = days.filter { it < today && it >= (firstDay(d) ?: today) }
    val planned = if (d.workout.scheduleOn) over.count { weekday(it) in d.workout.schedule } else over.size * 3 / 7
    val tr = trend(d.weights)
    val waterDays = days.filter { dayLog(d, it).water > 0 }
    val fed = logged.filter { it in over }
    val past = Eaten(
        days = over.size, logged = fed.size, onTarget = fed.count { onTarget(totals(dayLog(d, it).food).kcal, target(d, it, pl), pl.way) },
        protein = if (fed.isEmpty()) 0 else fed.map { totals(dayLog(d, it).food).p }.average().roundToInt(),
        water = if (over.isEmpty()) 0.0 else over.sumOf { dayLog(d, it).water }.toDouble() / over.size,
    )
    return WeekReport(
        start = start,
        end = end,
        daysLogged = logged.size,
        avgKcal = if (kcals.isEmpty()) 0 else kcals.average().roundToInt(),
        target = pl.kcal,
        onTarget = logged.count { onTarget(totals(dayLog(d, it).food).kcal, target(d, it, pl), pl.way) },
        avgProtein = if (prots.isEmpty()) 0 else prots.average().roundToInt(),
        proteinTarget = pl.prot,
        workouts = sessions.size + gym.size,
        sets = sessions.sumOf { it.sets },
        minutes = sessions.sumOf { it.minutes } + gym.sumOf { it.min },
        burned = days.sumOf { burned(d, it) },
        records = records,
        trendStart = tr.lastOrNull { it.day < start }?.kg ?: tr.firstOrNull { it.day <= end }?.kg,
        trendEnd = tr.lastOrNull { it.day <= end }?.kg,
        waterAvg = if (waterDays.isEmpty()) 0.0 else waterDays.sumOf { dayLog(d, it).water }.toDouble() / days.size,
        waterGoal = d.settings.waterGoal,
        workSec = sessions.sumOf { workSeconds(it) },
        activities = other.size,
        activeMin = other.sumOf { it.min },
        way = pl.way,
        planned = planned,
        over = past,
    )
}

/** One line for the Sunday notification. */
fun reportLine(r: WeekReport): String = listOfNotNull(
    if (r.daysLogged > 0) "${fmt(r.avgKcal)} kcal a day" else null,
    "${r.workouts} workout" + if (r.workouts == 1) "" else "s",
    r.trendChange?.let { (if (it > 0) "+" else if (it < 0) "−" else "±") + kg1(kotlin.math.abs(it)) + " kg trend" },
    if (r.records.isNotEmpty()) "${r.records.size} new best" + if (r.records.size == 1) "" else "s" else null,
).joinToString(", ")
