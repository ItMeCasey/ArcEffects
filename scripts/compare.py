"""Draws Arc Driller and Arc Rifle's own effects and Arc Effects' reproduction of them, then measures the difference.

    python scripts/compare.py <folder with the arcdriller and arcrifle NeoForge 26.3 jars>

Every scene is rendered three times in one frozen tick: the real mod, Arc Effects, and neither. Sheets and numbers go to
art/compare/.
"""
import os
import subprocess
import sys
import time
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "neoforge-26.3"
RUN = FOLDER / "run"
SHOTS = RUN / "screenshots"
OUT = ROOT / "art" / "compare"
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = "AETest"
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
jars = Path(sys.argv[1]).resolve().as_posix()

for old in SHOTS.glob("arcfx_cmp_*.png"):
    old.unlink()


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", str(TOOLS / "launch-isolated.ps1"), "-Desktop", DESKTOP,
                    "-WorkDir", str(ROOT), *args], stdout=subprocess.DEVNULL, check=False)


gradle = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{(TOOLS / "gradle-slot.sh").as_posix()}" ./gradlew'
command = (f'cd /d "{FOLDER}" && set "ARCEFFECTS_GALLERY=compare"&& '
           f'{gradle} runClient -PdevTools "-PcompareDir={jars}" --no-daemon')
if LOG.exists():
    LOG.unlink()
launcher("-Run", "-RunDir", str(RUN), "-Command", command)
result, text = 1, ""
try:
    deadline = time.time() + 900
    while time.time() < deadline:
        time.sleep(3)
        text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
        if "ARCEFFECTS-GALLERY done" in text:
            result = 0
            time.sleep(8)
            break
        if "BUILD FAILED" in text or "BUILD SUCCESSFUL" in text or "Crash report" in text:
            break
finally:
    launcher("-Kill")

if result:
    lines = [l[:300] for l in text.splitlines() if any(k in l for k in ("Exception", "Caused by", "FAILED", "error:", "Compare.java", "Missing"))]
    print("\n".join(lines[-30:]))
    sys.exit(1)

OUT.mkdir(parents=True, exist_ok=True)
for scene in ["drill_bare", "drill_upgraded", "drill_third_person", "rifle", "items"]:
    a, b, none = (Image.open(SHOTS / f"arcfx_cmp_{scene}_{k}.png").convert("RGB") for k in "ab0")

    def mask(img):
        return ImageChops.difference(img, none).convert("L").point(lambda v: 255 if v > 12 else 0)

    ma, mb = mask(a), mask(b)
    effect = ImageChops.lighter(ma, mb)
    n = effect.histogram()[255]
    diff = ImageChops.difference(a, b)
    worst = diff.convert("L")
    off = ImageChops.multiply(worst.point(lambda v: 255 if v > 24 else 0), effect).histogram()[255]
    match = 100.0 * (1 - off / n) if n else 0.0
    print(f"{scene:20s} effect pixels: real {ma.histogram()[255]:7d}  arc effects {mb.histogram()[255]:7d}  matching {match:6.2f}%")

    w, h = a.width // 3, a.height // 3
    sheet = Image.new("RGB", (w * 3, h + 22), "white")
    draw = ImageDraw.Draw(sheet)
    for i, (label, img) in enumerate([("Current mod", a), ("Arc Effects", b),
                                      (f"Difference x4  ({match:.1f}% of effect pixels match)", diff.point(lambda v: min(255, v * 4)))]):
        sheet.paste(img.resize((w, h)), (i * w, 22))
        draw.text((i * w + 6, 5), label, fill="black")
    sheet.save(OUT / f"{scene}.png")
