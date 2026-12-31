"""What was left: the phone's battery limits, a ready-made plan over a half-done workout, changing the workout half way, and Undo right after an activity."""
import time
import fix
from lib import *
from t_gate2 import begin, open_app, gated
from t_alarms import ALL, alarms, wait_for

MON, TUE = "2027-01-04", "2027-01-05"
CHROME = "com.android.chrome"


def W():
    return data()["workout"]


def service():
    return int(sh(f"dumpsys activity services {PKG} | grep -c 'ServiceRecord.*GateService'") or 0)


def half(n=2):
    """Workout A with n sets of the first exercise done."""
    d = fix.base(MON); a = d["workout"]["plans"][0]; a["warmup"] = False; l = a["lifts"][0]["id"]
    d["workout"]["progress"] = {"A": {"start": fix.ms(MON, 9, 50), "sets": {l: n}, "logs": {l: [{"reps": 8, "kg": 10.0}] * n}}}
    return d


# ---- battery limits

def three(tag, opened, must=True):
    """Does the gate come over Chrome? Not a must where Android itself stops it."""
    home(); time.sleep(3); open_app(CHROME); g = gated(8); note(f"{tag}-gate", g is not None if must else None, f"{opened}: gate {'after %s s' % g if g is not None else 'missing'}; service running {service()}; notifications {notifications()}")
    if g is None: shot(f"{tag}-no-gate")
    home()


def limits():
    begin(); time.sleep(3); three("T1-normal", "no limits")
    # Battery saver.
    sh("cmd battery unplug; cmd power set-mode 1"); time.sleep(8); log("battery saver", sh("settings get global low_power")); three("T1-saver", "battery saver on")
    set_date(TUE + " 08:58:20"); s, n = wait_for("breakfast", 100); log("a reminder isn't switched on here", s, n)
    sh("cmd power set-mode 0; cmd battery reset"); time.sleep(3)
    # App info, Battery, Restricted: Android's own version of putting an app to sleep.
    begin(); sh(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND ignore"); time.sleep(2); log("restricted:", sh(f"cmd appops get {PKG} RUN_ANY_IN_BACKGROUND")); time.sleep(6); three("T1-restricted", "battery use set to Restricted, FitTrack just used")
    time.sleep(70); three("T1-restricted-later", "a minute later Android stops FitTrack, which Today and Hard to ignore say", must=False)
    launch(3); shot("restricted-today"); log("FitTrack says", " | ".join(words())[:200]); settings("Hard to ignore"); shot("restricted-page"); dump("Hard to ignore while restricted"); note("T1-says", see("attery"), f"the page says something about the battery: {see('attery')}")
    three("T1-restricted-opened", "after opening FitTrack again")
    kill(); time.sleep(3); three("T1-restricted-killed", "after Android ended FitTrack")
    # Rest over and a reminder while restricted.
    d = fix.base(MON, **ALL); d["workout"]["plans"][0]["warmup"] = False; d["workout"]["plans"][0]["lifts"][0]["rest"] = 20; set_date(MON + " 10:00:00"); write_data(d); launch(3, fresh=True); tab("Workout"); tap("Log without timing", scroll=True); time.sleep(0.8); home(); s, n = wait_for("over", 60); note("T1-rest", s is not None and s < 40, f"restricted, a 20 s rest with FitTrack in the background: {'over after %s s' % s if s is not None else 'nothing came in 60 s'}; {n}")
    set_date(TUE + " 00:30:00"); launch(3, fresh=True); home(); time.sleep(65); set_date(TUE + " 08:59:20"); log("alarms", alarms()[:6]); s, n = wait_for("breakfast", 240); note("T1-reminder", s is not None, f"restricted, breakfast at 09:00: {'came %s s after its time' % max(0, s - 38) if s is not None else 'nothing in 4 minutes'}; {n}")
    sh(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND allow")
    # Deep sleep the way Android files away an app nobody uses.
    begin(); sh(f"am set-standby-bucket {PKG} restricted"); time.sleep(5); log("bucket", sh(f"am get-standby-bucket {PKG}")); three("T1-bucket", "filed under seldom used")


# ---- plans

def ready():
    menu("Plan"); time.sleep(1); tap("Ready-made plans", scroll=True); time.sleep(1); seen = []
    for k in ("Dumbbells", "Bodyweight", "Core"):
        if may_tap(k, wait=1): time.sleep(0.6); seen.append((k, [w for w in words() if len(w) > 3][:14]))
    log("plans per kind", seen); may_tap("Dumbbells", wait=1); time.sleep(0.5); shot("ready-plans"); before = W()
    b = next((t for t, c, bb, n in items(PKG) if t.startswith("Upper / Lower") or t.startswith("Push")), None); log("pick", b); tap(b); time.sleep(1); shot("ready-plan-box"); dump("a ready-made plan's box"); tap("Use this plan"); u = may_tap("Undo", wait=3); time.sleep(1.2); z = W(); shot("ready-plan-undone")
    note("F6-undo", u and [p["name"] for p in z["plans"]] == [p["name"] for p in before["plans"]] and z["progress"]["A"]["sets"] == before["progress"]["A"]["sets"], f"Undo at once ({u}): plans {[p['name'] for p in z['plans']]}, half-done sets {z['progress'].get('A', {}).get('sets')}, days {z['schedule']}")
    if not may_tap("Ready-made plans", scroll=True): menu("Plan"); time.sleep(1); tap("Ready-made plans", scroll=True)
    time.sleep(1); tap(b); time.sleep(1); tap("Use this plan"); time.sleep(6); shot("ready-plan-used"); a = W()
    note("F6-use", [p["name"] for p in a["plans"]] != [p["name"] for p in before["plans"]], f"used from the Plan page: {[(p['id'], p['name'], len(p['lifts'])) for p in a['plans']]}, days {a['schedule']}; half-done sets before {before['progress'].get('A', {}).get('sets')}, now {a['progress']}")


def ready_quick():
    """Use this plan, with nothing read from the screen in between: what shows in the next seconds, and Undo pressed where it stands."""
    for way in ("look", "press"):
        write_data(half()); launch(2.5, fresh=True); before = W(); menu("Plan"); time.sleep(1); tap("Ready-made plans", scroll=True); time.sleep(1); tap("Upper / Lower", scroll=True); time.sleep(1); b = find("Use this plan")[0]; t = time.time(); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        if way == "look":
            for k in range(6): shot(f"quick-{k}-{time.time() - t:.1f}s")
        else:
            time.sleep(1.3); shot("before-undo"); click(940, 2147); time.sleep(1.5); shot("after-undo"); z = W()
            note("F6-undo-quick", [p["name"] for p in z["plans"]] == [p["name"] for p in before["plans"]] and z["progress"]["A"]["sets"] == before["progress"]["A"]["sets"], f"Undo pressed 1.3 s after 'Use this plan': plans {[p['name'] for p in z['plans']]}, half-done sets {z['progress'].get('A', {}).get('sets')}, days {z['schedule']}")


def change():
    tab("Workout"); time.sleep(0.5); log(" | ".join(words())[:200]); a = W()["progress"].get("A", {}).get("sets")
    tap(" Change"); time.sleep(0.8); shot("change-box"); dump("Change"); tap("Workout B"); time.sleep(1.2); b = " | ".join(words())[:120]; k = W()["progress"].get("A", {}).get("sets")
    tap(" Change"); time.sleep(0.8); tap("Workout A"); time.sleep(1.2); c = " | ".join(words())[:120]; note("F7-half", W()["progress"].get("A", {}).get("sets") == a and "2 / 26" in c, f"A with {a} done, changed to B ({b}; A kept as {k}) and back: {c}")


def undo():
    tab("Today"); tap("Activity", scroll=True); time.sleep(1); b = next(t for t, c, x, n in items(PKG) if t.startswith("Log ") and "activity" not in t); tap(b); time.sleep(0.8); n = len((data()["days"].get(MON) or {}).get("act", [])); u = may_tap("Undo", wait=2); time.sleep(1); m = len((data()["days"].get(MON) or {}).get("act", [])); note("G1-undo-now", n == 1 and m == 0, f"'{b}' then Undo at once ({u}): {n} -> {m} activities")
    tab("Today"); tap("Activity", scroll=True); time.sleep(1); tap(b); time.sleep(1); tab("Workout"); up(); up(); tap("Walk", scroll=True); time.sleep(0.8); tap("Delete"); time.sleep(0.5); n = len((data()["days"].get(MON) or {}).get("act", [])); u = may_tap("Undo", wait=2); time.sleep(1); m = len((data()["days"].get(MON) or {}).get("act", [])); note("G1-delete-undo", n == 0 and m == 1, f"deleted, then Undo at once ({u}): {n} -> {m} activities")


def parts():
    install("new", clean=True); set_date(MON + " 10:00:00")
    for id, fn, st in (("T1", limits, None), ("F6r", ready, half), ("F6q", ready_quick, half), ("F7h", change, half), ("G1u", undo, lambda: fix.base(MON))): part(id, fn, start=st)
