"""Contact sheet: every motion (or every exercise) at three moments, to check them by eye."""
import json, os, sys
from PIL import Image, ImageDraw
import solid

def sheet(items, out, cols=6, size=150):
    """items: list of (label, anim dict)."""
    rows = (len(items) + cols - 1) // cols
    W = cols * (3 * size + 10)
    img = Image.new("RGB", (W, rows * (size + 16)), "white")
    g = ImageDraw.Draw(img)
    for i, (label, a) in enumerate(items):
        c, r = i % cols, i // cols
        x, y = c * (3 * size + 10), r * (size + 16)
        for k, u in enumerate((0.0, 0.25, 0.5) if a["loop"] == "pingpong" else (0.0, 0.33, 0.66)):
            img.paste(solid.render_frame(a, u, size), (x + k * size, y + 14))
        g.text((x + 2, y + 1), label[:70], fill=(0, 0, 0))
    img.save(out)

if __name__ == "__main__":
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import anims, moves  # noqa
    keys = sys.argv[2:] or list(anims.A.keys())
    sheet([(k, anims.A[k]) for k in keys], sys.argv[1])
    print(len(keys))
