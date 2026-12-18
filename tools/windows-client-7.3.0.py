#!/usr/bin/env python3
"""Download the Windows client 7.3.0 of the anime game from the official download server.

Usage: python3 windows-client-7.3.0.py <folder> [--languages en,ja|all|none] [--parallel <n>] [--verify]
  e.g. python3 tools/windows-client-7.3.0.py /var/mnt/apps/7.3.0

It downloads the same files the official launcher does (its "Sophon" download): a list per part
(the game, and one per voice language) names every file and the pieces ("chunks") it is made of.
Every chunk is checked against the md5 the list gives. Stopping (Ctrl+C) and running the same
command again goes on where it stopped.

  --languages <list>  voice languages: en, ja, ko, zh (comma-separated), all, or none.
                      Without it, the script asks.
  --parallel <n>      parallel chunk downloads (default 16)
  --verify            also check the md5 of every finished file at the end (reads everything once)

The folder must be empty or hold an unfinished download of this version; another version's
client in it is never touched. Needs Python 3.8+ and zstd support: Python 3.14 has it built in,
older ones need "pip install zstandard" or the zstd program.
"""
import hashlib
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

VERSION = "7.3.0"
BUILD = "https://autopatchhk.yuanshen.com/client_app/sophon/{kind}/cxhpq4g4rgg0/BtRWXiaLg4hN"
# From the official launcher API (getBuild, build BtRWXiaLg4hN), as recorded in
# github.com/tiennm99/genshin-repository data/versions.json. Checksum = md5 of the unpacked list.
PARTS = {
    "game": ("manifest_dfa2d93d0a011478_31bbfe8ed803d419e20c9b8b5ce93738", 142786177719),
    "en": ("manifest_2aa41a14529f09e0_b9476828cc43d3cd53bbd54a0340b8dc", 19417784463),
    "ja": ("manifest_3a421cdca01b197b_23a784ed1cfa57576b96c16b8a6a0ae5", 17847039918),
    "ko": ("manifest_7b0d2753a98aeb32_61805d2edf886bb0982a7d61dad54ce8", 15822565840),
    "zh": ("manifest_200f54854cbbe565_ca4ed193570f335a8438a6fb37e462c2", 15025752452),
}
LANGUAGES = {"en": "English(US)", "ja": "Japanese", "ko": "Korean", "zh": "Chinese"}


class Stop(Exception):
    """A problem the user can fix; printed without a traceback."""


# ---------------------------------------------------------------- output

TTY = sys.stdout.isatty()
try:
    "█░".encode(sys.stdout.encoding or "ascii")
    FULL, EMPTY = "█", "░"
except (UnicodeEncodeError, LookupError):
    FULL, EMPTY = "#", "-"


def say(text=""):
    print(("\r\x1b[K" if TTY else "") + text, flush=True)


def gb(n):
    return f"{n / 2**30:.1f} GB"


def amount(done, total):
    if total >= 2**30:
        return f"{done / 2**30:.1f}/{total / 2**30:.1f} GB"
    return f"{done / 2**20:.1f}/{total / 2**20:.1f} MB"


class Progress:
    """A progress bar in one line (on a terminal), or a line every 5 % (in a log)."""

    def __init__(self, label, total):
        self.label, self.total, self.done = label, max(total, 1), 0
        self.start = self.drawn = time.time()
        self.step = -1
        self.lock = threading.Lock()

    def add(self, size):
        with self.lock:
            self.done += size
            now = time.time()
            if TTY:
                if now - self.drawn >= 0.25:
                    self.drawn = now
                    sys.stdout.write("\r" + self.text() + "\x1b[K")
                    sys.stdout.flush()
            elif int(self.done * 20 / self.total) != self.step:
                self.step = int(self.done * 20 / self.total)
                print(self.text(), flush=True)

    def text(self):
        fraction = min(self.done / self.total, 1.0)
        speed = self.done / max(time.time() - self.start, 0.001)
        left = int((self.total - self.done) / speed) if speed and fraction < 1 else 0
        filled = int(fraction * 30)
        return (f"{self.label} {FULL * filled}{EMPTY * (30 - filled)} {fraction * 100:5.1f}%  "
                f"{amount(self.done, self.total)}  {speed / 2**20:.1f} MB/s  "
                f"left {left // 3600}:{left // 60 % 60:02}:{left % 60:02}")

    def finish(self):
        if TTY:
            sys.stdout.write("\r" + self.text() + "\x1b[K\n")
            sys.stdout.flush()
        else:
            print(self.text(), flush=True)


# ---------------------------------------------------------------- zstd

def _zstd():
    try:
        from compression import zstd  # Python 3.14+
        return zstd.decompress
    except ImportError:
        pass
    try:
        import zstandard
        return lambda data: zstandard.ZstdDecompressor().decompressobj().decompress(data)
    except ImportError:
        pass
    if shutil.which("zstd"):
        return lambda data: subprocess.run(["zstd", "-dc"], input=data, capture_output=True,
                                           check=True).stdout
    raise Stop("no zstd support: use Python 3.14 or newer, or run: pip install zstandard")


# ---------------------------------------------------------------- the file lists (protobuf)

def _varint(b, i):
    result = shift = 0
    while True:
        c = b[i]
        i += 1
        result |= (c & 0x7F) << shift
        shift += 7
        if c < 0x80:
            return result, i


def _fields(b):
    i, out = 0, []
    while i < len(b):
        key, i = _varint(b, i)
        number, kind = key >> 3, key & 7
        if kind == 0:
            value, i = _varint(b, i)
        elif kind == 2:
            n, i = _varint(b, i)
            value, i = b[i:i + n], i + n
        elif kind == 1:
            value, i = b[i:i + 8], i + 8
        elif kind == 5:
            value, i = b[i:i + 4], i + 4
        else:
            raise Stop("the file list has an unknown format.")
        out.append((number, value))
    return out


def parse_list(data):
    """Files of a list: name, size, md5 and chunks (name, offset, sizes, md5s)."""
    files = []
    for _, asset in _fields(data):
        f = {"chunks": []}
        for number, value in _fields(asset):
            if number == 1:
                f["name"] = value.decode()
            elif number == 2:
                c = dict(_fields(value))
                f["chunks"].append({"name": c[1].decode(), "md5": c[2].decode(),
                                    "offset": c.get(3, 0), "size": c[4], "unpacked": c[5],
                                    "packed_md5": c[7].decode() if 7 in c else None})
            elif number == 4:
                f["size"] = value
            elif number == 5:
                f["md5"] = value.decode()
        f.setdefault("size", 0)
        files.append(f)
    return files


def get(url, tries=4):
    for attempt in range(tries):
        try:
            with urllib.request.urlopen(url, timeout=60) as r:
                return r.read()
        except Exception as e:
            if attempt == tries - 1:
                raise
            time.sleep(2 * (attempt + 1))


def load_list(part, unzstd):
    manifest, _ = PARTS[part]
    data = unzstd(get(BUILD.format(kind="manifests") + "/" + manifest))
    if hashlib.md5(data).hexdigest() != manifest.rsplit("_", 1)[1]:
        raise Stop(f"the file list of {part} does not match its checksum; try again later.")
    return parse_list(data)


# ---------------------------------------------------------------- arguments

def parse_args(argv):
    opts = {"folder": None, "languages": None, "parallel": 16, "verify": False}
    it = iter(argv)
    for a in it:
        if a in ("-h", "--help"):
            print(__doc__)
            sys.exit(0)
        if a == "--verify":
            opts["verify"] = True
        elif a in ("--languages", "--parallel"):
            value = next(it, None)
            if value is None:
                sys.exit(f"{a} needs a value.")
            if a == "--parallel":
                opts["parallel"] = int(value)
            else:
                opts["languages"] = parse_languages(value)
                if opts["languages"] is None:
                    sys.exit("--languages takes en, ja, ko, zh (comma-separated), all or none.")
        elif a.startswith("-") or opts["folder"]:
            sys.exit(__doc__)
        else:
            opts["folder"] = os.path.abspath(a)
    if not opts["folder"]:
        sys.exit(__doc__)
    return opts


def parse_languages(text):
    text = text.strip().lower()
    if text in ("all", "a"):
        return list(LANGUAGES)
    if text in ("none", "-"):
        return []
    keys = [k.strip() for k in text.split(",") if k.strip()]
    if not keys or any(k not in LANGUAGES for k in keys):
        return None
    return list(dict.fromkeys(keys))


def choose_languages(opts):
    if opts["languages"] is not None:
        return opts["languages"]
    if not sys.stdin.isatty():
        return ["en"]
    say(f"\nThe game itself is {gb(PARTS['game'][1])}. Which voice languages should it get?")
    for key, lang in LANGUAGES.items():
        say(f"  {key}  {lang:12} {gb(PARTS[key][1]):>8}")
    say(f"  all              {gb(sum(PARTS[k][1] for k in LANGUAGES)):>8}")
    say("  none")
    while True:
        try:
            answer = input("Languages, e.g. en or en,ja [en]: ").strip() or "en"
        except EOFError:
            raise Stop("no answer (input closed).")
        chosen = parse_languages(answer)
        if chosen is not None:
            return chosen
        say("Please type en, ja, ko, zh (comma-separated), all or none.")


# ---------------------------------------------------------------- download

def check_folder(folder):
    """Never write into another version's client."""
    ggm = os.path.join(folder, "GenshinImpact_Data", "globalgamemanagers")
    if os.path.isfile(ggm):
        with open(ggm, "rb") as f:
            m = re.search(rb"(\d+\.\d+\.\d+)_\d+_\d+", f.read())
        if m and m.group(1).decode() != VERSION:
            raise Stop(f"{folder} holds the client {m.group(1).decode()}. Pick an empty folder; "
                       "the other version stays as it is.")


def download(opts):
    folder = opts["folder"]
    os.makedirs(folder, exist_ok=True)
    check_folder(folder)
    unzstd = _zstd()
    languages = choose_languages(opts)
    parts = ["game"] + languages

    say("\nGetting the file lists...")
    files = []
    for part in parts:
        listed = load_list(part, unzstd)
        say(f"  {part:5} {len(listed):5} files, {gb(sum(f['size'] for f in listed))}")
        files += listed

    done_file = os.path.join(folder, f".download-{VERSION}-done.txt")
    done = set()
    if os.path.exists(done_file):
        with open(done_file, encoding="utf-8") as f:
            done = set(f.read().splitlines())
    todo = [f for f in files
            if not (f["name"] in done and os.path.isfile(os.path.join(folder, f["name"]))
                    and os.path.getsize(os.path.join(folder, f["name"])) == f["size"])]
    need = sum(f["size"] for f in todo)
    free = shutil.disk_usage(folder).free
    say(f"\n{len(files)} files, {len(todo)} still to download ({gb(need)}); "
        f"free in {folder}: {gb(free)}.")
    if need > free:
        raise Stop("not enough space in that folder.")

    lock = threading.Lock()
    failed = []
    progress = Progress("Downloading", sum(c["size"] for f in todo for c in f["chunks"]))
    remaining = {}

    def finish(f):
        path = os.path.join(folder, f["name"])
        part = path + ".part"
        if not os.path.exists(part):  # files without chunks (empty files)
            open(part, "wb").close()
        if os.path.getsize(part) != f["size"]:
            with lock:
                failed.append(f["name"])
            say(f"FAILED {f['name']}: wrong size")
            return
        os.replace(part, path)
        with lock, open(done_file, "a", encoding="utf-8") as d:
            d.write(f["name"] + "\n")

    def fetch(job):
        f, c = job
        part = os.path.join(folder, f["name"]) + ".part"
        try:
            packed = get(BUILD.format(kind="chunks") + "/" + c["name"])
            if c["packed_md5"] and hashlib.md5(packed).hexdigest() != c["packed_md5"]:
                raise ValueError("md5 of the download does not match")
            data = unzstd(packed)
            if len(data) != c["unpacked"] or hashlib.md5(data).hexdigest() != c["md5"]:
                raise ValueError("md5 of the unpacked chunk does not match")
            with f["lock"], open(part, "r+b" if os.path.exists(part) else "wb") as out:
                out.seek(c["offset"])
                out.write(data)
        except Exception as e:
            with lock:
                if f["name"] not in failed:
                    failed.append(f["name"])
            say(f"FAILED {f['name']} ({c['name']}): {e}")
            return
        finally:
            progress.add(c["size"])
        with lock:
            remaining[f["name"]] -= 1
            last = remaining[f["name"]] == 0
        if last and f["name"] not in failed:
            finish(f)

    jobs = []
    for f in todo:
        path = os.path.join(folder, f["name"])
        os.makedirs(os.path.dirname(path), exist_ok=True)
        if os.path.exists(path + ".part"):  # an unfinished file starts again
            os.remove(path + ".part")
        f["lock"] = threading.Lock()
        remaining[f["name"]] = len(f["chunks"])
        if not f["chunks"]:
            finish(f)
        jobs += [(f, c) for c in f["chunks"]]
    if jobs:
        with ThreadPoolExecutor(opts["parallel"]) as pool:
            list(pool.map(fetch, jobs))
        progress.finish()
    if failed:
        raise Stop(f"{len(failed)} files failed; run the same command again to retry them.")

    if opts["verify"]:
        check = Progress("Checking", sum(f["size"] for f in files))
        bad = []
        for f in files:
            h = hashlib.md5()
            with open(os.path.join(folder, f["name"]), "rb") as fh:
                for block in iter(lambda: fh.read(1 << 22), b""):
                    h.update(block)
                    check.add(len(block))
            if f.get("md5") and h.hexdigest() != f["md5"]:
                bad.append(f["name"])
        check.finish()
        if bad:
            with open(done_file, "w", encoding="utf-8") as d:
                d.write("\n".join(n for n in done | {f["name"] for f in files} if n not in bad) + "\n")
            raise Stop(f"{len(bad)} files are damaged; run the same command again to fetch them.")
        say("Every file matches its md5.")

    say(f"\nDone. The client {VERSION} is in {folder}"
        + (f" (voices: {', '.join(LANGUAGES[k] for k in languages)})." if languages else "."))


if __name__ == "__main__":
    try:
        download(parse_args(sys.argv[1:]))
    except Stop as s:
        say(f"ERROR: {s}")
        sys.exit(1)
    except KeyboardInterrupt:
        say("\nStopped. Run the same command again to go on; finished files are kept.")
        sys.exit(130)
