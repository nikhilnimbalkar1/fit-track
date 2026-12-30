"""The widgets' looks and buttons after the redesign: sizes, dark, black, large text, long names, double taps. args: food, next or water."""
import time
import lib, fix, t_widgets
from lib import *
from t_widget import placed, place
from t_widgets import NAME, W, box, give, press, redraw, resize, show, sizes, looks, two, midnight, food, water

MON = "2027-01-04"


def ws(): return " | ".join(words(None))


def prog(): return W()["progress"].get("A") or {}


def nexte():
    d = fix.base(MON)
    for p in d["workout"]["plans"]: p["warmup"] = False
    give(d, "next-start"); press("Done"); show("next-after-done"); s = ws(); p = prog()
    note("N60-rest", (p.get("sets") or {}).get("gs") == 1 and "Rest until" in s, f"Done: sets {p.get('sets')}, rest until {W().get('restEnd')}; it says {s[-220:]}")
    press("Done", twice=True); p = prog(); redraw(); show("next-done-twice"); note("N25-widget", (p.get("sets") or {}).get("gs") == 2, f"Done tapped twice quickly: {p.get('sets')}")
    for _ in range(4):
        if (prog().get("sets") or {}).get("gs", 0) >= 4: break
        press("Done"); time.sleep(1.5)
    p = prog(); redraw(); show("next-held"); s = ws(); note("N61-hold", W().get("restEnd") is None and "Start" in s, f"after the exercise's last set: sets {p.get('sets')}, hold {p.get('hold')}, rest {W().get('restEnd')}, it says {s[-220:]}")
    press("Start"); show("next-started"); log("after Start:", prog().get("hold")); press("Skip"); p = prog(); show("next-skip"); note("M2-skip", bool(p.get("skipped")), f"Skip: skipped {p.get('skipped')}, a rest {W().get('restEnd')}")
    d = fix.base(MON); give(d, "next-warmup"); press("Done"); show("next-warmup-2"); note("M2-warmup", len(prog().get("warm") or []) == 1, f"warm-up moves done: {prog().get('warm')}")
    d = fix.base(MON); a = d["workout"]["plans"][0]; a["warmup"] = False; a["finisher"] = None; a["lifts"] = a["lifts"][:1]; a["lifts"][0]["sets"] = 1; a["lifts"][0]["name"] = "Single-arm dumbbell overhead triceps extension with a pause"
    give(d, "next-long"); press("Done"); redraw(); show("next-all-done"); press("Finish workout"); redraw(); show("next-finished"); s = ws()
    note("M2-finish", len(W()["sessions"]) == 1 and "Done today" in s, f"Finish workout on the widget: {[(x['minutes'], x['sets']) for x in W()['sessions']]}, then it says {s[-200:]}")
    d = fix.base("2027-01-05"); set_date("2027-01-05 10:00:00"); give(d, "next-rest-day"); set_date(MON + " 10:00:00"); d = fix.base(MON); d["workout"]["plans"] = []; d["workout"]["schedule"] = {}; give(d, "next-no-workouts")
    # A rest that ends: the words go back to the workout's name by themselves.
    d = fix.base(MON); [p.update(warmup=False) for p in d["workout"]["plans"]]; now = fix.ms(MON, 10) + 60_000; set_date(MON + " 10:00:50"); give(d); press("Done"); end = W().get("restEnd"); left = (end or 0) / 1000 - int(sh("date +%s")); log("rest left:", left); time.sleep(max(0, left) + 20); home(); show("next-rest-over"); s = ws(); note("N61-rest-over", "Rest until" not in s, f"20 s after the rest ended, untouched: {s[-200:]}")


def main(kind="next"):
    install("new", clean=True); set_date(MON + " 10:00:00"); write_data(fix.base(MON)); launch(3)
    place(NAME[kind], first=True); log(placed())
    if kind == "next": shot("next-placed")
    for id, fn in ((f"M2-{kind}", {"food": food, "next": nexte, "water": water}[kind]), ("M3", midnight), ("M1-looks", looks), ("M1-sizes", lambda: sizes(kind)), ("M4", lambda: two(kind))):
        fn.__name__ = id; part(id, fn)
