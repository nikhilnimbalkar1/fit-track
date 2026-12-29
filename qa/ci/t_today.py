"""Food and Workout not opening on today."""
import time
import lib
from lib import *


def food_day():
    """The day that is chosen in Food's strip of days, by its description."""
    for n in tree().iter("node"):
        if n.get("selected") == "true" and n.get("package") == PKG and bounds(n)[1] < 1200:
            ds = [x.get("content-desc") for x in n.iter("node") if x.get("content-desc")]
            ts = [x.get("text") for x in n.iter("node") if x.get("text")]
            if ds or ts:
                return " / ".join(ds + ts)
    return "?"


def where(tag):
    shot(tag)
    t = which_tab()
    fd = food_day() if t == "Food" else ""
    log(f"-- {tag}: tab {t} {fd} :: " + " | ".join(words()[:24]))
    return t, fd


def main():
    install("2.6", clean=True)
    set_date("2027-01-05 20:00:00")  # a Tuesday
    launch(5)
    setup()
    base = data()
    log("schedule", base["workout"].get("schedule"), base["workout"].get("scheduleOn"))

    # 1. The app stays in memory overnight.
    launch(2); tab("Food"); where("tue-2000-food")
    home()
    set_date("2027-01-06 08:00:00")
    launch(3)
    t, f = where("wed-0800-icon")
    note("P3-memory", None, f"app left on Food on Tuesday, opened from its icon on Wednesday 08:00: tab {t}, day {f}")
    # What a food logged without looking at the day does.
    if t == "Food":
        tap("Log food"); time.sleep(1.2)
        shot("wed-sheet")
        dump("the sheet on Wednesday")
        fill(0, "Poha 300"); keyboard_away(); tap("Log it", scroll=True)
        time.sleep(1.5)
        dd = data()["days"]
        note("P3-wrong-day", None, "a food logged then went to: " + ", ".join(f"{k}: {[x['name'] for x in v.get('food', [])]}" for k, v in dd.items()))
    tab("Workout"); where("wed-0800-workout")
    tab("Today"); where("wed-0800-today")
    tab("Food"); where("wed-0800-food-after-switching-tabs")

    # 2. Android ends the process overnight; the task stays in Recents.
    home()
    kill()
    set_date("2027-01-07 08:00:00")
    launch(3)
    t, f = where("thu-0800-after-kill-icon")
    note("P3-killed", None, f"process ended overnight, opened from its icon on Thursday: tab {t}, day {f}")
    tab("Workout"); where("thu-workout")
    home(); kill()
    set_date("2027-01-08 08:00:00")
    sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(2)
    shot("fri-recents")
    click(540, 1100); time.sleep(3)
    t, f = where("fri-0800-from-recents")
    note("P3-recents", None, f"opened from Recents on Friday: tab {t}, day {f}")

    # 3. Swiped away in Recents: starts afresh.
    tab("Food")
    home()
    sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(2)
    sh("input swipe 540 1100 540 100 200"); time.sleep(2)
    set_date("2027-01-09 08:00:00")
    launch(3)
    t, f = where("sat-0800-swiped-away")
    note("P3-swiped", None, f"swiped away on Friday, opened on Saturday: tab {t}, day {f}")

    # 4. Open over midnight, on each tab.
    for name in ("Food", "Workout", "Today"):
        set_date("2027-01-10 23:59:30"); time.sleep(1)
        stop(); launch(3); tab(name)
        where(f"sun-2359-{name}")
        time.sleep(45)
        log("date", sh("date"))
        where(f"mon-0000-{name}")
        # Coming back from the home screen counts as looking again.
        home(); time.sleep(1); launch(2)
        where(f"mon-0001-{name}-after-home")
        dump(f"{name} after midnight")
    crashes("in the date tests")
