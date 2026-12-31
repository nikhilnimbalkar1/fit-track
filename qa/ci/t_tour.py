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


def library(times=25):
    """The page with the most moving pictures, opened, scrolled and left again and again: it and Back have to answer every time."""
    install("new", clean=True); launch(5); setup()
    stuck = []
    for i in range(times):
        menu("Exercise library"); a = words()
        for _ in range(2): up(1000); time.sleep(0.4)
        b = words(); top(); c = words(); back(); time.sleep(0.5)
        if a != b and "Search" in c and see("Open menu", wait=3): continue
        t = time.time(); shot(f"stuck-{i}"); log("before Back:", " | ".join(c)[:400]); dump(f"stuck {i}"); stuck.append((i, a != b, "Search" in c))
        log(sh("dumpsys input | sed -n '/Input Dispatcher State/,$p' | cut -c1-200 | head -120")); log(sh("top -b -n 1 | head -20 | cut -c1-140"))
        log(sh("logcat -d -t 400 | grep -i 'inputdisp\\|anr\\|fittrack\\|choreographer\\|skipped\\|input' | tail -60 | cut -c1-240"))
        while time.time() - t < 60 and not see("Open menu"): back(); time.sleep(2)
        log(f"answers again after {time.time() - t:.0f} s: {see('Open menu')}")
        if not see("Open menu"): stop(); launch(4)
    log(sh(f"dumpsys gfxinfo {PKG} | head -40")); crashes("on the Exercises page")
    note("tour-library", not stuck, f"the Exercises page opened {times} times, scrolled, and left with Back; didn't answer: {stuck}")


def main(mode="light"):
    if mode == "library": return library()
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
