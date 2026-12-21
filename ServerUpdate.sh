#!/bin/sh
# Update this server folder to the newest release of propanisen/Grasscutter.
#
# What it does:
#   - downloads the newest release zip and checks it against SHA256SUMS
#   - backs up the old jar, start scripts and data/ to backups/<date>/
#   - replaces the jar, start scripts, update scripts and README
#   - updates data/: files you have not changed are replaced; files you changed are kept
#     and the release version is saved next to them as <name>.new
#   - updates the resource pack with "git pull" if resources/ is a git clone
#
# It never touches config.json, the MongoDB database, plugins/ or keys.
#
# Usage: ./ServerUpdate.sh [--check] [--yes]
#   --check  only say whether a newer release exists
#   --yes    do not ask before updating
#
# The whole script is inside main() so that replacing this file during the update is safe.

REPO="propanisen/Grasscutter"
API="https://api.github.com/repos/$REPO/releases/latest"

say() { printf '%s\n' "$*"; }
die() { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

fetch() { # fetch URL FILE
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL -o "$2" "$1"
    elif command -v wget >/dev/null 2>&1; then
        wget -q -O "$2" "$1"
    else
        die "curl or wget is needed"
    fi
}

unpack() { # unpack ZIP DIR
    if command -v unzip >/dev/null 2>&1; then
        unzip -q "$1" -d "$2"
    elif command -v bsdtar >/dev/null 2>&1; then
        bsdtar -xf "$1" -C "$2"
    elif command -v python3 >/dev/null 2>&1; then
        python3 -m zipfile -e "$1" "$2"
    else
        die "unzip, bsdtar or python3 is needed to unpack the release"
    fi
}

hash_of() { sha256sum "$1" | cut -d' ' -f1; }

json_value() { # json_value KEY FILE: first "KEY": "value" in the file
    grep -o "\"$1\": *\"[^\"]*\"" "$2" | head -n 1 | sed 's/.*: *"\(.*\)"/\1/'
}

update_data() { # update_data NEWDATA BACKUP
    new_data=$1
    backup=$2
    manifest=.update/data.sha256
    new_manifest=.update/data.sha256.tmp
    : >"$new_manifest"
    mkdir -p data
    (cd "$new_data" && find . -type f | sed 's|^\./||') | while IFS= read -r f; do
        new_hash=$(hash_of "$new_data/$f")
        printf '%s  %s\n' "$new_hash" "$f" >>"$new_manifest"
        if [ ! -f "data/$f" ]; then
            mkdir -p "data/$(dirname "$f")"
            cp "$new_data/$f" "data/$f"
            say "  data/$f: added"
            continue
        fi
        old_hash=$(hash_of "data/$f")
        [ "$old_hash" = "$new_hash" ] && continue
        shipped=""
        [ -f "$manifest" ] && shipped=$(awk -v f="$f" 'substr($0, 67) == f { print $1; exit }' "$manifest")
        if [ -n "$shipped" ] && [ "$shipped" != "$old_hash" ]; then
            # Changed by the server owner since the last update: keep it.
            cp "$new_data/$f" "data/$f.new"
            say "  data/$f: KEPT (changed by you); release version saved as data/$f.new"
        else
            mkdir -p "$backup/data/$(dirname "$f")"
            cp "data/$f" "$backup/data/$f"
            cp "$new_data/$f" "data/$f"
            say "  data/$f: updated (old file in $backup/data/)"
        fi
    done
    mv "$new_manifest" "$manifest"
}

update_resources() {
    if [ ! -d resources ]; then
        say "No resources/ folder. Get the resource pack with:"
        say "  git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources"
        return
    fi
    if [ ! -d resources/.git ]; then
        say "resources/ is not a git clone: update the resource pack by hand."
        return
    fi
    if ! command -v git >/dev/null 2>&1; then
        say "git is not installed: run \"git -C resources pull\" after installing git."
        return
    fi
    say "Updating the resource pack..."
    if git -C resources pull --ff-only; then
        say "Resource pack is up to date."
    else
        say "WARNING: the resource pack could not be updated automatically"
        say "(local changes in resources/?). Run \"git -C resources status\" to see them."
    fi
}

main() {
    cd "$(dirname "$0")" || exit 1
    check_only=0
    assume_yes=0
    for arg in "$@"; do
        case $arg in
            --check) check_only=1 ;;
            --yes | -y) assume_yes=1 ;;
            *) die "unknown option: $arg (use --check or --yes)" ;;
        esac
    done
    command -v sha256sum >/dev/null 2>&1 || die "sha256sum is needed"

    tmp=$(mktemp -d) || die "cannot create a temporary folder"
    trap 'rm -rf "$tmp"' EXIT INT TERM
    fetch "$API" "$tmp/release.json" || die "cannot reach GitHub ($API)"
    tag=$(json_value tag_name "$tmp/release.json")
    [ -n "$tag" ] || die "no release found"
    current=$(cat .update/release-tag 2>/dev/null)
    say "Installed release: ${current:-unknown}"
    say "Newest release:    $tag"

    if [ "$current" = "$tag" ]; then
        say "The server is up to date."
        [ "$check_only" = 1 ] && return 0
        update_resources
        return 0
    fi
    [ "$check_only" = 1 ] && { say "An update is available. Run ./ServerUpdate.sh to install it."; return 0; }

    if pgrep -f "java.*-jar.*grasscutter-[^ ]*\.jar" >/dev/null 2>&1; then
        say "WARNING: a Grasscutter server seems to be running. Stop it before updating."
        [ "$assume_yes" = 1 ] || { printf 'Continue anyway? [y/N] '; read -r answer; [ "$answer" = y ] || [ "$answer" = Y ] || exit 1; }
    fi

    zip_url=$(grep -o '"browser_download_url": *"[^"]*\.zip"' "$tmp/release.json" | head -n 1 | sed 's/.*: *"\(.*\)"/\1/')
    sums_url=$(grep -o '"browser_download_url": *"[^"]*SHA256SUMS"' "$tmp/release.json" | head -n 1 | sed 's/.*: *"\(.*\)"/\1/')
    [ -n "$zip_url" ] || die "the release has no zip"
    zip_name=${zip_url##*/}
    say "Downloading $zip_name..."
    fetch "$zip_url" "$tmp/$zip_name" || die "download failed"
    if [ -n "$sums_url" ]; then
        fetch "$sums_url" "$tmp/SHA256SUMS" || die "download of SHA256SUMS failed"
        expected=$(grep -F " $zip_name" "$tmp/SHA256SUMS" | cut -d' ' -f1)
        [ "$expected" = "$(hash_of "$tmp/$zip_name")" ] || die "checksum of $zip_name does not match: download again later"
        say "Checksum OK."
    fi
    mkdir "$tmp/x"
    unpack "$tmp/$zip_name" "$tmp/x" || die "cannot unpack $zip_name"
    new=$(find "$tmp/x" -mindepth 1 -maxdepth 1 -type d | head -n 1)
    [ -n "$new" ] && ls "$new"/grasscutter-*.jar >/dev/null 2>&1 || die "the release zip has no server jar"

    # Release notes callouts (resource pack, database changes and the like).
    if [ -f "$new/RELEASE-NOTES.md" ]; then
        awk '/^> \[!(IMPORTANT|WARNING|CAUTION)\]/ { show = 1 } show && !/^>/ { show = 0 } show' \
            "$new/RELEASE-NOTES.md" | sed 's/^> *//'
    fi
    if [ "$assume_yes" != 1 ]; then
        printf 'Update to %s? config.json and the database stay as they are. [y/N] ' "$tag"
        read -r answer
        [ "$answer" = y ] || [ "$answer" = Y ] || exit 1
    fi

    backup="backups/$(date +%Y-%m-%d_%H%M%S)-before-$tag"
    mkdir -p "$backup" .update
    say "Backup: $backup/"
    for f in grasscutter-*.jar start.sh ServerStart.sh ServerStart.cmd ServerUpdate.sh ServerUpdate.cmd README.md; do
        [ -f "$f" ] && cp -p "$f" "$backup/"
    done
    # A jar that is not in the new release (other version name) moves to the backup only.
    for f in grasscutter-*.jar; do
        [ -f "$f" ] && [ ! -f "$new/$f" ] && rm -f "$f"
    done
    for f in "$new"/*; do
        [ -f "$f" ] && cp "$f" .
    done
    chmod +x ServerStart.sh ServerUpdate.sh 2>/dev/null
    say "Jar and scripts updated."

    if [ -d "$new/data" ]; then
        say "Updating data/..."
        update_data "$new/data" "$backup"
    fi

    printf '%s\n' "$tag" >.update/release-tag
    update_resources
    say "Done: $tag is installed. Start the server again with ./ServerStart.sh."
    [ -f start.sh ] && say "start.sh is now ServerStart.sh. The old start.sh stays for setups that still call it."
    say "To go back, copy the files from $backup/ back into this folder."
}

main "$@"; exit $?
