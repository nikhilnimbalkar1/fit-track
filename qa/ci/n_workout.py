"""New version: a whole workout with the main button always on screen, typed weights, today's changes that leave the plan alone, finished workouts put right, workouts taking turns."""
import re, time
import lib, fix
from lib import *

MON = "2027-01-04"


def W(): return data()["workout"]
def prog(l="A"): return W()["progress"].get(l) or {}


def main_button():
    """The one big button above the four tabs, and where it is."""
    best = None
    for t, c, b, n in items(PKG):
        y = (b[1] + b[3]) / 2
        if t and b[3] <= 2030 and y > 1560 and 380 < (b[0] + b[2]) / 2 < 700 and (best is None or y > best[1][1]): best = (t, (int((b[0] + b[2]) / 2), int(y)))
    return best


def whole():
    """Every step of a whole workout, pressing only the main button; no scrolling at all."""
    tab("Workout"); shot("start"); off, seen, waits = [], {}, 0
    for i in range(140):
        m = main_button(); w = m and m[0]
        if w == "Finish workout": break
        if w == "Get ready": time.sleep(1); waits += 1; continue
        if not w:
            off.append(" | ".join(words()[:14])); shot(f"no-button-{len(off)}")
            if len(off) > 3: break
            time.sleep(1); continue
        k = re.sub(r"\d+", "N", w)
        if k not in seen: shot("step-" + re.sub(r"\W+", "-", k)); log(w, "|", " | ".join(words()[:22]))
        seen[k] = seen.get(k, 0) + 1
        if w.startswith("Done at"): time.sleep(2)
        click(*m[1]); time.sleep(0.8)
    p = prog(); n = sum(p.get("sets", {}).values()); shot("all-done"); note("N28", not off and main_button() and main_button()[0] == "Finish workout" and n >= 24, f"a whole workout with only the main button, no scrolling: pressed {seen}, waited {waits} s to get ready; missing {off}; {n} sets, finisher {p.get('fin')}")
    m = main_button()
    if m: click(*m[1]); time.sleep(1.2)
    shot("finish"); dump("finish"); (may_tap("Finish", wait=2) or may_tap("Only today", wait=2)); time.sleep(1.8); shot("finished"); s = W()["sessions"]; note("N28-saved", len(s) == 1, f"saved: {[(x['minutes'], x['sets']) for x in s]}; Undo offered {see('Undo', exact=True)}; {' | '.join(words())[:240]}")
    time.sleep(11); top(); tap("Edit"); time.sleep(1.2); shot("edit-finished"); dump("the finished workout"); m0 = W()["sessions"][0]["minutes"]; tap("More minutes"); time.sleep(0.6); m1 = W()["sessions"][0]["minutes"]
    for _ in range(12):
        if see("Delete workout"): break
        up(900)
    shot("edit-finished-end"); note("N29", m1 == m0 + 1 and see("Delete workout"), f"a finished workout can be changed: {m0} -> {m1} minutes, Delete workout at the end {see('Delete workout')}")


def beside(label):
    """The number that belongs to a stepper with this label, and its + button."""
    l = next((b for t, c, b, n in items(PKG) if t.upper() == label.upper()), None)
    if not l: return None, None
    y = (l[1] + l[3]) / 2
    v = next(((t, b) for t, c, b, n in items(PKG) if re.fullmatch(r"\d+(\.\d+)?", t) and abs((b[1] + b[3]) / 2 - y) < 60 and b[0] > l[2]), None)
    return v, next((b for t, c, b, n in items(PKG) if c == f"More {label.lower()}"), None)


def typing():
    """The weight is typed, held and refused."""
    d = fix.base(MON); d["workout"]["plans"][0]["warmup"] = False; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(0.6); shot("ring"); up(450); shot("ring-lower"); dump("the ring's page")
    v, more = beside("KG"); log("the weight:", v, "its +:", more)
    if not v: note("N32", None, "no weight on the page: " + " | ".join(words())[:300]); return
    b = v[1]; click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1); shot("type-weight"); dump("typing a weight")
    if not fields(): note("N32", False, "tapping the weight opens nothing to type it in"); return
    fill(0, "99999"); keyboard_away(); tap("OK"); time.sleep(0.6); shot("type-99999"); bad = see("0 to 999 kg"); fill(0, "37.5"); keyboard_away(); tap("OK"); time.sleep(0.8); shot("typed"); v2, more = beside("KG"); note("N32", bad and v2 and v2[0] == "37.5", f"99999 is refused with the reason {bad}; 37.5 typed, the page says {v2 and v2[0]}")
    x, y = (more[0] + more[2]) // 2, (more[1] + more[3]) // 2; sh(f"input swipe {x} {y} {x} {y} 2500"); time.sleep(0.8); v3 = beside("KG")[0]; time.sleep(1.5); v4 = beside("KG")[0]; note("N32-hold", v3 and float(v3[0]) > 42 and v3[0] == v4[0], f"holding + for 2.5 s: 37.5 -> {v3 and v3[0]}, and it stays there {v4 and v4[0]}")


def today_only():
    """Swapped for today: the plan stays."""
    tab("Workout"); names = [l["name"] for l in W()["plans"][0]["lifts"]]; tap("List", scroll=True); time.sleep(1); top(); m = next((c for t, c, b, n in items(PKG) if c.startswith("More for")), None); log(m)
    if m: tap(m, scroll=True); time.sleep(0.8); shot("menu"); r = may_tap("Swap for another exercise", wait=2, scroll=True); time.sleep(1.5); shot("swap"); dump("swap")
    f = next((b for t, c, b, n in items(PKG) if b[1] > 700 and t and len(t) > 6 and "xercise" not in t), None)
    if f: click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(1.5); shot("swap-this"); (may_tap("Use instead of", exact=False, wait=2)); time.sleep(1.5); shot("swapped")
    now = [l["name"] for l in W()["plans"][0]["lifts"]]; note("N31", now == names, f"swapped today: the plan still has the same exercises {now == names}; Workout shows {' | '.join(words())[:240]}")


def turns():
    """Classic A/B on Monday, Wednesday and Friday over two weeks."""
    out = []
    for i, day in enumerate(("2027-01-04", "2027-01-06", "2027-01-08", "2027-01-11", "2027-01-13", "2027-01-15")):
        set_date(day + " 18:00:00")
        if i == 0: write_data(fix.base(MON))
        launch(3, fresh=True); tab("Workout"); time.sleep(0.6); w = next((x for x in words() if re.fullmatch(r"Workout [A-Z]", x)), "?"); out.append(w)
        tap("List", scroll=True); time.sleep(0.6); up(500)
        may_tap("Log without timing", wait=1) or may_tap("Done", wait=2, scroll=True); time.sleep(0.6); may_tap("Skip rest", wait=1); top(); tap("Finish workout", scroll=True); time.sleep(0.8)
        for b in ("Finish workout", "Finish", "Only today"):
            if may_tap(b, wait=1): break
        time.sleep(1.2)
    note("N30", out == ["Workout A", "Workout B"] * 3, f"Monday, Wednesday, Friday for two weeks: {out}; saved {[(s['day'][5:], s['letter']) for s in W()['sessions']]}"); shot("turns"); tab("Today"); shot("turns-today"); set_date(MON + " 10:00:00")


def history():
    write_data(fix.month(MON, 35)); set_date(MON + " 10:00:00"); launch(3, fresh=True); tab("Workout"); tap("All", scroll=True); time.sleep(1.2); shot("all-finished"); dump("all finished workouts"); n = len(W()["sessions"])
    f = next((b for t, c, b, n_ in items(PKG) if re.fullmatch(r"Workout [AB]", t) and b[1] > 300), None)
    if f: click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(1.2); shot("one-of-them"); dump("one of them"); tap("Delete workout", scroll=True); time.sleep(1); a = len(W()["sessions"]); shot("deleted"); u = may_tap("Undo", wait=3); time.sleep(1); note("N29-delete", a == n - 1 and len(W()["sessions"]) == n, f"deleted {n} -> {a}, Undo {u} -> {len(W()['sessions'])}")


def seconds():
    """A plank in a finished workout is in seconds, also in the box to change it."""
    d = fix.month(MON, 14); s = d["workout"]["sessions"][-1]; s["lifts"].insert(0, {"id": "t_cx_plank", "name": "Forearm plank", "sets": [{"reps": 45, "kg": 0.0, "sec": 45}, {"reps": 40, "kg": 0.0}]}); s["sets"] += 2
    write_data(d); set_date(MON + " 10:00:00"); launch(3, fresh=True); tab("Workout"); tap("All", scroll=True); time.sleep(1.2)
    f = next((b for t, c, b, n_ in items(PKG) if re.fullmatch(r"Workout [AB]", t) and b[1] > 300), None); click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(1.2); shot("plank"); a = see("45 s") and see("40 s") and not see("45 reps")
    may_tap("45 s", wait=1); time.sleep(0.8); shot("plank-change"); b = see("Seconds"); may_tap("More seconds", wait=1); may_tap("Save", wait=1); time.sleep(1); x = W()["sessions"][-1]["lifts"][0]["sets"][0]; note("N29-seconds", a and b and x["reps"] == x["sec"] == 50, f"a plank reads 45 s and 40 s: {a}, its box says Seconds: {b}, after + it's {x}")


def names():
    """Old workouts keep their name after another plan is chosen."""
    write_data(fix.month(MON, 21)); launch(3, fresh=True); menu("Plan"); time.sleep(1); shot("plan"); tap("Ready-made plans", scroll=True); time.sleep(1); shot("ready-made"); tap("Upper / Lower", scroll=True); time.sleep(1); tap("Use this plan", scroll=True); time.sleep(2.5); shot("new-plan"); launch(2, fresh=True); tab("Workout"); tap("All", scroll=True); time.sleep(1); shot("old-names"); ws = " | ".join(words()); note("N34", "Workout A" in ws or "Workout B" in ws, f"last week's workouts after a new plan: {ws[:300]}")


def deload():
    d = fix.base(MON); d["workout"]["programStart"] = fix.add(MON, -21); d["workout"]["programOn"] = True; a = d["workout"]["plans"][0]; a["warmup"] = False; a["lifts"][0]["sets"] = 1; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(1); shot("deload"); ws = " | ".join(words()); note("N36", "of 2" not in ws.split("NEXT")[0][:200], f"an exercise of one set in the lighter week: {ws[:260]}")


def half():
    """Left half done, opened a week later."""
    write_data(fix.base(MON)); set_date(MON + " 10:00:00"); launch(3, fresh=True); tab("Workout"); tap("List", scroll=True); time.sleep(0.6)
    for _ in range(3): may_tap("Done", wait=2, scroll=True); time.sleep(0.5); may_tap("Skip rest", wait=1)
    log(prog()); home(); set_date("2027-01-11 18:00:00"); launch(3); tab("Workout"); shot("week-later"); s = W()["sessions"]; note("N21-week", not prog().get("sets") and all(x["minutes"] < 60 for x in s), f"left half done for a week: now ticked {prog().get('sets')}; saved {[(x['day'], x['minutes'], x['sets']) for x in s]}; {' | '.join(words())[:200]}"); tab("Today"); top(); shot("week-later-today"); log(" | ".join(words())[:300])


def new_workout():
    """Two workouts can't share a name; the box to make one shows whole words."""
    menu("Plan"); time.sleep(0.8); tap("New workout", scroll=True); time.sleep(1); shot("new-workout"); dump("new workout"); fill(0, "Workout A"); keyboard_away(); time.sleep(0.5); shot("same-name"); tap("Create empty"); time.sleep(1.5); shot("two-names"); names = [p["name"] or "Workout " + p["id"] for p in W()["plans"]]; note("N33", len(names) == 3 and len(set(names)) == 3, f"a second 'Workout A' made: the workouts are now called {names}; {' | '.join(words())[:160]}")


def odd():
    """Reps that make no sense are refused where they're typed."""
    menu("Exercise library"); time.sleep(1); fill(0, "hammer curl"); time.sleep(1.2); keyboard_away()
    b = next(b for t, c, b, n in items(PKG) if "ammer curl" in t.lower() and b[1] > 700); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2); shot("library-exercise"); tap("Add to a workout", exact=False, scroll=True); time.sleep(1); shot("add-exercise"); dump("add an exercise")
    n0 = [len(p["lifts"]) for p in W()["plans"]]
    for v, ok in (("abc", False), ("0", False), ("12345678901", False), ("", False), ("8–12", True)):
        fill(0, v); keyboard_away(); time.sleep(0.3); tap("Add"); time.sleep(0.9); shot("reps-" + (re.sub(r"\W", "_", v) or "empty")); hint = see("Like 10 or 8–12"); n1 = [len(p["lifts"]) for p in W()["plans"]]
        note("N33-reps", (n1 != n0 and not hint) if ok else (n1 == n0 and hint), f"reps {v!r}, Add pressed: says 'Like 10 or 8–12' {hint}, exercises {n0} -> {n1}")


def parts():
    install("new", clean=True); set_date(MON + " 10:00:00"); b = lambda: fix.base(MON)
    for id, fn, st in (("N28", whole, b), ("N32", typing, None), ("N31", today_only, b), ("N30", turns, None), ("N29", history, None), ("N29s", seconds, None), ("N34", names, None), ("N36", deload, None), ("N21", half, None), ("N33", new_workout, b), ("N35", odd, b)):
        part(id, fn, start=st)
