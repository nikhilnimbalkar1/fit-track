"""After the chosen tests ran: how many passed, each failure in full, and the pictures asked for, printed as text."""
import base64, glob, io, os, sys
import xml.etree.ElementTree as ET

total = bad = 0
for f in sorted(glob.glob("app/build/test-results/testDebugUnitTest/*.xml")):
    s = ET.parse(f).getroot()
    n, skipped = int(s.get("tests", 0)), int(s.get("skipped", 0))
    failed = [c for c in s.iter("testcase") if c.find("failure") is not None]
    total += n
    bad += len(failed)
    print(f"{s.get('name', '').split('.')[-1]}: {n - len(failed) - skipped} of {n} passed, {s.get('time')} s")
    for c in failed:
        e = c.find("failure")
        lines = (e.text or e.get("message") or "").splitlines()
        # The reason, then only the lines of FitTrack's own code.
        why = [l for l in lines if not l.strip().startswith("at ")][:40]
        where = [l for l in lines if "app.fittrack" in l][:8]
        print(f"  FAILED {c.get('name')}\n    " + "\n    ".join(why + where))
print(f"TESTS {total - bad} of {total} passed")
# What was on the screen when a tap-through test failed.
for f in sorted(glob.glob("app/build/shots/fail-*.txt")):
    print("SCREEN", os.path.basename(f)[5:-4])
    print("\n".join("    " + l[:160] for l in open(f).read().splitlines()[:70]))

n = 0
for pattern in sys.argv[1:]:
    for f in sorted(glob.glob(f"app/build/shots/{pattern}")):
        if not f.endswith(".png"):
            continue
        from PIL import Image
        n += 1
        name = os.path.splitext(os.path.basename(f))[0]
        if "-bare" in name:  # kept as it is
            data, ext = open(f, "rb").read(), "png"
        else:
            im = Image.open(f).convert("RGB")
            im.thumbnail((760, 1400))
            b = io.BytesIO()
            im.save(b, "JPEG", quality=80)
            data, ext = b.getvalue(), "jpg"
        s = base64.b64encode(data).decode()
        print(f"@@IMG {n:03d}-{name}.{ext}")
        for i in range(0, len(s), 3000):
            print("@@B " + s[i:i + 3000])
        print("@@END", flush=True)
