"""E7, E8, K4: timed moves and rests, in the app, on another tab, with the screen off and with the app closed; the alarm and its notification."""
import time
import lib, fix
from lib import *

MON = "2027-01-04"


def W():
    return data()["workout"]


def ringing():
    """Sound the phone is playing right now for FitTrack, and its vibration."""
    return sh(f"dumpsys audio | grep -iE 'app.fittrack|usage=USAGE_ALARM' | tail -3").replace("\n", " / ")[:300]


def short_rest():
    d = fix.base(MON)
    for p in d["workout"]["plans"]:
        p["warmup"] = False
        for l in p["lifts"]: l["rest"] = 15
    return d


def rest(where):
    tab("Workout")
    tap("Log without timing", scroll=True)
    time.sleep(0.8)
    end = W()["restEnd"]; log("rest ends in", (end - int(sh("date +%s%3N"))) / 1000 if end else None, notifications())
    shot(f"rest-{where}")
    if where == "app": pass
    elif where == "tab": tab("Food")
    elif where == "home": home()
    elif where == "off": sh("input keyevent KEYCODE_SLEEP")
    elif where == "closed": home(); sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(1.5); sh("input swipe 540 1100 540 100 200"); time.sleep(1.5)
    elif where == "killed": kill()
    during = notifications()
    alarms = sh(f"dumpsys alarm | grep -A4 '{PKG}' | grep -E 'type=|when=|window=' | head -4").replace("\n", " / ")[:400]
    left = (end - int(sh("date +%s%3N"))) / 1000
    if left > 0: time.sleep(left)
    time.sleep(1.2); s1 = ringing(); after = notifications(); late = None
    for _ in range(20):
        if any("over" in x for x in after): break
        time.sleep(1); after = notifications()
    now = (int(sh("date +%s%3N")) - end) / 1000
    if where == "off": sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); time.sleep(1)
    shot(f"rest-over-{where}")
    note(f"E8-{where}", any("over" in x for x in after) or where in ("app", "tab"), f"rest with the {where}: while it runs {during}; {now:.0f} s after its end {after}; sound: {s1 or 'none seen'}; alarm {alarms}")
    return after


def r_app(): rest("app")
def r_tab(): rest("tab")
def r_home(): rest("home")
def r_off(): rest("off")
def r_closed(): rest("closed")
def r_killed(): rest("killed")


def plank():
    d = short_rest()
    a = d["workout"]["plans"][0]; a["lifts"] = [l for l in a["lifts"] if l["id"] in ("core_a2", "gs")][::-1]; a["finisher"] = None
    for l in a["lifts"]: l["group"] = None
    write_data(d); launch(3); tab("Workout"); shot("plank"); dump("a timed move"); up(700)
    b = next(t for t, c, b, n in items(PKG) if t.startswith("Start ") and t.endswith(" s"))
    tap(b); time.sleep(1); shot("plank-ready"); dump("get ready")
    time.sleep(6); shot("plank-running"); dump("running")
    tap("Done at", exact=False); time.sleep(1); p = W()["progress"]["A"]
    note("E7-early", None, f"stopped early: logged {p['logs'].get('core_a2')}")
    may_tap("Skip rest", wait=2); time.sleep(0.5); up(700)
    b = next(t for t, c, b, n in items(PKG) if t.startswith("Start ") and t.endswith(" s"))
    tap(b); time.sleep(1); home(); secs = int(b.split()[1]); log("left the app during a timed move of", secs, "s;", notifications())
    time.sleep(secs + 7); log("it should be over:", notifications(), ringing()); shot("plank-over-outside"); launch(2.5); shot("plank-after"); p = W()["progress"]["A"]
    note("E7-outside", p["sets"].get("core_a2") == 2, f"left the app while it ran ({secs} s): sets {p['sets']}, logged {p['logs'].get('core_a2')}")
    may_tap("Skip rest", wait=2); top()
    # The edit dialog of a timed set.
    up(600); tap("Side plank", scroll=True); time.sleep(0.8); shot("plank-sheet"); dump("timed exercise's sheet")
    c = next((c for t, c, b, n in items(PKG) if c.startswith("Set 1") and "done" in c), None)
    if c:
        tap(c); time.sleep(0.8); shot("plank-edit"); dump("editing a timed set")
        note("E7-edit", not see("Reps"), "a timed set's edit box says: " + " | ".join(words())[:160])


def awake():
    tab("Workout"); tap("Start set", scroll=True); time.sleep(1)
    w = sh("dumpsys window | grep -iE 'keepScreenOn|mHoldScreen' | head -3").replace("\n", " / ")
    p = sh("dumpsys power | grep -iE 'SCREEN_BRIGHT|WindowManager' | head -3").replace("\n", " / ")
    note("E15-awake", "WindowManager" in p or "app.fittrack" in w, f"while a set is timed, the screen is kept on: {w[:200]} {p[:200]}")
    tap("Stop timer", scroll=True); time.sleep(1); p = sh("dumpsys power | grep -iE 'SCREEN_BRIGHT|WindowManager' | head -3")
    log("after stopping:", p)


def two():
    """A rest that is still running when the next set is logged: only one alarm may be left."""
    tab("Workout"); tap("Log without timing", scroll=True); time.sleep(1); top(); tap("List"); time.sleep(0.8); tap("Done", scroll=True); time.sleep(1)
    shot("two-rests"); log("restEnd", W()["restEnd"], notifications()); a = sh(f"dumpsys alarm | grep -c 'tag=.*{PKG}'")
    time.sleep(18); note("K4-two", len([x for x in notifications() if "over" in x]) <= 1, f"two sets logged one after the other: alarms {a}, afterwards {notifications()}")


def finisher():
    d = short_rest(); a = d["workout"]["plans"][0]; a["lifts"] = a["lifts"][:1]; a["lifts"][0]["sets"] = 1
    write_data(d); launch(3); tab("Workout"); tap("Log without timing", scroll=True); time.sleep(1); shot("before-finisher"); dump("before the finisher")
    may_tap("Start finisher", wait=2); time.sleep(0.8); shot("finisher"); dump("finisher")
    t = next((t for t, c, b, n in items(PKG) if t.endswith("timer")), None); tap(t); time.sleep(1.5); shot("finisher-running"); dump("finisher running"); log(notifications())
    may_tap("More rounds", wait=2); may_tap("More rounds", wait=2); tap("Stop"); time.sleep(0.8); dump("stopped"); log("rounds", W()["progress"]["A"].get("rounds"), notifications())
    note("E8-finisher", not any("inisher" in x for x in notifications()), f"finisher stopped: notifications left {notifications()}")


def parts():
    install("new", clean=True)
    set_date(MON + " 18:00:00")
    for id, fn in (("E8app", r_app), ("E8tab", r_tab), ("E8home", r_home), ("E8off", r_off), ("E8closed", r_closed), ("E8killed", r_killed), ("E15", awake), ("K4", two)):
        part(id, fn, start=short_rest)
    part("E7", plank)
    part("E8fin", finisher)
