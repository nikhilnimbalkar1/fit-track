"""The app gate: installed the way a person does it, from a downloaded file. args: files | adb"""
import re, time
import lib
from lib import *

SWITCHES = ("Permit usage access", "Permit access to app usage data", "Allow display over other apps", "Allow usage access")


def ops():
    out = {}
    for op in ("SYSTEM_ALERT_WINDOW", "GET_USAGE_STATS", "ACCESS_RESTRICTED_SETTINGS"):
        out[op] = sh(f"cmd appops get {PKG} {op}").replace("\n", " ")
    return out


def front():
    m = re.search(r"topResumedActivity=.*? (\S+/\S+) ", sh("dumpsys activity activities | grep -m1 topResumedActivity"))
    return m.group(1) if m else sh("dumpsys activity activities | grep -m1 ResumedActivity")


def by_files(version="new"):
    """Puts the APK in Downloads and installs it by tapping it in the Files app."""
    adb("push", apk(version), f"/sdcard/Download/FitTrack-{version}.apk")
    sh(f"am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/FitTrack-{version}.apk")
    files = sh("pm list packages | grep documentsui").replace("package:", "").split()[0]
    sh("am start -a android.intent.action.VIEW -t vnd.android.document/root -d content://com.android.providers.downloads.documents/root/downloads")
    time.sleep(3)
    shot("files"); dump("Files")
    if not see(f"FitTrack-{version}.apk", exact=False):
        sh("am start -a android.intent.action.VIEW_DOWNLOADS"); time.sleep(3)
        shot("downloads"); dump("Downloads")
    tap(f"FitTrack-{version}.apk", exact=False, scroll=True)
    time.sleep(3)
    shot("install-1"); dump("installer 1")
    if may_tap("Settings", wait=2):
        time.sleep(2)
        shot("unknown-apps"); dump("unknown apps")
        for w in ("Allow from this source",):
            may_tap(w, exact=False)
        # The question whether to install comes up by itself; Back would cancel it.
        if not see("Install", exact=True, wait=6):
            back(); time.sleep(2)
        shot("install-2"); dump("installer 2")
    for w in ("Install", "Update", "Install anyway"):
        if may_tap(w, wait=3): break
    for _ in range(30):
        time.sleep(2)
        if see("App installed", exact=False) or see("Open") or see("App not installed", exact=False): break
        if see("Install without scanning", exact=False): tap("Install without scanning", exact=False)
        if see("More details", exact=False): tap("More details", exact=False); may_tap("Install without scanning", exact=False)
    shot("installed"); dump("installed")
    may_tap("Done", wait=2)
    log("installer says:", sh(f"dumpsys package {PKG} | grep -iE 'installerPackageName|packageSource|initiatingPackage|versionName'"))


def open_page():
    """To Settings > Hard to ignore, from wherever the app comes back."""
    launch(2.5)
    for _ in range(8):
        if see("Status on lock screen", exact=True):
            return
        if see("Appearance", exact=True) and see("Hard to ignore", exact=True):
            tap("Hard to ignore"); time.sleep(1)
        elif see("Open menu", exact=True):
            tap("Open menu"); tap("Settings"); time.sleep(1)
        else:
            back()
            if PKG not in front(): launch(2)
    raise RuntimeError("couldn't get to Hard to ignore: " + " | ".join(words()))


def allow(title, tag):
    """Taps the Allow button of one of the two permissions and shoots what Android answers."""
    rows = [(t, b) for t, c, b, n in items(PKG)]
    row = next(b for t, b in rows if t == title)
    btn = next(b for t, b in rows if t == "Allow" and abs((b[1] + b[3]) / 2 - (row[1] + row[3]) / 2) < 90)
    click((btn[0] + btn[2]) // 2, (btn[1] + btn[3]) // 2)
    time.sleep(2.5)
    shot(f"{tag}-page"); dump(f"{tag} page")
    log("front:", front())


PACKS = {"Chrome": "com.android.chrome", "Calendar": "com.google.android.calendar", "Contacts": "com.google.android.contacts", "Messages": "com.google.android.apps.messaging"}


def open_app(name):
    sh(f"monkey -p {PACKS[name]} -c android.intent.category.LAUNCHER 1")


def gated(limit=8):
    """Seconds until the gate is in front, or None."""
    t0 = time.time()
    while time.time() - t0 < limit:
        if "GateActivity" in front(): return round(time.time() - t0, 1)
        time.sleep(0.2)
    return None


def gate_moves(chosen):
    """What the gate's buttons do, and when it comes back."""
    a = chosen[0]
    home(); time.sleep(3); open_app(a); g = gated(); time.sleep(1)
    dump("the gate")
    back(); time.sleep(1.5); note("P1-back", None, f"Back on the gate leads to {front()}")
    open_app(a); g = gated(); note("P1-again", g is not None, f"opening {a} again right away: gate after {g} s")
    t = next((t for t, c, b, n in items(PKG) if t.startswith("Wait")), None)
    log("the wait button says", t)
    if t:
        tap(t); time.sleep(2); shot("gate-waiting"); dump("waiting")
        time.sleep(31); f1 = front(); shot("gate-after-wait"); note("P1-wait", "GateActivity" not in f1, f"after waiting 30 s in front is {f1}")
        home(); time.sleep(2); open_app(a); g = gated(6); note("P1-pass", g is None, f"opened again within the pass: gate {'came after ' + str(g) + ' s' if g else 'stayed away'}")
        if len(chosen) > 1:
            home(); time.sleep(2); open_app(chosen[1]); g = gated(8); note("P1-other", g is not None, f"the other app {chosen[1]}: gate after {g} s"); shot("gate-other")
            t2 = next((t for t, c, b, n in items(PKG) if "squat" in t.lower()), None); log("squat button:", t2)
            if t2 and may_tap(t2, wait=2): time.sleep(2); shot("gate-squats"); dump("squats")
            back(); time.sleep(1)
    # From Recents, after the screen was off, after FitTrack is swiped away, and after its process is ended.
    b = chosen[1] if len(chosen) > 1 else a
    home(); time.sleep(1); sh("input keyevent KEYCODE_SLEEP"); time.sleep(3); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); time.sleep(2)
    open_app(b); g = gated(); note("P1-screen", g is not None, f"after the screen was off, {b}: gate after {g} s")
    home(); sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(2); shot("recents")
    for _ in range(4): sh("input swipe 540 1100 540 100 200"); time.sleep(0.8)
    home(); time.sleep(1); log("service after swiping apps away:", sh(f"dumpsys activity services {PKG} | grep -c GateService"))
    open_app(b); g = gated(); note("P1-swiped", g is not None, f"after swiping FitTrack away in Recents, {b}: gate after {g} s")
    home(); p = sh(f"pidof {PKG}"); sh(f"kill -9 {p}"); time.sleep(8); log("process after being killed:", sh(f"pidof {PKG}") or "gone")
    open_app(b); g = gated(); note("P1-killed", g is not None, f"after Android ended FitTrack's process, {b}: gate after {g} s")
    log("notifications", notifications())


def main(how="files"):
    adb("uninstall", PKG)
    set_date("2027-01-04 10:00:00")  # a Monday, with Workout A planned: on a rest day the gate stays away
    if how == "files":
        by_files()
        sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    else:
        install("new")
    log("ops after install", ops())
    launch(4)
    setup()
    open_page()
    shot("ignore-page"); dump("Hard to ignore")
    flip("App gate")
    time.sleep(1)
    shot("gate-on"); dump("gate switched on")
    # Which apps are there to choose?
    tap("Apps"); time.sleep(3)
    shot("apps"); dump("apps")
    chosen = []
    for a in ("Chrome", "Calendar", "Contacts", "Messages"):
        if len(chosen) < 2 and may_tap(a, wait=1, scroll=False):
            chosen.append(a)
    log("chosen", chosen)
    back(); time.sleep(1)
    for title, tag in (("Usage access", "usage"), ("Display over other apps", "overlay")):
        try:
            allow(title, tag)
        except StopIteration:
            log("no Allow button for", title); continue
        # Usage access opens a list or FitTrack's own page; the switch is on that page.
        if see("FitTrack", exact=True) and not any(see(w) for w in SWITCHES):
            may_tap("FitTrack"); time.sleep(2)
            shot(f"{tag}-fittrack"); dump(f"{tag} FitTrack")
        for w in SWITCHES:
            if see(w, exact=False):
                tap(w, exact=False); time.sleep(2)
                break
        shot(f"{tag}-tapped"); dump(f"{tag} after tapping the switch")
        log("ops now", ops())
        if see("denied access", exact=False):
            if may_tap("Learn how to allow access", exact=False, wait=1): time.sleep(3); shot(f"{tag}-learn"); log("Learn how leads to", front()); launch(2)
            may_tap("OK", wait=1); time.sleep(0.8); back(); time.sleep(0.8)
        open_page()
        shot(f"{tag}-back-in-app"); dump(f"{tag}, back in FitTrack")
    o = ops()
    note("P1-restricted", None, f"installed by {how}: " + str(o))

    if how == "files" and "allow" not in o["SYSTEM_ALERT_WINDOW"].lower():
        # App info the way a person gets there, by holding the icon; then three dots, Allow restricted settings.
        home(); time.sleep(1); sh("input swipe 540 1750 540 300 250"); time.sleep(2.5)
        shot("all-apps")
        if see("FitTrack", exact=True):
            tap("FitTrack", long=True); time.sleep(1); shot("icon-held"); dump("icon held")
            may_tap("App info", exact=False, wait=2); time.sleep(2.5)
        if not see("Force stop", exact=True):
            log("not by the icon, in front:", front())
            sh(f"am start -f 0x10008000 -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:{PKG}"); time.sleep(3)
        shot("app-info"); dump("App info")
        if may_tap("More options", wait=3) or may_tap("More", wait=2):
            time.sleep(1); shot("app-info-menu"); dump("its menu")
            if may_tap("Allow restricted settings", wait=3):
                time.sleep(2); shot("restricted-allowed"); dump("after allowing")
        log("ops now", ops())
        open_page()
        for title, tag, op in (("Usage access", "usage2", "GET_USAGE_STATS"), ("Display over other apps", "overlay2", "SYSTEM_ALERT_WINDOW")):
            for go in range(2):
                try:
                    allow(title, f"{tag}-{go + 1}")
                except StopIteration:
                    log("no Allow button for", title); break
                if see("Force stop", exact=True):
                    note(f"P1-{tag}-page", False, f"Allow for {title} opens the App info page that Settings was left on, not the permission")
                    open_page(); continue
                if see("FitTrack", exact=True) and not any(see(w) for w in SWITCHES):
                    may_tap("FitTrack"); time.sleep(2); shot(f"{tag}-fittrack"); dump(f"{tag} FitTrack")
                for w in SWITCHES:
                    if see(w, exact=False):
                        tap(w, exact=False); time.sleep(2); break
                shot(f"{tag}-tapped"); dump(f"{tag} after tapping")
                got = "allow" in ops()[op].lower()
                note(f"P1-{tag}", got, f"{title} by hand after Allow restricted settings: {ops()[op]}")
                open_page()
                if got: break
        shot("page-after-both"); dump("Hard to ignore after both")
        log("ops now", ops())
        note("P1-unlocked", None, "after Allow restricted settings: " + str(ops()))

    # With everything allowed: does the gate come up?
    for op in ("SYSTEM_ALERT_WINDOW", "GET_USAGE_STATS"):
        if "allow" not in sh(f"cmd appops get {PKG} {op}").lower():
            log("allowing by hand", op); sh(f"cmd appops set {PKG} {op} allow")
    open_page(); shot("all-allowed"); dump("all allowed")
    d0 = data()
    log("gate settings", {k: v for k, v in d0["settings"].items() if "gate" in k.lower()}, "schedule", d0["workout"].get("schedule"), sh("date"))
    log("service:", sh(f"dumpsys activity services {PKG} | grep -E 'ServiceRecord|isForeground|startForegroundCount|createTime' | head"))
    home()
    for a in chosen:
        home(); time.sleep(6)
        pk = PACKS[a]
        t0 = time.time()
        sh(f"monkey -p {pk} -c android.intent.category.LAUNCHER 1")
        came = None
        while time.time() - t0 < 12:
            if "GateActivity" in front():
                came = time.time() - t0; break
            time.sleep(0.2)
        time.sleep(1.5)
        shot(f"gate-over-{a}"); dump(f"gate over {a}")
        note("P1-gate-" + a, came is not None, f"gate over {a}: " + (f"after {came:.1f} s" if came else f"never came, in front: {front()}"))
        log("blocked launches:", adb("logcat", "-d", "-t", "4000").count("Background activity launch blocked"))
    if chosen:
        gate_moves(chosen)
    print(adb("logcat", "-d", "-t", "3000", "ActivityTaskManager:W", "ActivityManager:W", "*:S")[-4000:], flush=True)
    crashes("in the gate test")
