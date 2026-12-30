"""The app gate in the new version. args: unlock (installed like a downloaded file, allowed through the screen only) | stops (a permission or the battery limit) | slips (apps that open a second screen)"""
import re, time
import lib, fix
from lib import *
from t_gate import by_files, front, gated, open_app, ops, SWITCHES

MON = "2027-01-04"


def page():
    """Settings, Hard to ignore, from wherever the app comes back."""
    launch(2.5)
    for _ in range(8):
        # The three steps push the rest of the page down, so its first switch is what to look for.
        if (see("App gate", exact=True) or see("Status on lock screen", exact=True)) and not see("Appearance", exact=True) and "GateActivity" not in front(): return
        if see("Appearance", exact=True) and see("Hard to ignore", exact=True): tap("Hard to ignore"); time.sleep(1)
        elif see("Open menu", exact=True): tap("Open menu"); tap("Settings"); time.sleep(1)
        else:
            back()
            if PKG not in front(): launch(2)
    raise RuntimeError("couldn't get to Hard to ignore: " + " | ".join(words()))


def allowed():
    """Which of the three rows have their tick."""
    its = items(PKG); out = {}
    for title in ("Usage access", "Display over other apps", "Always run in background"):
        row = next((b for t, c, b, n in its if t == title), None)
        if not row: out[title] = None; continue
        same = [t or c for t, c, b, n in its if abs((b[1] + b[3]) / 2 - (row[1] + row[3]) / 2) < 90 and (t or c) in ("Allow", "Allowed")]
        out[title] = same[0] if same else "?"
    return out


def allow(title):
    for n in range(4):
        # Clear of the bottom edge, where a tap belongs to the phone's own gestures.
        its = items(PKG); row = next((b for t, c, b, n in its if t == title), None)
        if (row and row[3] < 2050) or n == 3: break
        up(500)
    b = next(b for t, c, b, n in its if t == "Allow" and abs((b[1] + b[3]) / 2 - (row[1] + row[3]) / 2) < 90)
    click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(2.5)


def switch(tag):
    """Android's own page: FitTrack in the list if there is one, then its switch."""
    if see("FitTrack", exact=True) and not any(see(w) for w in SWITCHES): may_tap("FitTrack"); time.sleep(2)
    for w in SWITCHES:
        if see(w): tap(w, exact=False); time.sleep(2); break
    shot(tag); dump(tag)
    return see("denied access")


def leave():
    """Back to FitTrack the way a person goes: Back until it's in front."""
    for _ in range(5):
        if PKG in front(): return
        back(); time.sleep(0.8)
    launch(2)


def unlock():
    adb("uninstall", PKG); set_date(MON + " 10:00:00"); by_files(); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    write_data(fix.base(MON)); launch(4); page(); shot("page-off"); flip("App gate"); time.sleep(1.5); shot("page-on"); dump("gate on")
    api = int(sh("getprop ro.build.version.sdk")); card = see("Android locks these at first")
    note("G1-card", card == (api >= 35), f"API {api}, installed from a downloaded file: the three steps {'show' if card else 'do not show'}")
    tap("Apps"); time.sleep(3); shot("apps"); tap("Calendar"); may_tap("Chrome"); back(); time.sleep(1)
    if card:
        tap("Open step 1"); time.sleep(2.5); shot("step-1"); d = switch("step-1-switch"); note("G1-step1", d, f"step 1 opens the page with the grey switch, and tapping it says 'denied': {d}")
        may_tap("OK", wait=1.5) or may_tap("Close", wait=1); leave(); time.sleep(1); shot("after-step-1")
        tap("Open step 2"); time.sleep(2.5); shot("step-2"); info = see("Force stop", exact=True)
        m = may_tap("More options", wait=3) or may_tap("More", wait=1); time.sleep(1); shot("step-2-menu"); item = see("Allow restricted settings")
        note("G1-step2", info and item, f"step 2 opens App info {info}; the three dots have 'Allow restricted settings' {item}")
        may_tap("Allow restricted settings", exact=False, wait=2); time.sleep(2); shot("step-2-allowed"); log(ops()); leave(); time.sleep(1.5); shot("after-step-2")
        note("G1-card-gone", None, f"back in FitTrack the card {'is still there' if see('Android locks these at first') else 'is gone'}: {allowed()}")
    for title, op in (("Usage access", "GET_USAGE_STATS"), ("Display over other apps", "SYSTEM_ALERT_WINDOW")):
        tag = title.split()[0].lower()
        for go in range(2):
            page(); allow(title); shot(f"{tag}-page-{go + 1}")
            if see("Force stop", exact=True): log(title, "opened App info again"); leave(); continue
            switch(f"{tag}-switch"); leave()
            if "allow" in ops()[op].lower(): break
        page(); a = allowed(); note("G1-" + tag, a[title] == "Allowed", f"{title} given by hand: the page says {a}")
    page()
    if allowed()["Always run in background"] == "Allow":
        allow("Always run in background"); shot("battery-question"); dump("battery question"); may_tap("Allow", wait=2, pkg="com.android.settings") or may_tap("Allow", wait=2); time.sleep(1.5); leave(); page()
    a = allowed(); shot("page-all"); note("G1-all", all(v == "Allowed" for v in a.values()), f"all three given through the screen only: {a}")
    home(); time.sleep(4); open_app("Calendar"); g = gated(10); time.sleep(1.5); shot("the-gate"); note("G1-gate", g is not None, f"gate over Calendar after {g} s: {' | '.join(words())[:200]}")


def begin(**more):
    from t_gate2 import begin as b
    return b(change=lambda d: d["settings"].update(**more))


def stops():
    """The gate can't do its work: FitTrack says so, and its button leads to the page that puts it right."""
    install("new", clean=True); a = begin(); c = a["Settings"]
    from t_gate2 import open_app as go
    home(); time.sleep(3); go(c); note("G2-works", gated() is not None, "the gate works to begin with")
    back(); sh(f"cmd appops set {PKG} SYSTEM_ALERT_WINDOW ignore"); time.sleep(4); ns = notifications(); note("G2-told", any("App gate isn't working" in str(x) for x in ns), f"with FitTrack closed the phone says {ns}"); launch(3); tab("Today"); top(); shot("permission-off"); said = see("App gate isn't working") and see("A permission is off."); note("G2-permission", said, f"Display over other apps switched off: Today says {' | '.join(words())[:240]}")
    may_tap("Fix", wait=2); time.sleep(1.5); shot("permission-fix"); note("G2-permission-fix", see("Usage access", exact=True), f"Fix opens {' | '.join(words())[:200]}; {allowed()}")
    sh(f"cmd appops set {PKG} SYSTEM_ALERT_WINDOW allow"); home(); time.sleep(1); launch(3); note("G2-permission-back", not see("App gate isn't working"), "given again: the message is gone"); home(); time.sleep(3); go(c); note("G2-back", gated() is not None, "and the gate shows again"); back()
    # Battery use set to Restricted.
    sh(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND ignore"); launch(3); tab("Today"); top(); shot("battery-off"); note("G2-battery", see("Battery use is restricted."), f"battery use Restricted: Today says {' | '.join(words())[:240]}")
    may_tap("Fix", wait=2); time.sleep(1.5); shot("battery-fix"); a2 = allowed(); note("G2-battery-page", a2["Always run in background"] == "Allow", f"the page says {a2}")
    try: allow("Always run in background"); time.sleep(1); shot("battery-page"); dump("battery page"); log("in front", front())
    except StopIteration: log("no Allow for the battery")
    leave(); sh(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND allow"); launch(2)


def slips():
    from t_gate2 import late
    install("new", clean=True); late()


def main(what="unlock"):
    {"unlock": unlock, "stops": stops, "slips": slips}[what](); crashes("in " + what)
