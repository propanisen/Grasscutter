#!/usr/bin/env python3
"""Fills the generated pages of the GitHub wiki from docs/, so both never differ.

    python3 tools/wiki-build.py <checkout of Grasscutter.wiki> [folder with the generated lists]

Story and What-works are copies of docs/story.md and docs/status.md. The long lists come from
tools/storywalk-md.py and tools/unplayable-quests-md.py; write them into a folder and pass it.
All other wiki pages are written by hand in the wiki itself.
"""
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
REPO = "https://github.com/propanisen/Grasscutter/blob/main/"
PAGES = {
    "status.md": "What-works",
    "story.md": "Story",
    "unplayable-quests.md": "Unplayable-quests",
    "storywalk-archon.md": "Story-walk-Archon-Quests",
    "storywalk-story.md": "Story-walk-Story-Quests",
    "storywalk-world.md": "Story-walk-world-quests",
}


def relink(match):
    link = match.group(1)
    if link.startswith(("http", "#")):
        # Links to the wiki itself only need the page name there.
        return "](" + link.replace("https://github.com/propanisen/Grasscutter/wiki/", "") + ")"
    path, _, anchor = link.partition("#")
    anchor = "#" + anchor if anchor else ""
    if path in PAGES:
        return f"]({PAGES[path]}{anchor})"
    return f"]({REPO}{os.path.normpath(os.path.join('docs', path))}{anchor})"


def main():
    wiki = sys.argv[1]
    lists = sys.argv[2] if len(sys.argv) > 2 else None
    for file, page in PAGES.items():
        folder = os.path.join(ROOT, "docs")
        if file not in ("status.md", "story.md"):
            if not lists:
                continue
            folder = lists
        with open(os.path.join(folder, file), encoding="utf-8") as f:
            text = re.sub(r"\]\(([^)\s]+)\)", relink, f.read())
        with open(os.path.join(wiki, page + ".md"), "w", encoding="utf-8") as f:
            f.write(text)
        print(page)


if __name__ == "__main__":
    main()
