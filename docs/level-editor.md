# The level editor

"My Miliastra Wonderland" in the game opens the official level editor. With it players build their
own levels on your server, try them and publish them for everybody there. This page is for game
version 7.3.0 on PC.

The game needs an official extra program for it, the **Miliastra Sandbox** (about 550 MB). It is not
part of the game download.

## For server owners

### Get the package now

Type once in the server console:

```
editor download
```

The server loads the package from its official address, checks it and keeps it in `data/editor/`.
`editor` alone says whether it is there. From then on GCLauncher gets it from your server.

> [!IMPORTANT]
> **Do this soon.** The official address only offers the package for the current game version. When
> the next version is out, 7.3.0 can disappear there, and then only servers that already have the
> package can still hand it out. Keep a copy of the zip file somewhere safe.

- You need about 1.1 GB of free space for the download; the package itself takes 550 MB.
- You can also put the zip file into `data/editor/` yourself. Its name does not matter.
- Only the unchanged original is handed out. The server compares its SHA-256:
  `9aad52579521c225070fe467e9bd32d294c412c276cc37630e9a1d0a151d18d8`
- `ServerUpdate` keeps the folder. The package is not in the releases or the resource pack.
- In the game the command is `/editor` and needs the permission `server.editor`.

You do this once, and all your players get the package from you. GCLauncher asks no other address:
without the package on your server they do not get it. A server that runs in
GCLauncher on your own PC loads it by itself.

### Where the levels are

Uploaded levels are files in `resources/Server/Wonderlands`. **Nobody reviews them:** what a player
publishes is there for everyone on your server at once. To remove one, delete its files and use
`/build reload` or restart the server.

## For players

### What you need

- The game on PC. The editor is not tested on Android.
- [GCLauncher](https://github.com/propanisen/GCLauncher) 0.11.7 or newer. It gets the Sandbox
  from your server by itself when you start the game and shows the progress next to **Start Game**. *Settings → Game →
  Level editor* turns that off.
- A Wonderland figure. The game lets you make one the first time you go into the Wonderland.

If the launcher says that the game folder is protected (Windows), run it once as administrator and
start the game.

### Build and try

1. Go into the hall with `/gm wonderland`.
2. Open the Paimon menu and choose "My Miliastra Wonderland".
3. Create a level or edit one, and save it.
4. Choose the test play in the menu of the editor, and there the direct upload. **The first time this
   only starts the Sandbox.** Wait until it is ready (about 40 seconds), then do the same again. Now
   the level starts.
5. Leave the test play with Escape. You are back in the editor.

Your work is saved on your PC, not on the server. The editor can also save a level as a file;
the window for that may open behind the game.

### Publish

Upload the level in the list of "My Miliastra Wonderland", then publish it. It is on the list of all
players at once. You can upload a newer version later or take the level back. One player can have up
to 50 uploaded levels.

A new level is called after its builder, for example "Lumine 1". Name, description and cover cannot
be set in the game yet. The server owner changes them in the files: the texts in the `.json`, and a
`.jpg` or `.png` with the same name as cover.

### What levels can do here

The logic of a level runs on the server, and this server knows about 300 of the 503 kinds of logic nodes.
Played in the game: tabs, variables, text boxes, timers, signals, creatures, objects that move or
follow a path, and winning or losing a game. Among those that do not work are skills of the figure,
shops and cameras. The server log names every node that a level uses and the server does not know.
More in [status.md](status.md#activities).

## Share a level

A level from the editor has three files with the same name, for example `who_is_it.json`,
`who_is_it.level` and `who_is_it.project`, and a picture if you like. Share all of them together. To
use a level somebody else shared, copy them into `resources/Server/Wonderlands` and use
`/build reload` or restart the server. Look at the `rewards` in the `.json` first.

"Who Is It?" in the resource pack was made this way.

There is a second, simpler way to build, with commands in the chat:
[Build and share Wonderlands](wonderlands.md).

## When something does not work

| What you see | What to do |
| --- | --- |
| The test play does not start | The first try only starts the Sandbox. Wait and try again. |
| It never starts | Look for `BeyondAssets/BeyondAssistEditor/BeyondEditor.exe` in the game folder. If it is missing, start the game with GCLauncher and wait for the download. If nothing happens, the server does not offer the package: ask its owner. |
| It stopped working after the server restarted | Close the Sandbox (`BeyondEditor.exe`) and start the test play again. |
| `editor download` finds nothing | The official address no longer offers 7.3.0. You need the zip file from somebody who has it. |
| "is not the original editor package" in the server log | The zip file is damaged or changed. Delete it and load it again. |
