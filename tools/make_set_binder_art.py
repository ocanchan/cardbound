#!/usr/bin/env python3
"""Paints the full-colour Overworld, Nether and End binder sheets. python3 tools/make_set_binder_art.py  (style: docs/ART_STYLE.md)"""
import sys, random, tempfile
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from PIL import Image, ImageDraw
import make_overworld_box_art as b
import make_nether_end_box_art as ne
from item_sheet_layout import BINDER
S = 4; c = b.c
OUT = HERE.parent / 'src/main/resources/assets/cardbound/textures/item/binder_sheet'
PAPER, PAPER2, PAPER3 = c('F4EBCB'), c('D8CBA0'), c('A8996E')
GOLD, GOLDL = c('FFD24D'), c('B8841C')

def overworld():
    rnd = random.Random(5)
    def front(d, w, h):                       # 36x52; the 16x16 emblem plate sits at x10..25, y18..33
        b.sky(d, w, h)
        b.cloud(d, 3, 6); b.cloud(d, 21, 11)
        d.polygon([(1,34),(12,23),(23,34)], fill=c('6E8C99')); d.polygon([(9,26),(12,23),(15,26),(13,27),(12,25),(10,27)], fill=b.WHITE)
        d.ellipse([-12,30,22,48], fill=b.FIELD); d.ellipse([15,31,52,49], fill=b.RIM)
        b.ground(d, w, h, 40)
        b.tree(d, 6, 39); b.tree(d, 30, 39)
        d.rectangle([9,17,26,34], outline=b.INK)
        d.rectangle([0,0,w-1,h-1], outline=b.GOLD); d.rectangle([1,1,w-2,h-2], outline=b.INK)

    def back(d, w, h):
        b.foil(d, w, h); d.rectangle([3,3,w-4,h-4], outline=b.GOLD)
        b.emblem(d, w//2, h//2, 6)
        d.rectangle([0,0,w-1,h-1], outline=b.INK)

    def spine(im):                            # 12x52; the metal bands cover rows 7..11 and 40..45
        w, h = im.size; d = ImageDraw.Draw(im)
        d.rectangle([0,0,w-1,h-1], fill=b.DEEP)
        for y in (15, 36):                    # two small gold diamonds
            d.polygon([(w//2,y-2),(w//2+2,y),(w//2,y+2),(w//2-2,y)], fill=b.GOLD)
        b.emblem(d, w//2, h//2, 2)
        d.line([(0,0),(0,h)], fill=b.RIM); d.line([(w-1,0),(w-1,h)], fill=b.INK)

    def hinge(d, w, h): d.rectangle([0,0,w-1,h-1], fill=b.FIELD); d.line([(1,0),(1,h)], fill=b.GOLD); d.line([(w-1,0),(w-1,h)], fill=b.INK)
    def pages_side(d, w, h):
        d.rectangle([0,0,w-1,h-1], fill=PAPER)
        for x in range(1, w, 2): d.line([(x,0),(x,h)], fill=PAPER2)
    def pages_top(d, w, h):
        d.rectangle([0,0,w-1,h-1], fill=PAPER)
        for y in range(1, h, 2): d.line([(0,y),(w,y)], fill=PAPER2)
    def plate(d, w, h):                       # raised gold plate with the grass block
        d.rectangle([0,0,w-1,h-1], fill=b.DEEP, outline=b.GOLD); d.rectangle([1,1,w-2,h-2], outline=b.GOLDL)
        b.emblem(d, 8, 8, 3)
    def edge(d, w, h): d.rectangle([0,0,w-1,h-1], fill=b.DEEP)
    def metal(d, w, h): d.rectangle([0,0,w-1,h-1], fill=b.GOLD)

    sheet = Image.new('RGBA', (256,256), (0,0,0,0)); parts = {}
    for name, fn in dict(FRONT=front, BACK=back, SPINE=None, HINGE=hinge, PAGES_SIDE=pages_side, PAGES_TOP=pages_top, EMBLEM=plate, EDGE=edge, METAL=metal).items():
        x, y, w, h, _ = BINDER[name]; im = Image.new('RGBA', (w*S, h*S), (0,0,0,0))
        if name == 'SPINE': spine(im)
        else: fn(ImageDraw.Draw(im), w*S, h*S)
        sheet.paste(im, (x*S, y*S)); parts[name] = im

    # inventory picture (64x64): the closed binder seen flat
    icon = Image.new('RGBA', (64,64), (0,0,0,0)); d = ImageDraw.Draw(icon)
    d.rectangle([13,6,54,61], fill=b.INK)                                    # outline
    d.rectangle([50,9,52,58], fill=PAPER); d.line([(51,9),(51,58)], fill=PAPER2); d.rectangle([18,58,52,59], fill=PAPER3)
    d.rectangle([14,7,19,57], fill=b.DEEP); d.line([(14,7),(14,57)], fill=b.RIM)
    for y in (13, 49): d.rectangle([14,y,19,y+2], fill=b.GOLD)
    icon.paste(parts['FRONT'].resize((30,51), Image.NEAREST), (20,7))
    # redraw the emblem and corners crisply at icon size
    d.rectangle([27,24,42,39], fill=b.DEEP, outline=b.GOLD); b.emblem(d, 35, 32, 3)
    for x, y, dx, dy in ((49,7,-1,1),(49,57,-1,-1)):
        d.polygon([(x,y),(x+7*dx,y),(x,y+7*dy)], fill=b.GOLD); d.line([(x+7*dx,y),(x,y+7*dy)], fill=b.GOLDL)
    x, y, w, h, _ = BINDER['ICON_BASE']; sheet.paste(icon, (x*S, y*S))        # ICON_TRIM stays empty
    return sheet

def box(d, r, col): d.rectangle(r, fill=c(col))
def fungus(d, x, base, warped):
    box(d, [x-1, base-9, x+1, base], 'E8C8A0' if warped else '8A4A4A')
    a, s = ('14B4A0', '0E7A70') if warped else ('B01E28', '7A121C')
    box(d, [x-6, base-12, x+6, base-8], a); box(d, [x-4, base-15, x+4, base-13], a)
    for k in range(-5, 6, 3): box(d, [x+k, base-10, x+k+1, base-7], s); d.point((x+k, base-13), fill=c(s))
def chorus(d, x, base):
    for r in ([x-1,base-13,x+1,base], [x-5,base-8,x-1,base-7], [x-5,base-13,x-4,base-8], [x+1,base-5,x+5,base-4], [x+4,base-10,x+5,base-5]): box(d, r, '8A5A9A')
    for px, py in ((x-6,base-16), (x-2,base-16), (x+3,base-13)): d.rectangle([px,py,px+3,py+3], fill=c('E0B8E8'), outline=c('6A3A7A'))

def themed(key):
    def front(d, w, h):
        b.sky(d, w, h)
        if key == 'nether':
            for x0, x1, y in ((2,8,22), (26,33,16)): box(d, [x0,y,x1,42], '3A3038'); d.line([(x0,y),(x0,42)], fill=c('5A4E58'))
            box(d, [6,6,10,9], 'FFC050'); d.point((7,7), fill=c('FFF0A0'))
        else:
            for x, y in ((6,14), (29,9)): box(d, [x-3,y,x+3,42], '140C24'); box(d, [x-1,y-3,x+1,y-1], 'FF9AF0')
        b.ground(d, w, h, 40)
        if key == 'nether': fungus(d, 7, 39, False); fungus(d, 28, 39, True)
        else: chorus(d, 7, 39); chorus(d, 28, 39)
        d.rectangle([9,17,26,34], outline=b.INK)
        d.rectangle([0,0,w-1,h-1], outline=b.GOLD); d.rectangle([1,1,w-2,h-2], outline=b.INK)
    def back(d, w, h):
        b.foil(d, w, h); d.rectangle([3,3,w-4,h-4], outline=b.GOLD); b.emblem(d, w//2, h//2+(3 if key=='nether' else 0), 6)
        d.rectangle([0,0,w-1,h-1], outline=b.INK)
    def spine(d, w, h):
        box(d, [0,0,w,h], '000000'); d.rectangle([0,0,w-1,h-1], fill=b.DEEP)
        for y in (15,36): d.polygon([(w//2,y-2),(w//2+2,y),(w//2,y+2),(w//2-2,y)], fill=b.GOLD)
        b.emblem(d, w//2, h//2+(1 if key=='nether' else 0), 2)
        d.line([(0,0),(0,h)], fill=b.RIM); d.line([(w-1,0),(w-1,h)], fill=b.INK)
    def hinge(d, w, h): d.rectangle([0,0,w-1,h-1], fill=b.FIELD); d.line([(1,0),(1,h)], fill=b.GOLD); d.line([(w-1,0),(w-1,h)], fill=b.INK)
    def plate(d, w, h):
        d.rectangle([0,0,w-1,h-1], fill=b.DEEP, outline=b.GOLD); d.rectangle([1,1,w-2,h-2], outline=b.GOLDL)
        b.emblem(d, 8, 9 if key=='nether' else 8, 3)
    return dict(FRONT=front, BACK=back, SPINE=spine, HINGE=hinge, EMBLEM=plate,
                EDGE=lambda d,w,h: d.rectangle([0,0,w-1,h-1], fill=b.DEEP), METAL=lambda d,w,h: d.rectangle([0,0,w-1,h-1], fill=b.GOLD))

def pages(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=PAPER)
    if h > w:
        for x in range(1, w, 2): d.line([(x,0),(x,h)], fill=PAPER2)
    else:
        for y in range(1, h, 2): d.line([(0,y),(w,y)], fill=PAPER2)

def sheet_for(key, paint):
    sheet = Image.new('RGBA', (256,256), (0,0,0,0)); parts = {}
    for name, fn in dict(paint, PAGES_SIDE=pages, PAGES_TOP=pages).items():
        x, y, w, h, _ = BINDER[name]; im = Image.new('RGBA', (w*S, h*S), (0,0,0,0)); fn(ImageDraw.Draw(im), w*S, h*S)
        sheet.paste(im, (x*S, y*S)); parts[name] = im
    icon = Image.new('RGBA', (64,64), (0,0,0,0)); d = ImageDraw.Draw(icon)
    d.rectangle([13,6,54,61], fill=b.INK)
    d.rectangle([14,7,19,57], fill=b.DEEP); d.line([(14,7),(14,57)], fill=b.RIM)
    icon.paste(parts['FRONT'].resize((30,51), Image.NEAREST), (20,7))
    d.rectangle([50,9,52,58], fill=PAPER); d.line([(51,9),(51,58)], fill=PAPER2); d.rectangle([18,58,52,59], fill=PAPER3)
    for y in (13,49): d.rectangle([14,y,19,y+2], fill=GOLD)
    for x, y, dx, dy in ((49,7,-1,1), (49,57,-1,-1)):
        d.polygon([(x,y),(x+7*dx,y),(x,y+7*dy)], fill=GOLD); d.line([(x+7*dx,y),(x,y+7*dy)], fill=GOLDL)
    d.rectangle([27,24,42,39], fill=b.DEEP, outline=b.GOLD); b.emblem(d, 35, 33 if key=='nether' else 32, 3)
    for y in (13,49): d.rectangle([14,y,19,y+2], fill=b.GOLD)
    for x, y, dx, dy in ((49,7,-1,1), (49,57,-1,-1)):
        d.polygon([(x,y),(x+7*dx,y),(x,y+7*dy)], fill=b.GOLD)
    x, y = BINDER['ICON_BASE'][:2]; sheet.paste(icon, (x*S, y*S))      # ICON_TRIM stays empty
    return sheet

def main():
    overworld().save(OUT / 'overworld.png')
    real = b.HERE
    with tempfile.TemporaryDirectory() as tmp:       # the shared Nether / End painter also saves a box sheet: keep it out of the mod
        scratch = Path(tmp)
        (scratch / 'src/main/resources/assets/cardbound/textures/block/booster_box').mkdir(parents=True)
        b.HERE = scratch / 'tools'
        for key in ('nether', 'end'):
            ne.paint_set(key)
            sheet_for(key, themed(key)).save(OUT / f'{key}.png')
        b.HERE = real
    print('wrote the Overworld, Nether and End binder sheets')

if __name__ == '__main__': main()
