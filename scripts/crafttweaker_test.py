"""Checks the CraftTweaker (ZenScript) support in game: a real dedicated server running CraftTweaker with the scripts in
scripts/crafttweaker_test/, and a real client connected to it.

    python scripts/crafttweaker_test.py neoforge-1.21.1

For forge-1.20.1, fabric-1.20.1, neoforge-1.21.1 and fabric-1.21.1, the builds CraftTweaker exists for. Gradle puts the pinned
CraftTweaker release into the dev server and the dev client with -PcraftTweaker. The server runs headless from a copy of the
project in %TEMP%. The client runs hidden and muted, uses the items the scripts listen for, checks what arrives (including after
two /reloads) and saves a frame to %TEMP%/arceffects-crafttweaker-frames-<loader>-<mc>/. Both quit by themselves.
ARCEFFECTS_PORT picks another port than 8876.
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
if len(sys.argv) != 2:
    sys.exit(__doc__)
NAME = sys.argv[1]
FOLDER = ROOT / NAME
PORT = int(os.environ.get("ARCEFFECTS_PORT", "8876"))
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = os.environ.get("ARCEFFECTS_DESKTOP", "ArcFxCraftTweaker-" + NAME)
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
WORK = Path(tempfile.gettempdir()) / f"arceffects-crafttweakertest-{NAME}"
FRAMES = Path(tempfile.gettempdir()) / f"arceffects-crafttweaker-frames-{NAME}"


def find_eula():
    given = os.environ.get("ARCEFFECTS_EULA")
    candidates = [Path(given)] if given else sorted(Path("H:/Minecraft Projects").glob("*/neoforge-26.3/run/eula.txt"))
    for path in candidates:
        if path.is_file() and "eula=true" in path.read_text(errors="replace").lower():
            return path
    sys.exit("No accepted eula.txt found. Set ARCEFFECTS_EULA to one.")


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
shutil.copytree(ROOT / "scripts" / "crafttweaker_test", run / "scripts")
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
server = subprocess.Popen([bash, slot, "./gradlew", "runServer", "-PdevTools", "-PcraftTweaker", "--no-daemon"], cwd=WORK / NAME,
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
    for shot in screens.glob("crafttweaker_*.png"):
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
    command = f'cd /d "{FOLDER}" && set "ARCEFFECTS_CRAFTTWEAKERTEST=127.0.0.1:{PORT}"&& set "ARCEFFECTS_CRAFTTWEAKERDIR={run / 'scripts'}"&& {gradle} runClient -PdevTools -PcraftTweaker --no-daemon'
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
for extra in (run / "logs" / "crafttweaker.log",):
    if extra.exists():
        log += extra.read_text(errors="replace")


def check(what, ok, detail=""):
    global result
    print(f"SCRIPTTEST {'PASS' if ok else 'FAIL'} {what}{detail}")
    if not ok:
        result = 1


def line_with(*parts):
    return next((l for l in log.splitlines() if all(p in l for p in parts)), None)


check("a bad definition is logged with its file and line", line_with("ArcEffects.define('test:bad'): preset: there is no preset called \"nope\"", "(mistakes.zs line 3)"))
check("a bad color in a chain is logged with its file and line", line_with("ArcEffects.color: a color is written '#9b5cff' (or 0x9b5cff); got the text 'purple' (mistakes.zs line 4)"))
check("JSON text that is not JSON is logged with its file and line", line_with("ArcEffects.define('test:bad_json')", "(mistakes.zs line 5)"))
check("the script went on after its mistakes", line_with("mistakes.zs reached its last line: true"))
check("removeTrigger works while the scripts load", line_with("removeTrigger worked: true"))
check("disableEffect works while the scripts load", line_with("disableEffect worked: true, exists after: false"))
counts = [l[l.index("COUNT effects="):].strip() for l in (run / "logs" / "crafttweaker.log").read_text(errors="replace").splitlines() if "COUNT effects=" in l] if (run / "logs" / "crafttweaker.log").exists() else []
if len(counts) < 3:
    # CrT may rotate or truncate its own log on a reload; the game's log has the lines too on some versions
    counts = [l[l.index("COUNT effects="):].strip() for l in log.splitlines() if "COUNT effects=" in l]
check("/reload leaves the same number of effects and triggers", len(counts) >= 2 and len(set(counts)) == 1, f": {counts}")
if result:
    print("\n".join(l[:400] for l in log.splitlines() if "ArcEffects" in l or ".zs" in l or "crafttweaker" in l.lower() and "ERROR" in l)[-6000:])
for line in {l[l.index("SCRIPTTEST server:"):] for l in log.splitlines() if "SCRIPTTEST server:" in l}:
    print(line[:300])
shutil.rmtree(FRAMES, ignore_errors=True)
FRAMES.mkdir(parents=True)
for shot in screens.glob("crafttweaker_*.png"):
    shutil.copy(shot, FRAMES / shot.name)
    print("frame", FRAMES / shot.name)
sys.exit(result)
