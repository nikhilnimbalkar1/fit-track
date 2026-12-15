"""Preview renderer: the same geometry as the app's Kotlin engine, drawn with PIL."""
import json, os, math, sys
from PIL import Image, ImageDraw, ImageFont

L = dict(torso=26, neck=3, head=6, upper=14, fore=13, thigh=19, shin=19, foot=6)
Y0 = -6  # view box top
S = 3    # pixels per unit


def d(a):
    r = math.radians(a)
    return math.cos(r), math.sin(r)


def ik(root, target, l1, l2, sign):
    dx, dy = target[0] - root[0], target[1] - root[1]
    dist = math.hypot(dx, dy)
    dist = max(abs(l1 - l2) + 0.01, min(l1 + l2 - 0.01, dist))
    base = math.degrees(math.atan2(dy, dx))
    c = (l1 * l1 + dist * dist - l2 * l2) / (2 * l1 * dist)
    a = math.degrees(math.acos(max(-1, min(1, c))))
    jx, jy = d(base + sign * a)
    joint = (root[0] + l1 * jx, root[1] + l1 * jy)
    ex, ey = d(base)
    end = (root[0] + dist * ex, root[1] + dist * ey)
    return joint, end


def lerp(a, b, t):
    if isinstance(a, list):
        return [lerp(x, y, t) for x, y in zip(a, b)]
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        return a + (b - a) * t
    return a


def interp(p, q, t):
    out = {}
    for k in p:
        out[k] = lerp(p[k], q.get(k, p[k]), t) if k in q else p[k]
    return out


def geometry(ex, p):
    """Returns draw ops: ("line", x1, y1, x2, y2, width, layer), ("circle", x, y, r, layer), ("db", x, y, angle, style)."""
    ops = []
    front = ex["view"] == "front"
    hip = p["hip"]
    t = p["torso"]
    tx, ty = d(t)
    shoulder = (hip[0] + L["torso"] * tx, hip[1] + L["torso"] * ty)
    shrug = p.get("shrug", 0)
    hx, hy = d(t + p.get("head", 0))
    head = (shoulder[0] + (L["neck"] + L["head"]) * hx, shoulder[1] + (L["neck"] + L["head"]) * hy - shrug * 0)
    if front:
        px, py = d(t + 90)  # across the body
        sh1 = (shoulder[0] + 7 * px, shoulder[1] + 7 * py - shrug)
        sh2 = (shoulder[0] - 7 * px, shoulder[1] - 7 * py - shrug)
        hp1 = (hip[0] + 4 * px, hip[1] + 4 * py)
        hp2 = (hip[0] - 4 * px, hip[1] - 4 * py)
        # screen-left limbs belong to hand/foot: pick the shoulder with the smaller x
        if sh1[0] > sh2[0]:
            sh1, sh2 = sh2, sh1
            hp1, hp2 = hp2, hp1
    else:
        sh1 = sh2 = shoulder
        hp1 = hp2 = hip
    layer_back = "back" if not front else "main"

    def limb(root, target, l1, l2, sign, layer):
        j, e = ik(root, target, l1, l2, sign)
        ops.append(("line", root[0], root[1], j[0], j[1], 4.6, layer))
        ops.append(("line", j[0], j[1], e[0], e[1], 4.2, layer))
        return e

    # back leg and arm first
    f2 = limb(hp2, p.get("foot2", p["foot"]), L["thigh"], L["shin"], p.get("knee2", p.get("knee", -1)), layer_back)
    toe2 = p.get("toe2", p.get("toe", 0 if not front else 90))
    if front:
        ops.append(("line", f2[0], f2[1], f2[0] + 4, f2[1] + 1, 3.6, layer_back))
    else:
        fx, fy = d(toe2)
        ops.append(("line", f2[0], f2[1], f2[0] + L["foot"] * fx, f2[1] + L["foot"] * fy, 3.6, layer_back))
    h2 = limb(sh2, p.get("hand2", p["hand"]), L["upper"], L["fore"], p.get("elbow2", p.get("elbow", 1)), layer_back)
    # torso and head
    if front:
        ops.append(("line", (sh1[0] + sh2[0]) / 2, (sh1[1] + sh2[1]) / 2, hip[0], hip[1], 7.5, "main"))
        ops.append(("line", sh1[0], sh1[1], sh2[0], sh2[1], 5, "main"))
        ops.append(("line", hp1[0], hp1[1], hp2[0], hp2[1], 5, "main"))
    else:
        ops.append(("line", hip[0], hip[1], shoulder[0], shoulder[1], 7.5, "main"))
    ops.append(("circle", head[0], head[1], L["head"], "main"))
    f1 = limb(hp1, p["foot"], L["thigh"], L["shin"], p.get("knee", -1), "main")
    toe = p.get("toe", 0)
    if front:
        ops.append(("line", f1[0], f1[1], f1[0] - 4, f1[1] + 1, 3.6, "main"))
    else:
        fx, fy = d(toe)
        ops.append(("line", f1[0], f1[1], f1[0] + L["foot"] * fx, f1[1] + L["foot"] * fy, 3.6, "main"))
    h1 = limb(sh1, p["hand"], L["upper"], L["fore"], p.get("elbow", 1), "main")
    style = ex.get("db", "end")
    if ex.get("goblet"):
        ops.append(("db", (h1[0] + h2[0]) / 2, (h1[1] + h2[1]) / 2, 90, "bar"))
    elif style != "none":
        ops.append(("db", h2[0], h2[1], 0, style + "_back"))
        ops.append(("db", h1[0], h1[1], 0, style))
    return ops


def draw(ex, p, img, ox, oy, scale=S):
    g = ImageDraw.Draw(img)
    def X(x): return ox + x * scale
    def Y(y): return oy + (y - Y0) * scale
    g.line([X(4), Y(91.5), X(96), Y(91.5)], fill=(180, 180, 180), width=int(1.5 * scale))
    for pr in ex["props"]:
        x1, y1, x2, y2 = pr["p"]
        w = 4 if pr["t"] == "pad" else 2
        g.line([X(x1), Y(y1 + (2.5 if pr["t"] == "pad" else 0)), X(x2), Y(y2 + (2.5 if pr["t"] == "pad" else 0))], fill=(150, 150, 170), width=int(w * scale))
    for op in geometry(ex, p):
        if op[0] == "line":
            _, x1, y1, x2, y2, w, layer = op
            col = (40, 40, 60) if layer == "main" else (150, 150, 175)
            g.line([X(x1), Y(y1), X(x2), Y(y2)], fill=col, width=int(w * scale))
            for (x, y) in ((x1, y1), (x2, y2)):
                r = w * scale / 2
                g.ellipse([X(x) - r, Y(y) - r, X(x) + r, Y(y) + r], fill=col)
        elif op[0] == "circle":
            _, x, y, r, layer = op
            g.ellipse([X(x - r), Y(y - r), X(x + r), Y(y + r)], fill=(40, 40, 60))
        elif op[0] == "db":
            _, x, y, ang, style = op
            col = (220, 90, 30) if not style.endswith("_back") else (235, 170, 130)
            if style.startswith("end"):
                r = 3.6
                g.ellipse([X(x - r), Y(y - r), X(x + r), Y(y + r)], fill=col)
            else:
                bx, by = d(ang)
                g.line([X(x - 6 * bx), Y(y - 6 * by), X(x + 6 * bx), Y(y + 6 * by)], fill=col, width=int(2 * scale))
                for s in (-1, 1):
                    cx, cy = x + s * 5 * bx, y + s * 5 * by
                    px, py = -by, bx
                    g.line([X(cx - 3.5 * px), Y(cy - 3.5 * py), X(cx + 3.5 * px), Y(cy + 3.5 * py)], fill=col, width=int(3.5 * scale))


def sheet(anims, out, cols=4):
    cell = 100 * S
    rows = (len(anims) + cols - 1) // cols
    img = Image.new("RGB", (cols * (cell * 3 + 20), rows * (int(102 * S) + 30)), "white")
    g = ImageDraw.Draw(img)
    for i, ex in enumerate(anims):
        c, r = i % cols, i // cols
        ox, oy = c * (cell * 3 + 20), r * (int(102 * S) + 30)
        fr = ex["frames"]
        p0, p1 = fr[0], fr[1]
        if len(fr) == 2:
            mids = [p0, interp(p0, p1, 0.5), p1]
        elif ex["loop"] == "pingpong":
            mids = [fr[0], fr[len(fr) // 2], fr[-1]]
        else:
            mids = [fr[0], fr[len(fr) // 3], fr[2 * len(fr) // 3]]
        for k, p in enumerate(mids):
            draw(ex, p, img, ox + k * cell, oy + 24)
        g.rectangle([ox, oy + 24, ox + 3 * cell, oy + 24 + int(102 * S)], outline=(200, 200, 200))
        g.text((ox + 6, oy + 4), ex["key"], fill=(0, 0, 0))
    img.save(out)


if __name__ == "__main__":
    anims = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "anims.json")))
    keys = sys.argv[1:] or [a["key"] for a in anims]
    sel = [a for a in anims if a["key"] in keys]
    for n in range(0, len(sel), 12):
        sheet(sel[n:n + 12], f"sheet{n // 12 + 1}.png")
    print("ok", len(sel))
