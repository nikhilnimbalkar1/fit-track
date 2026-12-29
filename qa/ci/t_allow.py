"""The way round Android's restricted settings, step by step as a person does it.
args: home | back, how App info is left before FitTrack's Allow buttons are pressed again."""
import time
import lib
from lib import *
from t_gate import by_files, open_page, allow, ops, front, gated, open_app, SWITCHES


def app_info(tag):
    """App info by holding FitTrack's icon, then the three dots."""
    home(); time.sleep(1); sh("input swipe 540 1750 540 300 250"); time.sleep(2.5)
    if see("FitTrack", exact=True):
        tap("FitTrack", long=True); time.sleep(1); may_tap("App info", exact=False, wait=2); time.sleep(2.5)
    log("in front", front())
    m = may_tap("More options", wait=3) or may_tap("More", wait=1); time.sleep(1); shot(tag)
    item = see("Allow restricted settings", exact=False); log("three dots there:", m, "Allow restricted settings there:", item, " | ".join(words())[:300])
    return item


def switch(tag):
    if see("FitTrack", exact=True) and not any(see(w) for w in SWITCHES):
        may_tap("FitTrack"); time.sleep(2)
    for w in SWITCHES:
        if see(w, exact=False):
            tap(w, exact=False); time.sleep(2); break
    shot(tag); return see("denied access", exact=False)


def main(leave="home"):
    adb("uninstall", PKG); set_date("2027-01-04 10:00:00"); by_files(); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    launch(4); setup(); open_page(); flip("App gate"); time.sleep(1); tap("Apps"); time.sleep(3); tap("Calendar"); back(); time.sleep(1)
    # Is the menu item there before the grey switch was ever tapped?
    first = app_info("menu-before-trying"); note("P1-menu-first", None, f"App info before the grey switch was tapped: 'Allow restricted settings' in the menu: {first}"); back(); back(); back()
    if not first:
        open_page(); allow("Usage access", "try"); d = switch("try-switch"); log("Android's answer to the grey switch: denied", d); may_tap("OK", wait=1); back(); back()
        item = app_info("menu-after-trying"); note("P1-menu-second", item, f"after the grey switch was tapped once: 'Allow restricted settings' in the menu: {item}")
    may_tap("Allow restricted settings", exact=False, wait=2); time.sleep(2); shot("allowed"); log("ops", ops())
    if leave == "back":
        for _ in range(4):
            if "launcher" in front().lower(): break
            back(); time.sleep(0.8)
    else:
        home()
    time.sleep(1); open_page(); allow("Usage access", "usage"); app = see("Force stop", exact=True)
    note("P1-usage-page", not app, f"App info left by {leave}: Allow for Usage access opens {'App info again' if app else ' | '.join(words())[:120]}")
    if app:
        back(); time.sleep(1.2); log("one Back leads to", front()); shot("after-one-back")
        if PKG not in front(): open_page()
        elif not see("Usage access", exact=True): open_page()
        allow("Usage access", "usage-again"); app = see("Force stop", exact=True); note("P1-usage-page-2", not app, f"Back out of App info, then Allow once more: opens {'App info again' if app else ' | '.join(words())[:120]}")
    switch("usage-switch"); note("P1-usage", "allow" in ops()["GET_USAGE_STATS"].lower(), f"Usage access by hand: {ops()['GET_USAGE_STATS']}"); back(); time.sleep(1); back() if PKG not in front() else None
    open_page(); allow("Display over other apps", "over"); app = see("Force stop", exact=True); note("P1-over-page", not app, f"Allow for Display over other apps opens {'App info' if app else ' | '.join(words())[:120]}")
    switch("over-switch"); note("P1-over", "allow" in ops()["SYSTEM_ALERT_WINDOW"].lower(), f"Display over other apps by hand: {ops()['SYSTEM_ALERT_WINDOW']}")
    open_page(); shot("both-allowed"); home(); time.sleep(4); open_app("Calendar"); g = gated(10); note("P1-works", g is not None, f"everything allowed through the screen only: gate over Calendar after {g} s"); time.sleep(1); shot("the-gate")
