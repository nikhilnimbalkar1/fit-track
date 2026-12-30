"""C: the Today screen by hour, over target, its buttons, the workout card in every state, water, weight and the last seven days."""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def day(x=T): return (data()["days"].get(x) or {})


def c1():
    for hh in ("00", "03", "05", "11", "12", "17", "21", "23"):
        set_date(f"{T} {hh}:05:00"); launch(2, fresh=True); ws = words(); note("C1", None, f"at {hh}:05 Today says {ws[1:4]}")
    d = fix.base(T); d["profile"]["name"] = "Maximiliana-Alexandrina Featherstonehaugh"; set_date(T + " 09:00:00"); write_data(d); launch(2.5, fresh=True); shot("long-name"); log(words()[:4]); d["profile"]["name"] = ""; write_data(d); launch(2.5, fresh=True); shot("no-name"); log(words()[:4])


def c2():
    d = fix.base(T); d["days"] = {T: {"food": [{"id": 1, "name": "Feast", "kcal": 4200, "p": 300, "c": 400, "f": 200, "meal": "lunch", "t": fix.ms(T, 13)}], "act": [{"id": 2, "type": "run", "name": "Run", "min": 30, "intensity": "mod", "kcal": 320, "t": fix.ms(T, 8)}], "water": 25}}
    write_data(d); launch(2.5, fresh=True); shot("over-target"); note("C2", None, "4,200 kcal eaten, 320 burned, 25 glasses: " + " | ".join(words()[:26])); up(600); shot("over-target-2"); dump("Today, further down"); top()
    k = next(((t, b) for t, c, b, n in items(PKG) if "over" in t or "left" in t), None); click((k[1][0] + k[1][2]) // 2, (k[1][1] + k[1][3]) // 2); time.sleep(1); note("C2-tap", which_tab() == "Food", f"a tap on the calories opens {which_tab()}")


def c3():
    tap("Log food"); time.sleep(1); note("C3-food", see("What did you eat?"), "Log food on Today: " + " | ".join(words())[:120]); shot("today-log-food"); back(); time.sleep(0.6); t = which_tab(); log("Back leads to", t)
    tab("Today"); top(); tap("Weigh in"); time.sleep(1.5); shot("weigh-in"); f = [(b, n.get("focused")) for b, n in fields()]; kb = "mInputShown=true" in sh("dumpsys input_method | grep mInputShown"); note("C3-weigh", kb, f"Weigh in opens {which_tab()}; the field for the weight at {f}, keyboard up: {kb}")


    # Progress was left on another of its three pages.
    top(); tap("Strength"); time.sleep(0.8); tab("Today"); top(); tap("Weigh in"); time.sleep(1.5); shot("weigh-in-after-strength"); note("C3-weigh-2", see("Weight, kg", exact=False), f"Progress was left on Strength, then Weigh in on Today: {' | '.join(words())[:170]}")
    # An older day chosen in Food earlier.
    from t_today import food_day
    tab("Food"); (may_tap("Yesterday", exact=False, wait=2) or tap("Sun 3 Jan", exact=False)); time.sleep(0.6); a = food_day(); tab("Today"); time.sleep(0.5); tab("Food"); time.sleep(0.8); b = food_day(); shot("food-other-day"); tap("More water"); time.sleep(0.6); w = {k: v["water"] for k, v in data()["days"].items()}; home(); sh("date $(date -d @$(( $(date +%s) + 3 * 3600 )) +%m%d%H%M%Y.%S)"); time.sleep(2); launch(2.5); c = food_day() if which_tab() == "Food" else which_tab(); shot("food-other-day-3-hours-later")
    note("P3-picked", "Today" in b, f"Sunday looked at in Food ({a}), then Today, then Food again: it shows {b}; a glass of water added then goes to {w}; three hours later, FitTrack opened again: {c}")


def card():
    ws = words(); i = next((k for k, w in enumerate(ws) if w in ("Weigh in",)), 0); return " | ".join(ws[i + 1:i + 14])


def c4():
    def state(name, d, date=T, hh="10"):
        set_date(f"{date} {hh}:00:00"); write_data(d); launch(2.5, fresh=True); up(400); shot("card-" + name.replace(" ", "-")); note("C4", None, f"{name}: {card()}")
    d = fix.base(T); state("due", d)
    d = fix.base(T); d["workout"]["progress"] = {"A": {"warm": [], "sets": {"gs": 2}, "skipped": [], "rounds": 0, "fin": False, "startedAt": fix.ms(T, 9, 50), "logs": {"gs": [{"reps": 8, "kg": 10.0}, {"reps": 8, "kg": 10.0}]}}}; state("half done", d)
    state("done", fix.month(T, 3, with_today=True), hh="20"); state("rest day", fix.base("2027-01-05"), "2027-01-05"); state("Sunday", fix.base("2027-01-10"), "2027-01-10")
    d = fix.base(T); d["workout"]["programStart"] = fix.add(T, -21); d["workout"]["programOn"] = True; state("deload week", d)
    d = fix.base(T); d["workout"]["scheduleOn"] = False; state("every day", d)
    set_date(T + " 10:00:00")


def further(px):
    """Scrolls Today down. On a slow emulator a swipe right after opening can count as a tap on the workout card."""
    time.sleep(1.5); up(px)
    for _ in range(2):
        if which_tab() == "Today": return
        log("the swipe opened", which_tab()); tab("Today"); top(); time.sleep(1); up(px)


def c5():
    for g, w in ((8, 7), (1, 0), (20, 3), (8, 30)):
        d = fix.base(T, waterGoal=g); d["days"] = {T: {"food": [], "act": [], "water": w}}; write_data(d); launch(3.5, fresh=True); further(500); tap("Add a glass of water", scroll=True); time.sleep(0.5); tap("Add a glass of water"); time.sleep(0.5); shot(f"water-{w}-of-{g}"); ws = words(); i = next((k for k, x in enumerate(ws) if x.strip() == "Water"), 0); note("C5", day()["water"] == w + 2, f"{w} of {g} glasses, two more: {day()['water']}; the tile says {ws[i:i + 6]}")
    # Ten taps as fast as they come.
    b = find("Add a glass of water")[0]; w0 = day()["water"]; sh("; ".join([f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}"] * 10)); time.sleep(1); note("C5-fast", day()["water"] == min(40, w0 + 10), f"ten quick taps on +: from {w0} to {day()['water']}")


def c6():
    for name, rows in (("none", []), ("one", [(0, 82)]), ("one a month ago", [(30, 82)]), ("two", [(7, 82), (0, 81)]), ("many", [(i, 82 - (40 - i) * .1) for i in range(40, -1, -1)])):
        d = fix.base(T); d["weights"] = [{"day": fix.add(T, -a), "kg": round(k, 1)} for a, k in rows]; write_data(d); launch(3.5, fresh=True); further(900); ws = words(); i = next((k for k, x in enumerate(ws) if x.strip() == "Weight"), 0); note("C6", None, f"weigh-ins {name}: the tile says {ws[i:i + 5]}"); shot("weight-tile-" + name.replace(" ", "-"))


def c8():
    up(); up(); shot("today-end"); dump("Today, end"); may_tap("Coach", wait=2, scroll=False); time.sleep(0.8); log("Coach card opens:", " | ".join(words())[:120]); back(); time.sleep(0.5)


def e6():
    """Warm-up, drop and failure sets in a workout: what counts."""
    d = fix.base(T); a = d["workout"]["plans"][0]; a["warmup"] = False; a["finisher"] = None; a["lifts"] = a["lifts"][:1]; write_data(d); launch(2.5, fresh=True); tab("Workout"); tap("List"); time.sleep(0.6); up(300)
    for i, w in enumerate(("Warm-up", "Drop set", "To failure")):
        rows = [c for t, c, b, n in items(PKG) if re.fullmatch(r"Set \d+ of \d+", c or "")]
        if not rows: up(300); rows = [c for t, c, b, n in items(PKG) if re.fullmatch(r"Set \d+ of \d+", c or "")]
        n = rows[0] if i < 2 else rows[-1]; log("rows", rows, "choosing", n, "for", w); tap(n, scroll=True); time.sleep(0.7); shot(f"types-{i + 1}"); may_tap(w, wait=1) or back(); time.sleep(0.8); log("now", " | ".join(words())[:400])
    shot("types"); dump("typed sets")
    for _ in range(4): may_tap("Done", wait=2, scroll=True); time.sleep(0.6); may_tap("Skip rest", wait=1) or may_tap("Skip", wait=1)
    shot("types-done"); top(); dump("typed sets, all done"); p = data()["workout"]["progress"].get("A") or {}; note("E6", None, f"a warm-up, a drop and a failure set: rows {p.get('rows')}, logs {p.get('logs')}, sets {p.get('sets')}")
    tap("Finish workout", scroll=True); time.sleep(0.8); may_tap("Only today", wait=1) or may_tap("Finish", wait=1); time.sleep(1.2); s = data()["workout"]["sessions"][-1:]; note("E6-saved", None, f"saved as {s}")
    d = fix.base(T); a = d["workout"]["plans"][0]; a["warmup"] = False; write_data(d); launch(2.5, fresh=True); tab("Workout"); tap("List"); time.sleep(0.5); up(300)
    for _ in range(18): may_tap("Set", wait=1.5, scroll=True, quiet=True)
    time.sleep(0.6); r = (data()["workout"]["progress"].get("A") or {}); note("E6-many", None, f"'Set' pressed 18 times: rows {[len(v) for v in (r.get('rows') or {}).values()]}, extra {r.get('extra')}"); shot("many-sets")


def e15():
    tab("Workout"); tap("Turn sounds off"); time.sleep(0.5); note("E15-sound", data()["settings"]["sounds"] is False and see("Turn sounds on"), f"sounds off in the workout: {data()['settings']['sounds']}"); tap("Turn sounds on"); time.sleep(0.4)
    settings("Workouts"); flip("Time each set"); back(); back(); tab("Workout"); shot("no-timing"); up(400); shot("no-timing-2"); dump("Workout without timing sets"); b = [w for w in words() if w.startswith(("Start", "Log", "Done"))]; note("E15-timing", None, f"Time each set off: the buttons are {b}")


def parts():
    install("new", clean=True); set_date(T + " 10:00:00")
    def nowarm():
        d = fix.base(T)
        for p in d["workout"]["plans"]: p["warmup"] = False
        return d
    for id, fn, st in (("C1", c1, lambda: fix.base(T)), ("C2", c2, None), ("C3", c3, lambda: fix.base(T)), ("C4", c4, None), ("C5", c5, None), ("C6", c6, None), ("C8", c8, lambda: fix.month(T, 10, with_today=True)), ("E6", e6, None), ("E15", e15, nowarm)):
        part(id, fn, start=st)
