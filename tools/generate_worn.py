#!/usr/bin/env python3
"""Generate the authored-size material mask used by the worn-jewelry mesh."""
from __future__ import annotations

import argparse
import hashlib
import os
from pathlib import Path

from PIL import Image

ROOT = Path(os.environ.get("IJ_WORN_ROOT", Path(__file__).resolve().parents[1])).resolve()
OUT = ROOT / "src/main/resources/assets/immersive_jewelry/textures/entity/jewelry/worn.png"

def image() -> Image.Image:
    # White is intentional: Java supplies the material/gem colour per face.
    return Image.new("RGBA", (32, 32), (255, 255, 255, 255))

def main() -> int:
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--write", action="store_true")
    args = parser.parse_args()
    expected = image()
    if args.write:
        OUT.parent.mkdir(parents=True, exist_ok=True)
        expected.save(OUT)
        print(f"wrote {OUT.relative_to(ROOT)}")
        return 0
    if not OUT.exists():
        print(f"missing {OUT.relative_to(ROOT)}")
        return 1
    actual = Image.open(OUT).convert("RGBA")
    if actual.size != expected.size or actual.tobytes() != expected.tobytes():
        print(f"stale {OUT.relative_to(ROOT)}")
        return 1
    print(f"ok {OUT.relative_to(ROOT)} {hashlib.sha256(expected.tobytes()).hexdigest()[:12]}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
