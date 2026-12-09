# Android 7.2.0 download mirror

This mirror lets Android clients download the 7.2 game files from your own server instead of the internet.

- It holds the files of `OSRELAndroid7.2.0`, about 78 GB.
- The server serves them with the region file, so phones on the same network fetch them locally.
- Once the official servers move on to the next version, the mirror is the only remaining source of the 7.2 files.

**Status:** ✅ Tested 2026-12-08 with a phone: the whole download came from the mirror at LAN speed.

The mirror works with any server that runs Grasscutter: Linux or Windows, a normal PC, a VM or a
container. The examples use `/opt/gc-mirror` as the folder; any folder with about 100 GB free
space works, e.g. `D:\gc-mirror` on Windows. Tested so far only on Linux (a Debian container);
on Windows the steps are written down but not tried yet.

## What the client downloads

| Part | Version | Size | Where it comes from |
| --- | --- | --- | --- |
| Resources: graphics, all four voice languages, music, videos | 49008628, suffix `644b3d946e` | 76.3 GB, 1742 files | `mirror_res.py` downloads them from the official server. |
| Game data (design data) | 49008628, suffix not known | 1.26 GB, 533 files | Copied from a Waydroid client by `copy_data_from_waydroid.sh`. |
| Silence data | 48722240, suffix not known | 19 KB, 4 files | Copied the same way as the game data. |

### Where the values come from

- **Version numbers:** the title screen of the official client shows `OSRELAndroid7.2.0_R49008628_S48722240_D49008628`.
- **Resource suffix:** the `base_revision` file of a downloaded client.
- **File lists:** the lists the client keeps (`res_versions_remote`, `data_versions_remote`, `silence_data_versions_remote`).
  - Each line carries an md5 and an xxHash64 (`hash`) of the file.
- **Data and silence suffixes:** not stored on the device. This is why those files are copied from Waydroid instead of being downloaded.

## Folder layout

The mirror folder (here `/opt/gc-mirror`) can be a plain folder or a disk of its own. Only the game
data cannot be fetched again (see step 3 below); everything else can be left out of backups.

```text
/opt/gc-mirror/
├── done.txt                            files mirror_res.py has finished
├── mirror.log
├── client_game_res/7.2_live/output_49008628_644b3d946e/client/Android/
│   ├── res_versions_external           lists, as on the official server
│   ├── res_versions_medium
│   ├── res_versions_streaming
│   ├── patch_node_versions
│   ├── base_revision
│   ├── ctable.dat, hardware_model_config.json, vulkan_gpu_list_config.txt, svc_catalog
│   ├── AssetBundles/blocks/NN/*.blk    graphics and models
│   ├── AudioAssets/*.pck               music and effects
│   ├── AudioAssets/<Language>/*.pck    English(US), Japanese, Korean, Chinese
│   └── VideoAssets/Android/*.usm       cutscenes
└── client_design_data/7.2_live/
    ├── output_49008628_0000000000/client/General/AssetBundles/
    │   ├── data_versions               list of the game data
    │   └── blocks/NN/*.blk             game data (533 files)
    └── output_48722240_0000000000/client_silence/General/AssetBundles/
        ├── data_versions               list of the silence data
        └── blocks/00/*.blk             silence data (4 files)
```

The game data paths are the ones the 7.2 client asked for on the first phone test. `0000000000` is our own suffix from the region file; the official one is not known.

**One silence file is older.** `blocks/00/29342328.blk` of the silence data exists only in the
version that comes with the APK (752 bytes); the newer one (15 784 bytes) was never downloaded
by the Waydroid client. The mirror's silence `data_versions` therefore lists the APK version
(md5 `46a28b059aa8017751409eda49ebb32d`, hash `bf9ec4f324e5c0b6`, 752 bytes), and the region file
names that list (md5 `9919a2ed2aa58aaeaa2b1e1671b0e26a`, hash `56c0b4d5cd98a2e0`, 521 bytes).
The unchanged list is kept next to it as `data_versions.official-15784`. With the official list
the client stops with error -9011, because the file size never matches. The `hash` field is
xxHash64 of the file.

The sub-folders for listed files follow these rules:

| Listed name | Folder below `client/Android/` |
| --- | --- |
| `*.pck` | `AudioAssets/` |
| `*.usm` | `VideoAssets/` |
| `blocks/...` | `AssetBundles/` |
| anything else | `client/Android/` itself |

The official server confirmed each rule, and `mirror_res.py` checks every file's md5.

## Setting up the mirror

1. **Make a folder with at least 100 GB free**, on the server or a disk the server can read.
   - On Proxmox, a volume for a container is mounted right away, without a restart:
     `pct set <ct> -mp0 local-lvm:100,mp=/opt/gc-mirror,backup=0`

2. **Download the resources.** This needs Python 3 and takes one to two hours. Stopping and
   starting it again resumes where it stopped. Run it on the server, or on any PC and copy the
   folder over afterwards.

   Linux:

   ```sh
   python3 tools/android-mirror-7.2.0/mirror_res.py 4 /opt/gc-mirror
   ```

   Windows (PowerShell):

   ```powershell
   py tools\android-mirror-7.2.0\mirror_res.py 4 D:\gc-mirror
   ```

   The `4` is the number of parallel downloads.

3. **Copy the game data.** It cannot be downloaded, so it comes from a client that downloaded
   it. Install the official game in Waydroid (Linux), let its download finish, then run:

   ```sh
   sudo -v
   tools/android-mirror-7.2.0/copy_data_from_waydroid.sh <backup-folder> <mirror-folder>
   ```

   - `<mirror-folder>` is a folder on this PC (`/opt/gc-mirror`) or one on a Linux server over
     SSH (`user@192.168.1.30:/opt/gc-mirror`). For a Windows server, leave it out and copy
     `<backup-folder>` into `<mirror folder>\client_design_data\7.2_live\` yourself.
   - The script first copies the files into `<backup-folder>`, already sorted into the mirror's
     folders, then into the mirror.
   - Keep the backup. It is the only part of the mirror that cannot be downloaded again.
   - A new server needs no Waydroid: copy the backup into
     `<mirror folder>/client_design_data/7.2_live/`.

4. **Point Grasscutter at the mirror.** In `config.json`, set `server.http.mirrorPath` to the
   folder, e.g. `"/opt/gc-mirror"` or `"D:/gc-mirror"`, then restart Grasscutter.

5. **Waydroid with an NVIDIA card** (Bazzite) needs a few extra steps:
   - `waydroid init` needs `-c https://ota.waydro.id/system -v https://ota.waydro.id/vendor`.
   - Run `waydroid-nvidia-setup` after `waydroid init`.
   - Enable `wd-venus` as a user service with `systemctl --user enable --now wd-venus`.
   - The game needs the ARM translation **libndk**. With libhoudini it hangs at start.
