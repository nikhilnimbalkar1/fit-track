"""B: the guided setup, first time and again with data in the app."""
import re, time
import fix
from lib import *


def fresh():
    sh(f"pm clear {PKG}")
    time.sleep(1)
    launch(4)


def person(name="Asha Test", age="30", height="165", sex="Female"):
    fill(0, name); fill(1, age); fill(2, height); keyboard_away()
    if sex: tap(sex)


def goals(now="70", goal="62"):
    fill(0, now); fill(1, goal); keyboard_away()


def b1():
    fresh(); shot("welcome"); tap("Let's go")
    person(); tap("Next"); goals(); tap("0.25 kg a week"); tap("Moderate"); shot("setup-goal-filled")
    back()
    note("B1-back", texts() == ["Asha Test", "30", "165"], f"Back to step 1 keeps what was typed: {texts()}")
    tap("Next")
    note("B1-forward", texts() == ["70", "62"], f"step 2 again: {texts()}")
    rotate(); shot("setup-goal-landscape"); dump("step 2 on its side")
    note("B1-rotate", [x for x in texts()][:2] == ["70", "62"], f"after turning the phone: {texts()}")
    rotate(False)
    kill(); launch(3); shot("setup-after-kill"); dump("after the system ended the app half way")
    note("B8-kill", "Your goal" in words(), f"system ended the app at step 2; it comes back with: {words()[:4]} {texts()}")
    stop(); launch(3); dump("after swiping it away half way")
    note("B8-swipe", None, f"swiped away at step 2; it starts at: {words()[:4]}")


def b2():
    fresh(); tap("Let's go")
    tap("Male")
    bad = [("no name", "", "30", "175", False), ("spaces as a name", "    ", "30", "175", False), ("height 99", "Test", "30", "99", False), ("height 251", "Test", "30", "251", False),
           ("no height", "Test", "30", "", False), ("height 100", "Test", "30", "100", True), ("height 175,5 with a comma", "Test", "30", "175,5", True), ("no age", "Test", "", "175", True),
           ("name of 60 letters", "A" * 60, "30", "175", True), ("emoji name", "🙂 Zoë", "30", "175", True)]
    for what, n, a, h, want in bad:
        person(n, a, h, sex=None); typed = texts(); said = goes_on("Your goal")
        note("B2", (said is None) == want, f"{what}: Next {'goes on' if said is None else f'stays and says {said}'}; fields were {typed}")
        if said is None: back(); time.sleep(0.8)
    person("Test", "30", "175", sex=None); tap("Next"); time.sleep(0.8)
    for now, goal, want in [("24", "60", False), ("351", "60", False), ("", "60", False), ("80", "", False), ("80", "24", False), ("1.2.3", "60", False), ("82,5", "75", True), ("80", "80", True), ("350", "25", True)]:
        goals(now, goal); typed = texts(); said = goes_on("Your training")
        note("B2", (said is None) == want, f"weight '{now}', goal '{goal}': Next {'goes on' if said is None else f'stays and says {said}'}; fields were {typed}")
        if said is None: back(); time.sleep(0.8)


def goes_on(title):
    """Presses Next: None if the next page came, otherwise what this one says about it."""
    before = set(words()); tap("Next"); time.sleep(1)
    now = words()
    return None if title in now else [w for w in now if w not in before or re.search(r"\d to \d", w)]


def to_end(before4=None):
    tap("Next"); 
    if before4: before4()
    tap("Next"); tap("Next"); tap("Skip"); tap("Start using FitTrack"); time.sleep(2)


def b3():
    for age in ("5", "12", "100"):
        fresh(); tap("Let's go"); person("Test", age, "175", "Male")
        said = goes_on("Your goal"); shot(f"age-{age}")
        note("B3", bool(said), f"age typed '{age}': " + ("taken without a word" if said is None else f"stays and says {said}"))
        if said is None: continue
        fill(1, "30"); keyboard_away(); tap("Next"); time.sleep(0.8); goals("82", "75"); tap("Next"); to_end()
        note("B3-put-right", data()["profile"].get("age") == 30, f"put right to 30: saved age {data()['profile'].get('age')}")


def b4():
    fresh(); tap("Let's go"); person("Test", "30", "175", "Male"); tap("Next"); goals("60", "70")
    shot("goal-above-weight"); dump("goal above weight")
    kcal = next((x for x in words() if x.endswith("kcal")), "?")
    tap("Next"); to_end()
    tab("Progress"); shot("progress-goal-above"); dump("Progress with a goal above the weight")
    note("B4", "Goal reached" not in words(), f"weight 60, goal 70: target {kcal}; Progress says: " + " | ".join(words()[5:16]))


def b5():
    sh(f"pm revoke {PKG} android.permission.POST_NOTIFICATIONS")
    fresh(); tap("Let's go"); person("Test", "30", "175", "Male"); tap("Next"); goals("82", "75"); tap("Next")
    tap("Next"); tap("Meal reminders"); tap("Workout reminder"); shot("habits-on"); tap("Next"); tap("Next"); tap("Skip")
    tap("Start using FitTrack"); time.sleep(4)
    shot("after-start-with-reminders")
    all_ = words(None)
    asked = any("send you notifications" in x for x in all_)
    note("B5", asked, "reminders switched on in the setup, notifications not allowed yet: the question " + ("came" if asked else "never came") + f"; settings remindMeals={data()['settings']['remindMeals']}, allowed: {sh(f'dumpsys package {PKG} | grep POST_NOTIFICATIONS: | head -1').strip()}")
    if asked: may_tap("Don’t allow", exact=False)
    settings("Notifications"); shot("notifications-page-after"); dump("Notifications page after it")


def pick(kit, plan):
    fresh(); tap("Let's go"); person("Test", "30", "175", "Male"); tap("Next"); goals("82", "75"); tap("Next")
    if kit: tap(kit)
    if plan: tap(plan, scroll=True)


def b6():
    for kit, plan in ((None, "Beginner"), (None, "Upper / Lower"), ("Bodyweight", None), ("Core", None)):
        pick(kit, plan)
        time.sleep(0.5); shot(f"training-{kit or plan}".replace(" / ", "-"))
        log("choices:", " | ".join(words()))
        to_end()
        w = data()["workout"]
        note("B6", bool(w.get("plans")) or bool(w.get("schedule")), f"{kit or ''} {plan or ''}: days {w['schedule']}, on {w['scheduleOn']}, workouts {[(p['id'], p['name'], len(p['lifts'])) for p in w['plans'] or []]}")
    pick(None, "I'll build my own"); shot("training-own"); to_end()
    tab("Today"); shot("today-no-workouts"); tab("Workout"); shot("workout-no-workouts"); dump("Workout with no workouts")
    note("B6-own", True, "I'll build my own: " + " | ".join(words()[:8]))
    # With few plans to choose from, the days are near the top.
    pick("Core", None); up(900); time.sleep(0.5); shot("training-days"); dump("training days")
    for dd in ("Mon", "Wed", "Fri"): may_tap(dd, wait=1)
    time.sleep(0.4); shot("training-no-day")
    said = goes_on("Daily habits"); shot("training-no-day-next")
    note("B6-no-day", bool(said and any("at least one day" in w for w in said)), f"no day chosen, Next pressed: {'went on' if said is None else said}")
    may_tap("Every day instead", scroll=True); time.sleep(0.5); said = goes_on("Daily habits")
    note("B6-every", said is None, f"Every day instead: Next {'goes on' if said is None else f'stays and says {said}'}")


T = "2027-01-04"


def b7():
    write_data(fix.month(T)); launch(3)
    settings(); tap("Guided setup", scroll=True); time.sleep(1.5)
    shot("setup-again"); dump("Guided setup with data")
    back(); time.sleep(1); on_top = sh("dumpsys activity activities | grep -m1 topResumedActivity")
    note("B7-back", None, f"Back on the first page: in front is now {on_top.strip()[-70:]}")
    launch(2); dump("opened again")
    note("B7-no-way-out", "Start fresh" not in words(), "opened again after going back: " + " | ".join(words()[:6]) + f"; setupDone={data()['setupDone']}")
    if not see("Start fresh"): settings(); tap("Guided setup", scroll=True); time.sleep(1.5)
    tap("Start fresh"); time.sleep(0.6); shot("start-fresh-question"); tap("Cancel")
    tap("Keep my data"); time.sleep(0.8); shot("keep-1"); dump("Keep my data, step 1")
    tap("Next"); dump("step 2"); shot("keep-2")
    fill(0, "79.5"); keyboard_away(); tap("Next"); shot("keep-3"); dump("step 3")
    before = data()
    tap("Next"); tap("Next"); tap("Next"); tap("Skip"); tap("Save"); time.sleep(2)
    d = data()
    note("B7-keep", len(d["days"]) == len(before["days"]) and len(d["workout"]["sessions"]) == len(before["workout"]["sessions"]), f"Keep my data: {len(d['days'])} days, {len(d['workout']['sessions'])} workouts, {len(d['weights'])} weigh-ins; the weight typed today is {[w for w in d['weights'] if w['day'] == T]}")
    # Weighed already today, then the setup again with another weight.
    settings(); tap("Guided setup", scroll=True); time.sleep(1); tap("Keep my data"); tap("Next"); fill(0, "77"); keyboard_away(); tap("Next"); tap("Next"); tap("Next"); tap("Next"); tap("Skip"); tap("Save"); time.sleep(2)
    d = data()
    note("B7-weight-today", any(w["kg"] == 77.0 for w in d["weights"]), f"already weighed today, 77 typed in the setup: saved {[w for w in d['weights'] if w['day'] == T]}")
    # Every day instead, with Keep my workouts.
    settings(); tap("Guided setup", scroll=True); time.sleep(1); tap("Start fresh"); tap("Delete everything"); time.sleep(1.5); shot("wiped"); dump("after Start fresh")
    d = data()
    note("B7-fresh", not d["days"] and not d["weights"], f"Start fresh: {len(d['days'])} days left, {len(d['weights'])} weigh-ins, setupDone {d['setupDone']}; fields {texts()}")


def parts():
    install("new", clean=True)
    set_date(T + " 10:00:00")
    for id, fn in (("B1", b1), ("B2", b2), ("B3", b3), ("B4", b4), ("B5", b5), ("B6", b6), ("B7", b7)):
        part(id, fn)
    rotate(False)
