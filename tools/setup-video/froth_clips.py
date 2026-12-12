"""Cut the froth clips (froth guides and the froth step of recipes) from the Ninja "Getting started" video.

    git show origin/video-source:media/source/DIwZvdYx9jo.mp4 > /tmp/src.mp4
    python3 tools/setup-video/froth_clips.py /tmp/src.mp4

Square: they fill the recipe screen's left panel (372 x 361 dp), cropped at the centre by Clip.
Output: res/raw/froth_NN.mp4 and drawable-nodpi/froth_poster_NN.jpg.
"""
import os, subprocess, sys

W, H = 520, 520
FADE = 0.5
FPS = 24
# step, start s, end s, crop centre x (0..1 of 1920), zoom (1 = full height), crop centre y
CLIPS = [
    ("type",  280.0, 282.6, .66, 1.0, .5),   # finger on MILK TYPE, under the display
    ("froth", 291.0, 295.3, .42, 1.0, .5),   # the whisk spinning in the jug
]

def main(src):
    root = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "res")
    raw, nodpi = os.path.join(root, "raw"), os.path.join(root, "drawable-nodpi")
    for i, (name, s, e, cx, zoom, cy) in enumerate(CLIPS, start=1):
        ch = 1080 / zoom; cw = ch * W / H
        x = min(max(cx * 1920 - cw / 2, 0), 1920 - cw); y = min(max(cy * 1080 - ch / 2, 0), 1080 - ch)
        look = f"crop={cw:.0f}:{ch:.0f}:{x:.0f}:{y:.0f},scale={W}:{H}:flags=lanczos,fps={FPS},setsar=1,format=yuv420p"
        L = e - s
        graph = (f"[0:v]trim={s + FADE}:{e},setpts=PTS-STARTPTS,{look}[body];"
                 f"[0:v]trim={s}:{s + FADE},setpts=PTS-STARTPTS,{look}[head];"
                 f"[body][head]xfade=transition=fade:duration={FADE}:offset={L - 2 * FADE:.3f},format=yuv420p[v]")
        out = os.path.join(raw, f"froth_{i:02d}.mp4")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-filter_complex", graph, "-map", "[v]", "-an",
                        "-c:v", "libx264", "-profile:v", "main", "-crf", "25", "-preset", "slow",
                        "-movflags", "+faststart", out], check=True)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", out, "-frames:v", "1", "-q:v", "4",
                        os.path.join(nodpi, f"froth_poster_{i:02d}.jpg")], check=True)
        print(f"{name}: {out}: {L - FADE:.1f} s, {os.path.getsize(out) // 1024} KB")

if __name__ == "__main__":
    main(sys.argv[1])
