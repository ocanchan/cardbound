#!/usr/bin/env python3
"""Cardbound card frames (style guide: docs/ART_STYLE.md). Needs Pillow.

  python3 tools/make_card_frames.py                      rebuild every built-in card from the pictures in tools/card_art/
  python3 tools/make_card_frames.py templates            blank frames and labelled maps into docs/
  python3 tools/make_card_frames.py unit NAME SET COST RARITY ART.png OUT.png
  python3 tools/make_card_frames.py location NAME SET ART.png OUT.png
SET is overworld, nether or end. RARITY is common, uncommon, rare or epic. COST is 1 to 5.
Unit pictures are 10x12 or 20x24; location pictures are 41x17 (upright landscape)."""
import random, re, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
TEX = ROOT / 'src/main/resources/assets/cardbound/textures/item'
JAVA = ROOT / 'src/main/java/com/cardbound/sets'
DOCS = ROOT / 'docs'

def canvas(card):
    """The item texture: 64x64 with the 32x48 card at (16, 8)."""
    full = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); full.paste(card, (16, 8)); return full

def c(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))+(255,)
SET={'overworld':dict(INK='0E2A12',DEEP='123A14',FIELD='1F5F22',RIM='2F8F32'),
     'nether':dict(INK='1C0606',DEEP='3A0F0F',FIELD='5E1511',RIM='8E2620'),
     'end':dict(INK='0E0620',DEEP='1E0F3A',FIELD='3E1C6E',RIM='5E2E96')}
# rarity: (bright, dark, pips)  -- vanilla tooltip colours
RAR={'COMMON':('DDE2EA','7E8494',1),'UNCOMMON':('FFD24D','B8841C',2),'RARE':('62E8F0','1E8A9C',3),'EPIC':('F28AF0','8E2E9C',4)}
ICON={'overworld':(['..g..','.gGg.','gGGGg','bgGgB','.bbB.'],dict(g='8FD05A',G='5AA03C',b='8B5A2B',B='5A3A1A')),
      'nether':(['..o..','.oO..','.oYOo','oOYYO','.oOo.'],dict(o='F2651A',O='FFA030',Y='FFE070')),
      'end':(['.eee.','ewwwe','ewkwe','ewwwe','.eee.'],dict(e='DDE0A4',w='2F8F7A',k='0E0620'))}
def ground(d,s,x0,y0,x1,y1,rnd):
    for x in range(x0,x1+1):
        drip=(0,1,0,0,1,0)[x%6]
        for y in range(y0,y1+1):
            k=y-y0
            if s=='overworld': col='8FD05A' if k==0 else rnd.choice(['5AA03C','2F8F32']) if k<=drip+1 else rnd.choices(['8B5A2B','79491F','9C6A38','5A3A1A'],(6,3,2,1))[0]
            elif s=='nether': col='FFC050' if k==0 else rnd.choice(['FF8A1E','F2651A']) if k<=drip else rnd.choices(['7A2424','641B1D','8E2E2A','45100F'],(6,3,2,1))[0]
            else: col='F4F6C8' if k==0 else rnd.choices(['C9CC8C','B4B778','DDE0A4','8F9260'],(6,3,2,1))[0]
            d.point((x,y),fill=c(col))
def foil(d,s,x0,y0,x1,y1):
    p=SET[s]
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): d.point((x,y),fill=c(p['RIM'] if (x+y)%6<2 else p['FIELD']))
def icon(d,s,x,y):
    rows,pal=ICON[s]
    for j,r in enumerate(rows):
        for i,ch in enumerate(r):
            if ch!='.': d.point((x+i,y+j),fill=c(pal[ch]))
def shell(d,s,w,h,hi,lo):
    ink=c(SET[s]['INK'])
    d.rectangle([0,0,w-1,h-1],fill=ink)
    for pt in ((0,0),(w-1,0),(0,h-1),(w-1,h-1)): d.point(pt,fill=(0,0,0,0))
    d.line([(1,1),(w-2,1)],fill=c(hi)); d.line([(1,1),(1,h-2)],fill=c(hi))
    d.line([(2,h-2),(w-2,h-2)],fill=c(lo)); d.line([(w-2,2),(w-2,h-2)],fill=c(lo))
def corners(d,w,h,col,n=3):
    for x,dx in ((2,1),(w-3,-1)):
        for y,dy in ((2,1),(h-3,-1)):
            d.line([(x,y),(x+dx*(n-1),y)],fill=col); d.line([(x,y),(x,y+dy*(n-1))],fill=col)

def unit(name,s,cost,rar,art=None):
    rnd=random.Random(name); hi,lo,pips=RAR[rar]; p=SET[s]
    im=Image.new('RGBA',(32,48),(0,0,0,0)); d=ImageDraw.Draw(im)
    shell(d,s,32,48,hi,lo); foil(d,s,2,2,29,45)
    # top plate: set icon left, one pip per cost point right
    d.rectangle([3,3,28,9],fill=c(p['DEEP'])); icon(d,s,4,4)
    for i in range(cost):
        x=26-i*3; d.rectangle([x,5,x+1,7],fill=c('FFD24D')); d.point((x,5),fill=c('FFF0A0')); d.point((x+1,7),fill=c('B8841C'))
    # art window (existing 10x12 art, doubled)
    d.rectangle([4,10,27,36],fill=c(p['INK'])); d.rectangle([5,11,26,36],outline=c(hi))
    if art is not None: im.paste(art.convert('RGBA').resize((20,24),Image.NEAREST),(6,12))
    ground(d,s,3,37,28,41,rnd)
    # bottom plate: 1 to 4 rarity gems
    d.rectangle([3,42,28,45],fill=c(p['DEEP']))
    x=16-(pips*5-1)//2
    for i in range(pips):
        cx=x+i*5+1
        for dx,dy,col in ((0,0,hi),(1,0,hi),(2,0,hi),(1,-1,hi),(1,1,lo),(1,0,'FFFFFF')): d.point((cx+dx,43+dy+0),fill=c(col))
    if pips>=3: corners(d,32,48,c(hi),3 if pips==3 else 5)
    return canvas(im)

def location(name,s,art=None):
    rnd=random.Random(name); p=SET[s]; hi,lo='62E8F0','1E8A9C'
    im=Image.new('RGBA',(48,32),(0,0,0,0)); d=ImageDraw.Draw(im)       # drawn upright (landscape)
    shell(d,s,48,32,'FFD24D' if s!='end' else 'E8B0FF','B8841C' if s!='end' else '8A4FB0')
    d.rectangle([3,3,45,21],outline=c('FFD24D' if s!='end' else 'E8B0FF'))
    if art is not None: im.paste(art.convert('RGBA').resize((41,17),Image.NEAREST),(4,4))
    ground(d,s,2,23,45,29,rnd)
    d.rectangle([3,23,11,29],fill=c(p['DEEP']),outline=c(p['INK']))
    for j,half in enumerate((0,1,2,1,0)):
        d.line([(7-half,24+j),(7+half,24+j)],fill=c(hi if j<3 else lo))
    d.point((6,25),fill=c('FFFFFF'))
    d.rectangle([36,23,44,29],fill=c(p['DEEP']),outline=c(p['INK'])); icon(d,s,38,24)
    return canvas(im.rotate(90,expand=True))     # turned a quarter so it fills the portrait card shape

def build():
    units = re.findall(r'new Def\("(\w+)", "(\w+)", (\d+), \d+, \d+, Rarity\.(\w+)\)', (JAVA / 'SetCards.java').read_text())
    locs = re.findall(r'new LocDef\("(\w+)", "(\w+)"\)', (JAVA / 'SetLocations.java').read_text())
    for n, s, cost, rar in units:
        unit(n, s, int(cost), rar, Image.open(HERE / f'card_art/card/{n}.png')).save(TEX / f'card/{n}.png')
    for n, s in locs:
        location(n, s, Image.open(HERE / f'card_art/location/{n}.png')).save(TEX / f'location/{n}.png')
    print(f'wrote {len(units)} unit cards and {len(locs)} location cards')

UNIT_MAP = [('TOP PLATE', 3, 3, 26, 7), ('SET ICON', 4, 4, 5, 5), ('COST PIPS', 14, 5, 14, 3), ('ART 20x24', 6, 12, 20, 24),
            ('GROUND', 3, 37, 26, 5), ('RARITY GEMS', 3, 42, 26, 4)]
LOCATION_MAP = [('ART 41x17', 4, 4, 41, 17), ('DIAMOND', 3, 23, 9, 7), ('GROUND', 12, 23, 24, 7), ('SET ICON', 36, 23, 9, 7)]

def labelled(card, regions, scale=12):
    big = card.resize((card.width * scale, card.height * scale), Image.NEAREST)
    out = Image.new('RGBA', (big.width + 330, max(big.height, len(regions) * 56) + 40), (40, 40, 48, 255))
    out.alpha_composite(big, (20, 20)); d = ImageDraw.Draw(out)
    try: font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 15)
    except OSError: font = ImageFont.load_default()
    cols = [(255, 90, 200), (90, 220, 255), (255, 230, 80), (255, 255, 255), (120, 255, 130), (255, 140, 80)]
    for i, (name, x, y, w, h) in enumerate(regions):
        col = cols[i % len(cols)]
        d.rectangle([20 + x * scale, 20 + y * scale, 19 + (x + w) * scale, 19 + (y + h) * scale], outline=col, width=3)
        d.text((big.width + 40, 24 + i * 56), f'{name}\nat {x},{y}  size {w}x{h}', fill=col, font=font)
    return out

def templates():
    out = DOCS / 'card_templates'; out.mkdir(parents=True, exist_ok=True)
    for s in SET:
        for rar in RAR: unit(f'blank_{s}_{rar}', s, 1, rar).save(out / f'unit_{s}_{rar.lower()}.png')
        location(f'blank_{s}', s).save(out / f'location_{s}.png')
    labelled(unit('map', 'overworld', 5, 'EPIC').crop((16, 8, 48, 56)), UNIT_MAP).save(DOCS / 'card_unit_map.png')
    upright = location('map', 'overworld').crop((16, 8, 48, 56)).rotate(-90, expand=True)
    labelled(upright, LOCATION_MAP).save(DOCS / 'card_location_map.png')
    print('wrote blank frames and maps into docs/')

def main(a):
    if not a: build()
    elif a == ['templates']: templates()
    elif a[0] == 'unit' and len(a) == 7:
        unit(a[1], a[2], max(1, min(5, int(a[3]))), a[4].upper(), Image.open(a[5])).save(a[6])
    elif a[0] == 'location' and len(a) == 5:
        location(a[1], a[2], Image.open(a[3])).save(a[4])
    else: sys.exit(__doc__)

if __name__ == '__main__': main(sys.argv[1:])
