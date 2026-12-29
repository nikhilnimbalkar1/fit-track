"""One whole workout, every set, in the ring view and then in the list: does each view lead from set to set to the end, and is what's saved right?"""
import re, time
import lib, fix
from lib import *
from t_workout import W, prog, big

MON, WED = "2027-01-04", "2027-01-06"
ORDER = ("Skip rest", "Log set", "Mark done", "Done at", "Start", "Done")


def wide():
    out = []
    for n in tree().iter("node"):
        if n.get("package") == PKG and n.get("clickable") == "true":
            b = bounds(n)
            if b[2] - b[0] > 380 and 90 < b[3] - b[1] < 240:
                out.append((re.sub(r"[^\x20-\x7e–]", "", " ".join(x.get("text") or "" for x in n.iter("node"))).strip(), b))
    return out


def press(skip=()):
    """Presses the big button; how far the page had to be moved first is counted."""
    for go in range(4):
        w = wide()
        for o in ORDER:
            for t, b in w:
                if o not in skip and (t == o or (o in ("Done at", "Start") and t.startswith(o))):
                    click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); return t, go
        if any(t == "Finish workout" for t, b in w): return "Finish workout", go
        up(420); time.sleep(0.4)
    return None, 4


def ring():
    tab("Workout"); time.sleep(0.5); done, order, moved, shots = {}, [], [], set(); t0 = time.time(); last = None; same = 0
    for i in range(150):
        name = next((w for w in big()[1:4] if len(w) > 3 and not w.startswith("<")), "?"); state = big()[0]
        for k, tag in (("Finisher", "finisher"), ("Side plank", "side-plank"), ("Dead bug", "dead-bug")):
            if k in big()[:6] and tag not in shots: shots.add(tag); shot("ring-" + tag); log(tag, big())
        t, go = press()
        if t is None: shot("ring-no-button"); log("no button:", big()); break
        if go: moved.append((state, name, t))
        time.sleep(0.5)
        s = prog().get("sets", {})
        for k, v in s.items():
            if done.get(k) != v: order.append(k); done[k] = v
        now = (t, dict(s), prog().get("fin"), len(prog().get("warm") or []))
        same = same + 1 if now == last else 0; last = now
        if same >= 6: shot("ring-stuck"); log("stuck on", t, big()); break
        if t == "Finish workout": break
    log("order", order); log("the button was off the screen", len(moved), "times:", sorted(set(f"{a}: {c}" for a, b, c in moved)))
    p = prog(); note("E1", sum(done.values()) == 26, f"{sum(done.values())} of 26 sets in {time.time() - t0:.0f} s, order {' '.join(order)}; warm-up {len(p.get('warm') or [])}, finisher {p.get('fin')}, skipped {p.get('skipped')}")
    note("E1-reach", not moved, f"the button to press was below the edge {len(moved)} times: {sorted(set(f'{a}: {c}' for a, b, c in moved))}")
    shot("ring-end"); log("at the end:", big()); top(); press() if False else tap("Finish workout", scroll=True); time.sleep(1); shot("ring-finish-question"); log("question:", words()[-8:]); tap("Finish"); time.sleep(2); shot("ring-done"); dump("finished")
    s = W()["sessions"][-1]; a = data()["days"][MON]["act"][-1]
    note("E1-finish", s["sets"] == 26 and W()["letter"] == "B", f"saved {s['sets']} sets, {s['minutes']} min, rounds {s['rounds']}, {len(s['lifts'])} exercises; activity {a['kcal']} kcal, {a['min']} min; next {W()['letter']} on {W()['due']}")
    tab("Today"); top(); time.sleep(0.6); shot("ring-today-after"); log("Today:", [w for w in words() if any(k in w for k in ("done", "sets", "Next", "min", "streak"))])


def lst():
    tab("Workout"); tap("List"); time.sleep(0.8); order, done, moved, away = [], {}, 0, 0; t0 = time.time()
    for i in range(60):
        may_tap("Skip rest", wait=0.3, quiet=True); w = wide(); f = next((b for t, b in w if t == "Done"), None)
        if not f:
            # The next set isn't on the screen: how far away is it?
            away += 1; found = False
            for _ in range(5):
                up(500); time.sleep(0.3); f = next((b for t, b in wide() if t == "Done"), None)
                if f: found = True; break
            if not found:
                top()
                for _ in range(8):
                    f = next((b for t, b in wide() if t == "Done"), None)
                    if f: break
                    up(500); time.sleep(0.3)
            if not f: break
        click((f[0] + f[2]) // 2, (f[1] + f[3]) // 2); time.sleep(0.6); s = prog().get("sets", {})
        for k, v in s.items():
            if done.get(k) != v: order.append(k); done[k] = v
        if i in (4, 12, 20): shot(f"list-{i}")
        if sum(done.values()) >= 26: break
    note("E2", sum(done.values()) == 26, f"{sum(done.values())} of 26 sets in the list in {time.time() - t0:.0f} s, order {' '.join(order)}; the next Done button was off the screen {away} times")
    shot("list-end"); dump("list, all sets done"); top(); tap("Finish workout", scroll=True); time.sleep(1); shot("list-finish-question"); log("question:", words()[-8:]); may_tap("Finish", wait=2); time.sleep(2); shot("list-done")
    s = W()["sessions"][-1]; note("E2-finish", s["sets"] == 26, f"saved {s['sets']} sets, {s['minutes']} min, rounds {s['rounds']}; warm-up ticked {len(prog().get('warm') or [])}")


def minus():
    """Kg and reps pressed down to the bottom, then the set is logged; plus held down."""
    d = fix.base(MON); a = d["workout"]["plans"][0]; a["warmup"] = False; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(0.6)
    def b(w): f = find(w); return ((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2) if f else None
    for w, k in (("Less kg", 14), ("Less reps", 14)):
        if not b(w): up(300)
        x, y = b(w); sh("; ".join([f"input tap {x} {y}"] * k)); time.sleep(0.8)
    shot("minus-bottom"); log("after pressing minus 14 times:", big()); w = big(); x, y = b("More reps"); sh(f"input swipe {x} {y} {x} {y} 2500"); time.sleep(0.6); note("E3-hold", w != big(), f"plus for reps held for 2.5 s: {w[-7:]} -> {big()[-7:]}")
    t = [x for x, _ in wide()]; log("buttons", t); may_tap("Log without timing", scroll=True) or press(); time.sleep(0.8); note("E3", None, f"minus 14 times on kg and on reps, then logged: {prog()['logs'].get('gs')}")


def history():
    """An old workout deleted from the list of recent ones, and Undo."""
    write_data(fix.month(MON)); launch(3, fresh=True); tab("Workout"); n = len(W()["sessions"]); acts = sum(len(x.get("act", [])) for x in data()["days"].values())
    for _ in range(9):
        if see("Recent workouts", exact=False): break
        up(700); time.sleep(0.3)
    up(350); time.sleep(0.5); shot("recent-workouts"); dump("recent workouts"); f = [b for t, c, b, x in items(PKG) if t in ("Workout A", "Workout B") and 400 < b[1] < 1950]
    click((f[0][0] + f[0][2]) // 2, (f[0][1] + f[0][3]) // 2); time.sleep(1.2); shot("old-workout"); dump("an old workout"); log("offers", words()[-12:])
    if may_tap("Delete", wait=2, exact=False):
        time.sleep(1); shot("old-workout-deleted"); dump("after Delete"); may_tap("Delete", wait=1); u = find("Undo"); time.sleep(0.4); m = len(W()["sessions"]); a2 = sum(len(x.get("act", [])) for x in data()["days"].values())
        if u: click((u[0][0] + u[0][2]) // 2, (u[0][1] + u[0][3]) // 2); time.sleep(1.2)
        note("E14", m == n - 1 and len(W()["sessions"]) == n, f"an old workout deleted: {n} -> {m} workouts, {acts} -> {a2} activities; Undo ({bool(u)}): {len(W()['sessions'])}")


def parts():
    install("2.6", clean=True); set_date(MON + " 18:00:00"); b = lambda: fix.base(MON)
    for id, fn, st in (("E1", ring, b), ("E2", lst, b), ("E3", minus, None), ("E14", history, None)): part(id, fn, start=st)
