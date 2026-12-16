"""Gives every exercise in the library an animation: a base motion (anims.py, moves.py) plus the equipment it uses.

Writes app/src/main/assets/anims.json (motions and their equipment variants) and the "a" field of exercises.json.
Run from the repo root: python3 tools/library.py
"""
import json, os, re, sys
from collections import Counter

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import anims  # noqa: E402
import moves  # noqa: E402,F401
from build_exercises import ANIMS as HAND_MADE  # noqa: E402

A = anims.A
ASSETS = os.path.join(HERE, "..", "app", "src", "main", "assets")

# Motions whose hands hold nothing loose: whatever the library lists as equipment, nothing is drawn in the hands.
FREE_HANDS = {
    "pull_up", "hanging_leg_raise", "hanging_knee_raise", "muscle_up", "dip", "bench_dip", "push_up", "inverted_row", "handstand_push_up",
    "plank", "side_plank", "mountain_climber", "burpee", "run", "walk", "high_knees", "leg_press", "leg_extension", "leg_curl_seated",
    "leg_curl_lying", "back_extension", "reverse_hyper", "nordic_curl", "glute_kickback", "bike", "rowing_machine", "elliptical",
    "stair_climb", "swim", "rope_climb", "sled_push", "tire_flip", "box_jump", "tuck_jump", "star_jump", "lateral_hop", "bound",
    "split_jump", "leg_abduction", "flutter_kicks", "bicycle_crunch", "dead_bug", "reverse_crunch", "v_up", "jumping_jacks",
    "arm_circles", "hip_circles", "ankle_circles", "shoulder_rolls", "neck_nod", "roll_legs", "roll_back", "balance", "superman",
    "inchworm", "jump_rope", "shadow_boxing", "lying_leg_raise", "glute_bridge", "hip_hinge", "mountain_climber", "chest_squeeze",
    "hack_squat", "seated_calf_raise", "dead_hang", "stretch_toe_touch",
} | {k for k in A if k.startswith("stretch_")}

# Where a cable or band runs to, by motion. Default: low, in front.
ANCHOR = {
    "triceps_pushdown": [62, -4], "face_pull": [96, 18], "lat_pulldown": [48, -6], "seated_row": [96, 74], "machine_row": [96, 44],
    "straight_arm_pulldown": [86, -6], "cable_crunch": [56, -6], "woodchop": [92, -4], "pallof_press": [8, 34], "rear_delt_row": [92, 60],
    "overhead_triceps_extension": [20, 88], "high_pull": [56, 91], "upright_row": [56, 91], "biceps_curl": [62, 91], "hammer_curl": [62, 91],
    "lateral_raise": [50, 91], "front_raise": [56, 91], "shrug": [50, 91], "romanian_deadlift": [8, 90], "deadlift": [56, 91],
    "back_squat": [50, 91], "standing_press": [50, 91], "seated_shoulder_press": [46, 91], "bench_press": [54, 91], "fly": [30, 91],
    "lying_curl": [96, 10], "preacher_curl": [80, 91], "triceps_kickback": [20, 74], "calf_raise": [50, 91], "chest_press_machine": [8, 40],
    "side_bend_cable": [66, -6], "external_rotation": [8, 40], "leg_abduction": [20, 90], "glute_kickback": [96, 88], "high_knees": [10, 88],
    "reverse_fly": None, "crunch": [10, 70], "reverse_crunch": [96, 40], "sit_up": [96, 88], "russian_twist": [8, 60], "good_morning": [50, 91],
}

# Ordered rules: the first pattern that matches the lower-case name decides the motion.
RULES = [
    # Foam rolling and stretches are decided first (see stretch() for the rest of the stretching category).
    (r"smr|foam roll", "ROLL"),
    (r"air bike|bicycle crunch", "bicycle_crunch"),
    (r"swim|kickboard", "swim"),
    (r"aqua jogging|running|jogging|wind sprint|sprint drill|bench sprint|lunge sprint", "run"),
    (r"walking, treadmill|trail running", "walk"),
    (r"bicycl|bike|recumbent", "bike"),
    (r"elliptical", "elliptical"),
    (r"stairmaster|step mill|power stairs", "stair_climb"),
    (r"rowing", "rowing_machine"),
    (r"rope jumping|jump rope", "jump_rope"),
    (r"shadow boxing|heavy bag|kneeling arm drill", "shadow_boxing"),
    (r"skating|carioca|side to side box shuffle|side hop-sprint", "lateral_hop"),
    (r"burpee", "burpee"),
    (r"battling ropes", "battle_ropes"),
    (r"atlas stone|keg load|sandbag load", "stone_load"),
    (r"tire flip", "tire_flip"),
    (r"sledgehammer", "slam"),
    (r"sled push|prowler|bear crawl sled", "sled_push"),
    (r"sled drag|backward drag|forward drag|sled overhead backward walk", "sled_drag"),
    (r"yoke walk", "yoke_walk"),
    (r"farmer|rickshaw carry|conan", "farmer_walk"),
    (r"rope climb|london bridges", "rope_climb"),
    (r"turkish get-up", "turkish_get_up"),
    (r"halo", "halo"),
    (r"windmill", "windmill"),
    (r"thruster", "thruster"),
    # Olympic lifts
    (r"kneeling.*high pulley row", "lat_pulldown"),
    (r"curl on high pulley", "lying_curl"),
    (r"frankenstein|front squat|front barbell squat|zercher", "front_squat"),
    (r"clean and jerk|clean and press|log lift|circus bell", "clean_and_jerk"),
    (r"snatch balance|heaving snatch|overhead.*squat", "overhead_squat"),
    (r"jerk dip|push press|power jerk", "push_press"),
    (r"jerk", "split_jerk"),
    (r"snatch shrug|clean shrug|high pull(?!ey)", "high_pull"),
    (r"snatch pull|clean pull|snatch deadlift|clean deadlift", "deadlift"),
    (r"kettlebell.*snatch|snatch.*kettlebell|double kettlebell snatch", "kb_snatch"),
    (r"hang snatch|muscle snatch", "hang_snatch"),
    (r"snatch", "snatch"),
    (r"kettlebell.*clean|dead clean|bottoms-up clean|open palm.*clean", "kb_clean"),
    (r"hang clean|hang power clean|dumbbell clean", "hang_clean"),
    (r"clean|rack delivery", "clean"),
    # Legs
    (r"shoulder shrug|shrug", "shrug"),
    (r"calf press|calf press on the leg press", "leg_press"),
    (r"seated.*calf|calf.*seated", "seated_calf_raise"),
    (r"calf|donkey", "calf_raise"),
    (r"leg press", "leg_press"),
    (r"hack squat|^machine squat|lying machine squat", "hack_squat"),
    (r"leg extension", "leg_extension"),
    (r"seated (band )?(leg|hamstring) curl|seated leg curl", "leg_curl_seated"),
    (r"ball leg curl", "glute_bridge"),
    (r"leg curl|hamstring slides|prone manual hamstring", "leg_curl_lying"),
    (r"glute ham|glute-ham|nordic", "nordic_curl"),
    (r"reverse hyper", "reverse_hyper"),
    (r"hyperextension|back extension", "back_extension"),
    (r"good morning", "good_morning"),
    (r"pull through", "romanian_deadlift"),
    (r"one-legged deadlift|single.leg deadlift|one leg deadlift", "single_leg_deadlift"),
    (r"romanian|stiff.leg|stiff legs", "romanian_deadlift"),
    (r"rack pull", "rack_pull"),
    (r"deadlift", "deadlift"),
    (r"hip thrust", "hip_thrust"),
    (r"knee/hip raise", "hanging_knee_raise"),
    (r"side bridge", "side_plank"),
    (r"bent-knee hip raise|smith machine hip raise", "reverse_crunch"),
    (r"glute bridge|hip raise|hip lift|bridge|butt lift|butt-ups|pelvic tilt", "glute_bridge"),
    (r"glute kickback|one-legged cable kickback|hip extension with bands|leg lift|rear leg raises|downward facing balance", "glute_kickback"),
    (r"abduct|adduct|monster walk|side leg raise|thigh abductor|thigh adductor|hip adduction", "leg_abduction"),
    (r"hip flexion|step-up with knee raise", "high_knees"),
    (r"side split squat|side lunge|lateral lunge", "side_lunge"),
    (r"split squat|bulgarian", "bulgarian_split_squat"),
    (r"lunge", "lunge"),
    (r"step.?up", "step_up"),
    (r"pistol|one leg barbell squat|single-leg high box squat", "pistol_squat"),
    (r"box squat|squat to a bench|chair squat", "box_squat"),
    (r"sumo|plie|wide stance barbell squat|jefferson", "sumo_squat"),
    (r"goblet", "goblet_squat"),
    (r"kneeling (jump )?squat", "jump_squat"),
    # Pushes
    (r"handstand", "handstand_push_up"),
    (r"push up to side plank", "side_plank"),
    (r"push-?ups?|pushups|push ups", "push_up"),
    (r"bench dip|weighted bench dip|body tricep press", "bench_dip"),
    (r"dip", "dip"),
    (r"floor press", "floor_press"),
    (r"incline.*(bench press|chest press|smith|press)$|smith machine incline", "incline_press"),
    (r"decline.*(bench press|press|smith)|decline smith", "decline_press"),
    (r"smith machine (close-grip )?bench", "bench_press"),
    (r"leverage.*chest press|machine bench press|cable chest press|chest press", "chest_press_machine"),
    (r"bench press|board press|pin press|chain press|guillotine|jm press|neck press|reverse triceps bench|close-grip ez-bar press|smith machine (close-grip )?bench", "bench_press"),
    (r"reverse fly|reverse flye|rear delt fly|back flyes|reverse machine fly|band pull apart|rear lateral|rear delt raise|bent over.*lateral|bent-over rear delt|sled reverse flye", "reverse_fly"),
    (r"low cable crossover|cable crossover|cross over|single-arm cable crossover|cable iron cross", "cable_crossover"),
    (r"butterfly|pec deck|bodyweight flyes", "pec_deck"),
    (r"fly|flye|around the worlds", "fly"),
    (r"pullover", "pullover"),
    (r"landmine 180", "russian_twist"),
    (r"landmine|linear jammer", "landmine_press"),
    (r"one-arm.*(press|military)|para press|bent press|single.*press|alternating.*press|see-?saw|alternating cable shoulder press|palm-in one-arm", "one_arm_press"),
    (r"seated.*(press|military)|machine shoulder|leverage shoulder|smith machine overhead|arnold|cable shoulder press", "seated_shoulder_press"),
    (r"shoulder press|military press|overhead press|press behind|bradford|rocky presses|anti-gravity|cuban press|palms-in dumbbell press|dumbbell press|kettlebell press|shoulder press - with bands", "standing_press"),
    (r"external rotation|internal rotation", "external_rotation"),
    (r"^(single )?dumbbell raise$", "lateral_raise"),
    (r"lateral raise|side lateral|deltoid raise|laterals|scaption|lateral$|iron cross|power partials|crucifix|side laterals", "lateral_raise"),
    (r"front.*raise|plate raise|straight raises|raise over head|front delt raise|car drivers|shoulder raise", "front_raise"),
    (r"upright.*\brow|upright row", "upright_row"),
    (r"shrug", "shrug"),
    (r"face pull|rope rear-delt rows|\brow to neck", "face_pull"),
    (r"rear delt row", "rear_delt_row"),
    (r"tate press|skull|lying.*triceps|triceps.*lying|lying close-grip|decline.*triceps|incline.*triceps extension|lying triceps press|decline close-grip", "skull_crusher"),
    (r"pushdown|push-down|incline pushdown", "triceps_pushdown"),
    (r"kickback|bent-over.*triceps|bent-over one-arm dumbbell triceps", "triceps_kickback"),
    (r"triceps|tricep", "overhead_triceps_extension"),
    # Arms
    (r"preacher|spider curl", "preacher_curl"),
    (r"concentration", "concentration_curl"),
    (r"incline.*curl|curls lying against an incline|prone incline curl|over incline bench", "incline_curl"),
    (r"lying.*curl|curl on high pulley|lying supine", "lying_curl"),
    (r"wrist roller", "wrist_roller"),
    (r"wrist|finger curl|pronation|supination", "wrist_curl"),
    (r"plate pinch|hand squeeze", "static_hold"),
    (r"hammer", "hammer_curl"),
    (r"curl", "biceps_curl"),
    # Pulls
    (r"muscle up", "muscle_up"),
    (r"gorilla chin|knee/hip raise|hanging knee", "hanging_knee_raise"),
    (r"body-up|bodyweight flyes", "push_up"),
    (r"hanging leg raise|hanging pike", "hanging_leg_raise"),
    (r"pull-?ups?|pullups|pull ups|\bchin(s|-up|ups)?\b|one handed hang", "pull_up"),
    (r"straight-arm pulldown|straight arm pulldown|rope straight-arm", "straight_arm_pulldown"),
    (r"pulldown|pull down|lat pull|kneeling.*high pulley row", "lat_pulldown"),
    (r"inverted row|suspended row|bodyweight mid row", "inverted_row"),
    (r"leverage.*\brow|iso row|high row|machine row|lying t-bar", "machine_row"),
    (r"seated.*\brows?\b|cable rows?\b|shotgun row|pulley rows|sled row", "seated_row"),
    (r"incline bench pull|lying.*\brow\b|chest.supported", "incline_row"),
    (r"renegade row", "push_up"),
    (r"one-arm.*\brow|one arm.*\brow|kettlebell row|single.*\brow", "one_arm_row"),
    (r"\brows?\b", "bent_over_row"),
    # Core
    (r"ab roll|rollout|roller|fallout", "ab_rollout"),
    (r"leg raise|leg lift", "lying_leg_raise"),
    (r"flutter|scissor kick", "flutter_kicks"),
    (r"elbow to knee|cross-body crunch", "bicycle_crunch"),
    (r"dead bug", "dead_bug"),
    (r"v-up|jackknife|v up", "v_up"),
    (r"reverse crunch|pull-in|tucks|tuck crunch|cocoons|bottoms up|leg tucks", "reverse_crunch"),
    (r"cable.*crunch|rope crunch|kneeling.*crunch|crunch machine|cable seated crunch", "cable_crunch"),
    (r"sit-?ups?|sit up|otis|janda|heel touchers|toe touchers|weighted crunches", "sit_up"),
    (r"crunch", "crunch"),
    (r"russian twist|plate twist|barbell twist|torso rotation|full twist", "russian_twist"),
    (r"(pulley|cable).*side bend", "side_bend_cable"),
    (r"side bend", "side_bend"),
    (r"wood chop|cable lift|judo flip|spell caster|figure 8|pass between|pirate ships|lunge pass through", "woodchop"),
    (r"pallof", "pallof_press"),
    (r"side bridge|side plank", "side_plank"),
    (r"plank|isometric wipers|spider crawl", "plank"),
    (r"mountain climber|groiners", "mountain_climber"),
    (r"superman|locust", "superman"),
    (r"inchworm", "inchworm"),
    # Plyometrics
    (r"box jump|box skip|bench jump|depth jump|drop push|lateral box jump|seated box jump|depth jump leap", "box_jump"),
    (r"tuck jump", "tuck_jump"),
    (r"star jump|jumping jack", "star_jump"),
    (r"split jump|scissors jump|stride jump", "split_jump"),
    (r"bound", "bound"),
    (r"lateral|cone hops|hurdle hops|lateral hop", "lateral_hop"),
    (r"slam|overhead throw|scoop throw|backward medicine ball|catch and overhead|sledgehammer", "slam"),
    (r"chest pass|chest push|chest throw|return push|heavy bag thrust", "chest_pass"),
    (r"swing", "dumbbell_swing"),
    (r"jump|leap|hops|hop progression|frog hops", "jump_squat"),
    (r"butt kick|skipping|claw|acceleration|start technique|push-off", "run"),
    # Odds and ends
    (r"balance board", "balance"),
    (r"svend|plate press", "svend_press"),
    (r"chest squeeze|isometric chest", "chest_squeeze"),
    (r"neck", "neck_nod"),
    (r"stomach vacuum", "static_hold"),
    (r"squat", "SQUAT"),
]

STRETCH = [
    (r"ankle circles", "ankle_circles"),
    (r"knee circles|hip circles", "hip_circles"),
    (r"shoulder circles|shoulder raise", "shoulder_rolls"),
    (r"elbow circles|wrist circles|round the world", "arm_circles"),
    (r"chin to chest|looking at ceiling", "neck_nod"),
    (r"neck", "stretch_neck"),
    (r"seated calf|seated hamstring and calf", "stretch_seated_reach"),
    (r"calf|soleus|achilles|gastrocnemius|peroneal|tibialis|foot", "stretch_calf_wall"),
    (r"lying prone quad|on your side quad|on-your-back quad|all fours quad|one half locust", "stretch_quad_prone"),
    (r"hip flexor|kneeling hip|intermediate hip flexor", "stretch_hip_flexor"),
    (r"quad|dancer", "stretch_quad"),
    (r"runner|world's greatest|crossover reverse lunge", "stretch_lunge_twist"),
    (r"lying hamstring|leg-up hamstring|90/90|upper back-leg grab", "stretch_lying_leg"),
    (r"seated (floor )?hamstring|straddle|chair leg|hamstring stretch", "stretch_seated_reach"),
    (r"toe touch|standing hamstring", "stretch_toe_touch"),
    (r"groin|adductor|butterfly", "stretch_butterfly"),
    (r"lying crossover|spinal|twist|knee across|iron crosses|windmills", "stretch_twist"),
    (r"seated glute|glute|piriformis|ankle on the knee|knee to chest|hug knees|it band|lower back curl", "stretch_knee_chest"),
    (r"chest|elbows back|pec|front deltoid|biceps|chair upper body", "stretch_chest"),
    (r"tricep", "stretch_triceps"),
    (r"lateral stretch|side stretch|overhead stretch|seated overhead", "stretch_side"),
    (r"standing pelvic tilt", "hip_circles"),
    (r"lat|one arm against wall|side-lying floor|one handed hang|dynamic back", "stretch_wall_lat"),
    (r"seated", "stretch_seated_reach"),
    (r"upward stretch", "stretch_overhead"),
    (r"shoulder|side wrist pull|upper back|middle back", "stretch_cross_arm"),
    (r"child|hug a ball|pyramid|chair lower back|forearm", "stretch_child"),
    (r"cat stretch|cat-cow", "stretch_cat_cow"),
    (r"front leg raises|rear leg raises|side leg raises", "LEGRAISE"),
]

BY_MUSCLE = {
    "quadriceps": "bodyweight_squat", "hamstrings": "romanian_deadlift", "glutes": "glute_bridge", "chest": "bench_press",
    "shoulders": "standing_press", "triceps": "overhead_triceps_extension", "biceps": "biceps_curl", "lats": "lat_pulldown",
    "middle back": "bent_over_row", "lower back": "back_extension", "abdominals": "crunch", "calves": "calf_raise", "forearms": "wrist_curl",
    "traps": "shrug", "adductors": "leg_abduction", "abductors": "leg_abduction", "neck": "neck_nod",
}
STRETCH_BY_MUSCLE = {
    "hamstrings": "stretch_toe_touch", "quadriceps": "stretch_quad", "calves": "stretch_calf_wall", "chest": "stretch_chest",
    "shoulders": "stretch_cross_arm", "lats": "stretch_wall_lat", "lower back": "stretch_child", "middle back": "stretch_cat_cow",
    "abdominals": "stretch_side", "glutes": "stretch_knee_chest", "adductors": "stretch_butterfly", "abductors": "stretch_side",
    "neck": "stretch_neck", "triceps": "stretch_triceps", "biceps": "stretch_chest", "forearms": "stretch_child", "traps": "stretch_neck",
}

EQ = {"barbell": "bb", "e-z curl bar": "ez", "dumbbell": "db", "kettlebells": "kb", "cable": "cable", "bands": "band",
      "machine": "machine", "medicine ball": "mb", "exercise ball": "none", "foam roll": "none", "body only": "none"}


def motion_for(e):
    n = e["n"].lower()
    if e["n"] in HAND_MADE:
        return HAND_MADE[e["n"]], "hand-made"
    if re.search(r"smr|foam roll", n) or e["eq"] == "foam roll":
        return ("roll_back" if e["pm"] and e["pm"][0] in ("lats", "middle back", "lower back", "neck") else "roll_legs"), "rule"
    if e["cat"] == "stretching":
        for rx, m in STRETCH:
            if re.search(rx, n):
                if m == "LEGRAISE":
                    return ("leg_abduction" if "side" in n else "glute_kickback" if "rear" in n else "high_knees"), "stretch rule"
                return m, "stretch rule"
    for rx, m in RULES:
        if re.search(rx, n):
            if m == "ROLL":
                return ("roll_back" if e["pm"] and e["pm"][0] in ("lats", "middle back", "lower back", "neck") else "roll_legs"), "rule"
            if m == "SQUAT":
                return {"bb": "back_squat", "db": "dumbbell_squat", "kb": "goblet_squat", "machine": "back_squat", "band": "back_squat"}.get(EQ.get(e["eq"], ""), "back_squat" if "barbell" in n or "smith" in n else "bodyweight_squat"), "rule"
            return m, "rule"
    if e["cat"] == "stretching":
        return STRETCH_BY_MUSCLE.get((e["pm"] or ["?"])[0], "stretch_side"), "muscle (stretch)"
    return BY_MUSCLE.get((e["pm"] or ["?"])[0], "standing_press"), "muscle"


def equipment(e, m):
    """What's drawn in the hands for exercise e doing motion m."""
    n = e["n"].lower()
    if m in FREE_HANDS:
        return "none"
    if m == "stone_load":
        return "stone"
    if m == "sled_drag":
        return "strap"
    if m == "battle_ropes":
        return "rope"
    if m == "ab_rollout":
        return "bb" if "barbell" in n else "wheel"
    if re.search(r"medicine ball|ball slam|weighted crunches", n) or m in ("slam", "chest_pass") and e["eq"] in ("medicine ball", "other"):
        return "mb"
    if re.search(r"plate|car drivers", n) and "movers" not in n:
        return "plate"
    if "kettlebell" in n:
        return "kb"
    if re.search(r"smith|barbell|bar curl|chains|axle|log lift|t-bar|long bar|landmine|jammer|trap bar", n):
        return "bb"
    if re.search(r"\bez\b|e-z|ez-bar", n):
        return "ez"
    if re.search(r"band", n):
        return "band"
    if re.search(r"cable|pulley|rope attachment|v-bar", n):
        return "cable"
    if re.search(r"dumbbell", n):
        return "db"
    eq = EQ.get(e["eq"])
    if eq:
        return eq
    # "other": guess from the motion
    if m in ("sled_drag",):
        return "strap"
    return "none" if A[m].get("db") == "none" else "db"


def natural(m):
    return "none" if A[m].get("db") == "none" else "db"


def variant_key(m, eq, n):
    if eq == natural(m):
        return m, None
    suffix = ""
    anchor = ANCHOR.get(m, [92, 88])
    extra = {}
    if m == "cable_crossover":
        low = "low" in n
        extra = {"anchor": [4, 88] if low else [4, 2], "anchor2": [96, 88] if low else [96, 2]}
        suffix = "lo" if low else ""
    elif eq in ("cable", "band", "rope"):
        if m == "reverse_fly" or (m in ANCHOR and anchor is None):
            extra = {"anchor": None}
        elif eq == "band" and m not in ANCHOR:
            extra = {"anchor": [52, 91]}
        else:
            extra = {"anchor": anchor}
        if m == "battle_ropes":
            extra = {"anchor": [98, 86]}
    if m == "sled_drag":
        extra = {"anchor": [86, 84]}
    if eq in ("plate", "mb", "stone") and not A[m].get("goblet"):
        extra = dict(extra or {}, pair=True)
    return f"{m}@{eq}{suffix}", extra


def build():
    for m in FREE_HANDS:
        if m in A:
            A[m]["db"] = "none"
            A[m]["goblet"] = False
    ex = json.load(open(os.path.join(ASSETS, "exercises.json")))
    variants = {}
    how = Counter()
    report = []
    for e in ex:
        m, why = motion_for(e)
        assert m in A, (e["n"], m)
        eq = equipment(e, m)
        key, extra = variant_key(m, eq, e["n"].lower())
        if key != m and key not in variants:
            variants[key] = {"key": key, "base": m, "eq": eq, **(extra or {})}
        e["a"] = key
        how[why] += 1
        report.append((e["n"], e["eq"], e["cat"], key, why))
    # Default muscles to light: those of the first exercise that uses the animation.
    first = {}
    for e in ex:
        first.setdefault(e["a"], e["pm"])
    import solid
    for k, a in list(A.items()) + list(variants.items()):
        pm = first.get(k) or next((first[v] for v in first if v.split("@")[0] == k), [])
        a["lit"] = solid.lit_for(pm)
    out = list(A.values()) + list(variants.values())
    json.dump(out, open(os.path.join(ASSETS, "anims.json"), "w"), separators=(",", ":"))
    json.dump(ex, open(os.path.join(ASSETS, "exercises.json"), "w"), ensure_ascii=False, separators=(",", ":"))
    json.dump(report, open("/tmp/library_report.json", "w"))
    print(len(A), "motions,", len(variants), "equipment variants,", len(ex), "exercises:", dict(how))
    return report


if __name__ == "__main__":
    build()
