"""O3, O4, O10: every screen with large text, a large display, a small phone, a tablet, sideways, split screen, the phone's three buttons, Arabic and Hindi; and buttons without a name or too small to hit."""
import time
import fix
from lib import *

T = "2027-01-04"
BUTTONS, GESTURES = (f"cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.{n}" for n in ("threebutton", "gestural"))
LOOKS = {
    "font200": ("settings put system font_scale 2.0", "settings put system font_scale 1.0"),
    "font130": ("settings put system font_scale 1.3", "settings put system font_scale 1.0"),
    "display": ("wm density 560", "wm density 450"),
    "small": ("wm size 720x1280; wm density 320", "wm size 1080x2340; wm density 450"),
    "half": ("wm size 1080x1170; wm density 450", "wm size 1080x2340; wm density 450"),
    "tablet": ("wm size 1600x2560; wm density 320", "wm size 1080x2340; wm density 450"),
    "landscape": ("settings put system accelerometer_rotation 0; settings put system user_rotation 1", "settings put system user_rotation 0"),
    # The phone's three buttons at the bottom, or at the side when it lies down: nothing may show between them.
    "buttons": (BUTTONS, GESTURES),
    "dark-buttons": (BUTTONS + "; cmd uimode night yes", GESTURES + "; cmd uimode night no"),
    "landscape-buttons": (BUTTONS + "; settings put system accelerometer_rotation 0; settings put system user_rotation 1", GESTURES + "; settings put system user_rotation 0"),
    "arabic": (f"cmd locale set-app-locales {PKG} --locales ar", f"cmd locale set-app-locales {PKG} --locales en-IN"),
    "hindi": (f"cmd locale set-app-locales {PKG} --locales hi-IN", f"cmd locale set-app-locales {PKG} --locales en-IN"),
    "german": (f"cmd locale set-app-locales {PKG} --locales de-DE", f"cmd locale set-app-locales {PKG} --locales en-IN"),
}
seen_bad = set()


def scan(where):
    """Buttons that say nothing to a screen reader, and ones smaller than 48 dp."""
    dens = int(sh("wm density").split()[-1]) / 160
    root = tree()
    for n in root.iter("node"):
        if n.get("package") != PKG or n.get("clickable") != "true": continue
        b = bounds(n); w, h = b[2] - b[0], b[3] - b[1]
        if w < 6 or h < 6: continue
        ws = [x.get("text") or x.get("content-desc") for x in n.iter("node") if x.get("text") or x.get("content-desc")]
        k = (where.split("-")[0], tuple(ws)[:2], w // 20, h // 20)
        if not ws and k not in seen_bad:
            seen_bad.add(k); print(f"@@NONAME {where} {b} {w / dens:.0f}x{h / dens:.0f} dp", flush=True)
        if (w / dens < 47 or h / dens < 47) and k not in seen_bad and b[1] > 80:
            seen_bad.add(k); print(f"@@SMALL {where} {w / dens:.0f}x{h / dens:.0f} dp {ws[:2]}", flush=True)


def page(name, n=3):
    h = int(sh("wm size").split()[-1].split("x")[1]); w = int(sh("wm size").split()[-1].split("x")[0])
    if name.startswith("landscape"): w, h = h, w
    last = None
    for i in range(n):
        ws = words()
        if ws == last: break
        shot(f"{name}-{i + 1}"); log(f"-- {name} {i + 1}: " + " | ".join(ws)[:900]); scan(f"{name}-{i + 1}"); last = ws
        sh(f"input swipe {w // 2} {int(h * .74)} {w // 2} {int(h * .28)} 350"); time.sleep(0.9)
    for _ in range(4): sh(f"input swipe {w // 2} {int(h * .35)} {w // 2} {int(h * .85)} 150")
    time.sleep(0.7)


def go(name):
    """A tab by its name in any language: the four at the bottom, or at the side when the phone lies down."""
    try: tab(name)
    except RuntimeError as e: log("no tab", name, str(e)[:200])


def walk(tag, pages=2):
    launch(3); rotate() if tag.startswith("landscape") else None
    for t in ("Today", "Workout", "Food", "Progress"):
        go(t); page(f"{tag}-{t.lower()}", pages + (1 if t in ("Today", "Workout") else 0))
    go("Progress")
    for s in ("Strength",):
        f = find(s)
        if f: click((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2); time.sleep(1); page(f"{tag}-strength", 2)
    go("Workout")
    if may_tap("List", wait=2): time.sleep(0.8); page(f"{tag}-list", 2); may_tap("Ring", wait=1)
    go("Food"); time.sleep(0.5)
    if may_tap("Log food", wait=1) or fab(): time.sleep(1); shot(f"{tag}-sheet"); log("sheet:", " | ".join(words())[:500]); scan(f"{tag}-sheet"); fill(0, "2 rotis, dal, a bowl of curd") if fields() else None; time.sleep(1); shot(f"{tag}-sheet-typed"); keyboard_away(); may_tap("Add from the food list", exact=False, wait=2); time.sleep(1); shot(f"{tag}-estimate"); scan(f"{tag}-estimate"); back(); back()
    launch(2); rotate() if tag.startswith("landscape") else None
    for item in ("Profile", "Plan", "Weekly report", "Settings"):
        go("Today"); time.sleep(0.3)
        for _ in range(3): sh("input swipe 400 500 400 1100 150")
        if not may_tap("Open menu", wait=2): break
        shot(f"{tag}-menu") if item == "Profile" else None
        if may_tap(item, wait=2, scroll=False):
            time.sleep(1.2); page(f"{tag}-{item.lower().replace(' ', '-')}", 2)
            if item == "Plan" and may_tap("Workout A", wait=2, scroll=True): time.sleep(1); page(f"{tag}-editor", 2); back()
            if item == "Settings":
                for s in ("Notifications", "Hard to ignore", "Food and water", "AI assistant"):
                    if may_tap(s, wait=2, scroll=True): time.sleep(0.8); page(f"{tag}-set-{s.lower().split()[0]}", 1); back()
        back()


def main(*looks):
    install("new", clean=True); set_date(T + " 18:00:00")
    for tag in looks or ("plain",):
        write_data(fix.month(T, 21)); cmd, undo = LOOKS.get(tag, ("true", "true")); sh(cmd); time.sleep(3)
        try:
            walk(tag, 3 if tag == "plain" else 2)
        except Exception as e:
            import traceback; traceback.print_exc(); shot(f"{tag}-stuck"); note("O3-" + tag, None, f"COULDN'T FINISH {str(e)[:200]}")
        bad = crashes(tag); note("O3-" + tag, not bad, f"every screen with {tag}: {'crashed' if bad else 'no crash'}")
        sh(undo); time.sleep(2)
