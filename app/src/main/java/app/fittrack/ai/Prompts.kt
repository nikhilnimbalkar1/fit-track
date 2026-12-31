package app.fittrack.ai

import app.fittrack.data.pace
import app.fittrack.data.GoalWay
import app.fittrack.data.AppData
import app.fittrack.data.Day
import app.fittrack.data.INTENSITY_NAMES
import app.fittrack.data.WORKOUT_TYPES
import app.fittrack.data.burned
import app.fittrack.data.dayLog
import app.fittrack.data.plan
import app.fittrack.data.target
import app.fittrack.data.totals
import org.json.JSONObject
import java.time.LocalTime
import kotlin.math.roundToInt

/** The prompts of the calorie page, for Gemini. */
object Prompts {
    /** The scale rules for a photo: the person's own dish sizes, and what the side photo is for. Empty when there's neither. */
    private fun scale(d: AppData, hasSide: Boolean): String {
        val s = d.settings.dishes
        val sizes = listOfNotNull(s.plateCm?.let { "plate $it cm" }, s.thaliCm?.let { "thali $it cm" }, s.bowlCm?.let { "bowl $it cm" })
        val dishes = if (sizes.isEmpty()) "" else "\n- The person's usual dishes, measured across from rim to rim: ${sizes.joinToString(", ")}. When a dish in the photo looks like one of these, use its size as the scale for how wide and how much each food is. If the dish is clearly a different one, judge as usual."
        val side = if (!hasSide) "" else "\n- There are two photos of the same meal: the first is the main one, the second is from the side. Use the second to judge how high the food is piled and how deep and full the bowls are. Count each food once, not once per photo."
        return dishes + side
    }

    fun food(d: AppData, day: String, text: String, meal: String, hasPhoto: Boolean, hasSide: Boolean = false): String {
        val pl = plan(d)
        val t = totals(dayLog(d, day).food)
        return """You estimate food for a calorie-tracking app used for fat loss. Estimate the calories and macros of what the person describes${if (hasPhoto) " and what is in the attached photo${if (hasSide) "s" else ""}" else ""}.
Rules:
- Split it into separate food items. If a quantity is given, use it. Otherwise assume one typical serving and say the portion you assumed (with grams or household measures).
- Know Indian home cooking (roti, chapati, paratha, dal, sabzi, rice, poha, upma, idli, dosa, curd, paneer, chai) and restaurant food as well as global foods. Include the oil, ghee, butter or sugar typically used in cooking or added.
- From a photo, judge portion size from the plate, bowl and cutlery. If unsure, lean slightly high rather than low.${if (hasPhoto) scale(d, hasSide) else ""}
- Use kcal and grams, whole numbers.
Person's description: ${if (text.isBlank()) "(none, use the photo)" else JSONObject.quote(text)}
Meal: $meal. Their daily target is ${target(d, day, pl)} kcal and ${pl.prot} g protein; before this they have eaten ${t.kcal} kcal and ${t.p} g protein today.
Reply with only JSON like:
{"title":"Dal, rice and 2 chapatis","items":[{"name":"Chapati","portion":"2 medium, about 80 g","kcal":240,"protein":7,"carbs":44,"fat":4}],"confidence":"medium","tip":"One short practical sentence for fat loss about this meal: how it fits the remaining budget, or one easy swap or protein add."}
If there is no food, reply {"title":"","items":[],"confidence":"low","tip":"Say what was missing."}"""
    }

    fun workout(d: AppData, text: String): String {
        val pl = plan(d)
        val p = d.profile
        val who = (if (pl.setup) (if (p.sex == "f") "female" else "male") + ", ${p.age} years, " else "") + "${pl.cur} kg, ${p.heightCm} cm"
        return """You read a workout description for the workout log of a calorie-tracking app.
Person: $who.
Description: ${JSONObject.quote(text)}
Work out:
- type: one of walk, run, cycle, gym, yoga, swim, sport, other
- title: a short name, e.g. "Brisk walk" or "Push day"
- minutes: total duration; if not given, assume a typical length for what they describe
- intensity: easy, moderate or hard
- exercises: strength exercises with sets, reps and kg (kg null when bodyweight or not given); empty for cardio
- kcal: active calories burned above resting, for this person's weight. Be conservative and round down when unsure.
Reply with only JSON like {"type":"gym","title":"Push day","minutes":50,"intensity":"moderate","kcal":220,"exercises":[{"name":"Bench press","sets":3,"reps":10,"kg":60}]}
If it is not a workout, reply {"type":"","title":"","minutes":0,"intensity":"","kcal":0,"exercises":[],"note":"Say what was missing."}"""
    }

    private fun summary(d: AppData): String {
        val pl = plan(d)
        val p = d.profile
        val today = Day.today()
        val log = dayLog(d, today)
        val t = totals(log.food)
        val tg = target(d, today, pl)
        val days = (6 downTo 0).map { Day.add(today, -it.toLong()) }
        val dayLines = days.map { day ->
            val x = totals(dayLog(d, day).food)
            "$day: " + if (dayLog(d, day).food.isNotEmpty()) "${x.kcal} kcal, ${x.p} g protein" else "nothing logged"
        }
        val woLines = days.mapNotNull { day ->
            val acts = dayLog(d, day).act
            if (acts.isEmpty()) null else "$day: " + acts.joinToString("; ") { a ->
                "${a.name} (${WORKOUT_TYPES[a.type]?.name ?: "workout"}${if (a.min > 0) ", ${a.min} min" else ""}, ${a.kcal} kcal" +
                    (if (a.ex.isNotEmpty()) ", " + a.ex.joinToString(", ") { e -> e.n + (if (e.sets != null && e.reps != null) " ${e.sets}x${e.reps}" else "") + (if (e.kg != null) " @${e.kg} kg" else "") } else "") + ")"
            }
        }
        val logged = days.filter { dayLog(d, it).food.isNotEmpty() }.map { totals(dayLog(d, it).food).kcal }
        val avg = if (logged.isEmpty()) "n/a" else (logged.sum().toDouble() / logged.size).roundToInt().toString()
        val freq = mutableMapOf<String, Int>()
        for ((k, v) in d.days) if (Day.between(k, today) in 0..13) for (e in v.food) { val n = e.name.trim().lowercase(); if (n.isNotEmpty()) freq[n] = (freq[n] ?: 0) + 1 }
        val top = freq.entries.sortedByDescending { it.value }.take(6).joinToString(", ") { "${it.key} (${it.value}x)" }
        val sessions = d.workout.sessions.filter { Day.between(it.day, today) in 0..6 }
        val eat = p.eatBack
        return """Person: ${if (p.sex == "f") "female" else if (pl.setup) "male" else "sex not given"}, ${if (pl.setup) "${p.age} years" else "age not given"}, ${p.heightCm} cm. Current weight ${pl.cur} kg, goal ${p.goalKg} kg, ${when (pl.way) { GoalWay.Lose -> "aiming to lose ${p.rate} kg a week"; GoalWay.Gain -> "aiming to gain ${pace(p, pl.way)} kg a week, mostly muscle"; GoalWay.Hold -> "at the goal, aiming to keep the weight" }}.
Daily target ${pl.kcal} kcal, protein ${pl.prot} g, fat ${pl.fat} g, carbs ${pl.carb} g.
Weigh-ins (oldest first): ${d.weights.sortedBy { it.day }.takeLast(10).joinToString(", ") { "${it.day} ${it.kg} kg" }.ifEmpty { "none yet" }}.
Last 7 days, newest last: ${dayLines.joinToString("; ")}.
Average on logged days: $avg kcal.
Most logged foods in 2 weeks: ${top.ifEmpty { "none yet" }}.
Workouts in the last 7 days: ${woLines.joinToString(" | ").ifEmpty { "none logged" }}.
Dumbbell sessions from the workout tracker in the last 7 days: ${sessions.size}${if (sessions.isNotEmpty()) " (" + sessions.joinToString(", ") { "${it.day} workout ${it.letter}, ${it.sets} sets, ${it.minutes} min" } + ")" else ""}.
Workout calories ${if (eat > 0) "are ${if (eat >= 1) "fully" else "half"} added to that day's food target" else "are not added to the food target (their activity level already allows for regular exercise)"}.
Today $today, local time ${LocalTime.now().toString().take(5)}. Today's food target $tg kcal. Eaten ${t.kcal} kcal, ${t.p} g protein, ${t.c} g carbs, ${t.f} g fat. Left: ${tg - t.kcal} kcal, ${pl.prot - t.p} g protein. Burned today ${burned(d, today)} kcal.
Items: ${log.food.joinToString("; ") { "${it.meal}: ${it.name} ${it.kcal} kcal, ${it.p ?: 0} g protein" }.ifEmpty { "none yet" }}."""
    }

    fun coach(d: AppData, week: Boolean): String = """You are a practical ${if (plan(d).way == GoalWay.Lose) "fat-loss" else "fitness"} coach for nutrition and training inside a calorie-tracking and workout-logging app. The person trains at home with dumbbells and a bench, and eats a lot of Indian home food. Using only the data below, give ${if (!week) "quick advice for the rest of today: what to eat next and how to hit the protein target within the remaining calories, with specific foods and portions; mention today's workout only if it changes the advice" else "a review of the last 7 days: patterns in calories and protein, consistency of logging, workout consistency, the weight trend versus the planned pace, and the most useful changes for next week"}.
Rules: be specific and use their numbers; suggest real foods (Indian options welcome) with portions; be encouraging but honest; no medical claims, supplements, extreme diets or extreme exercise; never suggest eating under 1,200 kcal a day. If there is too little data, say what to log. Keep every text short.
Data:
${summary(d)}
Reply with only JSON: {"headline":"one short sentence verdict with a number","tips":[{"title":"3 to 6 words","text":"one short sentence"},{"title":"...","text":"..."},{"title":"...","text":"..."}]}"""

    fun intensityOf(s: String): String = when (s.lowercase()) { "easy" -> "easy"; "hard" -> "hard"; else -> "mod" }
    @Suppress("unused") val intensities = INTENSITY_NAMES
}
