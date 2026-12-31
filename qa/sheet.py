#!/usr/bin/env python3
"""sheet.py out.jpg columns width picture...: puts several screenshots side by side, each under its name."""
import os
import sys

from PIL import Image, ImageDraw


def main(out, columns, width, *files):
    columns, width, pictures = int(columns), int(width), []
    for f in files:
        im = Image.open(f).convert("RGB")
        pictures.append((os.path.splitext(os.path.basename(f))[0], im.resize((width, im.height * width // im.width))))
    height = max(im.height for _, im in pictures) + 22
    rows = (len(pictures) + columns - 1) // columns
    sheet = Image.new("RGB", (columns * (width + 8), rows * (height + 8)), "white")
    draw = ImageDraw.Draw(sheet)
    for i, (name, im) in enumerate(pictures):
        x, y = i % columns * (width + 8), i // columns * (height + 8)
        draw.text((x + 2, y + 4), name[:width // 6], fill="black")
        sheet.paste(im, (x, y + 20))
    sheet.save(out, quality=82)
    print(out, sheet.size)


if __name__ == "__main__":
    main(*sys.argv[1:])
