#!/usr/bin/env python3
"""Replay the accelerometer pump detector (audio/VibrationDetector.kt) on recorded .motion.csv files.

    python3 tools/dock/vibe_edges.py tools/dock/audio            # every recording with a .motion.csv
    python3 tools/dock/vibe_edges.py tools/dock/audio/shot_123   # one recording

Prints the edges it finds next to the mic detector's pump_on/pump_off and the owner's taps, with the
difference in seconds, so its thresholds can be tuned before it drives the timer. Same maths as the
Kotlin class: spread (std dev) of the magnitude within each 100 ms frame in dB(milli-g), floor = quieter
tenth of the last 10 s while off, 3 frames over/under floor + RISE_DB to switch.
Pass --rise 12 to try another threshold. Needs only the standard library.
"""
import csv
import json
import math
import sys
from pathlib import Path

G = 9.80665
HOP = 0.1
FRAMES = 3
FLOOR_FRAMES = 100
MIN_FLOOR_FRAMES = 10


def detect(rows, rise):
    """rows: (t_s, x, y, z) accelerometer readings in time order. Returns [(on, t_s)]."""
    edges = []
    start = None
    s1 = s2 = 0.0
    count = 0
    history, floor, on, streak = [], float("nan"), False, 0
    for t, x, y, z in rows:
        m = math.sqrt(x * x + y * y + z * z) - G
        if start is None:
            start = t
        if t - start >= HOP:
            if count >= 2:
                mean = s1 / count
                sd = math.sqrt(max(s2 / count - mean * mean, 0.0))
                db = 20 * math.log10(sd / G * 1000 + 1e-3)
                if not on:
                    history.append(db)
                    if len(history) > FLOOR_FRAMES:
                        history.pop(0)
                    floor = sorted(history)[len(history) // 10]
                loud = len(history) >= MIN_FLOOR_FRAMES and db > floor + rise
                streak = streak + 1 if loud != on else 0
                if streak >= FRAMES:
                    on, streak = loud, 0
                    edges.append((on, t - FRAMES * HOP))
            start, s1, s2, count = t, 0.0, 0.0, 0
        s1 += m
        s2 += m * m
        count += 1
    return edges


def load(base):
    rows = []
    with open(str(base) + ".motion.csv", newline="") as f:
        r = csv.reader(f)
        next(r, None)
        for row in r:
            if len(row) == 5 and row[1] == "a":
                rows.append((float(row[0]), float(row[2]), float(row[3]), float(row[4])))
    meta = Path(str(base) + ".json")
    marks = json.loads(meta.read_text()).get("marks", []) if meta.exists() else []
    return rows, marks


def report(base, rise):
    rows, marks = load(base)
    edges = detect(rows, rise)
    print(f"\n{base.name}  ({len(rows)} accel readings)")
    mic = [(m["what"].endswith("_on"), m["s"]) for m in marks if m["what"] in ("pump_on", "pump_off")]
    for m in marks:
        if m["what"] in ("start", "stop", "drip", "next", "beep", "grind_on", "grind_off"):
            print(f"  tap/ear  {m['what']:<9} {m['s']:7.2f}")
    for on, t in edges:
        same = [s for o, s in mic if o == on]
        near = min(same, key=lambda s: abs(s - t)) if same else None
        diff = f"  vs mic {near:7.2f} ({t - near:+.2f} s)" if near is not None and abs(t - near) < 3 else "  (no mic edge within 3 s)"
        print(f"  vibe     {'on ' if on else 'off'}       {t:7.2f}{diff}")
    for on, s in mic:
        if not any(o == on and abs(t - s) < 3 for o, t in edges):
            print(f"  MISSED   mic {'on ' if on else 'off'}    {s:7.2f}")
    if not edges and not mic:
        print("  nothing felt, nothing heard")


def bases(arg):
    p = Path(arg)
    if p.is_dir():
        return sorted(Path(str(c)[: -len(".motion.csv")]) for c in p.rglob("*.motion.csv"))
    name = str(p)
    for suf in (".motion.csv", ".motion.png", ".wav", ".json"):
        if name.endswith(suf):
            name = name[: -len(suf)]
    return [Path(name)]


if __name__ == "__main__":
    args = sys.argv[1:]
    rise = 15.0
    if "--rise" in args:
        i = args.index("--rise")
        rise = float(args[i + 1])
        del args[i : i + 2]
    if not args:
        sys.exit(__doc__)
    for b in bases(args[0]):
        report(b, rise)
