"""The Food widget turning into Next exercise. args: version placed, version updated to (or -)."""
import re, time
import lib
from lib import *

NAMES = {"Next exercise": "WorkoutWidgetReceiver", "Food and water": "FoodWidgetReceiver", "Water": "WaterWidgetReceiver"}


def launcher():
    return sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1").split("/")[0]


def placed():
    """Which FitTrack widgets the home screen holds: id and provider."""
    out = sh("dumpsys appwidget")
    part = out.split("Hosts:")[0]
    got = []
    for m in re.finditer(r"id=(\d+)(.*?)(?=\n\s*\[\d+\] id=|\Z)", part, re.S):
        p = re.search(r"app\.fittrack/[\w.]*\.(\w+Receiver)", m.group(2))
        if p:
            got.append((int(m.group(1)), p.group(1)))
    return got


def bare_spot():
    """A point of the home screen with nothing on it, to hold."""
    taken = [b for t, c, b, n in items() if (b[3] - b[1]) < 1500 and (t or c)]
    for y in (1250, 1000, 760, 1450, 560):
        for x in (150, 540, 930):
            if not any(b[0] - 30 <= x <= b[2] + 30 and b[1] - 30 <= y <= b[3] + 30 for b in taken):
                return x, y
    return 540, 1250


def drop(x, y, nth):
    """Older home screens have no Add button: hold the preview, carry it to a page with room and let go."""
    ev = lambda what, a, b: sh(f"input motionevent {what} {a} {b}")
    ev("DOWN", x, y); time.sleep(1.5)
    for k in range(1, 5): ev("MOVE", x + (540 - x) * k // 4, y + (900 - y) * k // 4); time.sleep(0.15)
    if nth:
        # The next page comes when the widget is held at the edge.
        for k in (800, 950, 1070, 1076): ev("MOVE", k, 900); time.sleep(0.15)
        time.sleep(1.6)
        for k in (900, 700, 540): ev("MOVE", k, 900); time.sleep(0.15)
    to = 700 if nth < 2 else 1350
    for k in range(1, 4): ev("MOVE", 540, 900 + (to - 900) * k // 3); time.sleep(0.25)
    time.sleep(1); ev("UP", 540, to)


def place(label, first=False):
    """Puts one of the widgets on the home screen the way a person does: hold the home screen, Widgets, FitTrack, the widget, Add."""
    before = len(placed())
    for attempt in range(4):
        home()
        time.sleep(1)
        x, y = bare_spot()
        sh(f"input swipe {x} {y} {x} {y} 1500")
        time.sleep(1.5)
        if see("Widgets", exact=True, wait=2): break
        log("holding the home screen brought no menu, again")
    if first: shot("long-press-home"); dump("long press on home")
    tap("Widgets")
    time.sleep(2.5)
    if first: shot("widget-picker"); dump("widget picker")
    fill(0, "FitTrack")
    time.sleep(1.5)
    keyboard_away()
    time.sleep(1)
    # The app's row, which has the names of its widgets under it, opens the list of them.
    rows = [b for t, c, b, n in items() if "Next exercise" in t and "," in t]
    if rows:
        b = rows[0]
        click((b[0] + b[2]) // 2, b[1] - 10)
        time.sleep(2.5)
    if first: shot("picker-widgets"); dump("picker, the widgets")
    spot = None
    for _ in range(6):
        its = items()
        whole = [b for t, c, b, n in its if c == label or c.startswith(label + " widget") or c.startswith(label + ",")]
        name = [b for t, c, b, n in its if t == label]
        big = [b for b in whole if b[3] - b[1] > 260]
        if big and big[0][1] < 1900:
            b = big[0]; spot = (b[0] + b[2]) // 2, min(2000, b[1] + int((b[3] - b[1]) * 0.35)); break
        if name and name[0][1] > 500:
            b = name[0]; spot = (b[0] + b[2]) // 2, b[1] - 130; break
        up(500)
    if not spot:
        raise RuntimeError(f"{label} isn't in the picker: " + " | ".join(words(None)))
    x, y = spot
    log(f"picker: {label} at", spot, "cells", whole, name)
    click(x, y)
    time.sleep(1.8)
    if first: shot("picker-tapped"); dump("after tapping the widget")
    for w in ("Add", "Add to home screen", "Add to Home screen"):
        if may_tap(w, wait=1): break
    else:
        drop(x, y, before)
    time.sleep(3)
    now = placed()
    ok = len(now) > before and now[-1][1] == NAMES[label]
    log("placed", label, ok, now)
    if len(now) > before and not ok: raise RuntimeError(f"wanted {label}, the picker placed {now[-1]}")
    return ok


def look(name):
    home()
    time.sleep(1)
    shot(name)
    ws = words(None)
    log(f"-- {name}: " + " | ".join(ws))
    if len(placed()) > 1:
        # The next page of the home screen, where the launcher puts a widget there was no room for.
        sh("input swipe 900 1250 150 1250 250"); time.sleep(1.2)
        w2 = words(None)
        if w2 != ws: shot(name + "-page-2"); log(f"-- {name}, page 2: " + " | ".join(w2)); ws = ws + w2
        home()
    return ws


def says():
    ws = " | ".join(w for w in words(None) if "notification" not in w and "signal" not in w)
    kind = "Next exercise" if any(x in ws for x in ("Rest day", "Today · ", "Up next", "Rest until", "No workouts yet", "done ✓", "All sets done")) else "Food and water" if "kcal left" in ws or "kcal over" in ws else "Water" if "/8" in ws else "?"
    return kind, ws[:260]


def timeline(version="2.6", label="Food and water"):
    """One widget, left alone long enough that nothing of it is still running, then one change at a time."""
    import fix
    install(version, clean=True); set_date("2027-01-04 10:00:00"); write_data(fix.base("2027-01-04")); launch(3)
    for _ in range(3):
        try:
            if place(label): break
        except RuntimeError as e: log(str(e)[:200])
    log("placed", placed()); home(); time.sleep(80)
    k, w = says(); shot("0-placed"); note("P2-0", None, f"{version}, {label} placed, 80 s later it is: {k}")
    def change(tag, what, fn, wait=80):
        fn(); time.sleep(7); home(); time.sleep(1); k, w = says(); shot(tag); note("P2-" + tag, k == label, f"{version}: after {what} the {label} widget is: {k} | {w}")
        time.sleep(wait); k2, w2 = says()
        if k2 != k: shot(tag + "-later"); note("P2-" + tag + "-later", k2 == label, f"{wait} s later it is: {k2}")
    def in_app(tab_, what):
        def go():
            launch(2); tab(tab_); top()
            if what == "water": tap("Add a glass of water" if tab_ == "Today" else "More water", scroll=True)
            elif what == "food": fab(); fill(0, "Lunch 650 kcal"); keyboard_away(); tap("Log it", scroll=True)
            elif what == "set": tap("Done", scroll=True)
            time.sleep(1); home()
        return go
    change("1-water", "a glass of water in the app", in_app("Today", "water"))
    def half_hour():
        for wid, prov in placed(): sh(f"am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n app.fittrack/.widget.{prov} --eia appWidgetIds {wid}")
    change("2-half-hour", "Android's half-hour update", half_hour)
    change("3-food", "a food logged in the app", in_app("Food", "food"))
    half_hour(); time.sleep(85)
    def own():
        home()
        for w in ("Add a glass of water", "Add a glass"):
            if find(w): tap(w); return
        log("no + on the widget")
    change("4-own-plus", "its own + for water", own)
    half_hour(); time.sleep(85)
    def opened(): launch(3); home()
    change("5-only-opened", "only opening the app and leaving it", opened)
    def rebooted():
        adb("reboot"); adb("wait-for-device", timeout=300)
        for _ in range(100):
            if sh("getprop sys.boot_completed").strip() == "1": break
            time.sleep(2)
        time.sleep(25); adb("root"); time.sleep(3); adb("wait-for-device"); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); settle(60); connect(); calm()
    change("6-restart", "a restart of the phone", rebooted)
    k, w = says(); b = [b for t, c, b, n in items() if n.get("package") == PKG or t in ("Rest day",)]
    if b: click((b[0][0] + b[0][2]) // 2, (b[0][1] + b[0][3]) // 2); time.sleep(3); shot("7-tapped"); note("P2-7-tap", None, f"a tap on it (now {k}) opens {' | '.join(words())[:160]}")


def main(version="2.6", then="-", kind="food"):
    if version == "timeline": return timeline(then if then != "-" else "2.6", {"food": "Food and water", "next": "Next exercise", "water": "Water"}[kind])
    install(version, clean=True)
    launch(5)
    setup()
    for i, w in enumerate(NAMES):
        try:
            place(w, first=(i == 0))
        except RuntimeError as e:
            log("couldn't place", w, e)
            shot("couldnt-place-" + w.replace(" ", "-"))
            home()
    log("widgets:", placed())
    time.sleep(4)
    look("1-placed")
    launch(3)
    tab("Today")
    tap("Add a glass of water", scroll=True)
    time.sleep(1)
    shot("2-water-added-in-the-app")
    home()
    time.sleep(8)
    ws = look("3-after-adding-water")
    n = sum("next" in w.lower() or "set 1" in w.lower() for w in ws)
    note("M-merge", None, f"after one glass of water in {version} the home screen says: " + " | ".join(ws))
    # Log a food by its calories.
    launch(2)
    tab("Food")
    fab()
    fill(0, "Lunch 650 kcal")
    keyboard_away()
    tap("Log it", scroll=True)
    home()
    time.sleep(8)
    look("4-after-logging-food")
    if then != "-":
        install(then)
        time.sleep(6)
        look("5-updated")
        launch(3)
        tab("Today")
        tap("Add a glass of water", scroll=True)
        home()
        time.sleep(8)
        look("6-updated-after-water")
    # The half-hour update, sent by hand to each widget.
    for wid, prov in placed():
        sh(f"am broadcast -a android.appwidget.action.APPWIDGET_UPDATE -n app.fittrack/.widget.{prov} --eia appWidgetIds {wid}")
        time.sleep(3)
    look("7-after-the-half-hour-update")
    stop()
    time.sleep(1)
    launch(3)
    tab("Today")
    tap("Add a glass of water", scroll=True)
    home()
    time.sleep(8)
    look("8-after-a-restart-and-water")
