"""Fixed in 2.7: the guided setup's way out, going on where it was, the plan that fits what you train with, today's weight; fields above the keyboard; About; taps that count once."""
import re, time
import lib, fix
from lib import *

T = "2027-01-04"


def fresh():
    sh(f"pm clear {PKG}"); time.sleep(1); launch(4); sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")


def labelled():
    """Each text field with the label it carries."""
    return [((next((x.get("text") for x in n.iter("node") if x is not n and x.get("text")), None) or n.get("hint") or n.get("content-desc") or "?"), n.get("text", "")) for b, n in fields()]


def person(name="Test Person", height="175", sex="Male", age=None):
    log("fields:", labelled()); fill(0, name); keyboard_away(); tap(sex); fs = len(fields())
    # Name, age, height, in the order they're on the page.
    fill(1, age or "30"); fill(2, height); keyboard_away()


def first():
    """Closed halfway through the first setup, it goes on there."""
    fresh(); shot("welcome"); dump("welcome"); note("N56-restore", see("Restore a backup"), "the first page offers Restore a backup"); tap("Let's go"); time.sleep(1); shot("setup-1"); dump("step 1"); person(); tap("Next"); time.sleep(1); shot("setup-2"); dump("step 2"); fill(0, "82"); fill(1, "75"); keyboard_away(); tap("Next"); time.sleep(1); shot("setup-3"); dump("step 3"); at = next((w for w in words() if re.search(r"\d of 7", w)), "?")
    stop(); launch(3.5); time.sleep(0.6); now = next((w for w in words() if re.search(r"\d of 7", w)), "?"); shot("setup-goes-on"); note("N58", now == at != "?", f"FitTrack closed at {at}: it opens at {now}: {' | '.join(words())[:160]}")


def bodyweight():
    for kit in ("Bodyweight", "Core"):
        fresh(); tap("Let's go"); time.sleep(0.8); person(); tap("Next"); time.sleep(0.8); fill(0, "82"); fill(1, "75"); keyboard_away(); tap("Next"); time.sleep(0.8); tap(kit, scroll=True); time.sleep(0.6); shot(f"kit-{kit}"); dump(f"{kit} chosen")
        for _ in range(7):
            if see("Start using FitTrack"): break
            (may_tap("Next", wait=2) or may_tap("Skip", wait=1)); time.sleep(0.7)
        shot(f"set-{kit}"); tap("Start using FitTrack"); time.sleep(2.5); w = data()["workout"]; eq = [l["name"] for p in w["plans"] for l in p["lifts"]][:8]; note("N56", not any("umbbell" in x or "press" in x.lower() and "bench" in x.lower() for x in eq), f"{kit} chosen and nothing else: {[p['name'] for p in w['plans']]} with {eq}")


def out():
    """A way out from Settings, and what was saved stays."""
    write_data(fix.month(T, 14)); launch(3, fresh=True); a = data(); settings("Guided setup"); time.sleep(1); shot("guided"); dump("Guided setup"); tap("Keep my data"); time.sleep(1); shot("guided-1"); r = may_tap("Leave the setup", wait=2); time.sleep(1); shot("left"); b = data(); note("N55", r and see("Guided setup") and b["profile"] == a["profile"] and b["setupDone"], f"Leave the setup {r}: back on {' | '.join(words())[:120]}")
    settings("Guided setup"); time.sleep(1); tap("Keep my data"); time.sleep(0.8); stop(); launch(3); note("N55-closed", see("Open menu"), f"closed in the middle of it: FitTrack opens on {' | '.join(words())[:140]}"); shot("closed-in-setup")
    # Already weighed today, another weight typed in the setup.
    d = fix.month(T, 14); d["weights"].append({"day": T, "kg": 80.0}); write_data(d); launch(3, fresh=True); settings("Guided setup"); tap("Keep my data"); time.sleep(0.8); tap("Next"); time.sleep(0.8); log("fields", labelled()); fill(0, "77"); keyboard_away()
    for _ in range(7):
        if see("Start using FitTrack") or see("Save", exact=True): break
        (may_tap("Next", wait=2) or may_tap("Skip", wait=1)); time.sleep(0.7)
    shot("guided-end"); (may_tap("Start using FitTrack", wait=1) or may_tap("Save", wait=1)); time.sleep(2); w = [x for x in data()["weights"] if x["day"] == T]; note("N57", w and w[-1]["kg"] == 77.0, f"weighed 80 today, 77 typed in the setup: {w}")


def keyboard():
    """Every field stays above the keyboard while typing."""
    def check(where):
        n = len(fields()); hidden = []
        for i in range(n):
            e = d_(i)
            if e is None: continue
            time.sleep(1.2); s = sh("dumpsys window InputMethod | grep -m1 -E 'mFrame|frame='"); top_ = next((int(y) for y in re.findall(r"\[\d+,(\d+)\]", s)[:1]), 2340); im = "mInputShown=true" in sh("dumpsys input_method | grep mInputShown"); foc = next((b for b, x in fields() if x.get("focused") == "true"), None)
            ime = ime_top()
            if im and foc and ime and foc[3] > ime + 6: hidden.append((i, foc, ime))
            if i in (0, n - 1): shot(f"{where}-{i + 1}")
            keyboard_away(); time.sleep(0.4)
        note("N54-" + where, not hidden, f"{where}: {n} fields, hidden behind the keyboard {hidden}")
    def d_(i):
        e = lib.d(className="android.widget.EditText", instance=i)
        if not e.exists(timeout=2): up(350)
        if not e.exists(timeout=2): return None
        e.click(); return e
    def ime_top():
        m = re.search(r"Rect\(0, (\d+) - ", sh("dumpsys window InputMethod | grep -i 'touchable region\\|visibleInsets\\|contentInsets' | head -3")) or re.search(r"mGivenContentInsets=\[0,(\d+)\]", sh("dumpsys window InputMethod"))
        return int(m.group(1)) if m and int(m.group(1)) > 300 else 1400
    menu("Profile"); time.sleep(1); tap("Edit profile", scroll=True); time.sleep(1); check("profile"); launch(2, fresh=True)
    tab("Today"); tap("Activity", scroll=True); time.sleep(1); shot("activity"); dump("Log activity"); check("activity")


def about():
    settings("About"); time.sleep(0.8); shot("about"); ws = " | ".join(words()); note("N59", "2.7" in ws and "2.5.2" not in ws, f"About says {[w for w in words() if 'ersion' in w or w.startswith('2.')]}"); back(); time.sleep(0.6); top(); shot("settings-icons-1"); up(); shot("settings-icons-2")


def twice():
    """Two quick taps save once."""
    from t_double import twice as two
    tab("Today"); tap("Activity", scroll=True); time.sleep(1); b = next(t for t, c, b, n in items(PKG) if t.startswith("Log ") and "activity" not in t); two(b); a = [x["name"] for x in (data()["days"].get(T) or {}).get("act", [])]; shot("activity-twice"); note("N25-activity", len(a) == 1, f"'{b}' tapped twice: {a}")
    tab("Food"); tap("Log food"); time.sleep(1); fill(0, "Milk 120 kcal"); keyboard_away(); two("Log it"); a = [f["name"] for f in (data()["days"].get(T) or {}).get("food", [])]; note("N25-food", len(a) == 1, f"Log it tapped twice: {a}")
    time.sleep(4); b = find("More water") or (up(500), find("More water"))[1]; x, y = (b[0][0] + b[0][2]) // 2, (b[0][1] + b[0][3]) // 2; sh("; ".join([f"input tap {x} {y}"] * 8)); time.sleep(1.5); note("N25-water", (data()["days"][T]).get("water") == 8, f"eight quick taps on + for water count eight: {data()['days'][T].get('water')}")


def parts():
    install("new", clean=True); set_date(T + " 10:00:00"); b = lambda: fix.base(T)
    for id, fn, st in (("N58", first, None), ("N56", bodyweight, None), ("N55", out, None), ("N54", keyboard, b), ("N59", about, b), ("N25", twice, b)):
        part(id, fn, start=st)
