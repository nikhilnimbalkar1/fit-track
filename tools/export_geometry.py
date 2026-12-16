"""Writes the reference skeleton (every joint) for every key pose of every animation, so a unit test can check
the Kotlin engine places the body exactly as the preview renderer does."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import solid

anims = {a["key"]: a for a in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "anims.json")))}
NAMES = ["hip", "sh", "head", "sh1", "sh2", "hp1", "hp2", "k1", "a1", "t1", "k2", "a2", "t2", "e1", "w1", "e2", "w2"]
out = []
for key in anims:
    a = solid.resolve(anims, key)
    for i, f in enumerate(a["frames"]):
        s = solid.skeleton(a, f)
        out.append({"key": key, "frame": i, "j": [round(c, 4) for n in NAMES for c in s[n]]})
json.dump(out, open(sys.argv[1], "w"), separators=(",", ":"))
print(len(out), "poses")
