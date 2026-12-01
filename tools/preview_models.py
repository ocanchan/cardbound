#!/usr/bin/env python3
"""Preview of the shelf / lectern / deck box models with a real depth buffer (still NOT Minecraft's renderer: flat colours per texture slot).
Green = real binder / card geometry placed where the game will draw it (not part of the model). Also runs overlap checks and exits with an error if
a binder would clip the shelf or the book would clip the lectern. Usage: preview_models.py out.png           (shelf, lectern, current deck box)
       preview_models.py --deck out.png      (the four deck box options, closed on top and open below)"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "cardbound", "models")
COL = {"base": (150, 110, 66), "front": (170, 128, 78), "sides": (176, 134, 82), "wood": (184, 140, 84), "inner": (115, 82, 51), "top": (205, 158, 97), "page": (242, 235, 205), "leather": (64, 115, 190), "body": (140, 190, 242),
       "trim": (242, 199, 64), "cards": (247, 247, 247), "inside": (70, 70, 78), "ghost": (70, 190, 100), "card": (240, 120, 80)}
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
LIGHT = np.array([-.35, .85, -.4]); LIGHT /= np.linalg.norm(LIGHT)

def rot_x(p, r):
    if not r: return p
    o, th = r["origin"], np.radians(r["angle"]); dy, dz = p[1] - o[1], p[2] - o[2]
    return np.array((p[0], o[1] + dy * np.cos(th) - dz * np.sin(th), o[2] + dy * np.sin(th) + dz * np.cos(th)))

def faces_of(e, slot_override=None):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]; r = e.get("rotation")
    P = lambda x, y, z: rot_x(np.array((x, y, z), float), r)
    quad = {"north": [P(x1, y0, z0), P(x0, y0, z0), P(x0, y1, z0), P(x1, y1, z0)], "south": [P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1)],
            "west": [P(x0, y0, z0), P(x0, y0, z1), P(x0, y1, z1), P(x0, y1, z0)], "east": [P(x1, y0, z1), P(x1, y0, z0), P(x1, y1, z0), P(x1, y1, z1)],
            "up": [P(x0, y1, z1), P(x1, y1, z1), P(x1, y1, z0), P(x0, y1, z0)], "down": [P(x0, y0, z0), P(x1, y0, z0), P(x1, y0, z1), P(x0, y0, z1)]}
    for f, q in quad.items():
        if f not in e["faces"]: continue
        n = rot_x(np.array(NORMAL[f], float) + (np.array(r["origin"]) if r else 0), r) - (np.array(r["origin"]) if r else 0) if r else np.array(NORMAL[f], float)
        yield q, n, slot_override or e["faces"][f]["texture"][1:]

def render(elements, w=520, h=520, az=38, el=26, scale=21.0, center=(8, 8, 8)):
    a, t = np.radians(az), np.radians(el)
    v = np.array((-np.sin(a) * np.cos(t), np.sin(t), -np.cos(a) * np.cos(t)))      # towards the viewer (front = north = -z, from the left)
    f = -v; rr = np.cross(f, (0, 1, 0)); rr /= np.linalg.norm(rr); uu = np.cross(rr, f)
    img = np.full((h, w, 3), 255, np.uint8); zb = np.full((h, w), 1e9)
    c = np.array(center, float)
    for e, slot in elements:
        for q, n, s in faces_of(e, slot):
            if np.dot(n, v) <= 1e-6: continue
            shade = 0.45 + 0.55 * max(0.0, float(np.dot(n / np.linalg.norm(n), LIGHT)))
            col = np.array(COL[s]) * shade
            pts = [((p - c) @ rr * scale + w / 2, h / 2 - (p - c) @ uu * scale, (p - c) @ f) for p in q]
            for tri in ((0, 1, 2), (0, 2, 3)):
                (x0, y0, d0), (x1, y1, d1), (x2, y2, d2) = (pts[i] for i in tri)
                den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
                if abs(den) < 1e-9: continue
                xs, ys = np.meshgrid(np.arange(max(0, int(min(x0, x1, x2))), min(w, int(max(x0, x1, x2)) + 1)), np.arange(max(0, int(min(y0, y1, y2))), min(h, int(max(y0, y1, y2)) + 1)))
                px, py = xs + .5, ys + .5
                l0 = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / den; l1 = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / den; l2 = 1 - l0 - l1
                m = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
                d = l0 * d0 + l1 * d1 + l2 * d2 - 1e-4
                ok = m & (d < zb[ys, xs]); zb[ys[ok], xs[ok]] = d[ok]; img[ys[ok], xs[ok]] = col.astype(np.uint8)
    return Image.fromarray(img)

def deck_options(path):
    W = 400; sheet = Image.new("RGB", (W * 4, W * 2), (255, 255, 255)); d = ImageDraw.Draw(sheet)
    for n in range(1, 5):
        for r, kind in enumerate(("closed", "open")):
            els = [(e, None) for e in load(f"item/deck_box_options/opt{n}_{kind}.json")]
            im = render(els, w=W, h=W, center=(8, 6, 8), scale=24.0); sheet.paste(im, ((n - 1) * W, r * W))
            d.text(((n - 1) * W + 12, r * W + 8), f"option {n}, {kind}", fill=(0, 0, 0))
    sheet.save(path)

def load(rel): return json.load(open(os.path.join(A, rel)))["elements"]
def box(a, b, rot=None, faces=("north", "south", "east", "west", "up", "down")):
    e = {"from": list(a), "to": list(b), "faces": {k: {"texture": "#x"} for k in faces}}
    if rot: e["rotation"] = rot
    return e

if sys.argv[1:2] == ["--deck"]:
    deck_options(sys.argv[2]); print("wrote the deck option preview"); sys.exit(0)

# ---- the REAL binder (closed model), standing spine-out in a shelf slot
BINDER = load("item/binder3d/closed.json") if False else json.load(open(os.path.join(A, "item", "binder3d", "closed.json")))["elements"]
def binder_in_slot(cx, spine_z=2.5):
    out = []
    for e in BINDER:
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        wx0, wx1 = cx + (z0 - 8.02), cx + (z1 - 8.02); wz0, wz1 = spine_z + (x0 - 2.92), spine_z + (x1 - 2.92)
        out.append(box((wx0, y0 - 0.45, wz0), (wx1, y1 - 0.45, wz1)))
    return out
SLOTS = 4
slot_x = [1 + 14 / SLOTS * (i + .5) for i in range(SLOTS)]

def aabb(e): return np.array(e["from"], float), np.array(e["to"], float)
def overlap(a, b, eps=1e-6):
    (a0, a1), (b0, b1) = aabb(a), aabb(b)
    return bool(np.all(a1 - eps > b0) and np.all(b1 - eps > a0))

# ---- shelf check: every real binder box must be clear of every shelf element, and of its neighbours
shelf = load("block/binder_shelf.json"); problems = []
bs = [binder_in_slot(cx) for cx in slot_x]
for i, binder in enumerate(bs):
    for be in binder:
        for se in shelf:
            if overlap(be, se): problems.append(f"binder {i} clips the shelf {se['from']}->{se['to']}")
        for j in range(i + 1, SLOTS):
            for oe in bs[j]:
                if overlap(be, oe): problems.append(f"binder {i} clips binder {j}")

# ---- lectern check: the book (real boards, 0.84 scale) and the cards, in the panel's own (pre-tilt) space, against the lip and the panel
TILT = {"origin": [8, 13, 8], "axis": "x", "angle": -22.5}
BOOK_Y, S = 13.55, 0.84
def book_box(xb0, xb1, yb0, yb1, zb0, zb1):       # book model coordinates (x across, y up the page, z thickness) -> lectern pre-tilt coordinates
    return box((8 + (xb0 - 8) * S, BOOK_Y + (zb0 - 7.5) * S, 3.54 + (yb0 - 1.5) * S), (8 + (xb1 - 8) * S, BOOK_Y + (zb1 - 7.5) * S, 3.54 + (yb1 - 1.5) * S), rot=TILT)
real_book = [book_box(-1, 8, 1.5, 14.5, 7.5, 8.0), book_box(8, 17, 1.5, 14.5, 7.5, 8.0)]
SK_W, SK_H, PX, PY, SX0, SY0 = 2.25, 3.375, 2.625, 3.75, 0.5, -5.4375
cards = []
for side in (0, 1):
    for p in range(9):
        cx = (SX0 if side else -(SX0 + 2 * PX + SK_W)) + (p % 3) * PX + SK_W / 2; cy = SY0 + (p // 3) * PY + SK_H / 2
        xm, ym = 8 + cx, 8 - cy
        cards.append(book_box(xm - SK_W * .45, xm + SK_W * .45, ym - SK_H * .47, ym + SK_H * .47, 8.3, 8.62))
lect = load("block/binder_lectern.json")
lip, panel = lect[4], lect[3]
for e in real_book + cards:
    if overlap(e, lip): problems.append("the book or a card clips the lectern lip")
    if e["from"][1] < panel["to"][1] - 1e-6: problems.append("the book is inside the lectern panel")
(lectern_open) = load("block/binder_lectern_open.json")
for e in lectern_open[5:]:
    if e["from"][1] < panel["to"][1] - 1e-6: problems.append("a model board is inside the lectern panel")
    if overlap(e, lip): problems.append("a model board clips the lip")

def tagged(els, slot=None): return [(e, slot) for e in els]
panels = [("binder shelf, 4 real binders (green)", tagged(shelf) + [(e, "ghost") for b in bs for e in b], (8, 8, 8)),
          ("lectern, empty", tagged(lect), (8, 8, 8)),
          ("lectern, real open binder + cards", tagged(lect) + [(e, "ghost") for e in real_book] + [(e, "card") for e in cards], (8, 8, 8))]
W = 520; sheet = Image.new("RGB", (W * 3, W * 2 + 0), (255, 255, 255)); d = ImageDraw.Draw(sheet)
for k, (title, els, ctr) in enumerate(panels):
    im = render(els, w=W, h=W, center=ctr, scale=21.0 if k < 3 else 30.0); x, y = (k % 3) * W, (k // 3) * W
    sheet.paste(im, (x, y)); d.text((x + 12, y + 8), title, fill=(0, 0, 0))
sheet.save(sys.argv[1] if len(sys.argv) > 1 else "preview.png")
if problems:
    print("PROBLEMS:"); [print(" -", p) for p in sorted(set(problems))]; sys.exit(1)
print("checks passed: no binder clips the shelf or its neighbours; the book and cards do not clip the lectern")
