#!/usr/bin/env python3
"""Replay the grinder ear (audio/GrindDetector.kt) on recorded WAVs and describe what set it off.

    python3 tools/dock/grind_replay.py tools/dock/audio            # every .wav (grind_*, shot_*, froth_*)
    python3 tools/dock/grind_replay.py tools/dock/audio/grind_123  # one recording

Shot and froth recordings count as negatives: the grinder never runs there, so any grind_on is a phantom.
For each recording it prints the detector's on/off (same maths as the Kotlin class), the owner's taps,
and for each "on" the sound around it as numbers only (no audio leaves the machine): per 100 ms frame the
treble level over the floor (what the detector uses), the overall level, and the share of energy in
four bands (<300 Hz, 300-1.5k, 1.5-5k, >5k Hz) plus spectral flatness (1 = hiss, 0 = a tone).
Ends with the medians of those numbers while grinding vs idle, per recording, to compare a real
grind with whatever faked one. Needs numpy.
"""
import json
import sys
import wave
from pathlib import Path

import numpy as np

HOP = 1600  # 100 ms at 16 kHz
FLOOR_FRAMES, RISE_DB, FALL_DB, STEADY_DB, ON_FRAMES, OFF_FRAMES = 100, 15.0, 7.0, 6.0, 6, 5
MIN_TREBLE_HZ, LONG_FRAMES, LONG_TRIM, LONG_TREBLE_HZ, RATE = 2000.0, 20, 3, 1400.0, 16000
OPEN_WAIT_FRAMES, OPEN_MAX_FRAMES = 40, 300
BANDS = [(0, 300), (300, 1500), (1500, 5000), (5000, 8000)]


def load(path):
    with wave.open(str(path)) as w:
        rate = w.getframerate()
        a = np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64)
    return a, rate


def frames(a, rate):
    n = len(a) // HOP
    x = a[: n * HOP].reshape(n, HOP)
    d = np.diff(np.concatenate([[0.0], a[: n * HOP]])).reshape(n, HOP)
    treble = 10 * np.log10((d ** 2).mean(axis=1) + 1)  # same as the Kotlin: mean square of the difference
    level = 10 * np.log10((x ** 2).mean(axis=1) + 1)
    spec = np.abs(np.fft.rfft(x * np.hanning(HOP), axis=1)) ** 2 + 1e-9
    f = np.fft.rfftfreq(HOP, 1 / rate)
    tot = spec.sum(axis=1)
    shares = np.stack([spec[:, (f >= lo) & (f < hi)].sum(axis=1) / tot for lo, hi in BANDS], axis=1)
    sel = (f >= 300) & (f <= 7000)
    flat = np.exp(np.log(spec[:, sel]).mean(axis=1)) / spec[:, sel].mean(axis=1)
    return treble, level, shares, flat


def rms_hz(a):
    """GrindDetector.rmsHz() per frame: the tone the two gates look at."""
    n = len(a) // HOP
    x = a[: n * HOP].reshape(n, HOP)
    d = np.diff(np.concatenate([[0.0], a[: n * HOP]])).reshape(n, HOP)
    e = np.maximum((x ** 2).sum(axis=1), 1e-9)
    return np.arccos(np.clip(1 - (d ** 2).sum(axis=1) / e / 2, -1, 1)) * RATE / (2 * np.pi)


def detect(treble, hz):
    """Mirror of GrindDetector.frame(): returns [(on, frame_index, how)] and over-floor per frame."""
    events, history, floor, on, streak = [], [], float("nan"), False, 0
    over = np.zeros(len(treble))
    opening, open_start, open_level, gone = True, 0, float("nan"), 0

    def level_run(i):
        if i + 1 < LONG_FRAMES or hz[i + 1 - LONG_FRAMES: i + 1].mean() < LONG_TREBLE_HZ:
            return None
        s = np.sort(treble[i + 1 - LONG_FRAMES: i + 1])
        return s[LONG_TRIM] if s[LONG_FRAMES - 1 - LONG_TRIM] - s[LONG_TRIM] < STEADY_DB else None

    for i, lv in enumerate(treble):
        if not on:
            history.append(lv)
            if len(history) > FLOOR_FRAMES:
                history.pop(0)
            floor = sorted(history)[len(history) // 5]
        over[i] = lv - floor
        if len(history) < 10:
            continue
        how = ""
        if not on:
            r = treble[max(0, i + 1 - ON_FRAMES): i + 1]
            if len(r) == ON_FRAMES and np.ptp(r) < STEADY_DB and r.min() - floor > RISE_DB and hz[i + 1 - ON_FRAMES: i + 1].mean() >= MIN_TREBLE_HZ:
                how = "sudden"
            elif over[i] > RISE_DB:
                low = level_run(i)
                if low is not None and low - floor > RISE_DB:
                    how = "long"
        want = over[i] > FALL_DB if on else bool(how)
        streak = streak + 1 if want != on else 0
        if streak >= (OFF_FRAMES if on else 1):
            on, streak = want, 0
            events.append((on, i + 1 - (OFF_FRAMES if not on else ON_FRAMES if how == "sudden" else LONG_FRAMES), how))
            opening = opening and not on
        if opening:  # GrindDetector.followOpening(): a grinder already running when the step opened
            low = level_run(i)
            if low is not None:
                open_start = i + 1 - LONG_FRAMES if np.isnan(open_level) else open_start
                open_level = low
            if i - 8 > OPEN_MAX_FRAMES or (np.isnan(open_level) and i - 8 >= OPEN_WAIT_FRAMES):
                opening = False
            gone = gone + 1 if open_level - lv > RISE_DB else 0
            if gone >= OFF_FRAMES:
                opening = False
                events += [(True, open_start, "open"), (False, i + 1 - OFF_FRAMES, "")]
    return events, over


def report(wav):
    base = Path(str(wav)[:-4])
    a, rate = load(wav)
    meta = Path(str(base) + ".json")
    marks = json.loads(meta.read_text()).get("marks", []) if meta.exists() else []
    treble, level, shares, flat = frames(a, rate)
    hz = rms_hz(a)
    events, over = detect(treble, hz)
    kind = base.name.split("_")[0]
    print(f"\n== {base.name}  ({len(a) / rate:.1f} s, {kind}{'' if kind == 'grind' else ': any grind_on here is a phantom'})")
    for m in marks:
        print(f"  mark {m['what']:<10} {m['s']:7.2f}")
    if not events:
        print("  detector: nothing")
    runs = []
    for on, i, how in events:
        print(f"  detector {'ON ' if on else 'off'} {i * HOP / rate:7.2f} {how}")
        if on:
            runs.append([i, len(treble)])
        elif runs:
            runs[-1][1] = i
    for s, e in runs:
        print(f"  around ON at {s * HOP / rate:.2f} s (run {(e - s) * HOP / rate:.1f} s):")
        print("     t     over  level  <300  .3-1.5k 1.5-5k  >5k  flat")
        for i in range(max(0, s - 10), min(len(treble), s + 15)):
            b = shares[i]
            print(f"  {i * HOP / rate:6.1f} {over[i]:6.1f} {level[i]:6.1f}  {b[0]:.2f}  {b[1]:.2f}    {b[2]:.2f}  {b[3]:.2f}  {flat[i]:.2f}"
                  + ("  <" if i == s else ""))
    inside = np.zeros(len(treble), bool)
    for s, e in runs:
        inside[s:e] = True
    for name, m in (("during ON", inside), ("idle", ~inside)):
        if m.sum() >= 3:
            b = np.median(shares[m], axis=0)
            print(f"  median {name:<9}: over {np.median(over[m]):5.1f}  level {np.median(level[m]):5.1f}  bands "
                  + " ".join(f"{v:.2f}" for v in b) + f"  flat {np.median(flat[m]):.2f}  tone {np.median(hz[m]):.0f} Hz  ({m.sum()} frames)")


def wavs(arg):
    p = Path(arg)
    if p.is_dir():
        return sorted(p.rglob("*.wav"))
    name = str(p)
    for suf in (".motion.csv", ".motion.png", ".wav", ".json"):
        if name.endswith(suf):
            name = name[: -len(suf)]
    return [Path(name + ".wav")]


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    for w in wavs(sys.argv[1]):
        report(w)
