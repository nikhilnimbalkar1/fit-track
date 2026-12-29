"""G, H, I: activities, progress, weekly report, profile, goals and the coach."""
import copy, re, time
import lib, fix
from lib import *

T = "2027-01-04"  # a Monday


def acts(day=T):
    return [(a["type"], a["name"], a["min"], a["kcal"]) for a in (data()["days"].get(day) or {}).get("act", [])]


def activity():
    tab("Today"); top(); tap("Activity", scroll=True); time.sleep(1)


def g1():
    activity(); shot("activity"); dump("Log activity"); up(); dump("Log activity, further down"); shot("activity-2"); top()
    for k in ("Run", "Cycle", "Cycling", "Swim", "Yoga", "Sport", "Sports", "HIIT", "Stairs", "Gym", "Other", "Walk"):
        if may_tap(k, wait=0.6):
            time.sleep(0.5); up(500); log(k, "->", " | ".join(w for w in words() if "kcal" in w or w.replace(",", "").isdigit() or w.startswith("Log ")))
            top()
    may_tap("Walk", wait=1); up(300)
    for _ in range(8): may_tap("Less Minutes", wait=0.6, quiet=True) or may_tap("Less minutes", wait=0.6, quiet=True)
    dump("as short as possible"); may_tap("90", wait=1)
    for _ in range(3): may_tap("More Minutes", wait=0.6, quiet=True) or may_tap("More minutes", wait=0.6, quiet=True)
    dump("90 and three times more"); shot("activity-105")
    tap("Edit", scroll=True); time.sleep(0.5); fill(0, "99999"); time.sleep(0.4); shot("own-kcal"); keyboard_away(); tap("Done", scroll=True); time.sleep(0.4); dump("own kcal"); tap("Reset"); time.sleep(0.3)
    tap("Edit", scroll=True); time.sleep(0.8)
    for _ in range(5): sh("input keyevent KEYCODE_DEL")  # the field has the cursor but is behind the keyboard
    typed("0"); keyboard_away(); tap("Done", scroll=True); time.sleep(0.4); dump("own kcal 0")
    b = next(t for t, c, b, n in items(PKG) if t.startswith("Log ") and "activity" not in t); tap(b); time.sleep(1.2); shot("logged-walk"); note("G1", len(acts()) == 1, f"'{b}' logs {acts()}, Undo offered: {snack()}")
    activity(); tap("Yesterday"); time.sleep(0.4); may_tap("Run", wait=1); b = next(t for t, c, b, n in items(PKG) if t.startswith("Log ") and "activity" not in t); tap(b); time.sleep(1.2)
    note("G1-yesterday", len(acts("2027-01-03")) == 1, f"'{b}' on Yesterday: {acts('2027-01-03')}")
    activity(); dump("Log activity with recent ones"); shot("again"); tap("Log again", scroll=True); time.sleep(1.2); note("G1-again", len(acts()) == 2, f"Log again: {acts()}")
    tab("Workout"); up(); up(); shot("activities-list"); dump("activities under Workout")
    n = acts()[0][1]; tap(n, scroll=True); time.sleep(0.8); shot("activity-dialog"); dump("an activity's box"); tap("Delete"); time.sleep(1); note("G1-delete", len(acts()) == 1, f"Delete: {acts()}, Undo offered: {snack()}")
    may_tap("Undo", wait=2); time.sleep(0.8); note("G1-undo", len(acts()) == 2, f"Undo: {len(acts())}")


def row(i):
    """One exercise; the keyboard goes away after each field, because it covers the next one."""
    for k, v in enumerate(("Bench press", "3", "10", "40")): fill(i + k, v); keyboard_away(); time.sleep(0.4)


def g2():
    activity(); tap("Gym"); time.sleep(0.6); up(); dump("Gym"); shot("gym")
    tap("Add exercise", exact=False, scroll=True); time.sleep(0.5); up(400); fs = texts(); log("fields", fs)
    row(len(fs) - 4); shot("gym-row"); dump("one exercise")
    rotate(); shot("gym-rotated"); rotate(False); time.sleep(0.6); up(); up(); t = texts(); shot("gym-after-rotation"); note("G2-rotate", "Bench press" in t, f"after turning the phone and back the fields hold {t}")
    if "Bench press" not in t: tap("Add exercise", exact=False, scroll=True); time.sleep(0.5); up(400); row(len(texts()) - 4)
    tap("Add exercise", exact=False, scroll=True); time.sleep(0.6); b = next(t for t, c, b, n in items(PKG) if t.startswith("Log ") and "activity" not in t); tap(b); time.sleep(1.2)
    a = (data()["days"].get(T) or {}).get("act", [{}])[-1]; note("G2", None, f"gym logged with one full and one empty exercise: {a}")
    activity(); tap("Describe it", scroll=True); time.sleep(0.6); up(500); fill(len(texts()) - 1, "45 min gym: bench 3x10 at 20 kg"); keyboard_away(); tap("Fill in", exact=False, scroll=True); time.sleep(1.5); shot("describe"); dump("Describe it without a key"); note("G2-describe", see("key"), "Describe it without a Gemini key: " + " | ".join(w for w in words() if "key" in w.lower()))


def g3():
    for v in (0, 0.5, 1):
        d = fix.base(T); d["profile"]["eatBack"] = v; d["days"] = {T: {"food": [{"id": 1, "name": "Lunch", "kcal": 700, "p": 20, "c": 80, "f": 20, "meal": "lunch", "t": fix.ms(T, 13), "src": "quick"}], "act": [{"id": 2, "type": "run", "name": "Run", "min": 60, "intensity": "mod", "kcal": 600, "t": fix.ms(T, 8)}], "water": 2}}
        write_data(d); launch(2.5); a = " | ".join(words()[:14]); tab("Food"); note("G3", None, f"600 kcal burned, eaten 700, add back {v:.0%}: Today says {a}; Food says {' | '.join(words()[8:20])}")
        if v == 1: shot("eat-back")


def weighed(rows, **p):
    d = fix.base(T); d["weights"] = [{"day": fix.add(T, -a), "kg": k} for a, k in rows]; d["profile"].update(p); return d


def h1():
    tab("Progress"); shot("progress-1-weigh-in"); dump("Progress, one weigh-in")
    for v in ("82,5", "20", "400", ".", "", "0", "81.25", "29.9", "300"):
        fill(0, v); keyboard_away(); tap("Log"); time.sleep(0.8); w = data()["weights"][-1]; note("H1", None, f"weight {v!r}: now {w['day']} {w['kg']}, field says {texts()[:1]}, message {[x for x in words() if 'etween' in x or 'eight' in x][:3]}")
    note("H1-twice", len([w for w in data()["weights"] if w["day"] == T]) == 1, f"weigh-ins today: {[w for w in data()['weights'] if w['day'] == T]}"); shot("weighed-300"); up(700); shot("weighed-300-chart")
    write_data(weighed([(200 - i, 90 - i * 0.04 + (i % 3) * 0.3) for i in range(200)])); launch(3); tab("Progress"); shot("weights-200"); up(700); dump("200 weigh-ins"); shot("weights-200-chart"); tap("Show all", exact=False, scroll=True); time.sleep(0.8); up(); shot("weights-all"); dump("all weigh-ins")
    k = next(t for t, c, b, n in items(PKG) if re.fullmatch(r"[\d.]+ kg", t)); tap(k); time.sleep(0.6); shot("weigh-dialog"); dump("one weigh-in"); n0 = len(data()["weights"]); tap("Delete"); time.sleep(0.8); note("H1-delete", len(data()["weights"]) == n0 - 1, f"deleted one of {n0}: {len(data()['weights'])} left, Undo offered: {snack()}")
    write_data(weighed([])); launch(2.5); tab("Progress"); shot("weights-0"); dump("no weigh-ins at all"); tab("Today"); dump("Today with no weigh-ins"); up(600); shot("today-weights-0")


def h2():
    for name, rows, p in (("down", [(28, 82), (21, 81.4), (14, 80.9), (7, 80.1), (0, 79.6)], {}), ("up", [(28, 82), (21, 82.4), (14, 83), (7, 83.6), (0, 84.5)], {}), ("reached", [(60, 82), (30, 78), (0, 74.8)], {}), ("goal above start", [(14, 60), (7, 60.4), (0, 61)], {"startKg": 60.0, "goalKg": 70.0}), ("one far away", [(700, 95), (0, 80)], {})):
        write_data(weighed(rows, **p)); launch(2.5); tab("Progress"); time.sleep(0.6); shot("weights-" + name.replace(" ", "-")); a = " | ".join(words())[:420]; up(700); note("H2", None, f"weights {name}: {a}"); shot("weights-" + name.replace(" ", "-") + "-2")


def h3():
    """Each lift's page checked against the sessions in the file."""
    ses = data()["workout"]["sessions"]; tab("Progress"); tap("Strength"); time.sleep(1); shot("strength"); dump("Strength")
    for _ in range(9):
        b = find("Goblet squat")
        if b and (b[0][1] + b[0][3]) // 2 < 620: break
        up(600 if not b else max(120, min(600, (b[0][1] + b[0][3]) // 2 - 420)))
        time.sleep(0.6)
    b = find("Goblet squat")[0]; y = (b[1] + b[3]) // 2; done = []; shot("strength-lifts")
    for _ in range(14):
        new = [(t, b) for t, c, b, n in items(PKG) if t and abs((b[1] + b[3]) // 2 - y) < 40 and t not in done and b[0] > 40 and b[2] < 1040]
        for t, b in new:
            done.append(t); click((b[0] + b[2]) // 2, y); time.sleep(0.9); ws = words()
            mine = [x for s in ses for l in s["lifts"] if l["name"] == t for x in l["sets"]]
            rm = max([x["kg"] * (1 + x["reps"] / 30) for x in mine] or [0]); big = max(mine, key=lambda x: (x["kg"], x["reps"])) if mine else None
            most = max([x["reps"] for x in mine] or [0]); i = next((k for k, w in enumerate(ws) if w in ("best set", "best")), 0)
            note("H3", None, f"{t}: by hand best {big and (big['kg'], big['reps'])}, most reps {most}, 1-rep max {rm:.1f}; the page: " + " | ".join(ws[max(0, i - 9): i + 4])[:260])
            if len(done) in (1, 7): shot("strength-lift")
        if not new: break
        swipe_left(y); time.sleep(0.8)
    log("lifts seen", done)
    for _ in range(4): up(900)
    shot("personal-bests"); dump("Personal bests")


PARTS = {"Chest": ["chest"], "Shoulders": ["shoulders"], "Biceps": ["biceps"], "Forearms": ["forearms"], "Abs": ["abdominals"], "Quads": ["quadriceps", "adductors", "abductors"], "Traps": ["traps", "neck"],
         "Back": ["lats", "middle back"], "Triceps": ["triceps"], "Lower back": ["lower back"], "Glutes": ["glutes"], "Hamstrings": ["hamstrings"], "Calves": ["calves"]}


def muscles():
    """Progress, Strength, Muscles: right after a start, then after the exercise list was opened once."""
    import json
    lib = {e["id"]: e for e in json.load(open("app/src/main/assets/exercises.json", encoding="utf-8"))}
    d = data()["workout"]; link = {l["id"]: l.get("ex") for p in d["plans"] for l in p["lifts"]}; hand = dict.fromkeys(PARTS, 0.0)
    for s in d["sessions"]:
        if fix.add(T, -7) <= s["day"] < T:
            for l in s["lifts"]:
                e = lib.get(link.get(l["id"])); n = len(l["sets"])
                if not e: continue
                main = {k for k, v in PARTS.items() if set(v) & set(e["pm"])}; helps = {k for k, v in PARTS.items() if set(v) & set(e.get("sm") or [])} - main
                for k in main: hand[k] += n
                for k in helps: hand[k] += n / 2

    def read():
        tab("Progress"); tap("Strength"); time.sleep(1); tap("Last week"); time.sleep(1); shot("muscles"); got = {}; down = next((c for t, c, b, n in items(PKG) if c and ("orked" in c)), "")
        for _ in range(3):
            ws = words()
            for i, w in enumerate(ws[:-1]):
                if w in PARTS and re.match(r"^[0-9½]+$", ws[i + 1]): got.setdefault(w, ws[i + 1])
            up(400); time.sleep(0.5)
        return down, got
    log("by hand", hand)
    a, g = read(); note("H3-muscles", any(v not in ("0", "") for v in g.values()), f"FitTrack just started, last week's muscles: {a}; {g}; by hand {hand}")
    top(); menu("Exercise library"); time.sleep(3); shot("muscles-list-opened"); log("the exercise list:", " | ".join(words())[:200])
    for _ in range(4):
        if which_tab() != "?": break
        back(); time.sleep(0.8)
    a, g = read(); same = all(abs(float(g.get(k, "0").replace("½", ".5")) - v) < 0.6 for k, v in hand.items()); note("H3-muscles-2", same, f"after the exercise list was opened once: {a}; {g}; by hand {hand}")
    # Progress stays drawn under the exercise list, so it only counts again when its tab is left and opened anew.
    tab("Today"); time.sleep(1); a, g = read(); same = all(abs(float(g.get(k, "0").replace("½", ".5")) - v) < 0.6 for k, v in hand.items()); note("H3-muscles-3", same, f"then another tab and back to Progress: {a}; {g}; by hand {hand}")
    stop(); launch(3, fresh=True); a, g = read(); note("H3-muscles-4", any(v not in ("0", "") for v in g.values()), f"FitTrack closed and started again: {a}; {g}")


def h4():
    d = data(); tab("Progress"); tap("Food"); time.sleep(1); shot("progress-food"); dump("Progress, Food"); up(); shot("progress-food-2"); dump("Progress, Food, further down")
    days = [fix.add(T, -i) for i in range(6, -1, -1)]; k = [sum(f["kcal"] for f in (d["days"].get(x) or {}).get("food", [])) for x in days]; p = [sum(f["p"] for f in (d["days"].get(x) or {}).get("food", [])) for x in days]
    full = [x for x in k if x]; note("H4", None, f"by hand: last 7 days {dict(zip(days, k))}, average of days with food {sum(full) / max(1, len(full)):.0f} kcal, protein {sum(p) / max(1, len(full)):.0f} g; the screen: {' | '.join(words())[:500]}")


def h5():
    tab("Today"); up(); up(); may_tap("Weekly report", scroll=True); time.sleep(1); shot("report-monday"); dump("Weekly report on a Monday morning"); up(); shot("report-monday-2"); dump("Weekly report, further down"); top()
    note("H5-next", None, f"next week can be opened: {enabled('Next day')}")
    may_tap("Previous day", wait=1); time.sleep(0.8); shot("report-last"); dump("last week"); up(); shot("report-last-2"); dump("last week, further down"); d = data(); mon = "2026-12-28"; days = [fix.add(mon, i) for i in range(7)]
    k = [sum(f["kcal"] for f in (d["days"].get(x) or {}).get("food", [])) for x in days]; s = [x for x in d["workout"]["sessions"] if x["day"] in days]; w = [x for x in d["days"].get(mon, {}).get("act", [])]
    burned = sum(a["kcal"] for x in days for a in (d["days"].get(x) or {}).get("act", [])); mins = sum(a["min"] for x in days for a in (d["days"].get(x) or {}).get("act", [])); n = sum(len((d["days"].get(x) or {}).get("act", [])) for x in days); wat = [(d["days"].get(x) or {}).get("water", 0) for x in days]
    note("H6", None, f"by hand for 28 Dec to 3 Jan: kcal {k} average {sum(k) / 7:.0f}; {len(s)} workouts, {n} activities, {mins} min, {burned} kcal burned; water {wat}")
    top()
    for _ in range(7): may_tap("Previous day", wait=1, quiet=True)
    time.sleep(0.6); shot("report-empty"); dump("a week with no data")


def goals():
    menu("Profile"); tap("Edit profile"); time.sleep(1)


def i1():
    menu("Profile"); shot("profile"); dump("Profile"); up(); shot("profile-2"); tap("Edit profile", scroll=False) if see("Edit profile", exact=True) else (top(), tap("Edit profile")); time.sleep(1); shot("goals"); dump("Goals"); log("fields", texts()); up(); shot("goals-2"); dump("Goals, further down"); top()
    before = data()["profile"]
    fill(0, "A" * 60); fill(1, "10"); fill(2, "1000"); keyboard_away(); time.sleep(0.5); shot("goals-wrong"); dump("wrong values"); tap("Save"); time.sleep(1.2); m = [w for w in words() if "aved" in w]; p = data()["profile"]
    note("I1-top", not m, f"age 10 and height 1000: the app says {m}, kept age {p['age']} and height {p['heightCm']}, name of {len(p['name'])} letters"); shot("goals-saved")
    [back() or time.sleep(0.7) for _ in range(3) if which_tab() == "?"]; goals(); n = len(texts()); up(700); fs = texts(); log("fields further down", fs)
    for i in range(len(fs)):
        if fs[i] in ("82", "75", "82.0", "75.0"): fill(i, "500" if fs[i].startswith("82") else "10")
    keyboard_away(); up(); fs = texts(); fill(len(fs) - 1, "500"); keyboard_away(); time.sleep(0.4); shot("goals-wrong-2"); dump("start 500, goal 10, own target 500"); tap("Save"); time.sleep(1.2); m = [w for w in words() if "aved" in w]; p = data()["profile"]
    note("I1-kg", not m, f"start 500 kg, goal 10 kg, own target 500 kcal: the app says {m}, kept start {p['startKg']}, goal {p['goalKg']}, own target {p.get('ownKcal')}")


def i2():
    goals(); fill(0, "Changed Name"); keyboard_away(); rotate(); shot("goals-rotated"); rotate(False); note("I2-rotate", "Changed Name" in texts(), f"after turning the phone the name field holds {texts()[:1]}"); fill(0, "Changed Again"); keyboard_away(); back(); time.sleep(0.6); shot("goals-left"); note("I2-leave", see("Discard") or see("Save"), f"Back with unsaved changes: name is {data()['profile']['name']!r}, on screen {' | '.join(words())[:150]}")


def i3():
    for v, k in (("goal above weight", {"goalKg": 90.0}), ("own target", {"ownKcal": 1500}), ("fast pace", {"rate": 1.0}), ("no age", {"age": None}), ("small and old", {"age": 80, "heightCm": 145.0, "sex": "f", "rate": 0.75})):
        d = fix.base(T); d["profile"].update(k)
        if v == "small and old": d["weights"] = [{"day": T, "kg": 45.0}]; d["profile"]["startKg"] = 46.0; d["profile"]["goalKg"] = 42.0
        write_data(d); launch(2.5); a = " | ".join(words()[:12]); goals(); note("I3-target", None, f"{v}: Today says {a}; Goals says {' | '.join(words()[:9])}")


def i4():
    menu("Coach"); time.sleep(0.8); shot("coach"); dump("Coach without a key"); tap("This week"); time.sleep(0.5); dump("Coach, this week"); r = may_tap("Get insights", wait=1); time.sleep(1); shot("coach-no-key"); note("I4", None, f"Get insights without a key ({'pressed' if r else 'no such button'}): " + " | ".join(words())[:200]); may_tap("Add a Gemini key", wait=1); time.sleep(0.8); shot("ai-page"); dump("AI page")
    d = fix.base(T); d["apiKey"] = "not-a-real-key"; d["insights"] = {"range": "day", "headline": "Old tips", "tips": [{"title": "Drink", "text": "More water"}], "at": fix.ms(T, 9)}
    write_data(d); launch(2.5); menu("Coach"); time.sleep(0.8); shot("coach-tips"); dump("Coach with tips"); may_tap("Refresh", wait=2) or may_tap("Get insights", wait=1); time.sleep(8); shot("coach-wrong-key"); note("I4-wrong", None, "wrong key: " + " | ".join(words())[:300])


def streak():
    d = fix.month(T, 21); write_data(d); launch(2.5); note("I3", None, "Mon, Wed and Fri done for three weeks, on Monday morning Today says: " + " | ".join(w for w in words() if "day" in w.lower() or "streak" in w.lower())[:200]); shot("streak"); menu("Profile"); note("I3-profile", None, "Profile: " + " | ".join(words())[:300]); shot("streak-profile")


def parts():
    install("2.6", clean=True)
    set_date(T + " 09:30:00")
    b = lambda: fix.base(T); m = lambda: fix.month(T)
    for id, fn, st in (("G1", g1, b), ("G2", g2, b), ("G3", g3, None), ("H1", h1, b), ("H2", h2, None), ("H3", h3, m), ("H3m", muscles, m), ("H4", h4, m), ("H5", h5, m), ("I1", i1, b), ("I2", i2, b), ("I3a", i3, None), ("I3s", streak, None), ("I4", i4, b)):
        part(id, fn, start=st)
        rotate(False)
