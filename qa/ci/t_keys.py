"""Every page with text fields: is the field that is tapped still in sight once the keyboard is up?"""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def key_top():
    ys = [bounds(n)[1] for n in tree().iter("node") if "inputmethod" in n.get("package", "") and bounds(n)[3] > bounds(n)[1]]
    return min(ys) if ys else None


def label_of(b, seen):
    """The words in or right above a field."""
    near = [(t or c) for t, c, x, n in items(PKG) if x[0] >= b[0] - 20 and x[2] <= b[2] + 20 and b[1] - 40 <= x[1] <= b[3] and (t or c)]
    return " ".join(near)[:40] or "no name"


def fields_on(page):
    """Taps each field where it is on the page, as a person would, and looks where it is once the keyboard is up."""
    out, done, bad = [], set(), 0
    top()
    for turn in range(7):
        here = [b for b, n in fields() if b[1] > 250 and b[3] < 2080]
        for b in here:
            name = label_of(b, done); k = (name, b[0])
            if k in done: continue
            done.add(k); click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); time.sleep(1.6)
            y = key_top(); f = next((bounds(n) for n in tree().iter("node") if n.get("class") == "android.widget.EditText" and n.get("focused") == "true"), None)
            if y is None: out.append(f"{name}: no keyboard came")
            # The keyboard's own nodes begin a little above what it draws.
            elif f is None or f[3] > y + 30: bad += 1; out.append(f"{name}: tapped at {b[1]}-{b[3]}, HIDDEN behind the keyboard, which starts at {y}" + (f" (field now {f[1]}-{f[3]})" if f else "")); shot("hidden-" + re.sub(r"\W+", "-", page) + f"-{bad}") if bad < 3 else None
            else: out.append(f"{name}: tapped at {b[1]}, in sight at {f[1]}-{f[3]}, keyboard from {y}")
            keyboard_away(); time.sleep(0.5)
            if [x for x, n in fields() if x[1] > 250 and x[3] < 2080] != here: break
        before = words(); up(500)
        if words() == before: break
    note(f"O13-{page}", bad == 0, f"{page}: {bad} of {len(out)} fields hidden by the keyboard. " + "; ".join(out)); return bad


def goals():
    menu("Profile"); tap("Edit profile"); time.sleep(1); fields_on("Goals")


def act():
    tab("Today"); top(); tap("Activity", scroll=True); time.sleep(1); tap("Gym"); time.sleep(0.6); up()
    for _ in range(2): tap("Add exercise", exact=False, scroll=True); time.sleep(0.5)
    fields_on("Log activity")
    top(); tap("Edit", scroll=True); time.sleep(1.6); y = key_top(); f = fields(); shot("own-kcal-keyboard")
    note("O13-kcal", bool(y and f) and f[0][0][3] <= y + 30, f"Edit next to the kcal burned: the keyboard starts at {y}, fields in sight {[b for b, n in f]}")


def describe():
    """Offered only with a Gemini key; a made-up one is enough to see the field."""
    tab("Today"); top(); tap("Activity", scroll=True); time.sleep(1); tap("Gym"); time.sleep(0.6); keyboard_away()
    tap("Describe it", scroll=True); time.sleep(1); keyboard_away(); fields_on("Describe it")


def ai():
    settings("AI assistant"); fields_on("AI assistant")


def food():
    settings("Food and water"); fields_on("Food and water")


def prog():
    tab("Progress"); fields_on("Progress, weigh-in")


def main(*parts):
    lib.only = parts
    install("new", clean=True); set_date(T + " 09:30:00"); b = lambda: fix.month(T, 30)
    for id, fn in (("O13a", goals), ("O13b", act), ("O13c", ai), ("O13d", food), ("O13e", prog)): part(id, fn, b)
    part("O13f", describe, lambda: dict(b(), apiKey="made-up"))
    crashes("with the keyboard")
