"""Cut the setup guide's looping clips from Ninja's "Getting started" video.

Source: Ninja's official Luxe Café Premier "Getting started" video (YouTube DIwZvdYx9jo, the edit
without the on-screen disclaimer), kept on the `video-source` branch:
    git show origin/video-source:media/source/DIwZvdYx9jo.mp4 > /tmp/src.mp4
    python3 tools/setup-video/clips.py /tmp/src.mp4

Each step: a time range, the crop's horizontal centre (0..1 of the 1920 px frame) and an optional
zoom. The clip is cropped to the stage's portrait shape, scaled to 660x792 and made to loop by
dissolving its last FADE seconds into its first frames. Output: res/raw/setup_NN.mp4 (H.264, no
audio) and drawable-nodpi/setup_poster_NN.jpg (the clip's first frame, shown until it plays).
"""
import os, subprocess, sys

W, H = 660, 792
FADE = 0.5
FPS = 24
# step (Art order), start s, end s, crop centre x, zoom (1 = full height), crop centre y
CLIPS = [
    ("machine", 98.3, 101.3, .40, 1.0, .5),
    ("level",   212.9, 217.6, .50, 1.0, .5),
    ("tape",    19.0, 24.8, .55, 1.0, .5),
    ("wash",    96.1, 98.0, .40, 1.0, .5),
    ("strip",   35.0, 44.5, .50, 1.0, .5),
    ("hd",      48.6, 59.2, .45, 1.0, .5),
    ("filter",  69.9, 72.9, .68, 1.0, .5),
    ("date",    69.9, 72.9, .68, 1.0, .5),
    ("tank",    69.9, 72.9, .68, 1.0, .5),
    ("beans",   123.5, 132.3, .45, 1.0, .5),
    ("lock",    80.0, 86.3, .45, 1.0, .5),
    ("flush",   91.6, 94.8, .55, 1.0, .5),
    ("ready",   217.8, 222.0, .50, 1.0, .5),
]

def main(src, only=None):
    root = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "res")
    raw, nodpi = os.path.join(root, "raw"), os.path.join(root, "drawable-nodpi")
    os.makedirs(raw, exist_ok=True); os.makedirs(nodpi, exist_ok=True)
    for i, (name, s, e, cx, zoom, cy) in enumerate(CLIPS):
        if only and name not in only: continue
        ch = 1080 / zoom; cw = ch * W / H
        x = min(max(cx * 1920 - cw / 2, 0), 1920 - cw); y = min(max(cy * 1080 - ch / 2, 0), 1080 - ch)
        look = f"crop={cw:.0f}:{ch:.0f}:{x:.0f}:{y:.0f},scale={W}:{H}:flags=lanczos,fps={FPS},setsar=1,format=yuv420p"
        L = e - s
        # body = [s+F, e]; its last F seconds dissolve into head = [s, s+F], which ends where body starts.
        graph = (f"[0:v]trim={s + FADE}:{e},setpts=PTS-STARTPTS,{look}[body];"
                 f"[0:v]trim={s}:{s + FADE},setpts=PTS-STARTPTS,{look}[head];"
                 f"[body][head]xfade=transition=fade:duration={FADE}:offset={L - 2 * FADE:.3f},format=yuv420p[v]")
        out = os.path.join(raw, f"setup_{i:02d}.mp4")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-filter_complex", graph, "-map", "[v]", "-an",
                        "-c:v", "libx264", "-profile:v", "main", "-crf", "25", "-preset", "slow",
                        "-movflags", "+faststart", out], check=True)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", out, "-frames:v", "1", "-q:v", "4",
                        os.path.join(nodpi, f"setup_poster_{i:02d}.jpg")], check=True)
        print(f"{out}: {L - FADE:.1f} s, {os.path.getsize(out) // 1024} KB")

if __name__ == "__main__":
    main(sys.argv[1], set(sys.argv[2:]) or None)
