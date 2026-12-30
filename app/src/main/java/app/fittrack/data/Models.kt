package app.fittrack.data

import kotlinx.serialization.Serializable

/** One part of a meal, as Gemini or the food list split it. */
@Serializable
data class FoodItem(val n: String, val q: String = "", val kcal: Int, val p: Int = 0, val c: Int = 0, val f: Int = 0)

@Serializable
data class Food(
    val id: Long,
    val name: String,
    val kcal: Int,
    val p: Int? = null,
    val c: Int? = null,
    val f: Int? = null,
    val meal: String = "snack",
    val t: Long = 0,
    val items: List<FoodItem> = emptyList(),
    val src: String = "manual",
)

@Serializable
data class ExLog(val n: String, val sets: Int? = null, val reps: Int? = null, val kg: Double? = null)

/** A workout on the calorie side: a walk, a run, or a finished gym session. */
@Serializable
data class Activity(
    val id: Long,
    val type: String,
    val name: String,
    val min: Int = 0,
    val intensity: String = "mod",
    val kcal: Int = 0,
    val t: Long = 0,
    val ex: List<ExLog> = emptyList(),
    val src: String = "manual",
)

@Serializable
data class DayLog(val food: List<Food> = emptyList(), val act: List<Activity> = emptyList(), val water: Int = 0)

@Serializable
data class Regular(val id: Long, val name: String, val kcal: Int, val p: Int? = null, val c: Int? = null, val f: Int? = null)

/** Several foods saved together, such as a usual breakfast. */
@Serializable
data class SavedMeal(val id: Long, val name: String, val parts: List<FoodItem>)

@Serializable
data class Weigh(val day: String, val kg: Double)

/** The page's "About you" and goals. */
@Serializable
data class Profile(
    val name: String = "",
    val sex: String = "",
    val age: Int? = null,
    val heightCm: Double = 180.3,
    val startKg: Double = 93.0,
    val goalKg: Double = 80.0,
    val activity: Double = 1.375,
    val rate: Double = 0.5,
    val ownKcal: Int? = null,
    val eatBack: Double = 0.0,
)

@Serializable
data class Lift(
    val id: String,
    val name: String,
    val sets: Int,
    val reps: String,
    val kg: Double = 0.0,
    val group: String? = null,
    val rest: Int = 90,
    val tip: String = "",
    val custom: Boolean = false,
    /** Key of its animation in anims.json. */
    val anim: String? = null,
    /** Id in the exercise list, for the how-to. */
    val ex: String? = null,
    /** In a deload week: the lighter weight to use today. The working weight stays in [kg]. */
    val load: Double? = null,
    /** The sets one by one, when they aren't all alike: their types and own targets. Null means [sets] ordinary sets; see [rowsOf]. */
    val rows: List<SetSpec>? = null,
)

/** One logged set; [sec] is how long the set took, when it was timed. [type] is filled in when the workout is finished. */
@Serializable
data class SetLog(val reps: Int, val kg: Double, val sec: Int? = null, val type: SetType = SetType.Normal)

@Serializable
data class LiftLog(
    val id: String, val name: String, val sets: List<SetLog>,
    /** Whether its sets are seconds; only kept where [inSeconds] would guess it wrong. */
    val timed: Boolean? = null,
)

/** How far one workout (A, B, ...) has got. Each workout keeps its own. */
@Serializable
data class Progress(
    val warm: Set<String> = emptySet(),
    val sets: Map<String, Int> = emptyMap(),
    val skipped: Set<String> = emptySet(),
    val rounds: Int = 0,
    val fin: Boolean = false,
    val startedAt: Long? = null,
    /** Reps and kg of each done set, per lift. May be shorter than [sets] for sets ticked before v1.1. */
    val logs: Map<String, List<SetLog>> = emptyMap(),
    /** Sets added for this session only, per lift. */
    val extra: Map<String, Int> = emptyMap(),
    /** The exercise (or warm-up move, or "fin") the person chose to do now, out of order. */
    val focus: String? = null,
    /** An exercise (its id) or the warm-up ("warm") that was just finished: the next one waits until the person starts it. */
    val hold: String? = null,
    /** Which sets are done (from 0, matching [logs]), only for a lift whose done sets aren't simply the first ones. */
    val at: Map<String, List<Int>> = emptyMap(),
    /** The sets of a lift as changed for this session only; they replace the planned ones and [extra]. */
    val rows: Map<String, List<SetSpec>> = emptyMap(),
    /** The set of [focus] (from 1) the person chose to do now. */
    val focusSet: Int? = null,
    /** The workout's exercises before anything was changed or done today, to tell what was added or taken out on the way. */
    val base: List<Lift>? = null,
    /** When something was last done in this workout, and the training time up to then in ms: long breaks aren't part of it. */
    val last: Long? = null,
    val active: Long = 0,
    /** The names of exercises with sets done today that another one has since taken the place of. */
    val names: Map<String, String> = emptyMap(),
)

@Serializable
data class Session(
    val day: String,
    val letter: String,
    val minutes: Int,
    val sets: Int,
    val rounds: Int,
    val t: Long,
    val lifts: List<LiftLog> = emptyList(),
    val week: Int? = null,
    /** The workout's name when it was finished, so a new plan doesn't rename it. */
    val name: String = "",
)

/** A saved workout: its exercises in order, and whether it has a warm-up and which finisher. */
@Serializable
data class WorkoutPlan(
    val id: String,
    val name: String = "",
    val lifts: List<Lift> = emptyList(),
    val warmup: Boolean = true,
    /** Key into FINISHERS, or null for none. */
    val finisher: String? = null,
    /** The warm-up moves; null for the standard five. */
    val warm: List<Warm>? = null,
)

/** Another exercise in place of one of the plan's. */
@Serializable
data class Swap(val name: String, val ex: String? = null, val anim: String? = null)

@Serializable
data class WorkoutState(
    val letter: String = "A",
    val due: String? = null,
    val progress: Map<String, Progress> = emptyMap(),
    val kg: Map<String, Double> = emptyMap(),
    val custom: Map<String, List<Lift>> = emptyMap(),
    val sessions: List<Session> = emptyList(),
    val finisherEnd: Long? = null,
    /** The day week 1 of the 12-week program began; set when the first workout is finished. */
    val programStart: String? = null,
    /** Plan lift id to the exercise used instead. */
    val swaps: Map<String, Swap> = emptyMap(),
    /** Lift id to the heavier weight it's ready for. */
    val suggest: Map<String, Double> = emptyMap(),
    val restEnd: Long? = null,
    /** When the rest now counting down began, so the ring can show how much of it is left. */
    val restStart: Long? = null,
    val restLabel: String = "",
    /** Follow the 12-week program (deloads, extra sets, strength weeks). */
    val programOn: Boolean = true,
    /** The smallest weight jump the person's dumbbells allow. */
    val step: Double = 1.0,
    /** When the set now under way was started, for its time. */
    val setStart: Long? = null,
    /** For a timed move (a plank, a HIIT move): when its countdown ends. [setStart] is then when it begins, after a short get-ready. */
    val setEnd: Long? = null,
    /** The person's saved workouts; null until they edit one (then A and B are copied in from the built-in plan). */
    val plans: List<WorkoutPlan>? = null,
    /** Follow [schedule] by weekday instead of rotating through the workouts every day. */
    val scheduleOn: Boolean = false,
    /** Weekday (1 = Monday … 7 = Sunday) to workout id; a missing day is a rest day. */
    val schedule: Map<Int, String> = emptyMap(),
    /** The workouts take turns over the days of [schedule], whichever workout it names for them. */
    val turns: Boolean = false,
    /** A workout chosen for [pickedDay], over the schedule or rotation. */
    val picked: String? = null,
    val pickedDay: String? = null,
    /** The finished workout that was saved by itself after its day, until the person has been told. */
    val savedAlone: Long? = null,
)

@Serializable
data class Tip(val title: String = "", val text: String = "")

@Serializable
data class Tips(val key: String, val headline: String, val tips: List<Tip>, val at: Long)

/** How wide the person's usual dishes are, rim to rim in cm: the scale for judging portions in a photo. Null until entered. */
@Serializable
data class Dishes(val plateCm: Int? = null, val thaliCm: Int? = null, val bowlCm: Int? = null) {
    companion object {
        /** Widths a dish can have; anything else is a slip of the finger and isn't saved. */
        val WIDTHS = 5..60
    }
}

/** Times are minutes after midnight. */
@Serializable
data class Settings(
    val theme: String = "dynamic",
    val mode: String = "system",
    val black: Boolean = false,
    val waterGoal: Int = 8,
    val glassMl: Int = 250,
    val remindMeals: Boolean = false,
    val breakfastAt: Int = 9 * 60,
    val lunchAt: Int = 13 * 60 + 30,
    val dinnerAt: Int = 20 * 60 + 30,
    val remindWorkout: Boolean = false,
    val workoutAt: Int = 18 * 60,
    val remindWater: Boolean = false,
    val remindWeigh: Boolean = false,
    val remindReport: Boolean = false,
    val backupUri: String? = null,
    val lastBackup: String? = null,
    /** The day the daily backup first failed; null while it works. */
    val backupFailedOn: String? = null,
    /** Time each set with a stopwatch. */
    val timeSets: Boolean = true,
    /** Keep the screen awake while a set, rest or finisher timer runs. */
    val keepScreenOn: Boolean = true,
    /** Clicks, countdown beeps and the set chime. */
    val sounds: Boolean = true,
    /** The clock ticking each second while a rest, set or finisher timer runs. */
    val ticks: Boolean = true,
    val dishes: Dishes = Dishes(),
    /** Show FitTrack before [gateApps] open until today's workout is done. */
    val gateOn: Boolean = false,
    /** Package names of the apps behind the gate. */
    val gateApps: Set<String> = emptySet(),
    /** Draw today's status on the lock screen wallpaper. */
    val lockOn: Boolean = false,
    /** File name of the photo behind the status, in the app's own storage; null for the plain Paper background. */
    val lockPhoto: String? = null,
    /** Show today's workout as a list of sets instead of the set ring. */
    val workoutList: Boolean = false,
)

@Serializable
data class AppData(
    val version: Int = DATA_VERSION,
    val days: Map<String, DayLog> = emptyMap(),
    val weights: List<Weigh> = emptyList(),
    val regulars: List<Regular> = emptyList(),
    val profile: Profile = Profile(),
    val workout: WorkoutState = WorkoutState(),
    val tips: Tips? = null,
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
    val meals: List<SavedMeal> = emptyList(),
    val settings: Settings = Settings(),
    /** Tried when the main model is overloaded or out of quota. */
    val fallbackModel: String = DEFAULT_FALLBACK_MODEL,
    /** "fastest" (the Lite model first), "fast" (little thinking) or "thorough" (the model's own thinking). */
    val aiSpeed: String = "fast",
    /** False until the guided setup is finished (also for data from before it existed). */
    val setupDone: Boolean = false,
    /** What was filled in when the app closed halfway through the first setup. */
    val setup: SetupDraft? = null,
    val steps: StepState = StepState(),
)

const val DEFAULT_MODEL = "gemini-flash-latest"
const val DEFAULT_FALLBACK_MODEL = "gemini-flash-lite-latest"
