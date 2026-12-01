#!/usr/bin/env python3
"""Deck box sheets (256x256 = 4x a 64x64 layout) and the two deck box models. python3 tools/make_deck_box_art.py [set]
default.png is grey and gets dyed in game (the pretend text is tinted black or white); the set sheets are painted in full colour."""
import json, random, subprocess, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageChops
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
RES = HERE.parent / 'src/main/resources/assets/cardbound'
OUT = RES / 'textures/item/deck_box_sheet'
S = 4
# region: x, y, w, h in layout units
R = {'BODY_FRONT': (0,0,8,11), 'BODY_SIDE': (8,0,6,11), 'BODY_BACK': (14,0,8,11), 'LID_FRONT': (22,0,8,5.5), 'LID_INK': (22,6,8,5.5),
     'LID_SIDE': (0,12,6,5.5), 'LID_BACK': (6,12,8,5.5), 'TOP': (14,12,8,6), 'BOTTOM': (22,12,8,6), 'INSIDE': (0,18,8,11), 'BODY_OPEN': (0,32,8,11), 'SIDE_OPEN': (8,32,6,11), 'IN_FRONT': (14,32,8,11),
     'IN_SIDE': (22,32,6,11), 'LID_IN_FRONT': (28,32,8,5.5), 'LID_IN_SIDE': (36,32,6,5.5), 'CARD_FACE': (0,44,8,12), 'EDGE_TOP': (8,44,7,5), 'EDGE_SIDE': (16,44,5,10)}
FRONT_EDGE = [19]*5 + [20,21] + [22]*18 + [21,20] + [19]*5                    # lowest lid pixel row per column
SIDE_EDGE = [19]*14 + [18,18,17,16,15,14,13,12,11,11]                          # front of the box is column 0
FRONT_RIM = [14,14,14,16,15,15,16,17,19,20] + [21]*12 + [20,19,17,16,15,15,16,14,14,14]   # open box: first painted row of the front wall (peaks, nicks, thumb dip)
SIDE_RIM = [14]*4 + [round(14 - 14*(i+1)/18) for i in range(18)] + [0]*2                  # the side walls climb to the hinge

def c(h): return tuple(int(h[i:i+2], 16) for i in (0,2,4)) + (255,)
def new(k): w, h = R[k][2:]; return Image.new('RGBA', (int(w*S), int(h*S)), (0,0,0,0))
def grey(v): return (v, v, v, 255)

def card_parts():
    """The open box's deck: the basic set's card back on the front card (all boxes) and the dark edges of the cards behind it."""
    art = Image.open(RES / 'textures/gui/card_back/base.png').convert('RGBA').resize((32,48), Image.NEAREST)
    face_ = Image.new('RGBA', art.size, c('14161F')); face_.alpha_composite(art)      # the art's clear corners become ink
    top, side = new('EDGE_TOP'), new('EDGE_SIDE')
    for im, flat in ((top, True), (side, False)):
        d = ImageDraw.Draw(im)
        for k in range(im.height if flat else im.width):
            col = (c('17110E'), c('4A3C32'), c('2A211C'))[k % 3]
            d.line([(0,k),(im.width,k)] if flat else [(k,0),(k,im.height)], fill=col)
    return {'CARD_FACE': face_, 'EDGE_TOP': top, 'EDGE_SIDE': side}

def open_parts(p, rim, inner, lid_in):
    """The cut-out pieces only the open box uses. p already holds BODY_OPEN and SIDE_OPEN without the closed lid's shadow."""
    for k, prof in (('BODY_OPEN', FRONT_RIM), ('SIDE_OPEN', SIDE_RIM)): notch(p[k], prof, rim)
    for k, prof in (('IN_FRONT', FRONT_RIM), ('IN_SIDE', SIDE_RIM)):
        p[k] = new(k); ImageDraw.Draw(p[k]).rectangle([0,0,p[k].width,p[k].height], fill=inner); notch(p[k], prof, rim)
    for k, edge in (('LID_IN_FRONT', FRONT_EDGE), ('LID_IN_SIDE', SIDE_EDGE)):
        p[k] = new(k); ImageDraw.Draw(p[k]).rectangle([0,0,p[k].width,p[k].height], fill=lid_in); cut(p[k], edge, rim)

def notch(im, profile, rim):
    """Cuts the open box's top edge: clear above the profile, a one pixel rim on it."""
    px = im.load()
    for x, top in enumerate(profile):
        for y in range(top): px[x,y] = (0,0,0,0)
        px[x,top] = rim

def shade_under(im, edge):
    """The lid's shadow on the body just below its edge."""
    px = im.load()
    for x, e in enumerate(edge):
        top = round(e*1.027 - .6)
        for k, f in enumerate((.76, .89)):
            r, g, b, a = px[x, top+k]; px[x, top+k] = (int(r*f), int(g*f), int(b*f), a)

def cut(im, edge, line=None, line2=None):
    """Cuts a lid face along its curved lower edge and draws the rim on it."""
    px = im.load()
    for x, e in enumerate(edge):
        lo = min([e] + edge[max(0,x-1):x+2])
        for y in range(im.height):
            if y >= e: px[x,y] = (0,0,0,0)
            elif y >= lo-1 and line: px[x,y] = line
            elif y >= lo-2 and line2: px[x,y] = line2

def pretend_text(d):
    """Marks that read as a printed logo from a distance but are no letters: (x, y, width, height) bars."""
    for x, y, w, h in ((3,9,4,3), (8,9,2,3), (11,9,5,3), (19,9,3,3), (23,9,6,3),     # the "logo": two words
                       (23,6,2,1), (26,6,3,1), (19,14,4,1), (24,14,5,1)):            # small print above and below
        d.rectangle([x, y, x+w-1, y+h-1], fill=grey(255))

def default_parts():
    rnd = random.Random(5); p = {}
    def flat(k, v):
        im = new(k); px = im.load()
        for y in range(im.height):
            for x in range(im.width): px[x,y] = grey(v + rnd.choice((-3,0,0,0,2)))
        return im, ImageDraw.Draw(im)
    for k, edge in (('BODY_FRONT', FRONT_EDGE), ('BODY_SIDE', SIDE_EDGE), ('BODY_BACK', None)):
        im, d = flat(k, 228); w, h = im.size
        d.line([(0,0),(0,h)], fill=grey(212)); d.line([(w-1,0),(w-1,h)], fill=grey(255)); d.line([(0,h-1),(w,h-1)], fill=grey(204))
        if k == 'BODY_SIDE': d.line([(0,0),(0,h-2)], fill=grey(255)); d.line([(w-1,0),(w-1,h)], fill=grey(212))
        if k != 'BODY_BACK': p[k.replace('BODY_FRONT', 'BODY_OPEN').replace('BODY_SIDE', 'SIDE_OPEN')] = im.copy()
        if edge: shade_under(im, edge)
        p[k] = im
    for k, edge in (('LID_FRONT', FRONT_EDGE), ('LID_SIDE', SIDE_EDGE), ('LID_BACK', None)):
        im, d = flat(k, 238); w, h = im.size
        d.line([(0,0),(w,0)], fill=grey(255))
        d.line([(0 if k == 'LID_SIDE' else w-1, 0), (0 if k == 'LID_SIDE' else w-1, h)], fill=grey(255))
        if edge: cut(im, edge, grey(210))
        else: d.line([(1,3),(w-2,3)], fill=grey(200)); d.line([(0,h-1),(w,h-1)], fill=grey(205))
        p[k] = im
    ink = new('LID_INK'); d = ImageDraw.Draw(ink)
    ink = new('LID_INK'); pretend_text(ImageDraw.Draw(ink)); p['LID_INK'] = ink
    im, d = flat('TOP', 242); d.rectangle([0,0,im.width-1,im.height-1], outline=grey(255)); d.line([(2,im.height-4),(im.width-3,im.height-4)], fill=grey(212)); p['TOP'] = im
    p['BOTTOM'] = flat('BOTTOM', 200)[0]; p['INSIDE'] = flat('INSIDE', 140)[0]; p.update(card_parts()); open_parts(p, grey(255), grey(140), grey(185))
    return p

def set_parts(key):
    """Reuses the booster box painters of the set, so colours, ground and emblem match. Saving is switched off while importing them."""
    save = Image.Image.save; Image.Image.save = lambda *a, **k: None
    import make_overworld_box_art as b
    if key in ('nether', 'end'):
        import make_nether_end_box_art as n
        if hasattr(n, 'paint_set'): n.paint_set(key)
    Image.Image.save = save
    def paint(k, fn):
        im = new(k); fn(ImageDraw.Draw(im), *im.size); return im
    cy = 12 if key == 'nether' else 11
    def body(d, w, h, left):
        top, bot = {'overworld': ((74,150,224),(190,232,250)), 'nether': ((42,5,8),(168,51,26)), 'end': ((5,2,14),(46,22,84))}[key]
        for y in range(h): d.line([(0,y),(w,y)], fill=tuple(int(a+(z-a)*y/h) for a, z in zip(top, bot))+(255,))
        rnd = random.Random(w + left)
        if key == 'overworld':
            d.ellipse([-14,30,18,50], fill=b.FIELD); d.ellipse([14,31,44,52], fill=b.RIM)
            b.ground(d, w, h, 36, left); b.tree(d, 6 if left else w-7, 35)
        else:
            for _ in range(22): d.point((rnd.randrange(w), rnd.randrange(22,35)), fill=c('FFC050' if key == 'nether' else 'D65BD6'))
            x = 7 if left else w-8
            if key == 'nether':
                d.rectangle([x-1,29,x+1,35], fill=c('8A4A4A')); d.rectangle([x-5,26,x+5,29], fill=c('B01E28')); d.rectangle([x-3,24,x+3,25], fill=c('E0404A'))
            else:
                for q in ((x-1,26,x+1,35), (x-4,29,x-1,30), (x+1,31,x+4,32)): d.rectangle(q, fill=c('8A5A9A'))
                for qx, qy in ((x-6,26), (x-2,23), (x+3,28)): d.rectangle([qx,qy,qx+3,qy+3], fill=c('E0B8E8'), outline=c('6A3A7A'))
            lead, mats = ('FF8A1E', ['7A2424','641B1D','8E2E2A','45100F']) if key == 'nether' else ('F4F6C8', ['C9CC8C','B4B778','DDE0A4','8F9260'])
            for px_ in range(w):
                for y in range(36, h): d.point((px_,y), fill=c(lead) if y == 36 else c(rnd.choice(mats)))
        d.line([(0,h-1),(w,h-1)], fill=b.INK)
    p = {}
    for k, edge, left in (('BODY_FRONT', FRONT_EDGE, 1), ('BODY_SIDE', SIDE_EDGE, 0), ('BODY_BACK', None, 1)):
        p[k] = paint(k, lambda d, w, h: body(d, w, h, left))
        if k != 'BODY_BACK': p[k.replace('BODY_FRONT', 'BODY_OPEN').replace('BODY_SIDE', 'SIDE_OPEN')] = p[k].copy()
        if edge: shade_under(p[k], edge)
    for k, edge in (('LID_FRONT', FRONT_EDGE), ('LID_SIDE', SIDE_EDGE), ('LID_BACK', None)):
        im = paint(k, lambda d, w, h: (b.foil(d, w, h, b.FIELD, b.RIM), d.line([(0,0),(w,0)], fill=b.GOLD)))
        if k != 'LID_SIDE': b.emblem(ImageDraw.Draw(im), 16, cy if edge else 11, 4)
        if edge: cut(im, edge, b.GOLD, b.INK)
        else: ImageDraw.Draw(im).line([(0,im.height-1),(im.width,im.height-1)], fill=b.GOLD)
        p[k] = im
    def top(d, w, h):
        b.foil(d, w, h, b.FIELD, b.RIM); d.rectangle([0,0,w-1,h-1], outline=b.GOLD); d.rectangle([2,2,w-3,h-3], outline=b.INK); b.emblem(d, w//2, h//2 + (2 if key == 'nether' else 0), 3)
    p['TOP'] = paint('TOP', top)
    p['BOTTOM'] = paint('BOTTOM', lambda d, w, h: d.rectangle([0,0,w,h], fill=b.INK))
    p['INSIDE'] = paint('INSIDE', lambda d, w, h: b.foil(d, w, h, b.INK, b.DEEP))
    p.update(card_parts()); open_parts(p, b.GOLD, b.DEEP, b.DEEP); p['LID_INK'] = new('LID_INK')
    return p

def sheet(parts, name):
    s = Image.new('RGBA', (64*S, 64*S), (0,0,0,0))
    for k, im in parts.items(): s.paste(im, (R[k][0]*S, R[k][1]*S))
    OUT.mkdir(parents=True, exist_ok=True); s.save(OUT / f'{name}.png')

# ---- models
def face(region, sx=0, sy=0, w=None, h=None, tint=0, flip=False):
    x, y, rw, rh = R[region]; w = rw if w is None else w; h = rh if h is None else h
    u0, v0, u1, v1 = (x+sx)/4, (y+sy)/4, (x+sx+w)/4, (y+sy+h)/4
    if flip: u0, u1 = u1, u0
    f = {'uv': [u0,v0,u1,v1], 'texture': '#sheet'}
    if tint is not None: f['tintindex'] = tint
    return f
def el(a, b, **faces): return {'from': list(a), 'to': list(b), 'faces': faces}

def closed():
    return [el((4,0,5), (12,11,11), north=face('BODY_FRONT'), south=face('BODY_BACK'), west=face('BODY_SIDE'), east=face('BODY_SIDE', flip=True), down=face('BOTTOM')),
            el((3.85,5.5,4.85), (12.15,11.15,11.15), north=face('LID_FRONT'), south=face('LID_BACK'), west=face('LID_SIDE'), east=face('LID_SIDE', flip=True), up=face('TOP')),
            el((3.85,5.5,4.83), (12.15,11.15,4.83), north=face('LID_INK', tint=1))]

def opened():
    """Like the real box: thin walls with a notched rim, the deck standing inside, and the whole cap (flaps and print) tipped back on its hinge."""
    out = [el((4,0,5), (12,0.25,11), down=face('BOTTOM'), up=face('INSIDE', h=6)),
           el((4,0,5), (12,11,5.25), north=face('BODY_OPEN'), south=face('IN_FRONT')),
           el((4,0,10.75), (12,11,11), south=face('BODY_BACK'), north=face('INSIDE')),
           el((4,0,5), (4.25,11,11), west=face('SIDE_OPEN'), east=face('IN_SIDE', flip=True)),
           el((11.75,0,5), (12,11,11), east=face('SIDE_OPEN', flip=True), west=face('IN_SIDE'))]
    plain = lambda region, w, h: face(region, w=w, h=h, tint=None)
    out.append(el((4.8,2.0,5.6), (11.2,11.6,10.4), north=plain('CARD_FACE', 8, 12), south=plain('CARD_FACE', 8, 12),
                  west=plain('EDGE_SIDE', 5, 10), east=plain('EDGE_SIDE', 5, 10), up=plain('EDGE_TOP', 7, 5)))
    lid = [el((3.85,5.5,4.85), (12.15,11.15,5.0), north=face('LID_FRONT'), south=face('LID_IN_FRONT')),
           el((3.85,5.5,4.85), (4.0,11.15,11.15), west=face('LID_SIDE'), east=face('LID_IN_SIDE', flip=True)),
           el((12.0,5.5,4.85), (12.15,11.15,11.15), east=face('LID_SIDE', flip=True), west=face('LID_IN_SIDE')),
           el((3.85,11.0,4.85), (12.15,11.15,11.15), up=face('TOP'), down=face('INSIDE', h=6), south=face('TOP', h=.25)),
           el((3.85,5.5,4.83), (12.15,11.15,4.83), north=face('LID_INK', tint=1))]
    for e in lid: e['rotation'] = {'origin': [8,11,11], 'axis': 'x', 'angle': 45}
    return out + lid

def models():
    path = RES / 'models/item/deck_box.json'; old = json.loads(path.read_text())
    disp = old['display']; disp['gui'] = {'rotation': [30,225,0], 'translation': [0,2.2,0], 'scale': [1,1,1]}
    open_disp = dict(disp, gui={'rotation': [30,225,0], 'translation': [0,0.8,0], 'scale': [0.85]*3})
    tex = {'sheet': 'cardbound:item/deck_box_sheet/default', 'particle': 'cardbound:item/deck_box_sheet/default'}
    base = {'parent': 'block/block', 'textures': tex, 'elements': closed(), 'display': disp,
            'overrides': [{'predicate': {'cardbound:open': 1}, 'model': 'cardbound:item/deck_box_open'}]}
    path.write_text(json.dumps(base, indent=1))
    (RES / 'models/item/deck_box_open.json').write_text(json.dumps({'parent': 'block/block', 'textures': tex, 'elements': opened(), 'display': open_disp}, indent=1))
    (RES / 'models/item/deck_box_closed.json').unlink(missing_ok=True)

if __name__ == '__main__':
    if len(sys.argv) > 1: sheet(set_parts(sys.argv[1]), sys.argv[1])
    else:
        sheet(default_parts(), 'default'); models()
        for k in ('overworld', 'nether', 'end'): subprocess.run([sys.executable, __file__, k], check=True)   # one process per theme
