"""L: today's status on the lock screen: on, with new numbers, over midnight, with a photo, off again; the home wallpaper must stay."""
import time
import lib, fix
from lib import *

MON = "2027-01-04"


def walls():
    out = sh("dumpsys wallpaper"); keep = [l.strip() for l in out.splitlines() if any(k in l for k in ("wallpaper state", "mWhich", "mWallpaperId", "id=", "mCropHint", "name="))]
    return " / ".join(keep)[:500], sh("ls -la /data/system/users/0/ | grep -i wallpaper | awk '{print $5, $6, $7, $8}'").replace("\n", " ; ")


def lock_shot(name):
    sh("input keyevent KEYCODE_SLEEP"); time.sleep(2.5); sh("input keyevent KEYCODE_WAKEUP"); time.sleep(2.2); shot(name); sh("wm dismiss-keyguard"); time.sleep(1.2)


def l1():
    lock_shot("lock-before"); a = walls(); log("before", a); home(); shot("home-before"); launch(2)
    settings("Hard to ignore"); flip("Status on lock screen"); time.sleep(0.6); shot("lock-ask"); dump("asking"); tap("Replace"); time.sleep(4); b = walls(); log("after", b); home(); time.sleep(2); shot("home-after"); lock_shot("lock-on"); note("L1", a[1] != b[1], f"wallpaper files before {a[1]}, after {b[1]}")
    launch(2); tab("Food"); tap("More water") if see("More water") else None; tab("Workout"); may_tap("Done", wait=2); home(); time.sleep(3.5); lock_shot("lock-after-water")
    set_date(f"{MON} 23:59:40"); time.sleep(3); lock_shot("lock-before-midnight"); time.sleep(110); log(sh("date")); lock_shot("lock-after-midnight"); time.sleep(120); log(sh("date")); lock_shot("lock-after-midnight-4min")
    launch(2); settings("Hard to ignore"); flip("Status on lock screen"); time.sleep(4); c = walls(); home(); lock_shot("lock-off"); note("L1-off", None, f"switched off: {c[1]}")


def l2():
    # A photo of 4000 by 6000, made here.
    from PIL import Image
    im = Image.effect_noise((600, 900), 90).convert("RGB").resize((4000, 6000)); im.save("/tmp/big.jpg", quality=80); adb("push", "/tmp/big.jpg", "/sdcard/Pictures/big.jpg"); sh("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/big.jpg"); time.sleep(2)
    settings("Hard to ignore"); flip("Status on lock screen"); tap("Replace"); time.sleep(3); tap("Choose a photo"); time.sleep(3); shot("photo-picker"); dump("photo picker", None)
    b = next((b for t, c, b, n in items() if "Photo taken" in c or "photo" in c.lower() and b[1] > 500), None)
    click((b[0] + b[2]) // 2, (b[1] + b[3]) // 2) if b else click(180, 900); time.sleep(5); shot("photo-chosen"); home(); time.sleep(3); lock_shot("lock-photo"); note("L2", bool(data()["settings"].get("lockPhoto")), f"photo kept as {data()['settings'].get('lockPhoto')}; files {sh(f'ls -la /data/data/{PKG}/files | tail -n +2')[:300]}")
    sh("cmd uimode night yes"); time.sleep(2); launch(2); home(); time.sleep(4); lock_shot("lock-photo-dark"); sh("cmd uimode night no")
    sh(f"rm /data/data/{PKG}/files/lock-*.jpg"); launch(2); tab("Food"); may_tap("More water", wait=2); home(); time.sleep(4); lock_shot("lock-photo-gone"); note("L2-gone", not crashes("photo file gone"), "the photo's file is gone: no crash")


def l3():
    sh("cmd user set-user-restriction --user 0 no_set_wallpaper 1 || pm set-user-restriction no_set_wallpaper 1"); launch(2); settings("Hard to ignore"); flip("Status on lock screen"); may_tap("Replace", wait=2); time.sleep(4); shot("lock-restricted"); note("L3", running() and not crashes("wallpaper not allowed"), f"where wallpapers may not be changed: app running {running()}, says {' | '.join(words())[:200]}"); sh("cmd user set-user-restriction --user 0 no_set_wallpaper 0 || pm set-user-restriction no_set_wallpaper 0")


def parts():
    install("2.6", clean=True); set_date(MON + " 10:00:00"); sh("locksettings set-disabled false; svc power stayon false")
    b = lambda: fix.month(MON, 10)
    for id, fn in (("L1", l1), ("L2", l2), ("L3", l3)):
        part(id, fn, start=b)
