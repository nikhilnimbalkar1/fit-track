"""Every exercise at the far end of its motion, with its name, to check the matching by eye."""
import json, os, sys
from PIL import Image, ImageDraw
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import solid

assets = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets")
anims = {a["key"]: a for a in json.load(open(os.path.join(assets, "anims.json")))}
ex = json.load(open(os.path.join(assets, "exercises.json")))
cols, size, per = 8, 140, 96
sel = sys.argv[2:] if len(sys.argv) > 2 else None
items = [e for e in ex if not sel or any(s.lower() in e["n"].lower() for s in sel)]
for page in range(0, len(items), per):
    chunk = items[page:page + per]
    rows = (len(chunk) + cols - 1) // cols
    img = Image.new("RGB", (cols * (size + 6), rows * (size + 26)), "white")
    g = ImageDraw.Draw(img)
    for i, e in enumerate(chunk):
        a = dict(solid.resolve(anims, e["a"]))
        a["lit"] = solid.lit_for(e["pm"])
        x, y = (i % cols) * (size + 6), (i // cols) * (size + 26)
        img.paste(solid.render_frame(a, 0.5 if a["loop"] == "pingpong" else 0.25, size), (x, y + 24))
        g.text((x + 1, y), e["n"][:26], fill=(0, 0, 0))
        g.text((x + 1, y + 11), (e["a"] + " " + e["eq"])[:28], fill=(120, 60, 0))
    img.save(f"{sys.argv[1]}{page // per}.png")
print(len(items))
