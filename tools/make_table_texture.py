#!/usr/bin/env python3
"""Paints the Grading Station's table texture (64x64) and points the table's wood faces at it.
Run from anywhere. Writes: textures/block/grading_station_table.png, docs/grading_station_table_map.png (labelled guide, 8x),
and rewrites the wood faces of models block/grading_station, block/grading_station_extension and item/grading_station.

THE MAP (pixels on the 64x64 sheet; JSON uv = pixels / 4, because model uv is always 0..16 whatever the texture size):
  SLAB  (16 wide x 3 high x 16 deep, the table top; used by both blocks)   rows y 0..19
      top     x16..32 y0..16     bottom x32..48 y0..16
      west    x0..16  y16..19    north  x16..32 y16..19   east x32..48 y16..19   south x48..64 y16..19
  LEG   (3 x 10 x 3, all four legs share it)                               rows y 20..33
      bottom  x6..9   y20..23
      west    x0..3   y23..33    north x3..6  y23..33     east x6..9 y23..33     south x9..12 y23..33
The top face of the slab is a 16x16 plank pattern; the slab is 15.5 deep, so the last half pixel is cropped.
Everything else on the machine (rim, pad, front strip, gantry) keeps its own small textures."""
import json, os
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, "..", "src", "main", "resources", "assets", "cardbound")
TEX = os.path.join(ROOT, "textures", "block", "grading_station_table.png"); MAP = os.path.join(HERE, "..", "docs", "grading_station_table_map.png")
R = {  # name: (x0, y0, x1, y1) in sheet pixels
    "slab_top": (16, 0, 32, 16), "slab_bottom": (32, 0, 48, 16), "slab_west": (0, 16, 16, 19), "slab_north": (16, 16, 32, 19), "slab_east": (32, 16, 48, 19), "slab_south": (48, 16, 64, 19),
    "leg_bottom": (6, 20, 9, 23), "leg_west": (0, 23, 3, 33), "leg_north": (3, 23, 6, 33), "leg_east": (6, 23, 9, 33), "leg_south": (9, 23, 12, 33)}
rng = np.random.default_rng(11)
BASE = np.array((184, 138, 82)); LIGHT = np.array((208, 164, 104)); DARK = np.array((150, 108, 62)); SEAM = np.array((104, 72, 40)); UNDER = np.array((128, 90, 52))

def clip(c): return np.clip(c, 0, 255).astype(np.uint8)

def planks(w, h, rows, horizontal=True):
    """Plank pattern: `rows` planks, grain along the plank, a dark seam between planks, each plank a little lighter or darker."""
    img = np.zeros((h, w, 3), float)
    n = h if horizontal else w; length = w if horizontal else h
    edges = np.linspace(0, n, rows + 1).astype(int)
    for i in range(rows):
        shade = rng.uniform(-10, 10); lo, hi = edges[i], edges[i + 1]
        for k in range(lo, hi):
            row = BASE + shade + rng.uniform(-5, 5)
            if k == lo: row = SEAM
            elif k == lo + 1: row = LIGHT + shade * .5
            line = np.tile(row, (length, 1))
            # grain streaks: short darker runs along the plank
            x = rng.integers(0, length)
            for _ in range(rng.integers(1, 3)):
                s = rng.integers(2, 7); line[(x + np.arange(s)) % length] -= rng.integers(10, 20); x = rng.integers(0, length)
            if horizontal: img[k, :, :] = line
            else: img[:, k, :] = line
        # a nail on each end of the plank
    return img

def paint():
    sheet = np.zeros((64, 64, 4), np.uint8)
    def put(name, arr):
        x0, y0, x1, y1 = R[name]; sheet[y0:y1, x0:x1, :3] = clip(arr[: y1 - y0, : x1 - x0]); sheet[y0:y1, x0:x1, 3] = 255
    top = planks(16, 16, 4); top[:, 0] += 6; top[:, 15] -= 10                                    # soft light on the left edge, darker on the right
    for (yy, xx) in ((2, 5), (10, 11)): top[yy, xx] = SEAM + 20; top[yy, xx + 1] = SEAM + 35     # two nails / knots
    put("slab_top", top)
    bot = planks(16, 16, 4) - 26; put("slab_bottom", bot)
    for n in ("west", "north", "east", "south"):
        side = planks(16, 3, 1); side[0] += 18; side[1] += 0; side[2] -= 16                       # lit top edge, shaded bottom edge
        put("slab_" + n, side)
    for n in ("west", "north", "east", "south"):
        leg = np.zeros((10, 3, 3), float)
        for c in range(3): leg[:, c] = BASE + (4 if c == 0 else 0) - (8 if c == 2 else 0) + rng.uniform(-6, 6)
        for _ in range(3): c = rng.integers(0, 3); r = rng.integers(0, 6); leg[r:r + rng.integers(2, 5), c] -= 14
        leg[0] += 10; leg[9] -= 22                                                                # a lit top where it meets the slab, a worn foot
        put("leg_" + n, leg)
    put("leg_bottom", np.full((3, 3, 3), UNDER, float) + rng.uniform(-6, 6, (3, 3, 3)))
    return sheet

def guide(sheet):
    S = 8; im = Image.fromarray(sheet, "RGBA").resize((64 * S, 64 * S), Image.NEAREST)
    bg = Image.new("RGBA", im.size, (40, 40, 48, 255))
    for y in range(0, 64 * S, S * 2):
        for x in range(0, 64 * S, S * 2):
            if (x // (S * 2) + y // (S * 2)) % 2: ImageDraw.Draw(bg).rectangle([x, y, x + S * 2 - 1, y + S * 2 - 1], fill=(52, 52, 60, 255))
    bg.alpha_composite(im); d = ImageDraw.Draw(bg)
    for g in range(0, 65, 16): d.line([(g * S, 0), (g * S, 64 * S)], fill=(255, 255, 255, 70)); d.line([(0, g * S), (64 * S, g * S)], fill=(255, 255, 255, 70))
    for name, (x0, y0, x1, y1) in R.items():
        col = (255, 90, 90) if name.startswith("slab") else (90, 200, 255)
        d.rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], outline=col, width=2)
        label = name.replace("slab_", "").replace("leg_", "")
        d.text((x0 * S + 4, y0 * S + 3) if (y1 - y0) * S > 24 else (x0 * S + 4, y0 * S + 2), label, fill=col + (255,))
    d.text((8, 22 * S + 3 * S - 4 + 20 * 0), "", fill=(255, 255, 255))
    d.text((8, 36 * S), "RED = table top slab (16 x 3 x 16): top, bottom, 4 sides", fill=(255, 90, 90))
    d.text((8, 36 * S + 14), "BLUE = leg (3 x 10 x 3): all four legs share it", fill=(90, 200, 255))
    d.text((8, 36 * S + 28), "64 x 64 px. Model uv = pixels / 4. Empty space is free.", fill=(220, 220, 220))
    bg.convert("RGB").save(MAP)

def uvs(prefix, e_faces):
    out = {}
    for f in e_faces:
        key = prefix + "_" + {"up": "top", "down": "bottom"}.get(f, f)
        if key in R: x0, y0, x1, y1 = R[key]; out[f] = [x0 / 4, y0 / 4, x1 / 4, y1 / 4]
    return out

def retarget(path):
    d = json.load(open(path)); d["textures"]["table"] = "cardbound:block/grading_station_table"; d["textures"]["particle"] = "cardbound:block/grading_station_table"
    d["textures"].pop("wood", None)
    for e in d["elements"]:
        if not all(v["texture"] == "#wood" for v in e["faces"].values()): continue
        size = [round(b - a, 2) for a, b in zip(e["from"], e["to"])]
        prefix = "leg" if size == [3, 10, 3] else "slab"
        m = uvs(prefix, e["faces"])
        for f in list(e["faces"]):
            if f in m:
                e["faces"][f] = {"texture": "#table", "uv": m[f]}
                if prefix == "slab" and size[2] < 16:
                    u = e["faces"][f]["uv"]
                    if f in ("west", "east"): u[2] = u[0] + size[2] / 4
                    if f in ("up", "down"): u[3] = u[1] + size[2] / 4
            else: del e["faces"][f]                                                                   # a face the map has no room for (a leg's top: hidden under the slab)
    json.dump(d, open(path, "w"), indent=2)

if __name__ == "__main__":
    sheet = paint(); Image.fromarray(sheet, "RGBA").save(TEX); guide(sheet)
    for rel in ("models/block/grading_station.json", "models/block/grading_station_extension.json", "models/item/grading_station.json"): retarget(os.path.join(ROOT, rel))
    print("wrote", TEX, "and", MAP)
