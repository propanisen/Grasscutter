# Android 7.2.0 download mirror

This mirror lets Android clients download the 7.2 game files from your own server instead of the internet.

- It holds the files of `OSRELAndroid7.2.0`, about 78 GB.
- The server serves them with the region file, so phones on the same network fetch them locally.
- Once the official servers move on to the next version, the mirror is the only remaining source of the 7.2 files.

**Status:** ❔ Not tested with a phone yet.
- Verified: the folder layout and the downloader. Each file is checked against the md5 of the official list.
- Not done yet: serving the mirror from Grasscutter and the matching `OSRELAndroid7.2.0.json`.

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

## Folder layout in the container

The mirror is a separate volume mounted at `/opt/gc-mirror`. It holds no data that cannot be fetched again, so it is left out of backups.

```text
/opt/gc-mirror/
├── mirror_res.py, versions.json        copy of this folder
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

## Setting up a new container

1. **Add a volume of at least 100 GB** on the Proxmox host. It is mounted right away, without a restart:

   ```sh
   pct set <ct> -mp0 local-lvm:100,mp=/opt/gc-mirror,backup=0
   ```

2. **Download the resources** in the container. This takes one to two hours. Stopping and starting it again resumes where it stopped.

   ```sh
   cp tools/android-mirror-7.2.0/{mirror_res.py,versions.json} /opt/gc-mirror/
   tmux new -d -s gc-mirror 'python3 /opt/gc-mirror/mirror_res.py 4 2>&1 | tee -a /opt/gc-mirror/mirror.log'
   ```

3. **Copy the game data.** Install the official game in Waydroid, let its download finish, then run on the PC:

   ```sh
   sudo -v
   tools/android-mirror-7.2.0/copy_data_from_waydroid.sh <backup-folder> root@<proxmox-host> <ct>
   ```

   - The script first copies the files into `<backup-folder>`, already sorted into the mirror's folders, then sends them to the container.
   - Keep the backup. It is the only part of the mirror that cannot be downloaded again.
   - A new container needs no Waydroid. Send the backup there:

     ```sh
     tar -C <backup-folder> -cf - . | ssh root@<proxmox-host> \
         "pct exec <ct> -- bash -c 'mkdir -p /opt/gc-mirror/client_design_data/7.2_live && tar -C /opt/gc-mirror/client_design_data/7.2_live -xf -'"
     ```

4. **Waydroid with an NVIDIA card** (Bazzite) needs a few extra steps:
   - `waydroid init` needs `-c https://ota.waydro.id/system -v https://ota.waydro.id/vendor`.
   - Run `waydroid-nvidia-setup` after `waydroid init`.
   - Enable `wd-venus` as a user service with `systemctl --user enable --now wd-venus`.
   - The game needs the ARM translation **libndk**. With libhoudini it hangs at start.
