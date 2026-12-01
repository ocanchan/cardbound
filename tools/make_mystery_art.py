#!/usr/bin/env python3
"""Paints the Mystery booster box and pack sheets (no set-specific motifs: docs/ART_STYLE.md). python3 tools/make_mystery_art.py"""
import sys, random, math
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from PIL import Image, ImageDraw
import make_overworld_box_art as b
from booster_box_layout import REGIONS
from item_sheet_layout import PACK
S = 4; c = b.c; rnd = random.Random(31)
for k, v in dict(INK='08040F', GOLD='D9B0FF', GOLDH='F4E8FF', GOLDL='7A46C0', DEEP='140C2A', FIELD='241650', RIM='46288C', HI='8A56E0', LIME='F4E8FF').items(): setattr(b, k, c(v))
b.foil.__defaults__ = (b.FIELD, b.RIM); b.frame.__defaults__ = (b.GOLD, b.INK)
b.FONT.update({'M': '1000111011101011000110001', 'Y': '101101010010010'})
_text = b.text
def text(d, s, cx, y, col=None, sx=1, sy=1, shadow=None):
    _text(d, {'OVERWORLD': 'MYSTERY'}.get(s, s), cx, y, col or b.GOLD, sx, sy, shadow or b.INK)
b.text = text

def void(d, w, h, waves=3):
    """Near-black sky with ribbons of violet energy and stars."""
    for y in range(h):
        f = y / max(1, h-1); d.line([(0,y),(w-1,y)], fill=(int(8+18*f), int(4+8*f), int(18+40*f), 255))
    for k in range(waves):
        base = h*(k+1)/(waves+1) + 2; amp = 2 + k % 2*2; ph = k*2.1
        for x in range(w):
            y = int(round(base + amp*math.sin(x/(5.5+k) + ph)))
            for dy, col in ((-2,'2C1860'), (-1,'46288C'), (0,'8A56E0' if (x+k*7)%13 > 3 else 'D9B0FF'), (1,'46288C')):
                if 0 <= y+dy < h: d.point((x,y+dy), fill=c(col))
    for _ in range(w*h//70): d.point((rnd.randrange(w), rnd.randrange(h)), fill=c(rnd.choice(['FFFFFF','D9B0FF','8A56E0'])))

def ground(d, w, h, top, offset=0):
    """A neutral violet crystal floor (belongs to no set)."""
    for x in range(w):
        for y in range(top, h):
            col = 'D9B0FF' if y == top else rnd.choices(['241650','2E1C66','46288C','150C30'], (5,3,2,2))[0]
            d.point((x,y), fill=c(col))
    for x in range(3+offset, w-2, 7):
        t = rnd.randint(2, 3)
        d.polygon([(x-2,top),(x,top-t),(x+2,top)], fill=c('8A56E0')); d.line([(x,top-t),(x,top-1)], fill=c('F4E8FF'))

QMARK = ['01110','11011','00011','00110','00100','00000','00100']
def emblem(d, cx, cy, u):
    """A violet portal gem with a question mark."""
    r = 2*u + 1
    for k, col in ((0, b.INK), (1, b.GOLD), (2, b.GOLDL), (3, c('1C0F3C'))):
        q = r - k; e = q//2
        d.polygon([(cx-e,cy-q),(cx+e,cy-q),(cx+q,cy-e),(cx+q,cy+e),(cx+e,cy+q),(cx-e,cy+q),(cx-q,cy+e),(cx-q,cy-e)], fill=col)
    k = 2 if u >= 4 else 1
    x0, y0 = cx - (5*k)//2, cy - (7*k)//2
    for off, col in (((1,1), c('7A46C0')), ((0,0), c('FFFFFF'))):
        for j, row in enumerate(QMARK):
            for i, bit in enumerate(row):
                if bit == '1': d.rectangle([x0+i*k+off[0], y0+j*k+off[1], x0+i*k+k-1+off[0], y0+j*k+k-1+off[1]], fill=col)
b.emblem = emblem

def spark(d, x, y, r=2):
    d.line([(x-r,y),(x+r,y)], fill=c('8A56E0')); d.line([(x,y-r),(x,y+r)], fill=c('8A56E0')); d.point((x,y), fill=c('FFFFFF'))

def banner(d, w, h):
    void(d, w, h); ground(d, w, h, 31)
    emblem(d, 28, 21, 5)
    for x, y, r in ((8,16,3), (48,15,2), (11,25,2), (45,25,3)): spark(d, x, y, r)
    d.rectangle([0,0,w-1,8], fill=b.DEEP); d.line([(0,9),(w,9)], fill=b.GOLD)
    text(d, 'OVERWORLD', 28, 2); b.frame(d, w, h)
def box_front(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=b.DEEP); text(d, 'OVERWORLD', w//2, 3); ground(d, w, h, 11); d.line([(0,0),(w,0)], fill=b.GOLD)
def side(left):
    def paint(d, w, h):
        void(d, w, h, 2); ground(d, w, h, 22, 0 if left else 2)
        emblem(d, w//2, 16, 2)
        for x, y in ((9,15), (38,17)): spark(d, x, y)
        d.rectangle([0,0,w-1,8], fill=b.DEEP); d.line([(0,9),(w,9)], fill=b.GOLD); text(d, 'BOOSTER', w//2, 2); d.rectangle([0,0,w-1,h-1], outline=b.INK)
    return paint
def box_back(d, w, h):
    void(d, w, h, 2); d.rectangle([4,4,w-5,h-5], fill=b.DEEP, outline=b.GOLD); text(d, 'ALL SETS', w//2, 8, c('FFFFFF')); text(d, 'CARDBOUND', w//2, 17)
def inner(d, w, h): b.foil(d, w, h, c('0E0820'), b.DEEP); d.line([(0,0),(w,0)], fill=b.RIM)
def floor(d, w, h): d.rectangle([0,0,w-1,h-1], fill=c('08040F'))
def pack_front_small(d, w, h):            # the 16x32 packs seen inside the box
    void(d, w, h); ground(d, w, h, 22); d.rectangle([0,0,w-1,4], fill=b.DEEP); emblem(d, 8, 15, 3); d.rectangle([0,27,w-1,31], fill=b.DEEP)
    for y0 in (0,29):
        for x in range(w):
            d.point((x,y0), fill=c('DBD8D8') if x%2 else c('8A8AA0')); d.point((x,y0+1), fill=c('A7B1C6') if x%2 else c('DBD8D8')); d.point((x,y0+2), fill=c('747486'))
    d.line([(0,3),(0,28)], fill=b.GOLD); d.line([(w-1,3),(w-1,28)], fill=b.GOLDL)

def render_sheet(regions, painters):
    sheet = Image.new('RGBA', (256,256), (0,0,0,0)); parts = {}
    for name, fn in painters.items():
        x, y, w, h = regions[name][:4]; im = Image.new('RGBA', (w*S,h*S), (0,0,0,0)); fn(ImageDraw.Draw(im), w*S, h*S); parts[name] = im
        if regions is REGIONS: im.putalpha(255)
        sheet.paste(im, (x*S,y*S))
    return sheet, parts

box_paint = dict(b.PAINT, BANNER_FRONT=banner, BOX_FRONT=box_front, SIDE_L=side(True), SIDE_R=side(False), BOX_BACK=box_back,
                 INNER=inner, FLOOR=floor, PACK_FRONT=pack_front_small)
TEX = HERE.parent / 'src/main/resources/assets/cardbound/textures'
box, _ = render_sheet(REGIONS, box_paint); box.save(TEX / 'block/booster_box/mystery.png')

# ---- the pack item sheet (no lettering on packs)
import make_pack_art as pa
def p_front(d, w, h):                     # 32x40
    void(d, w, h); ground(d, w, h, 29)
    d.rectangle([0,0,w-1,4], fill=b.DEEP); d.line([(0,5),(w,5)], fill=b.GOLD)
    d.rectangle([0,h-5,w-1,h-1], fill=b.DEEP); d.line([(0,h-6),(w,h-6)], fill=b.GOLD)
    emblem(d, 16, 18, 5)
    for x, y in ((4,9), (27,10), (4,25), (27,24)): spark(d, x, y)
    d.line([(0,0),(0,h)], fill=b.GOLD); d.line([(w-1,0),(w-1,h)], fill=b.GOLDL)
def p_back(d, w, h):
    from pack_back import paint_back
    paint_back(d, w, h, b.FIELD, b.RIM, b.INK, b.GOLD)
sheet = Image.new('RGBA', (256,256), (0,0,0,0)); parts = {}
for name, fn in dict(pa.PAINT, FRONT=p_front, BACK=p_back).items():
    x, y, w, h = PACK[name][:4]; im = Image.new('RGBA', (w*S,h*S), (0,0,0,0)); fn(ImageDraw.Draw(im), w*S, h*S); sheet.paste(im, (x*S,y*S)); parts[name] = im
icon = Image.new('RGBA', (64,64), (0,0,0,0))
icon.paste(parts['CRIMP_TOP'], (16,4)); icon.paste(parts['FRONT'], (16,12)); icon.paste(parts['CRIMP_BOTTOM'], (16,52))
x, y = PACK['ICON'][:2]; sheet.paste(icon, (x*S,y*S)); sheet.save(TEX / 'item/pack_sheet/mystery.png')

