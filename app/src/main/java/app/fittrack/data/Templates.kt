package app.fittrack.data

/** Ready-made workouts for the guided setup and the Plan page. Ids start with "t_" and are unique across templates. */
private fun t(id: String, name: String, sets: Int, reps: String, kg: Double, rest: Int, anim: String, ex: String, tip: String = "", group: String? = null) =
    Lift("t_$id", name, sets, reps, kg, rest = rest, tip = tip, anim = anim, ex = ex, group = group)

data class Template(val key: String, val name: String, val lifts: List<Lift>, val finisher: String? = null)

val TEMPLATES: List<Template> = listOf(
    Template(
        "upper", "Upper body", listOf(
            t("ub_bp", "Flat bench press", 4, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press", "Shoulder blades pinned, lower to mid-chest."),
            t("ub_row", "One-arm row", 4, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row", "Pull the elbow back to your hip."),
            t("ub_sp", "Seated shoulder press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Dumbbell_Shoulder_Press"),
            t("ub_lr", "Lateral raise", 3, "12–15", 4.0, 60, "lateral_raise", "Side_Lateral_Raise"),
            t("ub_cu", "Biceps curl", 3, "10–12", 6.0, 60, "biceps_curl", "Dumbbell_Bicep_Curl", group = "ub_arms"),
            t("ub_te", "Overhead triceps extension", 3, "10–12", 6.0, 60, "overhead_triceps_extension", "Standing_Dumbbell_Triceps_Extension", group = "ub_arms"),
        ), "A",
    ),
    Template(
        "lower", "Lower body", listOf(
            t("lb_gs", "Goblet squat", 4, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat", "Chest up, sit down between your heels."),
            t("lb_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift", "Hips back, dumbbells close to your legs."),
            t("lb_bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, 60, "bulgarian_split_squat", "Split_Squat_with_Dumbbells"),
            t("lb_gb", "Glute bridge", 3, "12–15", 10.0, 60, "glute_bridge", "Butt_Lift_Bridge"),
            t("lb_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
            t("lb_plank", "Forearm plank", 3, "30–45 s", 0.0, 45, "plank", "Plank"),
        ), "B",
    ),
    Template(
        "push", "Push", listOf(
            t("pu_bp", "Flat bench press", 4, "6–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press"),
            t("pu_ip", "Incline press", 3, "8–10", 8.0, 90, "incline_press", "Incline_Dumbbell_Press"),
            t("pu_sp", "Seated shoulder press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Dumbbell_Shoulder_Press"),
            t("pu_lr", "Lateral raise", 3, "12–15", 4.0, 45, "lateral_raise", "Side_Lateral_Raise", group = "pu_ss"),
            t("pu_kb", "Triceps kickback", 3, "10–12", 4.0, 45, "triceps_kickback", "Tricep_Dumbbell_Kickback", group = "pu_ss"),
        ), "A",
    ),
    Template(
        "pull", "Pull", listOf(
            t("pl_row", "One-arm row", 4, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row"),
            t("pl_ir", "Chest-supported incline row", 3, "10–12", 8.0, 60, "incline_row", "Dumbbell_Incline_Row"),
            t("pl_po", "Dumbbell pullover", 3, "10–12", 8.0, 60, "pullover", "Bent-Arm_Dumbbell_Pullover"),
            t("pl_sh", "Dumbbell shrug", 3, "12–15", 10.0, 45, "shrug", "Dumbbell_Shrug"),
            t("pl_hc", "Hammer curl", 3, "10–12", 6.0, 45, "hammer_curl", "Hammer_Curls", group = "pl_ss"),
            t("pl_cc", "Concentration curl", 3, "10–12", 5.0, 45, "concentration_curl", "Concentration_Curls", group = "pl_ss"),
        ), "B",
    ),
    Template(
        "legs", "Legs", listOf(
            t("lg_gs", "Goblet squat", 4, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat"),
            t("lg_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("lg_su", "Dumbbell step-up", 3, "10 / leg", 6.0, 60, "step_up", "Dumbbell_Step_Ups"),
            t("lg_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
            t("lg_lr", "Lying leg raise", 3, "12–15", 0.0, 45, "lying_leg_raise", "Flat_Bench_Lying_Leg_Raise"),
        ), "B",
    ),
    Template(
        "full", "Full body", listOf(
            t("fb_gs", "Goblet squat", 3, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat"),
            t("fb_bp", "Flat bench press", 3, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press"),
            t("fb_row", "One-arm row", 3, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row"),
            t("fb_rdl", "Romanian deadlift", 3, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("fb_sp", "Standing press", 3, "8–12", 6.0, 60, "standing_press", "Standing_Dumbbell_Press"),
            t("fb_plank", "Forearm plank", 3, "30–45 s", 0.0, 45, "plank", "Plank"),
        ), "A",
    ),
)

/** Every plan lift that has an original to put back after a swap: the built-in A and B and the templates. */
val KNOWN_LIFTS: Map<String, Lift> by lazy { (BASE.values.flatten() + TEMPLATES.flatMap { it.lifts }).associateBy { it.id } }

/** Ways to split the week, for the guided setup. "ab" is the built-in plan with finishers. */
data class Program(val key: String, val name: String, val about: String, val templates: List<String>)

val PROGRAMS = listOf(
    Program("ab", "Classic A / B", "Two full workouts with supersets and an 8-minute finisher", emptyList()),
    Program("ul", "Upper / Lower", "Upper body one day, legs and core the next", listOf("upper", "lower")),
    Program("ppl", "Push / Pull / Legs", "Three focused workouts", listOf("push", "pull", "legs")),
    Program("full", "Full body", "One workout that hits everything", listOf("full")),
    Program("empty", "I'll build my own", "Start with no workouts", emptyList()),
)

/** A template as a saved workout with the letter [id]. */
fun planFrom(t: Template, id: String): WorkoutPlan = WorkoutPlan(id, t.name, t.lifts, warmup = true, finisher = t.finisher)

/**
 * Replaces the workouts with a program, and either fixes them to [days] (1 = Monday … 7 = Sunday, rotating through
 * the workouts) or, with no days, rotates every day.
 */
fun applyProgram(w: WorkoutState, key: String, days: List<Int>?): WorkoutState {
    val plans = when (key) {
        "ab" -> plansOf(WorkoutState())
        "empty" -> emptyList()
        else -> PROGRAMS.first { it.key == key }.templates.mapIndexed { i, k -> planFrom(TEMPLATES.first { it.key == k }, ('A' + i).toString()) }
    }
    val schedule = if (days.isNullOrEmpty() || plans.isEmpty()) emptyMap() else days.sorted().mapIndexed { i, d -> d to plans[i % plans.size].id }.toMap()
    return w.copy(
        plans = plans, swaps = emptyMap(), custom = emptyMap(), progress = emptyMap(),
        letter = plans.firstOrNull()?.id ?: "A", due = null, picked = null, pickedDay = null,
        scheduleOn = !days.isNullOrEmpty(), schedule = schedule,
    )
}

/** Adds a ready-made workout under the next free letter. */
fun addTemplate(w: WorkoutState, key: String): Pair<WorkoutState, String> {
    val m = materialize(w)
    val id = nextLetter(m)
    return m.copy(plans = m.plans!! + planFrom(TEMPLATES.first { it.key == key }, id)) to id
}

/** Warm-up moves to choose from in a workout's warm-up. */
val WARM_MOVES = listOf(
    Warm("wu1", "Jumping jacks", "60 sec", "jumping_jacks", "Jumping_Jacks"),
    Warm("wu2", "Arm circles", "30 sec", "arm_circles", "Arm_Circles"),
    Warm("wu3", "Bodyweight squats", "15 reps", "bodyweight_squat", "Bodyweight_Squat"),
    Warm("wu4", "Hip hinges", "10 reps", "hip_hinge"),
    Warm("wu5", "Push-ups", "10 reps", "push_up", "Pushups"),
    Warm("wu6", "Mountain climbers", "30 sec", "mountain_climber", "Mountain_Climbers"),
    Warm("wu7", "Walking lunges", "10 / leg", "lunge", "Bodyweight_Walking_Lunge"),
    Warm("wu8", "Glute bridges", "15 reps", "glute_bridge", "Butt_Lift_Bridge"),
    Warm("wu9", "Plank", "30 sec", "plank", "Plank"),
    Warm("wu10", "Calf raises", "20 reps", "calf_raise", "Calf_Raise_On_A_Dumbbell"),
)
