"""A: how fast the app opens, what a restart of the phone or a reinstall does, and where the app opens again."""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def cold(n=5):
    ts = []
    for _ in range(n):
        stop(); time.sleep(1.5); out = sh(f"am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {PKG}/.MainActivity"); m = re.search(r"TotalTime: (\d+)", out); ts.append(int(m.group(1)) if m else -1); time.sleep(1.5)
    return ts


def a1():
    adb("uninstall", PKG); install("2.6", notify=False); set_date(T + " 09:00:00"); out = launch(4); m = re.search(r"TotalTime: (\d+)", out); shot("first-start"); note("A1-first", see("Let's go"), f"first start after installing: {m and m.group(1)} ms, {' | '.join(words())[:120]}; asks for nothing yet: {not see('Allow')}")
    write_data(fix.base(T)); note("A1-empty", None, f"opening with no history, five times: {cold()} ms")
    write_data(fix.month(T, 365)); size = sh(f"stat -c %s {DATA}"); note("A1-year", None, f"opening with a year of history ({int(size) // 1024} KB), five times: {cold()} ms"); time.sleep(2); shot("year-today")
    home(); time.sleep(1); out = launch(0.5); note("A1-warm", None, f"back from the home screen: {re.search(r'TotalTime: ([0-9]+)', out) and re.search(r'TotalTime: ([0-9]+)', out).group(1)} ms")


def a3():
    write_data(fix.month(T, 14)); launch(3); tab("Food"); fab(); fill(0, "Lunch 650 kcal"); keyboard_away(); tap("Log it", scroll=True); time.sleep(0.6); before = data()
    adb("reboot"); adb("wait-for-device", timeout=300)
    for _ in range(100):
        if sh("getprop sys.boot_completed").strip() == "1": break
        time.sleep(2)
    time.sleep(25); adb("root"); time.sleep(3); adb("wait-for-device"); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); settle(60); connect(); calm(); set_date(T + " 13:00:00"); launch(4); after = data()
    note("A3-reboot", after["days"] == before["days"] and after["workout"] == before["workout"], f"after restarting the phone: food and workouts the same {after['days'] == before['days']}, {after['workout'] == before['workout']}; opens on {which_tab()}"); shot("after-restart")
    # Power lost in the middle of saving: a change and a cut at the same moment, several times.
    lost = []
    for i in range(6):
        tab("Food"); tap("More water", scroll=True, quiet=True); sh(f"kill -9 $(pidof {PKG})"); time.sleep(0.8); w = (data() or {}).get("days", {}).get(T, {}).get("water"); lost.append(w); launch(2.5)
    note("A3-cut", None, f"process ended right after a tap on + for water, six times: water saved as {lost}")


def a4():
    adb("uninstall", PKG); install("2.6", notify=False); launch(4); note("A4", see("Let's go"), f"after uninstalling and installing again: {' | '.join(words())[:100]}"); log(sh(f"dumpsys package {PKG} | grep -iE 'allowBackup|flags=' | head -3"))


def parts():
    install("2.6", clean=True)
    for id, fn in (("A1", a1), ("A3", a3), ("A4", a4)): part(id, fn)
