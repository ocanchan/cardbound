#!/usr/bin/env python3
"""Models for: the binder shelf, the binder lectern (empty and with an open binder) and the new 3D deck box (closed and open).
Writes into src/main/resources/assets/cardbound/. The shelf and lectern get their art from make_furniture_art.py (run at the end); the old deck box options use vanilla textures.
Front of every block model = north (-z); the blockstates rotate it. Units: 1 = 1/16 block.

  binder_shelf   slots: wood (frame), inner (the inside faces)                      -> 4 binders (3 thick each) stand spine-out side by side (drawn later by a block entity renderer)
  binder_lectern slots: wood (base, post), top (reading panel), page, leather       -> leather is dyeable (tintindex 0), like the binder itself
  deck_box       slots: body (dyeable, tintindex 0), trim, cards, inside                    -> closed = lid on, open = lid standing up at the back, cards showing"""
import json, os, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "cardbound")
for d in ("models/block", "models/item", "blockstates"): os.makedirs(os.path.join(ROOT, d), exist_ok=True)

def w(rel, obj):
    with open(os.path.join(ROOT, rel), "w") as f: json.dump(obj, f, indent=2)

def cube(a, b, tex, tint=None, rot=None, **per_face):
    """A cuboid whose six faces use slot `tex`, except the faces named in per_face (slot name, or (slot, tint) )."""
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        slot = per_face.get(f, tex)
        if slot is None: continue                                   # None = leave the face out (hidden)
        face = {"texture": "#" + slot}
        if tint is not None and slot == tex: face["tintindex"] = tint
        faces[f] = face
    e = {"from": a, "to": b, "faces": faces}
    if rot: e["rotation"] = rot
    return e

def model(textures, elements, display=None):
    m = {"parent": "block/block", "textures": dict(textures, particle=list(textures.values())[0]), "elements": elements}
    if display: m["display"] = display
    return m

# ---------------------------------------------------------------- binder shelf
SHELF_TEX = {"wood": "minecraft:block/oak_planks", "inner": "minecraft:block/dark_oak_planks"}
shelf = [
    cube([0, 0, 15], [16, 16, 16], "wood", north="inner"),                                    # back panel
    cube([0, 0, 0], [1, 16, 15], "wood", east="inner"),                                       # left side
    cube([15, 0, 0], [16, 16, 15], "wood", west="inner"),                                     # right side
    cube([1, 0, 0], [15, 1, 15], "wood", up="inner"),                                         # floor
    cube([1, 15, 0], [15, 16, 15], "wood", down="inner"),                                     # top
    cube([1, 1, 0], [15, 2, 1], "wood"),                                                      # low lip at the front so binders do not slide out
]
w("models/block/binder_shelf.json", model(SHELF_TEX, shelf))
w("models/item/binder_shelf.json", {"parent": "cardbound:block/binder_shelf"})
w("blockstates/binder_shelf.json", {"variants": {f"facing={f}": ({"model": "cardbound:block/binder_shelf"} if y == 0 else {"model": "cardbound:block/binder_shelf", "y": y})
                                                 for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})

# ---------------------------------------------------------------- binder lectern
LECT_TEX = {"wood": "minecraft:block/spruce_planks", "top": "minecraft:block/oak_planks", "page": "minecraft:block/white_wool", "leather": "minecraft:block/blue_wool"}
BOOK_Y = 13.55                                                    # a hair above the panel top (13.5): no shared plane to flicker
TILT = {"origin": [8, 13, 8], "axis": "x", "angle": -22.5}       # the reading panel rises toward the back; everything on it uses the same turn
def lectern(with_binder):
    el = [
        cube([1, 0, 1], [15, 2, 15], "wood"),                                                 # base
        cube([5, 2, 5], [11, 12, 11], "wood"),                                                # post
        cube([5, 10, 5], [11, 12.5, 11], "wood", rot=TILT, up=None),                                   # stem under the slope (no gap at the back)
        cube([0, 12.5, 1], [16, 13.5, 15], "top", rot=TILT, up="top"),                        # the sloped reading panel
        cube([0, 13.5, 2], [16, 14.7, 3.2], "wood", rot=TILT),                                # lip that holds the book
    ]
    if with_binder:      # an open binder lying on the panel, scaled to fit (18-pixel spread x 0.84); the cards and the turning leaf come later
        el += [cube([0.44, BOOK_Y, 3.54], [8.0, BOOK_Y + 0.42, 14.46], "leather", tint=0, rot=TILT, up="page", down=None),   # left board
               cube([8.0, BOOK_Y, 3.54], [15.56, BOOK_Y + 0.42, 14.46], "leather", tint=0, rot=TILT, up="page", down=None),  # right board
               cube([7.7, BOOK_Y, 3.54], [8.3, BOOK_Y + 0.2, 14.46], "leather", tint=0, rot=TILT, down=None)]                # spine
    return model(LECT_TEX, el, {"gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]}, "fixed": {"rotation": [0, 180, 0], "scale": [0.5, 0.5, 0.5]},
                                "ground": {"scale": [0.4, 0.4, 0.4]}, "thirdperson_righthand": {"scale": [0.4, 0.4, 0.4]},
                                "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.45, 0.45, 0.45]}})
w("models/block/binder_lectern.json", lectern(False))
w("models/block/binder_lectern_open.json", lectern(True))
w("models/item/binder_lectern.json", {"parent": "cardbound:block/binder_lectern"})
var = {}
for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for hb, name in ((False, "binder_lectern"), (True, "binder_lectern_open")):
        e = {"model": "cardbound:block/" + name}
        if y: e["y"] = y
        var[f"facing={f},has_binder={'true' if hb else 'false'}"] = e
w("blockstates/binder_lectern.json", {"variants": var})

# ---------------------------------------------------------------- deck box (item): four options
DECK_TEX = {"body": "minecraft:block/white_concrete", "trim": "minecraft:block/gold_block", "cards": "minecraft:block/white_wool", "inside": "minecraft:block/gray_concrete"}
DECK_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.85, 0.85, 0.85]},
    "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 0], "scale": [0.75, 0.75, 0.75]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 1], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 1], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [0, 40, 0], "translation": [1, 3.5, 0], "scale": [0.55, 0.55, 0.55]},
    "firstperson_lefthand": {"rotation": [0, 40, 0], "translation": [1, 3.5, 0], "scale": [0.55, 0.55, 0.55]},
}
FACES = ("north", "south", "east", "west", "up", "down")

def carved(lo, hi, cutters, rot=None, tint=0):
    """The cuboid lo..hi with the cutter boxes taken out (a notch), as a list of elements. A face on the outside of the cuboid uses `body` (dyeable);
    a face that looks into a notch uses `inside`; faces buried inside the solid are left out."""
    pieces = [(list(lo), list(hi))]
    for c0, c1 in cutters:
        nxt = []
        for p0, p1 in pieces:
            o0 = [max(p0[i], c0[i]) for i in range(3)]; o1 = [min(p1[i], c1[i]) for i in range(3)]
            if any(o0[i] >= o1[i] for i in range(3)): nxt.append((p0, p1)); continue          # the cutter misses this piece
            cur0, cur1 = list(p0), list(p1)
            for ax in range(3):                                                                   # peel off what is outside the cutter, axis by axis
                if cur0[ax] < o0[ax]:
                    a1 = list(cur1); a1[ax] = o0[ax]; nxt.append((list(cur0), a1)); cur0[ax] = o0[ax]
                if cur1[ax] > o1[ax]:
                    b0 = list(cur0); b0[ax] = o1[ax]; nxt.append((b0, list(cur1))); cur1[ax] = o1[ax]
        pieces = nxt
    out = []
    for p0, p1 in pieces:
        faces = {}
        for fi, f in enumerate(FACES):
            ax = {0: 2, 1: 2, 2: 0, 3: 0, 4: 1, 5: 1}[fi]; high = fi in (1, 2, 4)             # north -z, south +z, east +x, west -x, up +y, down -y
            plane = p1[ax] if high else p0[ax]
            on_outside = abs(plane - (hi[ax] if high else lo[ax])) < 1e-9
            into_notch = False
            for c0, c1 in cutters:
                cplane = c0[ax] if high else c1[ax]                                               # the cutter face this one looks at
                other = [i for i in range(3) if i != ax]
                if abs(plane - cplane) < 1e-9 and all(min(p1[i], c1[i]) - max(p0[i], c0[i]) > 1e-9 for i in other): into_notch = True
            if into_notch: faces[f] = {"texture": "#inside"}
            elif on_outside: faces[f] = {"texture": "#body", "tintindex": tint}
        e = {"from": p0, "to": p1, "faces": faces}
        if rot: e["rotation"] = rot
        out.append(e)
    return out

def band(lo, hi, **kw): return cube(lo, hi, "trim", **kw)

def seam(x0, z0, x1, z1, y, front_gap=None, side_gap=None):
    """A thin trim ring (0.2 high, a hair proud) around a box whose footprint is x0..x1, z0..z1, with a gap where a notch is: front_gap = (xa, xb) on the
    front, side_gap = (za, zb) on both sides."""
    h = 0.2; e = 0.05; y0, y1 = y - h / 2, y + h / 2
    def strip(a, b, **kw): return cube(a, b, "trim", up=None, down=None, **kw)
    out = []
    fa, fb = front_gap if front_gap else (x1, x1)
    out += [strip([x0 - e, y0, z0 - e], [fa, y1, z0 + e], south=None)]
    if front_gap: out += [strip([fb, y0, z0 - e], [x1 + e, y1, z0 + e], south=None)]
    out += [strip([x0 - e, y0, z1 - e], [x1 + e, y1, z1 + e], north=None)]
    sa, sb = side_gap if side_gap else (z1, z1)
    for xa, xb, hide in ((x0 - e, x0 + e, "east"), (x1 - e, x1 + e, "west")):          # the left strip keeps its west (outer) face, the right one its east face
        out += [strip([xa, y0, z0 - e], [xb, y1, sa], **{hide: None})]
        if side_gap: out += [strip([xa, y0, sb], [xb, y1, z1 + e], **{hide: None})]
    return out

def option(n):
    """Returns (closed elements, open elements)."""
    if n == 1:      # CUBE 8x8x8, flush lid, a square notch in the middle of the front top edge
        notch = [([6.5, 5.5, 3.9], [9.5, 8.1, 5.5])]
        closed = carved([4, 0, 4], [12, 8, 12], notch) + [band([3.95, 0, 3.95], [12.05, 1.2, 12.05])] + [*seam(4, 4, 12, 12, 7.0, front_gap=(6.5, 9.5))]
        opened = carved([4, 0, 4], [12, 7, 12], notch) + [band([3.95, 0, 3.95], [12.05, 1.2, 12.05]), cube([4.8, 7, 5.8], [11.2, 9.4, 11.2], "cards", down=None),
                                                          cube([4, 7, 12], [12, 13, 13], "body", tint=0)]
        return closed, opened
    if n == 2:      # TALL, the usual deck box proportions 8 x 11 x 6; a U-shaped thumb scoop cut into the lid front, wider toward the top
        scoop = [([7.0, 8.7, 4.9], [9.0, 9.7, 6.2]), ([6.5, 9.7, 4.9], [9.5, 10.5, 6.2]), ([6.0, 10.5, 4.9], [10.0, 11.1, 6.2])]
        closed = carved([4, 0, 5], [12, 11, 11], scoop) + [band([3.95, 0, 4.95], [12.05, 1.2, 11.05]), *seam(4, 5, 12, 11, 8.5)]
        opened = carved([4, 0, 5], [12, 8.5, 11], []) + [band([3.95, 0, 4.95], [12.05, 1.2, 11.05]), cube([4.8, 8.5, 5.8], [11.2, 11.3, 10.2], "cards", down=None),
                                                         cube([4, 8.5, 11], [12, 14.5, 13.5], "body", tint=0)]
        return closed, opened
    if n == 3:      # FLIP-TOP: a cap that overhangs the body, hinged at the back (open = tipped up 45 degrees), a notch in its front apron
        notch = [([6.5, 5.5, 3.4], [9.5, 8.6, 5.0])]
        body = [cube([4, 0, 4], [12, 7, 12], "body", tint=0), band([3.95, 0, 3.95], [12.05, 1.2, 12.05])]
        hinge = {"origin": [8, 7, 12.25], "axis": "x", "angle": 45}
        closed = body + carved([3.75, 5.5, 3.5], [12.25, 8.5, 12.25], notch)
        opened = body + [cube([4.8, 7, 4.8], [11.2, 9.0, 11.2], "cards", down=None)] + carved([3.75, 5.5, 3.5], [12.25, 8.5, 12.25], notch, rot=hinge)
        return closed, opened
    if n == 4:      # SQUARE FRONT 8x8, 6 deep, a pinch notch on BOTH side edges of the lid (take hold of it from the sides)
        notch = [([3.9, 5.5, 7.0], [5.5, 8.1, 9.0]), ([10.5, 5.5, 7.0], [12.1, 8.1, 9.0])]
        clasp = band([6.5, 4.5, 4.9], [9.5, 6.5, 5.0], south=None, down=None)
        closed = carved([4, 0, 5], [12, 8, 11], notch) + [band([3.95, 0, 4.95], [12.05, 1.2, 11.05]), clasp, *seam(4, 5, 12, 11, 7.0, side_gap=(7.0, 9.0))]
        opened = carved([4, 0, 5], [12, 7, 11], notch) + [band([3.95, 0, 4.95], [12.05, 1.2, 11.05]), clasp, cube([4.8, 7, 5.8], [11.2, 9.4, 10.2], "cards", down=None),
                                                          cube([4, 7, 11], [12, 13, 12.5], "body", tint=0)]
        return closed, opened
    raise SystemExit("deck option must be 1..4")

live = int(sys.argv[1]) if len(sys.argv) > 1 else 1
os.makedirs(os.path.join(ROOT, "models", "item", "deck_box_options"), exist_ok=True)
for n in (1, 2, 3, 4):
    closed, opened = option(n)
    w(f"models/item/deck_box_options/opt{n}_closed.json", model(DECK_TEX, closed, DECK_DISPLAY))
    w(f"models/item/deck_box_options/opt{n}_open.json", model(DECK_TEX, opened, DECK_DISPLAY))
print(f"wrote binder_shelf, binder_lectern (+_open), 4 old deck box options (the live deck box comes from make_deck_box_art.py)")

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_furniture_art
make_furniture_art.main()            # the shelf and lectern art and UVs
