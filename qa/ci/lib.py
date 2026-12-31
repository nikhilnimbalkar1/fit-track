"""Helpers for driving FitTrack on an emulator: adb, taps by text, screenshots into the log, dates and app data."""
import base64
import io
import json
import os
import re
import subprocess
import time
import traceback
import xml.etree.ElementTree as ET

PKG = "app.fittrack"
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SERIAL = os.environ.get("ANDROID_SERIAL", "emulator-5554")
APKS = {"2.3": "ae46b94", "2.4": "78e6863", "2.5": "5d9370b", "2.5.1": "82d9a1a", "2.5.2": "5adf1f1", "2.6": "0cdc94a"}
DATA = f"/data/data/{PKG}/files/fittrack.json"
d = None
_n = 0
_results = []
_t0 = time.time()


def log(*a):
    print(f"[{time.time() - _t0:6.1f}]", *a, flush=True)


def adb(*args, timeout=120, check=False, binary=False):
    r = subprocess.run(["adb", "-s", SERIAL, *args], capture_output=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(f"adb {args}: {r.stdout.decode(errors='replace')} {r.stderr.decode(errors='replace')}")
    return r.stdout if binary else (r.stdout.decode(errors="replace") + r.stderr.decode(errors="replace")).strip()


def sh(cmd, timeout=120):
    return adb("shell", cmd, timeout=timeout)


def connect():
    global d
    import uiautomator2 as u2
    d = u2.connect(SERIAL)
    d.settings["wait_timeout"] = 6
    return d


def start(name):
    log(f"=== {name} ===")
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    log("Android", sh("getprop ro.build.version.release"), "API", sh("getprop ro.build.version.sdk"), sh("getprop ro.build.fingerprint"))
    sh("settings put global auto_time 0; settings put global auto_time_zone 0")
    sh("cmd alarm set-timezone Asia/Kolkata || setprop persist.sys.timezone Asia/Kolkata")
    # The emulator's own home screen can hang while it starts on a slow machine; its message would cover the app.
    sh("settings put global hide_error_dialogs 1")
    # The size and density of the phone in question: 1080 by 2340 at 450 dpi, so 384 by 832 dp.
    sh("wm size 1080x2340; wm density 450")
    sh("settings put system screen_off_timeout 1800000; svc power stayon true; locksettings set-disabled true")
    sh("input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    settle()
    connect()
    calm()
    log("date", sh("date"), "launcher", sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1"))


def settle(limit=90):
    """Waits until the emulator has finished starting: its processors are no longer all busy."""
    end = time.time() + limit
    while time.time() < end:
        a = [int(x) for x in sh("head -1 /proc/stat").split()[1:9]]
        time.sleep(2)
        b = [int(x) for x in sh("head -1 /proc/stat").split()[1:9]]
        busy = 1 - (b[3] - a[3]) / max(1, sum(b) - sum(a))
        if busy < 0.35:
            log(f"settled, processors {busy:.0%} busy")
            return
    log("still busy, going on")


def calm():
    """Closes "... isn't responding" messages of other apps."""
    for _ in range(4):
        ws = [(t, b) for t, c, b, n in items("android")]
        if not any("responding" in t or "keeps stopping" in t for t, b in ws):
            return
        log("closing a message:", " | ".join(t for t, b in ws))
        b = next((b for t, b in ws if t in ("Wait", "Close app", "Close")), None)
        if not b: return
        click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
        time.sleep(1.5)


# --- screenshots and what's on screen -------------------------------------------------------------------------------

def shot(name, width=540, quality=70):
    """Takes a screenshot and prints it into the log as base64, to be decoded where the log is read."""
    global _n
    from PIL import Image
    _n += 1
    raw = adb("exec-out", "screencap", "-p", binary=True)
    try:
        im = Image.open(io.BytesIO(raw)).convert("RGB")
    except Exception as e:
        log("no screenshot:", e)
        return
    im = im.resize((width, int(im.height * width / im.width)))
    b = io.BytesIO()
    im.save(b, "JPEG", quality=quality)
    s = base64.b64encode(b.getvalue()).decode()
    print(f"@@IMG {_n:03d}-{name}.jpg")
    for i in range(0, len(s), 3000):
        print("@@B " + s[i:i + 3000])
    print("@@END", flush=True)


def tree():
    for _ in range(4):
        try:
            return ET.fromstring(d.dump_hierarchy())
        except Exception as e:
            err = e
            time.sleep(1)
            connect()
    raise err


def bounds(n):
    m = re.findall(r"-?\d+", n.get("bounds", "[0,0][0,0]"))
    return tuple(int(x) for x in m[:4])


def items(pkg=None):
    """Everything with text or a description that is on screen, top to bottom."""
    out = []
    for n in tree().iter("node"):
        if pkg and n.get("package") != pkg:
            continue
        t, c = n.get("text", ""), n.get("content-desc", "")
        if t or c:
            out.append((t, c, bounds(n), n))
    return out


def words(pkg=PKG):
    seen = []
    for t, c, b, n in items(pkg):
        w = t or f"<{c}>"
        seen.append(w)
    return seen


def dump(title="screen", pkg=None):
    log(f"-- {title}: " + " | ".join(words(pkg)))


def find(text, exact=True, pkg=None):
    low = text.lower()
    for t, c, b, n in items(pkg):
        for w in (t, c):
            if (w == text) if exact else (low in w.lower()):
                if b[2] > b[0] and b[3] > b[1]:
                    return b, n
    return None


def see(text, exact=False, wait=0, pkg=None):
    end = time.time() + wait
    while True:
        if find(text, exact, pkg):
            return True
        if time.time() >= end:
            return False
        time.sleep(0.4)


def click(x, y):
    sh(f"input tap {int(x)} {int(y)}")


def flip(title):
    """Turns the switch in the row with this title; a section may have the same title, so the lowest one counts."""
    bs = [b for t, c, b, n in items(PKG) if t == title]
    if not bs:
        tap(title, scroll=True); return
    b = max(bs, key=lambda x: x[1])
    log(f"switch '{title}'")
    click(930, (b[1] + b[3]) // 2)
    time.sleep(1.2)


def tap(text, exact=True, wait=6, scroll=False, pkg=None, long=False, quiet=False):
    """Taps the middle of the first thing with this text or description."""
    end = time.time() + wait
    swipes = 0
    passed = []
    while True:
        f = find(text, exact, pkg)
        if f:
            b = f[0]
            x, y = (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
            if scroll and y > 1990 and swipes < 14 and text not in ("Today", "Workout", "Food", "Progress") and find("Progress", pkg=PKG) and find("Food", pkg=PKG):
                up(450); swipes = 14; end = time.time() + 1.5; continue  # its middle is under the four tabs
            if not quiet:
                log(f"tap '{text}' at {x},{y}")
            if long:
                sh(f"input swipe {x} {y} {x} {y} 900")
            else:
                click(x, y)
            time.sleep(0.9)
            return True
        if scroll and swipes < 14:
            ws = words() or words(None)  # another app's window, such as the one files are picked in
            if passed[-1:] == [ws]:
                swipes = 14; continue  # the end of the page
            passed.append(ws)
            up(900, 1450 if "Undo" in ws else 1700)  # a message at the bottom would take the swipe
            swipes += 1
            end = time.time() + 1.5
            continue
        if time.time() >= end:
            calm()
            if find(text, exact, pkg): continue
            if passed: log(f"looked for '{text}' through:", " || ".join(dict.fromkeys(w for ws in passed for w in ws))[:1800])
            raise RuntimeError(f"'{text}' isn't on screen: " + " | ".join(words()))
        time.sleep(0.4)


def may_tap(text, exact=True, wait=2, **k):
    try:
        return tap(text, exact, wait, **k)
    except RuntimeError:
        return False


def up(px=1100, start=1700):
    sh(f"input swipe 540 {start} 540 {start - px} 350")
    time.sleep(0.7)


def down(px=1100):
    sh(f"input swipe 540 {700} 540 {700 + px} 350")
    time.sleep(0.7)


def top():
    # On the Android 8 emulator a frame takes 130 ms: a swipe of 150 ms has no movement in it there, so it counts as a tap.
    ms = 150 if int(sh("getprop ro.build.version.sdk")) >= 29 else 500
    for _ in range(5):
        sh(f"input swipe 540 700 540 2000 {ms}")
    time.sleep(0.8)


def back():
    sh("input keyevent KEYCODE_BACK")
    time.sleep(0.9)


def home():
    sh("input keyevent KEYCODE_HOME")
    time.sleep(1.2)


def fields():
    return [(bounds(n), n) for n in tree().iter("node") if n.get("class") == "android.widget.EditText"]


def fill(i, value):
    """Puts a value into the i-th text field, the way a keyboard's paste would."""
    if i: keyboard_away()  # the keyboard of the field before often covers this one
    e = d(className="android.widget.EditText", instance=i)
    if not e.exists(timeout=2):
        # The keyboard of the field before covers this one, or it's further down.
        keyboard_away()
        if not e.exists(timeout=1): up(300)
    e.click()
    time.sleep(0.3)
    before = None
    for go in range(3):
        try:
            if before is None: before = e.get_text()
            e.set_text(value); time.sleep(0.4)
            # While the keyboard is just coming up, Android sometimes drops it.
            if go == 2 or before == value or e.get_text() != before: break
            log("field", i, "still says", repr(before)[:60]); time.sleep(0.8)
        except Exception:
            if go == 2: raise
            log("the keyboard hides field", i)
            keyboard_away(); time.sleep(0.8)


def typed(value):
    """Types on the keyboard, letter by letter."""
    sh("input text '" + value.replace(" ", "%s").replace("'", "") + "'")
    time.sleep(0.5)


def keyboard_away():
    if "mInputShown=true" in sh("dumpsys input_method | grep mInputShown"):
        back()


# --- the app --------------------------------------------------------------------------------------------------------

def apk(version):
    """The new build and the released ones, all signed with the key of this run. "dist" is the file as it will be published, "dist-2.6" as 2.6 was."""
    if version == "dist":
        return f"{ROOT}/dist/FitTrack.apk"
    if version.startswith("dist-"):
        p = f"/tmp/{version}.apk"
        with open(p, "wb") as f:
            f.write(subprocess.run(["git", "-C", ROOT, "show", f"{APKS[version[5:]]}:dist/FitTrack.apk"], capture_output=True, check=True).stdout)
        return p
    p = f"/tmp/apks/{version}.apk"
    if os.path.exists(p):
        return p
    p = f"/tmp/FitTrack-{version}.apk"
    if not os.path.exists(p):
        with open(p, "wb") as f:
            f.write(subprocess.run(["git", "-C", ROOT, "show", f"{APKS[version]}:dist/FitTrack.apk"], capture_output=True, check=True).stdout)
    return p


def install(version="new", clean=False, notify=True):
    if clean:
        adb("uninstall", PKG)
    out = adb("install", "-r", "-t", apk(version), timeout=300)
    log("install", version, out[-120:])
    if notify:
        sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    log("installed:", sh(f"dumpsys package {PKG} | grep -E 'versionName|versionCode' | head -2"))


def launch(wait=3.0, fresh=False):
    """Opens the app the way its icon does; fresh leaves nothing of an earlier test on top of it, like the voice window."""
    out = sh(f"am start -W {'--activity-clear-task ' if fresh else ''}-a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {PKG}/.MainActivity")
    time.sleep(wait)
    return out


def stop():
    sh(f"am force-stop {PKG}")
    time.sleep(0.5)


def kill():
    """What Android does when it needs memory: the app goes to the background, its process ends, its task stays."""
    home()
    time.sleep(1.5)
    sh(f"am kill {PKG}")
    time.sleep(1)
    alive = sh(f"pidof {PKG}")
    if alive:
        log("still alive after am kill, stopping its process", alive)
        sh(f"kill -9 {alive}")
        time.sleep(1)
    log("process now:", sh(f"pidof {PKG}") or "gone")


def version_name():
    """The version being tested, as the project's build file says."""
    return re.search(r'versionName = "(.+?)"', open(f"{ROOT}/app/build.gradle.kts", encoding="utf-8").read()).group(1)


def running():
    return bool(sh(f"pidof {PKG}"))


def data():
    try:
        return json.loads(sh(f"cat {DATA}"))
    except Exception as e:
        log("no data file:", e)
        return None


def write_data(obj):
    """Replaces the app's data with this object, or this text, while the app is stopped."""
    stop()
    text = obj if isinstance(obj, str) else json.dumps(obj, ensure_ascii=False)
    with open("/tmp/data.json", "w") as f:
        f.write(text)
    adb("push", "/tmp/data.json", "/data/local/tmp/data.json")
    own = sh(f"stat -c %U:%G /data/data/{PKG}")
    sh(f"mkdir -p /data/data/{PKG}/files && cp /data/local/tmp/data.json {DATA} && chown -R {own} /data/data/{PKG}/files && chmod 700 /data/data/{PKG}/files && restorecon -R /data/data/{PKG}/files")


def setup(name="Test Person", age="30", height="175", weight="82", goal="75", program=None, before_finish=None, shots=False):
    """Goes through the guided setup by hand."""
    tap("Let's go", wait=15)
    if shots: shot("setup-1")
    fill(0, name); fill(1, age); fill(2, height)
    keyboard_away()
    tap("Male"); tap("Next")
    fill(0, weight); fill(1, goal)
    keyboard_away()
    if shots: shot("setup-2")
    tap("Next")
    if shots: shot("setup-3")
    if program: program()
    tap("Next")
    if shots: shot("setup-4")
    if before_finish: before_finish()
    tap("Next")
    if shots: shot("setup-5")
    tap("Next")
    if shots: shot("setup-6")
    tap("Skip")
    if shots: shot("setup-7")
    tap("Start using FitTrack")
    time.sleep(2)


def tab(name):
    """One of the four tabs at the bottom: the lowest thing on screen with this name. Leaves an inner page first."""
    for i in range(8):
        its = items(PKG); shown = {t for t, c, b, n in its}
        if {"Today", "Workout", "Food", "Progress"} <= shown or i == 7: break
        if "Save your changes?" in shown: tap("Discard"); time.sleep(0.6); continue
        log("no tabs on this page, so Back"); back()
    best = None
    for t, c, b, n in its:
        if t == name and (best is None or b[1] > best[1]):
            best = b
    if not best:
        raise RuntimeError(f"no tab {name}: " + " | ".join(words()))
    click((best[0] + best[2]) // 2, (best[1] + best[3]) // 2)
    time.sleep(1.2)


def which_tab():
    """The tab that is lit: its label is selected."""
    for n in tree().iter("node"):
        if n.get("selected") == "true" and n.get("package") == PKG:
            ws = [x.get("text") for x in n.iter("node") if x.get("text")]
            for w in ws:
                if w in ("Today", "Workout", "Food", "Progress") and bounds(n)[1] > 1900:
                    return w
    return "?"


def food_day():
    """The day that is chosen in Food's strip of days, by its description."""
    for n in tree().iter("node"):
        if n.get("selected") == "true" and n.get("package") == PKG and bounds(n)[1] < 1200:
            ds = [x.get("content-desc") for x in n.iter("node") if x.get("content-desc")]
            ts = [x.get("text") for x in n.iter("node") if x.get("text")]
            if ds or ts:
                return " / ".join(ds + ts)
    return "?"


def fab():
    """The big "Log food" button at the bottom right of Food. Screen readers get no name for it, so it's found by its place."""
    for n in tree().iter("node"):
        b = bounds(n)
        if n.get("clickable") == "true" and n.get("package") == PKG and b[0] > 480 and 1650 < b[1] < 2120 and b[2] - b[0] > 250 and not any(x.get("text") or x.get("content-desc") for x in n.iter("node")):
            log("tap the Log food button (it has no name) at", b)
            click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
            time.sleep(1.5)
            return True
    if find("Log food"):
        return tap("Log food")
    log("no nameless button found, tapping where it is")
    click(835, 1905)
    time.sleep(1.5)
    return True


def set_date(text):
    """Sets the phone's date and time, given as '2026-12-29 20:00:00' in the phone's own time zone."""
    m, dd = text[5:7], text[8:10]
    y, hh, mm, ss = text[:4], text[11:13], text[14:16], text[17:19] or "00"
    out = sh(f"date {m}{dd}{hh}{mm}{y}.{ss}")
    time.sleep(1.5)
    log("date is now", sh("date"))


def crashes(when=""):
    """Whether FitTrack has crashed since the last look; prints why."""
    out = adb("logcat", "-d", "-b", "crash")
    mine = "\n".join(l for l in out.splitlines() if l.strip())
    if PKG in mine:
        log(f"!! CRASH in FitTrack {when}")
        # What went wrong is at the beginning, where it went wrong further down.
        print(mine if len(mine) < 7000 else mine[:3000] + "\n…\n" + mine[-4000:], flush=True)
        adb("logcat", "-b", "crash", "-c")
        return True
    if when == "at the end":
        for f in sh("ls /data/anr 2>/dev/null").split():
            if PKG in sh(f"head -c 3000 /data/anr/{f}"):
                log("!! FitTrack stopped responding:", f)
                print(sh(f"head -c 6000 /data/anr/{f}"), flush=True)
    return False


def stalls():
    """What the phone's own log says about apps that kept it waiting, and which window is in front."""
    out = adb("logcat", "-d", "-t", "6000").splitlines()
    said = [l for l in out if re.search(r"ANR in|InputDispatcher|not responding|Skipped \d+ frames|Davey|stale", l)]
    log("the phone's log:\n" + "\n".join(said[-25:]))
    log("in front:", sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp|mInputMethodTarget' | head -5"))


only = []


def part(id, fn, start=None, launch_wait=2.5, tab_name=None):
    """One check on its own: starts from the given data, and if a step can't be done, notes it with a screenshot and lets the next one go on."""
    if only and not any(id.startswith(o) for o in only):
        return
    log(f"---- {id} {fn.__name__}")
    try:
        if start is not None:
            write_data(start() if callable(start) else start)
            launch(launch_wait, fresh=True)
            if tab_name: tab(tab_name)
        fn()
    except Exception as e:
        traceback.print_exc()
        shot(f"{id}-stuck")
        dump(f"{id} stuck")
        note(id, False, f"COULDN'T FINISH {fn.__name__}: {type(e).__name__} {str(e)[:260]}")
    if crashes(id):
        note(id, False, "FitTrack crashed here")


def rotate(on=True):
    sh(f"settings put system accelerometer_rotation 0; settings put system user_rotation {1 if on else 0}")
    time.sleep(2.2)


def texts():
    """The text fields on screen and what's in them."""
    return [n.get("text", "") for b, n in fields()]


def enabled(text, exact=True):
    """Whether the button with this text can be pressed."""
    for n in tree().iter("node"):
        if n.get("clickable") == "true" or n.get("class") == "android.widget.Button":
            ws = [x.get("text") or x.get("content-desc") for x in n.iter("node") if x.get("text") or x.get("content-desc")]
            if any((w == text) if exact else (text.lower() in w.lower()) for w in ws):
                return n.get("enabled") == "true"
    return None


def notifications():
    """FitTrack's notifications that are showing: channel, title and text."""
    out = sh("dumpsys notification --noredact")
    got = []
    for block in re.split(r"\n\s+NotificationRecord\(", out)[1:]:
        if f"pkg={PKG}" not in block[:400]: continue
        title = re.search(r"android.title=\S+ \((.*?)\)\n", block)
        text = re.search(r"android.text=\S+ \((.*?)\)\n", block)
        chan = re.search(r"channel=(\S+)", block)
        got.append(f"[{chan.group(1) if chan else '?'}] {title.group(1) if title else '-'} / {text.group(1) if text else '-'}")
    return sorted(set(got))


def swipe_left(y, px=700):
    sh(f"input swipe 900 {y} {900 - px} {y} 300")
    time.sleep(0.6)


def snack():
    """The message at the bottom, when one is showing."""
    for t, c, b, n in items(PKG):
        if t == "Undo":
            return True
    return False


def menu(item):
    tap("Open menu"); time.sleep(0.4)
    tap(item); time.sleep(1.2)


def settings(item=None):
    tab("Today")
    top()
    menu("Settings")
    if item:
        tap(item, scroll=True); time.sleep(1)


def note(id, ok, text):
    """One line of the coverage list: passed, failed or just something seen."""
    word = {True: "PASS", False: "FAIL", None: "SEEN"}[ok]
    _results.append((id, word, text))
    log(f"## {id} {word}: {text}")


def summary():
    """Prints every line again, together. True if nothing failed."""
    print("==== RESULTS ====")
    for r in _results:
        print(" ".join(r))
    count = {w: len([1 for r in _results if r[1] == w]) for w in ("PASS", "FAIL", "SEEN")}
    print(f"==== END: {count['PASS']} passed, {count['FAIL']} failed, {count['SEEN']} to look at ====", flush=True)
    return not count["FAIL"]
