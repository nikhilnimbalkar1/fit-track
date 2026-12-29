"""What can be typed as reps when an exercise is added, and what Undo takes back besides the thing it names."""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def lift():
    ls = data()["workout"]["plans"][0]["lifts"]
    return ls[-1]["name"], ls[-1]["reps"], ls[-1]["sets"]


def reps():
    for v in ("12345678901", "0", "abc", "", "5-3", "10,12"):
        write_data(fix.base(T)); launch(3, fresh=True); n0 = len(data()["workout"]["plans"][0]["lifts"])
        menu("Exercise library"); time.sleep(1); fill(0, "hammer curl"); time.sleep(1.2); keyboard_away()
        b = next(b for t, c, b, n in items(PKG) if "ammer curl" in t.lower() and b[1] > 700); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2)
        tap("Add to a workout"); time.sleep(1); fill(0, v); keyboard_away(); time.sleep(0.4)
        if v == "12345678901": shot("reps-long-typed")
        tap("Add"); time.sleep(2.5); bad = crashes(f"after adding an exercise with reps {v!r}"); w = data()["workout"]["plans"][0]["lifts"]
        if bad: note("F5-reps", False, f"reps {v!r}: FitTrack closes when it is added; saved: {lift() if len(w) > n0 else 'nothing'}"); shot("reps-crash")
        # Does it open again, and can the workout with it be opened?
        launch(3, fresh=True); tab("Workout"); time.sleep(1.5); up(); up(); up(); again = crashes(f"opening Workout with reps {v!r}"); shot("reps-" + (re.sub(r"\W", "_", v) or "empty"))
        note("F5-reps-open", not again, f"reps {v!r}: saved as {lift()}; Workout {'closes FitTrack every time' if again else 'shows ' + ' | '.join(w for w in words() if 'url' in w or '×' in w)[:200]}")
        if again:
            launch(3, fresh=True); note("F5-reps-after", None, f"after that FitTrack opens on {which_tab()} and Plan shows: "); menu("Plan"); time.sleep(1); tap("Workout A", scroll=True); time.sleep(1.5); note("F5-reps-plan", not crashes("opening the plan"), f"opening Workout A in Plan: {' | '.join(words())[:200]}"); shot("reps-plan")


def undo():
    """Food, then two glasses of water while its Undo is showing."""
    for what in ("water",):
        write_data(fix.base(T)); launch(3, fresh=True); tab("Food"); time.sleep(0.6); b = find("More water"); x, y = (b[0][0] + b[0][2]) // 2, (b[0][1] + b[0][3]) // 2; log("water button", b[0])
        # Where Undo appears, learnt from a first food that is taken back.
        fab(); time.sleep(1); fill(0, "200"); keyboard_away(); tap("Log it", scroll=True); time.sleep(0.7); u = find("Undo")[0]; ux, uy = (u[0] + u[2]) // 2, (u[1] + u[3]) // 2; click(ux, uy); time.sleep(1.2); log("first food taken back:", data()["days"].get(T))
        fab(); time.sleep(1); fill(0, "300"); keyboard_away(); tap("Log it", scroll=True); time.sleep(0.5); d0 = data()["days"].get(T) or {}
        if what == "water":
            sh(f"input tap {x} {y}; input tap {x} {y}; sleep 0.3; screencap -p /sdcard/u.png; input tap {ux} {uy}"); time.sleep(1.2); d2 = data()["days"].get(T) or {}; shot("undo-after-water")
            note("D13-undo-water", d2.get("water") == 2 and not d2.get("food"), f"food logged, two glasses added, then Undo of the food: water {d0.get('water')} -> 2 -> {d2.get('water')}, foods {len(d0.get('food', []))} -> {len(d2.get('food', []))}")


def quick():
    """Ten quick taps on + for water."""
    b = find("Add a glass of water")
    for _ in range(4):
        if b: break
        up(500); time.sleep(0.5); b = find("Add a glass of water")
    x, y = (b[0][0] + b[0][2]) // 2, (b[0][1] + b[0][3]) // 2; sh("; ".join([f"input tap {x} {y}"] * 10)); time.sleep(1.5); w = data()["days"][T]["water"]; note("C5-fast", w == 10, f"ten quick taps on + from 0: {w}"); shot("water-quick")


def deep():
    """Such reps on the first exercise, so that the ring and the list both have to draw it, and a set of it is done."""
    for v in ("12345678901", "99999999999999", "0", "abc", "10,12", "5-3"):
        d = fix.base(T); a = d["workout"]["plans"][0]; a["warmup"] = False; a["lifts"][0]["reps"] = v; a["lifts"][0]["group"] = None; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(1.5)
        bad = crashes(f"ring with reps {v}"); shot("deep-ring-" + re.sub(r"\W", "_", v)); ring = " | ".join(words())[60:330]
        if bad:
            note("F5-deep", False, f"reps {v!r} on the exercise that is next: Workout closes FitTrack"); launch(3, fresh=True); again = crashes("started again"); note("F5-deep-again", not again, f"started again: {'closes again' if again else which_tab()}"); continue
        may_tap("Log without timing", wait=2, scroll=True); time.sleep(1); l = (data()["workout"]["progress"].get("A") or {}).get("logs"); tab("Workout"); top(); tap("List"); time.sleep(1); bad = crashes(f"list with reps {v}"); shot("deep-list-" + re.sub(r"\W", "_", v))
        note("F5-deep", not bad, f"reps {v!r} on the exercise that is next: ring {ring}; a set logged as {l}; list {'closes FitTrack' if bad else 'fine'}")


def parts():
    install("2.6", clean=True); set_date(T + " 10:00:00")
    for id, fn, st in (("F5", reps, None), ("D13", undo, None), ("C5", quick, lambda: fix.base(T)), ("F5d", deep, None)): part(id, fn, start=st)
