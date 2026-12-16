"""Runs Arc Effects on a real dedicated server with a real client connected, and checks what the client receives.

    python scripts/server_test.py                # neoforge-26.3
    python scripts/server_test.py fabric-26.3

The server runs headless from a copy of the project in %TEMP%, and the client runs hidden and muted. Both quit by themselves.
Needs an eula.txt that says eula=true; set ARCEFFECTS_EULA to one, or the first one found in a sibling project is used.
"""
import os
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NAME = sys.argv[1] if len(sys.argv) > 1 else "neoforge-26.3"
FOLDER = ROOT / NAME
PORT = 8838
TOOLS = Path.home() / ".claude" / "tools"
DESKTOP = os.environ.get("ARCEFFECTS_DESKTOP", "AETest")
LOG = Path(os.environ["LOCALAPPDATA"]) / "launch-isolated" / f"{DESKTOP}.log"
WORK = Path(tempfile.gettempdir()) / "arceffects-servertest"


def find_eula():
    given = os.environ.get("ARCEFFECTS_EULA")
    candidates = [Path(given)] if given else sorted(ROOT.parent.glob("*/neoforge-26.3/run/eula.txt"))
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
    "spawn-protection=0\nallow-flight=true\nview-distance=6\nsimulation-distance=6\nspawn-monsters=false\n"
    "function-permission-level=4\nop-permission-level=4\nenforce-secure-profile=false\n")
# the dev client is called Dev; it needs to be an operator to run /tp and /particle
import hashlib, json, uuid
digest = bytearray(hashlib.md5(b"OfflinePlayer:Dev").digest())
digest[6] = digest[6] & 0x0F | 0x30
digest[8] = digest[8] & 0x3F | 0x80
(run / "ops.json").write_text(json.dumps([{"uuid": str(uuid.UUID(bytes=bytes(digest))), "name": "Dev", "level": 4,
                                           "bypassesPlayerLimit": False}]))

bash = r"C:\Program Files\Git\usr\bin\bash.exe"
slot = (TOOLS / "gradle-slot.sh").as_posix()
server_log = WORK / "server-out.txt"
out = open(server_log, "w")
env = dict(os.environ, ARCEFFECTS_NETTEST="server")
server = subprocess.Popen([bash, slot, "./gradlew", "runServer", "-PdevTools", "--no-daemon"], cwd=WORK / NAME,
                          env=env, stdout=out, stderr=subprocess.STDOUT)


def launcher(*args):
    subprocess.run(["powershell", "-NoProfile", "-File", str(TOOLS / "launch-isolated.ps1"), "-Desktop", DESKTOP,
                    "-WorkDir", str(ROOT), *args], stdout=subprocess.DEVNULL, check=False)


result, text, launched = 1, "", False
try:
    deadline = time.time() + 600
    while time.time() < deadline:
        time.sleep(3)
        served = server_log.read_text(errors="replace")
        # Fabric's dev server says little on stdout, so its own log is read too
        latest = run / "logs" / "latest.log"
        if latest.exists():
            served += latest.read_text(errors="replace")
        if "NETTEST server ready" in served:
            break
        if server.poll() is not None:
            print("The server did not start:")
            print("\n".join(l[:300] for l in served.splitlines() if any(k in l for k in ("ERROR", "Exception", "Caused by", "FAILED", "EULA", "error:")))[-4000:])
            sys.exit(1)
    else:
        sys.exit("The server never became ready")
    print("server is up")
    launcher("-Kill")  # a client left over from an interrupted run holds the log open
    for _ in range(10):
        try:
            LOG.unlink(missing_ok=True)
            break
        except PermissionError:
            time.sleep(3)
    gradle = f'"{bash}" "{slot}" ./gradlew'
    command = f'cd /d "{FOLDER}" && set "ARCEFFECTS_NETTEST=127.0.0.1:{PORT}"&& {gradle} runClient -PdevTools --no-daemon'
    launcher("-Run", "-RunDir", str(FOLDER / "run"), "-Command", command)
    launched = True
    # generous: the client may have to wait for a Gradle slot before it even starts
    deadline = time.time() + 5400
    while time.time() < deadline:
        time.sleep(3)
        text = LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""
        if "NETTEST DONE" in text:
            result = 0 if "NETTEST DONE failures=0" in text else 1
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
    if "NETTEST" in line:
        print(line[line.index("NETTEST"):][:300])
sys.exit(result)
