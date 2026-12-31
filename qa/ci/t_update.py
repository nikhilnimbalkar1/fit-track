"""A2: from an older version with data to the new one. args: the older versions; "published" first takes the files as they are published."""
import time
import fix
from lib import *

T = "2027-01-04"


def main(*olds):
    new = "new"
    if olds and olds[0] == "published": new = "dist"; olds = [f"dist-{x}" for x in olds[1:]]
    for old in olds or ("2.5.2",):
        install(old, clean=True); set_date(T + " 09:00:00"); launch(5); shot(f"{old}-start"); ok = True
        try: setup()
        except Exception as e: log("setup by hand failed in", old, str(e)[:200]); shot(f"{old}-setup"); ok = False
        d0 = data(); log("made by", old, ":", d0 is not None, list((d0 or {}).get("settings", {}).keys())[:60])
        if d0:
            m = fix.month(T, 21)
            for k in ("days", "weights", "regulars", "meals"): d0[k] = m[k]
            d0["workout"]["sessions"] = m["workout"]["sessions"]; d0["setupDone"] = True; write_data(d0); launch(3)
            for t in ("Workout", "Food"):
                try: tab(t)
                except RuntimeError: pass
            may_tap("Done", wait=2, scroll=True); time.sleep(1); a = data(); shot(f"{old}-before"); home()
            install(new); time.sleep(3); launch(4); shot(f"{old}-to-new"); b = data(); bad = crashes(f"update from {old}")
            same = {k: (len(a.get(k) or []), len(b.get(k) or [])) for k in ("days", "weights", "regulars", "meals")}; same["sessions"] = (len(a["workout"]["sessions"]), len(b["workout"]["sessions"]))
            note("A2", not bad and all(x == y for x, y in same.values()), f"{old} to the new version: {same}, profile the same {a['profile'] == b['profile']}, plans {[(p['id'], p['name'], len(p['lifts'])) for p in b['workout']['plans']]}, half-done sets {(b['workout'].get('progress') or {}).get('A', {}).get('sets')}, crash {bad}")
            for t in ("Workout", "Food", "Progress", "Today"): tab(t); time.sleep(0.8); shot(f"{old}-new-{t.lower()}")
            crashes(f"after the update from {old}")
