"""Indexed artwork. Inclusive row spans, then individual cut planes."""
FORMS = {
    'ring': ('ring_blank',1,3,5,101,'5-9 4-10 3-11 2-12 1-13 1-4,10-13 1-3,11-13 1-3,11-13 1-3,11-13 1-3,11-13 2-4,10-12 3-5,9-11 4-10 5-9'),
    'amulet': ('amulet_frame',1,10,10,81,'2-3,11-12 2-3,11-12 3-4,10-11 3-4,10-11 4-5,9-10 5-9 5-9 4-10 3-11 2-12 3-11 4-10 5-9 6-8'),
    'bracelet': ('bracelet_blank',2,11,10,114,'4-10 2-12 1-4,10-13 0-2,12-14 0-2,12-14 0-2,12-14 0-4,10-14 0-14 1-13 2-12 3-11 4-10 5-9'),
    'circlet': ('circlet_frame',2,6,7,83,'7-7 6-8 1-1,5-9,13-13 1-2,5-9,12-13 0-14 0-14 0-14 0-5,9-14 1-3,11-13')
}
MOUNT = {
    'round': ['030','04320','03210','02110','000'],
    'brilliant': ['030','03430','03210','010','0'],
    'emerald': ['0','340','320','010','0'],
    'cabochon': ['', '030','04320','03210','00000']
}
FREE = {
    'round': (2,[5,9,9,11,11,11,11,11,9,9,5],101),
    'brilliant': (3,[7,11,13,13,11,9,7,5,3,1],80),
    'emerald': (1,[7,9,11,11,11,11,11,11,11,11,11,9,7],131),
    'cabochon': (3,[5,9,11,11,13,13,13,13,11,9],108),
    'rough': (2,[3,7,9,11,11,13,11,11,9,7,5,3],100)
}
SHINE = {'ring':[(3,4),(4,3),(2,7),(2,8)],'amulet':[(3,2),(4,4),(5,8),(6,7)],
         'bracelet':[(2,4),(3,4),(1,8),(2,9)],'circlet':[(1,6),(2,7),(4,7),(7,3)]}


def edge(shape,x,y):
    return any(p not in shape for p in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)))


def frame(form,cut=None):
    blank,start,cy,sy,budget,rows = FORMS[form]
    shape = {}
    for y,row in enumerate(rows.split(),start):
        for run in row.split(','):
            a,b = map(int,run.split('-'))
            for x in range(a,b+1):
                shape[x,y]='m2'
    assert len(shape)==budget
    for x,y in shape:
        if edge(shape,x,y):
            shape[x,y]='m0'
        elif (x-2,y) not in shape or (x,y-2) not in shape:
            shape[x,y]='m3'
        elif x>9 or y>=cy+2:
            shape[x,y]='m1'
        if abs(x-7)<=1 and abs(y-cy)<=1:
            shape[x,y]='m0' if y<cy else 'm1'
    for x,y in shape:
        if shape[x,y]=='m3' and (x>7 or y>cy+1): shape[x,y]='m2'
    if form=='ring': shape[2,9]=shape[2,10]='m3'
    if form=='circlet': shape[10,7]='m2'
    for point in SHINE[form]:
        shape[point]='m4'
    if cut:
        for y,row in enumerate(MOUNT[cut],cy-2):
            for x,stop in enumerate(row,7-len(row)//2):
                shape[x,y]='g'+stop
        for x,key in [(3,'side1'),(11,'side2')]:
            shape[x,sy]=shape[x,sy+1]=key
    assert len(shape)==budget,form
    return shape


def free(cut):
    start,widths,count=FREE[cut]
    shape={}
    for i,width in enumerate(widths):
        cx=7+(1 if i<3 else -1 if i>=9 else 0) if cut=='rough' else 7
        for x in range(cx-width//2,cx+width//2+1):
            shape[x,i+start]='g2'
    for x,y in shape:
        dx,dy=x-7,y-7
        if edge(shape,x,y):
            k=0
        elif cut=='emerald':
            radius=max(abs(dx),abs(dy)-1)
            k=2 if radius<2 else (3 if dx+dy<0 else 1) if radius%2==0 else 2
        elif cut=='brilliant':
            k=(3 if dx<2 else 1) if y<=5 else (1 if dx>=0 or dx<-2 else 2)
            if y==6: k=2
        elif cut=='cabochon':
            k=3 if (dx+2)**2+(dy+1)**2<9 else 1 if y>9 or dx>=4 else 2
        elif cut=='rough':
            k=3 if x<7 and y<8 else 1 if x+y>15 or x-y>3 else 2
        else:
            k=2 if dx*dx+dy*dy<9 else 3 if dx+dy<0 else 1
        shape[x,y]='g'+str(k)
    for x,y in {'rough':[(6,5)],'emerald':[(4,4),(4,5),(4,6)],'round':[(5,4),(5,5),(6,4)],
                'brilliant':[(5,4),(6,4),(7,4)],'cabochon':[(4,6),(5,5),(5,6)]}[cut]:
        shape[x,y]='g4'
    assert len(shape)==count
    return shape
