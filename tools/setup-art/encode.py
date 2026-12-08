#!/usr/bin/env python3
"""Turn rendered frames into looping WebP clips for the app.

out/<theme>/<scene>/NNN.png  →  app/src/main/res/raw/setup_<theme>_<NN>.webp

Scenes that do not return to their first frame on their own declare `fade: K` in scenes.js:
their last K frames are dissolved into the first K, so the loop has no jump.
"""
import os, re, subprocess, sys, tempfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(HERE, '..', '..', 'app', 'src', 'main', 'res', 'raw')
OUT_W, OUT_H, FPS = 660, 792, 18

order = re.findall(r"'(\w+)'", open(os.path.join(HERE, 'order.mjs')).read().split('[', 1)[1])
src = open(os.path.join(HERE, 'scenes.js')).read()
fades = {m.group(1): int(m.group(2)) for m in re.finditer(r"\n  (\w+): \{\n    fade: (\d+),", src)}


def encode(theme, idx, scene, quality):
    d = os.path.join(HERE, 'out', theme, scene)
    files = sorted(f for f in os.listdir(d) if f.endswith('.png'))
    frames = [Image.open(os.path.join(d, f)).convert('RGB').resize((OUT_W, OUT_H), Image.LANCZOS) for f in files]
    k = fades.get(scene, 0)
    if k:
        n = len(frames)
        frames = [Image.blend(frames[n - k + i], frames[i], (i + 1) / (k + 1)) if i < k else frames[i] for i in range(n - k)]
    with tempfile.TemporaryDirectory() as tmp:
        for i, im in enumerate(frames):
            im.save(os.path.join(tmp, f'{i:03d}.png'))
        dst = os.path.join(RAW, f'setup_{theme}_{idx:02d}.webp')
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-framerate', str(FPS), '-i', os.path.join(tmp, '%03d.png'),
                        '-c:v', 'libwebp_anim', '-loop', '0', '-quality', str(quality), '-compression_level', '6',
                        '-preset', 'picture', dst], check=True)
    print(f'{dst}: {len(frames)} frames, {os.path.getsize(dst) // 1024} KB')


if __name__ == '__main__':
    themes = sys.argv[1:2] or ['dark', 'light']
    if themes == ['both']:
        themes = ['dark', 'light']
    q = int(os.environ.get('QUALITY', '72'))
    os.makedirs(RAW, exist_ok=True)
    for theme in themes:
        for i, scene in enumerate(order):
            if os.path.isdir(os.path.join(HERE, 'out', theme, scene)):
                encode(theme, i, scene, q)
