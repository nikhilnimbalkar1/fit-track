"""M: each widget at several sizes, dark, with large text, and every button on it. args: the widget (food, next, water)."""
import time
import lib, fix
from lib import *
from t_widget import placed, place, launcher

MON = "2027-01-04"
NAME = {"food": "Food and water", "next": "Next exercise", "water": "Water"}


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


def nexte():
    d = fix.base(MON)
    for p in d["workout"]["plans"]: p["warmup"] = False
    give(d, "next-start"); n0 = dict((W()["progress"].get("A") or {}).get("sets", {})); r = press("Done"); p = W()["progress"].get("A") or {}; show("next-after-done"); note("M2-done", (p.get("sets") or {}).get("gs") == 1, f"Done on the widget: {n0} -> {p.get('sets')}, rest until {W().get('restEnd')}, restStart {W().get('restStart')}; notifications {notifications()}")
    r = press("Done"); p = W()["progress"].get("A") or {}; show("next-done-in-rest"); note("M2-done-rest", None, f"Done pressed again during the rest: {p.get('sets')}")
    r = press("Done", twice=True); p = W()["progress"].get("A") or {}; note("M2-done-twice", None, f"Done tapped twice quickly: {p.get('sets')}"); r = press("Skip"); p = W()["progress"].get("A") or {}; show("next-skip"); note("M2-skip", None, f"Skip: sets {p.get('sets')}, skipped {p.get('skipped')}, a rest is running: {W().get('restEnd')}")
    d = fix.base(MON)
    give(d, "next-warmup"); press("Done"); log("warm-up:", (W()["progress"].get("A") or {}).get("warm"))
    d = fix.base(MON); a = d["workout"]["plans"][0]; a["warmup"] = False; a["finisher"] = None; a["lifts"] = a["lifts"][:1]; a["lifts"][0]["sets"] = 1; a["lifts"][0]["name"] = "Single-arm dumbbell overhead triceps extension with a pause"
    give(d, "next-long"); press("Done"); redraw(); show("next-all-done"); r = press("Finish workout"); redraw(); show("next-finished"); note("M2-finish", len(W()["sessions"]) == 1, f"Finish workout on the widget: {len(W()['sessions'])} saved {[(s['minutes'], s['sets']) for s in W()['sessions']]}")
    d = fix.base("2027-01-05"); set_date("2027-01-05 10:00:00"); give(d, "next-rest-day"); set_date(MON + " 10:00:00"); d = fix.base(MON); d["workout"]["plans"] = []; d["workout"]["schedule"] = {}; give(d, "next-no-workouts")


def water():
    d = fix.base(MON); give(d, "water-0"); d["days"] = {MON: {"food": [], "act": [], "water": 5}}; give(d, "water-5"); d["days"][MON]["water"] = 12; d["settings"]["waterGoal"] = 20; give(d, "water-12-of-20")
    r = press("Add a glass", ) ; w = (data()["days"].get(MON) or {}).get("water"); show("water-own-plus"); note("M2-water-plus", w == 13 and "/20" in " | ".join(words(None)), f"+ on the Water widget: {w}, it now says {' | '.join(words(None))[-200:]}")


def sizes(kind):
    d = fix.month(MON, 7, with_today=True); d["workout"]["progress"] = {}; d["workout"]["sessions"] = [s for s in d["workout"]["sessions"] if s["day"] != MON]; give(d, "size-default")
    for tag, dx, dy in (("wide", 300, 0), ("tall", 0, 520), ("narrow", -560, 0), ("flat", 0, -900), ("tiny-to-large", 700, 900)):
        home(); resize(dx, dy); redraw(); show(f"size-{tag}")


def looks():
    for tag, cmd, undo in (("dark", "cmd uimode night yes", "cmd uimode night no"), ("font-200", "settings put system font_scale 2.0", "settings put system font_scale 1.0"), ("display-large", "wm density 560", "wm density 450")):
        sh(cmd); time.sleep(4); redraw(); show(f"look-{tag}"); sh(undo); time.sleep(3)
    d = fix.month(MON, 7, with_today=True); d["settings"]["mode"] = "dark"; d["settings"]["black"] = True; give(d, "look-app-black")


def two(kind):
    n = len(placed()); place(NAME[kind]); redraw(); show("two-of-them"); note("M4", len(placed()) == n + 1, f"a second one of the same: {placed()}")


def midnight():
    d = fix.month(MON, 3, with_today=True); set_date(f"{MON} 23:58:40"); give(d, "before-midnight"); time.sleep(100); log(sh("date")); show("after-midnight"); note("M3-midnight", None, f"at {sh('date +%H:%M')} the next day, untouched, it says {' | '.join(words(None))[-220:]}"); set_date(MON + " 10:00:00")


def main(kind="food"):
    install("new", clean=True); set_date(MON + " 10:00:00"); write_data(fix.base(MON)); launch(3)
    place(NAME[kind], first=True); log(placed())
    for id, fn in ((f"M2-{kind}", {"food": food, "next": nexte, "water": water}[kind]), ("M3", midnight), ("M1-looks", looks), ("M1-sizes", lambda: sizes(kind)), ("M4", lambda: two(kind))):
        fn.__name__ = id; part(id, fn)
