#!/usr/bin/env python3
"""Playmat art. Run from the project root:  python3 tools/make_playmat_art.py

Standard playmat (option C, dyeable cloth), 512x512, two layers, both tinted in game (DisplayClientSetup):
  textures/block/playmat.png        grey-scale woven cloth, tint index 0 = the dye colour. The slots are 10% darker. No border.
  textures/block/playmat_lines.png  slot outlines, tint index 1 = dark or bright by PlaymatBlock.outlineFor. Drawn at 50% alpha.
  The outline GEOMETRY is the existing art (kept: PlaymatBlock.UV is measured off it). Only its alpha is changed, once.
Fancy playmat (option A, navy, not dyeable), 64x64, one layer, no tint:
  textures/block/fancy_playmat.png  card-back navy, gold studs, gold slot outlines. Slot rectangles match the standard mat's slots.
"""
import numpy as np
from PIL import Image
from scipy import ndimage

TEX = "src/main/resources/assets/cardbound/textures/block/"

def hexc(h, a=255):
    h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)

# ---------- standard mat (C) ----------
lines = np.array(Image.open(TEX + "playmat_lines.png").convert("RGBA"))
alpha = lines[..., 3].astype(float)
solid = alpha > 0
# slot interiors = everything a flood from the edge cannot reach; the location slot is open at the top, so close it first
closed = solid.copy(); closed[0, :] = True
outside = ndimage.label(~closed)[0]
edge_ids = set(np.unique(np.concatenate([outside[0, :], outside[-1, :], outside[:, 0], outside[:, -1]]))) - {0}
interior = (~closed) & ~np.isin(outside, list(edge_ids))
interior |= solid & (ndimage.binary_dilation(interior, iterations=2))   # under the outline too, so no light gap
if alpha.max() > 200:                                                    # idempotent: halve the alpha only once
    lines[..., 3] = np.round(alpha * 0.5).astype(np.uint8)
    Image.fromarray(lines, "RGBA").save(TEX + "playmat_lines.png")

S = 8                                                                    # 512 / 64
cloth = np.full((512, 512), 255.0)
weave = 255 * (1 - 0.12)
for k in range(8):
    p = (3 + 8 * k) * S
    cloth[p:p + S, :] = weave
    cloth[:, p:p + S] = weave
cloth[interior] *= 0.90
g = np.round(cloth).astype(np.uint8)
Image.fromarray(np.dstack([g, g, g, np.full_like(g, 255)]), "RGBA").save(TEX + "playmat.png")

# ---------- fancy mat (A) ----------
SLOTS = [(13, 35, 15, 23), (35, 35, 15, 23), (4, 9, 15, 23)]
a = Image.new("RGBA", (64, 64), hexc("#14143a"))
def box(i0, i1, c):
    for x in range(i0, i1):
        for y in range(i0, i1): a.putpixel((x, y), c)
box(1, 63, hexc("#2e2e7a")); box(3, 61, hexc("#1d1d55")); box(4, 60, hexc("#262668"))
gold = hexc("#ffd24d"); dark = hexc("#14143a")
for cx, cy in [(3, 3), (58, 3), (3, 58), (58, 58)]:
    for i in range(3):
        for j in range(3): a.putpixel((cx + i, cy + j), gold)
for x, y, w, h in SLOTS:
    for i in range(1, w):
        for j in range(1, h):
            p = a.getpixel((x + i, y + j))
            a.putpixel((x + i, y + j), tuple(round(p[n] * 0.6 + dark[n] * 0.4) for n in range(3)) + (255,))
    for i in range(w + 1): a.putpixel((x + i, y), gold); a.putpixel((x + i, y + h), gold)
    for j in range(h + 1): a.putpixel((x, y + j), gold); a.putpixel((x + w, y + j), gold)
for y in range(8): a.putpixel((20, y), gold); a.putpixel((43, y), gold)
for x in range(20, 44): a.putpixel((x, 7), gold)
a.save(TEX + "fancy_playmat.png")
print("ok")
