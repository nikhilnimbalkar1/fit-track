"""O9: random taps, swipes and turns. args: seeds."""
import re
import fix
from lib import *

T = "2027-01-04"


def main(*seeds):
    install("new", clean=True); set_date(T + " 10:00:00")
    # Google's own app can keep a new emulator so busy that nothing else gets its turn.
    sh("pm disable-user --user 0 com.google.android.googlequicksearchbox")
    for s in seeds or ("7",):
        write_data(fix.month(T, 14, with_today=int(s) % 2 == 0)); launch(3, fresh=True)
        out = adb("shell", f"monkey -p {PKG} --pct-syskeys 0 --pct-appswitch 3 --pct-rotation 2 -s {s} --throttle 60 --ignore-crashes --ignore-timeouts --ignore-security-exceptions 9000", timeout=1500)
        n = re.search(r"Events injected: (\d+)", out); bad = [l for l in out.splitlines() if "CRASH" in l or "NOT RESPONDING" in l]
        c = crashes(f"monkey seed {s}"); shot(f"monkey-{s}"); d = data()
        note("O9", not bad and not c, f"seed {s}: {n.group(1) if n else '?'} random events, crashes and hangs {bad[:4]}; data readable {d is not None}, {len((d or {}).get('days', {}))} days, plans {[(p['id'], p['name'], len(p['lifts'])) for p in ((d or {}).get('workout') or {}).get('plans', [])][:6]}")
        for at in [m.start() for m in re.finditer(r"// (?:CRASH|NOT RESPONDING)", out)][:3]: print(out[at:at + 2500], flush=True)
        launch(3); note("O9-after", running(), f"seed {s}: opens again: {' | '.join(words())[:200]}")
        rotate(False)
