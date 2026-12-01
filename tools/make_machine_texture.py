#!/usr/bin/env python3
"""Paints the Grading Station MACHINE texture sheet (everything that is not the wooden table: front readout strip, plinth, well floor, output pad,
rails, gantry post, foot, head, status strip, lens collar and lens) and points those model faces at it.
Writes textures/block/grading_station_machine.png (+ _lit.png, the sheet used while the machine works: glowing lens and status strip),
models/block/grading_station_lit.json, docs/grading_station_machine_map.png and docs/MACHINE_TEXTURE.md (the exact pixel box of every face).
Every face gets its own box, packed with a 1 px gutter. Model uv = pixels * 16 / sheet size. Run tools/make_table_texture.py for the table."""
import json, math, os
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, "..", "src", "main", "resources", "assets", "cardbound"); DOCS = os.path.join(HERE, "..", "docs")
SIZE = 64
# component by element size (x, y, z in 1/16 block) -> name
COMP = {(12, 2, 0.5): "front_strip", (12, 1, 14): "plinth", (2, 1, 14): "rail_long", (8, 1, 2): "rail_short", (2.5, 9, 3): "post", (3.5, 1, 4): "foot",
        (10.5, 3, 6): "head", (7, 1, 0.5): "status", (4, 0.5, 4): "collar", (2.5, 0.25, 2.5): "lens"}
OLD = ("#side", "#base", "#front", "#pad", "#cap", "#lens")
rng = np.random.default_rng(5)

def face_size(size, face):
    sx, sy, sz = size
    return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}[face]

def region_name(comp, face, e):
    if comp == "plinth" and face == "up": return "plinth_well_floor" if e["faces"]["up"].get("uv") == [4, 3, 12, 13] else "plinth_output_pad"
    return f"{comp}_{face}"

def collect():
    """Every face of every machine element in the three models -> {region name: (w, h)}"""
    regions = {}
    for rel in ("models/block/grading_station.json", "models/block/grading_station_extension.json", "models/item/grading_station.json"):
        for e in json.load(open(os.path.join(ROOT, rel)))["elements"]:
            if not any(f["texture"] in OLD for f in e["faces"].values()): continue
            size = tuple(round(b - a, 2) for a, b in zip(e["from"], e["to"])); size = tuple(int(v) if v == int(v) else v for v in size)
            comp = COMP[size]
            for f in e["faces"]: regions[region_name(comp, f, e)] = face_size(size, f)
    return regions

def pack(regions):
    """Shelf packing, tallest first, 1 px gutter. Returns {name: (x, y, w, h)} with the allocated whole-pixel size."""
    items = sorted(regions.items(), key=lambda kv: (-math.ceil(kv[1][1]), -math.ceil(kv[1][0]), kv[0]))
    out, x, y, shelf = {}, 0, 0, 0
    for name, (w, h) in items:
        aw, ah = math.ceil(w), math.ceil(h)
        if x + aw > SIZE: x, y, shelf = 0, y + shelf + 1, 0
        out[name] = (x, y, aw, ah); x += aw + 1; shelf = max(shelf, ah)
    assert y + shelf <= SIZE, "sheet too small"
    return out

# ------------------------------------------------------------------ painting
def clip(a): return np.clip(a, 0, 255).astype(np.uint8)
def fill(w, h, c, n=3):
    a = np.tile(np.array(c, float), (h, w, 1)); return a + rng.uniform(-n, n, (h, w, 1))
STEEL, DARK, COPPER, TEAL = (178, 182, 188), (72, 72, 80), (176, 100, 66), (111, 195, 167)

def metal(w, h, c=STEEL, brushed=True):
    a = fill(w, h, c, 2)
    if brushed:
        for r in range(h): a[r] += rng.uniform(-4, 4)
    if h >= 3: a[0] += 16; a[-1] -= 22
    if w >= 3: a[:, 0] += 6; a[:, -1] -= 8
    return a

def paint(name, w, h, lit):
    comp, _, face = name.rpartition("_")
    if name == "plinth_well_floor":
        a = fill(w, h, (20, 24, 28), 2)
        for gx in range(1, w, 2): a[:, gx] += 7
        for gy in range(1, h, 2): a[gy, :] += 7
        a[3:-3, 3:-3] += 5                                                                            # the well itself, a touch lighter, the rails cover the rest
        return a
    if name == "plinth_output_pad":
        a = fill(w, h, (16, 17, 22), 2); a[0, :] = a[-1, :] = a[:, 0] = a[:, -1] = (46, 130, 90); a[1:-1, 1] = a[1:-1, -2] = (26, 60, 48)
        a[1, 1:-1] = a[-2, 1:-1] = (26, 60, 48); return a
    if name.startswith("front_strip"):
        a = metal(w, h, DARK)
        if face == "north":
            for sx in range(1, 4): a[:, sx * 3 - 0 if sx * 3 < w else w - 1] -= 30                    # four notches for the four stages
            a[0, :] = a[-1, :] = (30, 30, 36)
            for sx in range(4): a[1:-1, sx * 3 + 0] = a[1:-1, sx * 3 + 0]
            for sx in range(0, w, 3): a[:, sx:sx + 2] = (34, 74, 58) if (h > 1) else a[:, sx:sx + 2]   # dim green segments, lit by the renderer
            a[0, :] = a[-1, :] = (26, 26, 32)
        return a
    if comp == "plinth": return metal(w, h)
    if comp in ("rail_long", "rail_short"):
        a = metal(w, h)
        if face == "up" and w >= 2: a[:, w // 2] -= 14                                                # a groove along the rail
        return a
    if comp == "post":
        a = metal(w, h, DARK)
        for r in (1, h - 2): a[r] -= 14
        a[h // 2 - 1: h // 2 + 1, :] += 10
        if face in ("north", "south"): a[1, 1] = a[h - 2, w - 2] = (150, 150, 158)                     # rivets
        return a
    if comp == "foot": return metal(w, h)
    if comp == "head":
        if face == "up":
            a = metal(w, h, (58, 58, 66))
            for r in range(1, h - 1, 2): a[r, 2:w - 2] -= 22                                            # vents
            return a
        if face == "down": return metal(w, h, (50, 50, 58), brushed=False)
        if face == "north":
            a = metal(w, h, STEEL); a[:, 0] -= 10; a[:, -1] -= 10; a[h // 2, :] -= 14; return a
        return metal(w, h, (96, 98, 106))
    if comp == "status":
        a = fill(w, h, (150, 230, 205) if lit else TEAL, 3)
        if face == "north": a[0] += 14; a[-1] -= 16; a[:, 0] -= 22; a[:, -1] -= 22; a[:, 2] -= 20; a[:, 4] -= 20 if w > 5 else 0
        return a
    if comp == "collar":
        a = fill(w, h, COPPER, 3)
        if face == "down" and w >= 3:
            a[0, :] += 18; a[:, 0] += 18; a[-1, :] -= 28; a[:, -1] -= 28
        return a
    if comp == "lens":
        if face == "down":
            a = fill(w, h, (190, 255, 215) if lit else (34, 118, 76), 4)
            cx, cy = (w - 1) / 2, (h - 1) / 2
            for yy in range(h):
                for xx in range(w):
                    d = max(abs(xx - cx), abs(yy - cy))
                    if d > 1.1: a[yy, xx] = COPPER
                    elif d < 0.6: a[yy, xx] = (255, 255, 255) if lit else (150, 255, 200)
            return a
        return fill(w, h, COPPER, 3)
    return fill(w, h, (255, 0, 255))

def make_sheet(layout, regions, lit):
    sheet = np.zeros((SIZE, SIZE, 4), np.uint8)
    for name, (x, y, aw, ah) in layout.items():
        sheet[y:y + ah, x:x + aw, :3] = clip(paint(name, aw, ah, lit)); sheet[y:y + ah, x:x + aw, 3] = 255
    return sheet

def guide(sheet, layout):
    S = 8; im = Image.fromarray(sheet, "RGBA").resize((SIZE * S, SIZE * S), Image.NEAREST)
    bg = Image.new("RGBA", im.size, (40, 40, 48, 255)); d = ImageDraw.Draw(bg)
    for y in range(0, SIZE * S, S * 2):
        for x in range(0, SIZE * S, S * 2):
            if (x // (S * 2) + y // (S * 2)) % 2: d.rectangle([x, y, x + S * 2 - 1, y + S * 2 - 1], fill=(52, 52, 60, 255))
    bg.alpha_composite(im); d = ImageDraw.Draw(bg)
    pal = {"front_strip": (255, 170, 60), "plinth": (255, 90, 90), "rail_long": (255, 230, 90), "rail_short": (200, 255, 90), "post": (90, 255, 160), "foot": (90, 255, 255),
           "head": (90, 160, 255), "status": (190, 120, 255), "collar": (255, 120, 220), "lens": (255, 255, 255)}
    for name, (x, y, aw, ah) in layout.items():
        comp = next(c for c in sorted(pal, key=len, reverse=True) if name.startswith(c))
        d.rectangle([x * S, y * S, (x + aw) * S - 1, (y + ah) * S - 1], outline=pal[comp], width=1)
        if aw >= 8 and ah >= 3: d.text((x * S + 3, y * S + 2), name.replace(comp + "_", ""), fill=pal[comp])
    yy = SIZE * S - 16 * len(pal) // 2 - 12
    for i, (c, col) in enumerate(pal.items()): d.text((8 + (i % 5) * 100, SIZE * S - 36 + (i // 5) * 14), c, fill=col)
    bg.convert("RGB").save(os.path.join(DOCS, "grading_station_machine_map.png"))

def retarget(path, layout, regions, lit_texture=None):
    d = json.load(open(path)); k = 16 / SIZE
    for e in d["elements"]:
        if not any(f["texture"] in OLD for f in e["faces"].values()): continue
        size = tuple(round(b - a, 2) for a, b in zip(e["from"], e["to"])); size = tuple(int(v) if v == int(v) else v for v in size); comp = COMP[size]
        for f in e["faces"]:
            nm = region_name(comp, f, e); x, y, aw, ah = layout[nm]; w, h = regions[nm]
            e["faces"][f] = {"texture": "#machine", "uv": [x * k, y * k, (x + w) * k, (y + h) * k]}
    for slot in ("side", "base", "front", "pad", "lens", "cap"): d["textures"].pop(slot, None)
    d["textures"]["machine"] = "cardbound:block/grading_station_machine"
    json.dump(d, open(path, "w"), indent=2)

if __name__ == "__main__":
    regions = collect(); layout = pack(regions)
    for lit, fn in ((False, "grading_station_machine.png"), (True, "grading_station_machine_lit.png")):
        Image.fromarray(make_sheet(layout, regions, lit), "RGBA").save(os.path.join(ROOT, "textures", "block", fn))
    guide(make_sheet(layout, regions, False), layout)
    for rel in ("models/block/grading_station.json", "models/block/grading_station_extension.json", "models/item/grading_station.json"): retarget(os.path.join(ROOT, rel), layout, regions)
    json.dump({"parent": "cardbound:block/grading_station", "textures": {"machine": "cardbound:block/grading_station_machine_lit"}}, open(os.path.join(ROOT, "models/block/grading_station_lit.json"), "w"), indent=2)
    with open(os.path.join(DOCS, "MACHINE_TEXTURE.md"), "w") as f:
        f.write("# Grading Station machine texture\n\n`textures/block/grading_station_machine.png`, 64x64. `grading_station_machine_lit.png` is the same sheet with the lens and status strip glowing (used while the machine works).\n"
                "Model uv = pixels / 4. The picture `grading_station_machine_map.png` shows the boxes. Every face has its own box (x, y, width, height in pixels):\n\n| Face | x | y | w | h |\n|---|---|---|---|---|\n")
        for nm, (x, y, aw, ah) in sorted(layout.items()): f.write(f"| {nm} | {x} | {y} | {regions[nm][0]} | {regions[nm][1]} |\n")
    print("regions", len(layout), "used rows to", max(y + h for (_, y, _, h) in layout.values()), "of", SIZE)
