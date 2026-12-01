#!/usr/bin/env python3
"""Original oak pixel art for the binder shelf and lectern, in the look of modern furniture mods: 1 texture pixel per model pixel,
speckled light wood, framed sunk panels, a shaded dark interior. No pixels or models are taken from another mod.
Each face gets its own region of textures/block/binder_furniture/<name>.png. Texture slot names are kept, so it can be re-run.
make_binder_furniture_models.py runs it after writing the models."""
import json, random
from pathlib import Path
from PIL import Image, ImageDraw
RES = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/cardbound'
SIZE = 128

LIGHT = [(190,153,96), (190,153,96), (196,160,102), (182,145,90), (165,129,78)]        # speckled face wood
PANEL = [(155,121,72), (150,117,69), (161,127,76), (143,111,65)]                     # sunk panel
EDGE_HI, EDGE, EDGE_LO, DARK = (205,170,110), (128,99,58), (103,79,46), (74,55,31)

def col(rgb, f=1.0): return tuple(max(0, min(255, int(v*f))) for v in rgb) + (255,)

def speckle(im, tones, rnd, box=None):
    px = im.load(); x0, y0, x1, y1 = box or (0, 0, im.width-1, im.height-1)
    for y in range(y0, y1+1):
        for x in range(x0, x1+1): px[x,y] = col(rnd.choice(tones))

def slab(im, d, rnd):
    """A plain board: light top edge, darker bottom edge."""
    speckle(im, LIGHT, rnd); w, h = im.size
    if h > 1:
        d.line([(0,0),(w-1,0)], fill=col(EDGE_HI)); d.line([(0,h-1),(w-1,h-1)], fill=col(EDGE))
    if h > 4: d.line([(0,0),(0,h-1)], fill=col(EDGE_HI)); d.line([(w-1,0),(w-1,h-1)], fill=col(EDGE))

def panel(im, d, rnd, x0, y0, x1, y1):
    speckle(im, PANEL, rnd, (x0,y0,x1,y1))
    d.line([(x0,y0),(x1,y0)], fill=col(EDGE_LO)); d.line([(x0,y0),(x0,y1)], fill=col(EDGE_LO))
    d.line([(x0,y1),(x1,y1)], fill=col(EDGE_HI)); d.line([(x1,y0),(x1,y1)], fill=col(EDGE_HI))

def interior(im, d, rnd):
    w, h = im.size; px = im.load()
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w-1-x, h-1-y)
            px[x,y] = col((96,71,42), (0.55, 0.72, 0.88)[min(edge,2)] if edge < 3 else 1.0 - 0.04*rnd.randrange(2))

def paint(name, slot, face, a, b, w, h):
    rnd = random.Random(f'{name}{slot}{face}{a}{b}')
    im = Image.new('RGBA', (w,h)); d = ImageDraw.Draw(im)
    if slot == 'leather':                                               # grey so a binder colour can tint it
        for y in range(h):
            for x in range(w): im.putpixel((x,y), col((rnd.choice((196,200,204)),)*3))
        d.line([(0,h-1),(w,h-1)], fill=col((140,140,140)))
    elif slot == 'page':
        d.rectangle([0,0,w,h], fill=col((236,226,198)))
        for x in (1,3,5):
            for y in (1,4,7): d.line([(x,y),(x,y+1)], fill=col((189,172,132)))
        gx = w-1 if a[0] < 4 else 0
        d.line([(gx,0),(gx,h)], fill=col((200,186,150)))
    elif name == 'binder_shelf':
        if slot == 'inner': interior(im, d, rnd)
        elif face in ('west','east') and w >= 14:                         # outer side: framed panel (the back board adds 1 px at the rear)
            slab(im, d, rnd); panel(im, d, rnd, *((2,2,w-2,h-3) if face == 'west' else (1,2,w-3,h-3)))
        elif face == 'south' and w >= 14: slab(im, d, rnd); panel(im, d, rnd, 2, 2, w-3, h-3)
        elif face == 'up' and a[1] >= 15: slab(im, d, rnd)
        else:
            slab(im, d, rnd)
            if face == 'north' and a[1] == 1 and b[2] <= 1: d.line([(0,0),(w,0)], fill=col(EDGE_HI))
    else:
        slab(im, d, rnd)
        if slot == 'top' and face == 'up': panel(im, d, rnd, 2, 2, w-3, h-3)
        elif a == [5,2,5] and face != 'up' and h > 6: panel(im, d, rnd, 1, 1, w-2, h-2)       # the post
        elif a[1] == 10: speckle(im, PANEL, rnd)                                              # stem under the slope
        elif a[1] == 0 and face not in ('up','down'): d.line([(0,h-1),(w,h-1)], fill=col(DARK))   # base
        elif slot == 'wood' and face == 'down': speckle(im, PANEL, rnd)
    return im

def build(name, models):
    sheet = Image.new('RGBA', (SIZE,SIZE), (0,0,0,0)); done = {}
    loaded = {m: json.loads((RES/f'models/block/{m}.json').read_text()) for m in models}
    todo = []
    for m in loaded.values():
        for e in m['elements']:
            a, b = e['from'], e['to']; dx, dy, dz = (b[i]-a[i] for i in range(3))
            for f, fc in e['faces'].items():
                fw, fh = (dx,dy) if f in ('north','south') else (dz,dy) if f in ('east','west') else (dx,dz)
                w, h = max(1, round(fw)), max(1, round(fh))
                todo.append((h, w, json.dumps([fc['texture'], f, a, b]), fc, f, a, b))
    x = y = row = 0
    for h, w, key, fc, f, a, b in sorted(todo, key=lambda t: (-t[0], -t[1], t[2])):          # shelf packing, tallest first
        if key not in done:
            if x + w > SIZE: x, y, row = 0, y+row, 0
            assert y + h <= SIZE, 'sheet is full'
            sheet.paste(paint(name, fc['texture'][1:], f, a, b, w, h), (x, y))
            done[key] = [v*16/SIZE for v in (x, y, x+w, y+h)]
            x, row = x+w, max(row, h)
        fc['uv'] = done[key]; fc.pop('rotation', None)
    out = RES/'textures/block/binder_furniture'; out.mkdir(parents=True, exist_ok=True); sheet.save(out/f'{name}.png')
    for m, data in loaded.items():
        data['textures'] = {k: f'cardbound:block/binder_furniture/{name}' for k in data['textures']}
        (RES/f'models/block/{m}.json').write_text(json.dumps(data, indent=2))

def main():
    build('binder_shelf', ['binder_shelf'])
    build('binder_lectern', ['binder_lectern', 'binder_lectern_open'])

if __name__ == '__main__': main()
