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
    cell = None
    for _ in range(5):
        cells = [b for t, c, b, n in items() if t == label or c == label or c.startswith(label + " ")]
        if cells:
            cell = cells[0]; break
        up(600)
    if not cell:
        raise RuntimeError(f"{label} isn't in the picker: " + " | ".join(words(None)))
    x, y = (cell[0] + cell[2]) // 2, max(320, cell[1] - 110)
    click(x, y)
    time.sleep(1.8)
    if first: shot("picker-tapped"); dump("after tapping the widget")
    for w in ("Add", "Add to home screen", "Add to Home screen"):
        if may_tap(w, wait=1): break
    else:
        # Older home screens: hold the preview and drop it on the page.
        sh(f"input draganddrop {x} {y} 540 700 2500")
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
