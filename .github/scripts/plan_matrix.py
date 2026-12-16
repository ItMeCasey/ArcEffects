#!/usr/bin/env python3
"""Pick the builds a workflow run needs, so unchanged versions are never built.

  plan_matrix.py build   [--before SHA] [--sha SHA]   builds whose code changed in the push
  plan_matrix.py release --tag vYYYY.M.N              builds whose own version equals the tag

A build is picked when its own folder, its shared version folder or common/ changed. Writes `matrix=<json>` and `any=true|false`
to $GITHUB_OUTPUT (and prints them).
"""
import argparse
import json
import os
import re
import subprocess

# (module, shared version folder, java, mc)
VERSIONS = [("26.4", "version-26.4", 25), ("26.3", "version-26.3", 25), ("26.2", "version-26.2", 25), ("26.1.2", "version-26.1.2", 25),
            ("1.21.1", "version-1.21.1", 21), ("1.20.1", "version-1.20.1", 17)]
LOADERS = ("neoforge", "forge", "fabric")
SKIP = {"neoforge-1.20.1"}  # NeoForge 1.20.1 players use the Forge 1.20.1 build
ALL = [(f"{loader}-{mc}", shared, java, loader) for mc, shared, java in VERSIONS for loader in LOADERS
       if f"{loader}-{mc}" not in SKIP]
ZERO = "0" * 40


def selftest_task(module, loader):
    # 1.21.1 and 1.20.1 have no game test server: NeoForge and Fabric use a runSelfTest run,
    # Forge runs the server with -PselfTest.
    old = module.endswith(("-1.21.1", "-1.20.1"))
    if loader == "fabric" or (old and loader == "neoforge"):
        return "runSelfTest"
    if old:
        return "runServer -PselfTest"
    return "runGameTestServer"


def changed_files(before, sha):
    if not before or before == ZERO:
        before = sha + "^"
    out = subprocess.run(["git", "diff", "--name-only", before, sha], capture_output=True, text=True)
    if out.returncode != 0:
        return None
    return [line.strip() for line in out.stdout.splitlines() if line.strip()]


def module_version(module):
    try:
        text = open(os.path.join(module, "gradle.properties"), encoding="utf-8").read()
    except OSError:
        return None
    m = re.search(r"^mod_version=(.+)$", text, re.M)
    return m.group(1).strip() if m else None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("mode", choices=["build", "release"])
    ap.add_argument("--before")
    ap.add_argument("--sha", default="HEAD")
    ap.add_argument("--tag")
    args = ap.parse_args()

    existing = [m for m in ALL if os.path.isdir(m[0])]
    if args.mode == "release":
        version = (args.tag or "").lstrip("v")
        if not re.match(r"^\d+\.\d+\.\d+$", version):
            found = sorted({module_version(m[0]) for m in existing if module_version(m[0])}, key=lambda v: [int(x) for x in v.split(".")])
            version = found[-1] if found else ""
        picked = [m for m in existing if module_version(m[0]) == version]
    else:
        files = changed_files(args.before, args.sha)
        if files is None:
            picked = existing
        else:
            picked = [m for m in existing if any(f.startswith(m[0] + "/") or f.startswith(m[1] + "/") or f.startswith("common/") for f in files)]

    matrix = {"include": [{"module": m, "java": j, "loader": l,
                           "selftest": selftest_task(m, l)} for m, _, j, l in picked]}
    lines = [f"matrix={json.dumps(matrix)}", f"any={'true' if picked else 'false'}"]
    print("\n".join(lines))
    print("builds:", ", ".join(m for m, _, _, _ in picked) or "none")
    out = os.environ.get("GITHUB_OUTPUT")
    if out:
        with open(out, "a", encoding="utf-8") as fh:
            fh.write("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
