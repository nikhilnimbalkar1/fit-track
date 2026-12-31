"""O: turning, ending the process, going back, dates and zones, damaged data, two years of data, no internet for a day. A full phone is in n_data."""
import json, re, time
import fix
from lib import *

T = "2027-01-04"


def day(x=T): return (data()["days"].get(x) or {})


def o1():
    """Turn the phone on every page with something typed or chosen."""
    menu("Plan"); tap("New workout", scroll=True); time.sleep(0.6); fill(0, "Arms"); keyboard_away(); rotate(); a = texts(); rotate(False); note("O1-new-workout", "Arms" in a or "Arms" in texts(), f"New workout box after turning: fields {a} then {texts()}, on screen {' | '.join(words())[:120]}"); back() if see("Create empty") else None
    top(); tap("Workout A", scroll=True); time.sleep(0.6); l = data()["workout"]["plans"][0]["lifts"][0]["name"]; tap(l, scroll=True); time.sleep(0.8); c = next(c for t, c, b, n in items(PKG) if c.startswith("Set 1") and "kg" in c); tap(c); time.sleep(0.6)
    for _ in range(3): may_tap("More kg", wait=1, quiet=True)
    v = [w for w in words() if re.fullmatch(r"[\d.]+", w)]; rotate(); w2 = [w for w in words() if re.fullmatch(r"[\d.]+", w)]; o = see("Same for all sets"); rotate(False); note("O1-target", see("Same for all sets"), f"a set's box with 3 more kg {v[:3]}, after turning: still open {o}, {w2[:3]}"); launch(1)
    write_data(fix.base(T)); launch(2.5, fresh=True); tab("Progress"); fill(0, "80.5"); keyboard_away(); rotate(); a = texts(); rotate(False); note("O1-weight", "80.5" in a, f"a weight typed, after turning: {a}")
    settings("AI assistant"); fill(0, "some-key"); keyboard_away(); rotate(); up(300); a = texts(); rotate(False); note("O1-key", any("some-key" in x or "•" in x and len(x) == 8 for x in a), f"a Gemini key typed, after turning: {a}")
    back(); back(); tab("Food"); fab(); fill(0, "2 rotis, dal"); keyboard_away(); tap("Add from the food list", exact=False); time.sleep(0.8); fill(0, "333"); keyboard_away(); rotate(); shot("estimate-rotated"); a = " | ".join(words())[:200]; rotate(False); time.sleep(0.5); shot("estimate-rotated-back"); note("O1-estimate", "333" in " ".join(texts()), f"an estimate being changed, after turning: {a} ... then {' | '.join(words())[:160]} fields {texts()}")
    launch(2); tab("Workout"); tap("Start set", scroll=True) if see("Start set") else None; rotate(); shot("workout-landscape"); dump("Workout sideways"); rotate(False); shot("workout-back"); note("O1-set", True, "a running set, after turning: " + " | ".join(words()[:14]))


def o2():
    """Android ends the process while something is half done."""
    menu("Plan"); tap("Workout A", scroll=True); time.sleep(0.8); kill(); launch(3); note("O2-page", None, f"process ended on a workout's page; it comes back on {' | '.join(words())[:140]}")
    write_data(fix.base(T)); launch(2.5, fresh=True); tab("Today"); tap("Activity", scroll=True); time.sleep(0.8); may_tap("Run", wait=1); may_tap("60", wait=1); kill(); launch(3); note("O2-activity", None, f"process ended in Log activity with Run 60 min: {' | '.join(words())[:260]}")
    d = fix.base(T); d["workout"]["plans"][0]["warmup"] = False; write_data(d); launch(2.5, fresh=True); tab("Workout"); up(500); tap("Start set", scroll=True); time.sleep(4); shot("set-before-kill"); kill(); time.sleep(6); launch(3); note("O2-set", None, f"process ended during a timed set; 10 s later: {' | '.join(words()[:16])}"); shot("set-after-kill"); up(600); dump("the set after it")
    sh("settings put global always_finish_activities 1"); write_data(fix.base(T)); launch(2.5, fresh=True); tab("Food"); fab(); fill(0, "2 rotis, dal"); keyboard_away(); tap("Camera"); time.sleep(4); shot("camera-open"); log("camera:", " | ".join(words(None))[-200:]); f = sh("dumpsys activity activities | grep -m1 topResumedActivity").strip()[-70:]
    for w in ("Shutter", "Take photo", "SHUTTER"):
        if may_tap(w, wait=2, pkg=None, exact=False): break
    else: sh("input keyevent KEYCODE_CAMERA")
    time.sleep(3)
    for w in ("Done", "OK", "Confirm", "Use photo"):
        if may_tap(w, wait=1.5, pkg=None, exact=False): break
    time.sleep(3.5); shot("after-camera"); note("D8", see("Log food") and any("rotis" in x for x in texts()), f"camera ({f}) with 'Don't keep activities': back in the app with {texts()} | {' | '.join(words())[:300]}"); sh("settings put global always_finish_activities 0")


def camera():
    """The camera and the gallery the usual way."""
    tab("Food"); fab(); tap("Camera"); time.sleep(4); shot("camera"); 
    for w in ("NEXT", "Next", "ALLOW", "While using the app"): may_tap(w, wait=1, pkg=None, exact=False)
    for w in ("Shutter", "Take photo"):
        if may_tap(w, wait=2, pkg=None, exact=False): break
    else: sh("input keyevent KEYCODE_CAMERA")
    time.sleep(3); shot("camera-taken")
    for w in ("Done", "OK", "Confirm"):
        if may_tap(w, wait=1.5, pkg=None, exact=False): break
    time.sleep(3); shot("photo-in-sheet"); note("D8-camera", see("Estimate", exact=False), "after taking a photo: " + " | ".join(words())[:300])
    fill(0, "2 rotis, dal"); keyboard_away(); rotate(); shot("photo-rotated"); rotate(False); time.sleep(0.6); shot("photo-rotated-back")
    note("D8-rotate", see("Remove photo") and any("rotis" in x for x in texts()), f"the photo and the words after turning twice: {texts()} | " + " | ".join(words())[:220]); log("remove photo", may_tap("Remove photo", wait=1))
    if not see("Gallery"): fab()
    tap("Gallery"); time.sleep(3); shot("gallery"); dump("gallery", None); back(); time.sleep(1); note("D8-gallery", see("Gallery"), "Back from the gallery: " + " | ".join(words())[:120])
    tap("Barcode"); time.sleep(12); shot("barcode"); note("D9", None, f"Barcode after 12 s: {sh('dumpsys activity activities | grep -m1 topResumedActivity').strip()[-80:]} {' | '.join(words(None))[-260:]}"); time.sleep(20); shot("barcode-32s"); note("D9-later", None, "after 32 s: " + " | ".join(words())[-200:])


def o6():
    """The date goes back and forward, and the phone travels."""
    tab("Food"); fab(); fill(0, "Tea 50 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(1); home()
    set_date(fix.add(T, -7) + " 10:00:00"); launch(2); tab("Food"); shot("week-back"); note("O6-back", None, f"clock set back a week: Food shows {' | '.join(words()[:16])}"); fab(); fill(0, "Soup 60 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(1); log({k: [f["name"] for f in v["food"]] for k, v in data()["days"].items()}); home()
    set_date(T + " 23:30:00"); sh("cmd alarm set-timezone America/New_York"); time.sleep(3); launch(2); tab("Food"); shot("new-york"); note("O6-zone", None, f"from Kolkata 23:30 to New York ({sh('date')}): Food shows {' | '.join(words()[-34:])[:300]}"); fab(); fill(0, "Bagel 300 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(1); note("O6-zone-log", None, f"a food logged there goes to {[(k, [f['name'] for f in v['food']]) for k, v in data()['days'].items()]}"); home()
    sh("cmd alarm set-timezone Asia/Kolkata"); set_date("2028-01-04 10:00:00"); launch(2); tab("Today"); shot("year-later"); note("O6-year", None, f"a year later: Today says {' | '.join(words()[:22])}"); tab("Workout"); log(" | ".join(words()[:20])); tab("Progress"); log(" | ".join(words()[:20])); set_date(T + " 10:00:00")


def o7():
    good = json.dumps(fix.month(T, 14)); one = json.loads(good); one["profile"]["age"] = "thirty"
    for name, text in (("half the file", good[:len(good) // 2]), ("an empty file", ""), ("one wrong value", json.dumps(one)), ("one unknown field", good[:-1] + ',"future":{"a":1}}')):
        write_data(text if text else " "); launch(3, fresh=True); shot("damaged-" + name.replace(" ", "-")); w = " | ".join(words())[:220]; f1 = sh(f"ls -la /data/data/{PKG}/files | tail -n +2").replace("\n", " ; ")
        ok = "Welcome" not in w; note("O7", ok, f"{name}: the app starts with {w}; files {f1[:300]}; crash {crashes(name)}")
        if not ok:
            may_tap("Let's go", wait=1); fill(0, "New") if fields() else None; time.sleep(1); home(); time.sleep(1); size = sh(f"stat -c %s {DATA}"); note("O7-after", None, f"{name}: the data file is now {size} bytes (it was {len(text)}); a copy of the old one is kept: {'yes' if 'bad' in f1 or 'corrupt' in f1 or 'old' in f1 else 'no'}")


def o8():
    big = fix.month(T, 730, with_today=True); s = json.dumps(big); log("file", len(s) // 1024, "KB")
    for tag, d in (("empty", fix.base(T)), ("two years", big)):
        write_data(d); ts = []
        for _ in range(4):
            stop(); time.sleep(1.5); out = launch(3); m = re.search(r"TotalTime: (\d+)", out); ts.append(int(m.group(1)) if m else None)
        tab("Food"); sh(f"dumpsys gfxinfo {PKG} reset >/dev/null"); w0 = day().get("water", 0); find("More water") or up(700); t0 = time.time(); tap("More water", quiet=True); lat = None
        for _ in range(40):
            if day().get("water", 0) != w0: lat = round(time.time() - t0, 2); break
            time.sleep(0.1)
        for t in ("Today", "Workout", "Food", "Progress") * 2: tab(t)
        for _ in range(6): sh("input swipe 540 1800 540 500 150")
        g = sh(f"dumpsys gfxinfo {PKG} | grep -E 'Total frames|Janky frames:|90th|99th'").replace("\n", ", "); mem = sh(f"dumpsys meminfo {PKG} | grep 'TOTAL PSS'").strip()[:60]
        note("O8", None, f"{tag}: start in ms {ts}, one glass saved after about {lat} s, {g}; {mem}"); shot("data-" + tag.replace(" ", "-"))
        tab("Progress"); shot("progress-" + tag.replace(" ", "-")); up(); shot("progress-2-" + tag.replace(" ", "-"))


def o11():
    """Back from everywhere, down to the home screen."""
    for name, go in (("Food tab", lambda: tab("Food")), ("Workout tab", lambda: tab("Workout")), ("menu", lambda: tap("Open menu")), ("sheet", lambda: (tab("Food"), fab())), ("Settings", lambda: menu("Settings")), ("page two deep", lambda: settings("Appearance"))):
        launch(2.5, fresh=True); tab("Today"); go(); time.sleep(0.6); path = []
        for _ in range(4):
            back(); time.sleep(0.5); f = sh("dumpsys activity activities | grep -m1 topResumedActivity")
            if PKG not in f: path.append("leaves the app"); break
            path.append(which_tab() if which_tab() != "?" else (words()[-1:] or ["?"])[0])
        note("O11", path[-1:] == ["leaves the app"], f"Back from {name}: {path}")


def o5():
    sh("cmd connectivity airplane-mode enable"); time.sleep(3); tab("Food"); fab(); fill(0, "2 eggs and 1 banana"); keyboard_away(); tap("Add from the food list", exact=False); time.sleep(0.8); tap("Log it", scroll=True); time.sleep(1); tab("Workout"); tap("Log without timing", scroll=True); tab("Today"); top(); shot("offline-today"); note("O5", len(day().get("food", [])) >= 1, f"airplane mode: food {[f['name'] for f in day().get('food', [])]}, sets {(data()['workout']['progress'].get('A') or {}).get('sets')}"); menu("Exercise library"); time.sleep(1.5); note("O5-library", see("exercises"), "library offline: " + " | ".join(words())[:120]); sh("cmd connectivity airplane-mode disable")


def o14():
    """Nothing moves on these, so nothing may be drawn over and over either: that would empty the battery. A blinking cursor is a few frames."""
    def frames(name):
        time.sleep(2.5); sh(f"dumpsys gfxinfo {PKG} reset >/dev/null"); time.sleep(5)
        n = re.search(r"Total frames rendered: (\d+)", sh(f"dumpsys gfxinfo {PKG}")); n = int(n.group(1)) if n else None
        note("O14-" + name, n is not None and n <= 45, f"{name}, 5 s untouched: {n} frames drawn")
    tab("Food"); frames("Food"); fab(); time.sleep(1); fill(0, "2 rotis"); frames("log-food"); keyboard_away(); back(); may_tap("Discard", wait=1)
    launch(2, fresh=True); tab("Progress"); frames("Progress"); fill(0, "80"); frames("weigh-in-field")
    launch(2, fresh=True); menu("Plan"); frames("Plan"); tap("New workout", scroll=True); time.sleep(0.6); fill(0, "Arms"); frames("new-workout-box"); keyboard_away(); back()
    launch(2, fresh=True); settings(); frames("Settings"); settings("AI assistant"); fill(0, "some-key"); frames("key-field")
    launch(2, fresh=True); menu("Profile"); time.sleep(1); tap("Edit profile", scroll=True); time.sleep(1); fill(0, "Another Name"); frames("profile-field"); shot("profile-field")


def parts():
    install("new", clean=True); set_date(T + " 10:00:00")
    b = lambda: fix.base(T)
    def nowarm():
        d = fix.base(T)
        for p in d["workout"]["plans"]: p["warmup"] = False
        return d
    for id, fn, st in (("O1", o1, b), ("O2", o2, b), ("D8", camera, b), ("O5", o5, nowarm), ("O6", o6, b), ("O7", o7, None), ("O8", o8, None), ("O11", o11, b), ("O14", o14, b)):
        part(id, fn, start=st); rotate(False)
