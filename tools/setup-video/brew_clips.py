"""Cut the brew guide's step clips from the same Ninja "Getting started" video as clips.py.

    git show origin/video-source:media/source/DIwZvdYx9jo.mp4 > /tmp/src.mp4
    python3 tools/setup-video/brew_clips.py /tmp/src.mp4

One clip per brew step (BrewScreen order). Landscape 5:4 (the step card's video area is about that
shape; ClipView centre-crops to whatever box it gets), looping with the same dissolve as clips.py.
Output: res/raw/brew_NN.mp4 and drawable-nodpi/brew_poster_NN.jpg (first frame, shown dimmed while
the clip waits).
"""
import os, subprocess, sys

W, H = 600, 480
FADE = 0.5
FPS = 24
# step, start s, end s, crop centre x (0..1 of 1920), zoom (1 = full height), crop centre y
CLIPS = [
    ("basket", 143.0, 151.0, .50, 1.0, .5),   # basket into the portafilter, funnel, into the grinding cradle
    ("grind",  153.5, 160.5, .42, 1.0, .5),   # side dial: CURRENT 14 -> 13 next to RECOMMENDED
    ("tamp",   180.0, 188.0, .50, 1.0, .5),   # tamper pressed until it meets the funnel
    ("lock",   199.0, 204.0, .50, 1.0, .5),   # portafilter into the group head, to the lock
    ("select", 212.0, 217.0, .50, 1.0, .5),   # centre dial, display on "espresso"
    ("pour",   218.0, 222.0, .50, 1.0, .5),   # the shot pouring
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
        out = os.path.join(raw, f"brew_{i:02d}.mp4")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", src, "-filter_complex", graph, "-map", "[v]", "-an",
                        "-c:v", "libx264", "-profile:v", "main", "-crf", "25", "-preset", "slow",
                        "-movflags", "+faststart", out], check=True)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", out, "-frames:v", "1", "-q:v", "4",
                        os.path.join(nodpi, f"brew_poster_{i:02d}.jpg")], check=True)
        print(f"{name}: {out}: {L - FADE:.1f} s, {os.path.getsize(out) // 1024} KB")

if __name__ == "__main__":
    main(sys.argv[1])
