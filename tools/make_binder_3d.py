#!/usr/bin/env python3
"""Cardbound 3D binder: the closed book you carry.

  python tools/make_binder_3d.py        # needs: pip install pillow

The binder in the hand, on the ground, in an item frame and on the head is a small 3D leather ring binder, closed. Right-click opens
BinderScreen, which is the open binder with the real cards in its sleeves (nothing of the inside is a texture here). In the inventory and
hotbar the item keeps its flat icon. Same approach as the Iron's Spells 'n Spellbooks spellbook: plain block-model JSON, no GeckoLib, and
Forge's `forge:separate_transforms` loader (flat icon in the GUI, 3D model for every other view).

OPEN BOOK (the item IS the UI): BinderScreen draws the real open book from these models instead of hand-drawn quads, and puts the real card items on
its pages. Book space = model pixels. Right board / left board (page art with 3x3 sleeves on the south face), a page leaf (turns) and a cover leaf per
set (turns open, leather outside, page art inside). The sleeve layout constants (SK_*) are repeated in BinderScreen: change both together.

Writes under src/main/resources/assets/cardbound/:
  textures/item/binder3d/{leather,edge}.png, trim.png, trim_<set>.png
  models/item/binder3d/closed.json (the geometry, texture variables, hand transforms)
  models/item/binder.json, overworld_binder.json, nether_binder.json, end_binder.json (replaced)
Dye: the leather is grey with tintindex 0, so StorageClient.TINT dyes it like the flat icon. Add a set: add a line to VARIANTS (and an emblem in
make_set_art.EMB6), run this script."""
import json
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_set_art as art  # noqa: E402  (emblems, rgb, blit, the existing flat binder art)

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'src/main/resources/assets/cardbound'
NS = 'cardbound'

# model name -> (flat-icon trim layer that already exists, emblem key in make_set_art.EMB6 or None, 3D trim texture name)
VARIANTS = {
    'binder':           ('cardbound:item/binder_trim',      None,        'trim'),
    'blank_binder':     ('cardbound:item/binder_trim',      None,        'trim'),
    'overworld_binder': ('cardbound:item/binder_overworld', 'overworld', 'trim_overworld'),
    'nether_binder':    ('cardbound:item/binder_nether',    'nether',    'trim_nether'),
    'end_binder':       ('cardbound:item/binder_end',       'end',       'trim_end'),
}

# ---- geometry (model units, 1/16 block). Spine on the left, front cover facing +z.
X0, W = 3.5, 9.0                 # left edge and width of a cover
Y0, Y1 = 1.5, 14.5               # height
ZB, ZF = 6.6, 9.4                # outer faces of the back and the front cover
CT = 0.5                         # cover thickness

def lea(a, b): return {'uv': [0, 0, min(a, 16), min(b, 16)], 'texture': '#leather', 'tintindex': 0}
def edge(): return {'uv': [0, 0, 16, 16], 'texture': '#edge'}
def gold(): return {'uv': [8, 0, 16, 8], 'texture': '#trim'}

def el(x0, x1, y0, y1, z0, z1, faces): return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': faces}
def all_faces(f): return {d: dict(f) for d in ('north', 'south', 'east', 'west', 'up', 'down')}

def elements():
    h, d = Y1 - Y0, ZF - ZB
    cover = lambda z0, z1: el(X0, X0 + W, Y0, Y1, z0, z1, {'south': lea(W, h), 'north': lea(W, h), 'east': lea(CT, h), 'west': lea(CT, h), 'up': lea(W, CT), 'down': lea(W, CT)})
    els = [
        cover(ZB, ZB + CT), cover(ZF - CT, ZF),                                                         # back and front cover
        el(X0 - CT, X0 + CT, Y0, Y1, ZB, ZF, {'south': lea(2 * CT, h), 'north': lea(2 * CT, h), 'east': lea(d, h), 'west': lea(d, h), 'up': lea(2 * CT, d), 'down': lea(2 * CT, d)}),   # spine
        el(X0 + 0.5, X0 + W - 0.3, Y0 + 0.4, Y1 - 0.4, ZB + CT, ZF - CT, {'east': edge(), 'up': edge(), 'down': edge()}),   # the page block: only its right, top and bottom edges show
    ]
    for y in (3.2, 11.6): els.append(el(X0 - CT - 0.08, X0 + CT + 0.08, y, y + 1.2, ZB - 0.08, ZF + 0.08, all_faces(gold())))   # spine bands
    for y0, y1 in ((Y0 - 0.05, Y0 + 1.4), (Y1 - 1.4, Y1 + 0.05)):                                        # corner guards on the open side
        els.append(el(X0 + W - 1.3, X0 + W + 0.05, y0, y1, ZF - 0.3, ZF + 0.05, all_faces(gold())))
        els.append(el(X0 + W - 1.3, X0 + W + 0.05, y0, y1, ZB - 0.05, ZB + 0.3, all_faces(gold())))
    els.append(el(X0 + 3.0, X0 + 7.0, 6.0, 10.0, ZF, ZF + 0.12, {'south': {'uv': [0, 0, 8, 8], 'texture': '#trim'}}))    # emblem plate
    return els

# (rotation, translation, scale) per view. Set against a software preview, never in game: change these and re-run if it sits wrong.
HAND_FP = {'rotation': [-10, 28, 0], 'translation': [-1.5, 3.5, -1.5], 'scale': [0.5, 0.5, 0.5]}   # y 9.5 floated at eye height; vanilla held items sit ~3
# Held like a book being read: the arms are raised (BinderItem arm pose), so the hand's axes are turned 90 degrees from a hanging arm. Rotation 0,180,0 stands the book up with its cover facing away from the reader.
HAND_TP = {'rotation': [0, 180, 0], 'translation': [0.0, 3.5, 0.0], 'scale': [0.8, 0.8, 0.8]}
DISPLAY = {
    'thirdperson_righthand': HAND_TP, 'thirdperson_lefthand': HAND_TP,
    'firstperson_righthand': HAND_FP, 'firstperson_lefthand': HAND_FP,
    'ground': {'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]},
    'fixed': {'rotation': [0, 180, 0], 'scale': [0.85, 0.85, 0.85]},
    'head': {'rotation': [0, 180, 0], 'translation': [0, 13, 0], 'scale': [0.75, 0.75, 0.75]},
}

def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8')

def models():
    dump(RES / 'models/item/binder3d/closed.json', {'credit': 'Generated by tools/make_binder_3d.py', 'texture_size': [16, 16], 'elements': elements(), 'display': DISPLAY})
    for name, (flat_trim, _emb, trim) in VARIANTS.items():
        dump(RES / f'models/item/{name}.json', {
            'loader': 'forge:separate_transforms',
            'base': {'parent': f'{NS}:item/binder3d/closed', 'textures': {
                'leather': f'{NS}:item/binder3d/leather', 'edge': f'{NS}:item/binder3d/edge', 'trim': f'{NS}:item/binder3d/{trim}', 'particle': f'{NS}:item/binder3d/leather'}},
            'perspectives': {'gui': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/binder', 'layer1': flat_trim}}}})

# ---- textures
def px_im(w, h): im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); return im, im.load()

def leather():
    im, p = px_im(16, 16)
    for y in range(16):
        for x in range(16):
            v = 226 + (((x * 7 + y * 13) % 5) - 2) * 4 + (((x * 3 + y * 5) % 4) - 1) * 2     # faint grain, grey so the dye colour carries
            if y in (0, 15) or x in (0, 15): v -= 14
            p[x, y] = (v, v, v, 255)
    return im

def edge_tex():
    im, p = px_im(16, 16)
    for y in range(16):
        for x in range(16): p[x, y] = ((242, 236, 220) if (x * 5 + y * 3) % 4 else (214, 206, 184)) + (255,)
    return im

def trim_tex(emb6):
    """16 x 16: emblem plate (0..7, 0..7), plain gold (8..15, 0..7)."""
    im, p = px_im(16, 16)
    for y in range(8):
        for x in range(8):
            p[x, y] = art.GOLD if x in (0, 7) or y in (0, 7) else art.rgb('1C1C24')
            p[8 + x, y] = art.GOLD_HI if y == 0 else art.GOLD_LO if y == 7 else art.GOLD
    p[0, 0] = art.GOLD_HI; p[7, 7] = art.GOLD_LO
    if emb6: art.blit(p, emb6, 1, 1)
    else:
        for (x, y) in ((3, 2), (3, 3), (4, 3), (2, 4), (3, 4), (4, 4), (5, 4)): p[x, y] = art.GOLD
    return im

def textures_out():
    T = RES / 'textures/item/binder3d'
    T.mkdir(parents=True, exist_ok=True)
    leather().save(T / 'leather.png'); edge_tex().save(T / 'edge.png')
    for _name, (_flat, emb, trim) in VARIANTS.items(): trim_tex(art.EMB6[emb] if emb else None).save(T / f'{trim}.png')


# ---- open book: pixel-aligned sleeve layout. 1 model unit = 16 texture px. Board face = 144 x 208 px (9 x 13 units), x = 0 at the SPINE.
# Page area = x 0..135, y 8..199 (the rest is the board's outer frame). 3 x 3 sleeves of 36 x 54 px (a 2:3 card), 6 px apart.
SK_W, SK_H, PITCH_X, PITCH_Y = 36, 54, 42, 60
SK_X0, SK_Y0 = 8, 17                    # first sleeve (px), measured from the spine edge and the board's top edge
BOARD_W, BOARD_H = 144, 208
PAGE_BG, FRAME = (23, 23, 29, 255), (14, 14, 18, 255)

def page_face():
    """Right board's face. The left board uses the same PNG with flipped u, so the gutter is always on the spine side."""
    im, p = px_im(BOARD_W, BOARD_H)
    for y in range(BOARD_H):
        for x in range(BOARD_W):
            inside = x < 136 and 8 <= y < 200
            p[x, y] = PAGE_BG if inside else FRAME
            if inside and x < 14:                                   # gutter shadow towards the spine
                k = 1.0 - 0.55 * (14 - x) / 14
                p[x, y] = tuple(int(c * k) for c in PAGE_BG[:3]) + (255,)
    for r in range(3):
        for c in range(3):
            x0, y0 = SK_X0 + c * PITCH_X, SK_Y0 + r * PITCH_Y
            for y in range(y0 - 1, y0 + SK_H + 1):
                for x in range(x0 - 1, x0 + SK_W + 1):
                    border = x in (x0 - 1, x0 + SK_W) or y in (y0 - 1, y0 + SK_H)
                    p[x, y] = (58, 58, 70, 255) if border else ((21, 21, 28, 255) if y < y0 + 6 else (12, 12, 17, 255))   # plastic sheen on the top rows
    return im

LEAF_U = 136 / 144 * 16                       # the leaf is 8.5 units wide but its PNG is 144 px: atlas sprites must be divisible by 16 or the whole atlas loses a mip level

def leaf_face(board):
    im, p = px_im(144, 192)
    im.paste(board.crop((0, 8, 136, 200)), (0, 0))   # the page area only: 136 x 192 px = 8.5 x 12 units
    for y in range(192):
        for x in range(136, 144): p[x, y] = FRAME
    return im

def open_models():
    tint = lambda a, b: {'uv': [0, 0, min(a, 16), min(b, 16)], 'texture': '#leather', 'tintindex': 0}
    pg = lambda flip: {'uv': [16, 0, 0, 16] if flip else [0, 0, 16, 16], 'texture': '#page'}
    def board(x0, x1, flip):
        return {'textures': {'page': f'{NS}:item/binder3d/page', 'leather': f'{NS}:item/binder3d/leather', 'particle': f'{NS}:item/binder3d/leather'},
                'elements': [el(x0, x1, 1.5, 14.5, 7.5, 8.0, {'south': pg(flip), 'north': tint(9, 13), 'east': tint(0.5, 13), 'west': tint(0.5, 13), 'up': tint(9, 0.5), 'down': tint(9, 0.5)})]}
    dump(RES / 'models/item/binder3d/board_right.json', board(8, 17, False))
    dump(RES / 'models/item/binder3d/board_left.json', board(-1, 8, True))
    leaf = {'textures': {'leaf': f'{NS}:item/binder3d/leaf', 'particle': f'{NS}:item/binder3d/leather'},
            'elements': [el(8, 16.5, 2, 14, 8.0, 8.1, {'south': {'uv': [0, 0, LEAF_U, 16], 'texture': '#leaf'}, 'north': {'uv': [LEAF_U, 0, 0, 16], 'texture': '#leaf'},
                                                       'east': {'uv': [0, 0, 1, 16], 'texture': '#leaf'}, 'up': {'uv': [0, 0, 16, 1], 'texture': '#leaf'}, 'down': {'uv': [0, 0, 16, 1], 'texture': '#leaf'}})]}
    dump(RES / 'models/item/binder3d/leaf.json', leaf)
    for name, (_flat, _emb, trim) in VARIANTS.items():       # the front cover: leather + emblem outside, page art inside; pivots on the spine like the leaf
        els = [el(8, 17, 1.5, 14.5, 8.0, 8.5, {'south': tint(9, 13), 'north': pg(True), 'east': tint(0.5, 13), 'west': tint(0.5, 13), 'up': tint(9, 0.5), 'down': tint(9, 0.5)}),
               el(10.5, 14.5, 5.0, 9.0, 8.5, 8.62, {'south': {'uv': [0, 0, 8, 8], 'texture': '#trim'}})]
        for y0, y1 in ((1.45, 2.9), (13.1, 14.55)):
            els.append(el(15.7, 17.05, y0, y1, 8.2, 8.55, all_faces(gold())))
        dump(RES / f'models/item/binder3d/cover_{name}.json', {'textures': {
            'leather': f'{NS}:item/binder3d/leather', 'page': f'{NS}:item/binder3d/page', 'trim': f'{NS}:item/binder3d/{trim}', 'particle': f'{NS}:item/binder3d/leather'}, 'elements': els})

def open_textures():
    T = RES / 'textures/item/binder3d'
    face = page_face()
    face.save(T / 'page.png'); leaf_face(face).save(T / 'leaf.png')

def main():
    textures_out(); models(); open_textures(); open_models()
    import make_item_sheets; make_item_sheets.builtin_models()   # built-in binders use texture sheets (docs/BINDER_AND_PACK_TEXTURES.md)
    print('written: closed binder model, %d item models, open-book models (boards, leaf, %d covers), textures' % (len(VARIANTS), len(VARIANTS)))

if __name__ == '__main__':
    main()
