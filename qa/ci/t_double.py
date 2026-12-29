"""Two quick taps on each button that saves something: is it saved twice?"""
import time
import lib, fix
from lib import *

T = "2027-01-04"


def twice(text, exact=True, wait=4):
    """Two taps a tenth of a second apart, as an impatient thumb gives."""
    end = time.time() + wait
    while not find(text, exact, PKG):
        if time.time() > end: raise RuntimeError(f"'{text}' isn't on screen: " + " | ".join(words())[:400])
        time.sleep(0.3)
    b = find(text, exact, PKG)[0]; x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    log(f"two taps on '{text}' at {x},{y}"); sh(f"input tap {x} {y} & sleep 0.1; input tap {x} {y}; wait"); time.sleep(1.8)


def today():
    return data()["days"].get(T) or {"food": [], "act": [], "water": 0}


def food():
    tab("Food"); fab(); fill(0, "Milk 120 kcal"); keyboard_away(); twice("Log it"); shot("twice-quick"); a = [f["name"] for f in today()["food"]]; note("X-food-quick", len(a) == 1, f"'Milk 120 kcal', Log it tapped twice: {a}")
    write_data(fix.base(T)); launch(2.5, fresh=True); tab("Food"); fab(); fill(0, "2 rotis, dal"); keyboard_away(); tap("Add from the food list", exact=False); time.sleep(1); twice("Log it"); shot("twice-estimate"); a = [f["name"] for f in today()["food"]]; note("X-food", len(a) == 1, f"'2 rotis, dal' from the food list, Log it tapped twice: {a}; on screen {' | '.join(words())[:120]}")


def weight():
    tab("Progress"); fill(0, "81.4"); keyboard_away(); twice("Log"); w = data()["weights"]; note("X-weight", len([x for x in w if x["day"] == T]) == 1, f"weight, Log tapped twice: {w[-3:]}")


def activity():
    tab("Today"); tap("Activity", scroll=True); time.sleep(1); b = next(t for t, c, b, n in items(PKG) if t.startswith("Log ") and "activity" not in t); twice(b); shot("twice-activity"); a = [x["name"] for x in today()["act"]]; note("X-activity", len(a) == 1, f"'{b}' tapped twice: {a}; on screen {' | '.join(words())[:120]}")


def meal():
    d = fix.month(T, 3, with_today=True); f = next(x for x in d["days"][T]["food"] if x["meal"] == "lunch"); d["days"][T]["food"].append(dict(f, id=f["id"] + 5, name="Curd", kcal=60)); write_data(d); launch(2.5, fresh=True); tab("Food"); tap("Save Lunch as a meal", scroll=True); time.sleep(0.8); twice("Save"); m = [x["name"] for x in data()["meals"]]; note("X-meal", len(m) == 2, f"Save a meal, Save tapped twice (one was there before): {m}")


def workout():
    menu("Plan"); tap("New workout", scroll=True); time.sleep(0.8); keyboard_away(); n = len(data()["workout"].get("plans") or []); twice("Create empty"); p = [x.get("name") or x["id"] for x in data()["workout"]["plans"]]; note("X-plan", len(p) == n + 1, f"New workout, Create empty tapped twice: {p} (before {n}); on screen {' | '.join(words())[:100]}"); shot("twice-plan")


def finish():
    d = fix.base(T); a = d["workout"]["plans"][0]; a["warmup"] = False; a["finisher"] = None; a["lifts"] = a["lifts"][:1]; write_data(d); launch(2.5, fresh=True); tab("Workout"); tap("List"); time.sleep(0.6); up(300)
    b = [t for t, c, bb, n in items(PKG) if "Done" in t or "done" in c]; log("buttons", b); may_tap("Mark set 1 of 4 done", wait=2, scroll=True) or may_tap("Done", wait=1); time.sleep(0.8); may_tap("Skip rest", wait=1)
    tap("Finish workout", scroll=True); time.sleep(0.9); shot("twice-finish-before"); twice("Finish") if see("Finish", exact=True) else twice("Only today"); shot("twice-finish"); s = data()["workout"]["sessions"]; a = today()["act"]; note("X-finish", len(s) == 1 and len(a) == 1, f"Finish tapped twice: {len(s)} workouts saved, {len(a)} activities; {' | '.join(words())[:160]}")


def notice():
    """Undo tapped twice: does it take back one thing or two?"""
    tab("Food")
    for x in ("Milk 120 kcal", "Tea 40 kcal"):
        fab(); fill(0, x); keyboard_away(); tap("Log it"); time.sleep(1)
    twice("Undo") if see("Undo", exact=True) else log("no Undo on screen"); a = [f["name"] for f in today()["food"]]; note("X-undo", a == ["Milk"], f"two foods logged, Undo tapped twice: left {a}")


def main(*only):
    install("2.6", clean=True); set_date(T + " 10:00:00"); b = lambda: fix.base(T)
    for id, fn in (("Xf", food), ("Xw", weight), ("Xa", activity), ("Xm", meal), ("Xp", workout), ("Xe", finish), ("Xu", notice)):
        if not only or id in only: part(id, fn, start=b)
    crashes("double taps")
