#!/usr/bin/env python3
"""
Build optional local looping video clips + first-frame posters for Luxe.

Public builds of Luxe ship WITHOUT copyrighted SharkNinja video files. If you want
short muted looping clips on the Setup, Brew, and Froth guides for your personal dock,
this script slices them from SharkNinja's official "Getting Started" videos (or your
own recordings) into the git-ignored folder:

    app/src/main/assets/clips/<model>/<name>.mp4
    app/src/main/assets/clips/<model>/<name>.jpg

The app automatically detects bundled clips for whichever Ninja Luxe model is active
and falls back cleanly to built-in visuals + official QR links when absent.

Requirements:
    - ffmpeg on PATH
    - yt-dlp on PATH (only if using --download)

Examples:
    python3 tools/setup-video/build_clips.py --model es601 --download
    python3 tools/setup-video/build_clips.py --model es601 --input /path/to/DIwZvdYx9jo.mp4
    python3 tools/setup-video/build_clips.py --model es701 --input /path/to/es701_pro.mp4
"""
import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request

FPS = 24
FADE = 0.5

OFFICIAL_URLS = {
    "es601": "https://www.youtube.com/watch?v=DIwZvdYx9jo",
    "es701": "https://vimeo.com/1084654605",
    "es501": "https://www.youtube.com/watch?v=DIwZvdYx9jo",  # Shared Essential/Premier base mechanics
}

# Format: (output_name, width, height, start_s, end_s, crop_cx_0_1, zoom, crop_cy_0_1)
ES601_CLIPS = [
    # Setup guide (13 steps, portrait 660x792)
    ("setup_00", 660, 792, 98.3, 101.3, 0.40, 1.0, 0.5),
    ("setup_01", 660, 792, 212.9, 217.6, 0.50, 1.0, 0.5),
    ("setup_02", 660, 792, 19.0, 24.8, 0.55, 1.0, 0.5),
    ("setup_03", 660, 792, 96.1, 98.0, 0.40, 1.0, 0.5),
    ("setup_04", 660, 792, 35.0, 44.5, 0.50, 1.0, 0.5),
    ("setup_05", 660, 792, 48.6, 59.2, 0.45, 1.0, 0.5),
    ("setup_06", 660, 792, 69.9, 72.9, 0.68, 1.0, 0.5),
    ("setup_07", 660, 792, 69.9, 72.9, 0.68, 1.0, 0.5),
    ("setup_08", 660, 792, 69.9, 72.9, 0.68, 1.0, 0.5),
    ("setup_09", 660, 792, 123.5, 132.3, 0.45, 1.0, 0.5),
    ("setup_10", 660, 792, 80.0, 86.3, 0.45, 1.0, 0.5),
    ("setup_11", 660, 792, 91.6, 94.8, 0.55, 1.0, 0.5),
    ("setup_12", 660, 792, 217.8, 222.0, 0.50, 1.0, 0.5),
    # Brew guide (6 steps, 5:4 600x480)
    ("brew_01", 600, 480, 143.0, 151.0, 0.50, 1.0, 0.5),
    ("brew_02", 600, 480, 153.5, 160.5, 0.42, 1.0, 0.5),
    ("brew_03", 600, 480, 180.0, 188.0, 0.50, 1.0, 0.5),
    ("brew_04", 600, 480, 199.0, 204.0, 0.50, 1.0, 0.5),
    ("brew_05", 600, 480, 212.0, 217.0, 0.50, 1.0, 0.5),
    ("brew_06", 600, 480, 218.0, 222.0, 0.50, 1.0, 0.5),
    # Froth guides & recipe steps (square 520x520)
    ("froth_01", 520, 520, 280.0, 282.6, 0.66, 1.0, 0.5),
    ("froth_02", 520, 520, 291.0, 295.3, 0.42, 1.0, 0.5),
]

# ES701 Pro (https://vimeo.com/1084654605, 6m49s UK Original Master).
# Adjust timestamps if your regional edit differs; PRs with tuned ES701 timestamps are welcome!
ES701_CLIPS = [
    ("setup_00", 660, 792, 4.0, 9.0, 0.50, 1.0, 0.5),
    ("brew_01", 600, 480, 130.0, 136.0, 0.50, 1.0, 0.5),
    ("brew_02", 600, 480, 142.0, 148.0, 0.50, 1.0, 0.5),
    ("brew_03", 600, 480, 156.0, 162.0, 0.50, 1.0, 0.5),  # Integrated side lever tamper
    ("brew_04", 600, 480, 170.0, 176.0, 0.50, 1.0, 0.5),
    ("brew_05", 600, 480, 182.0, 188.0, 0.50, 1.0, 0.5),
    ("brew_06", 600, 480, 195.0, 201.0, 0.50, 1.0, 0.5),
    ("froth_01", 520, 520, 250.0, 255.0, 0.55, 1.0, 0.5),
    ("froth_02", 520, 520, 265.0, 270.0, 0.50, 1.0, 0.5),
]

MODEL_SPECS = {
    "es501": ES601_CLIPS,
    "es601": ES601_CLIPS,
    "es701": ES701_CLIPS,
}


def probe_dimensions(src: str) -> tuple[int, int]:
    out = subprocess.check_output(
        [
            "ffprobe", "-v", "error", "-select_streams", "v:0",
            "-show_entries", "stream=width,height", "-of", "csv=s=x:p=0", src,
        ],
        text=True,
    ).strip()
    w, h = out.split("x")
    return int(w), int(h)


def build_clip(src: str, src_w: int, src_h: int, out_dir: str, spec: tuple) -> None:
    name, w, h, s, e, cx, zoom, cy = spec
    ch = src_h / zoom
    cw = min(ch * w / h, src_w)
    ch = cw * h / w
    x = min(max(cx * src_w - cw / 2, 0), src_w - cw)
    y = min(max(cy * src_h - ch / 2, 0), src_h - ch)
    look = f"crop={cw:.0f}:{ch:.0f}:{x:.0f}:{y:.0f},scale={w}:{h}:flags=lanczos,fps={FPS},setsar=1,format=yuv420p"
    length = e - s
    if length <= 2 * FADE:
        graph = f"[0:v]trim={s}:{e},setpts=PTS-STARTPTS,{look}[v]"
    else:
        graph = (
            f"[0:v]trim={s + FADE}:{e},setpts=PTS-STARTPTS,{look}[body];"
            f"[0:v]trim={s}:{s + FADE},setpts=PTS-STARTPTS,{look}[head];"
            f"[body][head]xfade=transition=fade:duration={FADE}:offset={length - 2 * FADE:.3f},format=yuv420p[v]"
        )
    mp4 = os.path.join(out_dir, f"{name}.mp4")
    jpg = os.path.join(out_dir, f"{name}.jpg")
    subprocess.run(
        [
            "ffmpeg", "-v", "error", "-y", "-i", src, "-filter_complex", graph,
            "-map", "[v]", "-an", "-c:v", "libx264", "-profile:v", "main",
            "-crf", "25", "-preset", "slow", "-movflags", "+faststart", mp4,
        ],
        check=True,
    )
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-i", mp4, "-frames:v", "1", "-q:v", "4", jpg],
        check=True,
    )
    print(f"  {name}: {length - FADE:.1f}s ({os.path.getsize(mp4) // 1024} KB)")


def push_clips(out_dir: str, url: str) -> None:
    files = sorted(f for f in os.listdir(out_dir) if f.endswith((".mp4", ".jpg")))
    if not files:
        sys.exit(f"No .mp4/.jpg clips found in {out_dir} to push.")
    print(f"Pushing {len(files)} files over Wi-Fi to {url}...")
    sep = "&" if "?" in url else "?"
    ok = 0
    for idx, fname in enumerate(files, start=1):
        path = os.path.join(out_dir, fname)
        with open(path, "rb") as fh:
            data = fh.read()
        target = f"{url}{sep}file={urllib.parse.quote(fname)}"
        req = urllib.request.Request(target, data=data, method="POST")
        req.add_header("Content-Type", "application/octet-stream")
        req.add_header("Content-Length", str(len(data)))
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                if resp.status == 200:
                    ok += 1
                    print(f"  [{idx}/{len(files)}] {fname} ({len(data) // 1024} KB) ✓")
                else:
                    print(f"  [{idx}/{len(files)}] {fname} FAILED (HTTP {resp.status})")
        except Exception as exc:
            print(f"  [{idx}/{len(files)}] {fname} ERROR: {exc}")
    print(f"Uploaded {ok}/{len(files)} files! Clips are persisted on the dock across future app updates.")


def main() -> None:
    p = argparse.ArgumentParser(description="Build and optionally Wi-Fi push local video clips for Luxe.")
    p.add_argument("--model", choices=["es501", "es601", "es701"], required=True)
    p.add_argument("--input", help="Path to local MP4 source video")
    p.add_argument("--download", action="store_true", help="Download official video with yt-dlp into a temp dir")
    p.add_argument("--push", help="Upload generated clips over local Wi-Fi (URL from Settings -> Machine -> Receive over Wi-Fi)")
    p.add_argument("--push-only", action="store_true", help="Skip slicing and push existing clips in assets/clips/<model>/")
    p.add_argument("--only", nargs="*", help="Optional subset of clip names (e.g. brew_01 brew_03)")
    args = p.parse_args()

    repo_root = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
    out_dir = os.path.join(repo_root, "app", "src", "main", "assets", "clips", args.model)
    os.makedirs(out_dir, exist_ok=True)

    if args.push_only:
        if not args.push:
            p.error("--push-only requires --push <url>")
        push_clips(out_dir, args.push)
        return

    if not args.input and not args.download:
        p.error("Provide --input <video.mp4>, --download, or --push-only")
    if shutil.which("ffmpeg") is None or shutil.which("ffprobe") is None:
        sys.exit("Error: ffmpeg and ffprobe must be installed and on PATH.")

    tmp_dir = None
    src = args.input
    try:
        if args.download:
            if shutil.which("yt-dlp") is None:
                sys.exit("Error: yt-dlp must be installed to use --download.")
            tmp_dir = tempfile.mkdtemp(prefix="luxe-clips-")
            src = os.path.join(tmp_dir, f"{args.model}.mp4")
            url = OFFICIAL_URLS[args.model]
            print(f"Downloading official {args.model.upper()} guide from {url}...")
            subprocess.run(
                ["yt-dlp", "-f", "bestvideo[ext=mp4][height<=1080]/best[ext=mp4]/best", "-o", src, url],
                check=True,
            )

        src_w, src_h = probe_dimensions(src)
        only = set(args.only) if args.only else None
        specs = [c for c in MODEL_SPECS[args.model] if not only or c[0] in only]
        print(f"Building {len(specs)} clips for {args.model.upper()} into {out_dir}...")
        for spec in specs:
            build_clip(src, src_w, src_h, out_dir, spec)
        if args.push:
            push_clips(out_dir, args.push)
        else:
            print("Done! Push over Wi-Fi with --push <url> (Settings -> Machine -> Receive over Wi-Fi), or rebuild the APK.")
    finally:
        if tmp_dir:
            shutil.rmtree(tmp_dir, ignore_errors=True)


if __name__ == "__main__":
    main()
