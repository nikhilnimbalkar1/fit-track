"""J: every settings page, backup and restore through Android's own file window, wrong files, and what a restore changes."""
import json
import re
import time
import fix
from lib import *

T = "2027-01-04"
DL = "/sdcard/Download"


def S():
    return data()["settings"]


def files():
    return sh(f"ls -la {DL} | tail -n +2").replace("\n", " ; ")


def j1():
    settings("Appearance"); shot("appearance"); dump("Appearance")
    for m, w in (("Dark", "dark"), ("Light", "light"), ("Follow the phone", "system")):
        tap(m); time.sleep(0.8); note("J1", S()["mode"] == w, f"{m}: saved as {S()['mode']}")
        if w == "dark": shot("appearance-dark")
    tap("Dark"); flip("Pure black"); time.sleep(0.6); shot("appearance-black"); note("J1-black", S()["black"] is True, f"Pure black: {S()['black']}")
    back(); shot("settings-black"); back()
    for t in ("Today", "Workout", "Food", "Progress"): tab(t); time.sleep(0.8); shot(f"black-{t.lower()}")
    tab("Today"); top(); settings("Appearance"); flip("Pure black"); time.sleep(0.4); back(); back()
    for t in ("Today", "Workout", "Food", "Progress"): tab(t); time.sleep(0.8); shot(f"dark-{t.lower()}"); up(); shot(f"dark-{t.lower()}-2"); top()


def j2():
    settings("Notifications"); shot("notifications"); dump("Notifications")
    for n in ("Meal reminders", "Workout reminder", "Water", "Weigh-in", "Weekly report"):
        a = dict(S()); flip(n); b = dict(S()); note("J2", a != b, f"switch {n}: {[(k, a[k], b[k]) for k in b if a.get(k) != b[k]]}")
    s = S(); 
    if not s["remindMeals"]: flip("Meal reminders")
    top(); shot("notifications-meals"); a = S()["breakfastAt"]
    for _ in range(20): may_tap("Less Breakfast time", wait=0.6, quiet=True)
    note("J2-time", None, f"Breakfast moved back 20 times half an hour from {a}: {S()['breakfastAt']} minutes, shown as {next((w for w in words() if re.fullmatch(r'[0-9]{1,2}:[0-9]{2}', w)), '?')}"); shot("breakfast-night")


def j2p():
    """Notifications refused: once by the phone's question twice, then the button in Settings."""
    sh(f"pm revoke {PKG} android.permission.POST_NOTIFICATIONS; pm clear-permission-flags {PKG} android.permission.POST_NOTIFICATIONS user-set user-fixed"); write_data(fix.base(T)); launch(3, fresh=True); dump("start without permission"); shot("start-no-permission")
    if see("allow", exact=False) and not see("Open menu"): may_tap("Don’t allow", wait=1) or may_tap("Don't allow", wait=1)
    settings("Notifications"); shot("notifications-off"); dump("Notifications are off")
    for i in range(4):
        r = may_tap("Allow notifications", wait=2); time.sleep(1.5); asked = see("Don’t allow") or see("Don't allow"); shot(f"allow-{i + 1}"); note("J2-refuse", None, f"press {i + 1} on Allow notifications: {'the phone asks' if asked else 'nothing happens'}; {sh('dumpsys activity activities | grep -m1 topResumedActivity')[-60:]}")
        may_tap("Don’t allow", wait=1) or may_tap("Don't allow", wait=1); time.sleep(0.6)
    sh(f"am start -a android.settings.APP_NOTIFICATION_SETTINGS --es android.provider.extra.APP_PACKAGE {PKG}"); time.sleep(2.5); shot("phone-settings"); may_tap("All FitTrack notifications", wait=2); time.sleep(1); back(); time.sleep(1.5); launch(1.5); ok = "granted=true" in sh(f"dumpsys package {PKG} | grep 'POST_NOTIFICATIONS: granted'"); shot("back-from-phone")
    note("J2-back", not (ok and see("Notifications are off")), f"allowed in the phone's settings ({ok}), back in FitTrack the page still says off: {see('Notifications are off')}")
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")


def j3():
    settings("Workouts"); shot("workouts"); dump("Workouts")
    for n in ("12-week program", "Time each set", "Keep screen on", "Sounds", "Clock ticking"):
        a = data(); flip(n); b = data(); ch = [(k, a["settings"].get(k), v) for k, v in b["settings"].items() if a["settings"].get(k) != v] + [(k, a["workout"].get(k), v) for k, v in b["workout"].items() if a["workout"].get(k) != v]; note("J3", bool(ch), f"switch {n}: {str(ch)[:200]}")
    for w in ("0.5 kg", "2.5 kg", "1 kg"):
        if may_tap(w, wait=1, scroll=True): time.sleep(0.5); log(w, data()["workout"].get("step"))
    if not data()["workout"]["programOn"]: top(); flip("12-week program")
    may_tap("Start again at week 1", wait=1); time.sleep(0.8); note("J3-week1", data()["workout"]["programStart"] == T, f"Start again: {data()['workout']['programStart']}, Undo offered: {snack()}"); back()
    settings("Food and water") if not see("Food and water") else tap("Food and water"); time.sleep(0.8); shot("food-and-water"); dump("Food and water")
    for _ in range(9): may_tap("Less glasses", wait=0.8, quiet=True)
    a = S()["waterGoal"]
    for _ in range(3): may_tap("More glasses", wait=0.8, quiet=True)
    note("J3-water", a == 1, f"water goal down 9 times: {a}, then up 3: {S()['waterGoal']}"); may_tap("500 ml", wait=1); time.sleep(0.4); log("glass", S().get("glassMl"))
    up(500); fs = texts(); log("dish widths", fs)
    for v in ("5", "99", "27", ""):
        fill(0, v); time.sleep(0.4); note("J3-dish", None, f"plate {v!r} cm: saved {S()['dishes'].get('plateCm')}, field shows {texts()[:1]}, says {[w for w in words() if 'between' in w.lower() or ' to ' in w][:2]}")
        if v == "5": shot("dish-5")
    keyboard_away()


def pick_here(name=None, rest=1.8):
    """In Android's file window: goes to Downloads and presses Save, or taps the file."""
    time.sleep(1.8); shot("file-window")
    if not see("Downloads", exact=True) or see("Recent", exact=False):
        may_tap("Show roots", wait=2); time.sleep(0.8); b = [b for t, c, b, n in items() if t == "Downloads"]
        if b: click((b[-1][0] + b[-1][2]) // 2, (b[-1][1] + b[-1][3]) // 2); time.sleep(1.2)
    if name is None: tap("SAVE", exact=False, wait=4)
    else: tap(name, wait=5, scroll=True)  # exact: every file also has a "Preview the file ..." button
    time.sleep(rest)


def restore(name, yes=True):
    if not see("Restore from a file"): settings("Backup and restore")
    tap("Restore from a file", scroll=True); pick_here(name); time.sleep(0.6)
    q = see("Replace your data?")
    if q and yes: tap("Replace"); time.sleep(1.2)
    m = [w for w in words() if "restored" in w or "isn't" in w or "Couldn't" in w or "isn’t" in w]
    return q, m


def j5():
    tab("Food"); may_tap("More water", scroll=True); time.sleep(0.8)  # the app has written the file itself once
    sh(f"rm -rf {DL}/*"); settings("Backup and restore"); shot("backup"); dump("Backup and restore")
    tap("Export a backup file"); pick_here(rest=0.3); m = [w for w in words() if "ackup" in w]; shot("exported"); a = data(); note("J5-export", "Backup saved" in m, f"export: {m}; files: {files()}")
    n = sh(f"ls {DL}").split()[0]; b = json.loads(sh(f"cat {DL}/{n}")); note("J5-same", {k: v for k, v in b.items() if k != "apiKey"} == {k: v for k, v in a.items() if k != "apiKey"}, f"the file holds what the app holds; keys that differ: {[k for k in set(a) | set(b) if a.get(k) != b.get(k)]}; the Gemini key is in it: {'apiKey' in b and bool(b['apiKey'])}")
    back(); back(); tab("Food"); may_tap("More water", scroll=True); tab("Workout"); may_tap("Skip warm-up", wait=1); tap("Done", scroll=True); time.sleep(0.8)
    q, m = restore(n); shot("restored"); c = data(); note("J5-restore", c["days"] == b["days"] and c["workout"]["progress"] == b["workout"]["progress"], f"restored: {m}; days back {c['days'] == b['days']}, workout back {c['workout']['progress'] == b['workout']['progress']}, a running rest after it: {c['workout'].get('restEnd')}, Undo offered: {snack()}; notifications {notifications()}")


BAD = {"photo.json": None, "empty.json": "", "braces.json": "{}", "list.json": "[]", "other-app.json": '{"version":3,"notes":[{"id":1,"text":"hello"}],"theme":"dark"}', "half.json": None, "text.txt": "hello there", "null.json": "null"}


def j6():
    good = json.dumps(fix.month(T, 14)); sh(f"rm -rf {DL}/*; mkdir -p {DL}")
    for n, t in BAD.items():
        raw = open("/dev/urandom", "rb").read(4000) if n == "photo.json" else (good[:len(good) // 2] if n == "half.json" else t).encode()
        with open("/tmp/bad", "wb") as f: f.write(raw)
        adb("push", "/tmp/bad", f"{DL}/{n}")
    sh(f"for f in {DL}/*; do am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$f; done")
    for n in BAD:
        write_data(json.loads(good)); launch(2.5, fresh=True); a = data(); q, m = restore(n); time.sleep(0.5); c = data(); kept = len((c or {}).get("days", {})) == len(a["days"]); shot("wrong-" + n.split(".")[0])
        note("J6", kept, f"{n}: asked {q}, says {m}, food and workouts {'kept' if kept else 'GONE: ' + str(len((c or {}).get('days', {}))) + ' days left'}, Undo offered: {snack()}")
        if not kept: back(); back(); time.sleep(0.8); shot("after-wrong-" + n.split(".")[0]); dump("the app after it"); stop(); launch(3); dump("and after a restart")


def j4():
    sh(f"rm -rf {DL}/*; mkdir -p {DL}/Backups; echo mine > {DL}/Backups/fittrack-2020-01-01.json; echo mine > {DL}/Backups/fittrack-notes.json; echo mine > {DL}/Backups/holiday.json")
    settings("Backup and restore"); tap("Back up every day"); time.sleep(2); shot("choose-folder"); dump("choosing a folder", None)
    # The window opens at the top of the phone's storage, or in Downloads, which can't be chosen itself.
    may_tap("Download", wait=2); time.sleep(1); shot("folder-download"); log("Downloads itself can be chosen:", enabled("USE THIS FOLDER"))
    may_tap("Backups", wait=3); time.sleep(1); shot("folder-open"); may_tap("USE THIS FOLDER", wait=3, exact=False); time.sleep(1); (may_tap("ALLOW", wait=3) or may_tap("Allow", wait=1)); time.sleep(2.5); shot("folder-chosen"); dump("folder chosen"); log("uri", S().get("backupUri"), "last", S().get("lastBackup")); log(sh(f"ls {DL}/Backups"))
    there = lambda: sh(f"ls {DL}/Backups").split()
    note("J4", f"fittrack-daily-{T}.json" in there(), f"first backup: {there()}")
    tap("Back up now"); time.sleep(0.3); w = [w for w in words() if "acked" in w]; note("J4-again", len([n for n in there() if "daily" in n]) == 1, f"Back up now a second time: {there()}; {w}")
    # A fortnight and more of days, each with the app opened once.
    for i in range(1, 18):
        d = fix.add(T, i); set_date(f"{d} 09:00:00"); stop(); launch(2.2); tab("Food"); may_tap("More water", wait=1, quiet=True); time.sleep(1)
        if i in (1, 2, 10, 17): log(d, sh(f"ls {DL}/Backups").replace("\n", " "), S().get("lastBackup"))
    ls = sh(f"ls {DL}/Backups").split(); note("J4-prune", "fittrack-notes.json" in ls and "fittrack-2020-01-01.json" in ls, f"after 17 days: {len(ls)} files {ls}")
    sh(f"rm -rf {DL}/Backups"); time.sleep(1); settings("Backup and restore"); tap("Back up now"); time.sleep(1.5); shot("folder-gone"); note("J4-gone", None, f"folder deleted, Back up now: {[w for w in words() if 'acked' in w or 'older' in w]}")
    d = fix.add(T, 18); set_date(f"{d} 09:00:00"); stop(); launch(3); note("J4-silent", None, f"the next day with the folder gone, Today says: {' | '.join(words())[:200]}; notifications {notifications()}; lastBackup {S().get('lastBackup')}")
    settings("Backup and restore"); tap("Turn off"); time.sleep(0.6); note("J4-off", S().get("backupUri") is None, f"Turn off: {S().get('backupUri')}"); set_date(T + " 10:00:00")


def j7():
    settings("AI assistant"); shot("ai"); dump("AI assistant"); note("J7-test", enabled("Test") is False, f"Test without a key can be pressed: {enabled('Test')}")
    fill(0, "not-a-real-key"); keyboard_away(); shot("ai-key"); may_tap("Show key", wait=1); time.sleep(0.3); note("J7-show", "not-a-real-key" in texts(), f"Show key: {texts()[:1]}"); set_date(sh("date +%Y-%m-%d") + " 10:00:00"); old = set(words()); tap("Test"); t0 = time.time(); new = []
    while time.time() - t0 < 25 and not new: time.sleep(0.5); new = [w for w in words() if w not in old and len(w) > 12]
    shot("ai-test"); note("J7-wrong", None, f"Test with a wrong key: after {time.time() - t0:.0f} s it says {new}")
    tap("Save"); time.sleep(0.8); note("J7-save", data()["apiKey"] == "not-a-real-key", f"saved without a check: {data()['apiKey']!r}, model {data().get('model')}, backup {data().get('fallbackModel')}")
    for s in ("Fastest", "Thorough", "Fast"):
        tap(s, scroll=True); time.sleep(0.4); log(s, data().get("aiSpeed"))


def j8():
    sh(f"am crash {PKG}"); time.sleep(2); adb("logcat", "-b", "crash", "-c"); launch(3); settings("About"); shot("about"); dump("About"); note("J8-version", see(version_name()), f"About in version {version_name()} says {[w for w in words() if 'ersion' in w]}")
    tap("App exits", scroll=True); time.sleep(1); shot("exits"); dump("App exits after a crash"); tap("Copy details", scroll=True); time.sleep(0.6); shot("copied")


def guided():
    settings("Guided setup"); time.sleep(1.5); shot("guided-again"); dump("Guided setup again"); back(); time.sleep(1); note("J9-back", None, f"Back from it: {' | '.join(words())[:120]}; in front {sh('dumpsys activity activities | grep -m1 topResumedActivity')[-50:]}")
    stop(); launch(3); note("J9-trapped", see("Open menu"), f"after closing and opening the app: {' | '.join(words())[:200]}"); shot("guided-after-restart"); log("setupDone", data().get("setupDone"))


def parts():
    install("new", clean=True)
    set_date(T + " 10:00:00")
    b = lambda: fix.base(T); m = lambda: fix.month(T)
    for id, fn, st in (("J1", j1, m), ("J2a", j2, b), ("J2p", j2p, None), ("J3", j3, m), ("J5", j5, m), ("J6", j6, None), ("J4", j4, b), ("J7", j7, b), ("J8", j8, b), ("J9", guided, m)):
        part(id, fn, start=st)
        rotate(False)
