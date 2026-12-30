"""New version: reminders on the minute, no pile, the right page on a tap, notifications allowed again, and the lock screen card."""
import re, time
import lib, fix
from lib import *
from t_alarms import ALL, MON, TUE, alarms, wait_for

SUN = "2027-01-10"


def ids():
    """FitTrack's notifications now, by number."""
    out = sh("dumpsys notification --noredact"); return sorted({int(x) for x in re.findall(rf"NotificationRecord\(\S+ pkg={PKG} \S+ id=(\d+)", out)})


def day_through():
    """A Tuesday from morning to evening, with nothing logged: how many are in the shade at each time, and how late they came."""
    d = fix.base(TUE, **ALL); set_date(f"{TUE} 00:30:00"); write_data(d); sh("service call notification 1 >/dev/null"); launch(3, fresh=True); home(); late, seen = [], []
    for hhmm, word in (("09:00", "breakfast"), ("12:00", "Water"), ("13:30", "lunch"), ("14:00", "Water"), ("20:30", "dinner")):
        hh, mm = int(hhmm[:2]), int(hhmm[3:]); t = hh * 60 + mm - 1; set_date(f"{TUE} {t // 60:02d}:{t % 60:02d}:40"); s, n = wait_for(word, 150); late.append(f"{hhmm} {word} " + (f"{max(0, s - 18)} s" if s is not None else "NOT AT ALL")); time.sleep(3); seen.append(len(notifications())); log(hhmm, notifications(), ids())
    sh("cmd statusbar expand-notifications"); time.sleep(1.8); shot("evening-shade"); dump("the shade in the evening", None); note("N49", not any("NOT" in x for x in late) and all(int(x.split()[-2]) <= 25 for x in late), f"how late each came: {late}"); note("N48-pile", max(seen) <= 4, f"in the shade after each: {seen}; at the end {notifications()}")
    r = may_tap("2 reminders", wait=2, pkg=None) or may_tap("reminders", exact=False, wait=1, pkg=None); time.sleep(2.5); shot("pile-tapped"); note("N48-tap", None, f"the pile's line tapped ({r}): {' | '.join(words())[:200]}"); sh("cmd statusbar collapse"); home()


def alone():
    """One reminder alone: what a tap opens."""
    for word, day, hhmm, on, to in (("Water", TUE, "12:00", "remindWater", "Water"), ("lunch", TUE, "13:30", "remindMeals", "What did you eat"), ("Workout A", MON, "18:00", "remindWorkout", "Workout A"), ("Weigh", SUN if False else MON, "07:30", "remindWeigh", "Weight, kg")):
        only = {k: k == on for k in ("remindMeals", "remindWater", "remindWorkout", "remindWeigh", "remindReport")}; d = fix.base(day if on != "remindWeigh" else fix.add(MON, -1), **only); set_date(f"{day} 05:00:00"); write_data(d); sh("service call notification 1 >/dev/null"); launch(3, fresh=True); home()
        hh, mm = int(hhmm[:2]), int(hhmm[3:]); t = hh * 60 + mm - 1; set_date(f"{day} {t // 60:02d}:{t % 60:02d}:40"); s, n = wait_for(word, 150); sh("cmd statusbar expand-notifications"); time.sleep(1.8)
        ti = n[0].split("] ")[1].split(" / ")[0] if n else word; r = may_tap(ti, exact=False, wait=3, pkg=None); time.sleep(3); shot("tap-" + word.split()[0].lower()); what = " | ".join(words())[:220]; note("N48-" + word.split()[0].lower(), r and (see(to) if word != "Water" else see("More water") and not see("What did you eat?")), f"a tap on '{ti}' opens {which_tab()}: {what}"); home()


def refused():
    """Notifications refused twice, then allowed in the phone's settings."""
    sh(f"pm revoke {PKG} android.permission.POST_NOTIFICATIONS; pm clear-permission-flags {PKG} android.permission.POST_NOTIFICATIONS user-set user-fixed"); write_data(fix.base(MON)); launch(3, fresh=True); settings("Notifications"); shot("off"); dump("Notifications are off")
    for i in range(3):
        r = may_tap("Allow notifications", wait=2); time.sleep(1.8); asked = see("Don’t allow") or see("Don't allow"); f = sh("dumpsys activity activities | grep -m1 topResumedActivity").split(" u0 ")[-1]; shot(f"allow-{i + 1}"); log(f"press {i + 1}: asked {asked}, in front {f}")
        if asked: may_tap("Don’t allow", wait=1) or may_tap("Don't allow", wait=1); time.sleep(0.8)
        elif PKG not in f or "settings" in f.lower(): break
    note("N47-settings", "ettings" in f, f"after two refusals the button opens the phone's settings: {f}"); shot("phone-settings"); may_tap("All FitTrack notifications", wait=2) or may_tap("FitTrack", wait=1); time.sleep(1); back(); time.sleep(1.5); launch(1.5) if PKG not in sh("dumpsys activity activities | grep -m1 topResumedActivity") else None; ok = "granted=true" in sh(f"dumpsys package {PKG} | grep 'POST_NOTIFICATIONS: granted'"); shot("back"); note("N47", ok and not see("Notifications are off"), f"allowed there ({ok}), back in FitTrack it still says off: {see('Notifications are off')}"); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")


def lock():
    """The card on Android's own lock screen: under the clock or not, and the new day right after midnight."""
    from t_lock import lock_shot
    sh("locksettings set-disabled false; svc power stayon false"); set_date(MON + " 10:00:00"); write_data(fix.month(MON, 10)); launch(3, fresh=True); settings("Hard to ignore"); flip("Status on lock screen"); time.sleep(0.8); shot("lock-ask"); tap("Replace"); time.sleep(5); home(); lock_shot("lock-on"); launch(2); tab("Food"); may_tap("More water", wait=2); time.sleep(0.5); home(); time.sleep(4); lock_shot("lock-water")
    set_date(f"{MON} 23:59:30"); time.sleep(3); lock_shot("lock-2359"); time.sleep(45); log(sh("date")); lock_shot("lock-0000"); time.sleep(60); lock_shot("lock-0001"); note("N52", None, "see lock-on.jpg"); note("N53", None, "see lock-0000.jpg, taken about 20 s after midnight"); launch(2); settings("Hard to ignore"); flip("Status on lock screen"); time.sleep(3); home(); lock_shot("lock-off")


def doze():
    from t_alarms import k3doze, k3reboot, k3zone
    part("K3d", k3doze); part("K3r", k3reboot); part("K3z", k3zone)


def parts():
    install("new", clean=True)
    for id, fn in (("N48a", day_through), ("N48b", alone), ("N47", refused), ("N52", lock), ("K3", doze)): part(id, fn)
