#!/usr/bin/env python3
"""Automated art & model lint for Immersive Jewelry 1.4.1.

Usage:
  python3 tools/lint_art.py            # full strict check (default)
  python3 tools/lint_art.py --phase v1 # verify V0 shared assets + V1 Lapidary Wheel slice only
  python3 tools/lint_art.py --phase v2 # verify V0 + V1 + V2 Jeweler's Bench slice
  python3 tools/lint_art.py --phase v3 # verify V0..V3
  python3 tools/lint_art.py --phase v4 # verify V0..V4 overlays, screens, JEI & handbook
"""
import argparse
import json
import math
import re
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src/main/resources"
ASSETS = RESOURCES / "assets/immersive_jewelry"
JAVA_CLIENT = ROOT / "src/main/java/com/otectus/immersivejewelry/client"

# Section 5.1 Binding Palette (RGB tuples)
PALETTE_HEX = {
    # Walnut
    "2E1C16", "4A2E20", "6B4630", "8C6242", "AD8459",
    # Slate
    "33313A", "4A4852", "65636B", "84828A", "A7A5A8",
    # Wrought Iron
    "1E1F26", "30323B", "474A55", "666A75", "8E929B",
    # Tool Steel
    "484E59", "68707D", "8C96A4", "B5BFC9", "DCE3EA",
    # Brass
    "6A4A1C", "9A7226", "C99A35", "E8C55A", "FBE9A0",
    # Copper
    "5A2A22", "8A4530", "B8683F", "D98F5A", "F2BE8A",
    # Bench Felt (Baize)
    "182B24", "234036", "31584A", "447362",
    # Oiled Leather
    "4A2A1A", "6E3F26", "945938", "B87850",
    # Ceramic & Parchment
    "A8946A", "CDBB90", "E8DBB8", "F6EFD8", "FFFDF4",
    # Coolant Water
    "78B8C8", "4D8A9E", "E6F7FA",
    # Abrasive Laps (Emery & Diamond)
    "3A3230", "544945", "70625C", "8F7E76",
    "5A6573", "7A8899", "A2B1C2", "CFDCE8",
    # Spark & Glint
    "FFFDF4", "FFE98A", "FFB534", "B8F2FF",
    # Line
    "17131A",
}

sys.path.insert(0, str(next(parent for parent in Path(__file__).resolve().parents if (parent / 'art/station_display.json').exists()) / 'tools'))
from generate_rigs import PALETTES

PALETTE_HEX.update(c[1:] for colors in PALETTES.values() for c in colors)
PALETTE_HEX.update({"FFFFFF", "5B5B5B"})
PALETTE_HEX.update(f"{tone:02X}" * 3 for tone in (178,149,134,92,96,108,161))
PALETTE_RGB = {
    (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))
    for h in PALETTE_HEX
}

# Dynamic-tint greyscale sub-regions (relative to textures/): list of (x0, y0, x1, y1)
TINT_SUBRECTS = {
    "block/station_lapidary_wheel.png": [(0, 0, 42, 42)],
    "block/jewelry_common.png": [(28, 28, 32, 32)],
}

# Files that are purely greyscale/tintable templates
TINT_TEMPLATE_PREFIXES = (
    "item/ring/",
    "item/amulet/",
    "item/bracelet/",
    "item/circlet/",
    "item/blank/",
    "item/gem/",
    "particle/gem_dust_",
    "particle/gem_sparkle_",
)
TINT_TEMPLATE_EXACT = {
    "block/fx_shadow.png",
}

# M3 closed allowlist of sub-1px element/cube names (0.5 px minimum)
M3_ALLOWLIST = (
    "folio", "sketch", "paper", "tweezers", "pusher", "bristles", "cloth",
    "pad", "felt", "water", "film", "leather", "strap",
)

REQUIRED_CLIPS = ("lap_seat", "lever_pull", "clamp_close", "pliers_squeeze", "brush_dab", "cloth_rub")
RETIRED_GUI = ("textures/gui/stone.png", "textures/gui/slot.png")
RETIRED_BLOCK_SWATCHES = {"tool_materials.png", "workstation_plain.png"}

JAVA_DIRECT_BLOCK_TEX_REFS = {
    "jewelry_common.png",
    "fx_shadow.png",
    "wheel_water.png",
    "station_lapidary_wheel.png",
    "station_jewelers_bench.png",
    "bench_tools_sheet.png",
    "bench_tools_fine_sheet.png",
}


def in_rect(x, y, rects):
    return any(x0 <= x < x1 and y0 <= y < y1 for (x0, y0, x1, y1) in rects)


def check_palette(rel_tex: str, path: Path, errors: list[str]):
    if rel_tex in TINT_TEMPLATE_EXACT or rel_tex.startswith(TINT_TEMPLATE_PREFIXES):
        # Verify shadow uses Line RGB, others are grayscale/palette
        im = Image.open(path).convert("RGBA")
        px = im.load()
        if rel_tex == "block/fx_shadow.png":
            line = (0x17, 0x13, 0x1A)
            for y in range(im.height):
                for x in range(im.width):
                    r, g, b, a = px[x, y]
                    if a > 0 and (r, g, b) != line:
                        errors.append(f"[palette] {rel_tex} ({x},{y}) non-Line RGB #{r:02X}{g:02X}{b:02X}")
                        return
        elif rel_tex.startswith("item/"):
            for y in range(im.height):
                for x in range(im.width):
                    r, g, b, a = px[x, y]
                    if a > 0 and not (r == g == b):
                        errors.append(f"[palette] {rel_tex} ({x},{y}) expected pure greyscale, got #{r:02X}{g:02X}{b:02X}")
                        return
        return

    # Item palettes and ownership are checked by generate_textures and validate_visuals.
    if rel_tex.startswith("item/"):
        return

    im = Image.open(path).convert("RGBA")
    px = im.load()
    subrects = TINT_SUBRECTS.get(rel_tex, [])
    bad = []
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            if in_rect(x, y, subrects):
                # Must be neutral greyscale (R==G==B)
                if not (r == g == b):
                    bad.append((x, y, f"#{r:02X}{g:02X}{b:02X} (expected greyscale in tint rect)"))
                continue
            if (r, g, b) not in PALETTE_RGB:
                bad.append((x, y, f"#{r:02X}{g:02X}{b:02X}"))
    if bad:
        sample = ", ".join(f"({x},{y})={c}" for x, y, c in bad[:5])
        errors.append(f"[palette] {rel_tex}: {len(bad)} off-palette pixel(s), e.g. {sample}")

    if rel_tex.startswith("gui/slot/empty_"):
        line = (91, 91, 91)
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                if a > 0 and ((r, g, b) != line or not (120 <= a <= 180)):
                    errors.append(f"[slot-icon] {rel_tex} ({x},{y}) rgba={(r,g,b,a)} expected Line with ~60% alpha")
                    return


def face_geom_wh(dx: float, dy: float, dz: float, face: str) -> tuple[float, float]:
    if face in ("north", "south"):
        return dx, dy
    if face in ("east", "west"):
        return dz, dy
    return dx, dz


def tex_size_for(tex_ref: str) -> tuple[int, int] | None:
    if tex_ref.startswith("immersive_jewelry:"):
        rel = tex_ref.split(":", 1)[1]
    else:
        rel = tex_ref
    p = ASSETS / "textures" / f"{rel}.png"
    if not p.exists():
        return None
    with Image.open(p) as im:
        return im.size


def check_block_model(path: Path, errors: list[str], enforce_budget: bool = True):
    data = json.loads(path.read_text(encoding="utf-8"))
    textures = data.get("textures", {})
    elements = data.get("elements", [])
    rel = path.relative_to(ASSETS)

    if enforce_budget and path.name in ("lapidary_wheel.json", "jewelers_bench.json"):
        if len(elements) > 48:
            errors.append(f"[M5] {rel}: {len(elements)} elements exceeds budget of 48")

    # M4: at most 1 rotated element group
    rot_groups = set()
    for el in elements:
        rot = el.get("rotation")
        if rot:
            angle = abs(float(rot.get("angle", 0)))
            if angle not in (0.0, 22.5, 45.0):
                errors.append(f"[M4] {rel} '{el.get('name', '?')}': invalid rotation angle {rot.get('angle')}")
            origin = tuple(round(float(v), 3) for v in rot.get("origin", [0, 0, 0]))
            axis = rot.get("axis", "y")
            # A group is identified by shared axis + |angle| (e.g. 45/-45 octagonal corner group around center)
            rot_groups.add((axis, angle))
    if len(rot_groups) > 1:
        errors.append(f"[M4] {rel}: {len(rot_groups)} rotation groups {sorted(rot_groups)} (max 1)")

    for idx, el in enumerate(elements):
        name = el.get("name", f"#{idx}")
        fr = el["from"]
        to = el["to"]
        dx = abs(to[0] - fr[0])
        dy = abs(to[1] - fr[1])
        dz = abs(to[2] - fr[2])
        min_dim = min(dx, dy, dz)
        allow_half = (path.name in ("jewelers_pliers_held.json", "fine_pliers_held.json")) or any(k in name.lower() for k in M3_ALLOWLIST)
        limit = .25 if "block" in path.parts else .5 if allow_half else 1
        if min_dim < limit:
            errors.append(f"[M3] {rel} '{name}': min dim {min_dim:.3f} < {limit:.2f}")

        for face_name, face in el.get("faces", {}).items():
            tex_key = face.get("texture", "")
            if tex_key.startswith("#"):
                tex_ref = textures.get(tex_key[1:])
            else:
                tex_ref = tex_key
            if not tex_ref:
                errors.append(f"[tex] {rel} '{name}' {face_name}: unresolved texture '{tex_key}'")
                continue
            tsize = tex_size_for(tex_ref)
            if tsize is None:
                errors.append(f"[tex] {rel} '{name}' {face_name}: missing texture '{tex_ref}'")
                continue
            uv = face.get("uv")
            if not uv:
                errors.append(f"[UV] {rel} '{name}' {face_name}: missing explicit uv")
                continue
            tw, th = tsize
            # Animated mcmeta strips (e.g. 16x64) have frame height == width
            mcmeta = ASSETS / "textures" / f"{tex_ref.split(':', 1)[-1]}.png.mcmeta"
            if mcmeta.exists() and th > tw:
                th = tw
            du = abs(uv[2] - uv[0]) * tw / 16.0
            dv = abs(uv[3] - uv[1]) * th / 16.0
            if face.get("rotation", 0) in (90, 270):
                du, dv = dv, du
            gw, gh = face_geom_wh(dx, dy, dz, face_name)
            if tw != 64 or th != 64 or any(not float(p*4).is_integer() for p in uv):
                errors.append(f"[density] {rel} '{name}' {face_name}: expected a 64px tile with integral source boundaries")
            gw, gh = gw*4, gh*4
            if abs(du - gw) > 0.2 or abs(dv - gh) > 0.2:
                errors.append(
                    f"[UV 4:1] {rel} '{name}' {face_name}: uv=({du:.2f}x{dv:.2f}px) != geom=({gw:.2f}x{gh:.2f}px)"
                )


def check_geo(rig: str, tex_path: Path, errors: list[str]):
    geo_path = ASSETS / "geo" / f"{rig}.geo.json"
    if not geo_path.exists():
        errors.append(f"[geo] missing {geo_path.relative_to(ASSETS)}")
        return
    data = json.loads(geo_path.read_text(encoding="utf-8"))
    geom = data["minecraft:geometry"][0]
    desc = geom["description"]
    tw, th = desc["texture_width"], desc["texture_height"]
    if tex_path.exists():
        with Image.open(tex_path) as im:
            if im.size != (tw, th):
                errors.append(f"[geo] {rig}.geo.json texture_width/height {tw}x{th} != {tex_path.name} {im.size}")

    bones = geom.get("bones", [])
    for bone in bones:
        bname = bone["name"]
        cubes = bone.get("cubes", [])
        if len(cubes) > 14:
            errors.append(f"[M5] {rig}.geo.json bone '{bname}': {len(cubes)} cubes > 14")
        for ci, cube in enumerate(cubes):
            sx, sy, sz = (abs(float(v)) for v in cube["size"])
            if min(sx, sy, sz) < 0.024:
                errors.append(f"[geo-dim] {rig}.geo.json '{bname}' cube#{ci}: min dim {min(sx, sy, sz):.4f} < 0.025")
            uv = cube.get("uv")
            if not isinstance(uv, dict):
                errors.append(f"[UV] {rig}.geo.json '{bname}' cube#{ci}: expected per-face uv map")
                continue
            for face_name, fuv in uv.items():
                u0, v0 = float(fuv["uv"][0]), float(fuv["uv"][1])
                usx, usy = float(fuv["uv_size"][0]), float(fuv["uv_size"][1])
                if usx <= 0 or usy <= 0:
                    errors.append(f"[UV] {rig}.geo.json '{bname}' cube#{ci} {face_name}: non-positive uv_size {usx}x{usy}")
                elif u0 < -0.001 or v0 < -0.001 or u0 + usx > tw + 0.001 or v0 + usy > th + 0.001:
                    errors.append(
                        f"[UV bounds] {rig}.geo.json '{bname}' cube#{ci} {face_name}: rect ({u0},{v0})+({usx},{usy}) exceeds {tw}x{th}"
                    )


def check_rig_contracts(rigs_to_check: list[str], errors: list[str]):
    jr_text = (JAVA_CLIENT / "presentation/geo/JewelryRigs.java").read_text(encoding="utf-8")
    bone_const = {"lapidary_wheel": "WHEEL_BONES", "jewelers_bench": "BENCH_BONES", "bench_tools": "TOOL_BONES"}
    for rig in rigs_to_check:
        cname = bone_const[rig]
        m = re.search(rf"{cname}\s*=\s*\{{([^}}]+)\}};", jr_text)
        if not m:
            errors.append(f"[contract] {cname} not found in JewelryRigs.java")
            continue
        expected_bones = set(re.findall(r'"([a-z_]+)"', m.group(1)))
        geo = json.loads((ASSETS / "geo" / f"{rig}.geo.json").read_text(encoding="utf-8"))
        actual_bones = {b["name"] for b in geo["minecraft:geometry"][0]["bones"]}
        missing = expected_bones - actual_bones
        if missing:
            errors.append(f"[contract] {rig}.geo.json missing bones: {sorted(missing)}")

        anim_path = ASSETS / "animations" / f"{rig}.animation.json"
        if not anim_path.exists():
            errors.append(f"[contract] missing {anim_path.relative_to(ASSETS)}")
        else:
            anims = json.loads(anim_path.read_text(encoding="utf-8")).get("animations", {})
            for clip, clip_data in anims.items():
                for bone_name in clip_data.get("bones", {}):
                    if bone_name not in actual_bones:
                        errors.append(f"[contract] {rig}.animation.json#{clip} targets missing bone '{bone_name}'")


def check_java_hex_literals(files: list[Path], errors: list[str]):
    # Any 0x[0-9A-Fa-f]{6,8} outside comments
    pat = re.compile(r"0x[0-9A-Fa-f]{6,8}\b")
    for p in files:
        text = p.read_text(encoding="utf-8")
        in_block_comment = False
        for lineno, line in enumerate(text.splitlines(), 1):
            stripped = line.strip()
            if in_block_comment:
                if "*/" in stripped:
                    in_block_comment = False
                continue
            if stripped.startswith("/*"):
                if "*/" not in stripped:
                    in_block_comment = True
                continue
            if stripped.startswith("//") or stripped.startswith("*"):
                continue
            code = line.split("//", 1)[0]
            for m in pat.finditer(code):
                errors.append(f"[hex] {p.relative_to(ROOT)}:{lineno}: inline color literal {m.group(0)}")


def check_references(phase: str, errors: list[str]):
    # Check retired GUI files
    for rel in RETIRED_GUI:
        if (ASSETS / rel).exists():
            errors.append(f"[retired] {rel} must not exist")

    # Check item models & particles point to existing textures
    for model_path in sorted((ASSETS / "models/item").glob("*.json")):
        data = json.loads(model_path.read_text(encoding="utf-8"))
        for k, tex in data.get("textures", {}).items():
            if tex.startswith("immersive_jewelry:"):
                rel = tex.split(":", 1)[1]
                if not (ASSETS / "textures" / f"{rel}.png").exists():
                    errors.append(f"[tex] {model_path.relative_to(ASSETS)} references missing '{tex}'")
    for part_path in sorted((ASSETS / "particles").glob("*.json")):
        data = json.loads(part_path.read_text(encoding="utf-8"))
        for tex in data.get("textures", []):
            if tex.startswith("immersive_jewelry:"):
                rel = tex.split(":", 1)[1]
                if not (ASSETS / "textures/particle" / f"{rel}.png").exists():
                    errors.append(f"[tex] {part_path.relative_to(ASSETS)} references missing '{tex}'")

    if phase == "all":
        rig_dir = ASSETS / "textures/rig"
        if rig_dir.exists() and any(rig_dir.iterdir()):
            leftover = [p.name for p in sorted(rig_dir.iterdir())]
            errors.append(f"[retired] textures/rig/ must be empty, found: {leftover}")
        block_dir = ASSETS / "textures/block"
        for name in sorted(RETIRED_BLOCK_SWATCHES):
            if (block_dir / name).exists():
                errors.append(f"[retired] textures/block/{name} must be deleted")
        # Check unreferenced block textures
        referenced = set(JAVA_DIRECT_BLOCK_TEX_REFS) | {"bench_felt.png"}
        for model_path in (ASSETS / "models").rglob("*.json"):
            data = json.loads(model_path.read_text(encoding="utf-8"))
            for tex in data.get("textures", {}).values():
                if tex.startswith("immersive_jewelry:block/"):
                    referenced.add(tex.split("/", 1)[1] + ".png")
        for p in sorted(block_dir.glob("*.png")):
            if p.name not in referenced:
                errors.append(f"[unused] textures/block/{p.name} is not referenced")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--phase", choices=("v1", "v2", "v3", "v4", "all"), default="all")
    args = parser.parse_args()

    errors: list[str] = []

    if args.phase == "v1":
        # Palette on V0 + V1 sheets & particles
        v1_textures = [
            "block/station_lapidary_wheel.png",
            "block/jewelry_common.png",
            "block/fx_shadow.png",
            "block/wheel_water.png",
            *(f"particle/gem_dust_{i}.png" for i in range(4)),
            *(f"particle/gem_sparkle_{i}.png" for i in range(4)),
            *(f"particle/metal_spark_{i}.png" for i in range(4)),
            *(f"particle/water_mist_{i}.png" for i in range(4)),
        ]
        for rel in v1_textures:
            p = ASSETS / "textures" / rel
            if not p.exists():
                errors.append(f"[missing] textures/{rel}")
            else:
                check_palette(rel, p, errors)

        for name in ("lapidary_wheel.json", "lapidary_wheel_parts.json", "lapidary_wheel_full.json"):
            check_block_model(ASSETS / "models/block" / name, errors, enforce_budget=(name == "lapidary_wheel.json"))
        check_geo("lapidary_wheel", ASSETS / "textures/block/station_lapidary_wheel.png", errors)
        check_rig_contracts(["lapidary_wheel"], errors)
        check_java_hex_literals([
            JAVA_CLIENT / "render/LapidaryWheelRenderer.java",
            JAVA_CLIENT / "workstation/render/WheelPainter.java",
            JAVA_CLIENT / "workstation/render/GemRenderer.java",
            JAVA_CLIENT / "workstation/render/Geo.java",
            JAVA_CLIENT / "workstation/WorkEffects.java",
        ], errors)
        check_references("v1", errors)
    elif args.phase in ("v2", "v3", "v4"):
        textures_to_check = [
            "block/station_lapidary_wheel.png",
            "block/station_jewelers_bench.png",
            "block/bench_tools_sheet.png",
            "block/bench_tools_fine_sheet.png",
            "block/jewelry_common.png",
            "block/fx_shadow.png",
            "block/wheel_water.png",
            *(f"particle/gem_dust_{i}.png" for i in range(4)),
            *(f"particle/gem_sparkle_{i}.png" for i in range(4)),
            *(f"particle/metal_spark_{i}.png" for i in range(4)),
            *(f"particle/water_mist_{i}.png" for i in range(4)),
        ]
        if args.phase in ("v3", "v4"):
            for p in sorted((ASSETS / "textures/item").rglob("*.png")):
                textures_to_check.append(p.relative_to(ASSETS / "textures").as_posix())
            for p in sorted((ASSETS / "textures/entity").rglob("*.png")):
                textures_to_check.append(p.relative_to(ASSETS / "textures").as_posix())
        if args.phase == "v4":
            for rel in (
                "gui/workshop_hud.png",
                "gui/handbook_book.png",
                "gui/handbook_filler.png",
                "gui/slot/empty_head.png",
                "gui/slot/empty_ring.png",
                "gui/slot/empty_bracelet.png",
                "gui/slot/empty_necklace.png",
            ):
                textures_to_check.append(rel)
        for rel in textures_to_check:
            p = ASSETS / "textures" / rel
            if not p.exists():
                errors.append(f"[missing] textures/{rel}")
            else:
                check_palette(rel, p, errors)

        for name in ("lapidary_wheel.json", "lapidary_wheel_parts.json", "lapidary_wheel_full.json", "jewelers_bench.json"):
            check_block_model(ASSETS / "models/block" / name, errors, enforce_budget=(name in ("lapidary_wheel.json", "jewelers_bench.json")))
        if args.phase in ("v3", "v4"):
            for name in ("jewelers_pliers_held.json", "fine_pliers_held.json"):
                check_block_model(ASSETS / "models/item" / name, errors, enforce_budget=False)
        check_geo("lapidary_wheel", ASSETS / "textures/block/station_lapidary_wheel.png", errors)
        check_geo("jewelers_bench", ASSETS / "textures/block/station_jewelers_bench.png", errors)
        check_geo("bench_tools", ASSETS / "textures/block/bench_tools_sheet.png", errors)
        check_rig_contracts(["lapidary_wheel", "jewelers_bench", "bench_tools"], errors)
        java_files = (
            list((JAVA_CLIENT / "render").glob("*.java"))
            + list((JAVA_CLIENT / "workstation/render").glob("*.java"))
            + [
                JAVA_CLIENT / "workstation/WorkEffects.java",
                JAVA_CLIENT / "workstation/WheelBehavior.java",
                JAVA_CLIENT / "workstation/BenchBehavior.java",
            ]
        )
        if args.phase in ("v3", "v4"):
            java_files.append(JAVA_CLIENT / "JewelryColors.java")
        if args.phase == "v4":
            java_files += list((JAVA_CLIENT / "screen").glob("*.java"))
            java_files += [
                JAVA_CLIENT / "workstation/FolioOverlay.java",
                JAVA_CLIENT / "workstation/DrawerOverlay.java",
                JAVA_CLIENT / "workstation/InspectionOverlay.java",
                JAVA_CLIENT / "workstation/WorkstationBehavior.java",
                JAVA_CLIENT / "guide/GuideCard.java",
                JAVA_CLIENT / "guide/KeysCard.java",
                JAVA_CLIENT / "ClientEvents.java",
                JAVA_CLIENT / "StationNotices.java",
            ]
        check_java_hex_literals(java_files, errors)
        check_references(args.phase, errors)
    else:
        # Full mode
        for p in sorted((ASSETS / "textures").rglob("*.png")):
            rel = p.relative_to(ASSETS / "textures").as_posix()
            check_palette(rel, p, errors)
        for p in sorted((ASSETS / "models/block").glob("*.json")):
            check_block_model(p, errors, enforce_budget=True)
        for name in ("jewelers_pliers_held.json", "fine_pliers_held.json"):
            check_block_model(ASSETS / "models/item" / name, errors, enforce_budget=False)
        check_geo("lapidary_wheel", ASSETS / "textures/block/station_lapidary_wheel.png", errors)
        check_geo("jewelers_bench", ASSETS / "textures/block/station_jewelers_bench.png", errors)
        check_geo("bench_tools", ASSETS / "textures/block/bench_tools_sheet.png", errors)
        check_rig_contracts(["lapidary_wheel", "jewelers_bench", "bench_tools"], errors)
        java_files = (
            list((JAVA_CLIENT / "render").glob("*.java"))
            + list((JAVA_CLIENT / "workstation/render").glob("*.java"))
            + list((JAVA_CLIENT / "screen").glob("*.java"))
            + [
                JAVA_CLIENT / "workstation/WorkEffects.java",
                JAVA_CLIENT / "workstation/WheelBehavior.java",
                JAVA_CLIENT / "workstation/BenchBehavior.java",
                JAVA_CLIENT / "workstation/FolioOverlay.java",
                JAVA_CLIENT / "workstation/DrawerOverlay.java",
                JAVA_CLIENT / "workstation/InspectionOverlay.java",
                JAVA_CLIENT / "workstation/WorkstationBehavior.java",
                JAVA_CLIENT / "guide/GuideCard.java",
                JAVA_CLIENT / "guide/KeysCard.java",
                JAVA_CLIENT / "ClientEvents.java",
                JAVA_CLIENT / "StationNotices.java",
                JAVA_CLIENT / "JewelryColors.java",
            ]
        )
        check_java_hex_literals(java_files, errors)
        check_references(args.phase, errors)

    if errors:
        print(f"lint_art.py ({args.phase}): {len(errors)} finding(s):")
        for e in errors:
            print("  " + e)
        return 1
    print(f"lint_art.py ({args.phase}): OK (0 findings)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
