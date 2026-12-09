#!/usr/bin/env python3
"""Mirror the Android resource files (graphics, audio, videos) of one game version.

Reads versions.json next to this script, downloads every file named in the
official res_versions lists and checks it against the md5 from the list.
Finished files are recorded in <mirrorRoot>/done.txt, so the script can be
stopped and started again at any time.

Usage: python3 mirror_res.py [parallel downloads, default 4] [mirror folder]
The mirror folder defaults to "mirrorRoot" in versions.json. Runs on Linux, Windows and macOS.
"""
import hashlib
import json
import os
import sys
import threading
import urllib.request
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
CFG = json.load(open(os.path.join(HERE, "versions.json")))
if len(sys.argv) > 2:
    CFG["mirrorRoot"] = sys.argv[2]
OUTPUT = f"output_{CFG['res']['version']}_{CFG['res']['suffix']}/client/Android"
BASE = f"{CFG['res']['officialBase']}/{CFG['branch']}/{OUTPUT}"
ROOT = os.path.join(CFG["mirrorRoot"], "client_game_res", CFG["branch"], OUTPUT)
DONE = os.path.join(CFG["mirrorRoot"], "done.txt")
# Lists the client reads; the first three name the files to mirror.
LISTS = ["res_versions_external", "res_versions_medium", "res_versions_streaming",
         "patch_node_versions", "base_revision"]
lock = threading.Lock()


def candidates(name):
    """Folder of a listed file below client/Android, checked against the official server."""
    if name.endswith(".pck"):
        return ["AudioAssets/" + name]
    if name.endswith(".usm") or name.endswith(".cuepoint"):
        return ["VideoAssets/" + name]
    if name.startswith("blocks/"):
        return ["AssetBundles/" + name]
    return [name, "AssetBundles/" + name]


def download(url, dest):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    tmp = dest + ".part"
    md5 = hashlib.md5()
    with urllib.request.urlopen(url, timeout=60) as r, open(tmp, "wb") as f:
        while chunk := r.read(1 << 20):
            f.write(chunk)
            md5.update(chunk)
    return tmp, md5.hexdigest()


def fetch(entry, done):
    name = entry["remoteName"]
    if name in done:
        return 0
    last = None
    for rel in candidates(name):
        dest = os.path.join(ROOT, rel)
        try:
            tmp, md5 = download(BASE + "/" + rel, dest)
        except Exception as e:  # 404 or network error: try the next folder
            last = e
            continue
        if md5 != entry["md5"]:
            os.remove(tmp)
            last = "md5 mismatch"
            continue
        os.replace(tmp, dest)
        with lock, open(DONE, "a") as f:
            f.write(name + "\n")
        return entry["fileSize"]
    print(f"FAILED {name}: {last}", flush=True)
    return 0


def main():
    os.makedirs(ROOT, exist_ok=True)
    for name in LISTS:
        urllib.request.urlretrieve(BASE + "/" + name, os.path.join(ROOT, name))
    # The official base_revision is empty; the client keeps "<version> <suffix>" (19 bytes),
    # and that is the md5 the region file names.
    with open(os.path.join(ROOT, "base_revision"), "w") as f:
        f.write(f"{CFG['res']['version']} {CFG['res']['suffix']}")
    entries = {}
    for name in LISTS[:3]:
        with open(os.path.join(ROOT, name)) as f:
            for line in f:
                if line.strip():
                    e = json.loads(line)
                    entries[e["remoteName"]] = e
    done = set(open(DONE).read().split("\n")) if os.path.exists(DONE) else set()
    todo = [e for e in entries.values() if e["remoteName"] not in done]
    total = sum(e["fileSize"] for e in todo)
    print(f"{len(entries)} files listed, {len(todo)} to fetch, {total / 2**30:.1f} GiB", flush=True)
    got = 0
    workers = int(sys.argv[1]) if len(sys.argv) > 1 else 4
    with ThreadPoolExecutor(workers) as pool:
        for n, size in enumerate(pool.map(lambda e: fetch(e, done), todo), 1):
            got += size
            if n % 25 == 0 or n == len(todo):
                print(f"{n}/{len(todo)} files, {got / 2**30:.1f}/{total / 2**30:.1f} GiB", flush=True)
    print("finished", flush=True)


if __name__ == "__main__":
    main()
