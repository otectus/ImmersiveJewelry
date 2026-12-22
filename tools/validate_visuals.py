#!/usr/bin/env python3
"""Read-only visual contract for one loader. Run in the loader project directory."""
import argparse
import json
import math
import subprocess
import sys
from itertools import combinations
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = Path('src/main/resources/assets/immersive_jewelry')
A = ROOT / ASSETS
NS = 'immersive_jewelry:'
SIDES = 'north south west east up down'.split()


def read(path):
    return json.loads((A / path).read_text())


def texture(name):
    assert name.startswith(NS), name
    path = A / 'textures' / (name.removeprefix(NS) + '.png')
    with Image.open(path) as im:
        return im.convert('RGBA')


def model(name):
    data = read(f'models/{name}.json')
    boxes = data['elements']
    materials = data['textures']
    assert texture(materials['particle']).getchannel('A').getextrema() == (255,255)
    for a, b in combinations(boxes, 2):
        overlap = [min(a['to'][i],b['to'][i]) - max(a['from'][i],b['from'][i]) for i in range(3)]
        # A zero extent permits only opposing internal faces. Equal-facing coplanar
        # patches would also intersect on the third axis for positive-volume boxes.
        assert min(overlap) <= 0, (name, a['name'], b['name'], overlap)
    for box in boxes:
        x,y,z = box['from']
        X,Y,Z = box['to']
        assert all(0 <= v <= 16 and v*4 == int(v*4) for v in box['from']+box['to'])
        assert x<X and y<Y and z<Z and 'rotation' not in box
        projected = [[16-X,16-Y,16-x,16-y],[x,16-Y,X,16-y],[z,16-Y,Z,16-y],
                     [16-Z,16-Y,16-z,16-y],[x,z,X,Z],[x,16-Z,X,16-z]]
        assert set(box['faces']) == set(SIDES)
        for side, expected in zip(SIDES, projected):
            face = box['faces'][side]
            key = face['texture'].removeprefix('#')
            if key == 'wheel_lap':
                expected = [v-4 for v in expected]
            assert all(0 <= v <= 16 for v in expected)
            assert face['uv'] == expected and not face.get('rotation'), (name, box['name'], side)
            assert texture(materials[key]).size == (64,64)
    return boxes


def inspection_frame(camera, name):
    """Keep the work, including the top of the setting, inside the inspection shot."""
    glance, = (g for g in camera['glances'] if g['id'] == 'loupe')
    eye = glance['position']
    def relative(point):
        return [a-b for a,b in zip(point,eye)]
    def unit(v):
        return [value/math.hypot(*v) for value in v]
    forward = unit(relative(glance['target']))
    right = unit([-forward[2],0,forward[0]])
    up = [right[1]*forward[2]-right[2]*forward[1],
          right[2]*forward[0]-right[0]*forward[2],
          right[0]*forward[1]-right[1]*forward[0]]
    points = ([(8.5,16,7.5),(8.5,19.25,7.5),(6.5,17.5,7.5),(10.5,17.5,7.5)]
              if name=='lapidary_wheel' else
              [(8,14.8,7.6),(8,20.5,6.6),(5.5,17,7.6),(10.5,17,7.6)])
    for point in points:
        delta = relative(point)
        def dot(axis):
            return sum(x*y for x,y in zip(axis,delta))
        half = dot(forward)*math.tan(math.radians(glance['fov']/2))
        assert abs(dot(up)) < .93*half, (name, 'loupe vertical crop', point)
        assert abs(dot(right)) < .93*half*camera['keep_width'], (name, 'loupe horizontal crop', point)


def station(name):
    base = model('block/'+name)
    moving = model('block/'+name+'_parts')
    assert model('block/'+name+'_full') == base + moving
    assert read(f'models/item/{name}.json')['parent'] == NS+'block/'+name+'_full'
    states = read(f'blockstates/{name}.json')['variants']
    for i, side in enumerate(['north','east','south','west']):
        v = states['facing='+side]
        assert v['model'] == NS+'block/'+name and v.get('y',0) == i*90
    scene = read(f'workstations/{name}.json')
    inspection_frame(scene['camera'], name)
    nodes = {n['id']: n for n in scene['nodes']}
    assert len(nodes) == len(scene['nodes'])
    lens = [b for b in moving if b['name'] == 'Loupe']
    rim = [b for b in moving if b['name'] == 'Loupe rim']
    assert len(rim) == 20 and len(lens) == 4
    assert all(b['to'][0] - b['from'][0] == .25 for b in lens)
    assert [int((right['from'][0]-left['to'][0])*4)
            for left, right in zip(rim[1:-1:2], rim[2:-1:2])] == [3,5,7,9,9,9,7,5,3]
    assert all(b['faces']['up']['texture'] == '#tool_lens' for b in lens)
    assert sum(b['name']=='Pull' for b in base) == 2
    if name == 'lapidary_wheel':
        assert all(f'specimen_{i}' in nodes for i in range(6))
        water, = (b for b in base if b['name'] == 'Water')
        assert water['to'][1] < min(b['to'][1] for b in base if b['name'] == 'Cup lip')
        assert not [b for b in base if b['name'].startswith('Loupe')], 'Parked loupe must not be baked into world base'
        assert max(b['to'][1] for b in lens) > 14
        assert not any(b['name'] in {'Cog','Crank'} for b in base)
        assert {'Cog','Crank'} <= {b['name'] for b in moving}
        assert scene['camera']['position'] == [7,26.5,-7.5]
        assert sum((e['to'][0]-e['from'][0])*(e['to'][2]-e['from'][2])
                   for e in moving if e['name']=='Lap') == 84
    else:
        assert all(f'tray_{i}' in nodes for i in range(8))
        assert [nodes[f'supply_{i}']['slot']['slot'] for i in range(3)] == [f'supplies[{i}]' for i in range(3)]
        assert not [b for b in base if b['name'] in ('Loupe', 'Loupe rim')], 'Parked loupe must not be baked into world base'
        assert scene['camera']['target'] == [8,15.4,7.2]


def rig(name):
    data, = read('geo/'+name+'.geo.json')['minecraft:geometry']
    desc = data['description']
    assert desc['texture_width'] == desc['texture_height'] == 128
    islands = set()
    for bone in data['bones']:
        for cube in bone.get('cubes', []):
            x,y,z = cube['size']
            assert set(cube['uv']) == set(SIDES)
            for side,face in cube['uv'].items():
                w,h = face['uv_size']
                assert (w/4,h/4) == ((x,z) if side in ('up','down') else (x,y) if side in ('north','south') else (z,y))
                if bone['name'] == 'lap' and side == 'up':
                    assert face['uv'] == [1+4*(-cube['origin'][0]-x-4),1+4*(cube['origin'][2]-4)]
                    islands.add((1,1,40,40))
                else:
                    islands.add((*face['uv'],w,h))
                for start,size in zip(face['uv'],[w,h]):
                    assert int(start)==start and int(size)==size and 1 <= start < start+size <= 127
    for sheet in (['bench_tools_sheet','bench_tools_fine_sheet'] if name=='bench_tools' else ['station_'+name]):
        image = texture(NS+'block/'+sheet)
        assert image.size == (128,128)
        occupied = set()
        for u,v,w,h in islands:
            for x in range(int(u)-1,int(u+w)+1):
                for y in range(int(v)-1,int(v+h)+1):
                    assert (x,y) not in occupied,(sheet,x,y)
                    occupied.add((x,y))
                    source = min(max(x,u),u+w-1), min(max(y,v),v+h-1)
                    assert image.getpixel((x,y)) == image.getpixel(source), (sheet,x,y,source)


def items():
    for path in (A/'models/item').glob('*.json'):
        data = json.loads(path.read_text())
        if 'loader' in data:
            assert data['loader'] in {NS+'masked_item','neoforge:separate_transforms'},path
        for ref in [data.get('parent','')]+[o['model'] for o in data.get('overrides',[])]:
            if ref.startswith(NS):
                assert (A/'models'/(ref.removeprefix(NS)+'.json')).exists(),ref
        textures = data.get('textures',{})
        layers = [v for k,v in textures.items() if k.startswith('layer')]
        if len(layers)<5:
            continue
        assert len(layers) in (5,6,12) and data.get('loader')==NS+'masked_item',path
        used = set()
        for i in range(len(layers)):
            image = texture(textures['layer'+str(i)])
            assert image.size==(16,16)
            pixels = {p for p in range(256) if image.getpixel((p%16,p//16))[3]}
            assert pixels and not used.intersection(pixels), (path,i)
            for p in pixels:
                rgba = image.getpixel((p%16,p//16))
                assert rgba==(255,)*4 or (path.stem.startswith('unfinished_jewelry') and i==2 and rgba[3]==255)
            used.update(pixels)
        particle = texture(textures['particle'])
        assert used=={p for p in range(256) if particle.getpixel((p%16,p//16))[3]},path


def parity(forge):
    for directory in ['textures','workstations','geo','animations','models','blockstates',
                      'lang','particles','patchouli_books','player_animation','ponder']:
        def files(root):
            return {p.relative_to(root/ASSETS) for p in (root/ASSETS/directory).rglob('*') if p.is_file()}
        assert files(forge)==files(ROOT),directory
        for rel in files(ROOT):
            a,b = (root/ASSETS/rel for root in [forge,ROOT])
            if rel.suffix=='.png':
                with Image.open(a) as first, Image.open(b) as second:
                    assert first.size==second.size and first.convert('RGBA').tobytes()==second.convert('RGBA').tobytes(),rel
            elif rel.suffix in ('.json', '.mcmeta'):
                first,second = json.loads(a.read_text()),json.loads(b.read_text())
                if rel.parts[:2] == ('models','item') and second.get('loader') == 'neoforge:separate_transforms':
                    second['loader'] = second['loader'].removeprefix('neo')
                assert first==second,rel
            else:
                assert a.read_bytes()==b.read_bytes(),rel


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--forge-root', type=Path, help='Also compare assets against a Forge checkout of main')
    args = parser.parse_args()
    if not __debug__:
        raise SystemExit('Visual validation requires Python assertions')
    for task in ['rigs','textures','worn','resources','book','poses','ponder']:
        script = ROOT/'tools'/f'generate_{task}.py'
        subprocess.run([sys.executable,'-B',script,'--check'],cwd=ROOT,check=True)
    subprocess.run([sys.executable,'-B','tools/lint_art.py'],cwd=ROOT,check=True)
    for name in ['lapidary_wheel','jewelers_bench']:
        station(name)
        rig(name)
    rig('bench_tools')
    for name in ['fine_pliers','jewelers_pliers']:
        parts = model('item/'+name+'_held')
        held = read(f'models/item/{name}_held.json')
        assert all(key in held['display'] for key in ('ground','fixed','firstperson_righthand',
                   'firstperson_lefthand','thirdperson_righthand','thirdperson_lefthand'))
        assert sum(part['name']=='Tip' for part in parts)==2
        assert sum(part['name']=='Grip' for part in parts)==2
        for part in parts:
            x,y,z = part['from']
            X,Y,Z = part['to']
            assert 7 <= y < Y <= 9 and 2 <= z < Z <= 14
            if z >= 10:
                assert 6 <= x < X <= 7 or 9 <= x < X <= 10,part
            elif Z <= 8:
                assert 5 <= x < X <= 7 or 9 <= x < X <= 11,part
            else:
                assert 6 <= x < X <= 10 and 8 <= z < Z <= 10,part
        dispatch = read(f'models/item/{name}.json')
        assert dispatch['base']['parent']==NS+'item/'+name+'_held'
        assert dispatch['perspectives']['gui']['textures']['layer0']==NS+'item/'+name
    items()
    if args.forge_root:
        parity(args.forge_root)
    print(ROOT.name, 'visual contracts passed')


if __name__ == '__main__':
    main()
