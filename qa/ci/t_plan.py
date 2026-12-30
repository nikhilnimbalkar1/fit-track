"""F: the plan, its workouts and days, sets, supersets, warm-up, ready-made plans, the exercise library and the 12-week program."""
import copy, time
import lib, fix
from lib import *

MON = "2027-01-04"


def W():
    return data()["workout"]


def P(letter="A"):
    return next((p for p in W()["plans"] if p["id"] == letter), None)


def plan(letter=None):
    menu("Plan")
    if letter:
        tap(f"Workout {letter}", scroll=True); time.sleep(0.8)


def f1():
    plan(); shot("plan"); dump("Plan")
    tap("Every day"); time.sleep(0.8); shot("every-day"); dump("Every day"); note("F1-every", W()["scheduleOn"] is False, f"Every day: scheduleOn {W()['scheduleOn']}")
    tap("Set days"); time.sleep(0.6)
    # Workouts take turns: a tap on a day makes it a training day or a rest day.
    tap("Monday, Workout A"); time.sleep(0.8); shot("turns-no-monday"); note("F1-turns", "1" not in W()["schedule"] and len(W()["schedule"]) == 2 and see("Monday, rest"), f"Monday taken off while workouts take turns: {W()['schedule']}")
    tap("Monday, rest"); time.sleep(0.8); note("F1-turns-back", len(W()["schedule"]) == 3 and see("Monday, Workout A"), f"and put back: {W()['schedule']}")
    flip("Workouts take turns"); note("F1-turns-off", W().get("turns") is False, f"Workouts take turns off: {W().get('turns')}, days {W()['schedule']}")
    tap("Monday, Workout A"); time.sleep(0.8); shot("day-sheet"); dump("Monday's sheet")
    b = [b for t, c, b, n in items(PKG) if t == "Workout B"][-1]; click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1)
    note("F1-day", W()["schedule"].get("1") == "B", f"Monday given to B: {W()['schedule']}")
    for dow, n in (("Monday", "B"), ("Wednesday", "B"), ("Friday", "A")):
        top(); tap(f"{dow}, Workout {n}"); time.sleep(0.6); tap("Rest"); time.sleep(0.8)
    note("F1-none", not W()["schedule"], f"every day set to Rest: {W()['schedule']}, scheduleOn {W()['scheduleOn']}")
    shot("no-days"); dump("no days at all"); back(); tab("Workout"); shot("workout-no-days"); dump("Workout with no days"); tab("Today"); shot("today-no-days"); dump("Today with no days")
    plan(); top()
    for dow in ("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"):
        tap(f"{dow}, rest", quiet=True); time.sleep(0.6); b = [b for t, c, b, n in items(PKG) if t == "Workout A"][-1]; click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(0.7)
    note("F1-all", len(W()["schedule"]) == 7, f"all seven days: {W()['schedule']}"); shot("all-days")


def new(name=None):
    tap("New workout", scroll=True); time.sleep(0.8)
    if name is not None: fill(0, name); time.sleep(0.3); keyboard_away()
    tap("Create empty"); time.sleep(1.2)


def f2():
    plan(); new(); shot("new-empty"); dump("new workout without a name"); note("F2-noname", None, f"no name given: {P('C')and (P('C')['id'], P('C')['name'])}")
    note("F2-start", enabled("Do this workout today") is False, f"an empty workout can be started: {enabled('Do this workout today')}")
    back(); new("Legs and a very very long name that is much longer than 30"); time.sleep(0.5); note("F2-long", None, f"long name kept as: {P('D')['name']!r}"); shot("new-long"); back()
    new("💪 पैर"); note("F2-emoji", P("E")["name"] == "💪 पैर", f"emoji and Hindi name: {P('E')['name']!r}"); back()
    new("Workout A"); log("same name as another:", [(p["id"], p["name"]) for p in W()["plans"]]); back()
    tap("New workout", scroll=True); time.sleep(0.8); shot("new-ready"); dump("new workout dialog"); up(500); shot("new-ready-2")
    t = next((c for t, c, b, n in items(PKG) if c.startswith("Add ") and c != "Add"), None); log("ready-made one:", t); tap(t); time.sleep(1.2); shot("new-from-ready"); dump("from a ready-made one")
    back(); shot("plan-seven"); back(); time.sleep(0.6); tab("Workout"); shot("workout-many"); dump("Workout with six workouts"); time.sleep(0.5)


def f2z():
    """26 workouts, A to Z, then one more."""
    d = fix.base(MON); a = d["workout"]["plans"][0]
    d["workout"]["plans"] = [dict(copy.deepcopy(a), id=chr(65 + i), name=f"Number {i + 1}", lifts=copy.deepcopy(a["lifts"][:2])) for i in range(26)]
    for p in d["workout"]["plans"]:
        for l in p["lifts"]: l["id"] = l["id"] + p["id"]
    write_data(d); launch(3); menu("Plan"); tap("New workout", scroll=True); time.sleep(0.8)
    may_tap("Create empty"); time.sleep(2); shot("workout-27"); bad = crashes("making the 27th workout")
    note("F2-27", not bad, f"the 27th workout: {'the app closes' if bad else 'made'}; running: {running()}, in front: {front_app()}")
    launch(3, fresh=True); menu("Exercise library"); time.sleep(1); fill(0, "curl"); time.sleep(1.2); keyboard_away(); tap("Dumbbell curl", exact=False) if see("Dumbbell curl") else click(540, 1000); time.sleep(1.2)
    may_tap("Add to a workout"); time.sleep(2); bad = crashes("adding an exercise with 26 workouts"); shot("add-with-26")
    note("F2-26-add", not bad, f"with 26 workouts, 'Add to a workout' in the library: {'the app closes' if bad else 'works'}")


def front_app():
    return sh("dumpsys activity activities | grep -m1 topResumedActivity").strip()[-70:]


def f3():
    plan("A"); shot("editor"); dump("editor"); up(); dump("editor, further down"); shot("editor-2"); up(); dump("editor, end"); shot("editor-3"); up(); shot("editor-4"); top()
    tap("Rename this workout"); time.sleep(0.6); fill(0, ""); tap("Save"); time.sleep(0.8); note("F3-blank", None, f"renamed to nothing: {P()['name']!r}, shown as {words()[-1] if words() else ''}"); shot("renamed-blank")
    tap("Rename this workout"); time.sleep(0.6); fill(0, "Push"); tap("Save"); time.sleep(0.8); note("F3-rename", P()["name"] == "Push", f"renamed: {P()['name']!r}")
    names = [l["name"] for l in P()["lifts"]]; log(names)
    tap(f"More for {names[0]}", scroll=True); time.sleep(0.5); shot("lift-menu"); tap("Move down"); time.sleep(0.8)
    note("F3-move", None, f"first one moved down: {[(l['name'], l.get('group')) for l in P()['lifts']][:4]}")
    top(); n0 = P()["lifts"][0]["name"]; tap(f"More for {n0}", scroll=True); time.sleep(0.4); tap("Remove"); time.sleep(0.9); u = snack(); shot("removed")
    note("F3-remove", n0 not in [l["name"] for l in P()["lifts"]] and u, f"removed {n0}: {len(P()['lifts'])} left, Undo offered: {u}")
    tap("Undo", wait=2); time.sleep(1); note("F3-undo", len(P()["lifts"]) == len(names), f"Undo: {len(P()['lifts'])} exercises")


def f3s():
    plan("A"); ls = P()["lifts"]; log([(l["name"], l.get("group")) for l in ls])
    for _ in range(6):
        s = next((c for t, c, b, n in items(PKG) if c.startswith("Split ")), None)
        if s: tap(s, quiet=True); time.sleep(0.8)
        else:
            up(700)
            if see("Finisher", exact=True): break
    top(); note("F3-split", not any(l.get("group") for l in P()["lifts"]), f"every superset split: {[(l['name'], l.get('group')) for l in P()['lifts']]}")
    for k in range(4):
        s = next((c for t, c, b, n in items(PKG) if c.startswith("Superset ")), None)
        if not s: up(500); s = next((c for t, c, b, n in items(PKG) if c.startswith("Superset ")), None)
        if s: tap(s, quiet=True); time.sleep(0.9)
        log(k, s, [(l["name"][:12], l.get("group")) for l in P()["lifts"]])
    shot("supersets"); dump("joined ones"); back(); back(); tab("Workout"); shot("workout-superset"); dump("Workout with a big superset")


def f3w():
    plan("A"); log("lifts", len(P()["lifts"]))
    for _ in range(9):
        if see("Add warm-up move", exact=True): break
        up(700)
    shot("warmup"); dump("warm-up"); m = [c for t, c, b, n in items(PKG) if c.startswith("More for ")]; log(m)
    tap("Add warm-up move"); time.sleep(0.8); shot("warm-picker"); dump("warm-up picker")
    for _ in range(4): sh("input swipe 540 1500 540 700 250"); time.sleep(0.5)
    if len(fields()) >= 2: fill(0, "Neck rolls"); fill(1, ""); keyboard_away(); tap("Add"); time.sleep(1)
    note("F3-warm", any(x["name"] == "Neck rolls" for x in (P().get("warm") or [])), f"own warm-up move with no amount: {(P().get('warm') or [])[-1:]}")
    may_tap("Neck rolls", scroll=False); time.sleep(0.6); shot("warm-amount"); may_tap("20 reps", wait=1); may_tap("Save", wait=1); time.sleep(0.6); log((P().get("warm") or [])[-1:])
    for _ in range(4): up(600)
    shot("finisher"); dump("finisher"); f = [t for t, c, b, n in items(PKG)]; may_tap("None", wait=1); time.sleep(0.6); note("F3-finisher", P()["finisher"] is None, f"finisher None: {P()['finisher']}")


def f3d():
    plan("A"); tap("Delete this workout"); time.sleep(0.6); shot("delete-ask"); dump("delete?"); tap("Delete"); time.sleep(1.2); shot("deleted"); dump("after deleting A")
    note("F3-delete", P() is None, f"left: {[p['id'] for p in W()['plans']]}, days {W()['schedule']}; Undo offered: {snack()}")
    tap("Undo", wait=2); time.sleep(1); note("F3-delete-undo", P() is not None and W()["schedule"].get("1") == "A", f"Undo: {[p['id'] for p in W()['plans']]}, days {W()['schedule']}")
    for l in ("A", "B"):
        tap(f"Workout {l}", scroll=True); time.sleep(0.6); tap("Delete this workout"); time.sleep(0.5); tap("Delete"); time.sleep(1.2)
    shot("no-workouts"); dump("Plan with no workouts"); back(); tab("Workout"); shot("workout-none"); dump("Workout with no workouts"); tab("Today"); shot("today-none"); dump("Today with no workouts")


def f4():
    d = fix.base(MON); write_data(d); launch(2.5); plan("A"); l = P()["lifts"][0]; log(l)
    tap(l["name"], scroll=True); time.sleep(0.9); shot("sets"); dump("sets of one exercise")
    for _ in range(3): tap("Add set", quiet=True)
    time.sleep(0.6); note("F4-add", P()["lifts"][0]["sets"] == l["sets"] + 3, f"three sets added: {P()['lifts'][0]['sets']} (was {l['sets']})")
    r = next(c for t, c, b, n in items(PKG) if c.startswith("Remove ")); tap(r); time.sleep(0.7); note("F4-remove", P()["lifts"][0]["sets"] == l["sets"] + 2, f"'{r}': {P()['lifts'][0]['sets']} sets; Undo offered: {snack()}")
    c = next(c for t, c, b, n in items(PKG) if c.startswith("Set 1") and "kg" in c); tap(c); time.sleep(0.7); shot("target"); dump("a set's target")
    for _ in range(3): may_tap("More kg", wait=1, quiet=True)
    for _ in range(4): may_tap("More From", wait=1, quiet=True) or may_tap("More from", wait=1, quiet=True)
    shot("target-changed"); dump("from raised over to"); tap("Same for all sets"); time.sleep(0.8); note("F4-all", None, f"saved for all: {P()['lifts'][0]}")
    c = next(c for t, c, b, n in items(PKG) if c.startswith("Set 1") and "reps" in c); tap(c); time.sleep(0.7); tap("Seconds"); time.sleep(0.4); tap("Each side"); time.sleep(0.4); shot("target-seconds"); dump("seconds, each side"); tap("Save"); time.sleep(0.8)
    note("F4-seconds", None, f"one set in seconds, the others in reps: {P()['lifts'][0].get('rows')} {P()['lifts'][0]['reps']}"); shot("sets-mixed"); dump("mixed sets")
    b = next((b for t, c, b, n in items(PKG) if c.startswith("Set 2") or t == "2"), None)
    if b: click((b[0] + b[2]) // 2 if b[2] - b[0] < 200 else b[0] + 40, (b[1] + b[3]) // 2); time.sleep(0.8); shot("set-type"); dump("set type"); may_tap("Drop set", wait=1) or back(); time.sleep(0.6)
    log(P()["lifts"][0].get("rows")); up(500)
    for _ in range(14): may_tap("Less rest", wait=1, quiet=True)
    time.sleep(0.5); note("F4-rest", P()["lifts"][0]["rest"] == 0, f"rest taken down as far as it goes: {P()['lifts'][0]['rest']} s"); shot("rest-0")
    back(); back(); back(); tab("Workout"); shot("workout-mixed"); dump("Workout after it")


def add(reps, kg="", sets_less=0):
    plan("A"); tap("Add exercise", scroll=True); time.sleep(1.5)
    fill(0, "hammer"); time.sleep(1.2); keyboard_away()
    b = next(b for t, c, b, n in items(PKG) if "ammer" in t and b[1] > 700); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2)
    tap("Add to Workout A"); time.sleep(0.8)
    fill(0, reps); fill(1, kg); keyboard_away(); shot(f"add-{len(reps)}"); tap("Add"); time.sleep(1.8)


def f5():
    for r, k in (("", ""), ("abc", "12,5"), ("0", "99999"), ("99999999999", ""), ("12–8", "0"), ("8-12", "2.25"), ("30 sec", "")):
        write_data(fix.base(MON)); launch(2.5); add(r, k); bad = crashes(f"reps {r!r}")
        no = see("Like 10 or 8–12"); l = P()["lifts"][-1]
        if no: back()  # the box stays open with a hint
        tab("Workout"); time.sleep(0.8); bad = bad or crashes(f"Workout with reps {r!r}")
        note("F5", not bad and no == (r in ("", "abc", "0", "99999999999", "12–8")), f"reps {r!r}, kg {k!r}: " + ("refused, with a hint" if no else f"saved as reps {l['reps']!r}, kg {W()['kg'].get(l['id'], l['kg'])}, {l['sets']} sets") + ("; the app closed" if bad else ""))
        if r == "8-12": d = W(); tap("List", wait=2); up(); up(); shot("reps-abc"); dump("list with reps abc")


def f5x():
    write_data(fix.base(MON)); launch(2.5); add("99999999999999"); time.sleep(1.5); bad = crashes("adding with 14 digits"); shot("reps-huge"); log("in front:", front_app())
    l = P()["lifts"][-1] if P() else None; log("saved:", l and (l["name"], l["reps"]))
    res = []
    for i in range(3):
        launch(3.5); c = crashes(f"start {i + 1} after it"); res.append("closes" if c else "opens")
        if not c:
            for t in ("Workout", "Food", "Progress", "Today"):
                try: tab(t); time.sleep(1)
                except RuntimeError as e: log(str(e)[:80])
                if crashes(f"{t} tab"): res.append(f"{t} tab closes it"); break
    shot("after-huge"); note("F5-huge", not bad and all(r == "opens" for r in res), f"reps 99999999999999: on adding {'the app closes' if bad else 'fine'}; the next starts: {res}; in front: {front_app()}")


def f6():
    plan(); tap("Ready-made plans", scroll=True); time.sleep(1); shot("ready"); dump("ready-made plans"); up(); shot("ready-2"); dump("ready-made plans, further down"); top()
    before = W(); names = [t for t, c, b, n in items(PKG) if b[1] > 500 and t]; log(names)
    b = next(b for t, c, b, n in items(PKG) if t and b[1] > 620 and b[3] - b[1] > 40 and not t.isupper()); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2); shot("one-ready"); dump("one ready-made plan")
    u = next((t for t, c, b, n in items(PKG) if t.startswith("Use ")), None); log("button:", u)
    if u: tap(u); time.sleep(1); shot("use-asked"); dump("after pressing it"); may_tap("Replace", wait=1) or may_tap("Use", wait=1); time.sleep(1.2)
    w = W(); note("F6", None, f"plans now {[(p['id'], p['name'], len(p['lifts'])) for p in w['plans']]}, days {w['schedule']} (were {before['schedule']}), Undo offered: {snack()}")
    if may_tap("Undo", wait=2): time.sleep(1); note("F6-undo", [p["name"] for p in W()["plans"]] == [p["name"] for p in before["plans"]], f"Undo: {[p['name'] for p in W()['plans']]}")


def f7():
    tab("Workout"); 
    if see("Start set"): tap("Log without timing"); time.sleep(0.8)
    log("half done:", W()["progress"].get("A", {}).get("sets"))
    plan("B"); tap("Do this workout today"); time.sleep(1.2); shot("b-today"); dump("Workout after choosing B")
    note("F7", see("Workout B"), f"B chosen on Monday while A is half done: progress {[(k, v.get('sets')) for k, v in W()['progress'].items()]}")
    set_date("2027-01-05 10:00:00"); stop(); launch(3); tab("Workout"); shot("rest-day"); dump("a rest day (Tuesday)")
    plan("A"); tap("Do this workout today"); time.sleep(1.2); shot("a-on-rest-day"); dump("A on a rest day"); note("F7-rest", see("Workout A"), "a workout chosen on a rest day")
    set_date(MON + " 10:00:00")


def f8():
    menu("Exercise library"); time.sleep(1.5); shot("library"); dump("library")
    for q in ("curl", "xyz", "é", "squat with a barbell on the back very low bar", "bench  press", "PUSHUP", "push up", "deadlift"):
        fill(0, q); time.sleep(1.3); n = next((t for t, c, b, n in items(PKG) if t.endswith(" exercises") or t == "1 exercise"), "?")
        note("F8", None, f"search {q!r}: {n}{' (No exercises found)' if see('No exercises found') else ''}")
    keyboard_away(); shot("library-search"); may_tap("Clear", wait=1); time.sleep(0.6)
    for g in ("Dumbbells", "Barbell", "Body only", "Machine", "All gear", "Any"):
        if may_tap(g, wait=0.5): time.sleep(0.8); log(g, next((t for t, c, b, n in items(PKG) if t.endswith(" exercises")), "?"))
    t0 = time.time()
    for _ in range(12): sh("input swipe 540 1900 540 300 120")
    log("twelve long swipes in", round(time.time() - t0, 1), "s"); gfx = sh(f"dumpsys gfxinfo {PKG} | grep -E 'Total frames|Janky frames:|90th|99th'"); note("F8-scroll", None, "scrolling the library: " + gfx.replace("\n", ", "))
    top(); y = 900
    for i in range(6):
        b = [b for t, c, b, n in items(PKG) if t and b[1] > 760 and b[3] < 2150]
        if not b: break
        x = b[(i * 3) % len(b)]; click(500, (x[1] + x[3]) // 2); time.sleep(1.1); log("exercise:", " | ".join(words())[:260]); shot(f"exercise-{i}"); back(); time.sleep(0.5); up(900)


def f9():
    settings("Workouts"); shot("set-workouts"); dump("Settings, Workouts"); note("F9-page", None, " | ".join(words())[:400])
    for wk in (0, 3, 6, 11, 12, 13, 20, 60):
        d = fix.base(MON); d["workout"]["programStart"] = fix.add(MON, -7 * wk); d["workout"]["programOn"] = d["workout"].get("programOn", True); write_data(d); launch(2.5); tab("Workout"); time.sleep(0.6)
        note("F9", None, f"{wk} weeks after the start, Workout says: " + " | ".join(words())[:230])
        if wk in (3, 12): shot(f"week-{wk + 1}")


def parts():
    install("new", clean=True)
    set_date(MON + " 10:00:00")
    b = lambda: fix.base(MON)
    for id, fn, st in (("F1", f1, b), ("F2a", f2, b), ("F2z", f2z, None), ("F3a", f3, b), ("F3s", f3s, b), ("F3w", f3w, b), ("F3d", f3d, b), ("F4", f4, None), ("F5a", f5, None), ("F5x", f5x, None), ("F6", f6, b), ("F7", f7, b), ("F8", f8, b), ("F9", f9, b)):
        part(id, fn, start=st)
        rotate(False)
