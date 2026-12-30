"""E: a whole workout in the ring view and in the list, finishing, undoing, half-done workouts, history."""
import time
import lib, fix
from lib import *

MON, WED = "2027-01-04", "2027-01-06"


def W():
    return data()["workout"]


def prog(l="A"):
    return W()["progress"].get(l) or {}


def big():
    """What the card on top says."""
    ws = words()
    try:
        i = next(k for k, w in enumerate(ws) if w in ("UP NEXT", "REST", "GET READY", "GO", "SET IN PROGRESS", "DONE"))
    except StopIteration:
        return ws[:16]
    return ws[i:i + 18]


def step(again=True):
    """Presses whatever the big button offers, like someone in a hurry; returns what was pressed. The button can be below the edge of the screen."""
    # "Done" comes last: the finished warm-up says it too.
    for w in ("Skip rest", "Log set", "Mark done", "Log without timing"):
        if find(w):
            tap(w, quiet=True, wait=2); return w
    for t, c, b, n in items(PKG):
        if t.startswith("Start ") and t != "Start set":
            tap(t, quiet=True, wait=2); return t
    if find("Start set"):
        tap("Start set", quiet=True, wait=2); return "Start set"
    if find("Finish workout"):
        return "Finish workout"
    if find("Done"):
        tap("Done", quiet=True, wait=2); return "Done"
    if again:
        up(600)
        return step(False)
    return None


def e1():
    tab("Workout"); shot("ring-start"); dump("Workout, ring")
    log("card:", big())
    # Warm-up: the five moves.
    for i in range(5):
        if i == 1: shot("warmup")
        may_tap("Done", wait=2); time.sleep(0.3)
    time.sleep(0.6); shot("after-warmup"); log("after the warm-up:", big())
    may_tap("Start Goblet squat", wait=2); time.sleep(1); shot("set-1"); log("first set:", big())
    if find("Start set"): tap("Start set"); time.sleep(1)
    time.sleep(3); shot("set-timing"); log("timing:", big())
    note("E1-button", bool(find("Log set")), f"while a set runs, the Log set button is on the screen without scrolling: {bool(find('Log set'))}; what shows: {' | '.join(big())}")
    tap("Log set", scroll=True); time.sleep(0.8); shot("rest"); log("rest:", big())
    note("E8-rest", any(w == "REST" for w in words()), "a rest starts after the set: " + " | ".join(big()))
    r0 = W()["restEnd"]; tap("+30 s", scroll=True); time.sleep(0.6); r1 = W()["restEnd"]
    note("E8-more", 29000 <= r1 - r0 <= 31000, f"+30 s adds {(r1 - r0) / 1000:.1f} s")
    tap("Skip rest", scroll=True); time.sleep(0.6); log("after skipping:", big())
    a = prog()
    # A double tap on Log set.
    tap("Log without timing", quiet=True, scroll=True); time.sleep(0.6); tap("Skip rest", scroll=True); time.sleep(0.6)
    if not find("Log without timing"): up(600)
    n0 = prog()["sets"].get("gs")
    f = find("Log without timing")
    if f:
        b = f[0]; x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
        sh(f"input tap {x} {y} & input tap {x} {y}"); time.sleep(1.2)
        n1 = prog()["sets"].get("gs")
        note("E4", n1 - n0 == 1, f"Log without timing tapped twice at once: sets went from {n0} to {n1}")
        shot("double-tap")
    may_tap("Skip rest", wait=1)
    # The rest of the workout, quickly.
    seen = []
    for i in range(140):
        s = step()
        if s is None or s == "Finish workout": break
        if s not in ("Skip rest",) and i % 12 == 0:
            log(i, s, "->", " | ".join(big()[:10]))
        if any("Side plank" in w for w in words()) and "plank" not in seen:
            seen.append("plank"); shot("timed-move"); log("timed:", big())
        if any(w == "Finisher" for w in big()) and "fin" not in seen:
            seen.append("fin"); time.sleep(0.5); shot("finisher"); log("finisher:", big())
        time.sleep(0.35)
    time.sleep(0.8); shot("all-done"); dump("everything done")
    p = prog()
    note("E1", sum(p.get("sets", {}).values()) == 26, f"sets logged {p.get('sets')}, skipped {p.get('skipped')}, finisher {p.get('fin')}, warm-up {len(p.get('warm', []))}")
    top(); may_tap("Finish workout", scroll=True); time.sleep(1); shot("finish-question"); dump("finish")
    if not may_tap("Finish", wait=2): may_tap("Only today", wait=2)
    time.sleep(1.5); shot("done-card"); dump("done")
    s = W()["sessions"]
    note("E1-finish", len(s) == 1 and s[0]["sets"] >= 26, f"saved: {s[-1]['minutes']} min, {s[-1]['sets']} sets, rounds {s[-1]['rounds']}; next letter {W()['letter']}, due {W()['due']}; activity {data()['days'][MON]['act'][-1]['kcal']} kcal, {data()['days'][MON]['act'][-1]['min']} min")
    log("timed set saved as:", [l["sets"] for l in s[-1]["lifts"] if l["id"] == "core_a2"])
    top(); tap("Today", scroll=True, exact=False) if False else None
    may_tap("Workout A", exact=True, scroll=True, wait=2); time.sleep(0.8); shot("session-details"); dump("session details")
    may_tap("Close", wait=2)
    tab("Today"); shot("today-after-workout"); dump("Today after the workout")
    tab("Progress"); f = find("Strength"); click((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2); time.sleep(1); shot("strength-1"); up(); shot("strength-2"); up(); shot("strength-3"); dump("Strength after one workout")


def e2():
    tab("Workout"); tap("List"); time.sleep(1); shot("list-start"); dump("list view")
    up(900); shot("list-2"); dump("list, further down"); top()
    # Tick the first exercise's sets with the big button.
    tap("Done", scroll=True); time.sleep(1); shot("list-after-1"); log("after one:", W()["restEnd"] is not None, prog())
    note("E2-rest", see("+30 s"), "a rest bar shows at the bottom after the first set: " + " | ".join(words()[-14:]))
    top(); tap("Ring"); time.sleep(1); shot("ring-in-a-rest"); log("ring in a rest:", big())
    tap("List"); time.sleep(0.8); tap("Skip rest", wait=2)
    top(); tap("Mark set 3 of 4 done", scroll=True); time.sleep(1); shot("list-third-first"); note("E5-order", (prog().get("at") or {}).get("gs") == [0, 2], f"set 3 ticked before set 2: {prog().get('at')} {prog().get('sets')}")
    may_tap("Skip rest", wait=2)
    top(); tap("Set 3 of 4 done", scroll=True); time.sleep(0.8); note("E5-untick", prog()["sets"].get("gs") == 1, f"unticked again: {prog()['sets']}")
    # A done set: tapping its row edits it.
    top(); [up(400) for _ in range(4) if not find("Set 1 of 4 done")]
    f = find("Set 1 of 4 done"); b = f[0]; click(500, (b[1] + b[3]) // 2); time.sleep(0.8); shot("edit-set"); dump("edit a done set")
    for _ in range(3): may_tap("More reps", wait=1, quiet=True)
    may_tap("More kg", wait=1, quiet=True); tap("Save"); time.sleep(0.6)
    note("E5-edit", None, f"edited set: {prog()['logs'].get('gs')}")
    # Set types and an extra set.
    top(); tap("Set 2 of 4", scroll=True); time.sleep(0.8); shot("set-type"); dump("set type")
    may_tap("Drop set", wait=2, exact=False); time.sleep(0.8); shot("drop-set"); log("rows:", prog().get("rows"))
    top(); tap("Set", scroll=True); time.sleep(0.6); log("after + Set:", {k: len(v) for k, v in (prog().get("rows") or {}).items()}, prog().get("extra"))
    shot("extra-set")
    top(); tap("Finish workout", scroll=True); time.sleep(1); shot("finish-with-changes"); dump("finish with changes")
    note("E10-changes", see("Only today"), "finishing after changes asks: " + " | ".join(words())[:300])
    back(); time.sleep(0.6); note("E10-dismiss", len(W()["sessions"]) == 0, f"dismissing that question finishes nothing: {len(W()['sessions'])} workouts saved")
    tap("Finish workout", scroll=True); time.sleep(0.8); tap("Only today"); time.sleep(1.2); shot("finished-list"); dump("finished from the list")
    n = len(W()["sessions"]); ok = may_tap("Undo", wait=3); time.sleep(1)
    note("E10-undo", len(W()["sessions"]) == 0 and n == 1, f"Undo after finishing ({ok}): workouts {len(W()['sessions'])}, progress back {prog().get('sets')}, activity {len((data()['days'].get(MON) or {}).get('act', []))}")


def e9():
    tab("Workout"); up(700); tap("Flat bench press", scroll=True); time.sleep(1); shot("exercise-sheet"); dump("exercise sheet")
    up(800); shot("exercise-sheet-2")
    tap("Skip today", scroll=True); time.sleep(0.6); note("E9-skip", "bp" in prog().get("skipped", []), f"skipped {prog().get('skipped')}")
    may_tap("Unskip", wait=2); time.sleep(0.5); note("E9-unskip", "bp" not in prog().get("skipped", []), f"skipped {prog().get('skipped')}")
    tap("Swap for another exercise", scroll=True); time.sleep(1.5); shot("swap-library"); dump("swap")
    f = next((b for t, c, b, n in items(PKG) if b[1] > 1000 and t and "exercise" not in t.lower() and len(t) > 6), None)
    click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(1.5); shot("swap-exercise"); dump("the exercise to use")
    tap("Use instead of", exact=False); time.sleep(1.5); shot("swapped")
    note("E9-swap", "Flat bench press" not in [l["name"] for l in W()["plans"][0]["lifts"]], f"swaps: {W()['swaps']}; plan now: {[l['name'] for l in (W()['plans'] or [{'lifts': []}])[0]['lifts']][:3]}")
    dump("after the swap")


def e9b():
    d = fix.month(MON); d["workout"]["suggest"] = {"gs": 14.0}
    write_data(d); launch(3); tab("Workout"); shot("with-history"); log("card with history:", big())
    tap("Goblet squat", scroll=True); time.sleep(1); shot("ready-for-more"); dump("ready for more")
    if may_tap("Use it", wait=2): time.sleep(0.8); note("E9-use", None, f"Use it: kg {W()['kg']} suggest {W()['suggest']}")
    back(); time.sleep(0.5); up(700)
    tap("Seated shoulder press", scroll=True); time.sleep(0.8); tap("Remove from today", scroll=True); time.sleep(1); shot("removed-exercise"); a = [l["name"] for l in (prog().get("base") or W()["plans"][0]["lifts"])]; now = [l["name"] for l in W()["plans"][0]["lifts"]]
    # The message with Undo names the exercise too, so the data tells whether it's gone.
    note("E9-remove", "Seated shoulder press" in a and "Seated shoulder press" not in now, f"Remove from today takes it off today's workout ({len(now)} left) and keeps the plan's own list: {a}")
    may_tap("Undo", wait=3); time.sleep(0.8); note("E9-remove-undo", see("Seated shoulder press"), f"Undo brings it back: {see('Seated shoulder press')}")


def e3():
    tab("Workout")
    for _ in range(5): may_tap("Done", wait=2, quiet=True); time.sleep(0.2)
    may_tap("Start Goblet squat", wait=2); time.sleep(0.8); may_tap("Stop timer", wait=2); time.sleep(0.4); up(250)
    dump("steppers"); fs = [(t or c, b) for t, c, b, n in items(PKG) if (t or c) in ("Less reps", "More reps", "Less kg", "More kg", "Less", "More")]
    log("stepper buttons:", fs)
    less = [b for w, b in fs if "Less" in w]
    if len(less) >= 2:
        for _ in range(14): click((less[1][0] + less[1][2]) // 2, (less[1][1] + less[1][3]) // 2)
        time.sleep(0.6); shot("kg-to-zero"); log("kg down to the bottom:", big())
        for _ in range(14): click((less[0][0] + less[0][2]) // 2, (less[0][1] + less[0][3]) // 2)
        time.sleep(0.6); shot("reps-to-one"); log("reps down to the bottom:", big())
    may_tap("Log set", wait=1) or may_tap("Log without timing", scroll=True, wait=2) or (top() or tap("Log without timing", scroll=True)); time.sleep(0.8)
    note("E3", None, f"after pressing minus 14 times on each: logged {prog()['logs'].get('gs')}")
    # Hold plus: does the number run up?
    may_tap("Skip rest", wait=2); time.sleep(0.6)
    more = [b for t, c, b, n in items(PKG) if "More" in c]
    if more:
        b = more[0]; x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
        before = big(); sh(f"input swipe {x} {y} {x} {y} 2500"); time.sleep(0.5)
        note("E3-hold", before != big(), f"holding plus for 2.5 s: {before[:14]} -> {big()[:14]}")


def e11():
    # Finish with one set done; then another workout the same day; then rest-day training.
    tab("Workout")
    may_tap("Skip", wait=2); time.sleep(0.5)
    for _ in range(5): may_tap("Skip", wait=1, quiet=True) or may_tap("Skip it", wait=1, quiet=True); time.sleep(0.2)
    log("after skipping:", big()); shot("skipping")
    d = data(); log("progress", prog())
    write_data(fix.base(MON)); launch(2.5); tab("Workout"); tap("List"); time.sleep(0.6); tap("Done", scroll=True); time.sleep(0.6); may_tap("Skip rest", wait=2); top()
    tap("Finish workout", scroll=True); time.sleep(0.8); shot("finish-early"); dump("finish early"); may_tap("Finish", wait=2) or may_tap("Only today", wait=2); time.sleep(1.5)
    s = W()["sessions"][-1]
    note("E12-short", s["minutes"] < 5, f"a workout of a few seconds with one set is saved as {s['minutes']} minutes, {s['sets']} sets, {data()['days'][MON]['act'][-1]['kcal']} kcal")
    shot("done-early"); tap("Do another workout"); time.sleep(0.8); shot("choose-another"); dump("choose another"); tap("Workout B"); time.sleep(1); top(); shot("second-workout"); dump("second workout")
    note("E11-second", see("Workout B"), "Do another workout, B: " + " | ".join(words()[:10]))
    top(); tap("Change", exact=False); time.sleep(0.8); tap("Workout A"); time.sleep(1); dump("changed back to A"); note("E13", None, "changed back to A after it was finished: " + " | ".join(words()[:12]))


def e12():
    # Half done on Monday; what do Wednesday and next Monday show?
    tab("Workout"); tap("List"); time.sleep(0.6)
    for _ in range(3): tap("Done", scroll=True); time.sleep(0.5); may_tap("Skip rest", wait=2)
    log("Monday:", prog()); home()
    set_date("2027-01-11 18:00:00"); stop(); launch(3); tab("Workout"); shot("next-monday"); dump("a week later")
    note("E12-week", not prog().get("sets"), f"a workout left half done a week ago: today's shows {[w for w in words() if 'sets' in w][:2]}, ticked {prog().get('sets')}")
    # What was done that Monday is kept as a workout of that Monday, of a length that makes sense.
    s = W()["sessions"]; note("E12-180", len(s) == 1 and s[0]["day"] == MON and s[0]["minutes"] <= 60, f"what was done is saved by itself: {[(x['day'], x['minutes'], x['sets']) for x in s]}")


def e14():
    write_data(fix.month(MON)); launch(3); tab("Workout"); up(); up(); up(); shot("recent-workouts"); dump("recent workouts")
    f = [b for t, c, b, n in items(PKG) if t in ("Workout A", "Workout B") and b[1] > 500]
    if f: click((f[-1][0] + f[-1][2]) // 2, (f[-1][1] + f[-1][3]) // 2); time.sleep(1); shot("old-session"); dump("an old session"); [up() for _ in range(6) if not see("Delete workout")]; note("E14-delete", see("Delete workout"), "an old workout's page ends with: " + " | ".join(words())[-200:]); back()
    # Replace the plan with another and look at the history again.
    tab("Workout"); top(); tap("Plan your workouts"); time.sleep(1); tap("Ready-made plans", scroll=True); time.sleep(1.2); shot("programs"); dump("ready-made plans")


def parts():
    install("new", clean=True)
    set_date(MON + " 18:00:00")
    b = lambda: fix.base(MON)
    for id, fn, st in (("E1", e1, b), ("E2", e2, b), ("E3", e3, b), ("E9", e9, b), ("E9b", e9b, None), ("E11", e11, b), ("E14", e14, None), ("E12", e12, b)):
        part(id, fn, start=st)
