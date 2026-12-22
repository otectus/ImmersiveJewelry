#!/usr/bin/env python3
"""Software evidence harness for Immersive Jewelry 1.4.0 visual overhaul.

Renders actual block JSON models, GeckoLib .geo.json rigs, procedural painter parts,
and PNG texture sheets into reviewable PNG sheets under docs/reports/1.4.0-visual-overhaul/.

Usage:
  python3 tools/render_sheets.py --v1
"""
import argparse
import json
import math
from pathlib import Path

if __name__ == "__main__" and "mod_version=1.4.0" not in (Path(__file__).resolve().parents[1] / "gradle.properties").read_text():
    raise SystemExit("The 1.4.0 software preview uses the old rig UVs. Use generate_textures.py --preview sprites.png "
                     "and tools/compare_captures.py with the in-game station captures for 1.4.1.")

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/immersive_jewelry"
TEX = ASSETS / "textures"
OUT_DIR = ROOT / "docs/reports/1.4.0-visual-overhaul"


def load_font(size=14):
    for name in ("DejaVuSans-Bold.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def rot_matrix(axis, deg):
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float32)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float32)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float32)


def euler_zyx(rx, ry, rz):
    return rot_matrix("z", rz) @ rot_matrix("y", ry) @ rot_matrix("x", rx)


def load_tex(rel_name):
    p = TEX / f"{rel_name}.png"
    im = Image.open(p).convert("RGBA")
    return np.array(im, dtype=np.uint8)


def box_faces_block(fr, to, faces_dict, textures_map, rotation=None):
    x0, y0, z0 = fr
    x1, y1, z1 = to
    corners = {
        "000": np.array([x0, y0, z0], dtype=np.float32),
        "100": np.array([x1, y0, z0], dtype=np.float32),
        "110": np.array([x1, y1, z0], dtype=np.float32),
        "010": np.array([x0, y1, z0], dtype=np.float32),
        "001": np.array([x0, y0, z1], dtype=np.float32),
        "101": np.array([x1, y0, z1], dtype=np.float32),
        "111": np.array([x1, y1, z1], dtype=np.float32),
        "011": np.array([x0, y1, z1], dtype=np.float32),
    }
    # Quad vertex ordering (CCW looking from outside) with UV mapping (u0,v0) top-left -> (u1,v1) bottom-right
    spec = {
        "north": (["110", "010", "000", "100"], (0, 0, -1)),
        "south": (["011", "111", "101", "001"], (0, 0, 1)),
        "west":  (["010", "011", "001", "000"], (-1, 0, 0)),
        "east":  (["111", "110", "100", "101"], (1, 0, 0)),
        "up":    (["010", "110", "111", "011"], (0, 1, 0)),
        "down":  (["001", "101", "100", "000"], (0, -1, 0)),
    }
    R = np.eye(3, dtype=np.float32)
    origin = np.zeros(3, dtype=np.float32)
    if rotation:
        R = rot_matrix(rotation["axis"], float(rotation["angle"]))
        origin = np.array(rotation["origin"], dtype=np.float32)

    quads = []
    for fname, fdata in faces_dict.items():
        keys, nrm = spec[fname]
        pts = [((R @ (corners[k] - origin)) + origin) for k in keys]
        n = R @ np.array(nrm, dtype=np.float32)
        tkey = fdata["texture"]
        tref = textures_map[tkey[1:]] if tkey.startswith("#") else tkey
        tref = tref.split(":", 1)[-1]
        u0, v0, u1, v1 = [float(x) / 16.0 for x in fdata["uv"]]
        uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
        rot = int(fdata.get("rotation", 0))
        if rot == 90:
            uvs = [uvs[3], uvs[0], uvs[1], uvs[2]]
        elif rot == 180:
            uvs = [uvs[2], uvs[3], uvs[0], uvs[1]]
        elif rot == 270:
            uvs = [uvs[1], uvs[2], uvs[3], uvs[0]]
        quads.append({"pts": pts, "n": n, "tex": tref, "uvs": uvs, "tint": (1.0, 1.0, 1.0, 1.0)})
    return quads


def load_block_model(name):
    data = json.loads((ASSETS / f"models/block/{name}.json").read_text(encoding="utf-8"))
    tmap = data.get("textures", {})
    quads = []
    for el in data.get("elements", []):
        quads.extend(box_faces_block(el["from"], el["to"], el["faces"], tmap, el.get("rotation")))
    return quads


def load_item_model(name):
    data = json.loads((ASSETS / f"models/item/{name}.json").read_text(encoding="utf-8"))
    tmap = data.get("textures", {})
    quads = []
    for el in data.get("elements", []):
        quads.extend(box_faces_block(el["from"], el["to"], el["faces"], tmap, el.get("rotation")))
    return quads


def load_geo_model(rig_name, tex_rel, bone_tints=None, bone_rot_y=None, include_bones=None, bone_pos=None):
    bone_tints = bone_tints or {}
    bone_rot_y = bone_rot_y or {}
    bone_pos = bone_pos or {}
    data = json.loads((ASSETS / f"geo/{rig_name}.geo.json").read_text(encoding="utf-8"))
    geom = data["minecraft:geometry"][0]
    tw = float(geom["description"]["texture_width"])
    th = float(geom["description"]["texture_height"])
    bones = {b["name"]: b for b in geom["bones"]}

    def apply_hierarchy(bname, pts):
        b = bones[bname]
        px, py, pz = b.get("pivot", [0, 0, 0])
        pivot = np.array([-px, py, pz], dtype=np.float32)
        rx, ry, rz = b.get("rotation", [0, 0, 0])
        R = euler_zyx(-rx, -ry + bone_rot_y.get(bname, 0.0), rz)
        dp = np.array(bone_pos.get(bname, (0.0, 0.0, 0.0)), dtype=np.float32)
        pts = [(R @ (p - pivot)) + pivot + dp for p in pts]
        if b.get("parent"):
            pts = apply_hierarchy(b["parent"], pts)
        return pts

    def apply_hierarchy_nrm(bname, n):
        b = bones[bname]
        rx, ry, rz = b.get("rotation", [0, 0, 0])
        R = euler_zyx(-rx, -ry + bone_rot_y.get(bname, 0.0), rz)
        n = R @ n
        if b.get("parent"):
            n = apply_hierarchy_nrm(b["parent"], n)
        return n

    quads = []
    for bname, b in bones.items():
        if include_bones is not None and bname not in include_bones:
            continue
        tint = bone_tints.get(bname, (1.0, 1.0, 1.0, 1.0))
        for cube in b.get("cubes", []):
            ox, oy, oz = cube["origin"]
            sx, sy, sz = cube["size"]
            # Undo Bedrock X mirror: [-(ox+sx), oy, oz] .. [-ox, oy+sy, oz+sz]
            x0, y0, z0 = -(ox + sx), oy, oz
            x1, y1, z1 = -ox, oy + sy, oz + sz
            c_rot = None
            if "rotation" in cube:
                crx, cry, crz = cube["rotation"]
                cpx, cpy, cpz = cube["pivot"]
                Rc = euler_zyx(-crx, -cry, crz)
                cp = np.array([-cpx, cpy, cpz], dtype=np.float32)
                c_rot = (Rc, cp)

            corners = {
                "000": np.array([x0, y0, z0], dtype=np.float32),
                "100": np.array([x1, y0, z0], dtype=np.float32),
                "110": np.array([x1, y1, z0], dtype=np.float32),
                "010": np.array([x0, y1, z0], dtype=np.float32),
                "001": np.array([x0, y0, z1], dtype=np.float32),
                "101": np.array([x1, y0, z1], dtype=np.float32),
                "111": np.array([x1, y1, z1], dtype=np.float32),
                "011": np.array([x0, y1, z1], dtype=np.float32),
            }
            spec = {
                "north": (["110", "010", "000", "100"], (0, 0, -1)),
                "south": (["011", "111", "101", "001"], (0, 0, 1)),
                "west":  (["010", "011", "001", "000"], (-1, 0, 0)),
                "east":  (["111", "110", "100", "101"], (1, 0, 0)),
                "up":    (["010", "110", "111", "011"], (0, 1, 0)),
                "down":  (["001", "101", "100", "000"], (0, -1, 0)),
            }
            for fname, fuv in cube["uv"].items():
                keys, nrm = spec[fname]
                pts = [corners[k] for k in keys]
                n = np.array(nrm, dtype=np.float32)
                if c_rot:
                    Rc, cp = c_rot
                    pts = [(Rc @ (p - cp)) + cp for p in pts]
                    n = Rc @ n
                pts = apply_hierarchy(bname, pts)
                n = apply_hierarchy_nrm(bname, n)
                u0 = float(fuv["uv"][0]) / tw
                v0 = float(fuv["uv"][1]) / th
                u1 = u0 + float(fuv["uv_size"][0]) / tw
                v1 = v0 + float(fuv["uv_size"][1]) / th
                uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
                quads.append({"pts": pts, "n": n, "tex": tex_rel, "uvs": uvs, "tint": tint})
    return quads


def make_box_uv(x0, y0, z0, x1, y1, z1, tex_rel, tw, th, tx0, ty0, tx1, ty1, tint=(1, 1, 1, 1), rot=None):
    u0, v0, u1, v1 = tx0 / tw, ty0 / th, tx1 / tw, ty1 / th
    c = {
        "000": np.array([x0, y0, z0], dtype=np.float32), "100": np.array([x1, y0, z0], dtype=np.float32),
        "110": np.array([x1, y1, z0], dtype=np.float32), "010": np.array([x0, y1, z0], dtype=np.float32),
        "001": np.array([x0, y0, z1], dtype=np.float32), "101": np.array([x1, y0, z1], dtype=np.float32),
        "111": np.array([x1, y1, z1], dtype=np.float32), "011": np.array([x0, y1, z1], dtype=np.float32),
    }
    spec = [
        (["110", "010", "000", "100"], (0, 0, -1)),
        (["011", "111", "101", "001"], (0, 0, 1)),
        (["010", "011", "001", "000"], (-1, 0, 0)),
        (["111", "110", "100", "101"], (1, 0, 0)),
        (["010", "110", "111", "011"], (0, 1, 0)),
        (["001", "101", "100", "000"], (0, -1, 0)),
    ]
    quads = []
    for keys, nrm in spec:
        pts = [c[k] for k in keys]
        n = np.array(nrm, dtype=np.float32)
        if rot:
            R, cp = rot
            pts = [(R @ (p - cp)) + cp for p in pts]
            n = R @ n
        quads.append({"pts": pts, "n": n, "tex": tex_rel, "uvs": [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], "tint": tint})
    return quads


def make_rod_uv(a, b, thickness, tex_rel, tw, th, tx0, ty0, tx1, ty1, tint=(1, 1, 1, 1)):
    a = np.array(a, dtype=np.float32)
    b = np.array(b, dtype=np.float32)
    d = b - a
    length = np.linalg.norm(d)
    if length < 1e-4:
        return []
    d = d / length
    up_ref = np.array([0, 1, 0], dtype=np.float32) if abs(d[1]) < 0.9 else np.array([1, 0, 0], dtype=np.float32)
    side = np.cross(up_ref, d)
    side /= np.linalg.norm(side)
    up = np.cross(d, side)
    up /= np.linalg.norm(up)
    h = thickness * 0.5
    corners = []
    for end in (a, b):
        for sx, sy in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
            corners.append(end + side * (sx * h) + up * (sy * h))
    u0, v0, u1, v1 = tx0 / tw, ty0 / th, tx1 / tw, ty1 / th
    quads = []
    for i in range(4):
        j = (i + 1) % 4
        pts = [corners[i], corners[j], corners[4 + j], corners[4 + i]]
        n = np.cross(pts[1] - pts[0], d)
        n /= max(1e-6, np.linalg.norm(n))
        quads.append({"pts": pts, "n": n, "tex": tex_rel, "uvs": [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], "tint": tint})
    quads.append({"pts": [corners[3], corners[2], corners[1], corners[0]], "n": -d, "tex": tex_rel, "uvs": [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], "tint": tint})
    quads.append({"pts": [corners[4], corners[5], corners[6], corners[7]], "n": d, "tex": tex_rel, "uvs": [(u0, v0), (u1, v0), (u1, v1), (u0, v1)], "tint": tint})
    return quads


def make_disc(cx, cy, cz, radius, tex_rel, tw, th, tx0, ty0, tx1, ty1, tint=(1, 1, 1, 1), inner=0.0, segs=24):
    quads = []
    u0, v0, u1, v1 = tx0 / tw, ty0 / th, tx1 / tw, ty1 / th
    for i in range(segs):
        a0 = 2 * math.pi * i / segs
        a1 = 2 * math.pi * (i + 1) / segs
        i0 = np.array([cx + math.cos(a0) * inner, cy, cz + math.sin(a0) * inner], dtype=np.float32)
        i1 = np.array([cx + math.cos(a1) * inner, cy, cz + math.sin(a1) * inner], dtype=np.float32)
        o0 = np.array([cx + math.cos(a0) * radius, cy, cz + math.sin(a0) * radius], dtype=np.float32)
        o1 = np.array([cx + math.cos(a1) * radius, cy, cz + math.sin(a1) * radius], dtype=np.float32)
        pts = [i0, i1, o1, o0]
        uvs = []
        for p in pts:
            fu = 0.5 + (p[0] - cx) / (2 * radius)
            fv = 0.5 + (p[2] - cz) / (2 * radius)
            uvs.append((u0 + fu * (u1 - u0), v0 + fv * (v1 - v0)))
        quads.append({"pts": pts, "n": np.array([0, 1, 0], dtype=np.float32), "tex": tex_rel, "uvs": uvs, "tint": tint})
    return quads


def make_cylinder_uv(cx, cz, r0, r1, y0, y1, segs, tex_rel, tw, th, tx0, ty0, tx1, ty1, tint=(1, 1, 1, 1)):
    quads = []
    u0, v0, u1, v1 = tx0 / tw, ty0 / th, tx1 / tw, ty1 / th
    for i in range(segs):
        a0 = 2 * math.pi * i / segs
        a1 = 2 * math.pi * (i + 1) / segs
        b0 = np.array([cx + math.cos(a0) * r0, y0, cz + math.sin(a0) * r0], dtype=np.float32)
        b1 = np.array([cx + math.cos(a1) * r0, y0, cz + math.sin(a1) * r0], dtype=np.float32)
        t0 = np.array([cx + math.cos(a0) * r1, y1, cz + math.sin(a0) * r1], dtype=np.float32)
        t1 = np.array([cx + math.cos(a1) * r1, y1, cz + math.sin(a1) * r1], dtype=np.float32)
        n = np.array([math.cos((a0 + a1) * 0.5), 0.1, math.sin((a0 + a1) * 0.5)], dtype=np.float32)
        n /= np.linalg.norm(n)
        su0 = u0 + (i / segs) * (u1 - u0)
        su1 = u0 + ((i + 1) / segs) * (u1 - u0)
        quads.append({"pts": [b1, b0, t0, t1], "n": n, "tex": tex_rel, "uvs": [(su1, v1), (su0, v1), (su0, v0), (su1, v0)], "tint": tint})
    return quads


def make_gem_poly(cx, cy, cz, radius, body_rgb, stage="cut", sparkle=0.8):
    """Simple crisp gem octahedron/brilliant polyhedron for V1 state showcase."""
    quads = []
    r, g, b = [c / 255.0 for c in body_rgb]
    if stage == "rough":
        # Rough matte stone
        pts_top = [np.array([cx + math.cos(a) * radius * 0.9, cy + 0.15, cz + math.sin(a) * radius * 0.9], dtype=np.float32)
                   for a in (0.1, 1.3, 2.5, 3.8, 5.1)]
        apex = np.array([cx - 0.1, cy + radius * 0.85, cz + 0.05], dtype=np.float32)
        base = np.array([cx + 0.05, cy - radius * 0.7, cz - 0.05], dtype=np.float32)
        tint_r = (0.45 * r + 0.25, 0.45 * g + 0.23, 0.45 * b + 0.22, 1.0)
        for i in range(len(pts_top)):
            p0, p1 = pts_top[i], pts_top[(i + 1) % len(pts_top)]
            n = np.cross(p1 - p0, apex - p0)
            n /= max(1e-6, np.linalg.norm(n))
            quads.append({"pts": [p0, p1, apex, apex], "n": n, "tex": "block/jewelry_common",
                          "uvs": [(29.5 / 32, 29.5 / 32)] * 4, "tint": tint_r})
            nb = np.cross(p0 - p1, base - p1)
            nb /= max(1e-6, np.linalg.norm(nb))
            quads.append({"pts": [p1, p0, base, base], "n": nb, "tex": "block/jewelry_common",
                          "uvs": [(29.5 / 32, 29.5 / 32)] * 4, "tint": (tint_r[0] * 0.78, tint_r[1] * 0.78, tint_r[2] * 0.78, 1.0)})
        return quads

    # Brilliant/faceted stone
    facets = 8
    girdle = [np.array([cx + math.cos(2 * math.pi * i / facets) * radius, cy,
                        cz + math.sin(2 * math.pi * i / facets) * radius], dtype=np.float32) for i in range(facets)]
    table = [np.array([cx + math.cos(2 * math.pi * i / facets) * radius * 0.56, cy + radius * 0.48,
                       cz + math.sin(2 * math.pi * i / facets) * radius * 0.56], dtype=np.float32) for i in range(facets)]
    culet = np.array([cx, cy - radius * 0.85, cz], dtype=np.float32)
    light_dir = np.array([-0.45, 0.78, -0.43], dtype=np.float32)
    light_dir /= np.linalg.norm(light_dir)

    # Table face
    t_tint = (min(1.0, r + 0.25 + 0.25 * sparkle), min(1.0, g + 0.25 + 0.25 * sparkle), min(1.0, b + 0.25 + 0.25 * sparkle), 1.0)
    for i in range(1, facets - 1):
        quads.append({"pts": [table[0], table[i], table[i + 1], table[i + 1]], "n": np.array([0, 1, 0], dtype=np.float32),
                      "tex": "block/jewelry_common", "uvs": [(29.5 / 32, 29.5 / 32)] * 4, "tint": t_tint})
    for i in range(facets):
        j = (i + 1) % facets
        n = np.cross(girdle[j] - girdle[i], table[j] - girdle[i])
        n /= max(1e-6, np.linalg.norm(n))
        is_rough = (stage == "mid" and i >= facets // 2)
        if is_rough:
            fc = (0.45 * r + 0.22, 0.45 * g + 0.21, 0.45 * b + 0.20, 1.0)
        else:
            spec = max(0.0, float(np.dot(n, light_dir))) ** 2 * (0.25 + 0.55 * sparkle)
            fc = (min(1.0, r * 0.85 + spec), min(1.0, g * 0.85 + spec), min(1.0, b * 0.85 + spec), 1.0)
        quads.append({"pts": [girdle[i], girdle[j], table[j], table[i]], "n": n,
                      "tex": "block/jewelry_common", "uvs": [(29.5 / 32, 29.5 / 32)] * 4, "tint": fc})
        npav = np.cross(girdle[i] - girdle[j], culet - girdle[j])
        npav /= max(1e-6, np.linalg.norm(npav))
        quads.append({"pts": [girdle[j], girdle[i], culet, culet], "n": npav,
                      "tex": "block/jewelry_common", "uvs": [(29.5 / 32, 29.5 / 32)] * 4, "tint": (r * 0.65, g * 0.65, b * 0.65, 1.0)})
    return quads


def render_scene(quads, width, height, eye, target, fov=45.0, bg=(36, 32, 42, 255), silhouette=False):
    eye = np.array(eye, dtype=np.float32)
    target = np.array(target, dtype=np.float32)
    fwd = target - eye
    fwd /= np.linalg.norm(fwd)
    world_up = np.array([0, 1, 0], dtype=np.float32)
    if abs(float(np.dot(fwd, world_up))) > 0.99:
        world_up = np.array([0, 0, 1], dtype=np.float32)
    right = np.cross(fwd, world_up)
    right /= np.linalg.norm(right)
    up = np.cross(right, fwd)

    f = (height * 0.5) / math.tan(math.radians(fov * 0.5))
    cx, cy = width * 0.5, height * 0.5

    color_buf = np.zeros((height, width, 4), dtype=np.float32)
    color_buf[:, :] = np.array(bg, dtype=np.float32) / 255.0
    z_buf = np.full((height, width), np.inf, dtype=np.float32)

    tex_cache = {}

    def get_tex(name):
        if name not in tex_cache:
            tex_cache[name] = load_tex(name).astype(np.float32) / 255.0
        return tex_cache[name]

    light_dir = np.array([-0.45, 0.78, -0.43], dtype=np.float32)
    light_dir /= np.linalg.norm(light_dir)

    def project(p):
        d = p - eye
        vx = float(np.dot(d, right))
        vy = float(np.dot(d, up))
        vz = float(np.dot(d, fwd))
        if vz <= 0.05:
            return None
        sx = cx + (vx / vz) * f
        sy = cy - (vy / vz) * f
        return (sx, sy, vz)

    opaque_tris = []
    trans_tris = []
    for q in quads:
        pts = q["pts"]
        uvs = q["uvs"]
        tex = get_tex(q["tex"])
        # Crop animated wheel_water strip to frame 0
        if q["tex"] == "block/wheel_water" and tex.shape[0] > tex.shape[1]:
            tex = tex[:tex.shape[1], :, :]
        tint = q["tint"]
        n = q["n"]
        # Directional face shade (emissive particles bypass shade)
        nlen = np.linalg.norm(n)
        if q["tex"].startswith("particle/"):
            shade = 1.0
        else:
            nl = max(0.0, float(np.dot(n / max(1e-6, nlen), light_dir)))
            shade = 0.62 + 0.38 * nl
        tris = [(0, 1, 2), (0, 2, 3)]
        for i0, i1, i2 in tris:
            p0, p1, p2 = project(pts[i0]), project(pts[i1]), project(pts[i2])
            if p0 is None or p1 is None or p2 is None:
                continue
            item = (p0, p1, p2, uvs[i0], uvs[i1], uvs[i2], tex, tint, shade)
            if tint[3] < 0.99 or q["tex"] in ("block/wheel_water", "block/fx_shadow") or q["tex"].startswith("particle/"):
                trans_tris.append(item)
            else:
                opaque_tris.append(item)

    def raster_tri(item, blend=False):
        p0, p1, p2, uv0, uv1, uv2, tex, tint, shade = item
        x0, y0, z0 = p0
        x1, y1, z1 = p1
        x2, y2, z2 = p2
        minx = max(0, int(math.floor(min(x0, x1, x2))))
        maxx = min(width - 1, int(math.ceil(max(x0, x1, x2))))
        miny = max(0, int(math.floor(min(y0, y1, y2))))
        maxy = min(height - 1, int(math.ceil(max(y0, y1, y2))))
        if minx > maxx or miny > maxy:
            return
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if abs(area) < 1e-4:
            return
        xs = np.arange(minx, maxx + 1, dtype=np.float32) + 0.5
        ys = np.arange(miny, maxy + 1, dtype=np.float32) + 0.5
        gx, gy = np.meshgrid(xs, ys)
        w0 = ((x1 - gx) * (y2 - gy) - (y1 - gy) * (x2 - gx)) / area
        w1 = ((x2 - gx) * (y0 - gy) - (y2 - gy) * (x0 - gx)) / area
        w2 = 1.0 - w0 - w1
        mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not np.any(mask):
            return
        # Perspective-correct depth & UV
        invz = w0 / z0 + w1 / z1 + w2 / z2
        z = 1.0 / np.maximum(1e-5, invz)
        z_ok = mask & (z < z_buf[miny:maxy + 1, minx:maxx + 1])
        if not np.any(z_ok):
            return

        if silhouette:
            if not blend:
                z_buf[miny:maxy + 1, minx:maxx + 1][z_ok] = z[z_ok]
                color_buf[miny:maxy + 1, minx:maxx + 1][z_ok] = np.array([0.04, 0.03, 0.05, 1.0], dtype=np.float32)
            return

        u = (w0 * (uv0[0] / z0) + w1 * (uv1[0] / z1) + w2 * (uv2[0] / z2)) * z
        v = (w0 * (uv0[1] / z0) + w1 * (uv1[1] / z1) + w2 * (uv2[1] / z2)) * z
        th, tw = tex.shape[:2]
        tx = np.clip((u * tw).astype(np.int32), 0, tw - 1)
        ty = np.clip((v * th).astype(np.int32), 0, th - 1)
        sampled = tex[ty[z_ok], tx[z_ok]]
        alpha = sampled[:, 3] * tint[3]
        keep = alpha > 0.02
        if not np.any(keep):
            return

        rgb = sampled[keep, :3] * np.array(tint[:3], dtype=np.float32) * shade
        rgb = np.clip(rgb, 0.0, 1.0)
        sub_y, sub_x = np.where(z_ok)
        sub_y = sub_y[keep] + miny
        sub_x = sub_x[keep] + minx
        if blend:
            a = alpha[keep, None]
            dst = color_buf[sub_y, sub_x, :3]
            color_buf[sub_y, sub_x, :3] = dst * (1.0 - a) + rgb * a
        else:
            z_buf[sub_y, sub_x] = z[z_ok][keep]
            color_buf[sub_y, sub_x, :3] = rgb
            color_buf[sub_y, sub_x, 3] = 1.0

    for tri in opaque_tris:
        raster_tri(tri, blend=False)
    trans_tris.sort(key=lambda t: -(t[0][2] + t[1][2] + t[2][2]))
    for tri in trans_tris:
        raster_tri(tri, blend=True)

    out = np.clip(color_buf * 255.0, 0, 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def make_billboard(center, half_size, tex_rel, eye, tint=(1, 1, 1, 1)):
    c = np.array(center, dtype=np.float32)
    fwd = np.array(eye, dtype=np.float32) - c
    fwd /= max(1e-6, np.linalg.norm(fwd))
    up_ref = np.array([0, 1, 0], dtype=np.float32)
    right = np.cross(up_ref, fwd)
    right /= max(1e-6, np.linalg.norm(right))
    up = np.cross(fwd, right)
    p0 = c - right * half_size - up * half_size
    p1 = c + right * half_size - up * half_size
    p2 = c + right * half_size + up * half_size
    p3 = c - right * half_size + up * half_size
    return [{"pts": [p0, p1, p2, p3], "n": fwd, "tex": tex_rel, "uvs": [(0, 1), (1, 1), (1, 0), (0, 0)], "tint": tint}]


def wheel_procedural_quads(lap_tint=(0.80, 0.73, 0.56), wet=False, gem_stage=None, lever_pull=0.0, glint=False, eye=(4.0, 25.5, -8.5)):
    quads = []
    # Animated coolant water inside basin (y=11.28, radius 4.42)
    quads.extend(make_disc(9.0, 11.28, 8.5, 4.42, "block/wheel_water", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, 0.85)))
    # Wet grinding track on lap
    if wet:
        quads.extend(make_disc(9.0, 12.322, 8.5, 3.0, "block/jewelry_common", 32, 32, 29, 29, 31, 31,
                               inner=1.9, tint=(lap_tint[0] * 0.68, lap_tint[1] * 0.68, lap_tint[2] * 0.68, 0.7)))
        quads.extend(make_disc(9.0, 12.328, 8.5, 2.65, "block/jewelry_common", 32, 32, 29, 29, 31, 31,
                               inner=2.25, tint=(0.90, 0.97, 0.98, 0.35)))
    # Ceramic water cup at CUP=(2.0, 12.4, 2.0)
    quads.extend(make_cylinder_uv(2.0, 2.0, 1.3, 1.45, 11.0, 12.5, 16, "block/jewelry_common", 32, 32, 0, 2, 12, 8))
    quads.extend(make_cylinder_uv(2.0, 2.0, 1.43, 1.47, 12.5, 12.72, 16, "block/jewelry_common", 32, 32, 0, 0, 12, 2))
    quads.extend(make_disc(2.0, 12.35, 2.0, 1.3, "block/wheel_water", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, 0.85)))
    # Slate specimen dish at RACK=(14.0, 12.4, 1.6)
    quads.extend(make_box_uv(11.4, 11.0, 0.7, 16.0, 11.9, 2.5, "block/jewelry_common", 32, 32, 20, 0, 28, 4))
    # Antique brass loupe at LOUPE=(1.3, 14.6, 5.4) rotated 70 deg Z
    quads.extend(make_box_uv(1.16, 11.0, 5.26, 1.44, 14.15, 5.54, "block/station_lapidary_wheel", 128, 64, 80, 0, 82, 2))
    rz = rot_matrix("z", 70.0)
    lp = np.array([1.3, 14.6, 5.4], dtype=np.float32)
    for lq in make_cylinder_uv(1.3, 5.4, 0.56, 0.56, 14.46, 14.74, 14, "block/station_lapidary_wheel", 128, 64, 48, 32, 56, 40):
        lq["pts"] = [(rz @ (p - lp)) + lp for p in lq["pts"]]
        lq["n"] = rz @ lq["n"]
        quads.append(lq)

    # Quill arm, dop, wax seat, brass index collar & walnut handle
    contact = (8.2, 12.3 if gem_stage in ("emery_wet", "diamond_wet", "mid") else 14.8, 6.2)
    centre = (contact[0], contact[1] + (0.75 if gem_stage else 0.3), contact[2])
    dop_dir = np.array([-0.48, 0.77, 0.42], dtype=np.float32)
    dop_dir /= np.linalg.norm(dop_dir)
    dop_base = np.array(centre, dtype=np.float32) + dop_dir * 0.55
    dop_top = dop_base + dop_dir * 2.7
    handle_end = dop_top + np.array([-1.7, 0.5, -1.7], dtype=np.float32)
    # Contact shadow on lap
    if gem_stage is not None:
        s_alpha = 0.72 if contact[1] < 12.5 else 0.32
        quads.extend(make_disc(contact[0], 12.325, contact[2], 0.95, "block/fx_shadow", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, s_alpha)))
    # Steel arm + dop
    quads.extend(make_rod_uv((1.8, 17.2, 11.3), dop_top + np.array([0, 0.2, 0]), 0.44, "block/station_lapidary_wheel", 128, 64, 56, 32, 68, 40))
    quads.extend(make_rod_uv(dop_base, dop_top, 0.24, "block/jewelry_common", 32, 32, 22, 8, 32, 12))
    # Wax seat + brass collar + ferrule + walnut handle
    quads.extend(make_rod_uv(dop_base - dop_dir * 0.06, dop_base + dop_dir * 0.18, 0.36, "block/jewelry_common", 32, 32, 0, 12, 6, 16))
    collar = dop_base * 0.4 + dop_top * 0.6
    quads.extend(make_cylinder_uv(float(collar[0]), float(collar[2]), 0.42, 0.42, float(collar[1]) - 0.20, float(collar[1]) + 0.20,
                                  14, "block/jewelry_common", 32, 32, 12, 8, 20, 12))
    ferrule_end = dop_top * 0.78 + handle_end * 0.22
    quads.extend(make_rod_uv(dop_top, ferrule_end, 0.38, "block/jewelry_common", 32, 32, 6, 12, 12, 16))
    quads.extend(make_rod_uv(ferrule_end, handle_end, 0.42, "block/station_lapidary_wheel", 128, 64, 68, 32, 80, 40))
    # Mounted gem
    if gem_stage == "rough":
        quads.extend(make_gem_poly(*centre, 0.95, (195, 42, 68), stage="rough", sparkle=0.1))
    elif gem_stage == "mid":
        quads.extend(make_gem_poly(*centre, 0.92, (195, 42, 68), stage="mid", sparkle=0.55))
    elif gem_stage == "polish":
        quads.extend(make_gem_poly(*centre, 0.9, (195, 42, 68), stage="cut", sparkle=0.95))
    elif gem_stage == "finished":
        quads.extend(make_gem_poly(*centre, 0.9, (52, 118, 205), stage="cut", sparkle=1.0))

    if wet:
        for dx, dy, dz in ((-1.1, 0.45, -0.5), (-1.5, 0.85, -0.8), (-0.7, 0.65, -1.0)):
            quads.extend(make_billboard((contact[0] + dx, contact[1] + dy, contact[2] + dz), 0.28,
                                        "particle/water_mist_1", eye, tint=(1.0, 1.0, 1.0, 0.85)))
    if glint:
        quads.extend(make_billboard((centre[0] - 0.1, centre[1] + 1.0, centre[2] - 0.1), 0.55,
                                    "particle/gem_sparkle_2", eye, tint=(1.0, 0.98, 0.85, 0.95)))
    return quads


def render_v1():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font_h = load_font(18)
    font_b = load_font(13)

    static_quads = load_block_model("lapidary_wheel")
    sand_tint = (0xCD / 255.0, 0xBB / 255.0, 0x90 / 255.0, 1.0)
    emery_tint = (0x8F / 255.0, 0x7E / 255.0, 0x76 / 255.0, 1.0)
    diamond_tint = (0xCF / 255.0, 0xDC / 255.0, 0xE8 / 255.0, 1.0)

    # 1. Silhouettes (M1: Front + 45 deg elevated)
    base_quads = static_quads + load_geo_model("lapidary_wheel", "block/station_lapidary_wheel", {"lap": sand_tint}) + wheel_procedural_quads()
    s_front = render_scene(base_quads, 380, 380, (8.0, 10.5, -24.0), (8.0, 9.5, 8.0), fov=42, bg=(242, 238, 228, 255), silhouette=True)
    s_45 = render_scene(base_quads, 380, 380, (-14.0, 26.0, -14.0), (8.0, 9.5, 8.0), fov=42, bg=(242, 238, 228, 255), silhouette=True)
    sil = Image.new("RGBA", (800, 440), (242, 238, 228, 255))
    sil.alpha_composite(s_front, (20, 48))
    sil.alpha_composite(s_45, (400, 48))
    sd = ImageDraw.Draw(sil)
    sd.text((20, 16), "V1 Lapidary Wheel — Pure Black Silhouettes (M1)", font=font_h, fill=(23, 19, 26, 255))
    sd.text((160, 412), "Front Orthographic-Like", font=font_b, fill=(46, 28, 22, 255))
    sd.text((540, 412), "45-Degree Elevated", font=font_b, fill=(46, 28, 22, 255))
    sil.save(OUT_DIR / "v1_lapidary_wheel_silhouettes.png")

    # 2. 4-Angle Textured Turnaround
    angles = [
        ("Front-Right 3/4", (-13.0, 22.0, -13.0)),
        ("Front-Left 3/4", (29.0, 22.0, -13.0)),
        ("Rear-Right 3/4", (-13.0, 22.0, 29.0)),
        ("Top-Down Overview", (8.0, 34.0, -4.0)),
    ]
    ang_sheet = Image.new("RGBA", (800, 820), (34, 30, 38, 255))
    ad = ImageDraw.Draw(ang_sheet)
    ad.text((20, 14), "V1 Lapidary Wheel — Four-Angle Textured Turnaround", font=font_h, fill=(246, 239, 216, 255))
    for i, (lbl, eye) in enumerate(angles):
        ang_quads = static_quads + load_geo_model("lapidary_wheel", "block/station_lapidary_wheel", {"lap": emery_tint}) + wheel_procedural_quads(emery_tint[:3], wet=False, gem_stage="mid", eye=eye)
        r = render_scene(ang_quads, 370, 360, eye, (8.0, 9.8, 8.0), fov=45, bg=(42, 38, 48, 255))
        x = 20 + (i % 2) * 390
        y = 50 + (i // 2) * 380
        ang_sheet.alpha_composite(r, (x, y))
        ad.text((x + 8, y + 8), lbl, font=font_b, fill=(251, 233, 160, 255))
    ang_sheet.save(OUT_DIR / "v1_lapidary_wheel_angles.png")

    # 3. 8 Named States Grid (Section 6.1)
    states = [
        ("1. Empty Frame (Sandstone)", sand_tint, False, None, 0.0, False, 0.0),
        ("2. Emery Lap Seated (Dry)", emery_tint, False, None, 0.0, False, 0.0),
        ("3. Emery Lap Running (Wet)", emery_tint, True, None, 0.0, False, 45.0),
        ("4. Diamond Lap Running (Wet)", diamond_tint, True, None, 0.0, False, 90.0),
        ("5. Rough Gem Dopped", emery_tint, False, "rough", 0.0, False, 20.0),
        ("6. Mid-Faceting (Wet Cut)", emery_tint, True, "mid", 0.0, False, 135.0),
        ("7. Polishing (Diamond Glint)", diamond_tint, True, "polish", 0.0, True, 180.0),
        ("8. Cut Gem Finished", diamond_tint, False, "finished", 0.0, True, 210.0),
    ]
    st_sheet = Image.new("RGBA", (1240, 680), (31, 27, 36, 255))
    std = ImageDraw.Draw(st_sheet)
    std.text((20, 14), "V1 Lapidary Wheel — Required Section 6.1 Craft States", font=font_h, fill=(246, 239, 216, 255))
    for i, (lbl, ltint, wet, gstage, lpull, gl, rot_y) in enumerate(states):
        q = static_quads + load_geo_model("lapidary_wheel", "block/station_lapidary_wheel", {"lap": ltint}, {"lap": rot_y})
        q += wheel_procedural_quads(ltint[:3], wet=wet, gem_stage=gstage, lever_pull=lpull, glint=gl)
        img = render_scene(q, 290, 290, (4.0, 25.5, -8.5), (8.2, 12.6, 7.2), fov=46, bg=(42, 38, 48, 255))
        x = 20 + (i % 4) * 302
        y = 50 + (i // 4) * 310
        st_sheet.alpha_composite(img, (x, y))
        std.text((x + 8, y + 8), lbl, font=font_b, fill=(251, 233, 160, 255))
    st_sheet.save(OUT_DIR / "v1_lapidary_wheel_states.png")

    # 4. Texture Sheet Preview (4x zoom)
    prev = Image.new("RGBA", (820, 420), (31, 27, 36, 255))
    pd = ImageDraw.Draw(prev)
    pd.text((20, 12), "V0/V1 Texture Sheets & Particle Sprites (4x Nearest)", font=font_h, fill=(246, 239, 216, 255))
    sw = Image.open(TEX / "block/station_lapidary_wheel.png").convert("RGBA")
    prev.alpha_composite(sw.resize((512, 256), Image.NEAREST), (20, 44))
    pd.text((20, 304), "station_lapidary_wheel.png (128x64)", font=font_b, fill=(232, 219, 184, 255))

    sc = Image.open(TEX / "block/jewelry_common.png").convert("RGBA")
    prev.alpha_composite(sc.resize((128, 128), Image.NEAREST), (552, 44))
    pd.text((552, 176), "jewelry_common (32x32)", font=font_b, fill=(232, 219, 184, 255))

    sh = Image.open(TEX / "block/fx_shadow.png").convert("RGBA")
    bg_sh = Image.new("RGBA", (64, 64), (49, 88, 74, 255))
    bg_sh.alpha_composite(sh.resize((64, 64), Image.NEAREST))
    prev.alpha_composite(bg_sh, (700, 44))
    pd.text((700, 112), "fx_shadow", font=font_b, fill=(232, 219, 184, 255))

    wt = Image.open(TEX / "block/wheel_water.png").convert("RGBA")
    for f in range(4):
        crop = wt.crop((0, f * 16, 16, (f + 1) * 16)).resize((48, 48), Image.NEAREST)
        prev.alpha_composite(crop, (552 + f * 54, 206))
    pd.text((552, 258), "wheel_water.png (4 frames)", font=font_b, fill=(232, 219, 184, 255))

    for row, ptype in enumerate(("gem_dust", "gem_sparkle", "metal_spark", "water_mist")):
        for f in range(4):
            pim = Image.open(TEX / f"particle/{ptype}_{f}.png").convert("RGBA").resize((24, 24), Image.NEAREST)
            prev.alpha_composite(pim, (20 + row * 195 + f * 28, 344))
        pd.text((20 + row * 195, 374), ptype, font=font_b, fill=(232, 219, 184, 255))
    prev.save(OUT_DIR / "v1_sheet_preview.png")
    print("Rendered V1 review sheets to", OUT_DIR)


def xform_quads(quads, R=None, offset=(0.0, 0.0, 0.0), scale=1.0):
    off = np.array(offset, dtype=np.float32)
    out = []
    for q in quads:
        pts = [((R @ (p * scale)) if R is not None else p * scale) + off for p in q["pts"]]
        n = (R @ q["n"]) if R is not None else q["n"]
        out.append({**q, "pts": pts, "n": n})
    return out


def rot_between(u, v):
    u = np.array(u, dtype=np.float32)
    u /= max(1e-6, np.linalg.norm(u))
    v = np.array(v, dtype=np.float32)
    v /= max(1e-6, np.linalg.norm(v))
    c = float(np.dot(u, v))
    if c > 0.9999:
        return np.eye(3, dtype=np.float32)
    if c < -0.9999:
        return rot_matrix("y", 180.0)
    axis = np.cross(u, v)
    axis /= max(1e-6, np.linalg.norm(axis))
    ang = math.degrees(math.acos(max(-1.0, min(1.0, c))))
    K = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]], dtype=np.float32)
    r = math.radians(ang)
    return np.eye(3, dtype=np.float32) + math.sin(r) * K + (1.0 - math.cos(r)) * (K @ K)


def make_tool_quads(tool_name, at, back, open_amt=0.35, fine=False):
    tex = "block/bench_tools_fine_sheet" if (fine and tool_name == "pliers") else "block/bench_tools_sheet"
    if tool_name == "pliers":
        inc = {"pliers", "jaw_left", "jaw_right"}
        jaw = max(0.0, min(1.0, open_amt)) * 18.0 + 3.0
        brot = {"jaw_left": -jaw, "jaw_right": jaw}
    elif tool_name == "tweezers":
        inc = {"tweezers", "arm_left", "arm_right"}
        brot = {"arm_left": -4.0 - open_amt * 5.0, "arm_right": 4.0 + open_amt * 5.0}
    elif tool_name == "brush":
        inc = {"brush", "bristles"}
        brot = {}
    elif tool_name == "cloth":
        inc = {"cloth", "pad"}
        brot = {}
    else:
        inc = {tool_name}
        brot = {}
    raw = load_geo_model("bench_tools", tex, include_bones=inc, bone_rot_y=brot)
    R = np.eye(3, dtype=np.float32) if tool_name == "cloth" else rot_between((0, 0, 1), back)
    return xform_quads(raw, R=R, offset=at)


def make_ring_frame_quads(center=(8.0, 17.0, 7.6), scale=0.5, metal_rgb=(232, 195, 88), finish="raw",
                          prong_closure=0.0, targeted_prong=-1, has_stone=True, form="ring"):
    """Builds textured-ramp jewelry ring or circlet in scene space matching BenchPainter/FrameRenderer."""
    quads = []
    r, g, b = [c / 255.0 for c in metal_rgb]

    def metal_color(u, is_hi=False):
        ang = u * 2.0 * math.pi
        spec = max(0.0, 0.5 + 0.5 * (math.cos(ang) * 0.65 + math.sin(ang) * 0.76))
        if finish == "raw":
            return (r * 0.72 + 0.06, g * 0.72 + 0.06, b * 0.72 + 0.06, 1.0)
        if finish == "burnish":
            k = 0.25 + 0.25 * spec
            return (min(1.0, r + k * 0.35), min(1.0, g + k * 0.32), min(1.0, b + k * 0.25), 1.0)
        # polished
        glint = (spec * spec) * (0.28 if is_hi else 0.16)
        return (min(1.0, r * 0.95 + glint + 0.08), min(1.0, g * 0.92 + glint * 0.85 + 0.06), min(1.0, b * 0.82 + glint * 0.55 + 0.02), 1.0)

    cx, cy, cz = center
    segs = 24
    r_in, r_out, thick = (4.0, 4.8, 0.7) if form == "circlet" else (3.3, 4.4, 1.2)
    a0, a1 = (math.radians(18), math.radians(162)) if form == "circlet" else (0.0, 2.0 * math.pi)
    zf, zb = thick * 0.5, -thick * 0.5
    uv = [(29.5 / 32, 29.5 / 32)] * 4

    def p_scene(a, rad, z_loc):
        # BenchPainter.toScene: (-x*scale + cx, y*scale + cy, -z*scale + cz)
        return np.array([-math.cos(a) * rad * scale + cx, math.sin(a) * rad * scale + cy, -z_loc * scale + cz], dtype=np.float32)

    for i in range(segs):
        t0, t1 = i / segs, (i + 1) / segs
        aa0, aa1 = a0 + t0 * (a1 - a0), a0 + t1 * (a1 - a0)
        col = metal_color((t0 + t1) * 0.5, is_hi=True)
        # Front face (-z_loc flipped via toScene)
        p00, p01, p11, p10 = p_scene(aa0, r_in, zf), p_scene(aa0, r_out, zf), p_scene(aa1, r_out, zf), p_scene(aa1, r_in, zf)
        quads.append({"pts": [p00, p01, p11, p10], "n": np.array([0, 0, -1], dtype=np.float32), "tex": "block/jewelry_common", "uvs": uv, "tint": col})
        # Outer rim
        o0, o1, o2, o3 = p_scene(aa0, r_out, zb), p_scene(aa1, r_out, zb), p_scene(aa1, r_out, zf), p_scene(aa0, r_out, zf)
        quads.append({"pts": [o0, o1, o2, o3], "n": np.array([-math.cos(aa0), math.sin(aa0), 0], dtype=np.float32), "tex": "block/jewelry_common", "uvs": uv, "tint": col})

    # Socket gallery & 4 prongs at top of ring (piece frame y = 4.6) or 3 sockets on circlet
    sockets = [(0.0, 4.6, 1.5)] if form == "ring" else [(0.0, 4.3, 1.4), (-2.4, 3.6, 1.0), (2.4, 3.6, 1.0)]
    for si, (sx, sy, sr) in enumerate(sockets):
        for q in range(4):
            ang = math.pi / 4.0 + q * math.pi / 2.0
            ca, sa = math.cos(ang), math.sin(ang)
            base_p = np.array([-(sx + ca * (sr + 0.12)) * scale + cx, (sy + sa * (sr + 0.12)) * scale + cy, 0.45 * scale + cz], dtype=np.float32)
            knee_p = np.array([-(sx + ca * (sr + 0.2)) * scale + cx, (sy + sa * (sr + 0.2)) * scale + cy, -0.2 * scale + cz], dtype=np.float32)
            tip_r = (sr + 0.55) * (1.0 - prong_closure) + (sr - 0.16) * prong_closure
            tip_z = 0.85 * (1.0 - prong_closure) + 0.55 * prong_closure
            tip_p = np.array([-(sx + ca * tip_r) * scale + cx, (sy + sa * tip_r) * scale + cy, -tip_z * scale + cz], dtype=np.float32)
            pcol = (1.0, 0.93, 0.55, 1.0) if (si == 0 and q == targeted_prong) else metal_color(0.25)
            quads.extend(make_rod_uv(base_p, knee_p, 0.18, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=pcol))
            quads.extend(make_rod_uv(knee_p, tip_p, 0.16, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=pcol))
        if has_stone:
            gx, gy, gz = -sx * scale + cx, sy * scale + cy, -0.05 * scale + cz
            g_col = (198, 42, 72) if si == 0 else (65, 132, 215)
            gq = make_gem_poly(0, 0, 0, (sr / 1.05) * scale, g_col, stage="cut", sparkle=0.95 if finish == "polish" else 0.7)
            Rx = rot_matrix("x", 90.0)
            quads.extend(xform_quads(gq, R=Rx, offset=(gx, gy, gz)))
    return quads


def bench_procedural_quads(form="", finish="raw", prong_closure=0.0, targeted_prong=-1, has_stone=False,
                           drawer_open=0.0, active_tool=None, tool_at=None, fine_pliers=False,
                           quality_pips=0, sparkle=False, guide=False, tray_gems=True, sketch=True,
                           eye=(6.5, 27.0, -5.0)):
    quads = []
    # 1. Walnut stone tray (10.2, 14.0, 0.8) .. (15.4, 14.3, 4.4)
    quads.extend(make_box_uv(10.2, 14.0, 0.8, 15.4, 14.3, 4.4, "block/station_jewelers_bench", 128, 64, 48, 32, 64, 40))
    for i in range(8):
        tx = 14.6 - (i % 4) * 1.2
        tz = 1.6 + (i // 4) * 1.4
        quads.extend(make_box_uv(tx - 0.5, 14.25, tz - 0.5, tx + 0.5, 14.32, tz + 0.5,
                                 "block/station_jewelers_bench", 128, 64, 48, 40, 56, 44))
        if tray_gems and i in (0, 2, 5) and not (active_tool == "tweezers" and i == 0):
            quads.extend(make_disc(tx, 14.33, tz, 0.52, "block/fx_shadow", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, 0.36)))
            rgb = (198, 42, 72) if i == 0 else (58, 178, 102) if i == 2 else (65, 132, 215)
            quads.extend(make_gem_poly(tx, 14.85, tz, 0.48, rgb, stage="cut", sparkle=0.85))

    # 2. Supply jars (3x at x = 1.6 + i*1.35, z=1.9)
    for i in range(3):
        jx, jz = 1.6 + i * 1.35, 1.9
        quads.extend(make_cylinder_uv(jx, jz, 0.55, 0.55, 14.0, 15.3, 12, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=(0.9, 0.97, 0.98, 0.38)))
        quads.extend(make_cylinder_uv(jx, jz, 0.58, 0.58, 15.3, 15.55, 12, "block/station_jewelers_bench", 128, 64, 108, 32, 116, 36))

    # 3. Staging drawer + case (case z <= 6.2 to keep clearance from open vise jaw)
    dz = (1.0 - drawer_open) * 2.4
    quads.extend(make_box_uv(4.95, 14.0, 3.4, 5.15, 14.9, 6.2, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(9.85, 14.0, 3.4, 10.05, 14.9, 6.2, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.15, 14.0, 6.0, 9.85, 14.9, 6.2, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(4.95, 14.75, 3.4, 10.05, 14.9, 6.2, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.15, 14.0, 1.0 + dz, 9.85, 14.1, 3.6 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.15, 14.1, 1.2 + dz, 5.25, 14.55, 3.6 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(9.75, 14.1, 1.2 + dz, 9.85, 14.55, 3.6 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.25, 14.1, 3.5 + dz, 9.75, 14.55, 3.6 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(7.45, 14.1, 1.2 + dz, 7.55, 14.4, 3.5 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.15, 14.0, 1.0 + dz, 9.85, 14.72, 1.2 + dz, "block/station_jewelers_bench", 128, 64, 64, 32, 80, 44))
    quads.extend(make_box_uv(5.25, 14.1, 1.2 + dz, 7.45, 14.12, 3.5 + dz, "block/station_jewelers_bench", 128, 64, 80, 32, 88, 40))
    quads.extend(make_box_uv(7.55, 14.1, 1.2 + dz, 9.75, 14.12, 3.5 + dz, "block/station_jewelers_bench", 128, 64, 80, 32, 88, 40))
    hx, hy, hz = 7.5, 14.45, 0.92 + dz
    quads.extend(make_box_uv(hx - 0.55, hy - 0.09, hz - 0.1, hx + 0.55, hy + 0.09, hz + 0.1, "block/station_jewelers_bench", 128, 64, 88, 32, 92, 36))
    if drawer_open > 0.4:
        # Show a staged cut gem resting on the drawer's right baize compartment with settle shadow
        sx, sz = 8.6, 2.3 + dz
        quads.extend(make_disc(sx, 14.13, sz, 0.52, "block/fx_shadow", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, 0.35)))
        quads.extend(make_gem_poly(sx, 14.52, sz, 0.44, (198, 42, 72), stage="cut", sparkle=0.8))

    # 4. Work lamp (foot 14.6, 14.0 .. LAMP_HEAD 12.6, 19.6, 11.4)
    quads.extend(make_cylinder_uv(14.6, 14.0, 0.75, 0.75, 14.0, 14.25, 12, "block/station_jewelers_bench", 128, 64, 92, 32, 100, 38))
    quads.extend(make_rod_uv((14.6, 14.25, 14.0), (14.6, 20.2, 14.0), 0.24, "block/station_jewelers_bench", 128, 64, 92, 32, 100, 38))
    quads.extend(make_rod_uv((14.6, 20.2, 14.0), (12.6, 20.1, 11.4), 0.20, "block/station_jewelers_bench", 128, 64, 92, 32, 100, 38))
    quads.extend(make_cylinder_uv(12.6, 11.4, 0.65, 0.65, 19.6, 20.2, 12, "block/station_jewelers_bench", 128, 64, 100, 32, 108, 38))
    quads.extend(make_cylinder_uv(12.6, 11.4, 0.4, 0.4, 19.58, 19.6, 12, "block/station_jewelers_bench", 128, 64, 92, 38, 100, 44))

    # 5. Pliers dock + resting pliers (DOCK = 2.0, 14.2, 6.4)
    quads.extend(make_box_uv(0.8, 14.0, 4.8, 3.2, 14.15, 8.0, "block/station_jewelers_bench", 128, 64, 84, 44, 92, 52))
    if active_tool != "pliers":
        quads.extend(make_tool_quads("pliers", (2.0, 14.4, 6.4), (0, 0, 1), open_amt=0.3, fine=fine_pliers))

    # 6. Rack (3.0, 14.0, 12.6) .. (13.2, 14.4, 14.8) + 5 resting tools
    quads.extend(make_box_uv(3.0, 14.0, 12.6, 13.2, 14.4, 14.8, "block/station_jewelers_bench", 128, 64, 48, 44, 64, 48))
    rests = [("tweezers", (11.8, 14.6, 13.6)), ("pusher", (10.2, 14.6, 13.6)),
             ("burnisher", (8.6, 14.6, 13.6)), ("brush", (7.0, 14.6, 13.6)), ("cloth", (5.2, 14.4, 13.4))]
    for tname, pos in rests:
        if tname != "cloth":
            quads.extend(make_box_uv(pos[0] - 0.42, 14.405, 12.65, pos[0] + 0.42, 14.43, 14.7, "block/station_jewelers_bench", 128, 64, 48, 48, 56, 52))
            quads.extend(make_box_uv(pos[0] - 0.44, 14.4, 14.65, pos[0] + 0.44, 14.55, 14.78, "block/station_jewelers_bench", 128, 64, 56, 48, 64, 52))
        if tname == active_tool:
            continue
        if tname == "cloth":
            c_raw = load_geo_model("bench_tools", "block/bench_tools_sheet", include_bones={"cloth", "pad"})
            quads.extend(xform_quads(c_raw, R=rot_matrix("x", 90.0), offset=(pos[0], pos[1] + 0.02, pos[2])))
        else:
            quads.extend(make_tool_quads(tname, (pos[0], pos[1], pos[2] - 1.4), (0, 0, 1), open_amt=0.4))

    # 7. Folio (13.9, 14.3, 7.2) + Pouch (1.8, 14.5, 11.0)
    quads.extend(make_box_uv(12.4, 14.0, 5.2, 15.4, 14.5, 9.2, "block/station_jewelers_bench", 128, 64, 64, 44, 70, 50))
    if sketch:
        quads.extend(make_box_uv(12.55, 14.1, 5.35, 15.2, 14.52, 9.05, "block/station_jewelers_bench", 128, 64, 70, 44, 76, 52))
    quads.extend(make_box_uv(12.35, 14.15, 6.95, 12.6, 14.35, 7.45, "block/station_jewelers_bench", 128, 64, 64, 50, 69, 53))
    quads.extend(make_box_uv(0.9, 14.0, 10.3, 2.7, 15.1, 11.7, "block/station_jewelers_bench", 128, 64, 76, 44, 84, 50))
    quads.extend(make_box_uv(0.85, 15.1, 10.8, 2.75, 15.2, 11.2, "block/station_jewelers_bench", 128, 64, 76, 50, 84, 52))

    # 8. Quality pips beside tray
    pip_cols = [(0.52, 0.51, 0.54, 1.0), (0.71, 0.75, 0.79, 1.0), (0.91, 0.77, 0.35, 1.0), (0.72, 0.95, 1.0, 1.0)]
    for pi in range(quality_pips):
        px = 10.6 + pi * 0.45
        pcol = pip_cols[min(quality_pips - 1, 3)]
        quads.extend(make_box_uv(px, 14.02, 5.1, px + 0.28, 14.14, 5.38, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=pcol))

    # 9. Clamped piece + contact shadow
    if form:
        quads.extend(make_disc(8.0, 14.02, 7.6, 1.35, "block/fx_shadow", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, 0.28)))
        quads.extend(make_ring_frame_quads(center=(8.0, 17.0, 7.6), finish=finish, prong_closure=prong_closure,
                                          targeted_prong=targeted_prong, has_stone=has_stone, form=form))

    # 10. Active held tool + contact shadow + guide marks + sparkle
    if active_tool and tool_at:
        h = max(0.0, tool_at[1] - 14.05)
        sa = max(0.08, min(0.45, 0.42 - h * 0.055))
        quads.extend(make_disc(tool_at[0], 14.02, tool_at[2], 0.72 + h * 0.08, "block/fx_shadow", 16, 16, 0, 0, 16, 16, tint=(1, 1, 1, sa)))
        quads.extend(make_tool_quads(active_tool, tool_at, (-1.4, 1.1, -1.6), open_amt=0.35, fine=fine_pliers))
        if active_tool == "tweezers":
            quads.extend(make_gem_poly(tool_at[0], tool_at[1] - 0.35, tool_at[2], 0.48, (198, 42, 72), stage="cut", sparkle=0.9))
    if guide and tool_at:
        for dx, dy in ((0.85, 0), (-0.85, 0), (0, 0.85), (0, -0.85)):
            quads.extend(make_rod_uv((tool_at[0] + dx * 0.75, tool_at[1] + dy * 0.75, tool_at[2]),
                                     (tool_at[0] + dx * 1.1, tool_at[1] + dy * 1.1, tool_at[2]),
                                     0.08, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=(0.91, 0.77, 0.35, 0.9)))
    if sparkle:
        quads.extend(make_billboard((8.0, 19.3, 7.3), 0.55, "particle/gem_sparkle_2", eye, tint=(1.0, 0.98, 0.85, 0.95)))
    return quads


def render_v2():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font_h = load_font(18)
    font_b = load_font(13)

    static_quads = load_block_model("jewelers_bench")
    open_vise = load_geo_model(
        "jewelers_bench", "block/station_jewelers_bench",
        include_bones={"root", "vise", "screw", "jaw_front", "jaw_rear"},
        bone_pos={"jaw_front": (0.0, 0.0, -0.35), "jaw_rear": (0.0, 0.0, 0.35)},
    )
    closed_vise = load_geo_model(
        "jewelers_bench", "block/station_jewelers_bench",
        include_bones={"root", "vise", "screw", "jaw_front", "jaw_rear"},
        bone_pos={"jaw_front": (0.0, -0.15, 0.0), "jaw_rear": (0.0, -0.15, 0.0)},
    )
    circlet_vise = load_geo_model(
        "jewelers_bench", "block/station_jewelers_bench",
        include_bones={"root", "vise", "screw", "posts_circlet"},
    )

    # 1. Silhouettes (M1: Front + 45 deg elevated)
    sil_quads = static_quads + open_vise + bench_procedural_quads(drawer_open=0.0, sketch=True)
    s_front = render_scene(sil_quads, 380, 380, (8.0, 10.5, -24.0), (8.0, 9.5, 8.0), fov=42, bg=(242, 238, 228, 255), silhouette=True)
    s_45 = render_scene(sil_quads, 380, 380, (-14.0, 26.0, -14.0), (8.0, 9.5, 8.0), fov=42, bg=(242, 238, 228, 255), silhouette=True)
    sil = Image.new("RGBA", (800, 440), (242, 238, 228, 255))
    sil.alpha_composite(s_front, (20, 48))
    sil.alpha_composite(s_45, (400, 48))
    sd = ImageDraw.Draw(sil)
    sd.text((20, 16), "V2 Jeweler's Bench — Pure Black Silhouettes (M1)", font=font_h, fill=(23, 19, 26, 255))
    sd.text((160, 412), "Front Orthographic-Like", font=font_b, fill=(46, 28, 22, 255))
    sd.text((540, 412), "45-Degree Elevated", font=font_b, fill=(46, 28, 22, 255))
    sil.save(OUT_DIR / "v2_jewelers_bench_silhouettes.png")

    # 2. 4-Angle Textured Turnaround
    angles = [
        ("Front-Right 3/4", (-13.0, 23.0, -13.0)),
        ("Front-Left 3/4", (29.0, 23.0, -13.0)),
        ("Rear-Right 3/4", (-13.0, 23.0, 29.0)),
        ("Top-Down Overview", (8.0, 35.0, -4.0)),
    ]
    ang_sheet = Image.new("RGBA", (800, 820), (34, 30, 38, 255))
    ad = ImageDraw.Draw(ang_sheet)
    ad.text((20, 14), "V2 Jeweler's Bench — Four-Angle Textured Turnaround", font=font_h, fill=(246, 239, 216, 255))
    for i, (lbl, eye) in enumerate(angles):
        aq = static_quads + closed_vise + bench_procedural_quads(form="ring", finish="polish", prong_closure=1.0,
                                                                 has_stone=True, drawer_open=0.8, eye=eye)
        r = render_scene(aq, 370, 360, eye, (8.0, 10.8, 8.0), fov=45, bg=(42, 38, 48, 255))
        x = 20 + (i % 2) * 390
        y = 50 + (i // 2) * 380
        ang_sheet.alpha_composite(r, (x, y))
        ad.text((x + 8, y + 8), lbl, font=font_b, fill=(251, 233, 160, 255))
    ang_sheet.save(OUT_DIR / "v2_jewelers_bench_angles.png")

    # 3. 8 Named States Grid (Section 6.2)
    state_eye = (5.5, 28.0, -6.0)
    state_target = (8.0, 14.8, 7.2)
    states = [
        ("1. Empty Idle", open_vise, dict(form="", sketch=False, tray_gems=False)),
        ("2. Design Sketch Staged", open_vise, dict(form="", sketch=True, tray_gems=True)),
        ("3. Raw Ring Blank Clamped", closed_vise, dict(form="ring", finish="raw", has_stone=False, prong_closure=0.0)),
        ("4. Circlet Posts Supporting", circlet_vise, dict(form="circlet", finish="burnish", has_stone=True, prong_closure=0.4)),
        ("5. Gem Set w/ Tweezers", closed_vise, dict(form="ring", finish="raw", has_stone=True, prong_closure=0.0, active_tool="tweezers", tool_at=(8.0, 19.3, 7.2), guide=True)),
        ("6. Fine Pliers Bending Prong", closed_vise, dict(form="ring", finish="raw", has_stone=True, prong_closure=0.75, targeted_prong=0, active_tool="pliers", fine_pliers=True, tool_at=(7.4, 19.8, 7.3))),
        ("7. Cloth Polishing Sweep", closed_vise, dict(form="ring", finish="polish", has_stone=True, prong_closure=1.0, active_tool="cloth", tool_at=(8.6, 17.8, 7.2), sparkle=True)),
        ("8. Finished + Pips + Drawer", closed_vise, dict(form="ring", finish="polish", has_stone=True, prong_closure=1.0, quality_pips=4, drawer_open=1.0, sparkle=True)),
    ]
    st_sheet = Image.new("RGBA", (1240, 680), (31, 27, 36, 255))
    std = ImageDraw.Draw(st_sheet)
    std.text((20, 14), "V2 Jeweler's Bench — Required Section 6.2 Craft States", font=font_h, fill=(246, 239, 216, 255))
    for i, (lbl, vise_q, kw) in enumerate(states):
        q = static_quads + vise_q + bench_procedural_quads(eye=state_eye, **kw)
        img = render_scene(q, 290, 290, state_eye, state_target, fov=46, bg=(42, 38, 48, 255))
        x = 20 + (i % 4) * 302
        y = 50 + (i // 4) * 310
        st_sheet.alpha_composite(img, (x, y))
        std.text((x + 8, y + 8), lbl, font=font_b, fill=(251, 233, 160, 255))
    st_sheet.save(OUT_DIR / "v2_jewelers_bench_states.png")

    # 4. Texture Sheets + Rendered 3D Tool Lineup
    prev = Image.new("RGBA", (1040, 520), (31, 27, 36, 255))
    pd = ImageDraw.Draw(prev)
    pd.text((20, 12), "V2 Texture Sheets & Articulated Bench Tool Rigs", font=font_h, fill=(246, 239, 216, 255))
    sb = Image.open(TEX / "block/station_jewelers_bench.png").convert("RGBA")
    prev.alpha_composite(sb.resize((512, 256), Image.NEAREST), (20, 44))
    pd.text((20, 304), "station_jewelers_bench.png (128x64)", font=font_b, fill=(232, 219, 184, 255))

    ts = Image.open(TEX / "block/bench_tools_sheet.png").convert("RGBA")
    prev.alpha_composite(ts.resize((224, 224), Image.NEAREST), (552, 44))
    pd.text((552, 272), "bench_tools_sheet (64x64)", font=font_b, fill=(232, 219, 184, 255))

    tfs = Image.open(TEX / "block/bench_tools_fine_sheet.png").convert("RGBA")
    prev.alpha_composite(tfs.resize((224, 224), Image.NEAREST), (796, 44))
    pd.text((796, 272), "bench_tools_fine_sheet (64x64)", font=font_b, fill=(232, 219, 184, 255))

    # Render close-up of the 7 tools (pliers, fine pliers, tweezers, pusher, burnisher, brush, cloth)
    tool_quads = []
    specs = [
        ("pliers", 6.0, False), ("pliers", 4.0, True), ("tweezers", 2.0, False),
        ("pusher", 0.0, False), ("burnisher", -2.0, False), ("brush", -4.0, False), ("cloth", -6.0, False),
    ]
    for tname, tx, is_fine in specs:
        if tname == "cloth":
            c_raw = load_geo_model("bench_tools", "block/bench_tools_sheet", include_bones={"cloth", "pad"})
            tool_quads.extend(xform_quads(c_raw, R=rot_matrix("x", 90.0), offset=(tx, 0.0, 1.8)))
        else:
            tool_quads.extend(make_tool_quads(tname, (tx, 0.0, 0.0), (0, 0, 1), open_amt=0.45, fine=is_fine))
    tline = render_scene(tool_quads, 1000, 165, (0.0, 7.0, -5.0), (0.0, 0.0, 1.8), fov=34, bg=(42, 38, 48, 255))
    prev.alpha_composite(tline, (20, 336))
    for lx, lbl in ((295, "Pliers"), (352, "Fine Pliers"), (432, "Tweezers"), (504, "Pusher"), (570, "Burnisher"), (650, "Brush"), (708, "Cloth")):
        pd.text((lx, 342), lbl, font=font_b, fill=(251, 233, 160, 255))
    prev.save(OUT_DIR / "v2_sheet_preview.png")
    print("Rendered V2 review sheets to", OUT_DIR)


def tint_sprite(rel_path, rgb):
    im = Image.open(TEX / rel_path).convert("RGBA")
    out = Image.new("RGBA", im.size, (0, 0, 0, 0))
    lp, op = im.load(), out.load()
    r, g, b = rgb
    for y in range(im.height):
        for x in range(im.width):
            v = lp[x, y]
            if v[3]:
                op[x, y] = (v[0] * r // 255, v[1] * g // 255, v[2] * b // 255, v[3])
    return out


def compose_jewelry_icon(form, cut, metal_rgb, recess_rgb, hi_rgb, gem_rgb, spark_rgb):
    canvas = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    canvas.alpha_composite(tint_sprite(f"item/{form}/frame.png", metal_rgb))
    canvas.alpha_composite(tint_sprite(f"item/{form}/recess.png", recess_rgb))
    canvas.alpha_composite(tint_sprite(f"item/{form}/highlight.png", hi_rgb))
    canvas.alpha_composite(tint_sprite(f"item/{form}/gem_{cut}.png", gem_rgb))
    canvas.alpha_composite(tint_sprite(f"item/{form}/sparkle_{cut}.png", spark_rgb))
    return canvas


def make_floor_quads(x0, z0, x1, z1, y0=-2.0, y1=0.0, tint=(0.68, 0.50, 0.34, 1.0)):
    return make_box_uv(x0, y0, z0, x1, y1, z1, "block/jewelry_common", 32, 32, 29, 29, 31, 31, tint=tint)


def render_v3():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font_h = load_font(18)
    font_b = load_font(13)

    # 1. 2-Station Workshop Line-up on Spruce and Stone Floors (M6 check)
    bench_q = (
        load_block_model("jewelers_bench")
        + load_geo_model("jewelers_bench", "block/station_jewelers_bench",
                         include_bones={"root", "vise", "screw", "jaw_front", "jaw_rear"},
                         bone_pos={"jaw_front": (0, -0.15, 0), "jaw_rear": (0, -0.15, 0)})
        + bench_procedural_quads(form="ring", finish="polish", prong_closure=1.0, has_stone=True, drawer_open=0.5, quality_pips=4)
    )
    emery_tint = (0x8F / 255.0, 0x7E / 255.0, 0x76 / 255.0, 1.0)
    wheel_q = (
        load_block_model("lapidary_wheel")
        + load_geo_model("lapidary_wheel", "block/station_lapidary_wheel", {"lap": emery_tint})
        + wheel_procedural_quads(emery_tint[:3], wet=True, gem_stage="mid")
    )
    pair_q = bench_q + xform_quads(wheel_q, offset=(16.0, 0.0, 0.0))

    spruce_floor = make_floor_quads(-4, -4, 36, 20, tint=(0.48, 0.34, 0.23, 1.0))
    stone_floor = make_floor_quads(-4, -4, 36, 20, tint=(0.48, 0.49, 0.52, 1.0))

    eye_lineup = (2.0, 26.0, -24.0)
    tgt_lineup = (16.0, 10.0, 8.0)
    spruce_img = render_scene(spruce_floor + pair_q, 760, 420, eye_lineup, tgt_lineup, fov=40, bg=(38, 34, 44, 255))
    stone_img = render_scene(stone_floor + pair_q, 760, 420, eye_lineup, tgt_lineup, fov=40, bg=(38, 34, 44, 255))

    lineup = Image.new("RGBA", (800, 910), (31, 27, 36, 255))
    ld = ImageDraw.Draw(lineup)
    ld.text((20, 14), "V3 Two-Station Workshop Line-Up — Unified M6 Footing", font=font_h, fill=(246, 239, 216, 255))
    lineup.alpha_composite(spruce_img, (20, 48))
    ld.text((28, 56), "On Spruce Planks Floor (Jeweler's Bench + Lapidary Wheel)", font=font_b, fill=(251, 233, 160, 255))
    lineup.alpha_composite(stone_img, (20, 478))
    ld.text((28, 486), "On Cut Stone Floor (Jeweler's Bench + Lapidary Wheel)", font=font_b, fill=(251, 233, 160, 255))
    lineup.save(OUT_DIR / "v3_workshop_lineup.png")

    # 2. Tinted Jewelry & Item Showcase
    sh = Image.new("RGBA", (1120, 620), (31, 27, 36, 255))
    sd = ImageDraw.Draw(sh)
    sd.text((20, 14), "V3 Items, Tinted Jewelry Matrix, Held Pliers & Mod Logo", font=font_h, fill=(246, 239, 216, 255))

    # Row A: 9 non-tinted icons at 4x + logo + 3D held pliers renders
    non_tinted = [
        ("Pliers", "item/jewelers_pliers.png"), ("Fine Pliers", "item/fine_pliers.png"),
        ("Emery Lap", "item/emery_lap.png"), ("Diamond", "item/diamond_lap.png"),
        ("Compound", "item/polishing_compound.png"), ("Gem Dust", "item/gem_dust.png"),
        ("Sketch", "item/design_sketch.png"), ("Handbook", "item/jewelers_handbook.png"),
        ("Work Tag", "item/unfinished_tag.png"),
    ]
    for i, (lbl, rel) in enumerate(non_tinted):
        x = 20 + i * 88
        im = Image.open(TEX / rel).convert("RGBA").resize((64, 64), Image.NEAREST)
        sh.alpha_composite(im, (x, 52))
        sd.text((x, 120), lbl, font=font_b, fill=(232, 219, 184, 255))

    logo_im = Image.open(ROOT / "src/main/resources/logo.png").convert("RGBA").resize((96, 96), Image.NEAREST)
    sh.alpha_composite(logo_im, (828, 44))
    sd.text((840, 144), "Mod Logo", font=font_b, fill=(251, 233, 160, 255))

    # 3D held pliers previews
    for idx, (lbl, mname) in enumerate((("3D Pliers", "jewelers_pliers_held"), ("3D Fine Pliers", "fine_pliers_held"))):
        pq = load_item_model(mname)
        pr = render_scene(pq, 140, 140, (22.0, 16.0, -14.0), (8.0, 7.5, 8.0), fov=42, bg=(42, 38, 48, 255))
        px = 948 if idx == 0 else 948
        py = 44 + idx * 148
        sh.alpha_composite(pr, (px, py))
        sd.text((px + 6, py + 6), lbl, font=font_b, fill=(251, 233, 160, 255))

    # Row B: 4 forms x 4 cuts across metals & gems
    combos = [
        ("Gold + Ruby", (232, 195, 88), (110, 78, 28), (255, 240, 185), (204, 36, 62), (255, 230, 236)),
        ("Silver + Sapphire", (215, 224, 234), (105, 118, 134), (245, 250, 255), (52, 118, 212), (225, 242, 255)),
        ("Iron + Emerald", (168, 174, 182), (76, 82, 92), (222, 228, 236), (48, 172, 96), (220, 255, 232)),
        ("Copper + Amethyst", (216, 136, 84), (102, 54, 34), (246, 192, 142), (148, 86, 192), (242, 220, 255)),
    ]
    cuts = ("round", "brilliant", "emerald", "cabochon")
    forms = ("ring", "amulet", "bracelet", "circlet")
    sd.text((20, 164), "Finished Forms x Cuts", font=font_b, fill=(251, 233, 160, 255))
    for fi, form in enumerate(forms):
        sd.text((20, 206 + fi * 68), form.title(), font=font_b, fill=(232, 219, 184, 255))
        for ci, (cname, m, r, h, g, sp) in enumerate(combos):
            cut = cuts[ci]
            icon = compose_jewelry_icon(form, cut, m, r, h, g, sp).resize((56, 56), Image.NEAREST)
            x = 110 + ci * 86
            y = 188 + fi * 68
            sh.alpha_composite(icon, (x, y))
            if fi == 0:
                sd.text((x - 4, 466), cut.title(), font=font_b, fill=(205, 187, 144, 255))

    # Row C: Blanks, Unfinished, Rough + Cut Gems
    sd.text((480, 164), "Blanks & Unfinished Forms", font=font_b, fill=(251, 233, 160, 255))
    blanks = ("ring_blank", "amulet_frame", "bracelet_blank", "circlet_frame")
    tag_im = Image.open(TEX / "item/unfinished_tag.png").convert("RGBA")
    for bi, bname in enumerate(blanks):
        raw_b = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        raw_b.alpha_composite(tint_sprite(f"item/blank/{bname}.png", (222, 184, 82)))
        raw_b.alpha_composite(tint_sprite(f"item/blank/{bname}_highlight.png", (245, 224, 160)))
        sh.alpha_composite(raw_b.resize((56, 56), Image.NEAREST), (480 + bi * 74, 188))
        unf = raw_b.copy()
        unf.alpha_composite(tag_im)
        sh.alpha_composite(unf.resize((56, 56), Image.NEAREST), (480 + bi * 74, 258))
    sd.text((480, 326), "Upper: Blanks   Lower: Unfinished w/ Tag", font=font_b, fill=(205, 187, 144, 255))

    sd.text((480, 360), "Rough & Cut Gem Silhouettes", font=font_b, fill=(251, 233, 160, 255))
    gem_specs = [
        ("Rough", "rough", "rough_sheen", (195, 42, 68), (240, 210, 215)),
        ("Round", "cut_round", "cut_round_sparkle", (52, 118, 212), (235, 246, 255)),
        ("Brilliant", "cut_brilliant", "cut_brilliant_sparkle", (204, 36, 62), (255, 240, 244)),
        ("Emerald", "cut_emerald", "cut_emerald_sparkle", (48, 172, 96), (225, 255, 235)),
        ("Cabochon", "cut_cabochon", "cut_cabochon_sparkle", (148, 86, 192), (244, 225, 255)),
    ]
    for gi, (glbl, b_name, s_name, gb, gs) in enumerate(gem_specs):
        gim = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        gim.alpha_composite(tint_sprite(f"item/gem/{b_name}.png", gb))
        gim.alpha_composite(tint_sprite(f"item/gem/{s_name}.png", gs))
        gx = 480 + gi * 92
        sh.alpha_composite(gim.resize((56, 56), Image.NEAREST), (gx, 386))
        sd.text((gx, 448), glbl, font=font_b, fill=(232, 219, 184, 255))

    # Station block items overview bottom row
    sd.text((20, 502), "Station Block Item Models (16x Palette Sheet Refs):", font=font_b, fill=(232, 219, 184, 255))
    wheel_item = render_scene(load_block_model("lapidary_wheel_full"), 96, 96, (-14.0, 22.0, -14.0), (8.0, 9.0, 8.0), fov=42, bg=(42, 38, 48, 255))
    bench_item = render_scene(load_block_model("jewelers_bench"), 96, 96, (-14.0, 22.0, -14.0), (8.0, 9.0, 8.0), fov=42, bg=(42, 38, 48, 255))
    sh.alpha_composite(bench_item, (450, 504))
    sh.alpha_composite(wheel_item, (560, 504))
    sh.save(OUT_DIR / "v3_jewelry_showcase.png")

    # 3. Villager & Zombie Villager Profession Overlays
    vp = Image.new("RGBA", (700, 345), (31, 27, 36, 255))
    vd = ImageDraw.Draw(vp)
    vd.text((20, 14), "V3 Jeweler Villager Overlays (Section 5.1 Palette)", font=font_h, fill=(246, 239, 216, 255))
    v_im = Image.open(TEX / "entity/villager/profession/jeweler.png").convert("RGBA").resize((256, 256), Image.NEAREST)
    z_im = Image.open(TEX / "entity/zombie_villager/profession/jeweler.png").convert("RGBA").resize((256, 256), Image.NEAREST)
    vp.alpha_composite(v_im, (20, 48))
    vp.alpha_composite(z_im, (360, 48))
    vd.text((20, 312), "villager/profession/jeweler.png (64x64)", font=font_b, fill=(232, 219, 184, 255))
    vd.text((360, 312), "zombie_villager/profession/jeweler.png (64x64)", font=font_b, fill=(232, 219, 184, 255))
    vp.save(OUT_DIR / "v3_villager_preview.png")

    print("Rendered V3 review sheets to", OUT_DIR)


def nine_slice(hud_im, w, h, b, u, v, sw, sh):
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    bw = min(b, w // 2)
    bh = min(b, h // 2)
    cw = max(0, w - 2 * bw)
    ch = max(0, h - 2 * bh)
    # corners
    if bw > 0 and bh > 0:
        out.paste(hud_im.crop((u, v, u + bw, v + bh)), (0, 0))
        out.paste(hud_im.crop((u + sw - bw, v, u + sw, v + bh)), (w - bw, 0))
        out.paste(hud_im.crop((u, v + sh - bh, u + bw, v + sh)), (0, h - bh))
        out.paste(hud_im.crop((u + sw - bw, v + sh - bh, u + sw, v + sh)), (w - bw, h - bh))
    # edges & center
    if cw > 0 and bh > 0:
        out.paste(hud_im.crop((u + b, v, u + sw - b, v + bh)).resize((cw, bh), Image.NEAREST), (bw, 0))
        out.paste(hud_im.crop((u + b, v + sh - bh, u + sw - b, v + sh)).resize((cw, bh), Image.NEAREST), (bw, h - bh))
    if ch > 0 and bw > 0:
        out.paste(hud_im.crop((u, v + b, u + bw, v + sh - b)).resize((bw, ch), Image.NEAREST), (0, bh))
        out.paste(hud_im.crop((u + sw - bw, v + b, u + sw, v + sh - b)).resize((bw, ch), Image.NEAREST), (w - bw, bh))
    if cw > 0 and ch > 0:
        out.paste(hud_im.crop((u + b, v + b, u + sw - b, v + sh - b)).resize((cw, ch), Image.NEAREST), (bw, bh))
    return out


def render_v4():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font_h = load_font(18)
    font_b = load_font(13)
    font_s = load_font(11)

    hud = Image.open(TEX / "gui/workshop_hud.png").convert("RGBA")
    book = Image.open(TEX / "gui/handbook_book.png").convert("RGBA")
    filler = Image.open(TEX / "gui/handbook_filler.png").convert("RGBA")

    canvas = Image.new("RGBA", (1180, 820), (31, 27, 36, 255))
    cd = ImageDraw.Draw(canvas)
    cd.text((20, 14), "V4 Workshop UI Atlas, Slot Silhouettes, Simulated Overlays, JEI & Patchouli Handbook", font=font_h, fill=(246, 239, 216, 255))

    # 1. workshop_hud.png at 2x (top-left)
    cd.text((20, 46), "workshop_hud.png (128x128 @ 2x)", font=font_b, fill=(251, 233, 160, 255))
    canvas.alpha_composite(hud.resize((256, 256), Image.NEAREST), (20, 68))

    # 2. Empty slot icons raw @ 3x + composited in workshop slot @ 2x
    cd.text((300, 46), "Slot Icons (3x + in slot)", font=font_b, fill=(251, 233, 160, 255))
    slot_patch = hud.crop((48, 0, 66, 18))
    slot_names = ("head", "ring", "bracelet", "necklace")
    parch_bg = nine_slice(hud, 220, 96, 4, 0, 0, 48, 48)
    pd = ImageDraw.Draw(parch_bg)
    pd.text((10, 8), "Jewelry Slots", font=font_s, fill=(23, 19, 26, 255))
    for i, sname in enumerate(slot_names):
        ic = Image.open(TEX / f"gui/slot/empty_{sname}.png").convert("RGBA")
        # raw on light swatch
        sw = Image.new("RGBA", (48, 48), (246, 239, 216, 255))
        sw.alpha_composite(ic.resize((48, 48), Image.NEAREST))
        canvas.alpha_composite(sw, (300 + i * 56, 68))
        cd.text((300 + i * 56, 120), sname[:7], font=font_s, fill=(232, 219, 184, 255))
        # composited in slot on mockup panel
        sx, sy = 14 + i * 44, 34
        comp = slot_patch.copy()
        comp.alpha_composite(ic, (1, 1))
        parch_bg.alpha_composite(comp.resize((36, 36), Image.NEAREST), (sx, sy))
    canvas.alpha_composite(parch_bg, (300, 146))

    # 3. Simulated Folio & Drawer mockup (@ 1.5x or 1x crisp)
    cd.text((20, 340), "Simulated Bench Folio + Drawer Overlay Mockups", font=font_b, fill=(251, 233, 160, 255))
    folio = nine_slice(hud, 360, 210, 4, 0, 0, 48, 48)
    fd = ImageDraw.Draw(folio)
    fd.text((10, 8), "Designs", font=font_s, fill=(46, 28, 22, 255))
    fd.line([(8, 22), (352, 22)], fill=(168, 148, 106, 255))
    fd.rectangle([8, 52, 124, 65], fill=(232, 197, 90, 96))
    fd.text((12, 34), "All / Known / Fits", font=font_s, fill=(74, 46, 32, 255))
    fd.text((12, 53), "* Solitaire Ring", font=font_s, fill=(23, 19, 26, 255))
    fd.text((12, 68), "  Bezel Ring", font=font_s, fill=(23, 19, 26, 255))
    fd.text((12, 83), "  Trilogy Ring", font=font_s, fill=(74, 46, 32, 255))
    fd.text((142, 32), "Solitaire Ring", font=font_b, fill=(46, 28, 22, 255))
    fd.text((142, 50), "Form: Ring", font=font_s, fill=(23, 19, 26, 255))
    fd.text((142, 64), "Stones: 1 (Prong, 4 pts)", font=font_s, fill=(23, 19, 26, 255))
    fd.text((142, 78), "Cuts: Brilliant, Round", font=font_s, fill=(23, 19, 26, 255))
    # Baize schematic inset
    fd.rectangle([294, 34, 348, 88], fill=(24, 43, 36, 255), outline=(74, 46, 32, 255))
    fd.arc([304, 44, 338, 78], 0, 360, fill=(201, 154, 53, 255), width=2)
    fd.rectangle([318, 41, 324, 47], fill=(230, 247, 250, 255))
    btn_u = nine_slice(hud, 96, 20, 3, 0, 48, 64, 20)
    btn_h = nine_slice(hud, 96, 20, 3, 0, 68, 64, 20)
    btn_d = nine_slice(hud, 96, 20, 3, 0, 108, 64, 20)
    folio.alpha_composite(btn_h, (142, 130))
    folio.alpha_composite(btn_u, (244, 130))
    folio.alpha_composite(btn_d, (142, 156))
    fd.text((160, 134), "Use Design", font=font_s, fill=(23, 19, 26, 255))
    fd.text((262, 134), "Stage Gem", font=font_s, fill=(23, 19, 26, 255))
    fd.text((160, 160), "Disabled", font=font_s, fill=(74, 72, 82, 255))
    canvas.alpha_composite(folio, (20, 366))

    # Drawer overlay mockup
    drawer = nine_slice(hud, 250, 132, 4, 0, 0, 48, 48)
    dd = ImageDraw.Draw(drawer)
    dd.text((10, 8), "Staging Drawer (Open)", font=font_s, fill=(46, 28, 22, 255))
    dd.rectangle([8, 28, 240, 48], fill=(232, 197, 90, 88))
    gem_icon = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    gem_icon.alpha_composite(tint_sprite("item/gem/cut_brilliant.png", (204, 36, 62)))
    gem_icon.alpha_composite(tint_sprite("item/gem/cut_brilliant_sparkle.png", (255, 240, 244)))
    for row in range(4):
        ry = 30 + row * 22
        dd.text((10, ry + 3), f"{row + 1}.", font=font_s, fill=(74, 46, 32, 255))
        drawer.alpha_composite(slot_patch, (24, ry))
        if row == 0:
            drawer.alpha_composite(gem_icon, (25, ry + 1))
            dd.text((46, ry + 3), "Brilliant Ruby", font=font_s, fill=(23, 19, 26, 255))
        else:
            dd.text((46, ry + 3), "Empty", font=font_s, fill=(74, 46, 32, 255))
    canvas.alpha_composite(drawer, (20, 588))

    # 4. JEI Category Card Mockup (2x)
    cd.text((300, 588), "JEI Category Card Mockup (@ 2x)", font=font_b, fill=(251, 233, 160, 255))
    jei_card = nine_slice(hud, 150, 62, 2, 92, 0, 32, 32)
    jei_arrow = hud.crop((68, 60, 90, 75))
    jei_card.alpha_composite(slot_patch, (0, 0))
    jei_card.alpha_composite(slot_patch, (20, 0))
    jei_card.alpha_composite(slot_patch, (0, 22))
    jei_card.alpha_composite(jei_arrow, (90, 1))
    jei_card.alpha_composite(slot_patch, (129, 0))
    ring_icon = compose_jewelry_icon("ring", "brilliant", (232, 195, 88), (110, 78, 28), (255, 240, 185), (204, 36, 62), (255, 230, 236))
    jei_card.alpha_composite(gem_icon, (21, 1))
    jei_card.alpha_composite(ring_icon, (130, 1))
    jd = ImageDraw.Draw(jei_card)
    jd.text((24, 26), "Solitaire Ring", font=font_s, fill=(23, 19, 26, 255))
    jd.text((24, 38), "1 stone · Prong", font=font_s, fill=(74, 46, 32, 255))
    canvas.alpha_composite(jei_card.resize((300, 124), Image.NEAREST), (300, 610))

    # 5. Patchouli Handbook (spread + ribbon + widgets + filler)
    cd.text((560, 46), "Patchouli Handbook (handbook_book.png & handbook_filler.png)", font=font_b, fill=(251, 233, 160, 255))
    spread = book.crop((0, 0, 272, 180)).resize((544, 360), Image.NEAREST)
    # Composite nameplate ribbon & filler on spread preview
    ribbon = book.crop((0, 180, 140, 211)).resize((280, 62), Image.NEAREST)
    spread.alpha_composite(ribbon, (6, 28))
    sp_d = ImageDraw.Draw(spread)
    sp_d.text((28, 46), "The Jeweler's Handbook", font=font_b, fill=(232, 197, 90, 255))
    sp_d.text((34, 108), "Cutting, Setting & Finishing", font=font_b, fill=(74, 46, 32, 255))
    sp_d.text((34, 128), "Crisp dark Line (#17131A) ink on", font=font_s, fill=(23, 19, 26, 255))
    sp_d.text((34, 144), "warm cream parchment pages.", font=font_s, fill=(23, 19, 26, 255))
    sep = book.crop((140, 180, 250, 183)).resize((220, 6), Image.NEAREST)
    spread.alpha_composite(sep, (28, 122))
    spread.alpha_composite(filler.resize((256, 256), Image.NEAREST), (274, 52))
    canvas.alpha_composite(spread, (560, 68))

    # Show extracted Patchouli widgets strip below
    cd.text((620, 444), "Handbook Widgets (2x): Arrows, Toolbar, Lock, Marks, Crest", font=font_b, fill=(251, 233, 160, 255))
    widgets_crop = book.crop((272, 0, 352, 44)).resize((240, 132), Image.NEAREST)
    canvas.alpha_composite(widgets_crop, (620, 470))
    marks_lock = book.crop((140, 180, 268, 210)).resize((256, 60), Image.NEAREST)
    canvas.alpha_composite(marks_lock, (620, 620))
    crest = book.crop((405, 149, 511, 255)).resize((160, 160), Image.NEAREST)
    canvas.alpha_composite(crest, (920, 470))

    canvas.save(OUT_DIR / "v4_ui_overlays.png")
    print("Rendered V4 UI review sheet to", OUT_DIR / "v4_ui_overlays.png")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--v1", action="store_true")
    parser.add_argument("--v2", action="store_true")
    parser.add_argument("--v3", action="store_true")
    parser.add_argument("--v4", action="store_true")
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()
    if args.all:
        render_v1()
        render_v2()
        render_v3()
        render_v4()
    elif args.v4:
        render_v4()
    elif args.v3:
        render_v3()
    elif args.v2:
        render_v2()
    else:
        render_v1()


if __name__ == "__main__":
    main()
