# The scale's guide clips

Four 3.2 s loops (600×600, 20 fps, no audio) that show what to put on the scale: `empty` portafilter, `full` portafilter, `cup`, `pour`.
Everything in them is modelled in `scene.py`, so they are ours to commit (unlike Ninja's footage).

    python3 -m venv /tmp/bl && /tmp/bl/bin/pip install bpy
    SAMPLES=32 PYTHON=/tmp/bl/bin/python ./render.sh /tmp/frames   # about 40 min on 4 cores; needs ffmpeg

Output: `app/src/main/assets/clips/shared/scale_*.{mp4,jpg}`.
