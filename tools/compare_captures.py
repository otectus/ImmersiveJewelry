#!/usr/bin/env python3
"""Pair equivalent smoke frames and report differences inside the central workstation area."""
import argparse
import json
from pathlib import Path
from PIL import Image, ImageChops, ImageStat


def matrix(folder):
    files = sorted(folder.glob('*station_matrix_*.png'))
    result = {f.name.split('station_matrix_')[-1]: f for f in files}
    if len(result) != 192 or len(result) != len(files):
        raise ValueError(f'Expected 12 scenes × 16 unique frames in {folder}')
    return result


def main():
    options = argparse.ArgumentParser()
    options.add_argument('before',type=Path)
    options.add_argument('after',type=Path)
    options.add_argument('output',type=Path)
    args = options.parse_args()
    before,after = matrix(args.before),matrix(args.after)
    assert before.keys() == after.keys()
    args.output.mkdir(exist_ok=True,parents=True)
    summary = {}
    for name in sorted(before):
        with Image.open(before[name]) as first, Image.open(after[name]) as second:
            assert first.size == second.size
            w,h = first.size
            box = (w//4,h//4,3*w//4,3*h//4)
            left,right = [im.crop(box).convert('RGB') for im in (first,second)]
            delta = ImageChops.difference(left,right)
            summary[name] = {'rms_rgb': ImageStat.Stat(delta).rms, 'changed_bounds': delta.getbbox()}
            if name.endswith('_55.png'):
                sheet=Image.new('RGB',(left.width*2,left.height))
                sheet.paste(left)
                sheet.paste(right,(left.width,0))
                sheet.save(args.output/('pair_'+name))
    (args.output/'delta.json').write_text(json.dumps(summary,indent=2)+'\n')
    print(len(summary),'pairs reviewed numerically. Left and right crops follow input order.')


if __name__ == '__main__':
    main()
