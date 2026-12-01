#!/usr/bin/env python3
"""Paints the Overworld, Nether and End booster pack sheets (256x256) in the booster box art style.
python3 tools/make_pack_art.py"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_overworld_box_art as b
import make_nether_end_box_art as ne
from pack_back import paint_back
from item_sheet_layout import PACK, SHEET
S = 4
c = b.c

def front(d, w, h):                   # 32x40
    b.sky(d, w, h)
    b.ground(d, w, h, 26)
    d.rectangle([0, 0, w-1, 4], fill=b.DEEP); d.line([(0, 5), (w, 5)], fill=b.GOLD)
    d.rectangle([0, h-5, w-1, h-1], fill=b.DEEP); d.line([(0, h-6), (w, h-6)], fill=b.GOLD)
    b.emblem(d, 16, 21, 6)
    d.line([(0, 0), (0, h)], fill=b.GOLD); d.line([(w-1, 0), (w-1, h)], fill=b.GOLDL)

def back(d, w, h):                    # silver seal down the middle, text lines, logo plate, barcode (tools/pack_back.py)
    paint_back(d, w, h, b.FIELD, b.RIM, b.INK, b.GOLD)

def side(d, w, h):
    b.foil(d, w, h, b.FIELD, b.DEEP)
    d.line([(w//2, 0), (w//2, h)], fill=b.GOLD)

def edge(d, w, h): d.rectangle([0, 0, w-1, h-1], fill=b.DEEP)

def crimp(top):
    def paint(d, w, h):               # 32x8 silver seal with a jagged outer edge
        for x in range(w):
            col = c('DBD8D8') if x % 2 else c('8A8AA0')
            tooth = (0, 1, 2, 1)[x % 4]
            y0, y1 = (tooth, h-1) if top else (0, h-1-tooth)
            d.line([(x, y0), (x, y1)], fill=col)
        for y in (3, 4): d.line([(0, y), (w, y)], fill=c('A7B1C6') if y == 3 else c('747486'))
    return paint

PAINT = {'FRONT': front, 'BACK': back, 'SIDE_L': side, 'SIDE_R': side, 'CRIMP_TOP': crimp(True), 'CRIMP_BOTTOM': crimp(False), 'EDGE': edge}

def paint_pack(key):
    sheet = Image.new('RGBA', (SHEET*S,)*2, (0, 0, 0, 0))
    parts = {}
    for name, painter in PAINT.items():
        x, y, w, h, _ = PACK[name]
        im = Image.new('RGBA', (w*S, h*S), (0, 0, 0, 0))
        painter(ImageDraw.Draw(im), w*S, h*S)
        sheet.paste(im, (x*S, y*S)); parts[name] = im
    x, y, w, h, _ = PACK['ICON']      # the inventory picture is the same pack seen flat
    icon = Image.new('RGBA', (w*S, h*S), (0, 0, 0, 0))
    icon.paste(parts['CRIMP_TOP'], (16, 4)); icon.paste(parts['FRONT'], (16, 12)); icon.paste(parts['CRIMP_BOTTOM'], (16, 52))
    sheet.paste(icon, (x*S, y*S))
    out = b.HERE.parent / 'src/main/resources/assets/cardbound/textures/item/pack_sheet'
    sheet.save(out / f'{key}.png')

if __name__ == '__main__':
    paint_pack('overworld')           # first: the Nether / End painters below replace the shared scenery functions
    for key in ne.THEMES:
        ne.paint_set(key)
        paint_pack(key)
