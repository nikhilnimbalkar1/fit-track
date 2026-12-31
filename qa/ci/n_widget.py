"""Each widget keeps to its own kind: after updating, after every change, a restart and midnight. args: the version placed first."""
import time
import lib, fix
from lib import *
from t_widget import NAMES, placed, place

MON = "2027-01-04"
WORK = ("Done", "Skip", "Start", "Open timer", "Finish workout", "Rest day", "Done today", "No workouts yet", "Up next", "All sets done")


def kind(ts):
    s = " | ".join(ts)
    if "Food" in ts or "kcal left" in s or "kcal over" in s or "Log food" in ts: return "Food and water"
    if any(w in ts for w in WORK) or "Rest until" in s or "Today · " in s: return "Next exercise"
    if "Water" in ts or "/8" in s: return "Water"
    return "?"


def on_page():
    out = {}
    for n in tree().iter("node"):
        label = n.get("content-desc")
        if label in NAMES and len(list(n.iter("node"))) > 1:
            out[label] = [(x.get("text") or x.get("content-desc")).strip() for x in n.iter("node") if x is not n and (x.get("text") or x.get("content-desc"))]
    return out


def hosts(name=None):
    """What each widget shows, on every page of the home screen: {its name: its words}."""
    home(); home(); time.sleep(1)
    out = {}
    for page in range(3):
        got = on_page()
        if name and (got or page == 0): shot(f"{name}-{page + 1}")
        out.update(got)
        if len(out) >= len(placed()): break
        sh("input swipe 900 1250 150 1250 250"); time.sleep(1.5)
    home()
    return out


def check(id, what, name=None, wait=8, old=False):
    time.sleep(wait)
    got = hosts(name or id)
    for label, ts in got.items(): log(f"   {label}: {' | '.join(ts)}")
    wrong = {label: kind(ts) for label, ts in got.items() if kind(ts) != label}
    # What 2.6 itself does is only written down.
    good = None if old else not wrong and len(got) == len(placed()) == len(NAMES)
    note(id, good, f"{what}: {len(got)} of {len(placed())} widgets seen, {'each its own kind' if not wrong else f'WRONG {wrong}'}")
    return got


def press(label):
    for page in range(3):
        f = find(label)
        if f:
            b = f[0]; click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); return True
        sh("input swipe 900 1250 150 1250 250"); time.sleep(1.5)
    log("no button", label); return False


def add_water():
    launch(2.5); tab("Today"); top(); tap("Add a glass of water", scroll=True); home()


def log_food():
    launch(2); tab("Food")
    if find("Log food"): tap("Log food")
    else: fab()
    time.sleep(1.2); fill(0, "Lunch 650 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(1); home()


def main(first="2.6"):
    install(first, clean=True); set_date(MON + " 10:00:00")
    d = fix.month(MON, 14)
    write_data(d); launch(4)
    for i, w in enumerate(NAMES):
        for go in range(2):
            try:
                if place(w, first=(i == 0 and go == 0)): break
            except RuntimeError as e:
                log("couldn't place", w, str(e)[:300]); shot("couldnt-place-" + w.replace(" ", "-")); home()
    log("placed:", placed())
    check("W1-placed", f"just placed in {first}", old=first != "new")
    if first != "new":
        add_water(); check("W2-old-water", f"a glass of water in {first} (the fault this version fixes)", old=True)
        install("new"); check("W2-update", "right after the update, FitTrack not opened", wait=15)
    add_water(); g = check("W2-water", "a glass of water in the app")
    log_food(); g = check("W2-food", "a food logged in the app")
    home(); w0 = data()["days"][MON]["water"]; press("Add a glass of water"); g = check("W2-plus", "the widget's own +"); w1 = data()["days"][MON]["water"]
    if any("Water" in p or "Food" in p for _, p in placed()): note("W2-plus-count", w1 == w0 + 1, f"water {w0} to {w1}")
    home(); press("Done"); g = check("W2-done", "Done on the workout widget"); log("warm-up", (data()["workout"]["progress"].get("A") or {}).get("warm"))
    # The half-hour update, sent by hand to each widget.
    for wid, prov in placed(): sh(f"am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n {PKG}/.widget.{prov} --eia appWidgetIds {wid}"); time.sleep(2)
    check("W2-half-hour", "Android's half-hour update")
    home(); kill(); press("Add a glass of water"); check("W2-killed", "the + with FitTrack's process ended", wait=12)
    set_date(MON + " 23:59:00"); time.sleep(3); hosts("before-midnight"); time.sleep(75); log(sh("date"))
    g = check("W3-midnight", "a minute after midnight, untouched", wait=5)
    ok = "0" in g.get("Water", []) and "Rest day" in g.get("Next exercise", [])
    note("W3-new-day", ok, f"after midnight: Water {g.get('Water')}, workout {g.get('Next exercise')}, Food {g.get('Food and water')}")
    adb("reboot"); adb("wait-for-device", timeout=300)
    for _ in range(100):
        if sh("getprop sys.boot_completed").strip() == "1": break
        time.sleep(2)
    time.sleep(25); adb("root"); time.sleep(3); adb("wait-for-device"); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); settle(60); connect(); calm()
    for i in range(25):
        # The home screen itself takes a while to draw everything, up to some minutes on a busy emulator.
        if len(hosts()) == len(placed()): log("the home screen is there after", i, "looks"); break
        time.sleep(8)
    check("W4-restart", "after restarting the phone", wait=5)
    add_water(); check("W4-restart-water", "a glass of water after the restart")
