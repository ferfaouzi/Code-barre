"""Renders the 512x512 Google Play icon (same design as the adaptive launcher icon)."""
import os
from PIL import Image, ImageDraw

S = 512
SCALE = S / 72.0  # the 72dp visible area of the 108dp adaptive icon
OFF = 18  # adaptive icon safe-zone offset (108-72)/2


def p(v):
    return (v - OFF) * SCALE


img = Image.new("RGBA", (S, S))
d = ImageDraw.Draw(img)
# diagonal blue gradient
for y in range(S):
    for x in range(0, S, 4):
        t = (x + y) / (2 * S)
        c = (int(0x3D + (0x0A - 0x3D) * t), int(0x8B + (0x47 - 0x8B) * t), int(0xFF + (0xC9 - 0xFF) * t), 255)
        d.line([(x, y), (x + 4, y)], fill=c)
W = (255, 255, 255, 255)
lw = int(4 * SCALE)
r = int(5 * SCALE)
# corners
for (x0, y0, dx, dy) in [(32, 32, 1, 1), (76, 32, -1, 1), (32, 76, 1, -1), (76, 76, -1, -1)]:
    X, Y = p(x0), p(y0)
    d.line([(X, Y + dy * 12 * SCALE), (X, Y), (X + dx * 12 * SCALE, Y)], fill=W, width=lw, joint="curve")
    d.ellipse([X - lw / 2, Y - lw / 2, X + lw / 2, Y + lw / 2], fill=W)
    for cx, cy in [(X, Y + dy * 12 * SCALE), (X + dx * 12 * SCALE, Y)]:
        d.ellipse([cx - lw / 2, cy - lw / 2, cx + lw / 2, cy + lw / 2], fill=W)


def rect(x, y, w, h, fill=W):
    d.rectangle([p(x), p(y), p(x + w) - 1, p(y + h) - 1], fill=fill)


BLUE = (0x1E, 0x6B, 0xFF, 255)
for (fx, fy) in [(39, 39), (59, 39), (39, 59)]:
    rect(fx, fy, 10, 10)
    rect(fx + 2, fy + 2, 6, 6, fill=None)
    d.rectangle([p(fx + 2), p(fy + 2), p(fx + 8) - 1, p(fy + 8) - 1], fill=img.getpixel((int(p(fx + 5)), int(p(fy + 1)))) if False else None)
# re-fill the finder holes with the local gradient color
for (fx, fy) in [(39, 39), (59, 39), (39, 59)]:
    for yy in range(int(p(fy + 2)), int(p(fy + 8))):
        for xx in range(int(p(fx + 2)), int(p(fx + 8))):
            t = (xx + yy) / (2 * S)
            img.putpixel((xx, yy), (int(0x3D + (0x0A - 0x3D) * t), int(0x8B + (0x47 - 0x8B) * t), int(0xFF + (0xC9 - 0xFF) * t), 255))
    rect(fx + 3.5, fy + 3.5, 3, 3)
for (x, w) in [(59, 1.6), (61.8, 0.9), (63.8, 2), (66.8, 0.9), (68.4, 0.6)]:
    rect(x, 59, w, 10)
for (x, y, w, h) in [(52, 39, 3, 3), (52, 45, 3, 4), (39, 52, 4, 3), (45, 52, 4, 3)]:
    rect(x, y, w, h)
d.rounded_rectangle([p(34), p(53.1), p(74), p(54.9)], radius=int(0.9 * SCALE), fill=(0x7F, 0xD8, 0xFF, 255))

out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "docs", "store", "icon_512.png")
img.save(out)
print("saved", out)
