"""K, A3: each reminder at its time, what a tap opens, when it must stay quiet, and what's left after a restart, a new time zone and Doze."""
import re, time
import lib, fix
from lib import *

MON, TUE, SUN = "2027-01-04", "2027-01-05", "2027-01-10"
ALL = dict(remindMeals=True, remindWorkout=True, remindWater=True, remindWeigh=True, remindReport=True)


def alarms():
    """FitTrack's alarms: when each is due and how much later Android may deliver it."""
    out = sh("dumpsys alarm"); got = []
    for m in re.finditer(r"(RTC\S*|ELAPSED\S*) #\d+: Alarm\{(.*?)\n(.*?)(?=\n\s*(?:RTC|ELAPSED)\S* #|\n\s*\n)", out, re.S):
        if PKG not in m.group(2) + m.group(3)[:300]: continue
        when = re.search(r"origWhen=(\S+ \S+)", m.group(3)); win = re.search(r"window=(\S+)", m.group(3)); tag = re.search(r"tag=(\S+)", m.group(3))
        got.append(f"{when.group(1)[5:16] if when else '?'} window {win.group(1) if win else '?'} {tag.group(1).split('.')[-1] if tag else ''}")
    return got


def wait_for(word, limit=240):
    t0 = time.time()
    while time.time() - t0 < limit:
        n = [x for x in notifications() if word.lower() in x.lower()]
        if n: return round(time.time() - t0), n
        time.sleep(3)
    return None, notifications()


def due(id, day, hhmm, word, data_=None, want=True, tap_to=None, limit=200, since="00:30:00", **settings):
    """Puts the clock 40 s before the time and waits for the notification."""
    d = data_ or fix.base(day, **{**ALL, **settings}); d["settings"].update({**ALL, **settings})
    hh, mm = int(hhmm[:2]), int(hhmm[3:]); t = hh * 60 + mm - 1
    set_date(f"{day} {since}"); write_data(d); sh("cmd notification cancel_all 2>/dev/null; service call notification 1 >/dev/null"); launch(3, fresh=True); home()
    set_date(f"{day} {t // 60:02d}:{t % 60:02d}:20"); time.sleep(2); a = [x for x in alarms() if hhmm in x]
    s, n = wait_for(word, limit if want else 75)
    if want: note(id, s is not None, f"{word} at {hhmm}: " + (f"came {max(0, s - 38)} s after its time" if s is not None else f"didn't come in {limit} s") + f"; {n}; alarm {a}")
    else: note(id, s is None, f"{word} at {hhmm} when it isn't needed: " + ("stayed away" if s is None else f"came anyway: {n}"))
    if s is not None and tap_to:
        sh("cmd statusbar expand-notifications"); time.sleep(1.8); shot(f"{id}-shade"); ti = n[0].split("] ")[1].split(" / ")[0]
        if not may_tap(ti, exact=False, wait=3, pkg=None): log("couldn't tap", ti); sh("cmd statusbar collapse"); return
        time.sleep(3); shot(f"{id}-opened"); note(id + "-tap", see(tap_to, exact=False), f"a tap on '{ti}' opens: {' | '.join(words())[:200]}")
    home()


def k1a(): due("K1-breakfast", TUE, "09:00", "breakfast", tap_to="What did you eat")
def k1b(): due("K1-lunch", TUE, "13:30", "lunch", tap_to="What did you eat")
def k1c(): due("K1-dinner", TUE, "20:30", "dinner")
def k1d(): due("K1-workout", MON, "18:00", "Workout A", tap_to="Workout A")
def k1e(): due("K1-water", TUE, "12:00", "Water", tap_to="Water")
def k1f(): due("K1-weigh", MON, "07:30", "Weigh", data_={**fix.base(fix.add(MON, -1))}, tap_to="Today's weight")
def k1g(): due("K1-report", SUN, "20:00", "Your week", data_=fix.month(SUN, with_today=True), tap_to="Weekly report")


def k2():
    d = fix.month(TUE, 5, with_today=True); due("K2-lunch-logged", TUE, "13:30", "lunch", data_=d, want=False)
    d = fix.base(TUE); due("K2-rest-day", TUE, "18:00", "Workout", data_=d, want=False)
    d = fix.month(MON, 5, with_today=True); d["workout"].update(due=TUE, letter="B"); due("K2-workout-done", MON, "18:00", "Workout", data_=d, want=False)
    d = fix.base(TUE); d["days"] = {TUE: {"food": [], "act": [], "water": 8}}; due("K2-water-full", TUE, "12:00", "Water", data_=d, want=False)
    d = fix.base(MON); due("K2-weighed", MON, "07:30", "Weigh", data_=d, want=False)
    d = fix.base(TUE); d["days"] = {TUE: {"food": [{"id": 5, "name": "Big brunch", "kcal": 800, "p": 20, "c": 90, "f": 30, "meal": "breakfast", "t": fix.ms(TUE, 12)}], "act": [], "water": 0}}; due("K2-brunch", TUE, "13:30", "lunch", data_=d)


def single():
    """One reminder alone in the list: what a tap on it opens."""
    for word, day, hhmm, on, to in (("lunch", TUE, "13:30", "remindMeals", "What did you eat"), ("Water", TUE, "12:00", "remindWater", "What did you eat"), ("Workout A", MON, "18:00", "remindWorkout", "Start")):
        only = {k: k == on for k in ("remindMeals", "remindWater", "remindWorkout", "remindWeigh", "remindReport")}
        for i in range(200, 212): sh(f"service call notification 1 s16 {PKG} >/dev/null")
        due("K1-alone-" + word.split()[0].lower(), day, hhmm, word, tap_to=to, since=f"{int(hhmm[:2]) - 1}:59:30", **only); log("the tab in front:", which_tab())


def k_water():
    due("K1-water2", TUE, "14:00", "Water", remindMeals=False, remindWorkout=False, remindWeigh=False, remindReport=False); sh("cmd statusbar expand-notifications"); time.sleep(1.8); shot("water-shade")
    if not see("Drank a glass", pkg=None): sh("input swipe 540 700 540 1100 300"); time.sleep(0.8)
    r = may_tap("Drank a glass", wait=3, pkg=None); time.sleep(2); w = (data()["days"].get(TUE) or {}).get("water"); note("K1-drank", w == 1, f"Drank a glass ({'pressed' if r else 'button not found'}): water {w}, notifications left {notifications()}"); sh("cmd statusbar collapse")


def k3zone():
    d = fix.base(TUE, **ALL); set_date(f"{TUE} 08:00:00"); write_data(d); launch(3, fresh=True); home(); a = alarms()
    sh("cmd alarm set-timezone America/New_York"); time.sleep(3); b = alarms(); note("K3-zone", None, f"in Kolkata: {a}; after moving to New York ({sh('date')}): {b}"); sh("cmd alarm set-timezone Asia/Kolkata"); time.sleep(2)
    stop(); note("K3-stopped", None, f"after a force stop: {alarms()}")


def k3reboot():
    d = fix.base(MON, **ALL); set_date(f"{MON} 11:00:00"); write_data(d); launch(3, fresh=True); tab("Workout"); home(); a = alarms()
    adb("reboot"); adb("wait-for-device", timeout=300)
    for _ in range(100):
        if sh("getprop sys.boot_completed").strip() == "1": break
        time.sleep(2)
    time.sleep(12); adb("root"); time.sleep(3); adb("wait-for-device"); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); settle(60); connect(); calm(); b = alarms()
    note("K3-reboot", len(b) >= len(a) - 1 and len(b) > 3, f"alarms before the restart {a}; after it, without opening the app ({sh('date')}): {b}"); shot("after-reboot")


def k3doze():
    d = fix.base(TUE, **ALL); set_date(f"{TUE} 00:30:00"); write_data(d); launch(3, fresh=True); home(); sh("input keyevent KEYCODE_SLEEP; dumpsys battery unplug; dumpsys deviceidle enable"); time.sleep(2); log("doze:", sh("dumpsys deviceidle force-idle"))
    set_date(f"{TUE} 08:59:20"); s, n = wait_for("breakfast", 420); note("K3-doze", s is not None, f"breakfast at 9:00 with the phone in deep sleep (Doze): " + (f"came {s - 38} s after its time" if s is not None else "not in 7 minutes") + f"; {n}")
    sh("dumpsys deviceidle unforce; dumpsys battery reset; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); time.sleep(2)


def parts():
    install("2.6", clean=True)
    for id, fn in (("K1a", k1a), ("K1b", k1b), ("K1c", k1c), ("K1d", k1d), ("K1e", k1e), ("K1f", k1f), ("K1g", k1g), ("K2", k2), ("K1s", single), ("K1w", k_water), ("K3z", k3zone), ("K3d", k3doze), ("K3r", k3reboot)):
        part(id, fn)
