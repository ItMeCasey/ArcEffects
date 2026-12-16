"""Draws the Arc Effects logo: an energy orb with arcs jumping off it, 32x32 pixel art. Run from the repository root."""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw

N = 32
img = Image.new("RGBA", (N, N))
px = img.load()

def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))

for y in range(N):
    for x in range(N):
        cut = min(x, N - 1 - x) + min(y, N - 1 - y)
        if cut < 4:
            continue
        d = math.hypot(x - 15.5, y - 15.5)
        c = mix((52, 26, 92), (15, 14, 26), min(1, d / 19))
        if d < 15:
            c = mix((150, 45, 210), c, (d / 15) ** 0.7)
        px[x, y] = (*c, 255)

draw = ImageDraw.Draw(img)
rng = random.Random(7)
for i in range(6):
    a = i * math.tau / 6 + 0.35
    pts = []
    for k in range(5):
        r = 6 + k * 2.3
        j = 0 if k == 0 else rng.uniform(-0.22, 0.22)
        pts.append((round(15.5 + math.cos(a + j) * r), round(15.5 + math.sin(a + j) * r)))
    color = (22, 184, 232, 255) if i % 2 else (255, 46, 92, 255)
    draw.line(pts, fill=color)
    draw.line(pts[:3], fill=(216, 255, 255, 255) if i % 2 else (255, 201, 192, 255))
    px[pts[-1]] = (255, 255, 255, 255)

for y in range(N):
    for x in range(N):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < 7.3:
            lit = math.hypot(x - 13.2, y - 13.0) / 9
            stops = [(255, 255, 255), (255, 214, 250), (240, 105, 235), (155, 40, 200), (84, 20, 135)]
            t = min(0.999, lit) * (len(stops) - 1)
            px[x, y] = (*mix(stops[int(t)], stops[int(t) + 1], t - int(t)), 255)
        elif d < 8.3:
            px[x, y] = (42, 10, 70, 255)

out = Path("branding/icon")
out.mkdir(parents=True, exist_ok=True)
for size in (32, 64, 128, 256, 512, 1024):
    img.resize((size, size), Image.NEAREST).save(out / f"icon_{size}.png")
img.resize((256, 256), Image.NEAREST).save(out / "arceffects_logo.png")
print("wrote branding/icon")
