"""Builds app/src/main/assets/exercises.json from free-exercise-db (public domain, github.com/yuhonas/free-exercise-db).

Usage: python3 build_exercises.py path/to/dist/exercises.json
Keeps the text fields only (no images) and links the exercises that have one of the app's animations.
"""
import json, os, sys

ANIMS = {
    'Goblet Squat': 'goblet_squat', 'Dumbbell Bench Press': 'bench_press', 'Dumbbell Bench Press with Neutral Grip': 'bench_press',
    'One Arm Dumbbell Bench Press': 'bench_press', 'Close-Grip Dumbbell Press': 'bench_press', 'Decline Dumbbell Bench Press': 'bench_press',
    'One-Arm Dumbbell Row': 'one_arm_row', 'Bent Over Two-Dumbbell Row': 'bent_over_row', 'Bent Over Two-Dumbbell Row With Palms In': 'bent_over_row',
    'Dumbbell Shoulder Press': 'seated_shoulder_press', 'Dumbbell One-Arm Shoulder Press': 'seated_shoulder_press', 'Arnold Dumbbell Press': 'seated_shoulder_press',
    'Standing Dumbbell Press': 'standing_press', 'Dumbbell Bicep Curl': 'biceps_curl', 'Dumbbell Alternate Bicep Curl': 'biceps_curl',
    'Hammer Curls': 'hammer_curl', 'Alternate Hammer Curl': 'hammer_curl', 'Cross Body Hammer Curl': 'hammer_curl',
    'Standing Dumbbell Triceps Extension': 'overhead_triceps_extension', 'Dumbbell One-Arm Triceps Extension': 'overhead_triceps_extension',
    'Romanian Deadlift': 'romanian_deadlift', 'Stiff-Legged Dumbbell Deadlift': 'romanian_deadlift',
    'Incline Dumbbell Press': 'incline_press', 'Hammer Grip Incline DB Bench Press': 'incline_press', 'Incline Dumbbell Bench With Palms Facing In': 'incline_press',
    'Dumbbell Incline Row': 'incline_row', 'Split Squat with Dumbbells': 'bulgarian_split_squat', 'Split Squats': 'bulgarian_split_squat',
    'Side Lateral Raise': 'lateral_raise', 'One-Arm Side Laterals': 'lateral_raise', 'Seated Side Lateral Raise': 'lateral_raise',
    'Lying Dumbbell Tricep Extension': 'skull_crusher', 'Decline Dumbbell Triceps Extension': 'skull_crusher',
    'Mountain Climbers': 'mountain_climber', 'Dumbbell Lunges': 'lunge', 'Dumbbell Rear Lunge': 'lunge', 'Bodyweight Walking Lunge': 'lunge',
    'Bent-Arm Dumbbell Pullover': 'pullover', 'Straight-Arm Dumbbell Pullover': 'pullover', 'Dumbbell Shrug': 'shrug',
    'Front Dumbbell Raise': 'front_raise', 'Front Two-Dumbbell Raise': 'front_raise', 'Concentration Curls': 'concentration_curl',
    'Tricep Dumbbell Kickback': 'triceps_kickback', 'Dumbbell Step Ups': 'step_up', 'Standing Dumbbell Calf Raise': 'calf_raise',
    'Calf Raise On A Dumbbell': 'calf_raise', 'Standing Calf Raises': 'calf_raise', 'Butt Lift (Bridge)': 'glute_bridge',
    'Barbell Hip Thrust': 'hip_thrust', 'Plie Dumbbell Squat': 'sumo_squat', 'Plank': 'plank', 'Crunches': 'crunch',
    'Flat Bench Lying Leg Raise': 'lying_leg_raise', 'Standing Dumbbell Upright Row': 'upright_row', 'Dumbbell One-Arm Upright Row': 'upright_row',
    "Farmer's Walk": 'farmer_walk', 'Dumbbell Floor Press': 'floor_press', 'Dumbbell Squat': 'dumbbell_squat', 'Dumbbell Squat To A Bench': 'dumbbell_squat',
    'Dumbbell Side Bend': 'side_bend', 'Pushups': 'push_up', 'Push-Up Wide': 'push_up', 'Jumping Jacks': 'jumping_jacks', 'Arm Circles': 'arm_circles',
    'Bodyweight Squat': 'bodyweight_squat', 'Kettlebell Thruster': 'thruster', 'One-Arm Kettlebell Swings': 'dumbbell_swing',
}

if __name__ == "__main__":
    src = json.load(open(sys.argv[1]))
    names = {x['name'] for x in src}
    missing = [k for k in ANIMS if k not in names]
    assert not missing, missing
    out = []
    for x in src:
        e = {'id': x['id'], 'n': x['name'], 'eq': x.get('equipment') or 'other', 'cat': x.get('category') or '', 'lvl': x.get('level') or '',
             'pm': x.get('primaryMuscles') or [], 'sm': x.get('secondaryMuscles') or [], 'ins': x.get('instructions') or []}
        if x.get('force'):
            e['f'] = x['force']
        if x['name'] in ANIMS:
            e['a'] = ANIMS[x['name']]
        out.append(e)
    dest = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'assets', 'exercises.json')
    json.dump(out, open(dest, 'w'), separators=(',', ':'), ensure_ascii=False)
    print(len(out), 'exercises,', sum(1 for e in out if 'a' in e), 'with animations')
