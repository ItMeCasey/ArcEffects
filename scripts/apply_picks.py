"""Writes the mod's sounds from sound-review/choices.json: only the takes that were picked ship.

An effect with no take picked ships both and plays one at random. Candidates live in sound-review/sounds/ (not committed).
"""
import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "version-26.3/src/main/resources/assets/arceffects"
SILENT = {"smoke_column"}

choices = json.loads((ROOT / "sound-review/choices.json").read_text())
out = ASSETS / "sounds"
for old in out.glob("*.ogg"):
    old.unlink()
index = {}
for name, choice in choices.items():
    if name in SILENT:
        continue
    takes = choice["use"] or [1, 2]
    for n in takes:
        shutil.copy(ROOT / f"sound-review/sounds/{name}_{n}.ogg", out)
    index[name] = {"sounds": [f"arceffects:{name}_{n}" for n in takes]}
(ASSETS / "sounds.json").write_text(json.dumps(index, indent=2) + "\n")
print(f"{len(index)} sounds, {len(list(out.glob('*.ogg')))} files")
