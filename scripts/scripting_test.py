"""Checks authored effects in game: a real dedicated server with a test datapack, and a real client connected to it.

    python scripts/scripting_test.py                # neoforge-26.3
    python scripts/scripting_test.py fabric-26.2    # any <loader>-<mc> module
    python scripts/scripting_test.py forge-1.20.1   # the 1.x builds default to port 8827

ARCEFFECTS_PORT picks another port, so two runs do not meet. Gradle finds the Java each build needs through its toolchains.

The server runs headless from a copy of the project in %TEMP%, with a datapack of test effects and triggers plus
examples/datapack. The client runs hidden and muted, sets off each trigger, checks what arrives and saves a few frames to
%TEMP%/arceffects-scripting-frames-<module>/. Both quit by themselves.
ARCEFFECTS_PORT picks another port.
Needs an eula.txt that says eula=true; set ARCEFFECTS_EULA to one, or the first one found in a sibling project is used.
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NAME = sys.argv[1] if len(sys.argv) > 1 else "neoforge-26.3"
FOLDER = ROOT / NAME
MC = NAME.split("-", 1)[1]
OLD_PACK_FORMATS = {"1.21.1": 48, "1.20.1": 15}
# the lowest data pack format the test packs declare, where it is below 26.3's
MIN_FORMAT = {"26.1.2": 101, "26.2": 107}.get(MC, 121)
PORT = int(os.environ.get("ARCEFFECTS_PORT") or (8827 if MC in OLD_PACK_FORMATS else 8838))
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = os.environ.get("ARCEFFECTS_DESKTOP", f"ArcFxScripting-{NAME}-{PORT}")
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
WORK = Path(tempfile.gettempdir()) / f"arceffects-scriptingtest-{NAME}"
FRAMES = Path(tempfile.gettempdir()) / f"arceffects-scripting-frames-{NAME}"


def find_eula():
    given = os.environ.get("ARCEFFECTS_EULA")
    candidates = [Path(given)] if given else sorted(Path("H:/Minecraft Projects").glob("*/neoforge-26.3/run/eula.txt"))
    for path in candidates:
        if path.is_file() and "eula=true" in path.read_text(errors="replace").lower():
            return path
    sys.exit("No accepted eula.txt found. Set ARCEFFECTS_EULA to one.")


def mcmeta(folder):
    pack = {"description": "test", "min_format": MIN_FORMAT, "max_format": 999}
    if MC in OLD_PACK_FORMATS:
        pack = {"description": "test", "pack_format": OLD_PACK_FORMATS[MC]}
    (folder / "pack.mcmeta").write_text(json.dumps({"pack": pack}))


def marker(number):
    return {"preset": "burst", "color": f"#0000{number:02x}", "life": 400, "sound": ""}


def write_pack(folder):
    effects = {
        "layered": {"layers": [
            {"type": "orb", "color": "#ff0000", "life": 120},
            {"type": "beam", "path": "helix", "style": "laser", "life": 120},
            {"type": "ring", "at": 10, "color": "#ffaa00", "life": 120},
            {"type": "damage", "at": 14, "amount": 6, "radius": 3},
        ]},
        "lasting": {"preset": "dome", "sound": ""},
        "breaker": {"layers": [{"type": "break_blocks", "radius": 2}]},
        "storm": {"layers": [marker(0x99), {"type": "clouds", "style": "storm", "who": "self"}]},
    }
    triggers = {
        "use": {"on": "item_use", "match": {"item": "minecraft:blaze_rod"}, "play": "test:layered", "cooldown": 20},
    }

    def add(name, number, trigger):
        effects[name] = marker(number)
        triggers[name] = dict(trigger, play=f"test:{name}")

    add("hit", 0x11, {"on": "hit_entity", "match": {"entity": "minecraft:pig"}})
    add("kill", 0x22, {"on": "kill", "match": {"entity": "minecraft:pig"}})
    add("place", 0x33, {"on": "block_place", "match": {"block": "minecraft:gold_block"}})
    add("break", 0x44, {"on": "block_break", "match": {"block": "minecraft:gold_block"}})
    add("click_right", 0x55, {"on": "block_click", "match": {"block": "minecraft:diamond_block"}})
    add("click_left", 0x66, {"on": "block_click", "match": {"block": "minecraft:emerald_block", "button": "left"}})
    add("impact", 0x77, {"on": "projectile_impact", "match": {"entity": "minecraft:snowball"}})
    add("area", 0x88, {"on": "enter_area", "area": {"center": [40, -60, 0], "radius": 4}})
    add("ambient", 0xAA, {"on": "block_ambient", "match": {"block": "minecraft:lodestone"}, "range": 16})
    triggers["weather"] = {"on": "weather_change", "match": {"weather": "thunder"}, "play": "test:storm"}

    for kind, files in (("effects", effects), ("triggers", triggers)):
        out = folder / "data" / "test" / "arceffects" / kind
        out.mkdir(parents=True)
        for name, body in files.items():
            (out / f"{name}.json").write_text(json.dumps(body, indent=2))
    # one bad file: the world has to load anyway, with one log line that says what is wrong with it
    (folder / "data" / "test" / "arceffects" / "effects" / "broken.json").write_text(
        json.dumps({"layers": [{"preset": "laser"}, {"preset": "dome", "radius": -4}]}))
    mcmeta(folder)


eula = find_eula()
shutil.rmtree(WORK, ignore_errors=True)
skip = shutil.ignore_patterns(".git", "build", ".gradle", "run", "art", "sound-review", "__pycache__")
shutil.copytree(ROOT, WORK, ignore=skip)
run = WORK / NAME / "run"
run.mkdir(parents=True)
shutil.copy(eula, run / "eula.txt")
(run / "server.properties").write_text(
    f"server-ip=127.0.0.1\nserver-port={PORT}\nonline-mode=false\nlevel-type=minecraft\\:flat\ngamemode=creative\n"
    "spawn-protection=0\nallow-flight=true\nview-distance=6\nsimulation-distance=6\nspawn-monsters=false\ngenerate-structures=false\n"
    "function-permission-level=4\nop-permission-level=4\nenforce-secure-profile=false\n")
write_pack(run / "world" / "datapacks" / "arcfxtest")
shutil.copytree(ROOT / "examples" / "datapack", run / "world" / "datapacks" / "arcfxexamples")
if MC in OLD_PACK_FORMATS or MIN_FORMAT != 121:  # the example pack's own pack.mcmeta is in 26.3's format
    mcmeta(run / "world" / "datapacks" / "arcfxexamples")
# the dev client is called Dev; it needs to be an operator
digest = bytearray(hashlib.md5(b"OfflinePlayer:Dev").digest())
digest[6] = digest[6] & 0x0F | 0x30
digest[8] = digest[8] & 0x3F | 0x80
(run / "ops.json").write_text(json.dumps([{"uuid": str(uuid.UUID(bytes=bytes(digest))), "name": "Dev", "level": 4,
                                           "bypassesPlayerLimit": False}]))

bash = r"C:\Program Files\Git\usr\bin\bash.exe"
slot = (TOOLS / "gradle-slot.sh").as_posix()
server_log = WORK / "server-out.txt"
out = open(server_log, "w")
env = dict(os.environ, ARCEFFECTS_SCRIPTTEST="server")
server = subprocess.Popen([bash, slot, "./gradlew", "runServer", "-PdevTools", "--no-daemon"], cwd=WORK / NAME,
                          env=env, stdout=out, stderr=subprocess.STDOUT)


def served():
    text = server_log.read_text(errors="replace")
    latest = run / "logs" / "latest.log"
    if latest.exists():
        text += latest.read_text(errors="replace")
    return text


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", str(TOOLS / "launch-isolated.ps1"), "-Desktop", DESKTOP,
                    "-WorkDir", str(ROOT), *args], stdout=subprocess.DEVNULL, check=False)


result, text, launched = 1, "", False
screens = FOLDER / "run" / "screenshots"
try:
    deadline = time.time() + 2400
    while time.time() < deadline:
        time.sleep(3)
        if "SCRIPTTEST server ready" in served():
            break
        if server.poll() is not None:
            print("The server did not start:")
            print("\n".join(l[:300] for l in served().splitlines() if any(k in l for k in ("ERROR", "Exception", "Caused by", "FAILED", "EULA", "error:")))[-4000:])
            sys.exit(1)
    else:
        sys.exit("The server never became ready")
    print("server is up")
    for shot in screens.glob("scripting_*.png"):
        shot.unlink()
    launcher("-Kill")  # a client left over from an interrupted run holds the log open
    for _ in range(10):
        try:
            LOG.unlink(missing_ok=True)
            break
        except PermissionError:
            time.sleep(3)
    (FOLDER / "run").mkdir(exist_ok=True)
    gradle = f'"{bash}" "{slot}" ./gradlew'
    command = f'cd /d "{FOLDER}" && set "ARCEFFECTS_SCRIPTTEST=127.0.0.1:{PORT}"&& {gradle} runClient -PdevTools --no-daemon'
    launcher("-Run", "-WaitMinutes", "120", "-RunDir", str(FOLDER / "run"), "-Command", command)
    launched = True
    # generous: the client may have to wait for a Gradle slot before it even starts
    deadline = time.time() + 2400
    while time.time() < deadline:
        time.sleep(3)
        text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
        if "SCRIPTTEST DONE" in text:
            result = 0 if "SCRIPTTEST DONE failures=0" in text else 1
            time.sleep(8)
            break
        if "BUILD FAILED" in text or "BUILD SUCCESSFUL" in text or "Crash report" in text:
            print("\n".join(l[:300] for l in text.splitlines() if any(k in l for k in ("Exception", "Caused by", "FAILED", "error:", "Disconnect")))[-4000:])
            break
finally:
    if launched:
        launcher("-Kill")
    if server.poll() is None:
        try:
            server.wait(timeout=30)
        except subprocess.TimeoutExpired:
            subprocess.run(["taskkill", "/T", "/F", "/PID", str(server.pid)], stdout=subprocess.DEVNULL, check=False)
    out.close()

for line in text.splitlines():
    if "SCRIPTTEST" in line:
        print(line[line.index("SCRIPTTEST"):][:300])
log = served()
skipped = {line[line.index("Arc Effects skipped"):].strip() for line in log.splitlines() if "Arc Effects skipped" in line}
named = any("broken.json at $.layers[1].radius" in line for line in skipped)
print(f"SCRIPTTEST {'PASS' if named and len(skipped) == 1 else 'FAIL'} a bad file is skipped with one line naming the file, path and problem: {sorted(skipped)}")
if not (named and len(skipped) == 1):
    result = 1
for line in {l[l.index("SCRIPTTEST server:"):] for l in log.splitlines() if "SCRIPTTEST server:" in l}:
    print(line[:300])
shutil.rmtree(FRAMES, ignore_errors=True)
FRAMES.mkdir(parents=True)
for shot in screens.glob("scripting_*.png"):
    shutil.copy(shot, FRAMES / shot.name)
    print("frame", FRAMES / shot.name)
sys.exit(result)
