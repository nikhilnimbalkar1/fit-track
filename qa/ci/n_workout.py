"""New version: a whole workout with the main button always on screen, typed weights, today's changes that leave the plan alone, finished workouts put right, workouts taking turns."""
import re, time
import lib, fix
from lib import *

MON = "2027-01-04"


def W(): return data()["workout"]
def prog(l="A"): return W()["progress"].get(l) or {}


NEXT = ("Skip rest", "Log set", "Mark done", "Done", "Log without timing")


def on_screen(w):
    """The button is there and whole, above the four tabs."""
    f = find(w, pkg=PKG)
    return f and f[0][3] <= 2160 and f[0][1] > 60 and f[0][3] - f[0][1] > 30


def whole():
    """Every step of a whole workout, pressing only what's on the screen; no scrolling at all."""
    tab("Workout"); shot("start"); off, seen, last = [], {}, None
    for i in range(170):
        if on_screen("Finish workout") and not any(on_screen(w) for w in NEXT) and sum(prog().get("sets", {}).values()) >= 20: break
        w = next((w for w in NEXT if on_screen(w)), None) or next((t for t, c, b, n in items(PKG) if t.startswith("Start ") and t not in ("Start set",) and b[3] <= 2160), None) or ("Start set" if on_screen("Start set") else None)
        if w is None:
            off.append(" | ".join(words()[:14])); shot(f"no-button-{len(off)}")
            if len(off) > 3: break
            up(500); continue
        if w not in seen: seen[w] = 1; shot("step-" + re.sub(r"\W+", "-", w)); log(w, "|", " | ".join(words()[:22]))
        else: seen[w] += 1
        b = find(w, pkg=PKG)
        if not b: continue
        click((b[0][0] + b[0][2]) // 2, (b[0][1] + b[0][3]) // 2); time.sleep(0.75)
    p = prog(); shot("all-done"); note("N28", not off and sum(p.get("sets", {}).values()) >= 20, f"a whole workout without scrolling once: buttons pressed {seen}; missing {off}; sets {p.get('sets')}")
    tap("Finish workout", scroll=True); time.sleep(1.2); shot("finish"); dump("finish"); (may_tap("Finish", wait=2) or may_tap("Only today", wait=2)); time.sleep(1.8); shot("finished"); s = W()["sessions"]; note("N28-saved", len(s) == 1, f"saved: {[(x['minutes'], x['sets']) for x in s]}; {' | '.join(words())[:240]}")
    if see("Undo", exact=True): log("Undo is offered")
    time.sleep(11); (may_tap("Edit", wait=2, scroll=True)); time.sleep(1.2); shot("edit-finished"); dump("the finished workout"); note("N29", see("Delete workout"), f"a finished workout can be changed: {' | '.join(words())[:300]}")


def typing():
    """The weight is typed, held and refused."""
    d = fix.base(MON); d["workout"]["plans"][0]["warmup"] = False; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(0.6); shot("ring"); w = next((t or c for t, c, b, n in items(PKG) if re.fullmatch(r"\d+(\.\d+)?", t) and n.get("clickable") == "true"), None); log("numbers:", [(t, b) for t, c, b, n in items(PKG) if re.fullmatch(r"[\d.–]+", t)])
    k = find("Type the weight", exact=False) or find("Type the kg", exact=False)
    if not k: k = next(((b, n) for t, c, b, n in items(PKG) if t == "10" and b[1] > 600), None)
    if k: click((k[0][0] + k[0][2]) // 2, (k[0][1] + k[0][3]) // 2); time.sleep(1); shot("type-weight"); dump("typing a weight")
    if fields():
        fill(0, "99999"); time.sleep(0.4); shot("type-99999"); bad = see("999 kg"); fill(0, "37.5"); keyboard_away(); (may_tap("OK", wait=1) or may_tap("Save", wait=1)); time.sleep(0.8); shot("typed"); note("N32", see("37.5"), f"99999 is refused with the reason {bad}; 37.5 typed: {' | '.join(words())[:200]}")
    else: note("N32", None, "no field to type a weight in: " + " | ".join(words())[:300])
    m = [b for t, c, b, n in items(PKG) if "More kg" in c or "More weight" in c]
    if m:
        a = [w for w in words() if re.fullmatch(r"\d+(\.\d+)?", w)]; x, y = (m[0][0] + m[0][2]) // 2, (m[0][1] + m[0][3]) // 2; sh(f"input swipe {x} {y} {x} {y} 2500"); time.sleep(0.8); b = [w for w in words() if re.fullmatch(r"\d+(\.\d+)?", w)]; note("N32-hold", a != b, f"holding + for 2.5 s: {a[:4]} -> {b[:4]}")


def today_only():
    """Swapped for today: the plan stays."""
    tab("Workout"); names = [l["name"] for l in W()["plans"][0]["lifts"]]; tap("List", scroll=True); time.sleep(1); m = next((c for t, c, b, n in items(PKG) if c.startswith("More for")), None); log(m)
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
    if f: click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(1.2); shot("one-of-them"); dump("one of them"); tap("Delete workout", scroll=True); time.sleep(1); (may_tap("Delete", wait=1)); time.sleep(1); a = len(W()["sessions"]); shot("deleted"); u = may_tap("Undo", wait=2); time.sleep(1); note("N29-delete", a == n - 1 and len(W()["sessions"]) == n, f"deleted {n} -> {a}, Undo {u} -> {len(W()['sessions'])}")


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
    menu("Plan"); time.sleep(0.8); tap("New workout", scroll=True); time.sleep(1); shot("new-workout"); dump("new workout"); fill(0, "Workout A"); keyboard_away(); time.sleep(0.5); shot("same-name"); on = enabled("Create empty"); said = [w for w in words() if "already" in w.lower() or "taken" in w.lower() or "another" in w.lower()]; note("N33", on is False or bool(said), f"a second 'Workout A': Create empty can be pressed {on}, says {said}")


def odd():
    """Reps that make no sense are refused where they're typed."""
    menu("Exercise library"); time.sleep(1); fill(0, "hammer curl"); time.sleep(1.2); keyboard_away()
    b = next(b for t, c, b, n in items(PKG) if "ammer curl" in t.lower() and b[1] > 700); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2); shot("library-exercise"); tap("Add to a workout", exact=False, scroll=True); time.sleep(1); shot("add-exercise"); dump("add an exercise")
    for v, ok in (("abc", False), ("0", False), ("12345678901", False), ("", False), ("8–12", True)):
        fill(0, v); keyboard_away(); time.sleep(0.4); e = enabled("Add"); hint = [w for w in words() if "Like" in w]; note("N33-reps", e is ok, f"reps {v!r}: Add can be pressed {e}, says {hint}"); shot("reps-" + (re.sub(r"\W", "_", v) or "empty"))


def parts():
    install("new", clean=True); set_date(MON + " 10:00:00"); b = lambda: fix.base(MON)
    for id, fn, st in (("N28", whole, b), ("N32", typing, None), ("N31", today_only, b), ("N30", turns, None), ("N29", history, None), ("N34", names, None), ("N36", deload, None), ("N21", half, None), ("N33", new_workout, b), ("N35", odd, b)):
        part(id, fn, start=st)
