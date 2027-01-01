#!/bin/sh
# usage: build.sh LUAC : LUAC is a luac 5.3 that writes the client's format (see ../card-game-button/README.md)
cd "$(dirname "$0")" && t=$(mktemp) && "$1" -s -o "$t" icon.lua &&
    python3 ../card-game-button/renumber.py "$t" ../../src/main/resources/lua/shop_mora_icon.luac; rm -f "$t"
