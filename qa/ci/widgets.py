"""Putting FitTrack's widgets on the home screen and using them there, for n_widget and n_widgets."""
import re, time
import fix
from lib import *

MON = "2027-01-04"
NAMES = {"Next exercise": "WorkoutWidgetReceiver", "Food and water": "FoodWidgetReceiver", "Water": "WaterWidgetReceiver"}
NAME = {"food": "Food and water", "next": "Next exercise", "water": "Water"}


def placed():
    """Which FitTrack widgets the home screen holds: id and provider."""
    out = sh("dumpsys appwidget")
    part = out.split("Hosts:")[0]
    got = []
    for m in re.finditer(r"id=(\d+)(.*?)(?=\n\s*\[\d+\] id=|\Z)", part, re.S):
        p = re.search(r"app\.fittrack/[\w.]*\.(\w+Receiver)", m.group(2))
        if p:
            got.append((int(m.group(1)), p.group(1)))
    return got


def bare_spot():
    """A point of the home screen with nothing on it, to hold."""
    taken = [b for t, c, b, n in items() if (b[3] - b[1]) < 1500 and (t or c)]
    for y in (1250, 1000, 760, 1450, 560):
        for x in (150, 540, 930):
            if not any(b[0] - 30 <= x <= b[2] + 30 and b[1] - 30 <= y <= b[3] + 30 for b in taken):
                return x, y
    return 540, 1250


def drop(x, y, nth):
    """Older home screens have no Add button: hold the preview, carry it to a page with room and let go."""
    ev = lambda what, a, b: sh(f"input motionevent {what} {a} {b}")
    ev("DOWN", x, y); time.sleep(1.5)
    for k in range(1, 5): ev("MOVE", x + (540 - x) * k // 4, y + (900 - y) * k // 4); time.sleep(0.15)
    if nth:
        # The next page comes when the widget is held at the edge.
        for k in (800, 950, 1070, 1076): ev("MOVE", k, 900); time.sleep(0.15)
        time.sleep(1.6)
        for k in (900, 700, 540): ev("MOVE", k, 900); time.sleep(0.15)
    to = 700 if nth < 2 else 1350
    for k in range(1, 4): ev("MOVE", 540, 900 + (to - 900) * k // 3); time.sleep(0.25)
    time.sleep(1); ev("UP", 540, to)


def place(label, first=False):
    """Puts one of the widgets on the home screen the way a person does: hold the home screen, Widgets, FitTrack, the widget, Add."""
    before = len(placed())
    for attempt in range(4):
        home()
        time.sleep(1)
        x, y = bare_spot()
        sh(f"input swipe {x} {y} {x} {y} 1500")
        time.sleep(1.5)
        if see("Widgets", exact=True, wait=2): break
        log("holding the home screen brought no menu, again")
    if first: shot("long-press-home"); dump("long press on home")
    tap("Widgets")
    time.sleep(2.5)
    if first: shot("widget-picker"); dump("widget picker")
    fill(0, "FitTrack")
    time.sleep(1.5)
    keyboard_away()
    time.sleep(1)
    # The app's row, which has the names of its widgets under it, opens the list of them.
    rows = [b for t, c, b, n in items() if "Next exercise" in t and "," in t]
    if rows:
        b = rows[0]
        click((b[0] + b[2]) // 2, b[1] - 10)
        time.sleep(2.5)
    if first: shot("picker-widgets"); dump("picker, the widgets")
    spot = None
    for _ in range(6):
        its = items()
        whole = [b for t, c, b, n in its if c == label or c.startswith(label + " widget") or c.startswith(label + ",")]
        name = [b for t, c, b, n in its if t == label]
        big = [b for b in whole if b[3] - b[1] > 260]
        if big and big[0][1] < 1900:
            b = big[0]; spot = (b[0] + b[2]) // 2, min(2000, b[1] + int((b[3] - b[1]) * 0.35)); break
        if name and name[0][1] > 500:
            b = name[0]; spot = (b[0] + b[2]) // 2, b[1] - 130; break
        up(500)
    if not spot:
        raise RuntimeError(f"{label} isn't in the picker: " + " | ".join(words(None)))
    x, y = spot
    log(f"picker: {label} at", spot, "cells", whole, name)
    click(x, y)
    time.sleep(1.8)
    if first: shot("picker-tapped"); dump("after tapping the widget")
    for w in ("Add", "Add to home screen", "Add to Home screen"):
        if may_tap(w, wait=1): break
    else:
        drop(x, y, before)
    time.sleep(3)
    now = placed()
    ok = len(now) > before and now[-1][1] == NAMES[label]
    log("placed", label, ok, now)
    if len(now) > before and not ok: raise RuntimeError(f"wanted {label}, the picker placed {now[-1]}")
    return ok


def W():
    return data()["workout"]


def box():
    """Where the widget is: around everything FitTrack draws on the home screen."""
    bs = [bounds(n) for n in tree().iter("node") if n.get("package") == PKG or "android.appwidget" in n.get("class", "")]
    bs = [b for b in bs if b[2] - b[0] > 40]
    if not bs: return None
    return min(b[0] for b in bs), min(b[1] for b in bs), max(b[2] for b in bs), max(b[3] for b in bs)


def redraw():
    for wid, prov in placed():
        sh(f"am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n {PKG}/.widget.{prov} --eia appWidgetIds {wid}")
    time.sleep(4)


def show(name):
    home(); time.sleep(1); shot(name); log(f"-- {name}: " + " | ".join(w for w in words(None) if "notification" not in w and "signal" not in w))


def give(d, name=None):
    """New data under the widget, then the half-hour update that draws it."""
    write_data(d); redraw()
    if name: show(name)


def resize(dx, dy):
    """Holds the widget, lets go, and pulls the dot on its right edge and the one below."""
    b = box()
    if not b: log("no widget to resize"); return
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    sh(f"input swipe {x} {b[1] + 24} {x} {b[1] + 24} 1300"); time.sleep(1.2)
    if dx: sh(f"input swipe {b[2]} {y} {b[2] + dx} {y} 900"); time.sleep(1.2)
    b2 = box() or b
    if dy: sh(f"input swipe {(b2[0] + b2[2]) // 2} {b2[3]} {(b2[0] + b2[2]) // 2} {b2[3] + dy} 900"); time.sleep(1.2)
    back(); time.sleep(1); log("size", b, "->", box())


def press(label, twice=False):
    """Presses a button of the widget."""
    f = find(label) or find(label, exact=False)
    if not f: log("no button", label, "|", " | ".join(words(None))[:300]); return False
    b = f[0]; x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2; click(x, y)
    if twice: click(x, y)
    time.sleep(3.5); return True


def food():
    d = fix.month(MON, 7, with_today=True); give(d, "food-day"); d["days"][MON]["food"] = d["days"][MON]["food"][:1]; d["days"][MON]["food"][0]["kcal"] = 4999; give(d, "food-over")
    d = fix.base(MON); give(d, "food-empty")
    r = press("Add a glass of water"); w = (data()["days"].get(MON) or {}).get("water"); show("food-own-plus"); ws = " | ".join(words(None)); note("M2-plus", r and w == 1 and "/8" in ws, f"the widget's own + for water: water {w}, the widget now says: {ws[-260:]}")
    redraw(); show("food-after-redraw"); press("Add a glass of water", twice=True); redraw(); note("M2-plus-twice", None, f"+ tapped twice quickly: water {(data()['days'].get(MON) or {}).get('water')}")
    r = press("Remove a glass"); redraw(); log("minus:", r, (data()["days"].get(MON) or {}).get("water"))
    home(); r = press("Log food"); time.sleep(2); shot("food-camera"); note("M2-camera", None, f"Log food on the widget opens: {sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[-70:]} {' | '.join(words(None))[-200:]}"); back(); back(); home()
    home(); b = box(); 
    if b: click(b[0] + 120, b[1] + 150); time.sleep(2.5); note("M2-open", None, f"a tap on the calories opens: {' | '.join(words())[:200]}"); shot("food-opened"); back(); home()


def water():
    d = fix.base(MON); give(d, "water-0"); d["days"] = {MON: {"food": [], "act": [], "water": 5}}; give(d, "water-5"); d["days"][MON]["water"] = 12; d["settings"]["waterGoal"] = 20; give(d, "water-12-of-20")
    r = press("Add a glass", ) ; w = (data()["days"].get(MON) or {}).get("water"); show("water-own-plus"); note("M2-water-plus", w == 13 and "/20" in " | ".join(words(None)), f"+ on the Water widget: {w}, it now says {' | '.join(words(None))[-200:]}")


def week(kind):
    """A week of data; for the workout widget with today's workout still to do, so that it shows an exercise."""
    d = fix.month(MON, 7, with_today=kind != "next")
    if kind == "next":
        for p in d["workout"]["plans"]: p["warmup"] = False
    return d


def sizes(kind):
    give(week(kind), "size-default")
    for tag, dx, dy in (("wide", 300, 0), ("tall", 0, 520), ("narrow", -560, 0), ("flat", 0, -900), ("tiny-to-large", 700, 900)):
        home(); resize(dx, dy); redraw(); show(f"size-{tag}")


def looks(kind):
    give(week(kind))
    for tag, cmd, undo in (("dark", "cmd uimode night yes", "cmd uimode night no"), ("font-200", "settings put system font_scale 2.0", "settings put system font_scale 1.0"), ("display-large", "wm density 560", "wm density 450")):
        sh(cmd); time.sleep(4); redraw(); show(f"look-{tag}"); sh(undo); time.sleep(3)
    d = week(kind); d["settings"]["mode"] = "dark"; d["settings"]["black"] = True; give(d, "look-app-black")


def two(kind):
    n = len(placed()); place(NAME[kind]); redraw(); show("two-of-them"); note("M4", len(placed()) == n + 1, f"a second one of the same: {placed()}")


def midnight():
    d = fix.month(MON, 3, with_today=True); set_date(f"{MON} 23:58:40"); give(d, "before-midnight"); time.sleep(100); log(sh("date")); show("after-midnight"); note("M3-midnight", None, f"at {sh('date +%H:%M')} the next day, untouched, it says {' | '.join(words(None))[-220:]}"); set_date(MON + " 10:00:00")
