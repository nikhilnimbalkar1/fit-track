"""New version: the Food page. The button that covered the water, correcting a logged food, barcode that gives up, older days, names after removing a part, plate widths."""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def day(x=T): return data()["days"].get(x) or {}
def foods(x=T): return [(f["name"], f["kcal"], f["meal"]) for f in day(x).get("food", [])]


def button():
    """Log food and the + for water, on a phone's screen and further down."""
    tab("Food"); shot("food"); dump("Food"); b = find("Log food"); w = find("More water"); w = w or (up(500), find("More water"))[1]; b = find("Log food"); ok = bool(b and w) and (b[0][1] >= w[0][3] or b[0][3] <= w[0][1] or b[0][0] >= w[0][2] or b[0][2] <= w[0][0]); note("N37", ok, f"Log food at {b and b[0]} has its name; + for water at {w and w[0]}: {'apart' if ok else 'one over the other'}")
    w0 = day().get("water", 0); tap("More water"); time.sleep(0.8); note("N37-water", day().get("water", 0) == w0 + 1 and not see("What did you eat?"), f"a tap on + adds a glass: {w0} -> {day().get('water', 0)}"); up(); up(); time.sleep(0.6); shot("food-bottom"); dump("Food, the bottom"); note("N37-bottom", bool(find("Log food")), "Log food is there at the end of the page too")


def correct():
    write_data(fix.month(T, 3, with_today=True)); launch(3, fresh=True); tab("Food"); f = foods()[1]; tap(f[0], scroll=True); time.sleep(1); shot("logged-food"); dump("a logged food")
    for _ in range(2): may_tap("More of it", wait=1.5)
    time.sleep(0.4); shot("more-of-it"); tap("Dinner"); time.sleep(0.4); tap("Save", scroll=True); time.sleep(1.2); a = [x for x in foods() if x[0] == f[0]]; shot("corrected"); note("N38", a and a[0][1] != f[1] and a[0][2] == "dinner", f"{f} becomes {a}")
    tap(f[0], scroll=True); time.sleep(1); fs = texts(); log("fields", fs); i = next((i for i, x in enumerate(fs) if x.isdigit()), None)
    if i is not None: fill(i, "345"); keyboard_away(); tap("Save", scroll=True); time.sleep(1); note("N38-typed", any(x[1] == 345 for x in foods()), f"kcal typed as 345: {foods()}")
    tap(f[0], scroll=True); time.sleep(0.8); (may_tap("Delete", wait=2, scroll=True)); time.sleep(1); n = len(foods()); u = may_tap("Undo", wait=2); time.sleep(1); note("N38-delete", len(foods()) == n + 1, f"Delete, then Undo {u}: {n} -> {len(foods())}")


def barcode():
    tab("Food"); tap("Log food"); time.sleep(1); tap("Barcode"); t0 = time.time(); said = None
    while time.time() - t0 < 60 and not said:
        time.sleep(1.5); ws = words(None); said = next((w for w in ws if "scanner" in w.lower() or "barcode" in w.lower() and w != "Barcode"), None)
        if "Working" in " | ".join(ws): said = None
    shot("barcode"); note("N39", said is not None, f"Barcode with the scanner not on the phone: after {time.time() - t0:.0f} s it says {said!r}; {' | '.join(words())[-220:]}")


def older():
    """A day three months ago, through the calendar."""
    d = fix.month(T, 100); write_data(d); launch(3, fresh=True); tab("Food"); tap("Choose a day"); time.sleep(1)
    for _ in range(3): may_tap("Change to previous month", wait=1.5) or may_tap("Previous month", wait=1); time.sleep(0.4)
    shot("calendar"); dump("calendar, three months back"); c = next((b for t, c, b, n in items(PKG) if "October 14, 2026" in c or "October 14, 2026" in t), None) or next((b for t, c, b, n in items(PKG) if t == "14"), None)
    if c: click((c[0] + c[2]) // 2, (c[1] + c[3]) // 2); time.sleep(0.5)
    (may_tap("Open", wait=1.5) or may_tap("OK", wait=1)); time.sleep(1.2); shot("october"); ws = " | ".join(words()); note("N40", "Oct" in ws, f"14 October opened from the calendar: {ws[:260]}")


def taken_out():
    tab("Food"); tap("Log food"); time.sleep(1); fill(0, "2 rotis, dal, curd"); keyboard_away(); tap("Add from the food list", exact=False); time.sleep(1); shot("estimate"); r = next((c for t, c, b, n in items(PKG) if c.startswith("Remove") and "url" in c.lower() or c.startswith("Remove") and "urd" in c), None); log("remove", r)
    if r: tap(r, scroll=True); time.sleep(0.6)
    tap("Log it", scroll=True); time.sleep(1.2); f = foods(); note("N41", f and "urd" not in f[-1][0], f"curd taken out of '2 rotis, dal, curd': logged as {f}")


def plate():
    settings("Food and water"); up(700); shot("dish-widths"); fs = texts(); log("fields", fs)
    for v, ok in (("99", False), ("4", False), ("28", True)):
        fill(0, v); keyboard_away(); tap("Tawa" if see("Tawa") else "Dish widths"); time.sleep(0.8); note("N42", see("5 to 60 cm") is (not ok), f"a plate of {v} cm: says '5 to 60 cm' {see('5 to 60 cm')}, saved {data()['settings']['dishes'].get('plateCm')}")
        if v == "99": shot("plate-99")


def camera():
    """Camera, gallery and voice still work."""
    from t_stress import camera as c
    tab("Food"); tap("Log food"); time.sleep(1); tap("Camera"); time.sleep(4); shot("camera")
    for w in ("NEXT", "Next", "ALLOW", "While using the app"): may_tap(w, wait=1, pkg=None, exact=False)
    for w in ("Shutter", "Take photo"):
        if may_tap(w, wait=2, pkg=None, exact=False): break
    else: sh("input keyevent KEYCODE_CAMERA")
    time.sleep(3)
    for w in ("Done", "OK", "Confirm"):
        if may_tap(w, wait=1.5, pkg=None, exact=False): break
    time.sleep(3); shot("photo-in-sheet"); note("N6-photo", see("Estimate", exact=False), "after taking a photo: " + " | ".join(words())[:300]); rotate(); time.sleep(1); shot("photo-sideways"); rotate(False); time.sleep(1); note("N6-photo-turned", see("Remove photo", exact=False) or see("Estimate", exact=False), "the photo after turning: " + " | ".join(words())[:200]); shot("photo-turned-back")


def parts():
    install("new", clean=True); set_date(T + " 13:00:00"); b = lambda: fix.base(T)
    for id, fn, st in (("N37", button, b), ("N38", correct, None), ("N39", barcode, b), ("N40", older, None), ("N41", taken_out, b), ("N42", plate, b), ("N6p", camera, b)):
        part(id, fn, start=st); rotate(False)
