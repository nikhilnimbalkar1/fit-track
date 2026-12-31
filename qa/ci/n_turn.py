"""Fixed in 2.7: every page is read to its end, then the phone is turned on its side and back, twice. It has to stay the same page, and nothing may close."""
import time
import fix
from lib import *

MON = "2027-01-04"


def fresh():
    launch(1.5, fresh=not running()); tab("Today"); top()


def side(y0, y1):
    """A swipe with the phone on its side, where the screen is half as high."""
    sh(f"input swipe 1100 {y0} 1100 {y1} 300"); time.sleep(0.5)


def turn(name, word, scroll=3):
    """The page that's showing now. [word] is something it says at the top."""
    was = see(word)
    for _ in range(scroll): up(1300)
    rotate(); shot(name + "-side", width=900); a = len(words())
    for _ in range(3): side(850, 350)
    time.sleep(0.4); shot(name + "-side-end", width=900)
    rotate(False); shot(name + "-back"); b = len(words())
    rotate()
    for _ in range(4): side(350, 850)
    rotate(False); top()
    note("TURN-" + name, was and running() and see(word) and a > 1 and b > 1, f"{name}: '{word}' before {was}, after turning twice {see(word)}; {a} words on its side, {b} upright again")


def page(item, word, name=None):
    def go():
        fresh(); menu(item); turn(name or item.lower().replace(" ", "-"), word)
    return go


def setting(item, word):
    def go():
        fresh(); settings(item); turn("settings-" + item.lower().replace(" ", "-"), word)
    return go


def tabs():
    for t, w in (("Today", "kcal left"), ("Food", "kcal left"), ("Workout", "Workout"), ("Progress", "kg to go")):
        launch(1.5, fresh=not running()); tab(t); top(); turn(t.lower(), w, scroll=2)
    for s, w in (("Strength", "Strength"), ("Food", "Strength")):
        tab("Progress"); top(); f = find(s); click((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2); time.sleep(0.8); turn("progress-" + s.lower(), w, scroll=2)
    tab("Workout"); top(); may_tap("List", wait=1); turn("workout-list", "Workout", scroll=2); may_tap("Ring", wait=1)


def activity():
    fresh(); tap("Activity", scroll=True); time.sleep(0.8); turn("activity", "Log activity")
    may_tap("Gym", wait=1); time.sleep(0.6); up(); tap("Add exercise", exact=False, scroll=True); time.sleep(0.6); up(500); fill(max(0, len(texts()) - 4), "Bench press"); keyboard_away()
    turn("gym", "Log activity"); up(); up(); note("TURN-gym-typed", "Bench press" in texts(), f"the fields after turning hold {texts()}")


def editor():
    fresh(); menu("Plan"); tap("Workout A", scroll=True); time.sleep(1); turn("workout-page", "Exercises")


def finished():
    fresh(); tab("Workout"); tap("All", scroll=True); time.sleep(1); turn("finished", "Workout")
    b = next((b for t, c, b, n in items(PKG) if t in ("Workout A", "Workout B") and b[1] > 300), None)
    if b: click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2); turn("one-finished", "Delete workout" if see("Delete workout") else "Workout")


def sheets():
    """Boxes that are open while the phone turns."""
    fresh(); tab("Food"); tap("Log food"); time.sleep(1); fill(0, "2 eggs"); keyboard_away(); rotate(); shot("log-food-side", width=900); rotate(False); time.sleep(0.5); shot("log-food-back")
    note("TURN-log-food", "2 eggs" in texts(), f"typed food after turning: {texts()}"); back(); may_tap("Discard", wait=2); time.sleep(0.6)
    tab("Food"); tap("Choose a day", exact=False); time.sleep(0.8); rotate(); shot("calendar-side", width=900); a = see("Open") or see("Cancel"); rotate(False); time.sleep(0.5); shot("calendar-back"); note("TURN-calendar", a and see("Open"), "the calendar stays open"); back()
    fresh(); menu("Exercise library"); fill(0, "goblet"); time.sleep(1); keyboard_away(); b = next(b for t, c, b, n in items(PKG) if "goblet squat" in t.lower() and b[1] > 600); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.2)
    rotate(); shot("exercise-side", width=900); rotate(False); time.sleep(0.5); shot("exercise-back"); note("TURN-exercise", see("goblet squat", exact=False), "the exercise stays open"); back()


def set_running():
    """A set that's being timed goes on while the phone turns."""
    fresh(); tab("Workout"); top(); may_tap("Skip warm-up", wait=1)
    for _ in range(6):
        if see("Start set") or not may_tap("Done", wait=1): break
        time.sleep(0.4)
    b = next((b for t, c, b, n in items(PKG) if t.startswith("Start ") and b[1] > 1400), None)
    if b: click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.5)
    may_tap("Start set", wait=1); time.sleep(1); a = data()["workout"].get("setStart")
    rotate(); shot("set-side", width=900); rotate(False); shot("set-back"); b2 = data()["workout"].get("setStart")
    note("TURN-set", a == b2 and (see("Log set") or see("Done at", exact=False)), f"the running set: started {a}, after turning {b2}; Log set shows {see('Log set')}")


def parts():
    install("new", clean=True); set_date(MON + " 10:00:00"); write_data(fix.month(MON, 35, with_today=False)); launch(3, fresh=True)
    checks = [("T-tabs", tabs), ("T-activity", activity), ("T-workout-page", editor), ("T-finished", finished), ("T-sheets", sheets), ("T-set", set_running)]
    for item, word in (("Profile", "Edit profile"), ("Plan", "Your workouts"), ("Coach", "Coach"), ("Weekly report", "Week"), ("Exercise library", "Search"), ("Settings", "Settings"), ("Backup and restore", "Backup"), ("About", "About")):
        checks.append(("T-" + item.lower().replace(" ", "-"), page(item, word)))
    for item, word in (("Appearance", "Appearance"), ("Notifications", "Notifications"), ("Hard to ignore", "Hard to ignore"), ("Workouts", "Workouts"), ("Food and water", "Water"), ("AI assistant", "Gemini")):
        checks.append(("T-settings-" + item.lower().replace(" ", "-"), setting(item, word)))
    for id, fn in checks: part(id, fn)
    rotate(False); crashes("at the end")
