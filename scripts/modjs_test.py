"""Checks the ModJS script global in game: a real dedicated server running ModJS with the scripts in scripts/modjs_test/, and a
real client connected to it.

    python scripts/modjs_test.py neoforge-26.3 path/to/modjs-neoforge-mc26.3-<version>.jar
    python scripts/modjs_test.py fabric-26.3 path/to/modjs-fabric-mc26.3-<version>.jar

The server runs headless from a copy of the project in %TEMP%, with the ModJS jar in its mods folder. The client has no ModJS
(except on forge-1.20.1, where both sides need it; give that build a ModJS jar with official names, not the reobfuscated one). It
runs hidden and muted, uses the items the scripts listen for, checks what arrives and saves a frame to
%TEMP%/arceffects-modjs-frames-<loader>-<mc>/. Both quit by themselves. ARCEFFECTS_PORT picks another port than 8809.
On fabric-1.20.1 ModJS needs Fabric Loader 0.16.9: set loader_version to that in the module's gradle.properties for the run.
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
if len(sys.argv) != 3:
    sys.exit(__doc__)
NAME = sys.argv[1]
MODJS = Path(sys.argv[2]).resolve()
FOLDER = ROOT / NAME
PORT = int(os.environ.get("ARCEFFECTS_PORT", "8809"))
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = os.environ.get("ARCEFFECTS_DESKTOP", "ArcFxModJs-" + NAME)
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
WORK = Path(tempfile.gettempdir()) / f"arceffects-modjstest-{NAME}"
FRAMES = Path(tempfile.gettempdir()) / f"arceffects-modjs-frames-{NAME}"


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
(run / "mods").mkdir()
shutil.copy(MODJS, run / "mods")
shutil.copytree(ROOT / "scripts" / "modjs_test", run / "modjs")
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
# Forge 1.20.1 does not let a client without ModJS finish logging in to a server with it
client_modjs = FOLDER / "run" / "mods" / MODJS.name if NAME == "forge-1.20.1" else None
try:
    deadline = time.time() + 900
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
    for shot in screens.glob("modjs_*.png"):
        shot.unlink()
    launcher("-Kill")  # a client left over from an interrupted run holds the log open
    for _ in range(10):
        try:
            LOG.unlink(missing_ok=True)
            break
        except PermissionError:
            time.sleep(3)
    (FOLDER / "run").mkdir(exist_ok=True)
    if client_modjs:
        client_modjs.parent.mkdir(exist_ok=True)
        shutil.copy(MODJS, client_modjs)
    gradle = f'"{bash}" "{slot}" ./gradlew'
    command = f'cd /d "{FOLDER}" && set "ARCEFFECTS_MODJSTEST=127.0.0.1:{PORT}"&& set "ARCEFFECTS_MODJSDIR={run / 'modjs'}"&& {gradle} runClient -PdevTools --no-daemon'
    launcher("-Run", "-RunDir", str(FOLDER / "run"), "-Command", command)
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
    if client_modjs:
        for _ in range(10):
            try:
                client_modjs.unlink(missing_ok=True)
                break
            except PermissionError:
                time.sleep(3)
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
for what, wanted in (
    ("a bad definition is logged with its file and line", "ArcEffects.define('test:bad'): preset: there is no preset called \"nope\""),
    ("a bad color in a chain is logged with its file and line", "ArcEffects.color: a color is written '#9b5cff' (or 0x9b5cff); got the text 'purple' (mistakes.js line 3)"),
    ("the script went on after its mistakes", "mistakes.js reached its last line: true"),
):
    ok = wanted in log
    print(f"SCRIPTTEST {'PASS' if ok else 'FAIL'} {what}")
    if not ok:
        result = 1
bad = [l for l in log.splitlines() if "ArcEffects.define('test:bad')" in l]
ok = bool(bad) and "(mistakes.js line 2)" in bad[0]
print(f"SCRIPTTEST {'PASS' if ok else 'FAIL'} the definition's message names mistakes.js line 2: {bad[:1]}")
if not ok:
    result = 1
if result:
    print("\n".join(l[:400] for l in log.splitlines() if "ArcEffects" in l or "modjs" in l.lower() and "ERROR" in l)[-5000:])
for line in {l[l.index("SCRIPTTEST server:"):] for l in log.splitlines() if "SCRIPTTEST server:" in l}:
    print(line[:300])
shutil.rmtree(FRAMES, ignore_errors=True)
FRAMES.mkdir(parents=True)
for shot in screens.glob("modjs_*.png"):
    shutil.copy(shot, FRAMES / shot.name)
    print("frame", FRAMES / shot.name)
sys.exit(result)
