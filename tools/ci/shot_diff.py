#!/usr/bin/env python3
"""Compare two folders of screen renders (app/build/shots) and write the ones that changed.

    shot_diff.py BASE_DIR HEAD_DIR OUT_DIR URL_PREFIX

For each PNG in HEAD_DIR: "new" when BASE_DIR has none, "changed" when more than MIN_SHARE of its
pixels differ by more than TOLERANCE on any channel (small anti-aliasing noise is ignored). Writes
OUT_DIR/<name>.jpg (before | after side by side, or the new screen alone), OUT_DIR/summary.json and
OUT_DIR/comment.md (images linked under URL_PREFIX). Screens that disappeared are listed by name.
Used by .github/workflows/ui-shots.yml.
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

TOLERANCE = 24
MIN_SHARE = 0.0005
SHOW = 30
HALF = 0.5


def changed_share(a: Image.Image, b: Image.Image) -> float:
    if a.size != b.size:
        return 1.0
    diff = ImageChops.difference(a.convert("RGB"), b.convert("RGB")).convert("L")
    over = diff.point(lambda v: 255 if v > TOLERANCE else 0)
    hist = over.histogram()
    return hist[255] / (a.size[0] * a.size[1])


def scaled(img: Image.Image) -> Image.Image:
    return img.convert("RGB").resize((int(img.width * HALF), int(img.height * HALF)), Image.LANCZOS)


def side_by_side(before: Image.Image, after: Image.Image) -> Image.Image:
    a, b = scaled(before), scaled(after)
    gap = 12
    out = Image.new("RGB", (a.width + gap + b.width, max(a.height, b.height) + 28), (24, 24, 26))
    out.paste(a, (0, 28))
    out.paste(b, (a.width + gap, 28))
    d = ImageDraw.Draw(out)
    d.text((6, 8), "before (base)", fill=(170, 170, 170))
    d.text((a.width + gap + 6, 8), "after (this PR)", fill=(230, 180, 110))
    return out


def main() -> None:
    base, head, out, prefix = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4].rstrip("/")
    out.mkdir(parents=True, exist_ok=True)
    new, changed, gone = [], [], []
    for h in sorted(head.glob("*.png")):
        b = base / h.name
        after = Image.open(h)
        if not b.exists():
            scaled(after).save(out / f"{h.stem}.jpg", quality=85)
            new.append(h.stem)
            continue
        share = changed_share(Image.open(b), after)
        if share > MIN_SHARE:
            side_by_side(Image.open(b), after).save(out / f"{h.stem}.jpg", quality=85)
            changed.append((h.stem, share))
    heads = {p.name for p in head.glob("*.png")}
    gone = sorted(p.stem for p in base.glob("*.png") if p.name not in heads)
    changed.sort(key=lambda c: -c[1])

    total = len(heads)
    lines = ["<!-- luxe-shots -->", "### Screens"]
    if not new and not changed and not gone:
        lines.append(f"All {total} rendered screens look the same as on the base branch.")
    else:
        lines.append(f"{len(changed)} changed, {len(new)} new, {len(gone)} gone, out of {total} rendered screens.")
        shown = 0
        for name, share in changed:
            if shown >= SHOW:
                break
            lines += ["", f"**{name}** · {share * 100:.1f}% of pixels", f'<img src="{prefix}/{name}.jpg" width="100%">']
            shown += 1
        for name in new:
            if shown >= SHOW:
                break
            lines += ["", f"**{name}** · new", f'<img src="{prefix}/{name}.jpg" width="50%">']
            shown += 1
        rest = [n for n, _ in changed][SHOW:] + new[max(0, SHOW - len(changed)):]
        if rest:
            lines += ["", "Not shown (see the run's `screens` artifact): " + ", ".join(rest)]
        if gone:
            lines += ["", "Gone: " + ", ".join(gone)]
    (out / "comment.md").write_text("\n".join(lines) + "\n")
    (out / "summary.json").write_text(json.dumps({"total": total, "changed": changed, "new": new, "gone": gone}, indent=1))
    print(f"{total} screens: {len(changed)} changed, {len(new)} new, {len(gone)} gone")


if __name__ == "__main__":
    main()
