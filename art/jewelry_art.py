"""One owner per texel. The resource exporter and image tests share these recipes."""
import colorsys
from PIL import Image, ImageDraw
from jewelry_pixels import FORMS, MOUNT, FREE, frame, free
from workshop_pixels import icons, canvas, PAPER, LEATHER

ROLES='m2 m1 m4 g2 g4 m0 m3 g0 g1 g3 side1 side2'.split()
BLANK='m2 m4 m0 m1 m3'.split()
CARRIER='m2 m4 tag m0 m1 m3'.split()
EMPTY='m2 m1 m4 m0 m3'.split()
MINERAL='g2 g4 g0 g1 g3'.split()
ANCHORS={
    'C9D0D4':'36373F 585858 828282 A8A8A8 D8D8D8',
    'F2C541':'752802 B26411 E9B115 FAD64A FFFDE0',
    'D98656':'6D3421 9C4529 C15A36 E77C56 FBC3B6',
    '4E434C':'271C1D 31292A 4C4143 5A575A 737173',
    '6FE3E1':'145E53 1C919A 20C5B5 4AEDD9 D5FFF6',
    '2EBD63':'002D00 007B18 00AA2C 41F384 AFFDCD',
    'A36AD8':'54398A 6F4FAB 8D6ACC CFA0F3 FECBE6',
    '2B4EB0':'052463 1A3D8F 1C53A8 5A82E2 7497EA',
    'EFE6DA':'6F5D5A 897B73 B3A091 D4CABA F7F5F2',
    'D4213E':'54152C 941C3B D4213E F56061 FF9FB0',
    '2A55CF':'152858 213D93 2A55CF 6789F0 AFC6FF',
    'F0A332':'743623 AF5D23 F0A332 F5C457 FFE0A0',
    '3B3143':'201D2D 302637 3B3143 635473 9A88B0'
}


def rgb(value):
    return tuple(bytes.fromhex(value.strip('#')))


def mix(a,b,t):
    t=max(0,min(t,1))
    return tuple(int(x+(y-x)*t+.5) for x,y in zip(a,b))


def ramp(value):
    key=value.strip('#').upper()
    if key in ANCHORS: return [rgb(c) for c in ANCHORS[key].split()]
    h,s,v=colorsys.rgb_to_hsv(*(c/255 for c in rgb(key)))
    h=215 if s<.08 else h*360
    v=max(.18,min(.94,v))
    d=1 if 60<=h<240 else -1
    def hsv(delta,sat,brightness):
        return tuple(int(c*255+.5) for c in colorsys.hsv_to_rgb(((h+d*delta)%360)/360,min(.12 if s<.08 else 1,sat),brightness))
    stops=[hsv(16,s+.14,v*.34),hsv(8,s+.07,v*.65),hsv(0,s,v),hsv(-5,s*.82,v+.48*(1-v)),hsv(-10,s*.42,v+.9*(1-v))]

    def luma(color):
        return sum(channel*weight for channel,weight in zip(color,(.2126,.7152,.0722)))
    for i in range(1,5):
        minimum=luma(stops[i-1])+(8 if i==1 else 1)
        while luma(stops[i]) < minimum and stops[i] != (255,255,255):
            stops[i]=tuple(min(255,v+1) for v in stops[i])
    return stops


def palette(metal,gem,finish,intensity=1):
    m=ramp(metal)
    g=ramp(gem['base_color'])
    m[1]=mix(m[2],rgb(finish['recess_color']),.7) if 'recess_color' in finish else mix(m[1],m[0],finish.get('shade',0))
    m[4]=rgb(finish['highlight_color']) if 'highlight_color' in finish else mix(m[3],m[4],finish.get('highlight_mix',1))
    g[4]=mix(g[2],mix(rgb(gem['sparkle_color']),(255,255,255),.315),intensity*.925)
    return dict(zip('m0 m1 m2 m3 m4 g0 g1 g2 g3 g4 side1 side2'.split(),m+g+[m[2],m[2]]))


def compose(shape,colors,tag=None):
    im=canvas()
    for point,key in shape.items():
        im.putpixel(point,tag.getpixel(point) if key=='tag' else colors[key]+(255,))
    return im


def export():
    art=dict(icons())
    models={}
    neutral=palette('C9D0D4',dict(base_color='6FE3E1',sparkle_color='FFFFFF'),{})
    seen={}

    def layers(name,shape,roles,original=(),tag=None):
        paths=[]
        for i,key in enumerate(roles):
            mask=canvas()
            for point,owner in shape.items():
                if owner==key:
                    mask.putpixel(point,tag.getpixel(point) if key=='tag' else (255,255,255,255))
            path='item/'+(original[i] if i<len(original) else 'palette/'+name+'/'+key)
            if i>=len(original): path=seen.get(mask.tobytes(),path)
            if path in art: assert art[path].tobytes()==mask.tobytes()
            art[path]=mask
            seen.setdefault(mask.tobytes(),path)
            paths.append(path)
        models[name]=paths
        art['item/palette/'+name+'/particle']=compose(shape,neutral,tag)

    for form,(blank,*_) in FORMS.items():
        shape=frame(form)
        layers(form,shape,EMPTY,[form+'/'+p for p in ['frame','recess','highlight']])
        layers(blank,shape,BLANK,['blank/'+blank,'blank/'+blank+'_highlight'])
        tag=canvas()
        d=ImageDraw.Draw(tag)
        d.rectangle((10,10,13,13),PAPER[3],PAPER[0])
        d.point((11,11),LEATHER[1])
        if form=='circlet': d.point((12,9),LEATHER[2])
        if form=='ring': art['item/unfinished_tag']=tag
        carrier=shape|{(x,y):'tag' for x in range(16) for y in range(16) if tag.getpixel((x,y))[3]}
        layers('unfinished_jewelry_'+form,carrier,CARRIER,tag=tag)
        for cut in MOUNT:
            name=form+'_'+cut
            paths=['palette/'+name+'/'+role for role in ROLES[:3]]+[form+'/gem_'+cut,form+'/sparkle_'+cut]
            layers(name,frame(form,cut),ROLES,paths)
    for cut in FREE:
        rough=cut=='rough'
        stem='gem/rough' if rough else 'gem/cut_'+cut
        layers('rough_gem' if rough else 'cut_gem_'+cut,free(cut),MINERAL,[stem,stem+('_sheen' if rough else '_sparkle')])
    return art,models
