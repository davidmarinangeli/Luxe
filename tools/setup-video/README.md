# Setup guide clips

The first-time setup guide (`SetupScreen.kt`) plays one short looping clip per step, cut from Ninja's
official "Getting started with your Ninja Luxe Café Premier" video (YouTube `DIwZvdYx9jo`, the edit without
the on-screen disclaimer and logo). The owner downloaded the sources; they live on the `video-source`
branch (`media/source/`), not on the app's branches.

```sh
git fetch origin video-source
git show origin/video-source:media/source/DIwZvdYx9jo.mp4 > /tmp/src.mp4
python3 tools/setup-video/clips.py /tmp/src.mp4            # all steps
python3 tools/setup-video/clips.py /tmp/src.mp4 lock flush # only some
```

`CLIPS` in `clips.py` holds, per step in the app's order, the source time range and where to crop. Each
clip is cropped to the stage's portrait shape, scaled to 660×792, and its last 0.5 s dissolve into its
first frames so it loops without a jump. Output: `app/src/main/res/raw/setup_NN.mp4` (H.264, no audio)
and `app/src/main/res/drawable-nodpi/setup_poster_NN.jpg` (first frame, shown until the clip plays).

Not in Ninja's video: placing the machine (step 2 uses a front close-up), soaking the water filter and
setting its date dial (steps 7 and 8 reuse the reservoir shot). Own clips can replace them: any phone
video works, put its time range in the table (or add a source path per clip).
