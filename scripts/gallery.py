"""Plays effects on a real client (hidden, muted), saves a frame of each, and builds contact sheets in art/frames/.

    python scripts/gallery.py                      every preset, night and day
    python scripts/gallery.py plasma,dome          only these
    python scripts/gallery.py fire@2070FF         a preset in another color
    python scripts/gallery.py bench                frame rate with and without lasting effects
    python scripts/gallery.py plasma,fp_helix day   only these, in daylight ("fp_" is first person, from the hand)
"""
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "neoforge-26.3"
RUN = FOLDER / "run"
SHOTS = RUN / "screenshots"
OUT = ROOT / "art" / "frames"
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = "AETest"
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"

names = sys.argv[1] if len(sys.argv) > 1 else "all"
times = sys.argv[2] if len(sys.argv) > 2 else "night,day"

RUN.mkdir(parents=True, exist_ok=True)
options = RUN / "options.txt"
wanted = {"tutorialStep": "none", "onboardAccessibility": "false", "skipMultiplayerWarning": "true", "joinedFirstServer": "true"}
lines = options.read_text().splitlines() if options.exists() else []
lines = [l for l in lines if l.split(":")[0] not in wanted] + [f"{k}:{v}" for k, v in wanted.items()]
options.write_text("\n".join(lines) + "\n")
for old in SHOTS.glob("arcfx_*.png"):
    old.unlink()


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", str(TOOLS / "launch-isolated.ps1"), "-Desktop", DESKTOP,
                    "-WorkDir", str(ROOT), *args], stdout=subprocess.DEVNULL, check=False)


gradle = f'"C:\\Program Files\\Git\\usr\\bin\\bash.exe" "{(TOOLS / "gradle-slot.sh").as_posix()}" ./gradlew'
command = (f'cd /d "{FOLDER}" && set "ARCEFFECTS_GALLERY={names}"&& set "ARCEFFECTS_TIMES={times}"&& '
           f"{'set ARCEFFECTS_JFR=1&& ' if os.environ.get('ARCEFFECTS_JFR') else ''}"
           f"{gradle} runClient -PdevTools --no-daemon")
if LOG.exists():
    LOG.unlink()
launcher("-Run", "-RunDir", str(RUN), "-Command", command)
result = 1
text = ""
try:
    deadline = time.time() + 1500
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

for line in text.splitlines():
    if any(k in line for k in ("ARCEFFECTS-GALLERY done", "ARCEFFECTS-COST", "ARCEFFECTS-BENCH", "unknown soundEvent", "Exception", "FAILED", "error:", "arceffects/")):
        print(line[:240])

if names == "bench":
    sys.exit(result)
frames = sorted(SHOTS.glob("arcfx_*.png"))
OUT.mkdir(parents=True, exist_ok=True)
from PIL import Image, ImageDraw

for old in OUT.glob("*.png"):
    old.unlink()
for when in times.split(","):
    group = [f for f in frames if f.name.startswith(f"arcfx_{when}_")]
    for page in range(0, len(group), 12):
        chunk = group[page:page + 12]
        w, h, cols = 480, 270, 3
        sheet = Image.new("RGB", (w * cols, (h + 18) * ((len(chunk) + cols - 1) // cols)), "white")
        draw = ImageDraw.Draw(sheet)
        for i, f in enumerate(chunk):
            x, y = i % cols * w, i // cols * (h + 18)
            sheet.paste(Image.open(f).convert("RGB").resize((w, h)), (x, y + 18))
            draw.text((x + 4, y + 3), f.stem.replace("arcfx_", ""), fill="black")
        sheet.save(OUT / f"sheet_{when}_{page // 12 + 1}.png")
for f in frames:
    shutil.copy(f, OUT / f.name.replace("arcfx_", ""))
print(f"frames: {len(frames)}, sheets in {OUT}, exit {result}")
sys.exit(result)
