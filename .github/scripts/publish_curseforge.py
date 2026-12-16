#!/usr/bin/env python3
"""Uploads the Arc Effects jar to CurseForge. The token is read from CURSEFORGE_TOKEN and never printed. Standard library only."""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

# The CurseForge project id.
PROJECT_ID = 1878615
API = "https://minecraft.curseforge.com/api"
LOADER_NAMES = {"neoforge": "NeoForge", "forge": "Forge", "fabric": "Fabric"}


def request(url, data=None, headers=None):
    token = os.environ.get("CURSEFORGE_TOKEN", "")
    if not token:
        sys.exit("CURSEFORGE_TOKEN is not set")
    req = urllib.request.Request(url, data=data, headers={"X-Api-Token": token, **(headers or {})})
    try:
        with urllib.request.urlopen(req, timeout=120) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        sys.exit(f"CurseForge answered {error.code} for {url}: {error.read().decode('utf-8', 'replace')[:500]}")


def java_for(mc):
    return "Java 25" if mc.startswith("26") else "Java 21" if mc == "1.21.1" else "Java 17"


def describe(jar):
    """The loader and Minecraft version from a name like arceffects-neoforge-mc26.3-2026.12.2.jar."""
    match = re.match(r"arceffects-(neoforge|forge|fabric)-mc([0-9.]+)-[0-9.]+\.jar$", jar.name)
    if not match:
        sys.exit(f"cannot tell the loader and Minecraft version from {jar.name}")
    return match.group(1), match.group(2)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=Path, nargs="+", required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--changelog-file", type=Path, required=True)
    parser.add_argument("--release-type", default="beta", choices=("alpha", "beta", "release"))
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    known = request(f"{API}/game/versions")
    # other products on CurseForge have versions with the same names (26.4), so a Minecraft version must be of a Minecraft type
    minecraft_types = {t["id"] for t in request(f"{API}/game/version-types") if t["slug"].startswith("minecraft-")}
    uploads = []
    for jar in args.jar:
        loader, mc = describe(jar)
        ids = []
        for name in (mc, LOADER_NAMES[loader], "Client", "Server", java_for(mc)):
            matches = [v["id"] for v in known if v["name"] == name
                       and (name != mc or v["gameVersionTypeID"] in minecraft_types)]
            if not matches:
                sys.exit(f"CurseForge has no game version named '{name}'")
            ids.append(matches[0])
        uploads.append((jar, loader, mc, ids))
        print(f"Arc Effects {args.version}: {jar.name}, game version ids {ids}, {args.release_type}")
    if args.dry_run:
        print("dry run: nothing uploaded")
        return
    if not PROJECT_ID:
        sys.exit("PROJECT_ID is 0: create the CurseForge project and put its id in this script first")

    for jar, loader, mc, ids in uploads:
        projects = [{"slug": "barely-core", "type": "requiredDependency"}]
        if loader == "fabric":
            projects.append({"slug": "fabric-api", "type": "requiredDependency"})
        metadata = json.dumps({
            "changelog": args.changelog_file.read_text(encoding="utf-8"),
            "changelogType": "markdown",
            "displayName": f"Arc Effects {args.version} (Minecraft {mc} {LOADER_NAMES[loader]})",
            "gameVersions": ids,
            "releaseType": args.release_type,
            "relations": {"projects": projects},
        })
        boundary = uuid.uuid4().hex
        body = b"".join([
            f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n{metadata}\r\n'.encode("utf-8"),
            f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\nContent-Type: application/java-archive\r\n\r\n'.encode("utf-8"),
            jar.read_bytes(),
            f"\r\n--{boundary}--\r\n".encode("utf-8"),
        ])
        result = request(f"{API}/projects/{PROJECT_ID}/upload-file", data=body,
                         headers={"Content-Type": f"multipart/form-data; boundary={boundary}"})
        print(f"uploaded {jar.name} as file id {result.get('id')}")


if __name__ == "__main__":
    main()
