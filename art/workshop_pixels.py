"""Small workshop icons. All marks stay on the native sixteen-pixel grid."""
import json
from pathlib import Path
from PIL import Image, ImageDraw
from generate_rigs import ramp, STONE, PAPER
from jewelry_pixels import edge, frame, FORMS

# Inventory colors stay independent of the furniture finish.
DARK = ramp('4D3725 59412B 674B31 795638 886945')
STEEL = ramp('505260 696B71 828282 A8A8A8 D8D8D8')
GOLD = ramp('9E5520 C08426 E9B115 FAD64A FFFDE0')
FELT = ramp('2B4941 355448 36604B 507B5D 82A377')
LEATHER = ramp('633629 7E4231 93452C 9E492A D76B43')
SLATE = ramp('454551 515159 5A5A60 646464 797979')
WATER = ramp('395F6D 497A81 609CA6 89C9CC B0DCDD')

SKETCHES = ['trilogy_ring','halo_amulet','link_bracelet','diadem']


def canvas():
    return Image.new('RGBA',(16,16))


def icons():
    for form,slot in zip(FORMS,['ring','necklace','bracelet','head']):
        im=canvas()
        shape=frame(form)
        for x,y in shape:
            if edge(shape,x,y):
                im.putpixel((x,y),(91,91,91,178))
        yield 'gui/slot/empty_'+slot,im
    for fine in (False,True):
        im=canvas()
        pen=ImageDraw.Draw(im)
        grip=FELT if fine else LEATHER
        steel=WATER if fine else STEEL
        for line in [[(2,11),(5,10),(8,7)],[(4,13),(5,11),(8,8)]]:
            for start,end in zip(line,line[1:]):
                for i in range(5):
                    x,y=[round(a+(b-a)*i/4) for a,b in zip(start,end)]
                    pen.rectangle((x-1,y-1,x+1,y+1),grip[0])
            pen.line(line,grip[3])
        for line in [[(8,7),(9,4),(12,2)],[(8,8),(11,7),(13,4)]]:
            pen.line(line,steel[0],3)
            pen.line(line,steel[3])
        pen.rectangle((6,6,9,9),STEEL[0])
        pen.rectangle((7,7,8,8),GOLD[2])
        pen.point((7,7),GOLD[4])
        yield 'item/'+('fine' if fine else 'jewelers')+'_pliers',im
    for name,start,widths,pal in [('emery_lap',2,[7,11,13,13,13,13,13,13,13,11,9,7],SLATE),
                                   ('diamond_lap',2,[7,11,13,13,13,13,13,13,13,11,9,7],STONE),
                                   ('gem_dust',5,[2,4,5,6,7,9,10,12,10],['#392452','#54398A','#8D6ACC','#CFA0F3','#FECBE6']),
                                   ('polishing_compound',3,[6,10,12,12,12,12,12,10,10,8,6],STEEL)]:
        im=canvas()
        lap=name.endswith('lap')
        shape={(x,y) for y,w in enumerate(widths,start) for x in range(7-(w-1)//2,8+w//2)
               if not (lap and 6<=x<=8 and 6<=y<=8)}
        for x,y in shape:
            color=pal[0 if edge(shape,x,y) else 1 if y>=10 or x>10 else 3 if x+y<12 else 2]
            if name=='gem_dust' and (x,y) in [(5,11),(6,10),(9,9)]: color=pal[4]
            if name=='polishing_compound' and (x-7.5)**2+4*(y-6)**2<20:
                color=PAPER[4 if y<6 else 3] if x<10 else GOLD[3]
            if name=='diamond_lap' and (x,y) in [(4,4),(5,4),(10,9),(10,10)]: color='#4AEDD9'
            if lap and (x,y) in [(4,6),(5,5),(9,4),(9,5)]: color=pal[4]
            im.putpixel((x,y),tuple(bytes.fromhex(color[1:]))+(255,))
        yield 'item/'+name,im
    im=canvas()
    d=ImageDraw.Draw(im)
    d.rectangle((2,1,13,14),DARK[0])
    d.rectangle((3,11,12,13),PAPER[2])
    d.line((4,12,12,12),PAPER[4])
    d.rectangle((3,2,12,10),FELT[2])
    d.line((3,2,3,11),FELT[1])
    d.line((5,2,12,2),FELT[3])
    d.polygon([(8,3),(11,6),(8,9),(5,6)],FELT[0],GOLD[1])
    d.rectangle((7,5,8,6),GOLD[3])
    d.rectangle((11,6,13,8),GOLD[1])
    d.line((12,6,12,7),GOLD[3])
    yield 'item/jewelers_handbook',im
    for i,name in enumerate(['']+SKETCHES):
        im=canvas()
        d=ImageDraw.Draw(im)
        d.polygon([(2,1),(10,1),(13,4),(13,14),(2,14)],PAPER[3],PAPER[0])
        d.line([(10,1),(10,4),(13,4)],PAPER[1])
        d.line((3,13,12,13),PAPER[2])
        ink=DARK[2]
        if i==0:
            for y in (5,7,9): d.line((4,y,9,y),PAPER[1])
            d.rectangle((9,10,11,12),LEATHER[2])
        if i==1: d.ellipse((4,5,11,12),outline=ink)
        if i==2: d.line([(4,6),(7,9),(7,12),(9,10),(8,9),(11,6)],ink)
        if i==3: d.line([(4,6),(4,10),(7,12),(11,10),(11,6),(7,5),(4,6),(7,8),(11,6)],ink)
        if i==4: d.line([(4,6),(5,11),(10,11),(11,6),(9,9),(7,5),(6,9),(4,6)],ink)
        if i:
            d.line([(4,6),(7,5),(10,6)],ink)
            for x,y in [(4,6),(7,5),(10,6)]:
                d.rectangle((x,y,x+1,y+1),'#941C3B')
                d.point((x,y),'#F56061')
        yield 'item/design_sketch'+('_'+name if name else ''),im


def secondary():
    """Indexed cloth and effect islands. Preserve the individual tears in the undead skin."""
    from generate_rigs import FELT, LEATHER, GOLD
    apron = dict(
        zip(
            '182B24 234036 31584A 447362 4A2A1A 6E3F26 945938 B87850 9A7226 C99A35 E8C55A FBE9A0'.split(),
            FELT[:4] + LEATHER[:4] + GOLD[1:],
        )
    )
    sources = json.loads(Path(__file__).with_name('professions_and_effects.json').read_text())
    for name, source in sources.items():
        colors = {'.': (0, 0, 0, 0)}
        for letter, hexcode in source['colors'].items():
            if name.startswith('entity/') and hexcode[:6] in apron:
                hexcode = apron[hexcode[:6]][1:] + hexcode[6:]
            colors[letter] = tuple(bytes.fromhex(hexcode))
        rows = source['rows']
        assert all(len(row) == len(rows) for row in rows)
        image = Image.new('RGBA', (len(rows), len(rows)))
        image.putdata([colors[cell] for row in rows for cell in row])
        yield name, image
