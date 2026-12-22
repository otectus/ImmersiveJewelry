"""Solid workpiece and worn model drawings. Digits index the five material stops, dark to light.
Rows are centred on x=7. The same drawings drive the workpiece and worn crowns.
"""

# Blank, first row, centre of seat, shoulder row, opaque area, metal drawing.
# Leave the cup shaded even in a blank. The far wall is darker than the near lip.
FORMS = {
    'ring': ('ring_blank', 1, 3, 5, 131, """
        00000
        032111210
        04421112210
        0344322322210
        0322100000110
        03210...01210
        0320.....0120
        0310.....0130
        0210.....0120
        0120.....0210
        0211000003210
        01322322110
        013322110
        00000
    """),
    'amulet': ('amulet_frame', 0, 10, 10, 125, """
        0...........0
        030.......020
        010.....030
        030...020
        0300020
        0133210
        030.010
        003332200
        04433222210
        0343211122210
        0322111111210
        0122322232110
        01332232110
        0122210
        01310
        000
    """),
    'bracelet': ('bracelet_blank', 2, 11, 10, 135, """
        0000000
        03333222210
        0344111111210
        03440.....00310
        0320.......0130
        020.........010
        0210.......0120
        013300000003210
        032231111123210
        0121111111210
        0122322232110
        012232110
        0000000
    """),
    'circlet': ('circlet_frame', 1, 6, 6, 92, """
        0
        030
        03210
        00.0332210.00
        0443311112210
        034423111112210
        032211222112110
        020000323100010
        010..01210..010
        0......0......0
    """),
}

# Five-pixel crowns. The brilliant tapers to a point, the step cut has vertical
# rails, and the cabochon rests low on its flat base.
MOUNT = {
    'round':     ('000', '04320', '03210', '02130', '000'),
    'brilliant': ('00000', '04320', '01210', '020', '0'),
    'emerald':   ('000', '432', '321', '221', '000'),
    'cabochon':  ('', '000', '04420', '03210', '00000'),
}

# Use broken reflection bands and broad tables instead of a radial gradient.
FREE = {
    'round': (2, """
        00000
        0333320
        034443210
        03433222210
        04322222120
        03222222120
        03222221130
        02122211320
        021111320
        0223320
        00000
    """),
    'brilliant': (3, """
        0000000
        00344333200
        0343322233210
        0333333322210
        02312221210
        023122110
        0212210
        02210
        020
        0
    """),
    'emerald': (1, """
        0000000
        033333220
        03444432210
        03432221120
        04322222120
        04322222120
        03322222120
        03222222120
        03222222130
        02211111130
        01222233310
        011222110
        0000000
    """),
    'cabochon': (3, """
        00000
        003333200
        03444332210
        0344333222210
        0333322222210
        0322222222110
        0222222221110
        0122222111320
        01111112210
        0000000
    """),
    'rough': (1, """
        ......000
        .....03330
        ..0004332200
        .034433321210
        .033332211120
        03222221123310
        03221112233210
        02112222332110
        0123322222110
        .022221112110
        .01211132210
        ..011122110
        ....00000
    """),
}


def drawing(rows, start, material, align_left=False):
    result = {}
    for y, row in enumerate(rows, start):
        left = 1 if align_left else 7 - (len(row) - 1) // 2
        for x, stop in enumerate(row, left):
            if stop != '.':
                assert 0 <= x < 16 and 0 <= y < 16 and stop in '01234'
                result[x, y] = material + stop
    return result


def frame(form, cut=None):
    _, start, cy, sy, budget, rows = FORMS[form]
    shape = drawing(rows.split(), start, 'm')
    assert len(shape) == budget, (form, len(shape), budget)
    if cut:
        crown = drawing(MOUNT[cut], cy - 2, 'g')
        assert crown.keys() <= shape.keys(), (form, cut, crown.keys() - shape.keys())
        if cut == 'emerald':
            for y in range(cy - 1, cy + 2):
                shape[5, y] = shape[9, y] = 'm0'
        shape.update(crown)
        for x, role in ((3, 'side1'), (11, 'side2')):
            shape[x, sy] = shape[x, sy + 1] = role
    return shape


def free(cut):
    start, rows = FREE[cut]
    return drawing(rows.split(), start, 'g', align_left=cut == 'rough')
