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


def place(label, first=False):
    before = len(placed())
    home()
    sh("input swipe 540 1000 540 1000 1300")
    time.sleep(1.5)
    if first: shot("long-press-home"); dump("long press on home")
    if not may_tap("Widgets", exact=True, wait=4):
        raise RuntimeError("no Widgets entry: " + " | ".join(words(None)))
    time.sleep(2.5)
    if first: shot("widget-picker"); dump("widget picker")
    # Find FitTrack in the picker, by its search field when there is one.
    if not see("FitTrack", exact=True):
        fs = fields()
        if fs:
            fill(0, "FitTrack")
            time.sleep(2)
        else:
            may_tap("Search", exact=False)
            time.sleep(1)
            typed("FitTrack")
            time.sleep(2)
    for _ in range(12):
        if see("FitTrack", exact=True): break
        up(900)
    if first: shot("picker-fittrack"); dump("picker, FitTrack")
    if not see(label, exact=False):
        may_tap("FitTrack")
        time.sleep(2)
    for _ in range(5):
        if see(label, exact=False): break
        up(600)
    if first: shot("picker-widgets"); dump("picker, the widgets")
    # The widget's own cell: its name with its size under it.
    cells = [(b, n) for t, c, b, n in items() if (t == label or c.startswith(label))]
    if not cells:
        raise RuntimeError(f"{label} isn't in the picker: " + " | ".join(words(None)))
    b = cells[0][0]
    x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
    click(x, max(300, y - 90))
    time.sleep(1.5)
    if first: shot("picker-tapped"); dump("after tapping the widget")
    added = False
    for w in ("Add", "Add to home screen", "Add to Home screen"):
        if see(w, exact=True):
            tap(w); added = True; break
    if not added:
        # Older launchers: hold the preview and drop it on the home screen.
        sh(f"input draganddrop {x} {max(300, y - 90)} 540 700 2500")
    time.sleep(3)
    ok = len(placed()) > before
    log("placed", label, ok, placed())
    return ok


def look(name):
    home()
    time.sleep(1)
    shot(name)
    out = {}
    pkg = launcher()
    ws = words(None)
    log(f"-- {name}: " + " | ".join(ws))
    return ws


def main(version="2.6", then="-"):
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
    tap("Log food")
    time.sleep(1.5)
    fill(0, "Lunch 650")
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
