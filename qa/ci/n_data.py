"""Fixed in 2.7: nothing typed or saved gets lost. A wrong file, turning the phone, Undo, a full phone, a damaged file, daily backups, long numbers, many workouts."""
import json, re, time
import fix
from lib import *
from t_settings import pick_here, DL

T = "2027-01-04"


def day(x=T): return data()["days"].get(x) or {}
def foods(x=T): return [f["name"] for f in day(x).get("food", [])]


def sheet(text=None):
    tab("Food"); tap("Log food"); time.sleep(1)
    if text: fill(0, text); keyboard_away(); time.sleep(0.5)


BAD = {"photo.json": None, "empty.json": "", "braces.json": "{}", "list.json": "[]", "other-app.json": '{"version":3,"notes":[{"id":1,"text":"hello"}],"theme":"dark"}', "half.json": None, "text.txt": "hello there", "null.json": "null"}


def files():
    """Wrong files, then a real one and its way back."""
    good = json.dumps(fix.month(T, 14)); sh(f"rm -rf {DL}/*; mkdir -p {DL}")
    for n, t in list(BAD.items()) + [("good.json", json.dumps(fix.month(T, 5)))]:
        raw = open("/dev/urandom", "rb").read(4000) if n == "photo.json" else (good[:len(good) // 2] if n == "half.json" else t).encode()
        with open("/tmp/bad", "wb") as f: f.write(raw)
        adb("push", "/tmp/bad", f"{DL}/{n}")
    sh(f"for f in {DL}/*; do am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$f; done")
    write_data(json.loads(good)); launch(3, fresh=True); n0 = len(data()["days"]); settings("Backup and restore"); shot("backup-page")
    for n in BAD:
        tap("Restore from a file", scroll=True); pick_here(n); time.sleep(0.8); said = see("Not a FitTrack backup"); left = len((data() or {}).get("days", {}))
        if n in ("photo.json", "other-app.json"): shot("wrong-" + n.split(".")[0])
        note("N5-wrong", said and left == n0, f"{n}: says it's not a backup {said}, {left} of {n0} days still there"); may_tap("OK", wait=1.5) or back(); time.sleep(0.6)
        if not see("Restore from a file"): settings("Backup and restore")
    tap("Restore from a file", scroll=True); pick_here("good.json"); time.sleep(0.8); shot("replace"); q = see("Replace your data?"); may_tap("Replace", wait=2); time.sleep(1.5); shot("restored"); n1 = len(data()["days"]); u = see("Undo", exact=True)
    note("N5-restore", q and n1 != n0, f"a real backup: asks first {q}, {n0} -> {n1} days, Undo offered {u}"); time.sleep(12)
    if not see("Undo the last restore"): settings("Backup and restore")
    may_tap("Undo the last restore", wait=2, scroll=True); time.sleep(1.5); shot("restore-undone"); note("N5-undo", len(data()["days"]) == n0, f"Undo the last restore: {len(data()['days'])} days again")


def turning():
    """Everything half typed stays when the phone is turned."""
    sheet("2 rotis, dal"); rotate(); time.sleep(1); shot("typing-sideways"); a = " ".join(texts()); rotate(False); b = " ".join(texts()); note("N6-food", "rotis" in b, f"food typed: sideways {a!r}, turned back {b!r}")
    if not see("Add from the food list"): keyboard_away()
    tap("Add from the food list", exact=False); time.sleep(1); fill(0, "333"); keyboard_away(); rotate(); time.sleep(1); shot("estimate-sideways"); rotate(False); note("N6-estimate", "333" in " ".join(texts()), f"an estimate being changed: {texts()}"); launch(2, fresh=True)
    tab("Progress"); fill(0, "80.5"); keyboard_away(); rotate(); rotate(False); note("N6-weight", "80.5" in texts(), f"a weight typed: {texts()}"); launch(2, fresh=True)
    settings("AI assistant"); fill(0, "some-key"); keyboard_away(); rotate(); rotate(False); a = texts(); note("N6-key", any("some-key" in x or "•" in x and len(x) == 8 for x in a), f"a Gemini key typed: {a}"); launch(2, fresh=True)
    menu("Plan"); tap("New workout", scroll=True); time.sleep(0.8); fill(0, "Arms"); keyboard_away(); rotate(); shot("new-workout-sideways"); rotate(False); note("N6-name", "Arms" in texts(), f"a new workout's name: {texts()}"); launch(2, fresh=True)
    tab("Workout"); tap("List", scroll=True); time.sleep(1); shot("list-before-turning")
    kill_text = "half a story"; sheet(kill_text); kill(); launch(3); note("N6-killed", any(kill_text in t for t in texts()), f"Android ended FitTrack while typing: {texts()} | {' | '.join(words())[:160]}"); shot("typing-after-kill")


def undo():
    """Undo takes back only its own entry."""
    d = fix.base(T); d["days"][T] = {"food": [{"id": 5, "name": "Poha", "kcal": 300, "p": 6, "c": 45, "f": 8, "meal": "breakfast", "t": fix.ms(T, 9), "src": "list"}], "act": [], "water": 0}
    write_data(d); launch(3, fresh=True); tab("Food"); up(700); time.sleep(0.6)
    for _ in range(4):
        if not see("Poha"): up(250)
    w = find("More water"); tap("Poha"); time.sleep(0.8); tap("Delete"); time.sleep(0.6); b = find("Undo"); gone = not foods(); shot("food-undo")
    if not (b and w): note("N7", None, f"not both on screen: Undo {bool(b)}, water {bool(w)}: {' | '.join(words())[:300]}"); return
    x, y = (w[0][0] + w[0][2]) // 2, (w[0][1] + w[0][3]) // 2; u = b[0]; sh(f"input tap {x} {y}; sleep 0.9; input tap {x} {y}; sleep 0.9"); mid = day().get("water")
    click((u[0] + u[2]) // 2, (u[1] + u[3]) // 2); time.sleep(1.5); note("N7", gone and day().get("water") == mid == 2 and foods() == ["Poha"], f"a food deleted, two glasses of water, then Undo: foods {foods()}, water {mid} -> {day().get('water')}"); shot("after-undo")


def full():
    """The phone's storage is full while logging, and when FitTrack starts."""
    n0 = len(data()["days"]); f0 = foods(); free = int(sh("df /data | tail -1").split()[3])
    try:
        sh(f"fallocate -l {max(0, free - 200) * 1024} /data/local/tmp/fill || dd if=/dev/zero of=/data/local/tmp/fill bs=1048576 count={free // 1024}", timeout=300); sh("dd if=/dev/zero of=/data/local/tmp/fill2 bs=4096"); log("free now", sh("df /data | tail -1").split()[3])
        sheet("Rice 200 kcal"); tap("Log it", scroll=True); time.sleep(2); shot("full"); c = crashes("storage full"); said = [w for w in words() if "storage" in w or "save" in w.lower()]; tab("Today"); top(); time.sleep(0.6); shot("full-today"); t = see("Can't save")
        note("N8", bool(not c and (said or t)), f"full while logging: crash {c}; says {said}; Today says 'Can't save' {t}: {' | '.join(words())[:200]}")
        home(); time.sleep(8); note("N8-later", not crashes("a full phone, FitTrack left"), "left on the full phone: FitTrack still runs")
        launch(2)
    finally:
        sh("rm -f /data/local/tmp/fill /data/local/tmp/fill2")
    may_tap("Try again", wait=2); time.sleep(1.5); shot("full-again"); gone = not see("Can't save"); stop(); launch(3)
    note("N8-after", gone and foods()[-1:] == ["Rice"] and len(data()["days"]) >= n0, f"room made and Try again: message gone {gone}; after starting again {len(data()['days'])} days (before {n0}), foods {f0} -> {foods()}")
    # Started while the phone is full already, with nothing of FitTrack's in memory.
    home(); time.sleep(1); stop(); n1 = len(data()["days"]); free = int(sh("df /data | tail -1").split()[3])
    try:
        sh(f"fallocate -l {max(0, free - 200) * 1024} /data/local/tmp/fill || dd if=/dev/zero of=/data/local/tmp/fill bs=1048576 count={free // 1024}", timeout=300); sh("dd if=/dev/zero of=/data/local/tmp/fill2 bs=4096"); log("free now", sh("df /data | tail -1").split()[3])
        launch(4); time.sleep(6); shot("full-start"); c = crashes("started on a full phone"); a = " | ".join(words()); note("N8-start", bool(not c and see("Food", exact=True)), f"FitTrack started on a full phone: crash {c}; shows {a[:240]}")
        tab("Food"); may_tap("More water", wait=2, scroll=True); time.sleep(2); c = crashes("water on a full phone"); note("N8-start-water", not c, f"a glass of water then: crash {c}; {' | '.join(words())[:200]}")
    finally:
        sh("rm -f /data/local/tmp/fill /data/local/tmp/fill2")
    stop(); launch(3); note("N8-start-after", len(data()["days"]) >= n1 and see("Food", exact=True), f"room made: {len(data()['days'])} days (before {n1})")


def damaged():
    good = json.dumps(fix.month(T, 14)); one = json.loads(good); one["profile"]["age"] = "thirty"; F = f"/data/data/{PKG}/files"
    for name, text, spare in (("half the file, with the spare copy", good[:len(good) // 2], True), ("half the file, no spare copy", good[:len(good) // 2], False), ("an empty file, no spare copy", " ", False), ("one wrong value, no spare copy", json.dumps(one), False)):
        sh(f"rm -f {F}/fittrack.json.bak {F}/fittrack-damaged.json"); write_data(json.loads(good)); launch(2.5, fresh=True); tab("Food"); may_tap("More water", wait=2); time.sleep(1); home(); time.sleep(1); stop(); log(sh(f"ls -la {F} | tail -n +2"))
        if not spare: sh(f"rm -f {F}/fittrack.json.bak")
        write_data(text); launch(3, fresh=True); shot("damaged-" + re.sub(r"\W+", "-", name)); w = " | ".join(words())[:260]; k = sh(f"ls {F}").split(); c = crashes(name)
        ok = ("Welcome" not in w and "Let's go" not in w) if spare else ("couldn't be read" in w.lower() or "couldn’t be read" in w.lower() or see("couldn't be read"))
        note("N9", ok and not c, f"{name}: crash {c}; {w}; files {k}; days {len((data() or {}).get('days', {}))}")


def finish():
    """Finish says what's still open; the numbers fit the short time."""
    d = fix.base(T); d["workout"]["plans"][0]["warmup"] = False; write_data(d); launch(3, fresh=True); tab("Workout"); may_tap("Log without timing", wait=2, scroll=True) or may_tap("Log set", wait=2, scroll=True); time.sleep(1.2); may_tap("Skip rest", wait=2); time.sleep(0.5); shot("one-set")
    top()
    if not see("Finish workout"): tap("List"); time.sleep(1)
    tap("Finish workout", scroll=True); time.sleep(1.2); shot("finish-asks"); left = [w for w in words() if "left" in w]; note("N14", bool(left), f"Finish after one set says {left}: {' | '.join(words())[-260:]}")
    for w in ("Finish workout", "Finish", "Finish anyway"):
        if may_tap(w, wait=1): break
    time.sleep(1); may_tap("Only today", wait=1); time.sleep(1.5); shot("finished"); s = data()["workout"]["sessions"][-1:]; a = day().get("act"); note("N21", bool(s) and s[0]["minutes"] <= 3, f"one set in a few seconds is saved as {s and s[0]['minutes']} min and {[x['kcal'] for x in a or []]} kcal: {' | '.join(words())[:200]}")


def many():
    d = fix.base(T); a = d["workout"]["plans"][0]; d["workout"]["plans"] = [dict(a, id=chr(65 + i), name=f"Workout {chr(65 + i)}") for i in range(26)]; write_data(d); launch(3, fresh=True); menu("Plan"); time.sleep(1); shot("26-workouts")
    r = may_tap("New workout", wait=2, scroll=True); time.sleep(1); shot("27th"); f = fields()
    if f: fill(0, "One more"); keyboard_away(); may_tap("Create empty", wait=2) or may_tap("Create", wait=1)
    time.sleep(1.5); c = crashes("the 27th workout"); note("N15", not c, f"26 workouts, New workout {'pressed' if r else 'not offered'}: crash {c}, {len(data()['workout']['plans'])} workouts; {' | '.join(words())[:200]}"); shot("27th-after")


def reps():
    for v in ("12345678901", "99999999999999", "0", "abc", "10,12", "5-3"):
        d = fix.base(T); a = d["workout"]["plans"][0]; a["warmup"] = False; a["lifts"][0]["reps"] = v; a["lifts"][0]["group"] = None; write_data(d); launch(3, fresh=True); tab("Workout"); time.sleep(1.5); c = crashes(f"ring with reps {v}"); shot("reps-ring-" + re.sub(r"\W", "_", v)); ring = " | ".join(words())[:160]
        may_tap("List", wait=2); time.sleep(1); c2 = crashes(f"list with reps {v}"); shot("reps-list-" + re.sub(r"\W", "_", v)); note("N16", not c and not c2, f"reps {v!r} on the next exercise: ring crash {c}, list crash {c2}; {ring}")


def profile():
    """Wrong values are refused with the reason, and leaving with changes asks."""
    menu("Profile"); time.sleep(1); tap("Edit profile", scroll=True); time.sleep(1); shot("edit-profile"); fs = texts(); log("fields", fs); p0 = data()["profile"]
    def field(label):
        """The number of the field with this label, by its place under it."""
        its = tree(); es = [bounds(n) for n in its.iter("node") if n.get("class") == "android.widget.EditText"]
        for i, n in enumerate([n for n in its.iter("node") if n.get("class") == "android.widget.EditText"]):
            if any((x.get("text") or "") == label for x in n.iter("node")): return i
        return None
    i = field("Height, cm"); log("height is field", i)
    fill(i if i is not None else 2, "1000"); keyboard_away(); may_tap("Save", wait=2, scroll=True); time.sleep(1); shot("height-1000"); note("N23-height", see("100 to 250 cm") and data()["profile"]["heightCm"] == p0["heightCm"], f"height 1000, Save: says '100 to 250 cm' {see('100 to 250 cm')}, saved height {data()['profile']['heightCm']}")
    i = field("Height, cm"); fill(i if i is not None else 2, "176"); keyboard_away(); back(); time.sleep(1); shot("leave-profile"); q = see("Save your changes?"); note("N10", q, f"Back after a change: asks {q}"); may_tap("Save", wait=2); time.sleep(1); note("N10-saved", data()["profile"]["heightCm"] == 176, f"Save there: height {data()['profile']['heightCm']}")
    settings("AI assistant"); time.sleep(0.8); fill(0, "not-a-real-key"); keyboard_away(); back(); time.sleep(1); shot("leave-key"); q = see("Save your changes?"); may_tap("Save", wait=2); time.sleep(1); note("N10-key", q and data()["apiKey"] == "not-a-real-key", f"a Gemini key typed and Back: asks {q}, kept after Save: {bool(data()['apiKey'])}")


def removed():
    """An exercise taken out of the plan has Undo; one taken out today stays in the plan."""
    menu("Plan"); tap("Workout A", scroll=True); time.sleep(1); l = data()["workout"]["plans"][0]["lifts"]; n0 = len(l); shot("plan-a"); dump("Workout A in the plan"); m = next((c for t, c, b, n in items(PKG) if c.startswith("More for") or c.startswith("Options for") or "options" in c.lower()), None); log("three dots:", m)
    if m: tap(m); time.sleep(0.8); shot("plan-a-menu"); dump("its menu"); (may_tap("Remove", wait=1) or may_tap("Remove exercise", wait=1) or may_tap("Remove from this workout", wait=1)); time.sleep(1); n1 = len(data()["workout"]["plans"][0]["lifts"]); u = may_tap("Undo", wait=2); time.sleep(1); note("N11-plan", n1 == n0 - 1 and len(data()["workout"]["plans"][0]["lifts"]) == n0, f"removed in the plan: {n0} -> {n1}, Undo {u} -> {len(data()['workout']['plans'][0]['lifts'])}")
    launch(2, fresh=True); tab("Workout"); tap("List"); time.sleep(1); shot("list"); m = next((c for t, c, b, n in items(PKG) if c.startswith("More for") or c.startswith("Options for") or "options" in c.lower()), None); log("three dots:", m)
    if m: tap(m); time.sleep(0.8); shot("today-menu"); dump("its menu"); r = may_tap("Remove from today", wait=2, scroll=True); time.sleep(1.2); note("N11-today", r and len(data()["workout"]["plans"][0]["lifts"]) == n0, f"Remove from today {r}: the plan still has {len(data()['workout']['plans'][0]['lifts'])} of {n0}; Undo offered {see('Undo', exact=True)}"); shot("removed-today")


def pick_folder(name):
    """In Android's own folder picker."""
    may_tap("Download", wait=2); time.sleep(1); may_tap(name, wait=3); time.sleep(1); may_tap("USE THIS FOLDER", wait=3, exact=False); time.sleep(1); (may_tap("ALLOW", wait=3) or may_tap("Allow", wait=1)); time.sleep(1)


def backups():
    sh(f"rm -rf {DL}/*; mkdir -p {DL}/Backups; echo mine > {DL}/Backups/fittrack-2020-01-01.json; echo mine > {DL}/Backups/fittrack-notes.json; echo mine > {DL}/Backups/holiday.json; echo mine > {DL}/Backups/fittrack-backup-2026-12-01.json")
    settings("Backup and restore"); tap("Back up every day"); time.sleep(2); pick_folder("Backups"); time.sleep(1.5); shot("daily-on"); log(sh(f"ls {DL}/Backups"))
    for i in range(1, 18):
        d = fix.add(T, i); set_date(f"{d} 09:00:00"); stop(); launch(2.2); tab("Food"); may_tap("More water", wait=1, quiet=True); time.sleep(1)
    ls = sh(f"ls {DL}/Backups").split(); own = [x for x in ls if x.startswith("fittrack-daily-")]; mine = [x for x in ("fittrack-notes.json", "fittrack-2020-01-01.json", "holiday.json", "fittrack-backup-2026-12-01.json") if x in ls]; note("N13", len(mine) == 4 and len(own) == 14, f"after 17 days {len(own)} daily files; the four that were there before are all kept: {mine}; {ls}")
    sh(f"rm -rf {DL}/Backups"); d = fix.add(T, 18); set_date(f"{d} 09:00:00"); stop(); launch(3.5); tab("Food"); may_tap("More water", wait=1); time.sleep(1.5); tab("Today"); top(); time.sleep(1); shot("backup-stopped"); note("N12", see("Daily backup stopped"), f"the folder is gone, the next day Today says: {' | '.join(words())[:220]}; notifications {notifications()}")
    may_tap("Fix", wait=2); time.sleep(1); shot("backup-fix"); dump("Fix"); set_date(T + " 10:00:00")


def parts():
    install("new", clean=True); set_date(T + " 10:00:00"); b = lambda: fix.base(T); m = lambda: fix.month(T, 14)
    for id, fn, st in (("N5", files, None), ("N6", turning, b), ("N7", undo, b), ("N8", full, m), ("N9", damaged, None), ("N14", finish, None), ("N15", many, None), ("N16", reps, None), ("N10", profile, b), ("N11", removed, b), ("N12", backups, b)):
        part(id, fn, start=st); rotate(False)
