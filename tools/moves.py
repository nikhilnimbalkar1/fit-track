"""More base motions, so every exercise in the library can be shown. Same pose format as anims.py.

Each motion is one movement pattern (a squat, a hinge, a pulldown, a stretch...). The library classifier
(library.py) maps every exercise to one of these and picks the equipment that gets drawn in the hands.
"""
import copy, math
from anims import P, pose, STAND, G, A, ex, flat_bench, low_bench, arc, ring, LIE, PUSH_UP, FLOOR, walk

def F(**kw):
    """Front view standing."""
    base = P(hip=[50, 51], torso=-90, hand=[41, 52], hand2=[59, 52], elbow=1, elbow2=-1, foot=[46, G], foot2=[54, G], knee=1, knee2=-1)
    base.update(kw)
    return base

def S(**kw):
    """Side view standing (faces right)."""
    return pose(STAND, **kw)

SEATB = P(hip=[44, 62], torso=-92, hand=[52, 62], hand2=[51, 62], elbow=1, elbow2=1, foot=[64, G], foot2=[61, G], knee=-1, knee2=-1)
def seated(**kw):
    return pose(SEATB, **kw)

KNEEL = P(hip=[50, 68], torso=-90, hand=[52, 69], hand2=[50, 69], elbow=1, elbow2=1, foot=[32, 88], foot2=[30, 88], knee=-1, knee2=-1, toe=180, toe2=180)
def kneel(**kw):
    return pose(KNEEL, **kw)

QUAD = P(hip=[38, 66], torso=0, hand=[64, 89], hand2=[62, 89], elbow=1, elbow2=1, foot=[20, 88], foot2=[18, 88], knee=-1, knee2=-1, toe=180, toe2=180, head=-10)
def quad(**kw):
    return pose(QUAD, **kw)

LIEF = P(hip=[56, 86], torso=180, hand=[40, 89], hand2=[38, 89], elbow=-1, elbow2=-1, foot=[93, 88], foot2=[92, 88], knee=1, knee2=1, toe=-80, toe2=-80)
def lie(**kw):
    return pose(LIEF, **kw)

PRONE = P(hip=[42, 86], torso=0, hand=[60, 89], hand2=[58, 89], elbow=-1, elbow2=-1, foot=[5, 88], foot2=[6, 88], knee=1, knee2=1, toe=170, toe2=170, head=-12)
def prone(**kw):
    return pose(PRONE, **kw)

def seat_pad(x1=34, x2=58, y=66):
    return [{"t": "pad", "p": [x1, y, x2, y]}, {"t": "leg", "p": [(x1 + x2) / 2, y, (x1 + x2) / 2, 91]}]

def back_pad(x1=34, y1=66, x2=30, y2=26):
    return [{"t": "pad", "p": [x1, y1, x2, y2]}]

BAR_HIGH = [{"t": "bar", "p": [52, -2, 0, 0]}, {"t": "line", "p": [30, -2, 74, -2]}]

# --- Squats and legs --------------------------------------------------------------------------------
ex("back_squat", "Back squat", frames=[
    S(hand=[46, 27], hand2=[45, 27], elbow=-1, elbow2=-1),
    S(hip=[40, 70], torso=-58, hand=[49, 50], hand2=[48, 50], elbow=-1, elbow2=-1),
])
ex("front_squat", "Front squat", frames=[
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
    S(hip=[42, 71], torso=-72, hand=[56, 47], hand2=[55, 47], elbow=-1, elbow2=-1),
])
ex("overhead_squat", "Overhead squat", frames=[
    S(hand=[50, -1], hand2=[49, -1]),
    S(hip=[42, 71], torso=-70, hand=[50, 20], hand2=[49, 20]),
])
ex("box_squat", "Box squat", props=[{"t": "box", "p": [24, 70, 42, 91]}], frames=[
    S(hand=[46, 27], hand2=[45, 27], elbow=-1, elbow2=-1),
    S(hip=[38, 67], torso=-62, hand=[48, 46], hand2=[47, 46], elbow=-1, elbow2=-1),
])
ex("pistol_squat", "Pistol squat", frames=[
    S(hand=[70, 36], hand2=[69, 37], elbow=-1, elbow2=-1, foot2=[58, 80], knee2=-1, toe2=0),
    S(hip=[40, 73], torso=-55, hand=[78, 52], hand2=[77, 53], elbow=-1, elbow2=-1, foot2=[80, 66], knee2=1, toe2=-30),
])
ex("hack_squat", "Machine squat", props=[{"t": "pad", "p": [20, 30, 44, 76]}, {"t": "line", "p": [56, 91, 72, 84]}], frames=[
    S(hip=[44, 54], torso=-113, hand=[38, 30], hand2=[37, 30], elbow=-1, elbow2=-1, foot=[62, 86], foot2=[60, 86]),
    S(hip=[36, 70], torso=-120, hand=[30, 47], hand2=[29, 47], elbow=-1, elbow2=-1, foot=[62, 86], foot2=[60, 86]),
])
LP = P(hip=[34, 72], torso=-155, hand=[40, 74], hand2=[39, 74], elbow=1, elbow2=1, foot=[56, 52], foot2=[55, 53], knee=-1, knee2=-1, toe=-60, toe2=-60, head=10)
ex("leg_press", "Leg press", props=[{"t": "pad", "p": [26, 76, 46, 76]}, {"t": "pad", "p": [26, 76, 6, 66]}, {"t": "line", "p": [60, 36, 80, 62]}, {"t": "line", "p": [46, 80, 86, 40]}], frames=[
    LP,
    pose(LP, foot=[69, 40], foot2=[68, 41]),
])
LE = P(hip=[40, 62], torso=-96, hand=[46, 66], hand2=[45, 66], elbow=1, elbow2=1, foot=[59, 82], foot2=[58, 82], knee=-1, knee2=-1, toe=60, toe2=60)
ex("leg_extension", "Leg extension", props=seat_pad(30, 56, 66) + back_pad(31, 66, 28, 32), frames=[
    LE,
    pose(LE, foot=[77, 58], foot2=[76, 58], toe=-30, toe2=-30),
])
ex("leg_curl_seated", "Seated leg curl", props=seat_pad(30, 56, 66) + back_pad(31, 66, 28, 32), frames=[
    pose(LE, foot=[77, 60], foot2=[76, 60], toe=-30, toe2=-30),
    pose(LE, foot=[56, 84], foot2=[55, 84], toe=60, toe2=60),
])
LC = prone(hip=[42, 61], hand=[76, 66], hand2=[74, 66], foot=[6, 62], foot2=[7, 62], toe=180, toe2=180, head=-20)
ex("leg_curl_lying", "Lying leg curl", props=[{"t": "pad", "p": [18, 64, 80, 64]}, {"t": "leg", "p": [30, 64, 30, 91]}, {"t": "leg", "p": [70, 64, 70, 91]}], frames=[
    LC,
    pose(LC, foot=[28, 40], foot2=[27, 40], toe=-100, toe2=-100, knee=-1, knee2=-1),
])
ex("seated_calf_raise", "Seated calf raise", props=seat_pad(28, 52, 66), frames=[
    seated(hip=[40, 62], hand=[59, 60], hand2=[58, 60], foot=[60, 90], foot2=[58, 90], toe=0, toe2=0),
    seated(hip=[40, 59], hand=[59, 57], hand2=[58, 57], foot=[60, 86], foot2=[58, 86], toe=50, toe2=50),
])
ex("leg_abduction", "Leg raise to the side", view="front", db="none", frames=[
    F(hand=[38, 45], hand2=[62, 45], foot=[47, G], foot2=[53, G]),
    F(hand=[38, 45], hand2=[62, 45], foot=[47, G], foot2=[70, 80], torso=-96),
])
ex("glute_kickback", "Glute kickback", db="none", frames=[
    quad(),
    quad(foot=[4, 56], knee=1, toe=160),
])
ex("single_leg_deadlift", "Single-leg deadlift", frames=[
    S(hand=[52, 52], hand2=[50, 52]),
    S(hip=[48, 52], torso=-8, hand=[70, 82], hand2=[68, 80], foot2=[12, 46], knee2=1, toe2=100, head=-15),
])
ex("side_lunge", "Side lunge", view="front", frames=[
    F(hand=[46, 40], hand2=[54, 40]),
    F(hip=[38, 68], torso=-80, hand=[46, 58], hand2=[54, 58], foot=[28, G], foot2=[72, G], knee=1, knee2=-1),
])
ex("back_extension", "Back extension", db="none", props=[{"t": "pad", "p": [36, 56, 52, 50]}, {"t": "line", "p": [44, 56, 30, 91]}, {"t": "line", "p": [10, 74, 24, 74]}], frames=[
    pose(STAND, hip=[44, 50], torso=-12, hand=[64, 44], hand2=[63, 44], elbow=-1, elbow2=-1, foot=[16, 72], foot2=[17, 72], knee=1, knee2=1, toe=-90, toe2=-90, head=0),
    pose(STAND, hip=[44, 50], torso=60, hand=[54, 70], hand2=[53, 70], elbow=-1, elbow2=-1, foot=[16, 72], foot2=[17, 72], knee=1, knee2=1, toe=-90, toe2=-90, head=-30),
])
RH = prone(hip=[44, 62], hand=[76, 66], hand2=[74, 66], torso=0, foot=[30, 90], foot2=[31, 90], knee=1, knee2=1, toe=90, toe2=90, head=-20)
ex("reverse_hyper", "Reverse hyperextension", db="none", props=[{"t": "pad", "p": [40, 64, 82, 64]}, {"t": "leg", "p": [52, 64, 52, 91]}, {"t": "leg", "p": [76, 64, 76, 91]}], frames=[
    RH,
    pose(RH, foot=[8, 56], foot2=[9, 56], toe=170, toe2=170),
])
GH = kneel(hand=[56, 40], hand2=[55, 40], elbow=-1, elbow2=-1)
ex("nordic_curl", "Glute-ham raise", db="none", props=[{"t": "line", "p": [22, 84, 34, 84]}], frames=[
    pose(GH, foot=[30, 86], foot2=[29, 86]),
    pose(GH, hip=[62, 75], torso=-12, hand=[86, 70], hand2=[85, 70], foot=[30, 86], foot2=[29, 86], head=-10),
])
SJ = S(hip=[41, 70], torso=-58, hand=[50, 70], hand2=[48, 70], elbow=-1, elbow2=-1)
ex("jump_squat", "Jump squat", db="none", period=1.2, frames=[
    SJ,
    S(hip=[50, 40], torso=-88, hand=[58, 24], hand2=[57, 25], foot=[52, 79], foot2=[48, 79], toe=50, toe2=50),
])
ex("box_jump", "Box jump", db="none", period=1.8, props=[{"t": "box", "p": [64, 66, 92, 91]}], loop="cycle", frames=[
    S(hip=[34, 51], hand=[36, 52], hand2=[34, 52], foot=[36, G], foot2=[32, G]),
    S(hip=[27, 68], torso=-58, hand=[18, 64], hand2=[16, 64], foot=[36, G], foot2=[32, G], elbow=-1, elbow2=-1),
    S(hip=[56, 36], torso=-75, hand=[70, 24], hand2=[69, 25], foot=[64, 62], foot2=[60, 62], toe=40, toe2=40),
    S(hip=[70, 46], torso=-70, hand=[84, 46], hand2=[83, 46], foot=[78, 65], foot2=[74, 65], toe=0, toe2=0),
    S(hip=[76, 27], hand=[78, 28], hand2=[76, 28], foot=[78, 65], foot2=[74, 65]),
])
ex("tuck_jump", "Tuck jump", db="none", period=1.1, frames=[
    SJ,
    S(hip=[50, 36], torso=-85, hand=[66, 34], hand2=[65, 35], foot=[56, 54], foot2=[54, 55], knee=-1, knee2=-1, toe=60, toe2=60),
])
ex("star_jump", "Star jump", view="front", db="none", period=1.1, frames=[
    F(hip=[50, 66], torso=-90, hand=[44, 60], hand2=[56, 60], foot=[42, G], foot2=[58, G]),
    F(hip=[50, 40], hand=[22, 8], hand2=[78, 8], elbow=1, elbow2=-1, foot=[30, 74], foot2=[70, 74]),
])
ex("lateral_hop", "Lateral hop", view="front", db="none", period=1.2, loop="cycle", frames=[
    F(hip=[34, 60], hand=[28, 46], hand2=[44, 46], foot=[30, G], foot2=[38, G], torso=-84),
    F(hip=[50, 44], hand=[42, 40], hand2=[58, 40], foot=[46, 80], foot2=[54, 80]),
    F(hip=[66, 60], hand=[56, 46], hand2=[72, 46], foot=[62, G], foot2=[70, G], torso=-96),
    F(hip=[50, 44], hand=[42, 40], hand2=[58, 40], foot=[46, 80], foot2=[54, 80]),
])
ex("bound", "Bound", db="none", period=1.2, loop="cycle", frames=[
    S(hip=[36, 54], torso=-75, hand=[52, 40], hand2=[24, 56], foot=[46, G], foot2=[18, 78], knee2=-1, toe2=120),
    S(hip=[50, 42], torso=-78, hand=[60, 46], hand2=[40, 46], foot=[66, 68], foot2=[30, 70], toe=10, toe2=140),
    S(hip=[64, 54], torso=-75, hand=[52, 56], hand2=[80, 40], foot=[74, G], foot2=[46, 78], knee2=-1, toe2=120),
    S(hip=[50, 42], torso=-78, hand=[40, 46], hand2=[60, 46], foot=[30, 70], foot2=[66, 68], toe=140, toe2=10),
])
ex("split_jump", "Split jump", db="none", period=1.2, frames=[
    S(hip=[48, 68], hand=[60, 56], hand2=[36, 56], foot=[70, G], foot2=[27, 88], knee=-1, knee2=-1, toe2=55),
    S(hip=[50, 44], hand=[36, 56], hand2=[60, 56], foot=[30, 76], foot2=[70, 80], toe=55),
])
BURPEE = [
    S(hand=[52, 52], hand2=[50, 52]),
    S(hip=[42, 72], torso=-40, hand=[66, 89], hand2=[64, 89], elbow=1, elbow2=1, head=-10),
    pose(PUSH_UP, knee=-1, knee2=-1),
    S(hip=[42, 72], torso=-40, hand=[66, 89], hand2=[64, 89], elbow=1, elbow2=1, head=-10),
    S(hip=[50, 40], hand=[52, 2], hand2=[51, 3], foot=[52, 80], foot2=[48, 80], toe=50, toe2=50),
]
ex("burpee", "Burpee", db="none", period=2.4, loop="cycle", frames=BURPEE)

# --- Presses and pushes --------------------------------------------------------------------------
DEC = P(hip=[62, 52], torso=165, hand=[38, 32], hand2=[39, 33], elbow=1, elbow2=1, foot=[80, 70], foot2=[78, 70], knee=-1, knee2=-1, toe=-40, toe2=-40)
decline_bench = [{"t": "pad", "p": [24, 64, 74, 52]}, {"t": "leg", "p": [32, 62, 32, 91]}, {"t": "leg", "p": [66, 54, 66, 91]}, {"t": "pad", "p": [76, 68, 84, 68]}]
ex("decline_press", "Decline press", props=decline_bench, frames=[
    DEC,
    pose(DEC, hand=[40, 56], hand2=[41, 57]),
])
CP = seated(hand=[70, 36], hand2=[69, 37], elbow=-1, elbow2=-1)
ex("chest_press_machine", "Seated chest press", props=seat_pad() + back_pad(), frames=[
    pose(CP, hand=[52, 40], hand2=[51, 41]),
    CP,
])
ex("fly", "Lying fly", props=flat_bench(), frames=[
    pose(LIE, hand=[38, 30], hand2=[39, 31], elbow=-1, elbow2=-1),
    pose(LIE, hand=[30, 58], hand2=[31, 58], elbow=-1, elbow2=-1),
])
ex("cable_crossover", "Cable crossover", view="front", frames=[
    F(hand=[22, 18], hand2=[78, 18], elbow=1, elbow2=-1),
    F(hand=[46, 54], hand2=[54, 54], elbow=1, elbow2=-1, torso=-90),
])
ex("pec_deck", "Chest fly machine", view="front", props=[{"t": "pad", "p": [40, 66, 60, 66]}, {"t": "line", "p": [50, 66, 50, 91]}], frames=[
    F(hip=[50, 62], hand=[16, 26], hand2=[84, 26], elbow=-1, elbow2=1, foot=[40, G], foot2=[60, G]),
    F(hip=[50, 62], hand=[45, 26], hand2=[55, 26], elbow=-1, elbow2=1, foot=[40, G], foot2=[60, G]),
])
ex("reverse_fly", "Reverse fly", view="front", frames=[
    F(hand=[45, 30], hand2=[55, 30], elbow=1, elbow2=-1),
    F(hand=[18, 28], hand2=[82, 28], elbow=1, elbow2=-1),
])
DIP = P(hip=[48, 60], torso=-95, hand=[53, 50], hand2=[52, 50], elbow=-1, elbow2=-1, foot=[38, 86], foot2=[36, 86], knee=1, knee2=1, toe=60, toe2=60)
ex("dip", "Dip", db="none", props=[{"t": "line", "p": [53, 52, 53, 91]}, {"t": "line", "p": [46, 52, 60, 52]}], frames=[
    pose(DIP, hip=[47, 49], foot=[40, 82], foot2=[38, 82]),
    pose(DIP, hip=[45, 64], torso=-75, foot=[34, 92], foot2=[32, 92], head=-8),
])
BD = P(hip=[44, 64], torso=-95, hand=[36, 68], hand2=[35, 68], elbow=1, elbow2=1, foot=[80, G], foot2=[78, G], knee=1, knee2=1, toe=-60, toe2=-60)
ex("bench_dip", "Bench dip", db="none", props=low_bench(14, 40, 70), frames=[
    pose(BD, hip=[42, 58], torso=-92),
    pose(BD, hip=[42, 76], torso=-98),
])
ex("push_press", "Push press", period=2.0, frames=[
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
    S(hip=[46, 58], torso=-88, hand=[54, 33], hand2=[53, 33], elbow=-1, elbow2=-1),
    S(hand=[51, -1], hand2=[50, 0]),
])
ex("split_jerk", "Split jerk", period=2.0, frames=[
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
    S(hip=[48, 62], hand=[49, 10], hand2=[48, 11], foot=[70, G], foot2=[24, 88], knee=-1, knee2=-1, toe2=50),
])
HSP = P(hip=[52, 34], torso=90, hand=[54, 89], hand2=[52, 89], elbow=1, elbow2=1, foot=[54, -4], foot2=[52, -4], knee=1, knee2=1, toe=-90, toe2=-90)
ex("handstand_push_up", "Handstand push-up", db="none", props=[{"t": "wall", "p": [60, -6, 60, 91]}], frames=[
    HSP,
    pose(HSP, hip=[54, 48], foot=[56, 10], foot2=[54, 10], torso=95),
])
ex("landmine_press", "Landmine press", frames=[
    S(hip=[48, 54], torso=-80, hand=[58, 30], hand2=[57, 30], elbow=-1, elbow2=-1, foot=[56, G], foot2=[34, G]),
    S(hip=[50, 52], torso=-75, hand=[78, 14], hand2=[77, 14], foot=[56, G], foot2=[34, G]),
])

# --- Pulls ------------------------------------------------------------------------------------------
PU = P(hip=[50, 54], torso=-92, hand=[52, -2], hand2=[51, -2], elbow=-1, elbow2=-1, foot=[46, 84], foot2=[36, 80], knee=1, knee2=1, toe=60, toe2=40)
ex("pull_up", "Pull-up", db="none", props=BAR_HIGH, frames=[
    PU,
    pose(PU, hip=[50, 38], foot=[46, 68], foot2=[36, 64]),
])
ex("hanging_leg_raise", "Hanging leg raise", db="none", props=BAR_HIGH, frames=[
    pose(PU, foot=[50, 89], foot2=[49, 89], toe=10, toe2=10, knee=-1, knee2=-1),
    pose(PU, foot=[86, 46], foot2=[85, 47], toe=-60, toe2=-60, knee=-1, knee2=-1, torso=-98),
])
ex("hanging_knee_raise", "Hanging knee raise", db="none", props=BAR_HIGH, frames=[
    pose(PU, foot=[50, 89], foot2=[49, 89], toe=10, toe2=10, knee=-1, knee2=-1),
    pose(PU, foot=[66, 72], foot2=[65, 73], toe=30, toe2=30, knee=-1, knee2=-1),
])
ex("muscle_up", "Muscle-up", db="none", props=BAR_HIGH, frames=[
    PU,
    pose(PU, hip=[50, 38], foot=[46, 68], foot2=[36, 64]),
    pose(PU, hip=[50, 24], torso=-88, foot=[46, 54], foot2=[38, 52], elbow=-1, elbow2=-1),
])
LPD = seated(hip=[44, 66], hand=[48, 6], hand2=[47, 7], elbow=-1, elbow2=-1, foot=[64, G], foot2=[61, G])
ex("lat_pulldown", "Lat pulldown", props=seat_pad(32, 56, 70) + [{"t": "pad", "p": [58, 57, 70, 57]}], frames=[
    LPD,
    pose(LPD, hand=[52, 30], hand2=[51, 31], torso=-100),
])
ex("straight_arm_pulldown", "Straight-arm pulldown", frames=[
    S(torso=-80, hand=[70, 8], hand2=[69, 9], elbow=-1, elbow2=-1, foot=[52, G], foot2=[38, G]),
    S(torso=-80, hand=[58, 52], hand2=[57, 52], elbow=-1, elbow2=-1, foot=[52, G], foot2=[38, G]),
])
SCR = P(hip=[36, 76], torso=-94, hand=[74, 62], hand2=[73, 63], elbow=1, elbow2=1, foot=[70, 80], foot2=[69, 81], knee=-1, knee2=-1, toe=-80, toe2=-80)
ex("seated_row", "Seated cable row", props=[{"t": "pad", "p": [20, 80, 50, 80]}, {"t": "line", "p": [72, 72, 72, 88]}], frames=[
    pose(SCR, torso=-70),
    pose(SCR, hand=[52, 60], hand2=[51, 61], torso=-98),
])
ex("machine_row", "Seated machine row", props=seat_pad(28, 52, 68) + [{"t": "pad", "p": [60, 36, 60, 58]}], frames=[
    seated(hip=[40, 64], torso=-88, hand=[76, 42], hand2=[75, 43], elbow=1, elbow2=1),
    seated(hip=[40, 64], torso=-88, hand=[52, 44], hand2=[51, 45], elbow=1, elbow2=1),
])
INV = P(hip=[46, 76], torso=-14, hand=[72, 56], hand2=[71, 56], elbow=-1, elbow2=-1, foot=[10, 88], foot2=[9, 88], knee=1, knee2=1, toe=-80, toe2=-80, head=-10)
ex("inverted_row", "Inverted row", db="none", props=[{"t": "bar", "p": [72, 54, 0, 0]}, {"t": "line", "p": [72, 54, 72, 91]}], frames=[
    INV,
    pose(INV, hip=[48, 66], torso=-22),
])
ex("face_pull", "Face pull", frames=[
    S(hand=[76, 22], hand2=[75, 23], elbow=-1, elbow2=-1, foot=[56, G], foot2=[42, G]),
    S(hand=[58, 16], hand2=[57, 17], elbow=-1, elbow2=-1, foot=[56, G], foot2=[42, G]),
])
ex("triceps_pushdown", "Triceps pushdown", frames=[
    S(torso=-86, hand=[60, 32], hand2=[59, 33], elbow=1, elbow2=1),
    S(torso=-86, hand=[60, 52], hand2=[59, 52], elbow=1, elbow2=1),
])
ex("preacher_curl", "Preacher curl", props=seat_pad(28, 50, 68) + [{"t": "pad", "p": [52, 40, 66, 60]}], frames=[
    seated(hip=[40, 64], torso=-80, hand=[74, 58], hand2=[73, 59], elbow=1, elbow2=1),
    seated(hip=[40, 64], torso=-80, hand=[58, 30], hand2=[57, 31], elbow=1, elbow2=1),
])
ex("wrist_curl", "Wrist curl", props=low_bench(20, 50, 68), frames=[
    seated(hip=[36, 64], torso=-62, hand=[70, 66], hand2=[69, 66], elbow=1, elbow2=1, foot=[62, G], foot2=[60, G], head=-15),
    seated(hip=[36, 64], torso=-62, hand=[70, 60], hand2=[69, 60], elbow=1, elbow2=1, foot=[62, G], foot2=[60, G], head=-15),
])
ex("lying_curl", "Lying curl", props=flat_bench(), frames=[
    pose(LIE, hand=[40, 76], hand2=[41, 76], elbow=1, elbow2=1),
    pose(LIE, hand=[34, 50], hand2=[35, 50], elbow=1, elbow2=1),
])
ex("incline_curl", "Incline curl", props=[{"t": "pad", "p": [44, 69, 66, 69]}, {"t": "pad", "p": [44, 69, 22, 40]}, {"t": "leg", "p": [48, 69, 48, 91]}, {"t": "leg", "p": [62, 69, 62, 91]}], frames=[
    pose(STAND, hip=[50, 64], torso=-128, hand=[38, 66], hand2=[39, 66], elbow=1, elbow2=1, foot=[74, G], foot2=[70, G]),
    pose(STAND, hip=[50, 64], torso=-128, hand=[46, 40], hand2=[47, 40], elbow=1, elbow2=1, foot=[74, G], foot2=[70, G]),
])
ex("rear_delt_row", "Rear delt row", frames=[
    S(hip=[42, 53], torso=-18, hand=[65, 73], hand2=[63, 73], head=-15),
    S(hip=[42, 53], torso=-18, hand=[56, 50], hand2=[54, 50], head=-15, elbow=-1, elbow2=-1),
])
ex("high_pull", "High pull", period=1.8, frames=[
    S(hip=[44, 54], torso=-48, hand=[60, 72], hand2=[59, 72], head=-10),
    S(hand=[56, 26], hand2=[55, 27], elbow=-1, elbow2=-1, foot=[52, 86], foot2=[48, 86], toe=40, toe2=40),
])

# --- Olympic lifts and kettlebell ballistics ---------------------------------------------------------
FLOOR_BB = S(hip=[36, 64], torso=-38, hand=[56, 84], hand2=[55, 84], head=-12)
HANG = S(hand=[54, 52], hand2=[53, 52])
ex("deadlift", "Deadlift", frames=[HANG, FLOOR_BB])
ex("rack_pull", "Rack pull", props=[{"t": "line", "p": [58, 74, 58, 91]}], frames=[
    HANG,
    S(hip=[40, 56], torso=-30, hand=[58, 70], hand2=[57, 70], head=-12),
])
ex("good_morning", "Good morning", frames=[
    S(hand=[46, 27], hand2=[45, 27], elbow=-1, elbow2=-1),
    S(hip=[42, 53], torso=-15, hand=[62, 49], hand2=[61, 49], elbow=-1, elbow2=-1, head=-15),
])
ex("clean", "Clean", period=2.4, frames=[
    FLOOR_BB,
    HANG,
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
])
ex("snatch", "Snatch", period=2.4, frames=[
    FLOOR_BB,
    HANG,
    S(hand=[48, -1], hand2=[47, -1]),
])
ex("clean_and_jerk", "Clean and jerk", period=3.2, frames=[
    FLOOR_BB,
    HANG,
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
    S(hip=[48, 62], hand=[49, 10], hand2=[48, 11], foot=[70, G], foot2=[24, 88], knee=-1, knee2=-1, toe2=50),
])
ex("hang_clean", "Hang clean", period=2.0, frames=[
    S(hip=[44, 54], torso=-48, hand=[60, 72], hand2=[59, 72], head=-10),
    S(hand=[57, 26], hand2=[56, 26], elbow=-1, elbow2=-1),
])
ex("hang_snatch", "Hang snatch", period=2.0, frames=[
    S(hip=[44, 54], torso=-48, hand=[60, 72], hand2=[59, 72], head=-10),
    S(hand=[48, -1], hand2=[47, -1]),
])
ex("kb_clean", "Kettlebell clean", period=1.8, frames=[
    S(hip=[40, 56], torso=-28, hand=[50, 74], hand2=[56, 62], head=-15),
    S(hand=[57, 28], hand2=[52, 52], elbow=-1, elbow2=1),
])
ex("kb_snatch", "Kettlebell snatch", period=1.8, frames=[
    S(hip=[40, 56], torso=-28, hand=[50, 74], hand2=[56, 62], head=-15),
    S(hand=[50, -1], hand2=[52, 52], elbow=1, elbow2=1),
])
ex("one_arm_press", "One-arm press", frames=[
    S(hand=[57, 26], hand2=[52, 52], elbow=-1, elbow2=1),
    S(hand=[51, -1], hand2=[52, 52], elbow=1, elbow2=1),
])
ex("windmill", "Windmill", view="front", frames=[
    F(hand=[38, 52], hand2=[62, -2], foot=[40, G], foot2=[62, G], elbow=1, elbow2=-1),
    F(hip=[54, 54], torso=-150, hand=[42, 86], hand2=[60, 2], foot=[40, G], foot2=[62, G], elbow=1, elbow2=-1),
])
TGU = [
    lie(hand=[38, 60], hand2=[30, 89], foot=[74, G], foot2=[90, 88], knee=-1, knee2=1),
    pose(LIEF, hip=[54, 86], torso=220, hand=[36, 46], hand2=[22, 89], foot=[74, G], foot2=[90, 88], knee=-1, knee2=1),
    kneel(hip=[48, 66], torso=270, hand=[46, 12], hand2=[46, 66], foot=[66, G], foot2=[30, 88], knee=-1, knee2=-1, toe=0),
    S(torso=270, hand=[48, -1], hand2=[50, 52]),
]
ex("turkish_get_up", "Turkish get-up", period=5.0, frames=TGU)
ex("halo", "Halo", view="front", goblet=True, loop="cycle", period=2.4, frames=[
    F(hand=[50, 30], hand2=[50, 30], elbow=1, elbow2=-1),
    F(hand=[38, 10], hand2=[38, 10], elbow=1, elbow2=-1),
    F(hand=[50, 2], hand2=[50, 2], elbow=1, elbow2=-1),
    F(hand=[62, 10], hand2=[62, 10], elbow=1, elbow2=-1),
])

# --- Core -----------------------------------------------------------------------------------------
ex("sit_up", "Sit-up", db="none", frames=[
    pose(FLOOR, hand=[38, 80], hand2=[37, 80], elbow=-1, elbow2=-1),
    pose(FLOOR, torso=248, hand=[60, 54], hand2=[59, 54], head=-10, elbow=-1, elbow2=-1),
])
ex("reverse_crunch", "Reverse crunch", db="none", frames=[
    lie(foot=[70, 64], foot2=[69, 65], knee=-1, knee2=-1, toe=-20, toe2=-20),
    lie(hip=[56, 82], foot=[50, 50], foot2=[49, 51], knee=-1, knee2=-1, toe=-60, toe2=-60, torso=175),
])
ex("v_up", "V-up", db="none", period=2.0, frames=[
    lie(hand=[12, 84], hand2=[11, 84], elbow=1, elbow2=1),
    lie(hip=[50, 86], torso=232, hand=[74, 48], hand2=[73, 48], foot=[78, 52], foot2=[77, 53], knee=1, knee2=1, elbow=1, elbow2=1, toe=-40, toe2=-40),
])
ex("flutter_kicks", "Flutter kicks", db="none", period=0.8, frames=[
    lie(foot=[92, 74], foot2=[93, 82], knee=1, knee2=1),
    lie(foot=[93, 82], foot2=[92, 74], knee=1, knee2=1),
])
BIKE_C = lie(torso=-160, hand=[44, 70], hand2=[43, 70], elbow=-1, elbow2=-1, head=-20)
ex("bicycle_crunch", "Bicycle crunch", db="none", period=1.4, frames=[
    pose(BIKE_C, foot=[90, 78], foot2=[66, 66], knee=-1, knee2=-1),
    pose(BIKE_C, foot=[66, 66], foot2=[90, 78], knee=-1, knee2=-1),
])
ex("dead_bug", "Dead bug", db="none", period=2.0, frames=[
    lie(hand=[54, 60], hand2=[12, 84], elbow=1, elbow2=1, foot=[74, 66], foot2=[94, 80], knee=-1, knee2=1),
    lie(hand=[12, 84], hand2=[54, 60], elbow=1, elbow2=1, foot=[94, 80], foot2=[74, 66], knee=1, knee2=-1),
])
ex("russian_twist", "Russian twist", view="front", goblet=True, period=1.6, frames=[
    F(hip=[50, 80], torso=-104, hand=[34, 66], hand2=[34, 66], foot=[40, 82], foot2=[60, 82], knee=1, knee2=-1),
    F(hip=[50, 80], torso=-76, hand=[66, 66], hand2=[66, 66], foot=[40, 82], foot2=[60, 82], knee=1, knee2=-1),
])
ex("ab_rollout", "Ab rollout", db="none", frames=[
    kneel(hip=[46, 68], torso=-55, hand=[60, 86], hand2=[59, 86], foot=[28, 88], foot2=[27, 88], head=-10),
    kneel(hip=[54, 78], torso=-8, hand=[92, 86], hand2=[91, 86], foot=[28, 88], foot2=[27, 88], head=-10),
])
ex("side_plank", "Side plank", view="front", db="none", period=2.6, frames=[
    F(hip=[42, 78], torso=-20, hand=[66, 89], hand2=[60, 52], elbow=1, elbow2=-1, foot=[8, 88], foot2=[8, 86], knee=1, knee2=1),
    F(hip=[42, 72], torso=-24, hand=[66, 89], hand2=[66, 30], elbow=1, elbow2=-1, foot=[8, 88], foot2=[8, 86], knee=1, knee2=1),
])
ex("cable_crunch", "Kneeling cable crunch", frames=[
    kneel(torso=-78, hand=[54, 22], hand2=[53, 22], elbow=-1, elbow2=-1),
    kneel(hip=[48, 68], torso=-12, hand=[68, 62], hand2=[67, 62], elbow=-1, elbow2=-1, head=-30),
])
ex("woodchop", "Wood chop", view="front", period=1.8, frames=[
    F(hand=[74, 8], hand2=[74, 8], torso=-80, elbow=1, elbow2=1, foot=[38, G], foot2=[62, G]),
    F(hand=[30, 70], hand2=[30, 70], torso=-100, hip=[48, 56], elbow=-1, elbow2=-1, foot=[38, G], foot2=[62, G]),
])
ex("pallof_press", "Pallof press", frames=[
    S(hand=[58, 34], hand2=[57, 35], elbow=1, elbow2=1, foot=[56, G], foot2=[44, G]),
    S(hand=[76, 34], hand2=[75, 35], elbow=1, elbow2=1, foot=[56, G], foot2=[44, G]),
])
ex("side_bend_cable", "Side bend", view="front", frames=[
    F(torso=-90, hand=[40, 52], hand2=[58, 16], elbow=1, elbow2=1),
    F(torso=-104, hand=[34, 58], hand2=[52, 12], elbow=1, elbow2=1),
])

# --- Cardio -------------------------------------------------------------------------------------------
run = [
    S(torso=-80, hand=[62, 38], hand2=[36, 50], elbow=-1, elbow2=1, foot=[66, 86], foot2=[30, 74], knee=-1, knee2=-1, toe2=130),
    S(hip=[50, 47], torso=-80, hand=[54, 46], hand2=[46, 44], elbow=1, elbow2=1, foot=[52, 82], foot2=[54, 72], toe=40, toe2=60),
    S(torso=-80, hand=[36, 50], hand2=[62, 38], elbow=1, elbow2=-1, foot=[30, 74], foot2=[66, 86], toe=130),
    S(hip=[50, 47], torso=-80, hand=[46, 44], hand2=[54, 46], elbow=1, elbow2=1, foot=[54, 72], foot2=[52, 82], toe=60, toe2=40),
]
ex("run", "Running", db="none", period=0.8, loop="cycle", frames=run)
ex("walk", "Walking", db="none", period=1.2, loop="cycle", frames=walk)
ex("high_knees", "High knees", db="none", period=0.7, loop="cycle", frames=[
    S(hip=[50, 50], hand=[60, 38], hand2=[40, 50], elbow=-1, elbow2=1, foot=[64, 62], foot2=[48, G], toe=40),
    S(hip=[50, 50], hand=[40, 50], hand2=[60, 38], elbow=1, elbow2=-1, foot=[48, G], foot2=[64, 62], toe2=40),
])
crank = (52, 78)
bike = []
for i in range(8):
    a = i * 45
    bike.append(P(hip=[42, 56], torso=-38, hand=[72, 38], hand2=[71, 39], elbow=1, elbow2=1, head=-15,
                  foot=ring(crank, 8, a), foot2=ring(crank, 8, a + 180), knee=-1, knee2=-1, toe=10, toe2=10))
ex("bike", "Cycling", db="none", period=1.2, loop="cycle", frames=bike,
   props=[{"t": "ring", "p": [24, 78, 12, 0]}, {"t": "ring", "p": [80, 78, 12, 0]}, {"t": "line", "p": [42, 60, 52, 78]},
          {"t": "line", "p": [52, 78, 74, 44]}, {"t": "line", "p": [24, 78, 42, 60]}, {"t": "line", "p": [74, 44, 80, 78]}])
ROW_C = P(hip=[42, 80], torso=-55, hand=[74, 66], hand2=[73, 67], elbow=1, elbow2=1, foot=[72, 84], foot2=[71, 84], knee=-1, knee2=-1, toe=-60, toe2=-60)
ex("rowing_machine", "Rowing machine", props=[{"t": "line", "p": [8, 86, 84, 86]}, {"t": "ring", "p": [88, 74, 7, 0]}], frames=[
    ROW_C,
    pose(ROW_C, hip=[28, 80], torso=-112, hand=[46, 58], hand2=[45, 59], foot=[72, 84], foot2=[71, 84]),
])
ex("elliptical", "Elliptical", db="none", period=1.2, loop="cycle", frames=[
    S(hip=[50, 44], hand=[66, 36], hand2=[48, 34], elbow=1, elbow2=1, foot=[62, 82], foot2=[40, 78], toe=0, toe2=0),
    S(hip=[50, 42], hand=[58, 35], hand2=[58, 35], elbow=1, elbow2=1, foot=[52, 76], foot2=[50, 84], toe=0, toe2=0),
    S(hip=[50, 44], hand=[48, 34], hand2=[66, 36], elbow=1, elbow2=1, foot=[40, 78], foot2=[62, 82], toe=0, toe2=0),
    S(hip=[50, 42], hand=[58, 35], hand2=[58, 35], elbow=1, elbow2=1, foot=[50, 84], foot2=[52, 76], toe=0, toe2=0),
], props=[{"t": "line", "p": [70, 30, 80, 91]}])
ex("stair_climb", "Stair climber", db="none", period=1.2, loop="cycle", props=[{"t": "line", "p": [76, 30, 80, 91]}], frames=[
    S(hip=[50, 46], hand=[72, 34], hand2=[71, 35], elbow=1, elbow2=1, foot=[58, 70], foot2=[48, 86], toe=0),
    S(hip=[52, 42], hand=[72, 34], hand2=[71, 35], elbow=1, elbow2=1, foot=[56, 76], foot2=[54, 78], toe=0, toe2=0),
    S(hip=[50, 46], hand=[72, 34], hand2=[71, 35], elbow=1, elbow2=1, foot=[48, 86], foot2=[58, 70], toe2=0),
    S(hip=[52, 42], hand=[72, 34], hand2=[71, 35], elbow=1, elbow2=1, foot=[54, 78], foot2=[56, 76], toe=0, toe2=0),
])
ex("jump_rope", "Jump rope", view="front", db="none", period=0.6, frames=[
    F(hand=[36, 54], hand2=[64, 54], foot=[47, G], foot2=[53, G]),
    F(hip=[50, 46], hand=[36, 49], hand2=[64, 49], foot=[47, 85], foot2=[53, 85]),
])
SWIM = P(hip=[36, 50], torso=0, head=-10, hand=[88, 50], hand2=[40, 58], elbow=1, elbow2=1, foot=[0, 52], foot2=[1, 46], knee=1, knee2=1, toe=180, toe2=180)
swim = []
for i in range(6):
    a = i * 60
    swim.append(pose(SWIM, hand=ring((62, 50), 26, 180 + a), hand2=ring((62, 50), 26, a), foot=[0, 50 + 4 * math.sin(math.radians(a * 2))], foot2=[1, 50 - 4 * math.sin(math.radians(a * 2))]))
ex("swim", "Swimming", db="none", period=1.6, loop="cycle", frames=swim, props=[{"t": "water", "p": [0, 44, 100, 96]}])
ex("shadow_boxing", "Shadow boxing", db="none", period=0.9, loop="cycle", frames=[
    S(torso=-84, hand=[64, 26], hand2=[60, 28], elbow=1, elbow2=1, foot=[58, G], foot2=[38, G]),
    S(torso=-80, hand=[84, 24], hand2=[60, 28], elbow=1, elbow2=1, foot=[58, G], foot2=[38, G]),
    S(torso=-84, hand=[64, 26], hand2=[60, 28], elbow=1, elbow2=1, foot=[58, G], foot2=[38, G]),
    S(torso=-80, hand=[64, 26], hand2=[83, 24], elbow=1, elbow2=1, foot=[58, G], foot2=[38, G]),
])
ex("battle_ropes", "Battle ropes", period=0.7, frames=[
    S(hip=[44, 60], torso=-70, hand=[66, 40], hand2=[64, 58], elbow=1, elbow2=1, foot=[56, G], foot2=[34, G]),
    S(hip=[44, 60], torso=-70, hand=[66, 58], hand2=[64, 40], elbow=1, elbow2=1, foot=[56, G], foot2=[34, G]),
])
ex("sled_push", "Sled push", db="none", period=1.0, loop="cycle", props=[{"t": "box", "p": [78, 66, 98, 89]}, {"t": "line", "p": [74, 40, 80, 66]}], frames=[
    S(hip=[44, 56], torso=-30, hand=[74, 42], hand2=[73, 43], elbow=1, elbow2=1, foot=[60, 84], foot2=[22, G], knee=-1, knee2=-1, toe2=30),
    S(hip=[46, 54], torso=-30, hand=[74, 42], hand2=[73, 43], elbow=1, elbow2=1, foot=[40, 86], foot2=[40, 82], toe=20, toe2=40),
    S(hip=[44, 56], torso=-30, hand=[74, 42], hand2=[73, 43], elbow=1, elbow2=1, foot=[22, G], foot2=[60, 84], knee=-1, knee2=-1, toe=30),
    S(hip=[46, 54], torso=-30, hand=[74, 42], hand2=[73, 43], elbow=1, elbow2=1, foot=[40, 82], foot2=[40, 86], toe=40, toe2=20),
])
ex("sled_drag", "Sled drag", period=1.4, loop="cycle", props=[{"t": "box", "p": [84, 80, 99, 89]}], frames=[
    S(torso=-100, hand=[68, 52], hand2=[67, 53], elbow=1, elbow2=1, foot=[62, G], foot2=[40, G - 1], toe2=25),
    S(torso=-100, hand=[68, 52], hand2=[67, 53], elbow=1, elbow2=1, foot=[52, G], foot2=[50, 83]),
    S(torso=-100, hand=[68, 52], hand2=[67, 53], elbow=1, elbow2=1, foot=[40, G - 1], foot2=[62, G], toe=25),
    S(torso=-100, hand=[68, 52], hand2=[67, 53], elbow=1, elbow2=1, foot=[50, 83], foot2=[52, G]),
])
ex("tire_flip", "Tire flip", db="none", props=[{"t": "box", "p": [60, 80, 98, 91]}], frames=[
    S(hip=[38, 66], torso=-30, hand=[64, 84], hand2=[63, 84], head=-10, foot=[52, G], foot2=[36, G]),
    S(hip=[52, 50], torso=-70, hand=[82, 30], hand2=[81, 31], foot=[62, G], foot2=[38, G]),
])
ex("stone_load", "Stone load", goblet=True, props=[{"t": "box", "p": [76, 56, 98, 91]}], frames=[
    S(hip=[38, 68], torso=-40, hand=[58, 80], hand2=[58, 80], head=-10),
    S(hip=[50, 48], torso=-96, hand=[64, 52], hand2=[64, 52]),
])
ex("yoke_walk", "Yoke walk", period=1.4, loop="cycle", frames=[pose(f, hand=[46, 27], hand2=[45, 27], elbow=-1, elbow2=-1) for f in walk])
ex("rope_climb", "Rope climb", db="none", period=1.6, loop="cycle", props=[{"t": "line", "p": [60, -6, 60, 91]}], frames=[
    S(hip=[52, 54], hand=[60, 2], hand2=[60, 22], elbow=-1, elbow2=-1, foot=[58, 84], foot2=[50, 86], knee=-1, knee2=-1),
    S(hip=[52, 46], hand=[60, 10], hand2=[60, -2], elbow=-1, elbow2=-1, foot=[58, 72], foot2=[50, 76], knee=-1, knee2=-1),
])

# --- Stretches (slow, held) ----------------------------------------------------------------------
def hold(key, name, a, b, view="side", props=None, db="none", period=5.0):
    ex(key, name, frames=[a, b], view=view, props=props, db=db, period=period)

hold("stretch_toe_touch", "Standing hamstring stretch", S(hand=[56, 40], hand2=[55, 40]),
     S(hip=[42, 52], torso=48, hand=[60, 84], hand2=[59, 84], head=-10))
SEAT_FLOOR = P(hip=[30, 86], torso=-92, hand=[34, 82], hand2=[33, 82], elbow=1, elbow2=1, foot=[68, 88], foot2=[67, 88], knee=1, knee2=1, toe=-70, toe2=-70)
hold("stretch_seated_reach", "Seated hamstring stretch", SEAT_FLOOR, pose(SEAT_FLOOR, torso=-25, hand=[66, 82], hand2=[65, 82], head=-15))
hold("stretch_lying_leg", "Lying hamstring stretch", lie(hand=[60, 60], hand2=[59, 60], elbow=1, elbow2=1, foot=[70, 52], foot2=[92, 88], knee=-1, knee2=1),
     lie(hand=[60, 52], hand2=[59, 52], elbow=1, elbow2=1, foot=[62, 48], foot2=[92, 88], knee=1, knee2=1, toe=-130))
hold("stretch_quad", "Standing quad stretch", S(hand=[48, 54], hand2=[52, 40]),
     S(hand=[40, 64], hand2=[56, 32], foot2=[38, 60], knee2=-1, toe2=-90))
hold("stretch_quad_prone", "Lying quad stretch", prone(hand=[40, 80], hand2=[58, 89]),
     prone(hand=[34, 70], hand2=[58, 89], foot=[34, 66], knee=-1, toe=-100))
hold("stretch_calf_wall", "Calf stretch at a wall", S(hip=[54, 52], torso=-78, hand=[78, 30], hand2=[77, 31], elbow=1, elbow2=1, foot=[64, G], foot2=[36, G]),
     S(hip=[56, 54], torso=-65, hand=[80, 32], hand2=[79, 33], elbow=1, elbow2=1, foot=[64, G], foot2=[30, G]), props=[{"t": "wall", "p": [84, -6, 84, 91]}])
hold("stretch_hip_flexor", "Kneeling hip flexor stretch", kneel(hip=[46, 68], hand=[56, 64], hand2=[55, 64], foot=[70, G], foot2=[28, 88], knee=-1, knee2=-1, toe=0),
     kneel(hip=[52, 72], torso=-96, hand=[48, 10], hand2=[47, 10], foot=[70, G], foot2=[28, 88], knee=-1, knee2=-1, toe=0))
hold("stretch_butterfly", "Seated groin stretch", F(hip=[50, 82], torso=-90, hand=[46, 84], hand2=[54, 84], foot=[47, 88], foot2=[53, 88], knee=1, knee2=-1),
     F(hip=[50, 82], torso=-90, hand=[46, 84], hand2=[54, 84], foot=[47, 88], foot2=[53, 88], knee=1, knee2=-1, head=0), view="front")
hold("stretch_knee_chest", "Knee to chest", lie(hand=[60, 70], hand2=[59, 70], foot=[74, G], foot2=[92, 88], knee=-1, knee2=1),
     lie(hand=[56, 64], hand2=[55, 64], foot=[62, 56], foot2=[92, 88], knee=-1, knee2=1))
hold("stretch_chest", "Chest stretch", S(hand=[52, 52], hand2=[50, 52]),
     S(hand=[28, 40], hand2=[27, 41], elbow=-1, elbow2=-1, torso=-86))
hold("stretch_cross_arm", "Shoulder stretch", F(hand=[41, 52], hand2=[59, 52]),
     F(hand=[66, 28], hand2=[44, 30], elbow=1, elbow2=-1), view="front")
hold("stretch_triceps", "Overhead triceps stretch", F(hand=[41, 52], hand2=[59, 52]),
     F(hand=[54, 14], hand2=[56, 4], elbow=-1, elbow2=1), view="front")
hold("stretch_side", "Standing side stretch", F(hand=[44, 0], hand2=[56, 0], elbow=1, elbow2=-1),
     F(torso=-106, hand=[34, 4], hand2=[44, 2], elbow=1, elbow2=-1), view="front")
CHILD = kneel(hip=[36, 80], torso=-30, hand=[70, 76], hand2=[69, 76], elbow=1, elbow2=1, foot=[20, 88], foot2=[19, 88], head=-10)
hold("stretch_child", "Child's pose", kneel(hip=[44, 68], torso=-70, hand=[64, 88], hand2=[63, 88]), pose(CHILD, hip=[30, 82], torso=-10, hand=[86, 88], hand2=[85, 88], head=10, knee=1, knee2=1))
hold("stretch_cat_cow", "Cat-cow", quad(torso=-8, head=-25), quad(torso=6, head=20), period=4.0)
hold("stretch_twist", "Lying spinal twist", lie(hand=[8, 88], hand2=[6, 88], elbow=1, elbow2=1, foot=[74, G], foot2=[92, 88], knee=-1, knee2=1),
     lie(hand=[8, 88], hand2=[6, 88], elbow=1, elbow2=1, foot=[66, 74], foot2=[92, 88], knee=-1, knee2=1, torso=178))
hold("stretch_neck", "Neck stretch", F(hand=[41, 52], hand2=[59, 52]), F(hand=[41, 52], hand2=[44, 10], head=-30, elbow=1, elbow2=1), view="front", period=4.0)
hold("stretch_overhead", "Overhead reach", S(hand=[52, 52], hand2=[50, 52]), S(hand=[50, -4], hand2=[49, -4], foot=[52, 86], foot2=[48, 86], toe=40, toe2=40))
hold("stretch_lunge_twist", "Lunge with a twist", S(hip=[46, 66], torso=-70, hand=[72, 89], hand2=[70, 89], foot=[70, G], foot2=[18, 86], knee=-1, knee2=1, toe2=40),
     S(hip=[46, 66], torso=-70, hand=[72, 89], hand2=[64, 20], foot=[70, G], foot2=[18, 86], knee=-1, knee2=1, toe2=40))
hold("stretch_wall_lat", "Lat stretch", S(hip=[44, 54], torso=-40, hand=[80, 22], hand2=[79, 23], elbow=1, elbow2=1, foot=[52, G], foot2=[48, G]),
     S(hip=[40, 56], torso=-15, hand=[84, 30], hand2=[83, 31], elbow=1, elbow2=1, foot=[52, G], foot2=[48, G], head=-10), props=[{"t": "wall", "p": [88, -6, 88, 91]}])
ex("hip_circles", "Hip circles", view="front", db="none", loop="cycle", period=2.4, frames=[
    F(hip=[46, 51], hand=[40, 46], hand2=[60, 46]), F(hip=[50, 48], hand=[40, 46], hand2=[60, 46]),
    F(hip=[54, 51], hand=[40, 46], hand2=[60, 46]), F(hip=[50, 54], hand=[40, 46], hand2=[60, 46]),
])
ex("ankle_circles", "Ankle circles", db="none", loop="cycle", period=2.0, frames=[
    S(hand=[52, 52], hand2=[50, 52], foot2=[60, 80], knee2=-1, toe2=a) for a in (0, 60, 120, 60)
])
ex("shoulder_rolls", "Shoulder rolls", view="front", db="none", loop="cycle", period=1.8, frames=[
    F(shrug=0), F(shrug=4), F(shrug=2, hand=[42, 51], hand2=[58, 51]), F(shrug=-1),
])
ex("neck_nod", "Neck flexion", db="none", period=3.0, frames=[
    S(hand=[52, 52], hand2=[50, 52], head=-25),
    S(hand=[52, 52], hand2=[50, 52], head=25),
])
SEAT_HANDS = P(hip=[44, 78], torso=-118, hand=[28, 88], hand2=[27, 88], elbow=1, elbow2=1, foot=[80, 82], foot2=[79, 82], knee=1, knee2=1, toe=-70, toe2=-70)
ex("roll_legs", "Foam roll legs", db="none", props=[{"t": "circle", "p": [64, 84, 5, 0]}], frames=[
    pose(SEAT_HANDS, hip=[38, 78], foot=[82, 80], foot2=[81, 80]),
    pose(SEAT_HANDS, hip=[50, 78], foot=[92, 80], foot2=[91, 80], hand=[36, 88], hand2=[35, 88]),
])
ROLL_BACK = lie(hip=[66, 76], torso=176, hand=[44, 64], hand2=[43, 64], elbow=-1, elbow2=-1, foot=[84, G], foot2=[81, G], knee=-1, knee2=-1)
ex("roll_back", "Foam roll back", db="none", props=[{"t": "circle", "p": [46, 84, 5, 0]}], frames=[
    ROLL_BACK,
    pose(ROLL_BACK, hip=[58, 76], foot=[78, G], foot2=[75, G]),
])
ex("balance", "Balance", db="none", period=3.0, props=[{"t": "box", "p": [34, 86, 66, 91]}], frames=[
    S(hip=[50, 47], torso=-88, hand=[70, 40], hand2=[30, 42], elbow=-1, elbow2=1, foot=[54, 86], foot2=[46, 86]),
    S(hip=[50, 47], torso=-92, hand=[72, 44], hand2=[28, 38], elbow=-1, elbow2=1, foot=[54, 86], foot2=[46, 86]),
])
ex("static_hold", "Hold", frames=[S(hand=[54, 52], hand2=[52, 52]), S(hand=[54, 51], hand2=[52, 51], shrug=1)], period=3.0)
ex("chest_squeeze", "Chest squeeze", view="front", db="none", period=2.4, frames=[
    F(hand=[47, 32], hand2=[53, 32], elbow=1, elbow2=-1),
    F(hand=[49, 32], hand2=[51, 32], elbow=1, elbow2=-1, shrug=1),
])
ex("svend_press", "Plate press", goblet=True, frames=[
    S(hand=[60, 34], hand2=[60, 34], elbow=1, elbow2=1),
    S(hand=[76, 34], hand2=[76, 34], elbow=1, elbow2=1),
])
ex("slam", "Ball slam", goblet=True, period=1.4, frames=[
    S(hand=[52, -2], hand2=[52, -2], foot=[54, 86], foot2=[50, 86], toe=40, toe2=40),
    S(hip=[42, 66], torso=-40, hand=[70, 84], hand2=[70, 84], head=-15),
])
ex("chest_pass", "Chest pass", goblet=True, period=1.2, frames=[
    S(hand=[60, 34], hand2=[60, 34], elbow=1, elbow2=1, foot=[56, G], foot2=[40, G]),
    S(torso=-80, hand=[80, 30], hand2=[80, 30], elbow=1, elbow2=1, foot=[60, G], foot2=[40, G]),
])
ex("wrist_roller", "Wrist roller", frames=[
    S(hand=[76, 30], hand2=[75, 31], elbow=1, elbow2=1),
    S(hand=[76, 28], hand2=[75, 29], elbow=1, elbow2=1),
], period=1.2)
ex("superman", "Superman", db="none", period=3.0, frames=[
    prone(hand=[88, 89], hand2=[86, 89], elbow=1, elbow2=1, head=0),
    prone(hand=[88, 76], hand2=[86, 76], elbow=1, elbow2=1, foot=[6, 80], foot2=[7, 80], head=-20),
])
ex("inchworm", "Inchworm", db="none", period=3.2, frames=[
    S(hip=[38, 52], torso=50, hand=[60, 88], hand2=[59, 88], head=-10, foot=[46, G], foot2=[44, G]),
    pose(PUSH_UP, hip=[44, 72], torso=-20, foot=[12, 88], foot2=[11, 88], hand=[70, 89], hand2=[69, 89], knee=-1, knee2=-1),
])
ex("external_rotation", "Shoulder rotation", view="front", frames=[
    F(hand=[46, 40], hand2=[59, 52], elbow=-1, elbow2=-1),
    F(hand=[28, 38], hand2=[59, 52], elbow=-1, elbow2=-1),
])
