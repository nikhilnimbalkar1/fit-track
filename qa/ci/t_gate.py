"""The app gate's buttons, and when it comes back: the screen off, FitTrack swiped away or ended by Android. Its helpers are used by the other gate checks."""
import re, time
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
        # The three steps push the rest of the page down, so its first switch is what to look for.
        if (see("App gate", exact=True) or see("Status on lock screen", exact=True)) and not see("Appearance", exact=True) and "GateActivity" not in front():
            return
        if see("Appearance", exact=True) and see("Hard to ignore", exact=True):
            tap("Hard to ignore"); time.sleep(1)
        elif see("Open menu", exact=True):
            tap("Open menu"); tap("Settings"); time.sleep(1)
        else:
            back()
            if PKG not in front(): launch(2)
    raise RuntimeError("couldn't get to Hard to ignore: " + " | ".join(words()))


def allow(title, tag=None):
    """Taps the Allow button of one of the permissions and, with a tag, shoots what Android answers."""
    for n in range(4):
        # Clear of the bottom edge, where a tap belongs to the phone's own gestures.
        rows = [(t, b) for t, c, b, n_ in items(PKG)]
        row = next((b for t, b in rows if t == title), None)
        if (row and row[3] < 2050) or n == 3: break
        up(500)
    btn = next(b for t, b in rows if t == "Allow" and abs((b[1] + b[3]) / 2 - (row[1] + row[3]) / 2) < 90)
    click((btn[0] + btn[2]) // 2, (btn[1] + btn[3]) // 2)
    time.sleep(2.5)
    if tag:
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


def main():
    """What the gate's buttons do, and when it comes back."""
    from t_gate2 import begin
    install("new", clean=True); have = begin(); chosen = [n for n in PACKS if n in have][:2]; log("chosen", chosen); a = chosen[0]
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
    crashes("in the gate test")
