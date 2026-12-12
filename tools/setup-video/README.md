# Optional Local Video Clips (`tools/setup-video`)

Public builds of **Luxe** ship **without** copyrighted manufacturer videos. Without bundled clips, every screen works cleanly out of the box (showing Vetrina step artwork + a QR code to SharkNinja's official Getting Started video for your selected model).

If you are building Luxe for your own personal dock and want muted, looping step clips on the **Setup**, **Brew**, and **Froth** screens, you can generate them locally in one command.

## How It Works

1. `build_clips.py` slices short H.264 looping clips (with a 0.5 s crossfade dissolve) plus first-frame JPEG posters into:
   ```text
   app/src/main/assets/clips/<es501|es601|es701>/<name>.mp4
   app/src/main/assets/clips/<es501|es601|es701>/<name>.jpg
   ```
2. `app/src/main/assets/clips/` is **git-ignored**, so you will never accidentally push copyrighted media to GitHub.
3. At runtime, `ClipAssets` (`ui/components/Clip.kt`) automatically detects clips matching the active machine model (`ES501`, `ES601`, or `ES701`) and plays them in place.

## Generating & Pushing Clips Over Wi-Fi (Zero Cable, Survives OTA Updates)

Install `ffmpeg` and `yt-dlp` (`brew install ffmpeg yt-dlp`), open **Care → Settings → Machine → Receive over Wi-Fi** on your dock, and run:

```bash
# Ninja Luxe Café Premier (ES601 — official YouTube Getting Started video)
python3 tools/setup-video/build_clips.py --model es601 --download --push http://<dock-ip>:8765/c/<token>

# Ninja Luxe Café Pro (ES701 — official Vimeo Getting Started video)
python3 tools/setup-video/build_clips.py --model es701 --download --push http://<dock-ip>:8765/c/<token>

# Ninja Luxe Café Essential (ES501)
python3 tools/setup-video/build_clips.py --model es501 --download --push http://<dock-ip>:8765/c/<token>

# Or pass your own local MP4 without --download (or omit --push to bake into a local APK build):
python3 tools/setup-video/build_clips.py --model es601 --input /path/to/video.mp4
```

Clips pushed via `--push` (or via the QR upload webpage) are stored in persistent app storage (`filesDir/clips/<model>/`) so they survive every future public GitHub Release update automatically.

## Clip Names Recognized by the App

- **Setup guide (`660×792`):** `setup_00` through `setup_12`
- **Brew guide (`600×480`):** `brew_01` (basket), `brew_02` (grind), `brew_03` (tamp), `brew_04` (lock), `brew_05` (display), `brew_06` (pour)
- **Froth & recipes (`520×520`):** `froth_01` (MILK TYPE), `froth_02` (START FROTH)

You can also record your own 5-second kitchen clips on your phone and drop them into `app/src/main/assets/clips/<model>/` with those exact names.
