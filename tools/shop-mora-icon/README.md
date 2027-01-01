# Mora icon for crystals and the Blessing

The 7.3.0 client writes the prices of its top-up products as plain text and cannot show an icon there.
`icon.lua` replaces the word "Mora" with the icon: the crystal packs switch to the price label of
ordinary goods, the Blessing gets the icon behind its number. The server sends it after the login
(`CrystalShop.showMoraIcon`), but not to phones and tablets. Without it the prices stay readable text.

`build.sh LUAC` compiles it to `src/main/resources/lua/shop_mora_icon.luac`, with the same luac as the
[autoplay button](../card-game-button/README.md). The paths and the class `JCKAHBINCGH` (item id and
count of a currency display) belong to the 7.3.0 client and have to be looked up again after a game
update.
