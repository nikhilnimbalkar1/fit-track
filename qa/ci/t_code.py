"""Three things known only from reading the code: old workouts after a new plan, one set in a deload week, and the rest ring after Done in the widget."""
import time
import lib, fix
from lib import *
from t_widget import place
from t_widgets import press, redraw

MON = "2027-01-04"


def W():
    return data()["workout"]


def names():
    """The old workouts on the Workout page, and what the plan calls them now."""
    tab("Workout"); time.sleep(1); before = recent("old-plan"); log("before the change", before); tab("Today"); time.sleep(0.8)
    menu("Plan"); time.sleep(1); tap("Ready-made plans", scroll=True); time.sleep(1); tap("Upper / Lower", scroll=True); time.sleep(1); tap("Use this plan"); time.sleep(5)
    back(); tab("Workout"); time.sleep(1); after = recent("new-plan"); note("C1-names", before == after, f"old workouts before the new plan: {before}; after it: {after}; saved letters {[s['letter'] for s in W()['sessions'][-3:]]}")


def recent(name):
    for _ in range(9): up(900)
    time.sleep(0.6); shot(name); ws = words(); i = ws.index("Recent workouts") if "Recent workouts" in ws else -7; return [w for w in ws[i + 1:] if w not in ("Today", "Workout", "Food", "Progress")][:9]


def one_set(weeks):
    d = fix.base(MON); d["workout"]["programStart"] = fix.add(MON, -7 * weeks); d["workout"]["programOn"] = True
    a = d["workout"]["plans"][0]; a["warmup"] = False; a["lifts"][0]["sets"] = 1; return d


def deload():
    got = []
    for wk in (0, 3):
        write_data(one_set(wk)); launch(2.5, fresh=True); tab("Workout"); time.sleep(1); shot(f"one-set-week-{wk + 1}"); ws = words(); got.append((f"week {wk + 1}", [w for w in ws if "sets" in w or w.startswith("of ") or "Set " in w or "eload" in w][:6]))
    note("C2-deload", "of 1" in str(got[1]) or "Set 1 of 1" in str(got[1]), f"an exercise with one set: {got}")


def ring():
    for old in (None, 10):
        d = fix.base(MON); d["workout"]["plans"][0]["warmup"] = False
        l = d["workout"]["plans"][0]["lifts"][0]["id"]
        if old:
            now = int(sh("date +%s")) * 1000; d["workout"]["restStart"] = now - old * 60000
            d["workout"]["progress"] = {"A": {"start": now - (old + 1) * 60000, "sets": {l: 1}, "logs": {l: [{"reps": 8, "kg": 10.0}]}}}
        write_data(d); redraw(); home(); time.sleep(1); r = press("Done"); w = W(); a = int(sh("date +%s")) * 1000; launch(2); tab("Workout"); time.sleep(0.5); shot(f"ring-after-widget-{old}"); b = int(sh("date +%s")) * 1000
        left, total = (w["restEnd"] or 0) - b, (w["restEnd"] or 0) - (w["restStart"] or b); note(f"C3-ring-{old}", None, f"Done pressed ({r}) in the widget, {'a rest in FitTrack started %s minutes before' % old if old else 'no rest before'}: rest of {(w['restEnd'] or 0) - a} ms left, restStart {w['restStart']}; the ring should be {left / 90000:.2f} full and the code draws {left / max(1, total):.2f}")
        time.sleep(20); shot(f"ring-after-widget-{old}-20s-later")


def parts():
    install("2.6", clean=True); set_date(MON + " 10:00:00")
    part("C1", names, start=lambda: fix.month(MON, 21)); part("C2", deload, start=lambda: one_set(0))
    if lib.only and not any("C3".startswith(o) for o in lib.only): return
    launch(2); home(); place("Next exercise")
    part("C3", ring, start=lambda: fix.base(MON))
