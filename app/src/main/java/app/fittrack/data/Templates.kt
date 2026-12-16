package app.fittrack.data

/**
 * Ready-made workouts and plans for the guided setup and the Plan page.
 * Lift ids start with "t_" and are unique across all templates, so a swapped exercise can always be put back.
 */
private fun t(id: String, name: String, sets: Int, reps: String, kg: Double, rest: Int, anim: String, ex: String, tip: String = "", group: String? = null) =
    Lift("t_$id", name, sets, reps, kg, rest = rest, tip = tip, anim = anim, ex = ex, group = group)

/** A bodyweight or core move that many workouts share. */
private class Move0(val name: String, val reps: String, val anim: String, val ex: String, val tip: String)

private val MOVES = mapOf(
    // Core
    "plank" to Move0("Forearm plank", "30–45 s", "plank", "Plank", "Elbows under the shoulders, squeeze your glutes, don't let the hips sag."),
    "deadbug" to Move0("Dead bug", "8 / side", "dead_bug", "Dead_Bug", "Low back pressed into the floor; reach the opposite arm and leg slowly."),
    "sideplank" to Move0("Side plank", "20–30 s / side", "side_plank", "Side_Bridge", "Elbow under the shoulder, body in one straight line, hips high."),
    "crunch" to Move0("Crunch", "15–20", "crunch", "Crunches", "Lift the shoulders, not the neck; breathe out on the way up."),
    "revcrunch" to Move0("Reverse crunch", "12–15", "reverse_crunch", "Reverse_Crunch", "Curl the hips off the floor, then lower them slowly."),
    "twist" to Move0("Russian twist", "10 / side", "russian_twist@none", "Russian_Twist", "Lean back a little and turn from the ribs, not the arms."),
    "bicycle" to Move0("Bicycle crunch", "10 / side", "bicycle_crunch", "Air_Bike", "Elbow toward the opposite knee, slow and controlled."),
    "legraise" to Move0("Lying leg raise", "10–15", "lying_leg_raise", "Flat_Bench_Lying_Leg_Raise", "Keep the low back down and lower the legs slowly."),
    "vup" to Move0("V-up", "8–12", "v_up", "Jackknife_Sit-Up", "Reach for your toes as the legs come up; lower with control."),
    "flutter" to Move0("Flutter kicks", "20–30 s", "flutter_kicks", "Flutter_Kicks", "Low back down, small quick kicks just off the floor."),
    "superman" to Move0("Superman", "10–12", "superman", "Superman", "Lift arms and legs together and hold for a second at the top."),
    "climber" to Move0("Mountain climbers", "30 s", "mountain_climber", "Mountain_Climbers", "Hands under the shoulders, drive the knees in fast, hips level."),
    "oblique" to Move0("Oblique crunch", "12 / side", "crunch", "Oblique_Crunches_-_On_The_Floor", "Bring your shoulder toward the opposite knee."),
    "pushside" to Move0("Push-up to side plank", "6 / side", "side_plank", "Push_Up_to_Side_Plank", "One push-up, then turn into a side plank; alternate sides."),
    // Bodyweight
    "squat" to Move0("Bodyweight squat", "15–20", "bodyweight_squat", "Bodyweight_Squat", "Sit back and down, chest up, knees over the toes."),
    "pushup" to Move0("Push-ups", "8–15", "push_up", "Pushups", "Body in one line; on your knees is fine until full ones feel easy."),
    "decline" to Move0("Decline push-up", "6–12", "push_up", "Decline_Push-Up", "Feet up on a chair or step, body straight."),
    "close" to Move0("Close-grip push-up", "8–12", "push_up", "Push-Ups_-_Close_Triceps_Position", "Hands under the shoulders, elbows brush your sides."),
    "lunge" to Move0("Walking lunge", "10 / leg", "lunge@none", "Bodyweight_Walking_Lunge", "Long step, back knee toward the floor, front knee over the ankle."),
    "split" to Move0("Split squat", "10 / leg", "bulgarian_split_squat@none", "Split_Squats", "Back foot on a chair or step, sink straight down."),
    "jumpsquat" to Move0("Jump squat", "10", "jump_squat", "Freehand_Jump_Squat", "Squat, jump, land softly and go straight into the next one."),
    "bridge" to Move0("Glute bridge", "15–20", "glute_bridge", "Butt_Lift_Bridge", "Drive through the heels, squeeze at the top."),
    "slbridge" to Move0("Single-leg glute bridge", "10 / leg", "glute_bridge", "Single_Leg_Glute_Bridge", "One foot down, the other leg straight; hips stay level."),
    "dips" to Move0("Chair dips", "8–15", "bench_dip", "Bench_Dips", "Hands on a sturdy chair, elbows straight back, shoulders down."),
    "kickback" to Move0("Glute kickback", "12 / leg", "glute_kickback", "Glute_Kickback", "On all fours, push the heel up to the ceiling without arching."),
    "burpee" to Move0("Burpees", "40 s", "burpee", "Burpees", "Squat, jump the feet back, chest to the floor, jump up."),
    "jacks" to Move0("Jumping jacks", "40 s", "jumping_jacks", "Jumping_Jacks", "Stay light on the balls of your feet."),
    "starjump" to Move0("Star jump", "40 s", "star_jump", "Star_Jump", "Jump up and open into a star, land softly."),
    "splitjump" to Move0("Split jump", "40 s", "split_jump", "Scissors_Jump", "Jump and switch legs in the air, land in a lunge."),
)

private fun m(key: String, p: String, sets: Int = 3, reps: String? = null, rest: Int = 45, group: String? = null): Lift {
    val mv = MOVES.getValue(key)
    return Lift("t_${p}_$key", mv.name, sets, reps ?: mv.reps, 0.0, rest = rest, tip = mv.tip, anim = mv.anim, ex = mv.ex, group = group)
}

/** Two core moves back to back, which every dumbbell workout ends with. */
private fun core(p: String, a: String, b: String, sets: Int = 3) = listOf(m(a, p, sets, group = "${p}_core"), m(b, p, sets, group = "${p}_core"))

/** A HIIT circuit: one round of 40-second moves after another, with a minute's rest after each round. */
private fun circuit(p: String, rounds: Int, vararg keys: String) = keys.map { m(it, p, rounds, "40 s", rest = 60, group = "${p}_circuit").copy(tip = "Go hard for 40 seconds, then straight on to the next move. " + MOVES.getValue(it).tip) }

/** [kit]: "db" needs dumbbells and a bench, "bw" needs nothing, "core" is core work with no equipment. */
data class Template(val key: String, val name: String, val lifts: List<Lift>, val finisher: String? = null, val kit: String = "db")

val TEMPLATES: List<Template> = listOf(
    // ---- Dumbbells and a bench ----
    Template(
        "full", "Full body A", listOf(
            t("fb_gs", "Goblet squat", 3, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat"),
            t("fb_bp", "Flat bench press", 3, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press"),
            t("fb_row", "One-arm row", 3, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row"),
            t("fb_rdl", "Romanian deadlift", 3, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("fb_sp", "Standing press", 3, "8–12", 6.0, 60, "standing_press", "Standing_Dumbbell_Press"),
        ) + core("fb", "plank", "deadbug"), "A",
    ),
    Template(
        "full_b", "Full body B", listOf(
            t("fbb_lu", "Dumbbell lunge", 3, "10 / leg", 6.0, 90, "lunge", "Dumbbell_Lunges", "Long step, back knee toward the floor."),
            t("fbb_ip", "Incline press", 3, "8–10", 8.0, 90, "incline_press", "Incline_Dumbbell_Press"),
            t("fbb_ir", "Chest-supported incline row", 3, "10–12", 8.0, 60, "incline_row", "Dumbbell_Incline_Row"),
            t("fbb_lr", "Lateral raise", 3, "12–15", 4.0, 45, "lateral_raise", "Side_Lateral_Raise"),
            t("fbb_cu", "Biceps curl", 3, "10–12", 6.0, 60, "biceps_curl", "Dumbbell_Bicep_Curl", group = "fbb_arms"),
            t("fbb_te", "Overhead triceps extension", 3, "10–12", 6.0, 60, "overhead_triceps_extension", "Standing_Dumbbell_Triceps_Extension", group = "fbb_arms"),
        ) + core("fbb", "twist", "sideplank"), "B",
    ),
    Template(
        "full_c", "Full body C", listOf(
            t("fbc_bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, 90, "bulgarian_split_squat", "Split_Squat_with_Dumbbells"),
            t("fbc_ap", "Arnold press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Arnold_Dumbbell_Press", "Start palms in, turn them out as you press."),
            t("fbc_bor", "Bent-over row", 3, "8–12", 10.0, 90, "bent_over_row", "Bent_Over_Two-Dumbbell_Row", "Flat back, pull both dumbbells to your hips."),
            t("fbc_gb", "Glute bridge", 3, "12–15", 10.0, 60, "glute_bridge", "Butt_Lift_Bridge", "Dumbbell on your hips, squeeze at the top."),
            t("fbc_fly", "Dumbbell fly", 3, "10–12", 6.0, 60, "fly", "Dumbbell_Flyes", "Soft elbows, open wide, hug back up."),
        ) + core("fbc", "revcrunch", "bicycle"), "A",
    ),
    Template(
        "beg_a", "Beginner A", listOf(
            t("bga_gs", "Goblet squat", 3, "10–12", 8.0, 90, "goblet_squat", "Goblet_Squat", "Chest up, sit down between your heels."),
            t("bga_bp", "Flat bench press", 3, "10–12", 8.0, 90, "bench_press", "Dumbbell_Bench_Press", "Lower to mid-chest, press up and slightly in."),
            t("bga_row", "One-arm row", 3, "10–12 / side", 8.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row", "Pull the elbow back to your hip."),
            t("bga_gb", "Glute bridge", 2, "12–15", 8.0, 60, "glute_bridge", "Butt_Lift_Bridge"),
        ) + listOf(m("deadbug", "bga", 2, group = "bga_core"), m("plank", "bga", 2, "20–30 s", group = "bga_core")),
    ),
    Template(
        "beg_b", "Beginner B", listOf(
            t("bgb_rdl", "Romanian deadlift", 3, "10–12", 8.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift", "Hips back, dumbbells close to your legs."),
            t("bgb_sp", "Seated shoulder press", 3, "10–12", 5.0, 60, "seated_shoulder_press", "Dumbbell_Shoulder_Press", "Ribs down, press without arching."),
            t("bgb_ir", "Chest-supported incline row", 3, "10–12", 6.0, 60, "incline_row", "Dumbbell_Incline_Row"),
            t("bgb_su", "Step-up", 2, "8 / leg", 4.0, 60, "step_up", "Dumbbell_Step_Ups", "Whole foot on the bench, push through the heel."),
        ) + listOf(m("crunch", "bgb", 2, group = "bgb_core"), m("sideplank", "bgb", 2, "15–20 s / side", group = "bgb_core")),
    ),
    Template(
        "upper", "Upper body", listOf(
            t("ub_bp", "Flat bench press", 4, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press", "Shoulder blades pinned, lower to mid-chest."),
            t("ub_row", "One-arm row", 4, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row", "Pull the elbow back to your hip."),
            t("ub_sp", "Seated shoulder press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Dumbbell_Shoulder_Press"),
            t("ub_lr", "Lateral raise", 3, "12–15", 4.0, 60, "lateral_raise", "Side_Lateral_Raise"),
            t("ub_cu", "Biceps curl", 3, "10–12", 6.0, 60, "biceps_curl", "Dumbbell_Bicep_Curl", group = "ub_arms"),
            t("ub_te", "Overhead triceps extension", 3, "10–12", 6.0, 60, "overhead_triceps_extension", "Standing_Dumbbell_Triceps_Extension", group = "ub_arms"),
        ) + core("ub", "deadbug", "sideplank"), "A",
    ),
    Template(
        "lower", "Lower body", listOf(
            t("lb_gs", "Goblet squat", 4, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat", "Chest up, sit down between your heels."),
            t("lb_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift", "Hips back, dumbbells close to your legs."),
            t("lb_bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, 60, "bulgarian_split_squat", "Split_Squat_with_Dumbbells"),
            t("lb_gb", "Glute bridge", 3, "12–15", 10.0, 60, "glute_bridge", "Butt_Lift_Bridge"),
            t("lb_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
        ) + core("lb", "plank", "revcrunch"), "B",
    ),
    Template(
        "upper_b", "Upper body B", listOf(
            t("ubb_ip", "Incline press", 4, "8–10", 8.0, 90, "incline_press", "Incline_Dumbbell_Press", "Bench at 30–45°, lower to the upper chest."),
            t("ubb_bor", "Bent-over row", 4, "8–12", 10.0, 90, "bent_over_row", "Bent_Over_Two-Dumbbell_Row", "Flat back, pull both dumbbells to your hips."),
            t("ubb_ap", "Arnold press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Arnold_Dumbbell_Press", "Start palms in, turn them out as you press."),
            t("ubb_rf", "Reverse fly", 3, "12–15", 4.0, 45, "reverse_fly", "Reverse_Flyes", "Chest on the incline bench or hinge over; lead with the elbows."),
            t("ubb_hc", "Hammer curl", 3, "10–12", 6.0, 60, "hammer_curl", "Hammer_Curls", group = "ubb_arms"),
            t("ubb_sc", "Skull crusher", 3, "10–12", 5.0, 60, "skull_crusher", "Lying_Dumbbell_Tricep_Extension", "Lower to your forehead, elbows in.", group = "ubb_arms"),
        ) + core("ubb", "crunch", "twist"),
    ),
    Template(
        "lower_b", "Lower body B", listOf(
            t("lbb_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("lbb_lu", "Dumbbell lunge", 3, "10 / leg", 6.0, 60, "lunge", "Dumbbell_Lunges", "Long step, back knee toward the floor."),
            t("lbb_su", "Step-up", 3, "10 / leg", 6.0, 60, "step_up", "Dumbbell_Step_Ups"),
            m("slbridge", "lbb"),
            t("lbb_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
        ) + core("lbb", "legraise", "bicycle"),
    ),
    Template(
        "push", "Push", listOf(
            t("pu_bp", "Flat bench press", 4, "6–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press"),
            t("pu_ip", "Incline press", 3, "8–10", 8.0, 90, "incline_press", "Incline_Dumbbell_Press"),
            t("pu_sp", "Seated shoulder press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Dumbbell_Shoulder_Press"),
            t("pu_lr", "Lateral raise", 3, "12–15", 4.0, 45, "lateral_raise", "Side_Lateral_Raise", group = "pu_ss"),
            t("pu_kb", "Triceps kickback", 3, "10–12", 4.0, 45, "triceps_kickback", "Tricep_Dumbbell_Kickback", group = "pu_ss"),
        ) + core("pu", "crunch", "twist"), "A",
    ),
    Template(
        "pull", "Pull", listOf(
            t("pl_row", "One-arm row", 4, "8–12 / side", 10.0, 60, "one_arm_row", "One-Arm_Dumbbell_Row"),
            t("pl_ir", "Chest-supported incline row", 3, "10–12", 8.0, 60, "incline_row", "Dumbbell_Incline_Row"),
            t("pl_po", "Dumbbell pullover", 3, "10–12", 8.0, 60, "pullover", "Bent-Arm_Dumbbell_Pullover"),
            t("pl_sh", "Dumbbell shrug", 3, "12–15", 10.0, 45, "shrug", "Dumbbell_Shrug"),
            t("pl_hc", "Hammer curl", 3, "10–12", 6.0, 45, "hammer_curl", "Hammer_Curls", group = "pl_ss"),
            t("pl_cc", "Concentration curl", 3, "10–12", 5.0, 45, "concentration_curl", "Concentration_Curls", group = "pl_ss"),
        ) + core("pl", "deadbug", "sideplank"), "B",
    ),
    Template(
        "legs", "Legs", listOf(
            t("lg_gs", "Goblet squat", 4, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat"),
            t("lg_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("lg_su", "Dumbbell step-up", 3, "10 / leg", 6.0, 60, "step_up", "Dumbbell_Step_Ups"),
            t("lg_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
            t("lg_lr", "Lying leg raise", 3, "12–15", 0.0, 45, "lying_leg_raise", "Flat_Bench_Lying_Leg_Raise", MOVES.getValue("legraise").tip, group = "lg_core"),
            m("bicycle", "lg", group = "lg_core"),
        ),
    ),
    Template(
        "chest", "Chest", listOf(
            t("ch_bp", "Flat bench press", 4, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press", "Shoulder blades pinned, lower to mid-chest."),
            t("ch_ip", "Incline press", 4, "8–10", 8.0, 90, "incline_press", "Incline_Dumbbell_Press"),
            t("ch_fly", "Dumbbell fly", 3, "10–12", 6.0, 60, "fly", "Dumbbell_Flyes", "Soft elbows, open wide, hug back up."),
            t("ch_ifly", "Incline fly", 3, "10–12", 5.0, 60, "fly", "Incline_Dumbbell_Flyes"),
            m("pushup", "ch", 2, "10–15", rest = 60),
        ) + core("ch", "crunch", "plank"),
    ),
    Template(
        "back", "Back", listOf(
            t("bk_row", "One-arm row", 4, "8–12 / side", 10.0, 90, "one_arm_row", "One-Arm_Dumbbell_Row", "Pull the elbow back to your hip."),
            t("bk_bor", "Bent-over row", 4, "8–10", 10.0, 90, "bent_over_row", "Bent_Over_Two-Dumbbell_Row", "Flat back, pull both dumbbells to your hips."),
            t("bk_ir", "Chest-supported incline row", 3, "10–12", 8.0, 60, "incline_row", "Dumbbell_Incline_Row"),
            t("bk_po", "Dumbbell pullover", 3, "10–12", 8.0, 60, "pullover", "Bent-Arm_Dumbbell_Pullover"),
            t("bk_sh", "Dumbbell shrug", 3, "12–15", 10.0, 45, "shrug", "Dumbbell_Shrug"),
        ) + core("bk", "superman", "deadbug"),
    ),
    Template(
        "shoulders", "Shoulders", listOf(
            t("sh_sp", "Seated shoulder press", 4, "8–10", 6.0, 90, "seated_shoulder_press", "Dumbbell_Shoulder_Press", "Ribs down, press without arching."),
            t("sh_ap", "Arnold press", 3, "8–12", 6.0, 60, "seated_shoulder_press", "Arnold_Dumbbell_Press", "Start palms in, turn them out as you press."),
            t("sh_lr", "Lateral raise", 4, "12–15", 4.0, 45, "lateral_raise", "Side_Lateral_Raise", "Lead with the elbows, stop at shoulder height."),
            t("sh_fr", "Front raise", 3, "10–12", 4.0, 45, "front_raise", "Front_Dumbbell_Raise"),
            t("sh_rf", "Reverse fly", 3, "12–15", 4.0, 45, "reverse_fly", "Reverse_Flyes"),
            t("sh_ur", "Upright row", 3, "10–12", 6.0, 60, "upright_row", "Standing_Dumbbell_Upright_Row", "Elbows lead, stop at chest height."),
        ) + core("sh", "twist", "sideplank"),
    ),
    Template(
        "arms", "Arms", listOf(
            t("ar_cu", "Biceps curl", 3, "10–12", 6.0, 60, "biceps_curl", "Dumbbell_Bicep_Curl", "Elbows pinned to your sides.", group = "ar_a"),
            t("ar_te", "Overhead triceps extension", 3, "10–12", 6.0, 60, "overhead_triceps_extension", "Standing_Dumbbell_Triceps_Extension", group = "ar_a"),
            t("ar_hc", "Hammer curl", 3, "10–12", 6.0, 60, "hammer_curl", "Hammer_Curls", group = "ar_b"),
            t("ar_sc", "Skull crusher", 3, "10–12", 5.0, 60, "skull_crusher", "Lying_Dumbbell_Tricep_Extension", "Lower to your forehead, elbows in.", group = "ar_b"),
            t("ar_ic", "Incline curl", 3, "10–12", 5.0, 60, "incline_curl", "Incline_Dumbbell_Curl", group = "ar_c"),
            t("ar_kb", "Triceps kickback", 3, "10–12", 4.0, 60, "triceps_kickback", "Tricep_Dumbbell_Kickback", group = "ar_c"),
            m("dips", "ar", 2, rest = 60),
        ) + core("ar", "revcrunch", "bicycle"),
    ),
    Template(
        "chestback", "Chest & back", listOf(
            t("cb_bp", "Flat bench press", 4, "8–10", 10.0, 90, "bench_press", "Dumbbell_Bench_Press", group = "cb_a"),
            t("cb_row", "One-arm row", 4, "8–12 / side", 10.0, 90, "one_arm_row", "One-Arm_Dumbbell_Row", group = "cb_a"),
            t("cb_ip", "Incline press", 3, "8–10", 8.0, 75, "incline_press", "Incline_Dumbbell_Press", group = "cb_b"),
            t("cb_ir", "Chest-supported incline row", 3, "10–12", 8.0, 75, "incline_row", "Dumbbell_Incline_Row", group = "cb_b"),
            t("cb_fly", "Dumbbell fly", 3, "10–12", 6.0, 60, "fly", "Dumbbell_Flyes", group = "cb_c"),
            t("cb_po", "Dumbbell pullover", 3, "10–12", 8.0, 60, "pullover", "Bent-Arm_Dumbbell_Pullover", group = "cb_c"),
        ) + core("cb", "plank", "deadbug"),
    ),
    Template(
        "shoulderarms", "Shoulders & arms", listOf(
            t("sa_sp", "Seated shoulder press", 4, "8–10", 6.0, 90, "seated_shoulder_press", "Dumbbell_Shoulder_Press"),
            t("sa_lr", "Lateral raise", 3, "12–15", 4.0, 45, "lateral_raise", "Side_Lateral_Raise", group = "sa_a"),
            t("sa_rf", "Reverse fly", 3, "12–15", 4.0, 45, "reverse_fly", "Reverse_Flyes", group = "sa_a"),
            t("sa_cu", "Biceps curl", 3, "10–12", 6.0, 60, "biceps_curl", "Dumbbell_Bicep_Curl", group = "sa_b"),
            t("sa_te", "Overhead triceps extension", 3, "10–12", 6.0, 60, "overhead_triceps_extension", "Standing_Dumbbell_Triceps_Extension", group = "sa_b"),
            t("sa_hc", "Hammer curl", 3, "10–12", 6.0, 60, "hammer_curl", "Hammer_Curls", group = "sa_c"),
            t("sa_kb", "Triceps kickback", 3, "10–12", 4.0, 60, "triceps_kickback", "Tricep_Dumbbell_Kickback", group = "sa_c"),
        ) + core("sa", "twist", "sideplank"),
    ),
    Template(
        "legscore", "Legs & core", listOf(
            t("lc_gs", "Goblet squat", 4, "8–10", 10.0, 90, "goblet_squat", "Goblet_Squat"),
            t("lc_rdl", "Romanian deadlift", 4, "8–10", 10.0, 90, "romanian_deadlift", "Stiff-Legged_Dumbbell_Deadlift"),
            t("lc_bss", "Bulgarian split squat", 3, "8–10 / leg", 6.0, 60, "bulgarian_split_squat", "Split_Squat_with_Dumbbells"),
            t("lc_calf", "Standing calf raise", 3, "15–20", 10.0, 45, "calf_raise", "Calf_Raise_On_A_Dumbbell"),
            m("legraise", "lc", group = "lc_core"),
            m("twist", "lc", group = "lc_core"),
            m("sideplank", "lc", group = "lc_core"),
        ),
    ),
    // ---- No equipment ----
    Template(
        "bw_a", "Bodyweight A", listOf(
            m("squat", "bwa", rest = 60), m("pushup", "bwa", rest = 60), m("lunge", "bwa", rest = 60), m("bridge", "bwa"), m("superman", "bwa"),
        ) + core("bwa", "plank", "deadbug"), kit = "bw",
    ),
    Template(
        "bw_b", "Bodyweight B", listOf(
            m("split", "bwb", rest = 60), m("decline", "bwb", rest = 60), m("slbridge", "bwb"), m("dips", "bwb", rest = 60), m("jumpsquat", "bwb", rest = 60),
        ) + core("bwb", "sideplank", "revcrunch"), kit = "bw",
    ),
    Template(
        "bw_up", "Bodyweight upper", listOf(
            m("pushup", "bwu", 4, rest = 60), m("decline", "bwu", rest = 60), m("close", "bwu", rest = 60), m("dips", "bwu", rest = 60), m("superman", "bwu"), m("pushside", "bwu"),
        ) + core("bwu", "plank", "climber"), kit = "bw",
    ),
    Template(
        "bw_low", "Bodyweight lower", listOf(
            m("squat", "bwl", 4, rest = 60), m("lunge", "bwl", rest = 60), m("split", "bwl", rest = 60), m("slbridge", "bwl", reps = "12 / leg"), m("kickback", "bwl"), m("jumpsquat", "bwl", rest = 60),
        ) + core("bwl", "flutter", "sideplank"), kit = "bw",
    ),
    Template("hiit_a", "HIIT: full body", circuit("hia", 4, "jacks", "jumpsquat", "pushup", "climber", "burpee"), kit = "bw"),
    Template("hiit_b", "HIIT: legs", circuit("hib", 4, "starjump", "jumpsquat", "lunge", "splitjump", "bridge"), kit = "bw"),
    Template("hiit_c", "HIIT: core", circuit("hic", 4, "climber", "bicycle", "plank", "flutter", "burpee"), kit = "bw"),
    // ---- Core, no equipment ----
    Template(
        "core_front", "Core: front", listOf(
            m("plank", "cf", reps = "30–60 s", group = "cf_a"), m("deadbug", "cf", reps = "10 / side", group = "cf_a"),
            m("revcrunch", "cf", group = "cf_b"), m("flutter", "cf", group = "cf_b"),
            m("climber", "cf", group = "cf_c"), m("superman", "cf", group = "cf_c"),
        ), kit = "core",
    ),
    Template(
        "core_sides", "Core: sides", listOf(
            m("sideplank", "cs", reps = "20–40 s / side", group = "cs_a"), m("twist", "cs", reps = "12 / side", group = "cs_a"),
            m("oblique", "cs", group = "cs_b"), m("bicycle", "cs", reps = "12 / side", group = "cs_b"),
            m("pushside", "cs"),
        ), kit = "core",
    ),
    Template(
        "core_abs", "Core: abs", listOf(
            m("crunch", "ca", group = "ca_a"), m("legraise", "ca", group = "ca_a"),
            m("vup", "ca", group = "ca_b"), m("revcrunch", "ca", group = "ca_b"),
            m("plank", "ca", 2, "45–60 s"),
        ), kit = "core",
    ),
    Template(
        "core_all", "Core: all-round", listOf(
            m("plank", "cx", reps = "30–60 s", group = "cx_a"), m("deadbug", "cx", group = "cx_a"),
            m("sideplank", "cx", group = "cx_b"), m("twist", "cx", group = "cx_b"),
            m("revcrunch", "cx", group = "cx_c"), m("superman", "cx", group = "cx_c"),
        ), kit = "core",
    ),
)

/** What each kind of plan needs, for the chips in the plan pickers. */
val KITS = listOf("db" to "Dumbbells", "bw" to "Bodyweight", "core" to "Core")

/** Every plan lift that has an original to put back after a swap: the built-in A and B and the templates. */
val KNOWN_LIFTS: Map<String, Lift> by lazy { (BASE.values.flatten() + TEMPLATES.flatMap { it.lifts }).associateBy { it.id } }

/**
 * A ready-made plan: its workouts ([templates], in order) and the training days it suggests (1 = Monday … 7 = Sunday).
 * "ab" is the built-in plan with finishers; "empty" starts with none.
 */
data class Program(val key: String, val name: String, val about: String, val templates: List<String>, val kit: String = "db", val days: List<Int> = listOf(1, 3, 5), val level: String = "")

val PROGRAMS = listOf(
    Program("ab", "Classic A / B", "Two full-body workouts with supersets, core and an 8-minute finisher", emptyList(), level = "All levels"),
    Program("beginner", "Beginner", "Two simple full-body workouts to learn the moves", listOf("beg_a", "beg_b"), days = listOf(1, 4), level = "New to lifting"),
    Program("full", "Full body A / B / C", "Three different full-body workouts", listOf("full", "full_b", "full_c"), level = "All levels"),
    Program("ul", "Upper / Lower", "Upper body, then legs, each twice a week", listOf("upper", "lower", "upper_b", "lower_b"), days = listOf(1, 2, 4, 5), level = "Intermediate"),
    Program("ppl", "Push / Pull / Legs", "Chest, shoulders and triceps; back and biceps; legs", listOf("push", "pull", "legs"), level = "All levels"),
    Program("ppl6", "Push / Pull / Legs × 2", "The same three workouts, each twice a week", listOf("push", "pull", "legs"), days = (1..6).toList(), level = "Advanced"),
    Program("split", "One muscle group a day", "Chest, back, shoulders, arms, legs", listOf("chest", "back", "shoulders", "arms", "legs"), days = (1..5).toList(), level = "Intermediate"),
    Program("pairs", "Chest & back · Shoulders & arms · Legs", "Opposite muscles paired as supersets", listOf("chestback", "shoulderarms", "legscore"), level = "Intermediate"),
    Program("bw", "Bodyweight full body", "Two full-body workouts with no equipment", listOf("bw_a", "bw_b"), kit = "bw", level = "Beginner"),
    Program("bwulc", "Bodyweight upper / lower / core", "Push-ups and dips, legs, then a core day", listOf("bw_up", "bw_low", "core_all"), kit = "bw", level = "All levels"),
    Program("hiit", "HIIT circuits", "Rounds of 40-second moves, about 25 minutes each", listOf("hiit_a", "hiit_b", "hiit_c"), kit = "bw", level = "Fit already"),
    Program("core", "Core strength", "Three short core workouts: front, sides and abs", listOf("core_front", "core_sides", "core_abs"), kit = "core", level = "All levels"),
    Program("empty", "I'll build my own", "Start with no workouts", emptyList(), kit = "", days = emptyList()),
)

/** A template as a saved workout with the letter [id]. */
fun planFrom(t: Template, id: String): WorkoutPlan = WorkoutPlan(id, t.name, t.lifts, warmup = true, finisher = t.finisher)

/** The workouts a program sets up, for showing before it's chosen. */
fun programPlans(key: String): List<WorkoutPlan> = when (key) {
    "ab" -> plansOf(WorkoutState())
    "empty" -> emptyList()
    else -> PROGRAMS.first { it.key == key }.templates.mapIndexed { i, k -> planFrom(TEMPLATES.first { it.key == k }, ('A' + i).toString()) }
}

/**
 * Replaces the workouts with a program, and either fixes them to [days] (1 = Monday … 7 = Sunday, rotating through
 * the workouts) or, with no days, rotates every day. Finished workouts stay in the history.
 */
fun applyProgram(w: WorkoutState, key: String, days: List<Int>?): WorkoutState {
    val plans = programPlans(key)
    val schedule = if (days.isNullOrEmpty() || plans.isEmpty()) emptyMap() else days.sorted().mapIndexed { i, d -> d to plans[i % plans.size].id }.toMap()
    return w.copy(
        plans = plans, swaps = emptyMap(), custom = emptyMap(), progress = emptyMap(),
        letter = plans.firstOrNull()?.id ?: "A", due = null, picked = null, pickedDay = null,
        scheduleOn = !days.isNullOrEmpty(), schedule = schedule, restEnd = null, setStart = null, finisherEnd = null,
    )
}

/** Adds a ready-made workout under the next free letter. */
fun addTemplate(w: WorkoutState, key: String): Pair<WorkoutState, String> {
    val m = materialize(w)
    val id = nextLetter(m)
    return m.copy(plans = m.plans!! + planFrom(TEMPLATES.first { it.key == key }, id)) to id
}

/** A bodyweight move that's done without added weight: no kg to show or step. */
fun isBodyweight(l: Lift): Boolean = l.kg <= 0 && (l.load ?: 0.0) <= 0

/** Reps that are really a time to hold or keep going, such as "30–45 s". */
fun isTimed(reps: String): Boolean = Regex("\\d\\s*(s|sec|secs|seconds)\\b").containsMatchIn(reps)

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
