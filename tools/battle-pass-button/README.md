# Hiding "Unlock Gnostic Hymn"

The 7.3.0 client shows this button in the Battle Pass even when the pass is paid; no field of the
Battle Pass messages changes that. `hide.lua` hides it. The server sends it after the login when the
player's pass is paid (`BattlePassButton`), but not to phones and tablets.

`build.sh LUAC` compiles it to `src/main/resources/lua/battle_pass_button.luac`, with the same luac as
the [autoplay button](../card-game-button/README.md). The path of the button belongs to the 7.3.0
client and has to be looked up again after a game update.
