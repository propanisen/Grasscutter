#!/usr/bin/env python3
"""Hand the official hotfix data of the Windows client out from this server's download mirror.

Usage: python3 windows-hotfix-mirror.py <game folder> --mirror <mirrorPath> --data <server data folder>
  e.g. python3 tools/windows-hotfix-mirror.py ~/Games/7.3.0 --mirror /opt/gc-mirror --data /opt/grasscutter/data

Before running it, start the game once WITHOUT any patch, with the official launcher or straight
from GenshinImpact.exe, log in with your own account and wait until the resource download has
finished. Then close the game. The downloaded data is in GenshinImpact_Data/Persistent.

The script then
  - copies the downloaded files (Persistent, not the installed StreamingAssets) into the mirror folder, in the folder layout the client asks for
    (client_game_res/<branch>/output_<revision>_0000000000/client/StandaloneWindows64/... and
    client_design_data/<branch>/output_<revision>_0000000000/client[_silence]/General/AssetBundles/...),
  - writes data/version/<version>/<channel><version>.json (e.g. 7.3.0/OSRELWin7.3.0.json), which
    tells Windows clients this data revision and sends them to the mirror for it.

The server reads the region file at every login, so no restart is needed. server.http.mirrorPath
must point at the mirror folder (see docs/setup.md). The game folder is only read, never changed.
Needs Python 3.8+.
"""
import argparse
import json
import os
import shutil
import sys

SUFFIX = "0000000000"
# XXH64 primes. The client checks the "hash" of every list entry: XXH64 (seed 0) of the file.
_P1, _P2, _P3 = 11400714785074694791, 14029467366897019727, 1609587929392839161
_P4, _P5, _M = 9650029242287828579, 2870177450012600261, (1 << 64) - 1


def _rotl(x, r):
    return ((x << r) | (x >> (64 - r))) & _M


def _round(acc, lane):
    return (_rotl((acc + lane * _P2) & _M, 31) * _P1) & _M


def xxh64(data):
    """XXH64 with seed 0, as the client checks it (the lists are small, so plain Python is enough)."""
    import struct
    n, p = len(data), 0
    if n >= 32:
        v = [(_P1 + _P2) & _M, _P2, 0, (-_P1) & _M]
        while p + 32 <= n:
            for k in range(4):
                v[k] = _round(v[k], struct.unpack_from("<Q", data, p + 8 * k)[0])
            p += 32
        h = (_rotl(v[0], 1) + _rotl(v[1], 7) + _rotl(v[2], 12) + _rotl(v[3], 18)) & _M
        for x in v:
            h = ((h ^ _round(0, x)) * _P1 + _P4) & _M
    else:
        h = _P5
    h = (h + n) & _M
    while p + 8 <= n:
        h ^= _round(0, struct.unpack_from("<Q", data, p)[0])
        h = (_rotl(h, 27) * _P1 + _P4) & _M
        p += 8
    if p + 4 <= n:
        h ^= (struct.unpack_from("<I", data, p)[0] * _P1) & _M
        h = (_rotl(h, 23) * _P2 + _P3) & _M
        p += 4
    while p < n:
        h ^= (data[p] * _P5) & _M
        h = (_rotl(h, 11) * _P1) & _M
        p += 1
    h ^= h >> 33
    h = (h * _P2) & _M
    h ^= h >> 29
    h = (h * _P3) & _M
    return h ^ (h >> 32)


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read().strip()


def entries(path):
    with open(path, encoding="utf-8") as f:
        return [json.loads(line) for line in f if line.strip()]


def md5_entry(remote_name, path):
    import hashlib
    with open(path, "rb") as f:
        data = f.read()
    return json.dumps({"remoteName": remote_name, "md5": hashlib.md5(data).hexdigest(),
                       "hash": "%016x" % xxh64(data), "fileSize": len(data)})


def copy(src, dst):
    if os.path.exists(dst) and os.path.getsize(dst) == os.path.getsize(src):
        return 0
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copyfile(src, dst)
    return 1


def copy_blocks(list_path, search_dirs, target):
    copied = found = 0
    for e in entries(list_path):
        name = e["remoteName"]
        if not name.startswith("blocks/"):
            continue
        for d in search_dirs:
            src = os.path.join(d, name)
            if os.path.isfile(src):
                found += 1
                copied += copy(src, os.path.join(target, name))
                break
    return found, copied


def all_blocks_present(list_path, search_dirs):
    """True when every block the list names exists in one of the folders with the listed size."""
    for e in entries(list_path):
        name = e["remoteName"]
        if name.startswith("blocks/") and not any(
                os.path.isfile(os.path.join(d, name)) and os.path.getsize(os.path.join(d, name)) == e["fileSize"]
                for d in search_dirs):
            return False
    return True


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("game", help="game folder (holds GenshinImpact_Data)")
    ap.add_argument("--mirror", required=True, help="the server's mirrorPath folder")
    ap.add_argument("--data", required=True, help="the server's data folder")
    ap.add_argument("--branch", default=None, help="branch name, default <major.minor>_live")
    args = ap.parse_args()

    gd = os.path.join(os.path.expanduser(args.game), "GenshinImpact_Data")
    p = os.path.join(gd, "Persistent")
    sa = os.path.join(gd, "StreamingAssets")
    need = ["res_revision", "data_revision", "silence_revision", "ScriptVersion", "ChannelName",
            "res_versions_persist", "data_versions_persist", "silence_data_versions_persist"]
    missing = [n for n in need if not os.path.isfile(os.path.join(p, n))]
    if missing:
        sys.exit("No finished hotfix download in %s (missing: %s).\n"
                 "Start the game once without patch, log in and wait for the download." % (p, ", ".join(missing)))

    res_rev = int(read(os.path.join(p, "res_revision")))
    data_rev = int(read(os.path.join(p, "data_revision")))
    silence_rev = int(read(os.path.join(p, "silence_revision")))
    version = read(os.path.join(p, "ScriptVersion"))
    channel = read(os.path.join(p, "ChannelName"))
    branch = args.branch or ".".join(version.split(".")[:2]) + "_live"
    silence_list = os.path.join(p, "silence_data_versions_persist")
    # The official download can name silence blocks it never stores (7.3.0: one 3.9 KB block). A
    # client would then fail with -9011 on it, so fall back to the silence data the install brings.
    if not all_blocks_present(silence_list, [os.path.join(p, "AssetBundles"), os.path.join(sa, "AssetBundles")]):
        silence_list = os.path.join(sa, "silence_versions_streaming")
        silence_rev = int(read(os.path.join(sa, "AssetBundles", "silence_revision")))
        print("Silence data of the download is incomplete; using the installed one (%d)." % silence_rev)
    print("%s %s: res %d, data %d, silence %d, branch %s" % (channel, version, res_rev, data_rev, silence_rev, branch))

    m = os.path.expanduser(args.mirror)
    res_dir = os.path.join(m, "client_game_res", branch, "output_%d_%s" % (res_rev, SUFFIX), "client", "StandaloneWindows64")
    data_dir = os.path.join(m, "client_design_data", branch, "output_%d_%s" % (data_rev, SUFFIX), "client", "General", "AssetBundles")
    silence_dir = os.path.join(m, "client_design_data", branch, "output_%d_%s" % (silence_rev, SUFFIX), "client_silence", "General", "AssetBundles")

    res_list = os.path.join(p, "res_versions_persist")
    data_list = os.path.join(p, "data_versions_persist")
    for name in ("res_versions_remote", "res_versions_external"):
        copy(res_list, os.path.join(res_dir, name))
    copy(data_list, os.path.join(data_dir, "data_versions"))
    copy(silence_list, os.path.join(silence_dir, "data_versions"))
    # Only the downloaded part: files in StreamingAssets come with every installed client.
    # The few silence blocks are taken from either place.
    hotfix = [os.path.join(p, "AssetBundles")]
    for label, lst, target, dirs in (
            ("graphics", res_list, os.path.join(res_dir, "AssetBundles"), hotfix),
            ("game data", data_list, data_dir, hotfix),
            ("silence data", silence_list, silence_dir, hotfix + [os.path.join(sa, "AssetBundles")])):
        found, copied = copy_blocks(lst, dirs, target)
        print("  %s: %d block files (%d new) -> %s" % (label, found, copied, target))

    region = {
        "RegionInfo": {
            "ResourceUrl": "{mirror}/client_game_res/" + branch,
            "NextResourceUrl": "{mirror}/client_game_res/" + branch,
            "ResourceUrlBak": branch,
            "ResourceUrlBackup": "",
            "DataUrl": "{mirror}/client_design_data/" + branch,
            "DataUrlBackup": "",
            "NextResVersionConfig": {"Branch": branch, "Md5": "0", "ReleaseTotalSize": "0",
                                     "Relogin": False, "Version": 0},
            "ResVersionConfig": {
                "Branch": branch, "VersionSuffix": SUFFIX, "Version": res_rev,
                "ReleaseTotalSize": "0", "Relogin": False,
                "Md5": "\n".join(md5_entry(n, res_list) for n in ("res_versions_remote", "res_versions_external")),
            },
            "GameBiz": "hk4e_global",
            "AreaType": "OVERSEAS",
            "ClientDataVersion": data_rev,
            "ClientDataMd5": md5_entry("data_versions", data_list),
            "ClientSilenceDataVersion": silence_rev,
            "ClientSilenceDataMd5": md5_entry("data_versions", silence_list),
            "ClientVersionSuffix": SUFFIX,
            "ClientSilenceVersionSuffix": SUFFIX,
            "UseGateserverDomainName": False,
            "GateserverIp": "127.0.0.1",
            "GateserverPort": 22102,
            "PrivacyPolicyUrl": "",
            "CdkeyUrl": "",
        },
        "Retcode": 0,
    }
    out = os.path.join(os.path.expanduser(args.data), "version", version, "%s%s.json" % (channel, version))
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        json.dump(region, f, indent=4)
        f.write("\n")
    print("Region file: " + out)


if __name__ == "__main__":
    main()
