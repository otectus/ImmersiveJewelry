#!/usr/bin/env python3
"""Exports or verifies the jeweler's body clips for playerAnimator (from art/jewelry_poses.py).

  python3 tools/generate_poses.py            # --check (default): compare exports, write nothing
  python3 tools/generate_poses.py --write    # export player_animation/<clip>.json

Writes:
  assets/immersive_jewelry/player_animation/<clip>.json
"""
import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / 'art'))
import jewelry_poses  # noqa: E402

ASSETS = ROOT / 'src/main/resources/assets/immersive_jewelry'


def dump(data):
    return (json.dumps(data, indent=2, ensure_ascii=False) + '\n').encode('utf-8')


def outputs():
    return {
        f'player_animation/{name}.json': dump(clip)
        for name, clip in jewelry_poses.all_clips().items()
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--write', action='store_true')
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    files = outputs()
    stale = []
    for relative, data in sorted(files.items()):
        path = ASSETS / relative
        if args.write:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
            continue
        if not path.exists():
            stale.append(relative + ' (missing)')
        elif path.read_bytes() != data:
            stale.append(relative)
    folder = ASSETS / 'player_animation'
    if folder.exists():
        for path in sorted(folder.glob('*.json')):
            relative = f'player_animation/{path.name}'
            if relative not in files:
                if args.write:
                    path.unlink()
                else:
                    stale.append(relative + ' (not generated)')
    if args.write:
        print(f'wrote {len(files)} pose files')
        return 0
    if stale:
        print('stale pose files (run tools/generate_poses.py --write):')
        for s in stale:
            print('  ' + s)
        return 1
    print(f'pose files up to date ({len(files)})')
    return 0


if __name__ == '__main__':
    sys.exit(main())
