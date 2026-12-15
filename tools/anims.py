"""Exercise animations for FitTrack: original stick-figure keyframes.

Coordinates: a 100 x 100 box, y down, ground at y = 91. The view box runs from y = -6 to 96.
A pose gives the hip, the torso angle (direction hip -> shoulder, -90 = upright, 0 = pointing right),
hand and foot targets; elbows and knees are solved by two-bone IK with a bend sign
(+1 turns the joint clockwise on screen from the root -> target line, -1 anticlockwise).
"side" figures face right; "front" figures face the viewer, hand/foot = screen left, hand2/foot2 = screen right.
"""
import json, os, copy, math

G = 90  # ankle height on the ground

def P(**kw):
    return kw

STAND = P(hip=[50, 51], torso=-90, hand=[52, 52], hand2=[49, 52], elbow=1, elbow2=1,
          foot=[52, G], foot2=[48, G], knee=-1, knee2=-1)

def pose(base=STAND, **kw):
    p = copy.deepcopy(base)
    p.update(kw)
    return p

def flat_bench(x1=20, x2=78, y=63):
    return [{"t": "pad", "p": [x1, y, x2, y]}, {"t": "leg", "p": [x1 + 6, y, x1 + 6, 91]}, {"t": "leg", "p": [x2 - 6, y, x2 - 6, 91]}]

def low_bench(x1, x2, y):
    return [{"t": "pad", "p": [x1, y, x2, y]}, {"t": "leg", "p": [x1 + 4, y, x1 + 4, 91]}, {"t": "leg", "p": [x2 - 4, y, x2 - 4, 91]}]

# Lying on a flat bench, head to the left, feet on the floor
LIE = P(hip=[64, 57], torso=180, hand=[38, 30], hand2=[39, 31], elbow=1, elbow2=1,
        foot=[80, G], foot2=[76, G], knee=-1, knee2=-1)

A = {}

def ring(root, r, a):
    return [round(root[0] + r * math.cos(math.radians(a)), 2), round(root[1] + r * math.sin(math.radians(a)), 2)]

def arc(base, steps, **fields):
    """Frames along an arc: fields map a pose key to (root, radius, from_angle, to_angle)."""
    out = []
    for i in range(steps):
        t = i / (steps - 1)
        p = copy.deepcopy(base)
        for k, v in fields.items():
            if isinstance(v, tuple) and len(v) == 4:
                root, r, a0, a1 = v
                p[k] = ring(root, r, a0 + (a1 - a0) * t)
            else:
                lo, hi = v
                p[k] = [lo[j] + (hi[j] - lo[j]) * t for j in range(len(lo))] if isinstance(lo, list) else lo + (hi - lo) * t
        out.append(p)
    return out

def ex(key, name, frames, view="side", props=None, db="end", period=2.6, loop="pingpong", goblet=False):
    A[key] = {"key": key, "name": name, "view": view, "props": props or [], "db": db, "goblet": goblet,
              "period": period, "loop": loop, "frames": frames}

# --- Warm-up -------------------------------------------------------------------------------
JJ = P(hip=[50, 51], torso=-90, hand=[41, 52], hand2=[59, 52], elbow=1, elbow2=-1, foot=[47, G], foot2=[53, G], knee=1, knee2=-1)
ex("jumping_jacks", "Jumping jacks", view="front", db="none", period=1.1, frames=arc(JJ, 4,
    hand=([43, 25], 26.5, 95, 238), hand2=([57, 25], 26.5, 85, -58), hip=([50, 51], [50, 48]),
    foot=([47, G], [35, G - 2]), foot2=([53, G], [65, G - 2])))
circle = []
import math
for i in range(8):
    a = i * 45
    circle.append(pose(hip=[50, 51], torso=-90, hand=[16 + 4 * math.cos(math.radians(a)), 25 + 4 * math.sin(math.radians(a))],
                       hand2=[84 - 4 * math.cos(math.radians(a)), 25 + 4 * math.sin(math.radians(a))], elbow=1, elbow2=-1,
                       foot=[46, G], foot2=[54, G], knee=1, knee2=-1))
ex("arm_circles", "Arm circles", view="front", db="none", period=1.6, loop="cycle", frames=circle)
ex("bodyweight_squat", "Bodyweight squat", db="none", frames=[
    pose(hand=[74, 27], hand2=[73, 28], elbow=-1, elbow2=-1),
    pose(hip=[40, 70], torso=-60, hand=[78, 47], hand2=[77, 48], elbow=-1, elbow2=-1),
])
ex("hip_hinge", "Hip hinge", db="none", frames=[
    pose(hand=[53, 50], hand2=[51, 50], elbow=1, elbow2=1),
    pose(hip=[44, 53], torso=-15, hand=[48, 51], hand2=[46, 51], elbow=1, elbow2=1, head=-10),
])
PUSH_UP = P(hip=[52, 73], torso=-24, hand=[78, 89], hand2=[76, 89], elbow=1, elbow2=1,
            foot=[18, 88], foot2=[17, 88], knee=1, knee2=1, toe=30, toe2=30)
ex("push_up", "Push-up", db="none", period=2.0, frames=[
    PUSH_UP,
    pose(PUSH_UP, hip=[53, 83], torso=-8),
])

# --- Workout A ------------------------------------------------------------------------------
ex("goblet_squat", "Goblet squat", goblet=True, frames=[
    pose(hand=[60, 32], hand2=[60, 32], elbow=1, elbow2=1),
    pose(hip=[41, 70], torso=-62, hand=[64, 50], hand2=[64, 50], elbow=1, elbow2=1),
])
ex("bench_press", "Dumbbell bench press", props=flat_bench(), frames=[
    LIE,
    pose(LIE, hand=[41, 49], hand2=[42, 50]),
])
ROW = P(hip=[46, 51], torso=-10, hand=[71, 75], hand2=[74, 68], elbow=1, elbow2=1,
        foot=[52, G], foot2=[26, 68], knee=-1, knee2=-1)
ex("one_arm_row", "One-arm dumbbell row", props=low_bench(18, 82, 70), frames=[
    ROW,
    pose(ROW, hand=[60, 54]),
])
SEAT = P(hip=[44, 62], torso=-95, hand=[44, 10], hand2=[45, 11], elbow=1, elbow2=1,
         foot=[64, G], foot2=[61, G], knee=-1, knee2=-1)
upright_bench = [{"t": "pad", "p": [36, 66, 60, 66]}, {"t": "pad", "p": [36, 66, 32, 24]},
                 {"t": "leg", "p": [40, 66, 40, 91]}, {"t": "leg", "p": [56, 66, 56, 91]}]
ex("seated_shoulder_press", "Seated dumbbell shoulder press", props=upright_bench, frames=[
    pose(SEAT, hand=[48, 30], hand2=[49, 31]),
    SEAT,
])
ex("biceps_curl", "Dumbbell biceps curl", frames=[
    pose(hand=[52, 52], hand2=[49, 52]),
    pose(hand=[60, 30], hand2=[58, 31]),
])
ex("overhead_triceps_extension", "Overhead triceps extension", goblet=True, frames=[
    pose(hand=[50, -1], hand2=[50, -1], elbow=1, elbow2=1),
    pose(hand=[41, 20], hand2=[41, 20], elbow=1, elbow2=1),
])

# --- Workout B ------------------------------------------------------------------------------
ex("romanian_deadlift", "Romanian deadlift", frames=[
    pose(hand=[54, 51], hand2=[52, 51]),
    pose(hip=[42, 53], torso=-18, hand=[65, 73], hand2=[63, 73], head=-15),
])
INC = P(hip=[50, 64], torso=-128, hand=[34, 14], hand2=[35, 15], elbow=1, elbow2=1,
        foot=[74, G], foot2=[70, G], knee=-1, knee2=-1)
incline_bench = [{"t": "pad", "p": [44, 69, 66, 69]}, {"t": "pad", "p": [44, 69, 22, 40]},
                 {"t": "leg", "p": [48, 69, 48, 91]}, {"t": "leg", "p": [62, 69, 62, 91]}, {"t": "leg", "p": [30, 51, 30, 91]}]
ex("incline_press", "Incline dumbbell press", props=incline_bench, frames=[
    INC,
    pose(INC, hand=[40, 36], hand2=[41, 37]),
])
IROW = P(hip=[40, 60], torso=-50, hand=[59, 70], hand2=[61, 70], elbow=1, elbow2=1,
         foot=[24, G], foot2=[22, G], knee=-1, knee2=-1, head=10)
incline_pad_front = [{"t": "pad", "p": [40, 65, 64, 36]}, {"t": "leg", "p": [46, 58, 46, 91]}, {"t": "leg", "p": [59, 42, 59, 91]}]
ex("incline_row", "Chest-supported incline row", props=incline_pad_front, frames=[
    IROW,
    pose(IROW, hand=[49, 55], hand2=[51, 55]),
])
ex("bulgarian_split_squat", "Bulgarian split squat", props=low_bench(6, 30, 66), frames=[
    pose(hip=[48, 54], torso=-88, hand=[50, 55], hand2=[48, 55], foot=[60, G], foot2=[24, 64], knee=-1, knee2=-1, toe2=35),
    pose(hip=[44, 70], torso=-80, hand=[48, 71], hand2=[46, 71], foot=[60, G], foot2=[24, 64], knee=-1, knee2=-1, toe2=35),
])
LR = P(hip=[50, 51], torso=-90, hand=[41, 52], hand2=[59, 52], elbow=1, elbow2=-1, foot=[46, G], foot2=[54, G], knee=1, knee2=-1)
ex("lateral_raise", "Dumbbell lateral raise", view="front", frames=arc(LR, 4, hand=([43, 25], 26, 95, 172), hand2=([57, 25], 26, 85, 8)))
ex("hammer_curl", "Hammer curl", db="bar", frames=[
    pose(hand=[52, 52], hand2=[49, 52]),
    pose(hand=[60, 30], hand2=[58, 31]),
])
ex("skull_crusher", "Skull crusher", props=flat_bench(), frames=[
    LIE,
    pose(LIE, hand=[27, 48], hand2=[28, 49]),
])

# --- Finishers ---------------------------------------------------------------------------------
ex("thruster", "Dumbbell thruster", period=2.2, frames=[
    pose(hip=[41, 70], torso=-62, hand=[59, 44], hand2=[58, 45], elbow=1, elbow2=1),
    pose(hand=[51, -1], hand2=[50, 0], elbow=1, elbow2=1),
])
MC = pose(PUSH_UP, hip=[50, 72])
ex("mountain_climber", "Mountain climbers", db="none", period=0.9, frames=[
    pose(MC, foot=[56, 84], knee=-1, knee2=-1, toe=20),
    pose(MC, foot2=[56, 84], knee2=-1, toe2=20, foot=[18, 88], knee=-1),
])
ex("dumbbell_swing", "Dumbbell swing", goblet=True, period=1.6, frames=[
    pose(hip=[40, 56], torso=-28, hand=[50, 72], hand2=[50, 72], elbow=1, elbow2=1, head=-15),
    pose(hand=[75, 30], hand2=[75, 30], elbow=1, elbow2=1),
])
ex("lunge", "Dumbbell lunge", frames=[
    pose(hand=[51, 52], hand2=[49, 52], foot=[52, G], foot2=[48, G]),
    pose(hip=[48, 68], torso=-90, hand=[49, 69], hand2=[47, 69], foot=[70, G], foot2=[27, 88], knee=-1, knee2=-1, toe2=55),
])

# --- More dumbbell and bench moves -----------------------------------------------------------
ex("pullover", "Dumbbell pullover", props=flat_bench(), goblet=True, frames=arc(pose(LIE, elbow=-1, elbow2=-1), 4,
    hand=([38, 57], 26, -90, -176), hand2=([38, 57], 26, -90, -176)))
ex("shrug", "Dumbbell shrug", view="front", frames=[
    pose(hand=[41, 52], hand2=[59, 52], elbow=1, elbow2=-1, foot=[46, G], foot2=[54, G], knee=1, knee2=-1),
    pose(hand=[41, 48], hand2=[59, 48], elbow=1, elbow2=-1, foot=[46, G], foot2=[54, G], knee=1, knee2=-1, shrug=4),
])
ex("front_raise", "Front dumbbell raise", frames=arc(pose(hand2=[50, 52], elbow=-1), 4, hand=([50, 25], 26.5, 86, 0)))
ex("concentration_curl", "Concentration curl", props=low_bench(14, 50, 68), frames=[
    pose(hip=[40, 64], torso=-55, hand=[61, 72], hand2=[62, 60], elbow=1, elbow2=1, foot=[62, G], foot2=[58, G], head=-10),
    pose(hip=[40, 64], torso=-55, hand=[60, 46], hand2=[62, 60], elbow=1, elbow2=1, foot=[62, G], foot2=[58, G], head=-10),
])
KB = P(hip=[42, 53], torso=-15, hand=[55, 60], hand2=[54, 60], elbow=1, elbow2=1, foot=[52, G], foot2=[48, G], knee=-1, knee2=-1, head=-15)
ex("triceps_kickback", "Triceps kickback", frames=[
    KB,
    pose(KB, hand=[41, 47], hand2=[42, 48]),
])
ex("step_up", "Dumbbell step-up", props=low_bench(56, 84, 76), frames=[
    pose(hip=[46, 52], hand=[48, 53], hand2=[46, 53], foot=[64, 74], foot2=[44, G], knee=-1, knee2=-1),
    pose(hip=[62, 36], hand=[63, 37], hand2=[61, 37], foot=[64, 74], foot2=[60, 74], knee=-1, knee2=-1),
])
ex("calf_raise", "Standing calf raise", frames=[
    pose(hand=[52, 52], hand2=[49, 52]),
    pose(hip=[50, 45], hand=[52, 46], hand2=[49, 46], foot=[50, 84], foot2=[46, 84], toe=55, toe2=55),
])
FLOOR = P(hip=[56, 85], torso=180, head=0, hand=[44, 89], hand2=[42, 89], elbow=-1, elbow2=-1,
          foot=[74, G], foot2=[71, G], knee=-1, knee2=-1)
ex("glute_bridge", "Glute bridge", db="none", frames=[
    FLOOR,
    pose(FLOOR, hip=[56, 70], torso=148, head=32),
])
ex("hip_thrust", "Hip thrust", db="none", props=low_bench(4, 28, 64), frames=[
    pose(hip=[44, 80], torso=-135, head=20, hand=[52, 77], hand2=[50, 77], elbow=1, elbow2=1, foot=[64, G], foot2=[61, G], knee=-1, knee2=-1),
    pose(hip=[48, 60], torso=-180, head=10, hand=[52, 58], hand2=[50, 58], elbow=1, elbow2=1, foot=[64, G], foot2=[61, G], knee=-1, knee2=-1),
])
ex("sumo_squat", "Sumo dumbbell squat", view="front", goblet=True, frames=[
    pose(hand=[50, 57], hand2=[50, 57], elbow=1, elbow2=-1, foot=[36, G], foot2=[64, G], knee=1, knee2=-1),
    pose(hip=[50, 66], hand=[50, 72], hand2=[50, 72], elbow=1, elbow2=-1, foot=[36, G], foot2=[64, G], knee=1, knee2=-1),
])
PLANK = P(hip=[46, 77], torso=-13, hand=[84, 88], hand2=[82, 88], elbow=1, elbow2=1,
          foot=[14, 87], foot2=[13, 87], knee=1, knee2=1, toe=35, toe2=35)
ex("plank", "Forearm plank", db="none", period=3.0, frames=[
    PLANK,
    pose(PLANK, hip=[46, 76]),
])
CR = P(hip=[56, 85], torso=-180, hand=[30, 80], hand2=[29, 80], elbow=-1, elbow2=-1,
       foot=[74, G], foot2=[71, G], knee=-1, knee2=-1, head=0)
ex("crunch", "Crunch", db="none", period=2.0, frames=[
    CR,
    pose(CR, torso=-150, hand=[38, 67], hand2=[37, 67], head=-15),
])
LL = P(hip=[52, 86], torso=180, hand=[40, 89], hand2=[38, 89], elbow=-1, elbow2=-1,
       foot=[89, 86], foot2=[89, 86], knee=1, knee2=1, toe=-80, toe2=-80)
ex("lying_leg_raise", "Lying leg raise", db="none", frames=arc(pose(LL, knee=-1, knee2=-1), 4,
    foot=([52, 86], 37.8, -3, -88), foot2=([52, 86], 37.8, -3, -88), toe=(-80, 0), toe2=(-80, 0)))
ex("upright_row", "Dumbbell upright row", frames=[
    pose(hand=[54, 51], hand2=[52, 51], elbow=-1, elbow2=-1),
    pose(hand=[55, 30], hand2=[54, 31], elbow=-1, elbow2=-1),
])
BOR = P(hip=[42, 53], torso=-18, hand=[65, 73], hand2=[63, 73], foot=[52, G], foot2=[48, G], knee=-1, knee2=-1, head=-15, elbow=1, elbow2=1)
ex("bent_over_row", "Bent-over dumbbell row", frames=[
    BOR,
    pose(BOR, hand=[54, 57], hand2=[52, 57]),
])
walk = [
    pose(hand=[56, 51], hand2=[46, 51], foot=[62, G], foot2=[40, G - 1], toe2=25),
    pose(hand=[52, 52], hand2=[50, 52], foot=[52, G], foot2=[50, 83]),
    pose(hand=[46, 51], hand2=[56, 51], foot=[40, G - 1], foot2=[62, G], toe=25),
    pose(hand=[50, 52], hand2=[52, 52], foot=[50, 83], foot2=[52, G]),
]
ex("farmer_walk", "Farmer's walk", period=1.4, loop="cycle", frames=walk)
ex("dumbbell_deadlift", "Dumbbell deadlift", frames=[
    pose(hand=[53, 52], hand2=[51, 52]),
    pose(hip=[38, 64], torso=-40, hand=[60, 86], hand2=[58, 86], head=-15),
])
ex("standing_press", "Standing dumbbell press", frames=[
    pose(hand=[54, 27], hand2=[53, 28]),
    pose(hand=[51, -1], hand2=[50, 0]),
])
FP = P(hip=[60, 85], torso=180, hand=[34, 58], hand2=[35, 59], elbow=1, elbow2=1,
       foot=[76, G], foot2=[73, G], knee=-1, knee2=-1)
ex("floor_press", "Dumbbell floor press", frames=[
    FP,
    pose(FP, hand=[37, 78], hand2=[38, 79]),
])
ex("dumbbell_squat", "Dumbbell squat", frames=[
    pose(hand=[51, 52], hand2=[49, 52]),
    pose(hip=[41, 70], torso=-58, hand=[56, 74], hand2=[54, 74]),
])
ex("side_bend", "Dumbbell side bend", view="front", frames=[
    pose(hand=[40, 52], hand2=[60, 52], elbow=1, elbow2=-1, foot=[45, G], foot2=[55, G], knee=1, knee2=-1, torso=-90),
    pose(hand=[34, 58], hand2=[58, 46], elbow=1, elbow2=-1, foot=[45, G], foot2=[55, G], knee=1, knee2=-1, torso=-102),
])

if __name__ == "__main__":
    json.dump(list(A.values()), open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "anims.json"), "w"), indent=None, separators=(",", ":"))
    print(len(A), "animations")
