#!/usr/bin/env python3
"""Basic art: the basic binder sheet (binder, blank binder, set binders without their own sheet) and the basic card back.
python3 tools/make_basic_art.py      (style: docs/ART_STYLE.md)"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from item_sheet_layout import BINDER
TEX = HERE.parent / 'src/main/resources/assets/cardbound/textures'
S = 4

def c(h): return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

def card_back():
    """32x48 pixels, saved at 4x."""
    INK, RIM, RIMH, RIML = c('14161F'), c('6B6E86'), c('9AA0C0'), c('484B60')
    F1, F2, F3 = c('262A3C'), c('323750'), c('3B4160')
    GOLD, GOLDH, GOLDL, WHITE = c('FFD24D'), c('FFF0A0'), c('B8841C'), c('FFFFFF')
    im = Image.new('RGBA', (32,48), INK); d = ImageDraw.Draw(im)
    for x, y in ((0,0),(30,0),(0,46),(30,46)): d.rectangle([x,y,x+1,y+1], fill=(0,0,0,0))
    d.rectangle([2,2,29,45], fill=RIM)                                   # bevelled silver frame
    d.line([(2,2),(29,2)], fill=RIMH); d.line([(2,2),(2,45)], fill=RIMH)
    d.line([(3,45),(29,45)], fill=RIML); d.line([(29,3),(29,45)], fill=RIML)
    for y in range(4,44):
        for x in range(4,28): d.point((x,y), fill=F1 if (x//2+y//2) % 2 == 0 else F2)
    for y, edge in ((4,7), (42,40)):                                     # gold-ended bars with a dark line
        top = min(y, y+1)
        for x0, x1, a, h, l in ((4,9,GOLD,GOLDH,GOLDL), (10,21,RIMH,c('C8CCE4'),RIM), (22,27,GOLD,GOLDH,GOLDL)):
            d.line([(x0,top),(x1,top)], fill=h); d.line([(x0,top+1),(x1,top+1)], fill=a if y == 4 else l)
        d.rectangle([4, 6 if y == 4 else 40, 27, 7 if y == 4 else 41], fill=INK)
    for x, y in ((6,10),(24,10),(6,36),(24,36)):                          # corner studs
        d.rectangle([x,y,x+1,y+1], fill=GOLD); d.point((x,y), fill=GOLDH); d.point((x+1,y+1), fill=GOLDL)
    d.rectangle([8,16,23,31], fill=INK)                                   # centre plate
    for p in ((8,16),(23,16),(8,31),(23,31)): d.point(p, fill=F2)
    # the gem: the same stepped shape, now faceted
    rows = [(18,14,17),(19,14,17),(20,12,19),(21,10,21),(22,10,21),(23,10,21),(24,10,21),(25,10,21),(26,10,21),(27,12,19),(28,14,17),(29,14,17)]
    for y, a, z in rows:
        for x in range(a, z+1): d.point((x,y), fill=GOLD if x+y < 44 else GOLDL)
    for y, a, z in ((20,14,17),(21,14,17),(22,12,19),(23,12,19),(24,12,19),(25,12,19),(26,14,17),(27,14,17)):
        for x in range(a, z+1): d.point((x,y), fill=RIMH if x+y > 39 else c('D6DAF0'))
    d.rectangle([14,22,17,25], fill=WHITE); d.point((17,25), fill=c('C8CCE4'))
    for p in ((14,18),(15,18),(10,21),(11,21),(12,20)): d.point(p, fill=GOLDH)
    for x, a, h, l in ((10,'2F8F32','5AC05C','1A5A1E'), (14,'9A221C','D04A3A','5E1511'), (18,'6A32A8','A066D8','3E1C6E')):   # set colours
        d.rectangle([x,34,x+3,35], fill=c(a)); d.line([(x,34),(x+3,34)], fill=c(h)); d.point((x+3,35), fill=c(l))
    return im.resize((128, 192), Image.NEAREST)

PAPER, PAPER2, PAPER3 = c('F4EBCB'), c('D8CBA0'), c('A8996E')
GREY = {k: c(v*3) for k, v in dict(ink='5A', deep='84', field='B4', rim='D0', lite='F4').items()}
GOLD, GOLDL = c('FFD24D'), c('B8841C')
def gfoil(d, w, h):
    for y in range(h):
        for x in range(w): d.point((x,y), fill=GREY['rim'] if (x+y) % 8 < 2 else GREY['field'])
def basic():
    def cover(d, w, h):
        gfoil(d, w, h); d.rectangle([3,3,w-4,h-4], outline=GREY['lite']); d.rectangle([4,4,w-5,h-5], outline=GREY['deep'])
        d.rectangle([0,0,w-1,h-1], outline=GREY['ink'])
    def front(d, w, h): cover(d, w, h); d.rectangle([9,17,26,34], outline=GREY['ink'])
    def back(d, w, h):
        cover(d, w, h); cx, cy = w//2, h//2
        d.polygon([(cx,cy-10),(cx+8,cy),(cx,cy+10),(cx-8,cy)], fill=GREY['lite'], outline=GREY['ink'])
        d.polygon([(cx,cy-5),(cx+4,cy),(cx,cy+5),(cx-4,cy)], fill=GREY['deep'])
    def spine(d, w, h):
        d.rectangle([0,0,w-1,h-1], fill=GREY['deep'])
        for y in (15,26,36): d.polygon([(w//2,y-3),(w//2+3,y),(w//2,y+3),(w//2-3,y)], fill=GREY['lite'], outline=GREY['ink'])
        d.line([(0,0),(0,h)], fill=GREY['rim']); d.line([(w-1,0),(w-1,h)], fill=GREY['ink'])
    def hinge(d, w, h): d.rectangle([0,0,w-1,h-1], fill=GREY['field']); d.line([(1,0),(1,h)], fill=GREY['lite']); d.line([(w-1,0),(w-1,h)], fill=GREY['ink'])
    return dict(FRONT=front, BACK=back, SPINE=spine, HINGE=hinge, 
                EDGE=lambda d,w,h: d.rectangle([0,0,w-1,h-1], fill=GREY['deep']), METAL=lambda d,w,h: d.rectangle([0,0,w-1,h-1], fill=GOLD))

def pages(d, w, h):
    d.rectangle([0,0,w-1,h-1], fill=PAPER)
    if h > w:
        for x in range(1, w, 2): d.line([(x,0),(x,h)], fill=PAPER2)
    else:
        for y in range(1, h, 2): d.line([(0,y),(w,y)], fill=PAPER2)

def corners_icon(d):
    for y in (13,49): d.rectangle([14,y,19,y+2], fill=GOLD)
    for x, y, dx, dy in ((49,7,-1,1), (49,57,-1,-1)):
        d.polygon([(x,y),(x+7*dx,y),(x,y+7*dy)], fill=GOLD); d.line([(x+7*dx,y),(x,y+7*dy)], fill=GOLDL)

def small_gem():
    """The same emblem redrawn smaller (10x10 gem on a 14x14 plate, transparent around it), so pixels stay sharp."""
    im = Image.new('RGBA', (16,16), (0,0,0,0)); d = ImageDraw.Draw(im)
    d.rectangle([1,1,14,14], fill=c('14161F'))
    for p in ((1,1),(14,1),(1,14),(14,14)): d.point(p, fill=(0,0,0,0))
    rows = [(3,6),(3,6),(1,8),(0,9),(0,9),(0,9),(0,9),(1,8),(3,6),(3,6)]
    for j, (a, z) in enumerate(rows):
        for i in range(a, z+1): d.point((3+i,3+j), fill=c('FFD24D') if i+j < 11 else c('B8841C'))
    for j, a, z in [(2,3,6)] + [(j,2,7) for j in range(3,7)] + [(7,3,6)]:
        for i in range(a, z+1): d.point((3+i,3+j), fill=c('D6DAF0') if i+j < 10 else c('9AA0C0'))
    d.rectangle([6,6,9,9], fill=c('FFFFFF')); d.point((9,9), fill=c('C8CCE4'))
    for p in ((6,3),(7,3),(3,6),(4,6),(4,5)): d.point(p, fill=c('FFF0A0'))
    return im

def front(d, w, h):
    gfoil(d, w, h); d.rectangle([3,3,w-4,h-4], outline=GREY['lite']); d.rectangle([4,4,w-5,h-5], outline=GREY['deep']); d.rectangle([0,0,w-1,h-1], outline=GREY['ink'])

def binder_sheet():
    """256x256. Leather is grey so the binder stays dyeable; the gem, metal and pages keep their colours."""
    sheet = Image.new('RGBA', (256, 256), (0, 0, 0, 0)); parts = {}
    gem = small_gem()
    for name, fn in dict(basic(), FRONT=front, PAGES_SIDE=pages, PAGES_TOP=pages).items():
        x, y, w, h = BINDER[name][:4]; im = Image.new('RGBA', (w*S, h*S), (0, 0, 0, 0))
        fn(ImageDraw.Draw(im), w*S, h*S); parts[name] = im; sheet.paste(im, (x*S, y*S))
    x, y = BINDER['EMBLEM'][:2]; sheet.paste(gem, (x*S, y*S))
    base = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(base)
    d.rectangle([13, 6, 54, 61], fill=GREY['ink']); d.rectangle([14, 7, 19, 57], fill=GREY['deep']); d.line([(14, 7), (14, 57)], fill=GREY['rim'])
    base.paste(parts['FRONT'].resize((30, 51), Image.NEAREST), (20, 7))
    trim = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); t = ImageDraw.Draw(trim)
    t.rectangle([50, 9, 52, 58], fill=PAPER); t.line([(51, 9), (51, 58)], fill=PAPER2); t.rectangle([18, 58, 52, 59], fill=PAPER3)
    corners_icon(t); trim.paste(gem, (27, 24), gem)
    for region, im in (('ICON_BASE', base), ('ICON_TRIM', trim)):
        x, y = BINDER[region][:2]; sheet.paste(im, (x*S, y*S))
    return sheet

def main():
    binder_sheet().save(TEX / 'item/binder_sheet/default.png')
    back = card_back()
    for name in ('base', 'cardbound'): back.save(TEX / f'gui/card_back/{name}.png')
    print('wrote the basic binder sheet and card back (base.png and cardbound.png)')

if __name__ == '__main__': main()
