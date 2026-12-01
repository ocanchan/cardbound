#!/usr/bin/env python3
"""Paints the Overworld booster box sheet (256x256 = 4x the base layout). python3 tools/make_overworld_box_art.py"""
import sys, random
from pathlib import Path
from PIL import Image, ImageDraw
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from booster_box_layout import REGIONS
S = 4
rnd = random.Random(7)

def c(h): return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)
INK, GOLD, GOLDH, GOLDL, WHITE = c('0E2A12'), c('FFD24D'), c('FFF0A0'), c('B8841C'), c('F6F7EC')
DEEP, FIELD, RIM, HI, LIME = c('123A14'), c('1F5F22'), c('2F8F32'), c('5AA03C'), c('8FD05A')
DIRT = [c('8B5A2B'), c('79491F'), c('9C6A38'), c('5A3A1A')]

FONT = {  # 3x5
 'A':'010101111101101','B':'110101110101110','C':'011100100100011','D':'110101101101110','E':'111100110100111',
 'K':'101101110101101','L':'100100100100111','N':'1000111001101011001110001','O':'010101101101010','P':'110101110100100',
 'R':'110101110101101','S':'011100010001110','T':'111010010010010','U':'101101101101111','V':'101101101010010',
 'W':'1000110001101011010101010','V':'101101101101010','I':'111010010010111','9':'111101111001110',' ':'000000000000000'}

def text(d, s, cx, y, col=GOLD, sx=1, sy=1, shadow=INK):
    widths = [len(FONT[ch]) // 5 for ch in s]
    x = cx - ((sum(widths) + len(s) - 1) * sx) // 2
    pts = []
    for ch, gw in zip(s, widths):
        pts += [(x + (k % gw) * sx, y + (k // gw) * sy) for k, bit in enumerate(FONT[ch]) if bit == '1']
        x += (gw + 1) * sx
    if shadow:
        for x, yy in pts:
            for dx, dy in ((-1,0),(1,0),(0,-1),(0,1),(1,1)):
                d.rectangle([x+dx, yy+dy, x+dx+sx-1, yy+dy+sy-1], fill=shadow)
    for x, yy in pts: d.rectangle([x, yy, x+sx-1, yy+sy-1], fill=col)

def ground(d, w, h, top, offset=0):
    """Grass strip then dirt, from row `top` down."""
    for x in range(w):
        drip = (0,1,0,0,2,1,0,1)[(x + offset) % 8]
        for y in range(top, h):
            k = y - top
            if k == 0: col = LIME
            elif k <= 2 + drip: col = HI if rnd.random() < .7 else RIM
            else: col = DIRT[rnd.choices(range(4), (6,3,2,1))[0]]
            d.point((x, y), fill=col)

def sky(d, w, h):
    a, b = (74, 150, 224), (190, 232, 250)
    for y in range(h):
        t = y / max(1, h-1)
        d.line([(0,y),(w-1,y)], fill=tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))+(255,))

def cloud(d, x, y):
    d.rectangle([x+2,y,x+7,y+1], fill=WHITE); d.rectangle([x,y+2,x+11,y+3], fill=WHITE); d.line([(x,y+4),(x+11,y+4)], fill=c('CBE3F2'))

def tree(d, x, base, big=1):
    d.rectangle([x-1, base-6*big, x+1, base], fill=c('6B4524')); d.line([(x+1,base-6*big),(x+1,base)], fill=c('4A2E16'))
    top = base - 6*big
    for (dx0,dy0,dx1,dy1) in ((-6,-4,6,1), (-4,-8,4,-4), (-2,-10,2,-8)):
        for yy in range(top+dy0*big, top+dy1*big+1):
            for xx in range(x+dx0*big, x+dx1*big+1):
                d.point((xx,yy), fill=rnd.choices([RIM, HI, FIELD, LIME], (5,3,2,1))[0])

def emblem(d, cx, cy, u):
    """Isometric grass block, half-width 2u."""
    top = [(cx,cy-2*u),(cx+2*u,cy-u),(cx,cy),(cx-2*u,cy-u)]
    left = [(cx-2*u,cy-u),(cx,cy),(cx,cy+2*u),(cx-2*u,cy+u)]
    right = [(cx+2*u,cy-u),(cx,cy),(cx,cy+2*u),(cx+2*u,cy+u)]
    d.polygon(left, fill=DIRT[0]); d.polygon(right, fill=DIRT[3]); d.polygon(top, fill=HI)
    lip = max(1, u//2)
    d.polygon([(cx-2*u,cy-u),(cx,cy),(cx,cy+lip),(cx-2*u,cy-u+lip)], fill=RIM)
    d.polygon([(cx+2*u,cy-u),(cx,cy),(cx,cy+lip),(cx+2*u,cy-u+lip)], fill=FIELD)
    for _ in range(u*u//2):
        x = rnd.randint(cx-u, cx+u); y = rnd.randint(cy-u-u//2, cy-u+u//2); d.point((x,y), fill=LIME)
    for line in (top+[top[0]], left+[left[0]], right+[right[0]]): d.line(line, fill=INK)

def frame(d, w, h, outer=GOLD, inner=INK):
    d.rectangle([0,0,w-1,h-1], outline=outer); d.rectangle([1,1,w-2,h-2], outline=inner)

def foil(d, w, h, base=FIELD, line=RIM):
    d.rectangle([0,0,w-1,h-1], fill=base)
    for k in range(-h, w, 8):
        d.line([(k,h-1),(k+h-1,0)], fill=line); d.line([(k+1,h-1),(k+h,0)], fill=line)

def banner(d, w, h):
    sky(d, w, h); cloud(d, 3, 13); cloud(d, 39, 11)
    d.rectangle([43,16,48,21], fill=GOLD); d.rectangle([44,17,46,19], fill=GOLDH)
    d.polygon([(8,30),(24,14),(40,30)], fill=c('6E8C99')); d.polygon([(20,18),(24,14),(28,18),(26,19),(24,17),(22,19)], fill=WHITE)
    d.polygon([(28,30),(42,20),(56,30)], fill=c('547480'))
    d.ellipse([-14,24,28,44], fill=FIELD); d.ellipse([26,25,70,46], fill=RIM)
    ground(d, w, h, 30)
    tree(d, 8, 29); tree(d, 49, 30)
    emblem(d, 28, 25, 4)
    d.rectangle([0,0,w-1,8], fill=DEEP); d.line([(0,9),(w,9)], fill=GOLD)
    text(d, 'OVERWORLD', 28, 2, GOLD, 1, 1)
    frame(d, w, h)

def banner_back(d, w, h):
    foil(d, w, h); emblem(d, w//2, 15, 5); text(d, 'CARDBOUND', w//2, 28); frame(d, w, h)

def lid_top(d, w, h):
    foil(d, w, h)
    d.rectangle([3,3,w-4,h-4], outline=GOLD)
    d.rectangle([6,6,w-7,16], fill=DEEP, outline=GOLDL); text(d, 'CARDBOUND', w//2, 9, WHITE)
    emblem(d, w//2, 28, 5)
    d.rectangle([4,37,w-5,44], fill=DEEP); text(d, 'OVERWORLD', w//2, 38)
    frame(d, w, h)

def lid_lip(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=DEEP); d.line([(0,1),(w,1)], fill=GOLD); d.line([(0,h-2),(w,h-2)], fill=GOLDL)
    for x in range(5, w-3, 6): d.rectangle([x,3,x+1,4], fill=GOLD)

def box_front(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=DEEP)
    text(d, 'OVERWORLD', w//2, 3, GOLD, 1, 1)
    ground(d, w, h, 11)
    d.line([(0,0),(w,0)], fill=GOLD)

def side(front_left, word):
    def paint(d, w, h):
        sky(d, w, h); cloud(d, 30 if front_left else 6, 10)
        d.ellipse([-10,15,26,32], fill=FIELD); d.ellipse([22,16,60,34], fill=RIM)
        ground(d, w, h, 21, 3)
        tree(d, 38 if front_left else 9, 20)
        d.rectangle([0,0,w-1,8], fill=DEEP); d.line([(0,9),(w,9)], fill=GOLD)
        text(d, word, w//2, 2)
        d.rectangle([0,0,w-1,h-1], outline=INK)
    return paint

def box_back(d, w, h):
    foil(d, w, h); d.rectangle([4,4,w-5,h-5], fill=DEEP, outline=GOLD)
    text(d, '9 PACKS', w//2, 8, WHITE); text(d, 'CARDBOUND', w//2, 17)

def inner(d, w, h):
    foil(d, w, h, c('0F2F12'), DEEP); d.line([(0,0),(w,0)], fill=RIM)

def floor(d, w, h): d.rectangle([0,0,w-1,h-1], fill=c('0B220D'))
def lid_under(d, w, h): foil(d, w, h, DEEP, FIELD); emblem(d, w//2, h//2+1, 6)
def edge(d, w, h): d.rectangle([0,0,w-1,h-1], fill=GOLDL)

def pack_front(d, w, h):              # 16x32
    sky(d, w, h)
    ground(d, w, h, 20)
    d.rectangle([0,0,w-1,4], fill=DEEP)
    emblem(d, 8, 16, 3)
    d.rectangle([0,27,w-1,31], fill=DEEP)
    for y0 in (0, 29):                # silver crimps
        for x in range(w):
            d.point((x,y0), fill=c('DBD8D8') if x % 2 else c('8A8AA0'))
            d.point((x,y0+1), fill=c('A7B1C6') if x % 2 else c('DBD8D8'))
            d.point((x,y0+2), fill=c('747486'))
    d.line([(0,3),(0,28)], fill=GOLD); d.line([(w-1,3),(w-1,28)], fill=GOLDL)

def pack_end(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=FIELD)
    for x in range(w): d.line([(x,0),(x,2)], fill=c('DBD8D8') if x % 2 else c('8A8AA0'))
    d.line([(0,4),(w,4)], fill=GOLD); d.line([(0,h-1),(w,h-1)], fill=INK)

def pack_side(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=FIELD); d.line([(0,0),(w,0)], fill=HI); d.line([(0,3),(w,3)], fill=GOLD); d.line([(0,h-1),(w,h-1)], fill=DEEP)

PAINT = {'BANNER_FRONT': banner, 'BANNER_BACK': banner_back, 'LID_TOP': lid_top, 'LID_UNDER': lid_under, 'BOX_FRONT': box_front,
         'BOX_BACK': box_back, 'SIDE_L': side(True, 'BOOSTER'), 'SIDE_R': side(False, 'BOOSTER'), 'INNER': inner, 'FLOOR': floor,
         'LID_LIP': lid_lip, 'EDGE': edge, 'PACK_FRONT': pack_front, 'PACK_END': pack_end, 'PACK_SIDE': pack_side}

def main():
    sheet = Image.new('RGBA', (64*S, 64*S), (0,0,0,0))
    for name, (x, y, w, h, _) in REGIONS.items():
        im = Image.new('RGBA', (w*S, h*S), (0,0,0,0))
        PAINT[name](ImageDraw.Draw(im), w*S, h*S)
        im.putalpha(255)
        sheet.paste(im, (x*S, y*S))
    sheet.save(HERE.parent / 'src/main/resources/assets/cardbound/textures/block/booster_box/overworld.png')

if __name__ == '__main__': main()
