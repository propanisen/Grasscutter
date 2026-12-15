#!/usr/bin/env bash
# Copy the game data (design data) and silence data that the official Android
# client downloaded in Waydroid into a local backup folder, and from there to
# the mirror on the server.
#
# The official download path of these files carries a suffix that is not stored
# on the device, so the server mirror cannot fetch them itself. Keep the backup:
# once the official servers move on, it is the only copy.
#
# The backup already has the mirror's layout: its content goes to
# <mirror folder>/client_design_data/7.2_live/ as it is.
#
# Usage:
#   sudo -v
#   copy_data_from_waydroid.sh <backup-folder> [<mirror-folder>]
# <mirror-folder> is a folder on this PC (e.g. /opt/gc-mirror) or one on the server over SSH
# (e.g. user@192.168.1.30:/opt/gc-mirror). Without it only the backup is made.
set -euo pipefail

BACKUP=${1:?backup folder, e.g. ~/Grasscutter-Android/server-mirror/client_design_data/7.2_live}
MIRROR=${2:-}
SRC=${WAYDROID_FILES:-$HOME/.local/share/waydroid/data/media/0/Android/data/com.miHoYo.GenshinImpact/files}
# Paths the client asks the mirror for; the versions come from the region file.
DATA_DIR=output_49008628_0000000000/client/General/AssetBundles
SILENCE_DIR=output_48722240_0000000000/client_silence/General/AssetBundles

# The client names its lists *_remote while downloading and *_persist once it is done.
pick() { if sudo test -f "$SRC/$1_persist"; then echo "$1_persist"; else echo "$1_remote"; fi; }

# copy_set <list-name> <target-folder>: the list as data_versions plus every block it names.
copy_set() {
  local list target names missing=0
  list=$(pick "$1")
  target="$BACKUP/$2"
  names=$(sudo cat "$SRC/$list" | python3 -I -c 'import json, sys
for line in sys.stdin:
    if line.strip():
        print("AssetBundles/" + json.loads(line)["remoteName"])')
  for f in $names; do
    sudo test -f "$SRC/$f" || { echo "missing: $f"; missing=$((missing + 1)); }
  done
  if [ "$missing" -gt 0 ]; then
    echo "$missing files of $list are not downloaded yet; let the client finish first." >&2
    exit 1
  fi
  mkdir -p "$target"
  # shellcheck disable=SC2086
  sudo tar -C "$SRC/AssetBundles" -cf - ${names//AssetBundles\//} | tar -C "$target" -xf -
  sudo cat "$SRC/$list" > "$target/data_versions"
  echo "Backed up $list and $(echo "$names" | wc -l) files to $target."
}

copy_set data_versions "$DATA_DIR"
copy_set silence_data_versions "$SILENCE_DIR"

if [ -n "$MIRROR" ]; then
  SUB=client_design_data/7.2_live
  case "$MIRROR" in
    *:*)
      HOST=${MIRROR%%:*}
      DEST="${MIRROR#*:}/$SUB"
      tar -C "$BACKUP" -cf - . | ssh "$HOST" "mkdir -p '$DEST' && tar -C '$DEST' -xf -"
      ;;
    *)
      DEST="$MIRROR/$SUB"
      mkdir -p "$DEST"
      tar -C "$BACKUP" -cf - . | tar -C "$DEST" -xf -
      ;;
  esac
  echo "Copied them to $DEST."
fi
