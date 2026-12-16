"""Prototype: a solid, shaded figure for the same pose data, with the working muscles lit. Writes a preview GIF.

Run from tools/: python3 solid.py out.gif bench_press goblet_squat one_arm_row
"""
import json, math, os, sys
import cairocffi as cairo
from PIL import Image
import render as R

L = R.L
NEAR = (0.20, 0.23, 0.31)
FAR = (0.62, 0.65, 0.73)
SKIN_N = NEAR
LIT = (1.0, 0.42, 0.10)
IRON = (0.22, 0.24, 0.29)
PLATE = (0.30, 0.33, 0.40)
BENCH = (0.55, 0.58, 0.66)
PAD = (0.36, 0.40, 0.50)

# Which body parts light up, by exercise (from the library's primary and secondary muscles).
MUSCLES = {
    "bench_press": {"chest", "triceps", "front_delt"},
    "goblet_squat": {"quads", "glutes"},
    "one_arm_row": {"lats", "biceps", "rear_delt"},
    "romanian_deadlift": {"hamstrings", "glutes", "lower_back"},
    "seated_shoulder_press": {"front_delt", "triceps"},
    "biceps_curl": {"biceps"},
    "lateral_raise": {"front_delt"},
    "push_up": {"chest", "triceps"},
}

PARTS = {"chest": "chest", "shoulders": "front_delt", "triceps": "triceps", "biceps": "biceps", "forearms": "forearms",
         "abdominals": "abs", "lats": "lats", "middle back": "lats", "lower back": "lower_back", "traps": "traps", "neck": "traps",
         "quadriceps": "quads", "hamstrings": "hamstrings", "glutes": "glutes", "calves": "calves", "adductors": "quads", "abductors": "quads"}


def lit_for(muscles):
    return sorted({PARTS[m] for m in muscles if m in PARTS})


def resolve(anims, key):
    """A variant gets its base motion's frames and props, with its own equipment and anchors."""
    a = anims[key]
    if "base" not in a:
        return a
    out = dict(anims[a["base"]])
    out.update({k: v for k, v in a.items() if k != "base"})
    return out


def skeleton(ex, p):
    """Named joints for one pose, using the app's geometry rules."""
    if ex.get("pair"):
        p = dict(p, hand2=p["hand"], elbow2=p.get("elbow", 1))
    front = ex["view"] == "front"
    hip = tuple(p["hip"])
    t = p["torso"]
    tx, ty = R.d(t)
    sh = (hip[0] + L["torso"] * tx, hip[1] + L["torso"] * ty)
    hx, hy = R.d(t + p.get("head", 0))
    head = (sh[0] + (L["neck"] + L["head"]) * hx, sh[1] + (L["neck"] + L["head"]) * hy)
    if front:
        px, py = R.d(t + 90)
        shrug = p.get("shrug", 0)
        sh1, sh2 = (sh[0] + 7 * px, sh[1] + 7 * py - shrug), (sh[0] - 7 * px, sh[1] - 7 * py - shrug)
        hp1, hp2 = (hip[0] + 4 * px, hip[1] + 4 * py), (hip[0] - 4 * px, hip[1] - 4 * py)
        if sh1[0] > sh2[0]:
            sh1, sh2, hp1, hp2 = sh2, sh1, hp2, hp1
    else:
        sh1 = sh2 = sh
        hp1 = hp2 = hip
    k2, a2 = R.ik(hp2, p.get("foot2", p["foot"]), L["thigh"], L["shin"], p.get("knee2", p.get("knee", -1)))
    k1, a1 = R.ik(hp1, p["foot"], L["thigh"], L["shin"], p.get("knee", -1))
    e2, w2 = R.ik(sh2, p.get("hand2", p["hand"]), L["upper"], L["fore"], p.get("elbow2", p.get("elbow", 1)))
    e1, w1 = R.ik(sh1, p["hand"], L["upper"], L["fore"], p.get("elbow", 1))
    if front:
        t1, t2 = (a1[0] - 4, a1[1] + 1), (a2[0] + 4, a2[1] + 1)
    else:
        fx, fy = R.d(p.get("toe", 0)); t1 = (a1[0] + L["foot"] * fx, a1[1] + L["foot"] * fy)
        fx, fy = R.d(p.get("toe2", p.get("toe", 0))); t2 = (a2[0] + L["foot"] * fx, a2[1] + L["foot"] * fy)
    return dict(front=front, hip=hip, t=t, sh=sh, head=head, sh1=sh1, sh2=sh2, hp1=hp1, hp2=hp2,
                k1=k1, a1=a1, t1=t1, k2=k2, a2=a2, t2=t2, e1=e1, w1=w1, e2=e2, w2=w2)


def capsule(cr, a, b, ra, rb):
    """A tapered limb: two circles joined by their outer tangents."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    dist = math.hypot(dx, dy) or 0.001
    ang = math.atan2(dy, dx)
    k = max(-1.0, min(1.0, (ra - rb) / dist))
    off = math.acos(k)
    cr.new_path()
    cr.arc(a[0], a[1], ra, ang + off, ang - off + 2 * math.pi)
    cr.arc(b[0], b[1], rb, ang - off, ang + off)
    cr.close_path()


def fill(cr, col, alpha=1.0):
    cr.set_source_rgba(*col, alpha)
    cr.fill()


def torso_side(cr, s, lit_front, lit_back, lit_low_back):
    """Side view: pelvis, waist and chest as one smooth shape, chest to the front."""
    hip, sh = s["hip"], s["sh"]
    t = s["t"]
    nx, ny = R.d(t + 90)  # toward the front of the body (the figure faces right)
    ax, ay = sh[0] - hip[0], sh[1] - hip[1]

    def at(f, w):
        return (hip[0] + ax * f + nx * w, hip[1] + ay * f + ny * w)

    front = [at(0.0, 4.5), at(0.35, 3.8), at(0.7, 6.2), at(0.95, 5.0)]
    back = [at(0.95, -4.6), at(0.7, -5.0), at(0.35, -4.0), at(0.0, -6.0)]
    pts = front + back

    def smooth_path(points):
        cr.new_path()
        n = len(points)
        mids = [((points[i][0] + points[(i + 1) % n][0]) / 2, (points[i][1] + points[(i + 1) % n][1]) / 2) for i in range(n)]
        cr.move_to(*mids[-1])
        for i in range(n):
            cr.curve_to(points[i][0], points[i][1], points[i][0], points[i][1], mids[i][0], mids[i][1])
        cr.close_path()

    smooth_path(pts)
    fill(cr, NEAR)
    # Lit muscles: chest (front, upper), back (upper back half), lower back.
    if lit_front:
        smooth_path([at(0.55, 0.2), at(0.7, 6.0), at(0.93, 4.8), at(0.9, 0.2)])
        fill(cr, LIT, 0.95)
    if lit_back:
        smooth_path([at(0.5, -0.2), at(0.92, -0.2), at(0.92, -4.4), at(0.7, -4.8), at(0.5, -4.2)])
        fill(cr, LIT, 0.95)
    if lit_low_back:
        smooth_path([at(0.12, -0.5), at(0.5, -0.5), at(0.5, -4.0), at(0.3, -4.0), at(0.12, -5.0)])
        fill(cr, LIT, 0.9)


def smooth_path(cr, points):
    cr.new_path()
    n = len(points)
    mids = [((points[i][0] + points[(i + 1) % n][0]) / 2, (points[i][1] + points[(i + 1) % n][1]) / 2) for i in range(n)]
    cr.move_to(*mids[-1])
    for i in range(n):
        cr.curve_to(points[i][0], points[i][1], points[i][0], points[i][1], mids[i][0], mids[i][1])
    cr.close_path()


def torso_front(cr, s, m):
    """Front view: shoulders wider than the waist, a little flare at the hips."""
    sc = ((s["sh1"][0] + s["sh2"][0]) / 2, (s["sh1"][1] + s["sh2"][1]) / 2)
    hc = s["hip"]
    ax, ay = sc[0] - hc[0], sc[1] - hc[1]
    n = math.hypot(ax, ay) or 1
    ux, uy = ax / n, ay / n
    px, py = -uy, ux

    def at(f, w):
        return (hc[0] + ax * f + px * w, hc[1] + ay * f + py * w)

    pts = [at(1.04, 6.0), at(0.98, 9.0), at(0.62, 6.6), at(0.25, 5.2), at(-0.06, 6.0),
           at(-0.06, -6.0), at(0.25, -5.2), at(0.62, -6.6), at(0.98, -9.0), at(1.04, -6.0)]
    smooth_path(cr, pts)
    fill(cr, NEAR)
    if "chest" in m:
        smooth_path(cr, [at(0.62, 5.5), at(0.92, 7.0), at(0.92, -7.0), at(0.62, -5.5)]); fill(cr, LIT, 0.95)
    if "abs" in m:
        smooth_path(cr, [at(0.18, 3.6), at(0.55, 4.0), at(0.55, -4.0), at(0.18, -3.6)]); fill(cr, LIT, 0.9)
    if "lats" in m:
        for sgn in (1, -1):
            smooth_path(cr, [at(0.45, sgn * 4.8), at(0.9, sgn * 8.0), at(0.62, sgn * 6.4)]); fill(cr, LIT, 0.9)
    if "traps" in m:
        smooth_path(cr, [at(1.02, 5.0), at(1.12, 2.0), at(1.12, -2.0), at(1.02, -5.0), at(0.95, 0)]); fill(cr, LIT, 0.9)


def draw_figure(cr, ex, p):
    s = skeleton(ex, p)
    m = set(ex["lit"]) if "lit" in ex else MUSCLES.get(ex["key"], set())
    # Soft shadow on the floor under the feet.
    cx = (s["a1"][0] + s["a2"][0]) / 2
    grad = cairo.RadialGradient(cx, 91.5, 1, cx, 91.5, 22)
    grad.add_color_stop_rgba(0, 0, 0, 0, 0.16)
    grad.add_color_stop_rgba(1, 0, 0, 0, 0)
    cr.save(); cr.translate(cx, 91.5); cr.scale(1, 0.18); cr.translate(-cx, -91.5)
    cr.arc(cx, 91.5, 22, 0, 2 * math.pi); cr.set_source(grad); cr.fill(); cr.restore()

    def leg(hp, k, a, toe, col, near):
        lit_th = ("quads" in m or "hamstrings" in m) and near or ("quads" in m or "hamstrings" in m)
        capsule(cr, hp, k, 4.9, 3.6); fill(cr, LIT if ("quads" in m or "hamstrings" in m) else col, 1 if near else 0.55 if ("quads" in m or "hamstrings" in m) else 1)
        capsule(cr, k, a, 3.6, 2.4); fill(cr, LIT if "calves" in m else col, 1 if near else 0.55 if "calves" in m else 1)
        capsule(cr, a, toe, 2.2, 1.7); fill(cr, col)

    def arm(sh, e, w, col, near):
        up = {"biceps", "triceps"} & m
        capsule(cr, sh, e, 3.4, 2.7); fill(cr, LIT if up else col, 1 if near else 0.55 if up else 1)
        capsule(cr, e, w, 2.7, 2.0); fill(cr, LIT if "forearms" in m else col)
        cr.arc(w[0], w[1], 2.3, 0, 2 * math.pi); fill(cr, col)
        if {"front_delt", "rear_delt"} & m:
            cr.arc(sh[0], sh[1], 3.6, 0, 2 * math.pi); fill(cr, LIT, 1 if near else 0.55)

    # Far side first, paler; then torso and head; then the near side.
    leg(s["hp2"], s["k2"], s["a2"], s["t2"], FAR, False)
    arm(s["sh2"], s["e2"], s["w2"], FAR, False)
    draw_eq(cr, ex, s, False)
    if s["front"]:
        torso_front(cr, s, m)
    else:
        torso_side(cr, s, "chest" in m, "lats" in m, "lower_back" in m)
        if "glutes" in m:
            nx, ny = R.d(s["t"] + 90)
            gx, gy = s["hip"][0] - nx * 2.6, s["hip"][1] - ny * 2.6
            cr.arc(gx, gy, 4.6, 0, 2 * math.pi); fill(cr, LIT)
    # Neck and head.
    capsule(cr, s["sh"], s["head"], 2.3, 2.3); fill(cr, NEAR)
    cr.arc(s["head"][0], s["head"][1], L["head"], 0, 2 * math.pi); fill(cr, NEAR)
    leg(s["hp1"], s["k1"], s["a1"], s["t1"], NEAR, True)
    arm(s["sh1"], s["e1"], s["w1"], NEAR, True)
    draw_eq(cr, ex, s, True)


BAND = (0.16, 0.62, 0.56)
WATER = (0.55, 0.75, 0.95)


def draw_props(cr, ex, behind=True):
    """Benches, boxes, bars, frames; behind=True draws what sits behind the figure."""
    cr.set_line_cap(cairo.LINE_CAP_ROUND)
    eq = ex.get("eq", "db")
    if behind and eq == "cable":
        for k in ("anchor", "anchor2"):
            a = ex.get(k)
            if a:
                cr.set_source_rgb(0.80, 0.82, 0.86); cr.set_line_width(2.2)
                cr.move_to(a[0], -6); cr.line_to(a[0], 91); cr.stroke()
    for pr in ex["props"]:
        t = pr["t"]
        x1, y1, x2, y2 = pr["p"]
        if behind != (t in ("water", "wall", "ring", "line", "leg")):
            continue
        if t == "pad":
            cr.set_line_width(5.5); cr.set_source_rgb(*PAD)
            cr.move_to(x1, y1 + 2.8); cr.line_to(x2, y2 + 2.8); cr.stroke()
        elif t == "leg":
            cr.set_line_width(2.4); cr.set_source_rgb(*BENCH)
            cr.move_to(x1, y1); cr.line_to(x2, y2); cr.stroke()
            cr.move_to(x2 - 4, y2); cr.line_to(x2 + 4, y2); cr.stroke()
        elif t == "line":
            cr.set_line_width(2.0); cr.set_source_rgb(*BENCH)
            cr.move_to(x1, y1); cr.line_to(x2, y2); cr.stroke()
        elif t == "box":
            r = 2.0
            cr.new_path(); cr.arc(x1 + r, y1 + r, r, math.pi, 1.5 * math.pi); cr.arc(x2 - r, y1 + r, r, 1.5 * math.pi, 2 * math.pi)
            cr.arc(x2 - r, y2 - r, r, 0, 0.5 * math.pi); cr.arc(x1 + r, y2 - r, r, 0.5 * math.pi, math.pi); cr.close_path()
            fill(cr, (0.74, 0.76, 0.81))
        elif t == "bar":
            cr.arc(x1, y1, 1.8, 0, 2 * math.pi); fill(cr, IRON)
        elif t == "ring":
            cr.set_line_width(1.8); cr.set_source_rgb(*BENCH); cr.arc(x1, y1, x2, 0, 2 * math.pi); cr.stroke()
        elif t == "circle":
            cr.arc(x1, y1, x2, 0, 2 * math.pi); fill(cr, PAD)
        elif t == "wall":
            cr.set_line_width(3); cr.set_source_rgb(0.82, 0.83, 0.87); cr.move_to(x1, y1); cr.line_to(x2, y2); cr.stroke()
        elif t == "water":
            cr.rectangle(x1, y1, x2 - x1, y2 - y1); fill(cr, WATER, 0.28)


def draw_eq(cr, ex, s, near):
    """What's in the hands: dumbbells, a barbell, kettlebells, a cable or band to its anchor..."""
    eq = ex.get("eq", "db")
    w1, w2 = s["w1"], s["w2"]
    w = w1 if near else w2
    mid = ((w1[0] + w2[0]) / 2, (w1[1] + w2[1]) / 2)
    together = math.hypot(w1[0] - w2[0], w1[1] - w2[1]) < 4
    if eq == "none":
        return
    if eq == "db":
        style = ex.get("db", "end")
        if ex.get("goblet"):
            if not near:
                return
            cr.save(); cr.translate(*mid)
            cr.rectangle(-0.9, -6, 1.8, 12); fill(cr, (0.55, 0.57, 0.62))
            for sy in (-6.5, 6.5):
                cr.rectangle(-4, sy - 1.6, 8, 3.2); fill(cr, IRON)
            cr.restore()
            return
        if style == "none":
            return
        if style == "bar":
            cr.save(); cr.translate(*w)
            cr.rectangle(-5.5, -0.9, 11, 1.8); fill(cr, (0.55, 0.57, 0.62) if near else (0.72, 0.74, 0.78))
            for sx in (-5, 5):
                cr.rectangle(sx - 1.4, -3.8, 2.8, 7.6); fill(cr, IRON if near else (0.55, 0.58, 0.64))
            cr.restore()
            return
        cr.arc(w[0], w[1], 4.2, 0, 2 * math.pi); fill(cr, IRON if near else (0.55, 0.58, 0.64))
        cr.arc(w[0], w[1], 2.8, 0, 2 * math.pi); fill(cr, PLATE if near else (0.66, 0.69, 0.75))
        cr.arc(w[0], w[1], 1.0, 0, 2 * math.pi); fill(cr, (0.75, 0.77, 0.82))
        return
    if eq in ("bb", "ez"):
        r = 7.5 if eq == "bb" else 5.2
        if s["front"]:
            if not near:
                return
            dx, dy = w2[0] - w1[0], w2[1] - w1[1]
            n = math.hypot(dx, dy) or 1
            ux, uy = dx / n, dy / n
            a = (w1[0] - ux * 16, w1[1] - uy * 16); b = (w2[0] + ux * 16, w2[1] + uy * 16)
            cr.set_line_width(1.6); cr.set_source_rgb(0.55, 0.57, 0.62); cr.move_to(*a); cr.line_to(*b); cr.stroke()
            for e in (a, b):
                cr.save(); cr.translate(*e); cr.rotate(math.atan2(uy, ux)); cr.rectangle(-1.6, -r, 3.2, 2 * r); fill(cr, IRON); cr.restore()
            return
        if not near:
            return
        cr.arc(w1[0], w1[1], r, 0, 2 * math.pi); fill(cr, IRON)
        cr.arc(w1[0], w1[1], r * 0.62, 0, 2 * math.pi); fill(cr, PLATE)
        cr.arc(w1[0], w1[1], 1.3, 0, 2 * math.pi); fill(cr, (0.8, 0.82, 0.86))
        return
    if eq == "kb":
        pts = [mid] if (together or ex.get("goblet")) else [w]
        if (together or ex.get("goblet")) and not near:
            return
        for (x, y) in pts:
            cr.set_line_width(1.3); cr.set_source_rgb(*(IRON if near else (0.55, 0.58, 0.64)))
            cr.arc(x, y + 2.0, 2.0, math.pi, 2 * math.pi); cr.stroke()
            cr.arc(x, y + 5.6, 4.0, 0, 2 * math.pi); fill(cr, IRON if near else (0.55, 0.58, 0.64))
        return
    if eq == "stone":
        if near:
            cr.arc(mid[0], mid[1] - 2, 8.5, 0, 2 * math.pi); fill(cr, (0.58, 0.60, 0.64))
        return
    if eq in ("mb", "plate", "wheel"):
        if not near:
            return
        if eq == "mb":
            cr.arc(mid[0], mid[1], 5.6, 0, 2 * math.pi); fill(cr, (0.45, 0.30, 0.22))
            cr.set_line_width(0.7); cr.set_source_rgba(1, 1, 1, 0.35); cr.arc(mid[0], mid[1], 5.6, 0.6, 2.4); cr.stroke()
        elif eq == "plate":
            cr.arc(mid[0], mid[1], 7.0, 0, 2 * math.pi); fill(cr, IRON)
            cr.arc(mid[0], mid[1], 1.6, 0, 2 * math.pi); fill(cr, (0.8, 0.82, 0.86))
        else:
            cr.arc(mid[0], mid[1] + 1, 4.2, 0, 2 * math.pi); fill(cr, IRON)
            cr.arc(mid[0], mid[1] + 1, 1.4, 0, 2 * math.pi); fill(cr, (0.8, 0.82, 0.86))
        return
    if eq in ("cable", "band", "rope", "strap"):
        anchor = ex.get("anchor2") if (not near and ex.get("anchor2")) else ex.get("anchor")
        src = w if (ex.get("anchor2") or not together) else mid
        if not near and not ex.get("anchor2") and together:
            return
        if anchor:
            if eq == "rope":
                cr.set_line_width(1.8); cr.set_source_rgb(0.30, 0.28, 0.26)
                cx, cy = (src[0] + anchor[0]) / 2, max(src[1], anchor[1]) + 8
                cr.move_to(*src); cr.curve_to(cx, cy, cx, cy, anchor[0], anchor[1]); cr.stroke()
            else:
                cr.set_line_width(0.9 if eq == "cable" else 1.6)
                cr.set_source_rgb(*((0.35, 0.37, 0.42) if eq in ("cable", "strap") else BAND))
                cr.move_to(*src); cr.line_to(*anchor); cr.stroke()
                cr.arc(anchor[0], anchor[1], 2.0, 0, 2 * math.pi); fill(cr, IRON)
        cr.arc(src[0], src[1], 1.8, 0, 2 * math.pi); fill(cr, IRON)
        return
    if eq == "machine":
        cr.arc(w[0], w[1], 2.0, 0, 2 * math.pi); fill(cr, IRON if near else (0.55, 0.58, 0.64))


def pose_at(ex, u, hold=0.12):
    fr = ex["frames"]
    if len(fr) == 1:
        return fr[0]
    w = u % 1.0
    if ex["loop"] == "cycle":
        pos = w * len(fr)
        i = int(pos) % len(fr)
        return R.interp(fr[i], fr[(i + 1) % len(fr)], pos - int(pos))
    half = w * 2 if w < 0.5 else (1 - w) * 2
    # Short holds at both ends, then a smoother ease in between.
    h = min(1.0, max(0.0, (half - hold) / (1 - 2 * hold)))
    h = h * h * h * (h * (h * 6 - 15) + 10)
    pos = h * (len(fr) - 1)
    i = min(int(pos), len(fr) - 2)
    return R.interp(fr[i], fr[i + 1], pos - i)


def render_frame(ex, u, size=240, bg=(0.96, 0.96, 0.98)):
    surf = cairo.ImageSurface(cairo.FORMAT_RGB24, size, size)
    cr = cairo.Context(surf)
    cr.set_source_rgb(*bg); cr.paint()
    sc = size / 102
    cr.scale(sc, sc); cr.translate(0, 6)
    cr.set_source_rgb(0.84, 0.85, 0.88); cr.set_line_width(0.8); cr.move_to(2, 92.2); cr.line_to(98, 92.2); cr.stroke()
    draw_props(cr, ex, True)
    draw_props(cr, ex, False)
    draw_figure(cr, ex, pose_at(ex, u))
    return Image.frombuffer("RGBA", (size, size), bytes(surf.get_data()), "raw", "BGRA", 0, 1).convert("RGB")


def render_old(ex, u, size=240):
    img = Image.new("RGB", (300, 306), "white")
    fr = ex["frames"]
    w = u % 1.0
    half = w * 2 if w < 0.5 else (1 - w) * 2
    h = half * half * (3 - 2 * half)
    pos = h * (len(fr) - 1); i = min(int(pos), len(fr) - 2)
    R.draw(ex, R.interp(fr[i], fr[i + 1], pos - i), img, 0, 0)
    return img.resize((size, int(size * 306 / 300))).crop((0, 0, size, size))


if __name__ == "__main__":
    out = sys.argv[1]
    keys = sys.argv[2:]
    anims = {a["key"]: a for a in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "anims.json")))}
    exs = [anims[k] for k in keys]
    n = 40
    size = 240
    frames = []
    from PIL import ImageDraw
    for f in range(n):
        u = f / n
        sheet = Image.new("RGB", (len(exs) * (size + 12) + 12, 2 * size + 3 * 12 + 40), "white")
        g = ImageDraw.Draw(sheet)
        g.text((12, 4), "Now", fill=(90, 90, 100))
        g.text((12, size + 26), "New", fill=(90, 90, 100))
        for i, e in enumerate(exs):
            x = 12 + i * (size + 12)
            sheet.paste(render_old(e, u, size), (x, 18))
            sheet.paste(render_frame(e, u, size), (x, size + 40))
        frames.append(sheet)
    frames[0].save(out, save_all=True, append_images=frames[1:], duration=int(exs[0]["period"] * 1000 / n), loop=0)
    frames[n // 4].save(out.replace(".gif", ".png"))
    print("ok")
