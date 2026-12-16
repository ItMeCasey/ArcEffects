"""Downloads the ElevenLabs takes for every effect and converts them to the mono OGG files Minecraft wants.

    python scripts/import_sounds.py <file containing the generation results>

The argument is any text file holding the creative_get_generations output (generation ids, node ids and preview URLs).
"""
import json
import re
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "version-26.3/src/main/resources/assets/arceffects"
# ElevenLabs flow node -> effect, both takes of an effect share a node
NODES = dict(zip("""0242yaod6eipeu7KMEZU twedMnHFWub8vQlvxMs3 lCtgB571HAJVaJQD2sHj pryMhKsrLQ2iq77S1pvM 5EXcCcmccWnymeSUJXWD
m747QXEfgWzZ1EKFmeG5 hC59P4nzT7NrPLD75xLa MFQtjPhHl7vxT6E4ltvV 544S1ZmCvQ1znlFGCghx v5IbGlgGi1cwZrlZLFlx Go2JGeKAs69JbDd5LDVq
TzFRLQvOvjkkRREt60XO CS09rd0cXFT1aiYjvO5n E2vSUQmJL5e94ccYvtaW bDFYqgxU455Uji4nT0q3 aD7k1P19rFlYoR1zMZxu 7zNyeluHXfQJkrSwUwoL
qQglc72lcjA9bYen5Esc nRuKa5DjjskbBQMmCMIZ aKjMEZzd7o2LwBp0gg1f p40Qe0dVZXr8TIlQ6kxE MdvnjAfQ3hCIE1rBzr5d LPSnem2OGIZcC3hmw7ZU
ukUSwGrCni9e8g6ur2SO SRH6FGNNu8dueqquZxEN zYULz8JgPce14eKfPMi1 l0Vt9yk8l0nuhLVc932r xXbqYuEtUB0xS74Z0sSY wtlVq2lnaC4oVJtp3m1T
5wESuR0pTpCcbtHMqm14 qxsoRo4eSvIBpzXmcr8z 0vL2nc4AWbdhwDNQYw9W A6qQjcuNCJBpPsOdfnYQ cTgD3Ja1Oq0rshuP7oUq GNYyOlBGidCF0mCRLD4V
aOUpD3NevIX42W0nT3tN tmmWzZhKhO2oGHBSZH7Q r1iehMDFWlCBCHiAYKmx 6PeYe2sGF2RXFS2NwDcr xMsnNVhSE6kDp6XTK1WB t8nGCiG1bZ9RYHjuGQyw
8xynPRJ2SeM0RVBOEFXz 5eWKxFSufCVTtKMnCb52 NhzBJHiCmybyXfr3HHot 6MbckvfSitRq5Dxu5y43 xHI9nQyj7sZDOQPF5raf 2KFCnRnBMU47KAvpluuN Hn67Wli6s8VU2sh5kY7T
qvpVcTPP87M2qaSDsrcf 5L3vaoP6kfYwdq8x5j28 UT6An2Kwgt1k6CYbuAvq 92NaNBjd7kdotd1IIbT9 q2F9h6uJoeRwfRSbGLTL""".split(),
"""plasma lightning laser helix railgun tether drain tractor glitch chain bezier ricochet fire water flamethrower orbs shockwave
burst scorch pillar dome vortex portal web ground_crawl trail crackle outline_arcs charge_up orbit dissolve materialize explosion
mushroom water_explosion bullet pulse hit_marker candle torch campfire bonfire lightning_strike tornado smoke_column plasma_loop
lightning_loop laser_loop helix_loop drain_loop glitch_loop bezier_loop orbs_loop""".split()))

text = Path(sys.argv[1]).read_text(encoding="utf-8", errors="replace").replace("\\", "")
pattern = re.compile(r'"generation_id":"(\w+)","node_id":"(\w+)","status":"completed".*?"preview_url":"(https://[^"]+)"')
takes = {}
for gen, node, url in pattern.findall(text):
    if node in NODES:
        takes.setdefault(NODES[node], {})[gen] = url

missing = [n for n in NODES.values() if len(takes.get(n, {})) != 2]
if missing:
    sys.exit(f"need two takes each; incomplete: {missing}")

out = ASSETS / "sounds"
out.mkdir(parents=True, exist_ok=True)
index = {}
with tempfile.TemporaryDirectory() as tmp:
    for name, by_id in takes.items():
        for n, url in enumerate(by_id.values(), 1):
            mp3 = Path(tmp) / f"{name}_{n}.mp3"
            urllib.request.urlretrieve(url, mp3)
            ogg = out / f"{name}_{n}.ogg"
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(mp3), "-ac", "1", "-ar", "44100",
                            "-c:a", "libvorbis", "-q:a", "4", str(ogg)], check=True)
        index[name] = {"sounds": [f"arceffects:{name}_1", f"arceffects:{name}_2"]}
(ASSETS / "sounds.json").write_text(json.dumps(index, indent=2) + "\n")
files = list(out.glob("*.ogg"))
print(f"{len(files)} files, {sum(f.stat().st_size for f in files) // 1024} KB, {len(index)} sound events")
