# The scale's guide clips

Six 3.2 s loops (600×600, 20 fps, no audio) that show what to put on the scale: `empty` portafilter, `full` portafilter, the empty `cup`, the cup after the shot (`yield`), milk into the jug (`pour`) and into a `glass`.
The portafilter (basket and funnel fitted) and the milk jug follow Ninja's photos of the ES601, without its wordmark. Everything is modelled in `scene.py`, so they are ours to commit (unlike Ninja's footage).

    python3 -m venv /tmp/bl && /tmp/bl/bin/pip install bpy
    SAMPLES=24 PYTHON=/tmp/bl/bin/python ./render.sh /tmp/frames   # about 30 min on 4 cores; needs ffmpeg

Output: `app/src/main/assets/clips/shared/scale_*.{mp4,jpg}`.
