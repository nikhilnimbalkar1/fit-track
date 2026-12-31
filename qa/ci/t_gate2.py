"""The app gate with both permissions given: does it come over every chosen app every time, and do its rules hold? args: apps | rules | squats | late | midnight | inuse | looks"""
import re, time
import fix
from lib import *
from t_gate import front

MON = "2027-01-04"
APPS = {"Chrome": "com.android.chrome", "Calendar": "com.google.android.calendar", "Contacts": "com.google.android.contacts", "Messages": "com.google.android.apps.messaging", "YouTube": "com.google.android.youtube",
        "Photos": "com.google.android.apps.photos", "Maps": "com.google.android.apps.maps", "Clock": "com.google.android.deskclock", "Files": "com.google.android.documentsui", "Phone": "com.google.android.dialer", "Settings": "com.android.settings"}


def have():
    got = sh("pm list packages").replace("package:", "").split()
    return {n: p for n, p in APPS.items() if p in got}


def allow_all():
    sh(f"cmd appops set {PKG} SYSTEM_ALERT_WINDOW allow; cmd appops set {PKG} GET_USAGE_STATS allow")


def begin(day=MON, hh="10:00:00", change=None):
    apps = have()
    set_date(f"{day} {hh}")
    d = fix.base(MON); d["settings"].update(gateOn=True, gateApps=list(apps.values()))
    if change: change(d)
    write_data(d); allow_all(); launch(4)
    if not any(f"package={PKG}" in e for e in events(40)):
        # Seen once in about forty emulators: Android itself wrote down nothing any more, so no app can know what's opened.
        log("Android doesn't write down which app is opened"); usage_log(); restart(); set_date(f"{day} {hh}"); launch(4)
        log("after a restart it does:", any(f"package={PKG}" in e for e in events(40)))
    log("service:", sh(f"dumpsys activity services {PKG} | grep -c 'GateService'"), "notifications", notifications())
    return apps


def restart():
    adb("reboot"); adb("wait-for-device", timeout=300)
    for _ in range(100):
        if sh("getprop sys.boot_completed").strip() == "1": break
        time.sleep(2)
    time.sleep(30); adb("root"); time.sleep(3); adb("wait-for-device"); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); settle(60); connect(); calm()
    sh("cmd alarm set-timezone Asia/Kolkata")  # the emulator goes back to UTC when it restarts


def usage_log():
    """Android's own log of what's opened: what it holds, what it says about itself, and what the part that keeps it is doing."""
    for l in sh("dumpsys usagestats | head -15").splitlines() + sh("logcat -d -v time | grep -i 'usage' | tail -30").splitlines(): log("   ", l[:220])
    pid = sh("pidof system_server").split()[0]; sh(f"kill -3 {pid}"); time.sleep(4); f = sh("ls -t /data/anr | head -1").strip()
    for l in sh(f"grep -iE -A16 '^\"(android.bg|usage)' /data/anr/{f} | head -80").splitlines(): log("   ", l[:200])


def open_app(p):
    sh(f"monkey -p {p} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1")


def gated(limit=8.0):
    t0 = time.time()
    while time.time() - t0 < limit:
        if "GateActivity" in front(): return round(time.time() - t0, 1)
        time.sleep(0.25)
    return None


def drawn():
    """The gate comes to the front a moment before it's drawn. A picture is worth taking from here on."""
    return see("Wait 30 seconds", exact=True, wait=8)


def events(n=14):
    """The last app switches as Android tells them to FitTrack."""
    out = sh("dumpsys usagestats | grep -E 'type=(ACTIVITY_RESUMED|ACTIVITY_STOPPED|SCREEN|KEYGUARD)' | tail -40")
    ls = [re.sub(r"\s+", " ", l).strip() for l in out.splitlines()]
    return [re.sub(r" instanceId=\S+| taskRootPackage=\S+| taskRootClass=\S+| flags=\S+", "", l) for l in ls][-n:]


def past_google(n):
    """Google's own page (add an account) lies over some of its apps at first. Back from it, the app itself comes to the front."""
    met = False
    for _ in range(4):
        if "com.google.android.gms" not in front(): break
        if not met: shot(f"google-over-{n}")
        met = True; back(); time.sleep(1.2)
    return met


def apps():
    a = begin(); names = list(a); tally = {n: [] for n in names}; bad = 0
    for r, gap in enumerate((1.5, 4, 8, 2.5)):
        for n in (names if r % 2 == 0 else names[::-1]):
            home(); time.sleep(gap); sh("logcat -c"); t0 = sh("date +%s.%N | cut -c1-14"); open_app(a[n]); g = gated(); asked = ""
            if g is None and "GrantPermissions" in front():
                # The app comes back with its question still open, and can't be used before that's answered.
                shot(f"question-{n}-{r + 1}"); may_tap("Don", exact=False, wait=2); g = gated(); asked = " after its question"
            if g is None and past_google(n): g = gated(); asked = " after Google's own page"
            if g is not None:
                # Up isn't enough: a second screen of the app itself may come over it.
                time.sleep(2.5)
                if past_google(n): gated(); asked = ", Google's own page over it at first"
                if "GrantPermissions" in front():
                    # The app's own question over the gate. Once it's answered, the gate is back over the app.
                    shot(f"question-over-{n}-{r + 1}"); may_tap("Don", exact=False, wait=2); gated(); time.sleep(1.5); asked = ", the app's question over it at first"
                f = front(); tally[n].append(f"{g} s{asked}" if "GateActivity" in f else f"{g} s, THEN COVERED")
                if "GateActivity" not in f:
                    bad += 1; log(f"the gate over {n} (round {r + 1}) came after {g} s and is gone 2.5 s later; in front: {f}")
                    if bad <= 6:
                        shot(f"covered-{n}-{r + 1}")
                        for e in events(): log("   ", e)
                continue
            tally[n].append("NEVER CAME")
            if g is None:
                bad += 1; log(f"no gate over {n} (round {r + 1}, {gap} s after Home); in front: {front()}; opened at {t0}, now {sh('date +%T.%N | cut -c1-12')}")
                if bad <= 6:
                    shot(f"no-gate-{n}-{r + 1}")
                    for e in events(): log("   ", e)
                    for l in sh("logcat -d | grep -E 'app.fittrack|GateActivity|Background activity' | grep -v chatty | tail -12").splitlines(): log("   log:", l[:260])
                    time.sleep(6); log("    6 s later in front:", front())
    for n, gs in tally.items(): note("P1-every-" + n, not any("CAME" in g or "COVERED" in g for g in gs), f"gate over {n}, opened 4 times: {gs}")
    # From one gated app straight into another, from Recents, and by a link.
    ns = names[:2]
    if len(ns) == 2:
        home(); time.sleep(3); open_app(a[ns[0]]); gated(); time.sleep(1.5); open_app(a[ns[1]]); time.sleep(1.2); g = gated(6); note("P1-straight", g is not None, f"{ns[1]} opened while the gate for {ns[0]} is up: {next((w for w in words() if w.startswith('Before')), 'no gate')}")
    home(); time.sleep(3); sh("am start -a android.intent.action.VIEW -d https://example.com"); g = gated(); note("P1-link", g is not None, f"a web link opened into Chrome: gate after {g} s")
    home(); time.sleep(2); sh("input keyevent KEYCODE_APP_SWITCH"); time.sleep(2); shot("recents"); click(540, 1000); g = gated(); note("P1-recents", None, f"the last app opened from Recents: gate after {g} s, in front {front()}")


def clock(mins):
    """Sets the phone's clock some minutes ahead, or back. The gate counts its minutes on as if nothing had happened."""
    sh(f"date $(date -d @$(( $(date +%s) + {mins} * 60 )) +%m%d%H%M%Y.%S)"); time.sleep(1.5)


def rules():
    a = begin(); c = a.get("Chrome") or list(a.values())[0]; name = next(n for n, p in a.items() if p == c); other = next(p for n, p in a.items() if p != c)
    home(); time.sleep(3); open_app(c); g = gated(); drawn(); shot("gate"); log("gate after", g)
    tap("Wait", exact=False); time.sleep(8); home(); time.sleep(2); open_app(c); g = gated(); left = [w for w in words() if w.isdigit()]; note("R-left", g is not None and not left, f"left during the wait and opened again: gate after {g} s, its count {left or 'starts over'}")
    tap("Wait", exact=False); time.sleep(10); rotate(); time.sleep(1); shot("wait-sideways"); w = [x for x in words() if x.isdigit()]; rotate(False); time.sleep(18.5); f = front(); note("R-rotate", "GateActivity" not in f, f"phone turned during the wait (count {w}), 30 s over: in front {f}")
    # The app is free for ten minutes, whatever the phone's clock is set to meanwhile.
    t0 = time.time(); clock(60); time.sleep(4); f = front(); home(); open_app(c); g = gated(5); note("R-clock", "GateActivity" not in f and g is None, f"the clock set an hour ahead in {name}: in front {f}, opened again {'without the gate' if g is None else 'with the gate'}")
    home(); clock(-60); open_app(c); g = gated(5); note("R-clock-back", g is None, f"set back again: {name} opens {'without the gate' if g is None else 'with the gate'}"); home()
    def after(mins, tries):
        while time.time() - t0 < mins * 60: time.sleep(5)
        open_app(c); return gated(tries)
    g = after(9, 5); note("R-9min", g is None, f"9 minutes after the wait {name} opens {'without the gate' if g is None else 'with the gate'}"); home()
    g = after(10.8, 6); note("R-11min", g is not None, f"11 minutes after the wait: gate after {g} s")
    # Start workout, and Back from there.
    if see("Start workout"): tap("Start workout"); time.sleep(2.5); shot("gate-start"); note("R-start", which_tab() == "Workout", f"Start workout opens {which_tab()}: {' | '.join(words())[:120]}"); back(); time.sleep(1); log("Back from it leads to", front())
    # After the phone restarts and after an update, without opening FitTrack.
    restart()
    log("after the restart: service", sh(f"dumpsys activity services {PKG} | grep -c GateService"), notifications()); set_date(MON + " 15:00:00"); home(); time.sleep(4); open_app(c); g = gated(12); there = drawn(); shot("gate-after-restart"); note("R-reboot", g is not None and there, f"after the phone restarted, FitTrack not opened: gate over {name} after {g} s")
    home(); install("new"); time.sleep(8); open_app(other); g = gated(12); note("R-update", g is not None, f"after an update, FitTrack not opened: gate after {g} s; service {sh(f'dumpsys activity services {PKG} | grep -c GateService')}")
    # When it should stay away.
    def done(d): d["workout"]["sessions"] = [{"day": MON, "letter": "A", "minutes": 40, "sets": 20, "rounds": 3, "t": fix.ms(MON, 9), "lifts": [], "week": 1}]
    begin(change=done); home(); time.sleep(3); open_app(c); g = gated(6); note("R-done", g is None, f"today's workout done: {'no gate' if g is None else 'gate after %s s' % g}; notifications {notifications()}")
    begin(day="2027-01-05"); home(); time.sleep(3); open_app(c); g = gated(6); note("R-rest", g is None, f"a rest day: {'no gate' if g is None else 'gate after %s s' % g}; notifications {notifications()}")
    begin(day="2027-01-10", hh="23:59:20"); home(); time.sleep(55); open_app(c); g = gated(10); note("R-midnight", g is not None, f"Sunday 23:59 to Monday 00:00, the app left alone: gate after {g} s at {sh('date +%H:%M')}")
    # One permission taken away again.
    begin(); sh(f"cmd appops set {PKG} SYSTEM_ALERT_WINDOW ignore"); time.sleep(3); home(); open_app(c); g = gated(6); launch(2.5); note("R-taken", None, f"Display over other apps taken away: gate {g}; Today says {' | '.join(words())[:160]}; notifications {notifications()}"); shot("permission-gone")


def midnight():
    """From a rest day into a workout day and on into a rest day, FitTrack left alone."""
    a = begin(day="2027-01-10", hh="23:58:40"); c, o = a["Settings"], a["Clock"]
    home(); time.sleep(3); open_app(c); log("Sunday 23:59: gate after", gated(5)); home()
    def after(day, tries):
        while sh("date +%F") != day: time.sleep(1)
        out = []
        for wait in tries:
            time.sleep(wait); at = sh("date +%H:%M:%S"); open_app(c); g = gated(8); out.append(f"{at} " + (f"gate after {g} s" if g is not None else "no gate")); back(); home()
            if g is None: open_app(o); g = gated(8); out.append(f"{at} the other app " + (f"gate after {g} s" if g is not None else "no gate")); home()
        return out
    out = after("2027-01-11", (2, 10, 30, 60)); note("R-midnight", "gate after" in out[0] or "gate after" in " ".join(out[:3]), f"Sunday into Monday, a workout day, FitTrack left alone: {out}")
    if "gate after" not in " ".join(out):
        w = data()["workout"]; log("the file says", {k: w.get(k) for k in ("letter", "due", "schedule", "scheduleOn", "picked", "pickedDay", "sessions")}); log(sh("date"), sh("getprop persist.sys.timezone")); [log("   ", e) for e in events(16)]
        log(sh(f"dumpsys activity services {PKG} | head -40")); log(sh(f"dumpsys activity processes {PKG} | grep -iE 'frozen|adj|state' | head -12"))
        launch(3); home(); time.sleep(2); open_app(c); note("R-midnight-opened", None, f"after opening FitTrack once: gate after {gated(8)} s"); home()
    set_date("2027-01-11 23:59:30"); time.sleep(6); open_app(c); log("Monday 23:59: gate after", gated(8)); back(); home()
    out = after("2027-01-12", (3, 12)); note("R-midnight-rest", "gate after" not in " ".join(out), f"Monday into Tuesday, a rest day: {out}")


def inuse():
    """The ten minutes of a wait run out while the app is in use, in real time."""
    a = begin(); c = a["Settings"]; home(); time.sleep(3); open_app(c); log("gate after", gated()); tap("Wait", exact=False); time.sleep(33); log("in front", front()); t0 = time.time(); came = None
    while time.time() - t0 < 11.5 * 60:
        time.sleep(15); f = front()
        if "GateActivity" in f: came = round((time.time() - t0) / 60, 1); break
    note("R-in-use", came is None, f"an app in use for {came or 11.5} minutes after the wait: " + ("the gate came in the middle of it" if came else f"left alone, in front {front()}")); shot("in-use")
    sh("input keyevent KEYCODE_SLEEP"); time.sleep(3); sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"); g = gated(8); note("R-unlock", g is not None, f"screen off and on in it after that: gate after {g} s")
    home(); time.sleep(3); open_app(c); g = gated(8); note("R-in-use-again", g is not None, f"left and opened again after that: gate after {g} s")


def squats():
    a = begin(); c = list(a.values())[0]; home(); time.sleep(3); open_app(c); log("gate after", gated()); tap("squats", exact=False); time.sleep(1.5); shot("squats-0")
    def acc(v): adb("emu", "sensor", "set", "acceleration", v)
    log(adb("emu", "sensor", "get", "acceleration")); acc("0:9.8:0"); time.sleep(3)
    def count(): return next((w for w in words() if w.isdigit()), "?")
    # Shaking first: that mustn't count.
    for _ in range(12): acc("0:15:0"); time.sleep(0.08); acc("0:4:0"); time.sleep(0.08)
    acc("0:9.8:0"); time.sleep(1.5); note("S-shake", count() == "0", f"shaken 12 times: {count()} squats")
    for i in range(12):
        acc("0:7.0:0"); time.sleep(0.45); acc("0:13.4:0"); time.sleep(0.55); acc("0:9.8:0"); time.sleep(0.9)
        if i in (0, 4): log("after", i + 1, "movements:", count()); 
        if i == 4: shot("squats-5")
        if "GateActivity" not in front(): log("the gate closed after", i + 1, "movements"); break
    time.sleep(1.5); f = front(); shot("squats-end"); note("S-ten", "GateActivity" not in f, f"after ten squats in front: {f}; count {count()}")
    home(); time.sleep(2); o = list(a.values())[1]; open_app(o); g = gated(6); note("S-pass", g is None, f"another chosen app after the squats: {'opens' if g is None else 'gate after %s s' % g}")
    home(); clock(30); open_app(o); g = gated(8); note("S-clock", g is None, f"the clock set half an hour ahead: {'still open' if g is None else 'gate after %s s' % g}")


def whole(text):
    """Is all of the button with this text on the screen? Android cuts what it says of a button's size at the edge of what scrolls."""
    dens = int(sh("wm density").split()[-1]) / 160
    for n in tree().iter("node"):
        if n.get("package") == PKG and n.get("clickable") == "true" and any(text in (x.get("text"), x.get("content-desc")) for x in n.iter("node")):
            b = bounds(n); return (b[3] - b[1]) / dens > (62 if text in ("Start workout", "Do 10 squats") else 54)
    return False


def looks():
    """Its three pages on a phone on its side, with the camera hole and the three buttons there too, with large text and on a small phone: every button whole, without scrolling."""
    from t_looks import BUTTONS, GESTURES, LOOKS
    hole = "cmd overlay enable com.android.internal.display.cutout.emulation.hole", "cmd overlay disable com.android.internal.display.cutout.emulation.hole"
    both = lambda a, b: (f"{a[0]}; {b[0]}", f"{a[1]}; {b[1]}")
    c = begin()["Settings"]
    # The home screen doesn't turn, so the phone is turned once the gate is up.
    for name, side, (on, off) in (("plain", False, ("true", "true")), ("side", True, ("true", "true")), ("side-hole", True, hole), ("side-buttons", True, (BUTTONS, GESTURES)), ("side-font200", True, LOOKS["font200"]),
                                  ("side-small", True, LOOKS["small"]), ("font200", False, LOOKS["font200"]), ("small-font130", False, both(LOOKS["small"], LOOKS["font130"])), ("small", False, LOOKS["small"])):
        home(); sh(on); time.sleep(4); open_app(c); g = gated(); up = drawn(); bad = []
        if side: rotate()
        for page, first, want in (("choose", None, ("Start workout", "Do 10 squats", "Wait 30 seconds")), ("squats", "Do 10 squats", ("Back",)), ("wait", "Wait 30 seconds", ("Start workout", "Do 10 squats"))):
            if first and not may_tap(first, pkg=PKG): bad.append(f"{first} not found"); break
            time.sleep(1); shot(f"{name}-{page}"); bad += [f"{page}: {w}" for w in want if not whole(w)]
            if page == "squats": may_tap("Back", pkg=PKG)
        note(f"L-{name}", up and not bad, f"gate after {g} s; " + (f"not whole on the screen: {bad}" if bad else "every button whole on its three pages"))
        if side: rotate(False)
        home(); sh(off); time.sleep(3)


MANIFEST = """<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="qa.splash" android:versionCode="1" android:versionName="1">
<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/>
<application android:label="Slow start"><activity android:name=".First" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity>
<activity android:name=".Second" android:exported="false"/></application></manifest>"""
JAVA = """package qa.splash;
import android.app.Activity; import android.content.Intent; import android.os.*; import android.widget.TextView;
public class %s extends Activity { @Override protected void onCreate(Bundle b) { super.onCreate(b); TextView t = new TextView(this); t.setText("%s"); t.setTextSize(40); t.setPadding(60, 400, 60, 60); setContentView(t); %s } }"""


def slow_app():
    """A small app of our own whose start screen lasts as long as we say, and then opens its main screen, as many apps do."""
    import glob, os, subprocess, tempfile, zipfile
    sdk = os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"]; bt = sorted(glob.glob(sdk + "/build-tools/*"))[-1]; jar = sorted(glob.glob(sdk + "/platforms/android-3*/android.jar"))[-1]
    w = tempfile.mkdtemp(); run = lambda *a: subprocess.run(a, cwd=w, check=True, capture_output=True, text=True)
    open(w + "/AndroidManifest.xml", "w").write(MANIFEST)
    open(w + "/First.java", "w").write(JAVA % ("First", "Start screen", "new Handler(Looper.getMainLooper()).postDelayed(() -> { startActivity(new Intent(this, Second.class)); finish(); }, getIntent().getIntExtra(\"ms\", 1000));"))
    open(w + "/Second.java", "w").write(JAVA % ("Second", "The app itself, open and in use", ""))
    try:
        run("javac", "--release", "11", "-cp", jar, "-d", "out", "First.java", "Second.java")
        run(bt + "/d8", "--lib", jar, "--min-api", "26", "--output", ".", *[os.path.relpath(x, w) for x in glob.glob(w + "/out/qa/splash/*.class")])
        run(bt + "/aapt2", "link", "-o", "a.apk", "-I", jar, "--manifest", "AndroidManifest.xml")
        with zipfile.ZipFile(w + "/a.apk", "a") as z: z.write(w + "/classes.dex", "classes.dex")
        run(bt + "/zipalign", "-f", "4", "a.apk", "b.apk")
        run("keytool", "-genkeypair", "-keystore", "k.jks", "-storepass", "android", "-keypass", "android", "-alias", "a", "-dname", "CN=QA", "-keyalg", "RSA", "-validity", "100")
        run(bt + "/apksigner", "sign", "--ks", "k.jks", "--ks-pass", "pass:android", "b.apk")
    except subprocess.CalledProcessError as e:
        log("couldn't build:", e.cmd[0], e.stderr[-1500:], e.stdout[-800:]); raise
    log("test app", adb("install", "-r", w + "/b.apk"))


def late():
    """An app that opens a second screen of its own a moment after it starts."""
    slow_app(); begin(change=lambda d: d["settings"].update(gateApps=["qa.splash"]))
    for ms in (0, 200, 400, 700, 1000, 1500, 2500, 4000):
        out = []
        for r in range(4):
            sh("am force-stop qa.splash"); home(); time.sleep(2.5); sh(f"am start -n qa.splash/.First --ei ms {ms}"); g = gated(6); time.sleep(ms / 1000 + 2.5); f = front(); kept = "GateActivity" in f
            out.append("never came" if g is None else f"{g} s, stayed" if kept else f"{g} s, then covered")
            if not kept and r == 0: shot(f"covered-{ms}"); [log("   ", e) for e in events(8)]; time.sleep(10); log("    10 s later in front:", front())
        note(f"P1-second-screen-{ms}", all("stayed" in o for o in out), f"an app that opens its main screen {ms} ms after its start screen: gate {out}")


def main(what="apps"):
    install("new", clean=True)
    {"apps": apps, "rules": rules, "squats": squats, "late": late, "midnight": midnight, "inuse": inuse, "looks": looks}[what]()
    crashes("in " + what)
