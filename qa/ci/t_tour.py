"""Every screen once: what it says and how it looks."""
import json, time
import lib
from lib import *


def whole(name, pages=6):
    """Shoots a page from its top to its end."""
    last = None
    for i in range(pages):
        ws = words()
        if ws == last:
            break
        lib.shot(f"{name}-{i + 1}")
        log(f"-- {name} {i + 1}: " + " | ".join(ws))
        last = ws
        up(1000)
        time.sleep(0.4)
    top()


def main(mode="light"):
    install("new", clean=True)
    launch(5)
    shot("welcome")
    dump("welcome")
    setup(shots=True)
    shot("after-setup")
    print("@@DATA " + json.dumps(data(), ensure_ascii=False), flush=True)
    for t in ("Today", "Workout", "Food", "Progress"):
        tab(t)
        whole(t)
    tab("Progress")
    for s in ("Strength", "Food"):
        # The switch in the band; the tab of the same name is at the bottom.
        f = find(s)
        click((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2)
        time.sleep(1)
        whole("progress-" + s.lower())
    tab("Today")
    for item in ("Profile", "Plan", "Coach", "Weekly report", "Exercise library", "Settings", "Backup and restore", "About"):
        tap("Open menu")
        if item == "Profile":
            shot("menu"); dump("menu")
        tap(item)
        time.sleep(1.5)
        whole(item.lower().replace(" ", "-"), 4 if item != "Exercise library" else 2)
        back()
        time.sleep(0.5)
    tap("Open menu"); tap("Settings"); time.sleep(1)
    for item in ("Appearance", "Notifications", "Hard to ignore", "Workouts", "Food and water", "AI assistant"):
        tap(item, scroll=True)
        whole("settings-" + item.lower().replace(" ", "-"), 3)
        back()
    crashes("on the tour")
    note("tour", True, "every screen opened")
