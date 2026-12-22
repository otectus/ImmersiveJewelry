"""Deterministic station art. All coordinates are half-open model pixel boxes."""
import argparse
import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
DISPLAY = json.loads((ROOT / 'art/station_display.json').read_text())
WHEEL, BENCH, TOOLS = 'lapidary_wheel', 'jewelers_bench', 'bench_tools'
OUTPUT = {}


def ramp(s):
    return ['#'+c for c in s.split()]


OAK = ramp('6A482A 8F683C A47A45 BF9459 DCB57A')
SPRUCE = ramp('49301E 634328 795532 8C673C A98150')
DARK = ramp('39231C 4D3224 63422D 795638 956A43')
IRON = ramp('2C2C36 40414B 565865 73788A 9297A6')
STEEL = ramp('343440 565761 90949C C1C5CB F3FAFF')
GOLD = ramp('68431F 92602B BD893B DFB85E F3D989')
COPPER = ramp('854C37 AC5B3C C15A36 E77C56 FBC3B6')
FELT = ramp('112725 193E35 225343 326954 638E69')
LEATHER = ramp('48231F 6D3021 94462C B45D35 E59055')
STONE = ramp('686868 747474 8F8F8F A7A7A7 B4B4B4')
SLATE = ramp('353341 444351 565866 717481 9397A5')
WATER = ramp('395F6D 497A81 609CA6 89C9CC B0DCDD')
PAPER = ramp('6F5D5A 897B73 B3A091 D4CABA F7F5F2')
RIBBON = ramp('552022 762328 A73234 CC443D ED7759')
PALETTES = {k:v for k,v in globals().copy().items() if isinstance(v,list)}


def put(path, data):
    assert path not in OUTPUT
    OUTPUT[path] = data


def tile(name, colors, wood=False):
    """One block texel per unit. Reserve the quarter grid for hardware and inlay."""
    im = Image.new('RGB', (16,16), colors[2])
    p = ImageDraw.Draw(im)
    for y in range(0,16,4):
        if wood:
            p.line((0,y+3,15,y+3),colors[1])
            p.line((0,y,15,y),colors[3])
        for j in range(4):
            x = (j*7 + y*3 + y//4) % 16
            v = y + ((j+y//4)%2) + 1
            p.line((x,v,x+(2+j%3 if wood else j%2),v),colors[(1,3,1,2)[j]])
    im = im.resize((64,64), Image.Resampling.NEAREST)
    put('textures/block/'+name+'.png',im)
    return ImageDraw.Draw(im)


def panel(p, rect, ramp, inset=False):
    x,y,X,Y = rect
    p.rectangle(rect,ramp[2],ramp[0])
    highlight, shadow = (1,3) if inset else (3,1)
    p.line((x+1,Y-1,x+1,y+1,X-1,y+1),ramp[highlight])
    p.line((X-1,y+2,X-1,Y-1,x+2,Y-1),ramp[shadow])


def stud(p,x,y):
    p.rectangle((x,y,x+1,y+1),GOLD[1])
    p.point((x,y),GOLD[4])
    p.point((x+1,y),GOLD[2])


def tiles():
    oak = tile('bench_top',OAK,True)
    for i in (1,13,49,61):
        oak.line((i,8,i,19),IRON[2])
        oak.line((i+1,8,i+1,19),IRON[1])
        stud(oak,i,11)
        stud(oak,i,17)
    leg = tile('bench_wood',SPRUCE,True)
    for x in (4,8,48,52):
        leg.line((x,20,x,59),DARK[3])
        leg.line((x+1,20,x+1,59),SPRUCE[4])
        panel(leg,(x,57,x+7,63),IRON)
        stud(leg,x+3,59)
        stud(leg,x+3,23)
    tile('dark_oak',DARK,True)
    drawer = tile('drawer_front',SPRUCE,True)
    for x in (12,32):
        panel(drawer,(x,20,x+19,33),DARK,True)
        panel(drawer,(x+2,22,x+17,31),SPRUCE if x==12 else OAK)
        for dx in (2,16):
            stud(drawer,x+dx,26)
    end = tile('bench_wood_end',DARK,True)
    wood = tile('wheel_wood',SPRUCE,True)
    for i in (8,51):
        panel(wood,(i,24,i+4,55),IRON)
        for y in (26,48,52):
            stud(wood,i+1,y)
    for x in range(40,64,4):
        wood.rectangle((x,0,x+3,7),DARK[1])
        wood.rectangle((x+1,1,x+2,6),SPRUCE[1])
        wood.line((x+1,2,x+2,2),DARK[0])
        wood.line((x+1,6,x+2,6),OAK[3])
    panel(wood,(14,35,49,54),DARK,True)
    for y in (37,45):
        wood.rectangle((16,y,47,y+6),SPRUCE[2])
        wood.line((16,y,47,y),SPRUCE[3])
        wood.line((18+y%3,y+3,25,y+3),SPRUCE[1])
        wood.line((38,y+4,44,y+4),SPRUCE[1])
    end = tile('wheel_wood_end',DARK,True)
    panel(end,(10,25,53,54),SPRUCE,True)
    for x in (14,46):
        panel(end,(x,27,x+3,52),IRON)
        for y in (29,49):
            stud(end,x+1,y)
    for y in (33,41,49):
        end.line((18,y,45,y),SPRUCE[1])
        end.line((18,y+1,45,y+1),SPRUCE[3])
    basin = tile('wheel_basin',SLATE)
    panel(basin,(12,12,59,59),SLATE,True)
    basin.rectangle((15,15,56,56),SLATE[1],IRON[0])
    for x in (13,57):
        for y in (17,56): stud(basin,x,y)
    for x in range(19,54,6):
        basin.line((x,17,x+2,17),IRON[0])
        basin.line((x,54,x+3,54),SLATE[2])
    cup = tile('wheel_cup_top',COPPER)
    panel(cup,(0,0,15,15),COPPER)
    # The water is a separate inset below the rolled copper rim.
    cup.rectangle((2,2,13,13),WATER[2],WATER[1])
    for a,b,c,k in [(3,4,7,1),(7,3,11,0),(5,8,7,3),(4,9,6,4),(3,10,4,3),
                    (9,6,10,3),(10,5,12,4),(10,11,12,3),(6,12,9,1)]:
        cup.line((a,b,c,b),WATER[k])
    cup.line((2,14,9,14),COPPER[4])
    cup.line((14,2,14,6),COPPER[3])
    for x in (0,14):
        for z in (0,14): stud(cup,x,z)
    wall = tile('wheel_copper',COPPER)
    for x in (0,48):
        panel(wall,(x,12,x+15,19),COPPER)
        wall.line((x+2,13,x+12,13),COPPER[4])
        wall.line((x+2,17,x+14,17),COPPER[1])
        for u in (2,12): stud(wall,x+u,15)
    lip = tile('wheel_iron',IRON)
    lip.line((0,20,63,20),STEEL[2])
    lip.line((0,23,63,23),IRON[0])
    for x in (2,9,53,60): stud(lip,x,21)
    lip.rectangle((21,13,42,15),COPPER[2],COPPER[1])
    lap = tile('wheel_lap',STONE)
    # Broad, chisel-cut bands read at inventory scale. The spindle is flush
    # because the quill sweeps through this plane during cutting.
    for y in range(20):
        for x in range(20):
            dx,dy = abs(2*x-19),abs(2*y-19)
            r = max(dx,dy) + min(dx,dy)//2
            tone = 0 if r >= 20 else 1 if r >= 18 else 3 if r >= 15 else 2 if r >= 11 else 3 if r >= 8 else 1
            if (x,y) in [(3,8),(4,6),(13,4),(5,14),(12,15),(8,3),(9,3)]:
                tone = min(tone+1,4)
            lap.rectangle((2*x,2*y,2*x+1,2*y+1),STONE[tone])
    panel(lap,(14,14,25,25),IRON)
    panel(lap,(16,16,23,23),GOLD)
    lap.rectangle((18,18,21,21),STEEL[2],STEEL[0])
    lap.line((19,19,20,19),STEEL[4])
    rim=tile('wheel_rim',SLATE)
    rim.line((0,12,63,12),STONE[1])
    rim.line((0,15,63,15),SLATE[0])
    steel = tile('bench_steel',STEEL)
    for x in (4,52):
        panel(steel,(x,0,x+7,19),IRON)
        panel(steel,(x+1,2,x+6,7),GOLD)
        steel.rectangle((x+3,4,x+4,5),STEEL[0])
    # Stepped steel edges run along the two jaws on the held models.
    for x in (24,36):
        steel.rectangle((x,40,x+3,59),STEEL[2])
        steel.line((x,40,x,59),STEEL[1])
        steel.line((x+1,40,x+1,59),STEEL[3])
        steel.line((x+1,45,x+1,50),STEEL[4])
    brass = tile('bench_brass',GOLD)
    panel(brass,(28,32,35,39),GOLD)
    brass.line((30,37,33,34),GOLD[1])
    brass.line((30,36,33,33),GOLD[4])
    # Keep the bindings and the cover separate. Only the upper cover carries tooling.
    leather = tile('bench_leather',LEATHER)
    panel(leather,(4,40,11,47),LEATHER)
    leather.line((5,43,10,43),LEATHER[0])
    stud(leather,7,43)
    book = tile('folio',FELT)
    panel(book,(48,20,61,37),FELT)
    book.line((59,21,59,36),FELT[0])
    for z in (22,33):
        book.rectangle((59,z,61,z+1),GOLD[2])
    for x,dx in ((48,1),(61,-1)):
        for y,dy in ((20,1),(37,-1)):
            for row in range(3):
                book.line((x,y+row*dy,x+dx*(2-row),y+row*dy),GOLD[3-row//2])
            book.point((x,y),GOLD[4])
    book.polygon([(52,33),(56,33),(58,30),(54,24),(50,30)],FELT[0],GOLD[3])
    book.line((51,30,57,30),GOLD[2])
    book.line((53,30,54,27,55,30),GOLD[1])
    book.line((52,32,54,32),GOLD[4])
    tile('bookmark',RIBBON)
    pin = tile('bench_pin',DARK,True)
    for x in (21,37):
        panel(pin,(x,6,x+2,27),IRON)
    tile('bench_felt',FELT)
    top = tile('bench_surface',OAK,True)
    panel(top,(11,27,47,47),DARK)
    panel(top,(13,28,46,46),FELT,True)
    top.rectangle((15,30,44,44),FELT[2],FELT[1])
    for x,y,w,t in [(19,33,2,1),(22,41,1,3),(30,41,2,3),(32,39,3,3),
                    (28,38,1,3),(24,35,2,3),(36,42,1,1),(40,32,1,3),(20,42,1,1)]:
        top.line((x,y,x+w,y),FELT[t])
    for x in (13,45):
        for z in (28,45): stud(top,x,z)
    for x in (0,60):
        panel(top,(x,4,x+3,59),IRON)
        for z in (6,25,56): stud(top,x+1,z)
    # Two rows of four lined sockets with a common brass spine.
    panel(top,(40,4,61,18),DARK,True)
    for z in (4,11):
        for x in range(44,60,4):
            top.rectangle((x,z,x+3,z+5),FELT[0])
            top.rectangle((x+1,z+1,x+2,z+4),FELT[1])
            top.line((x,z,x,z+5),GOLD[1])
            top.point((x,z+5),GOLD[3])
    panel(top,(3,15,13,31),DARK,True)
    panel(top,(1,4,19,11),DARK,True)
    for x in range(8,48,8):
        panel(top,(x,48,x+7,59),DARK,True)
    # Fitted hammer and file pockets.
    top.rectangle((13,31,18,33),DARK[0])
    top.rectangle((15,34,16,44),DARK[1])
    top.rectangle((42,36,44,47),DARK[0])
    for z in range(36,44,2):
        steel.line((42,z+1,44,z),STEEL[1])
    for z in (41,45,49):
        brass.line((4,z,11,z),GOLD[1])
    # Fine handle glints sit on the two projecting drawer fronts.
    for x in (18,38):
        for y in (26,30):
            brass.line((x,y,x+7,y),GOLD[3])
            brass.line((x,y+2,x+7,y+2),GOLD[1])
            brass.point((x+1,y),GOLD[4])
    for x,y in [(13,19),(16,16),(19,15),(48,55),(53,51),(54,49),(18,53)]:
        basin.rectangle((x,y,x+1,y+1),PAPER[2])
    for x,y in ((2,19),(3,18),(5,19),(15,13),(14,17)):
        wall.point((x,y),FELT[3])
    for x in (15,44):
        lip.line((x,21,x+2,21),STEEL[2])
        lip.line((x+3,20,x+4,20),STEEL[1])
    board = tile('drawer',FELT)
    panel(board,(20,16,39,27),SPRUCE)
    for x in (21,30): panel(board,(x,17,x+8,26),FELT,True)
    board.rectangle((20,8,39,11),DARK[3])
    board.line((21,8,38,8),OAK[3])
    board.rectangle((25,9,34,11),IRON[1])
    board.line((27,10,32,10),GOLD[3])
    for name,colors in [('tool_grip',LEATHER),('tool_fine',FELT),('tool_pad',PAPER)]:
        tex = tile(name,colors)
        if name == 'tool_pad':
            panel(tex,(49,39,58,46),PAPER)
            tex.line((51,42,55,42),PAPER[1])
            tex.line((51,44,54,44),PAPER[1])
            tex.rectangle((55,40,56,41),LEATHER[2])
            tex.line((0,5,63,5),PAPER[4])
            tex.line((0,6,63,6),PAPER[3])
        else:
            # The held tool's top projects along +Z. The back projects along -Z.
            for x in (20,36):
                panel(tex,(x,8,x+7,27),colors)
                for z in (12,17,22):
                    tex.line((x+1,z+1,x+6,z-1),colors[1])
                    tex.line((x+2,z+2,x+6,z),colors[3])
                panel(tex,(x+1,27,x+6,31),GOLD)
                panel(tex,(x,37,x+7,55),colors)
                tex.line((x+1,48,x+6,46),colors[4])
                tex.line((x+1,41,x+6,39),colors[1])
    # The solid inventory mesh leaves the aperture open between the two reflected streaks.
    put('textures/block/tool_lens.png',Image.new('RGB',(64,64),WATER[4]))


BANDS = [(4,12,6,14,13,12)] + [
    (9-width//2,12,z,9+width//2,13,z+1) for z,width in [(4,4),(5,8),(12,8),(13,4)]]

DIRECTIONS = ('north','south','east','west','up','down')


def model(name, particle, boxes):
    textures = {'particle':'immersive_jewelry:block/'+particle}
    elements = []
    for part, bounds, mat, *upper in boxes:
        x,y,z,X,Y,Z = bounds
        faces = {}
        for side in DIRECTIONS:
            tex = upper[0] if upper and side == 'up' else mat
            if side in ('east','west'):
                if part == 'Cabinet':
                    tex = 'wheel_wood_end'
                elif part in ('Stock','Apron'):
                    tex = 'bench_wood'
            textures[tex] = 'immersive_jewelry:block/'+tex
            uv = dict(north=[16-X,16-Y,16-x,16-y],south=[x,16-Y,X,16-y],
                      west=[z,16-Y,Z,16-y],east=[16-Z,16-Y,16-z,16-y],
                      up=[x,z,X,Z],down=[x,16-Z,X,16-z])[side]
            if tex == 'wheel_lap':
                uv = [v-4 for v in uv]
            faces[side] = dict(texture='#'+tex,uv=uv)
        elements.append({'name':part,'from':bounds[:3],'to':bounds[3:],'faces':faces})
    data = dict(textures=textures,elements=elements)
    if name in DISPLAY:
        data['display'] = DISPLAY[name]
    if name.endswith('_held'):
        folder = 'item'
    else:
        folder = 'block'
        data.update(parent='minecraft:block/block',render_type='minecraft:solid')
    put(f'models/{folder}/{name}.json',data)


def parked_loupe(wheel):
    """Eleven quarter-pixels across. Keep the glass inset within the brass edge."""
    if wheel:
        yield 'Stand', (.5,12,5.5,1,14.5,6), 'bench_brass'
        yield 'Hinge', (.25,14.5,5.25,1,15.25,6), 'bench_brass'
    else:
        yield 'Stand', (.75,14.75,13,1.5,15.5,13.75), 'bench_brass'
        yield 'Hinge', (.75,15,12.5,1.5,15.5,13), 'bench_brass'
    for i, width in enumerate((5,7,9,11,11,11,11,11,9,7,5)):
        start = (11-width)//2
        margin = 2 if min(i,10-i) in (1,2,3) else 1
        parts = [(start, start+width, 'Loupe rim', 'bench_brass')] if i in (0,10) else [
            (start,start+margin,'Loupe rim','bench_brass'),
            (11-start-margin,11-start,'Loupe rim','bench_brass')]
        if i in (2,3,6,7):
            glint = {2:4, 3:3, 6:8, 7:7}[i]
            parts.append((glint,glint+1,'Loupe','tool_lens'))
        for a,b,name,mat in parts:
            x,X = .25+a/4,.25+b/4
            if wheel:
                y = 15.75-i/4
                bounds = (x,y,4.75 if mat=='bench_brass' else 5,X,y+.25,5.25)
            else:
                z = 11+i/4
                bounds = (x,15.5,z,X,16 if mat=='bench_brass' else 15.75,z+.25)
            yield name,bounds,mat


def cabinet(y,z):
    """Two fitted drawers, the left one pulled out a half step."""
    for x,travel in [(3,0),(8,.5)]:
        front = z - .5 - travel
        yield 'Drawer', (x,y,front,x+5,y+2.5,z), 'drawer_front'
        yield 'Escutcheon', (x+1,y+.5,front-.25,x+4,y+2,front), 'wheel_iron'
        yield 'Pull', (x+1.5,y+.75,front-.75,x+3.5,y+1.75,front-.25), 'bench_brass'


def models():
    model(WHEEL,'wheel_wood',[
        ('Plinth',(1,1,1,15,2,15),'wheel_wood','wheel_wood_end'),
        *[('Foot',(x,0,z,x+2,1,z+2),'dark_oak') for x in (1,13) for z in (1,13)],
        ('Cabinet',(2,2,2,14,10,14),'wheel_wood'), *cabinet(7.5,2),
        ('Cap',(0,10,0,16,11,16),'wheel_iron','bench_top'),
        ('Basin',(3,11,4,15,12,15),'wheel_basin'),('Lip',(4,11,3,15,12,4),'wheel_basin'),
        ('Mast',(1,11,10,3,15,12),'bench_steel'),
        ('Bearing',(1,15,10,3,16,12),'bench_brass'),
        ('Cup',(0.25,11,0.25,3.75,12.5,3.75),'wheel_copper'),
        ('Water',(.5,12.5,.5,3.5,12.75,3.5),'wheel_copper','wheel_cup_top'),
        ('Cup lip',(0,12.5,0,4,13,.5),'wheel_copper','wheel_cup_top'),
        ('Cup lip',(0,12.5,3.5,4,13,4),'wheel_copper','wheel_cup_top'),
        ('Cup wall',(0,12.5,.5,.5,13,3.5),'wheel_copper','wheel_cup_top'),
        ('Cup wall',(3.5,12.5,.5,4,13,3.5),'wheel_copper','wheel_cup_top'),
        ('Spigot',(.75,11.5,3.75,1.5,12,4.5),'bench_brass'),
        ('Rack',(10,11,0,16,12,2),'wheel_wood'),
        ('Foot',(0,11,5,1.5,11.5,6.5),'wheel_iron'),
        ('Collar',(.25,11.5,5.25,1.25,12,6.25),'bench_brass'),
        ('Drive boss',(6.5,3.5,1.75,9.5,6.5,2),'wheel_iron'),
        ('Axle',(7,4,1.5,9,6,1.75),'bench_brass'),
        ('Drive',(5,11,15,11,13,16),'wheel_iron')])
    model(WHEEL+'_parts','wheel_wood',[('Lap',b,'wheel_rim','wheel_lap') for b in BANDS]+[
        ('Arm',(2,15,8,9,15.75,9),'wheel_iron'),
        ('Rib',(3,15.75,8.25,8,16,8.75),'bench_steel'),
        ('Elbow',(2,15,9,3,16,10),'wheel_iron'),
        ('Dop',(8,13,8,9,14.5,9),'bench_steel'),
        ('Bearing',(7.75,14.5,7.75,9.25,15,9.25),'bench_brass'),
        ('Bolt',(8,15.75,8,9,16,9),'bench_brass'),
        ('Ferrule',(9,15,8,10,16,9),'bench_brass'),
        ('Grip',(10,15,8,12,16,9),'bench_top'),
        ('Lever',(1,14,9,2,16,10),'wheel_iron'),
        ('Crank',(7.5,2.5,1,8.5,5.5,1.5),'bench_steel'),
        ('Pin',(7.5,4.5,.75,8.5,5.5,1),'bench_brass'),
        ('Bushing',(7.5,2.5,.75,8.5,3.5,1),'bench_brass'),
        ('Crank handle',(7.5,2.5,0,8.5,3.5,.75),'bench_top'),
        ('Cog',(1,3,6,2,7,10),'wheel_iron'),
        *[('Tooth',b,'bench_steel') for b in [(1,7,7,2,7.75,9),(1,2.25,7,2,3,9),
                                             (1,4,5.25,2,6,6),(1,4,10,2,6,10.75)]],
        ('Boss',(.5,4,7,1,6,9),'bench_brass'), ('Pin',(.25,4.5,7.5,.5,5.5,8.5),'wheel_iron'),
        *parked_loupe(True)])
    model(BENCH,'bench_wood',[part for x in (1,13) for z in (2,12) for part in (
        ('Leg',(x,1,z,x+2,11,z+2),'bench_wood'),
        ('Shoe',(x-.25,0,z-.25,x+2.25,1,z+2.25),'dark_oak'))]+[
        ('Stock',(3,8,8,13,11,14),'bench_wood_end'),('Shelf',(3,8,2,13,8.5,6),'bench_top','bench_leather'),
        *cabinet(8.5,6),
        ('Rear',(0,11,7,16,14,15),'bench_top','bench_surface'),('Dock',(0,11,1,5,14,7),'bench_top','bench_surface'),
        ('Tray',(10,11,1,16,14,7),'bench_top','bench_surface'),('Bed',(5,12,1,10,13,7),'bench_pin'),
        ('Cover',(12,14,5,15.5,14.25,9.5),'bench_leather'),
        ('Pages',(12.25,14.25,5.25,15,14.75,9.25),'tool_pad'),
        ('Folio',(12,14.75,5,15.5,15,9.5),'bench_leather','folio'),
        ('Binding',(15,14.25,5,15.5,14.75,9.5),'bench_leather'),
        ('Ribbon',(12.75,14.25,4.5,13.25,14.5,5.25),'bookmark'),
        ('Parchment',(12,14,10,14.5,14.25,12),'tool_pad'),
        ('Pattern',(12.25,14.25,9.75,14.75,14.5,11.75),'tool_pad'),
        ('Pouch',(1,14,10,3,15,12),'bench_leather'),
        ('Loupe foot',(.5,14,12.5,1.75,14.5,13.75),'wheel_iron'),
        ('Loupe collar',(.75,14.5,12.75,1.5,14.75,13.5),'bench_brass'),
        ('Lamp foot',(14,14,12.5,15.25,14.5,14.5),'wheel_iron'),
        ('Post',(14.25,14.5,13.25,14.75,16,13.75),'bench_brass'),
        ('Arm',(12.75,15.5,13.25,14.25,16,13.75),'wheel_iron'),
        ('Shade',(12,15.25,12.5,14,15.5,14.5),'bench_brass'),
        ('Lamp glass',(12.25,14.5,12.75,13.75,15.25,14.25),'tool_pad'),
        ('Rim',(12,14.25,12.5,14,14.5,14.5),'bench_brass'),
        ('Stretcher',(3,2,11,13,3,12),'bench_wood_end'),
        ('Brace',(1,2,4,3,3,12),'bench_wood'),('Brace',(13,2,4,15,3,12),'bench_wood'),
        ('Apron',(3,8.5,6,13,11,7),'bench_wood_end'),
        ('Divider',(11,14,2.25,15,14.25,2.5),'bench_brass'),
        ('Tray rail',(10.5,14,1,11,14.25,4.25),'dark_oak'),
        ('Tray rail',(15,14,1,15.5,14.25,4.25),'dark_oak'),
        ('Hammer head',(3.25,14,7.75,4.75,14.75,8.5),'bench_steel'),
        ('Hammer pin',(3.75,14.75,8,4.25,15,8.5),'bench_brass'),
        ('Hammer haft',(3.75,14,8.5,4.25,14.5,11.25),'bench_top'),
        ('File',(10.5,14,9,11.25,14.25,11),'bench_steel'),
        ('File haft',(10.5,14,11,11.25,14.5,12),'bench_leather')])
    model(BENCH+'_parts','bench_wood',[
        ('Board',(5,13,4,10,14,7),'drawer'),('Vise',(6,14,6.5,10,15,9),'wheel_iron'),
        ('Screw',(10,14,7,11,15,8),'bench_brass'),('Jaw',(7,15,6,9,16,7),'bench_leather'),
        ('Jaw',(7,15,8,9,16,9),'bench_leather'), *parked_loupe(False),
        ('Cloth',(2,14,13,4,15,15),'tool_pad'),('Brush',(5,14,12,6,15,15),'tool_grip'),
        ('Burnisher',(7,14,12,8,15,15),'bench_brass'),('Pusher',(9,14,12,10,15,15),'bench_steel'),
        ('Tweezers',(10,14,12,12,15,15),'bench_steel')])
    for prefix,grip in [('fine','tool_fine'),('jewelers','tool_grip')]:
        # Keep the palm anchor and pivot fixed as the jaws narrow towards the nose.
        fine = prefix == 'fine'
        tool = [('Hinge',(6,7.5,8,10,8.5,10),'wheel_iron')]
        for y in (7,8.5):
            tool += [('Pin',(7,y,8,9,y+.5,10),'bench_brass')]
            for x in (6,9):
                tool.append(('Cheek',(x,y,8,x+1,y+.5,10),'bench_steel'))
        for x in (5,9):
            inner = x + (1 if x == 5 else 0)
            nose = 12 if fine else 13
            taper = .25 if fine else 0
            tool += [('Heel',(x+.25,7.25,2,x+1.75,8.75,2.5),'wheel_iron'),
                     ('Grip',(x,7,2.5,x+2,9,6.5),grip),
                     ('Ferrule',(x+.25,7.25,6.5,x+1.75,8.75,7),'bench_brass'),
                     ('Shank',(inner,7.25,7,inner+1,8.75,8),'bench_steel'),
                     ('Jaw',(inner,7,10,inner+1,9,11.5),'bench_steel'),
                     ('Beak',(inner+(taper if x==5 else 0),7.25,11.5,
                              inner+1-(taper if x==9 else 0),8.75,nose),'bench_steel')]
            width = .5 if fine else .75
            tip = inner + (1-width if x == 5 else 0)
            tool.append(('Tip',(tip,7.5,nose,tip+width,8.5,14),'bench_steel'))
        model(prefix+'_pliers_held',grip,tool)


def rig(name, bones, clips, fine=False):
    sheet = Image.new('RGB',(128,128),IRON[1])
    pen = ImageDraw.Draw(sheet)
    packed = {}
    # Shelf allocation in material, edge and grip quadrants, then the overflow area.
    zones = [[0,0,48,48], [48,0,80,48], [80,0,112,48], [112,0,128,48], [0,48,128,128]]
    shelves = [[x+1,y+1,0] for x,y,_,_ in zones]
    if name == WHEEL:
        shelves[0] = [1,43,0]  # Continuous 40x40 lap plus duplicated perimeter.

    def allocate(material,w,h):
        if material in ('grip','handle','screw','gold'):
            zone = 2
        elif material in ('tweezer','jaw','brush') or (name == WHEEL and material == 'iron'):
            zone = 1
        else:
            zone = 0
        for index in (zone,3,4):
            x,_,right,bottom = zones[index]
            u,v,line = shelves[index]
            if u+w >= right:
                u,v,line = x+1,v+line+2,0
            if u+w < right and v+h < bottom:
                shelves[index] = [u+w+2,v,max(line,h)]
                return u,v
        raise ValueError(f'{name}: {material} island of {w}x{h} exceeds 128x128')

    def island(side, bounds, material):
        x,y,z,X,Y,Z = bounds
        w,h = (X-x,Z-z) if side in ('up','down') else (X-x if side in ('north','south') else Z-z,Y-y)
        w,h = w*4,h*4
        assert w == int(w) and h == int(h)
        w,h = int(w),int(h)
        key = (material,side,w,h)
        if side == 'up' and material == 'lap':
            return dict(uv=[1+4*(x-4),1+4*(z-4)],uv_size=[w,h])
        if key not in packed:
            u,v = allocate(material,w,h)
            colors = dict(steel=STEEL,iron=IRON,lap=STONE,jaw=LEATHER,screw=GOLD,handle=FELT if fine else LEATHER,
                          gold=GOLD,pad=PAPER,brush=SPRUCE,grip=SPRUCE,tweezer=STEEL)[material]
            for i in range(-1,w+1):
                for j in range(-1,h+1):
                    a,b = min(w-1,max(0,i)),min(h-1,max(0,j))
                    c = colors[dict(up=3,down=1,north=2,south=2,east=1,west=2)[side]]
                    if material=='lap':
                        tone = (178,149,134,92)[min(b,3)] if side!='down' else 96
                        if a%9 in (1,2) and b==1: tone += 12
                        c = (tone,)*3
                    elif side in ('up','down'):
                        if w>1 and a==0: c=colors[4]
                        if w>1 and a==w-1: c=colors[1]
                        if b==h-1: c=colors[1]
                        if material=='pad' and (b in (1,h-2) or a in (1,w-2)): c=PAPER[2]
                        if material=='jaw' and b==0: c=LEATHER[4]
                    elif b==0 and h>1: c=colors[3]
                    elif b==h-1: c=colors[0]
                    if material in ('screw','gold') and side=='north': c=GOLD[3 if a+b>1 else 4]
                    if material=='handle' and h>=3 and b==1:
                        c=colors[4 if a==0 else 1]
                    if material in ('steel','tweezer') and side=='up' and b==1:
                        c=STEEL[4]
                    if material=='brush': c=OAK[1 if a%2 else 3]
                    pen.point((u+i,v+j),c)
            packed[key] = dict(uv=[u,v],uv_size=[w,h])
        return packed[key]

    if name == WHEEL:
        ref = OUTPUT['textures/block/wheel_lap.png']
        for x in range(42):
            for z in range(42):
                c = ref.getpixel((min(39,max(0,x-1)),min(39,max(0,z-1))))[0]
                # The renderer multiplies these values by the lap tier. Keep the
                # brightest wear close to the tier color, with a distinct inset axle.
                neutral = min(255,round(c*1.32)+16)
                pen.point((x,z),(neutral,)*3)
    # Allocation order is independent of parent traversal and material overrides.
    for _,_,_,solids in sorted(bones):
        for material,bounds in solids:
            for side in DIRECTIONS:
                island(side,bounds,material)
    result = [dict(name='root',pivot=[0,0,0])]
    for bone,parent,(px,py,pz),solids in bones:
        row = dict(name=bone,parent=parent,pivot=[-px,py,pz])
        for material,bounds in solids:
            x,y,z,X,Y,Z = bounds
            uv = {side:island(side,bounds,material) for side in DIRECTIONS}
            row.setdefault('cubes',[]).append(dict(origin=[-X,y,z],size=[X-x,Y-y,Z-z],uv=uv))
        result.append(row)
    texture = ('bench_tools_fine_sheet' if fine else 'bench_tools_sheet') if name==TOOLS else 'station_'+name
    put('textures/block/'+texture+'.png',sheet)
    if not fine:
        desc = dict(identifier='geometry.immersive_jewelry.'+name,texture_width=128,texture_height=128,
                    visible_bounds_width=3,visible_bounds_height=3,visible_bounds_offset=[0,1,0])
        put('geo/'+name+'.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=result)]})
        put('animations/'+name+'.animation.json',dict(format_version='1.8.0',animations=clips))


def clip(seconds,**tracks):
    return dict(animation_length=seconds,bones={bone:{kind:{'0.0':a,str(seconds):b}}
                                               for bone,(kind,a,b) in tracks.items()})


def rigs():
    zero = (0,0,0)
    center = (9,12,9)
    rig(WHEEL,[('lap','root',center,[('lap',b) for b in BANDS]),('hub','lap',center,[]),
               ('spindle','root',center,[]),('lever','root',(1.5,14,10),[('iron',(1.25,14,9.25,1.75,15.25,9.75)),
                   ('screw',(1,15.25,9,2,15.5,10)),('handle',(1,15.5,9,2,16,10))])],
        dict(lap_seat=clip(.4,lap=('position',(0,1,0),zero)),lever_pull=clip(1.,lever=('rotation',zero,(45,0,0)))))
    rig(BENCH,[('vise','root',zero,[('iron',(6,14,7,7,15,9)),('iron',(9,14,7,10,15,9))]),
               ('bridge','vise',zero,[('iron',(7,14,7,9,15,9))]),
               ('screw','vise',(10.5,14.5,7.5),[('steel',(10,14.25,7.25,10.75,14.75,7.75)),('screw',(10.75,14,7,11.25,15,8))]),
               ('jaw_front','vise',zero,[('iron',(6.75,15,6,9.25,15.5,7)),('jaw',(7,15.5,6.25,9,16,7))]),
               ('jaw_rear','vise',zero,[('iron',(6.75,15,8,9.25,15.5,9)),('jaw',(7,15.5,8,9,16,8.75))]),
               ('posts_circlet','vise',zero,[('steel',(x,14,8,x+1,15,9)) for x in (5,10)]),
               ('posts_bracelet','vise',zero,[])],
        dict(clamp_close=clip(.5,jaw_front=('position',(0,0,-.5),zero),jaw_rear=('position',(0,0,.5),zero),
                              screw=('rotation',zero,(90,0,0)))))
    for fine in (False,True):
        implements = [('pliers','root',zero,[('screw',(-.25,.25,.75,.25,.5,1.25))]),
                      ('tweezers','root',zero,[('gold',(-.5,-.25,2.5,.5,.25,3))])]
        for hand,sign in [('left',-1),('right',1)]:
            def arm(mat,x0,x1,z0,z1,half=.25):
                x,X = (x0,x1) if sign>0 else (-x1,-x0)
                return (mat,(x,-half,z0,X,half,z1))
            implements.append(('jaw_'+hand,'pliers',(0,0,1),[
                arm('steel',0,.25,0,.5),arm('steel',0,.5,.5,1.25),
                arm('gold',.25,.75,1.25,1.5),arm('handle',.25,.75,1.5,2.25),
                arm('handle',.5,1,2.25,3)]))
            implements.append(('arm_'+hand,'tweezers',(0,0,3),[
                arm('tweezer',0,.25,0,.5),arm('tweezer',.25,.5,.5,2.5)]))
        implements.extend([
            ('pusher','root',zero,[('steel',(-.5,-.25,0,.5,.25,.5)),('steel',(-.25,-.25,.5,.25,.25,1.5)),
                ('screw',(-.5,-.25,1.5,.5,.25,1.75)),('grip',(-.5,-.25,1.75,.5,.25,3))]),
            ('burnisher','root',zero,[('gold',(-.25,-.25,0,.25,.25,1.25)),
                ('steel',(-.5,-.25,1.25,.5,.25,1.5)),('handle',(-.5,-.25,1.5,.5,.25,3))]),
            ('brush','root',zero,[('screw',(-.75,-.25,1,.75,.25,1.5)),('grip',(-.25,-.25,1.5,.25,.25,3))]),
            ('bristles','brush',zero,[('brush',(-.75,-.25,0,.75,.25,1))]),
            ('cloth','root',zero,[]),('pad','cloth',zero,[('pad',(-1,-.5,0,1,0,2)),('pad',(-.75,0,.25,1,.25,2))])])
        rig(TOOLS,implements,
            dict(pliers_squeeze=clip(1.,jaw_left=('rotation',(0,-22.5,0),zero),jaw_right=('rotation',(0,22.5,0),zero)),
                 brush_dab=clip(1.,bristles=('position',zero,(0,0,.2))),cloth_rub=clip(1.,pad=('position',zero,(0,0,.25)))),fine)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--write',action='store_true')
    parser.add_argument('--check',action='store_true')
    parser.add_argument('--output',type=Path)
    args = parser.parse_args()
    tiles()
    models()
    rigs()
    for root in ([args.output] if args.output else [ROOT,ROOT/'neoforge-1.21.1']):
        changed = []
        for rel,data in OUTPUT.items():
            path = root/'src/main/resources/assets/immersive_jewelry'/rel
            if args.write:
                path.parent.mkdir(parents=True,exist_ok=True)
                if isinstance(data,Image.Image):
                    data.save(path)
                else:
                    path.write_text(json.dumps(data,indent=2)+'\n')
            if not path.exists() or (Image.open(path).convert('RGBA').tobytes()!=data.convert('RGBA').tobytes()
                                     if isinstance(data,Image.Image) else json.loads(path.read_text())!=json.loads(json.dumps(data))):
                changed.append(rel)
        if changed:
            raise SystemExit('Stale station exports: '+str(changed))
        print(root.name,len(OUTPUT),'station exports verified')


if __name__=='__main__':
    main()
