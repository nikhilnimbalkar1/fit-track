"""Writes the preview renderer's geometry for every key pose, so a unit test can check the Kotlin engine draws the same."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from render import geometry

anims = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "anims.json")))
out = []
for a in anims:
    for i, f in enumerate(a["frames"]):
        ops = []
        for op in geometry(a, f):
            if op[0] == "line":
                ops.append(["line", op[1], op[2], op[3], op[4], op[5], op[6] == "back"])
            elif op[0] == "circle":
                ops.append(["head", op[1], op[2], op[3]])
            else:
                ops.append(["bell", op[1], op[2], op[3], op[4].startswith("bar"), op[4].endswith("_back")])
        out.append({"key": a["key"], "frame": i, "ops": ops})
json.dump(out, open(sys.argv[1], "w"))
print(len(out), "poses")
