#!/usr/bin/env python3
"""Cardbound set art in the Buddycards style: booster packs and booster boxes (16x16 grid, silver crimped foil) and book-shaped binders (32x32).

  python tools/make_set_art.py        # needs: pip install pillow

Pack / box shapes are the Buddycards ones (slim 8x14 pack with crimped silver ends; box = four silver strips with a label and two lights,
a 3x2 tray of pack tops, a plain base), recoloured for each set. Binder = two layers: item/binder.png (the leather cover, grey, dyed in game) and a
detail layer (outline, page edges, spine bands, corner guards, emblem plate) that is never dyed.
Writes under src/main/resources/assets/cardbound/textures/: item/pack/<set>.png, block/<set>_booster_box_{side,top,bottom}.png,
item/binder.png, item/binder_trim.png, item/binder_<set>.png."""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / 'src/main/resources/assets/cardbound/textures'

def rgb(h): return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
def mix(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)

SETS = {
    'overworld': dict(field='1F5F22', dark='123A14', rim='2F8F32', accent='FFD24D', hi='5AA03C'),
    'nether':    dict(field='5E1511', dark='3A0F0F', rim='9A221C', accent='FFA030', hi='E8833A'),
    'end':       dict(field='3E1C6E', dark='1E0F3A', rim='6A32A8', accent='E8B0FF', hi='D65BD6'),
}

# ---- emblems (8x8 for the binder plate, 6x6 for the pack); '.' is empty. Colours per emblem.
EMB8 = {
    'overworld': (['.gggggg.', 'gGGGgGGg', 'GgGGGGgG', 'bbbbbbbb', 'bBbbbBbb', 'bbbBbbbb', 'bBbbbbBb', '.bbbbbb.'],
                  dict(g='5AA03C', G='2F8F32', b='8B5A2B', B='5A3A1A')),
    'nether':    (['...r....', '..rOr...', '.rOOOr.r', '.rOyOOr.', 'rOOyyOOr', 'rOyyyyOr', '.rOyyOr.', '..rOOr..'],
                  dict(r='9A221C', O='FFA030', y='F2C94C')),
    'end':       (['...pp...', '.pppppp.', 'pwwwwwwp', 'pwwkkwwp', 'pwwkkwwp', 'pwwwwwwp', '.pppppp.', '...pp...'],
                  dict(p='D65BD6', w='ECEBE6', k='191919')),
    'mtg':       (['...WW...', '...WW...', 'GG.yy.UU', 'GG.yy.UU', '........', '.RR..BB.', '.RR..BB.', '........'],
                  dict(W='F8F4D8', U='4A8FE0', B='7A5C8E', R='E04A3A', G='3FA050', y='F2C94C')),
    'gundam':    (['y......y', 'yy....yy', '.yy..yy.', '..yyyy..', '.bwwwwb.', '.wgwwgw.', '.wwrrww.', '..wwww..'],
                  dict(y='F2C94C', b='3A5FC4', w='ECEEF8', g='3FD080', r='E04A3A')),
    'gfl':       (['...oo...', '..o..o..', '.o.ww.o.', 'oowwwwoo', 'oowwwwoo', '.o.ww.o.', '..o..o..', '...oo...'],
                  dict(o='FFB600', w='EEF0F8')),
}
EMB6 = {
    'overworld': (['.gggg.', 'gGGGGg', 'bbbbbb', 'bBbbBb', 'bbbBbb', '.bbbb.'], dict(g='5AA03C', G='2F8F32', b='8B5A2B', B='5A3A1A')),
    'nether':    (['..r...', '.rOr..', 'rOyOr.', 'rOyyOr', '.rOOr.', '..rr..'], dict(r='9A221C', O='FFA030', y='F2C94C')),
    'end':       (['.pppp.', 'pwwwwp', 'pwkkwp', 'pwkkwp', 'pwwwwp', '.pppp.'], dict(p='D65BD6', w='ECEBE6', k='191919')),
}

def blit(px, art, ox, oy):
    rows, pal = art
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != '.': px[ox + x, oy + y] = rgb(pal[ch])

# ---- Buddycards pack / box shapes (letters are the original silver palette; g = the white tintable area)
SILVER = dict(a='747486', b='8A8AA0', c='5B5B69', d='DBD8D8', e='A7B1C6', f='9B9BB5', h='474455', i='565365', j='6D6D7F', k='7A7A8E', m='616171', o='3D3B49')
PACK = ['................', '....ababcacc....', '....adedfebc....', '....gggggggg....', '....gggggggg....', '....gggggggg....', '....gggggggg....',
        '....gggggggg....', '....gggggggg....', '....gggggggg....', '....gggggggg....', '....gggggggg....', '....gggggggg....', '....adedfebc....', '....cacacacc....', '................']
SIDE = ['hhhiiiiiiiiihihh', 'hjkbblkggklbkkjh', 'hmmjknjggjnkjmmh', 'ooohhhhhhhhhhhoo', 'hhhhiiiiiiiiiihh', 'hjkkblbggklbbkjh', 'hmmjknkggjnkjjmh', 'oohhhhhhhhhhhooo',
        'hhhhiiiiiiiihhhh', 'hjkbblkggblbkkjh', 'hmmjknmggknjjmmh', 'oohhhhhhhhhhohoo', 'hhihiiiiiiiiihhh', 'hjkkblkggblbbkjh', 'hmmjknmggknkjmmh', 'ooohhhhhhhhhhooo']
TOP = ['oohhihiiiiiihhoo', 'ofdfaofefaokefao', 'hggggoggggoggggh', 'hgggghgggghggggh', 'igggghgggghggggh', 'igggghgggghggggi', 'igggghgggghggggi', 'iacacoackcoakaci',
       'ifefaokefaofdfai', 'igggghgggghggggi', 'hgggghgggghggggh', 'hgggghgggghggggi', 'hgggghgggghggggh', 'hggggoggggoggggh', 'oackcoakacoacaco', 'ooohhiiiiiihhooo']
BOTTOM = ['oooohhiihiiihooo', 'ohiimjjjmjmmiiho', 'oimjjkkkjkkkjmio', 'oijjkbbbbbkbkjio', 'hmmmmjjkjjjjjjmh', 'imkkbbbbbkkjjmmh', 'ijkjjkjjjmmmmmjh', 'ikjjjkkbbbkbkjji',
          'ijmmmmjjjjjjmmmi', 'hjmkbbbbkbbbkbji', 'immmjjkjkbkkjkji', 'hmjjbbbkkkjmmmmh', 'hikjkbbbkbkbkjih', 'oimjjkkjjkjkjmio', 'ohiimmjmjjmmiiho', 'oooohhiiihhohooo']
YELLOW = dict(l='FFEF98', n='FFD051')

def paint(rows, pal):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = im.load()
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch in pal: px[x, y] = rgb(pal[ch]) if isinstance(pal[ch], str) else pal[ch]
    return im

def pack(k, p):
    pal = dict(SILVER)
    im = paint(PACK, pal); px = im.load()
    F, D, A, R = rgb(p['field']), rgb(p['dark']), rgb(p['accent']), rgb(p['rim'])
    for y in range(3, 13):
        for x in range(4, 12): px[x, y] = F
    for x in range(4, 12): px[x, 3] = A; px[x, 12] = A
    for y in range(3, 13): px[4, y] = D if y not in (3, 12) else A; px[11, y] = D if y not in (3, 12) else A
    for y in range(4, 12): px[5, y] = R; px[10, y] = R
    blit(px, EMB6[k], 5, 5)
    return im

def box(k, p):
    F, D, A, HI, R = rgb(p['field']), rgb(p['dark']), rgb(p['accent']), rgb(p['hi']), rgb(p['rim'])
    lab = dict(SILVER); lab.update(g=F, l=mix(A, (255, 255, 255, 255), .5), n=A)
    side = paint(SIDE, lab)
    tp = dict(SILVER); tp.update(g=F)
    top = paint(TOP, tp); px = top.load()
    for cx in (3, 8, 13):                                                  # a bright pixel on each pack top (the set colour)
        for cy in (4, 10): px[cx, cy] = A
    bot = paint(BOTTOM, SILVER)
    return side, top, bot

# ---- binder (32x32)
INK, PAGE, PAGE2, GOLD, GOLD_HI, GOLD_LO = rgb('2B1A12'), rgb('F2E8CF'), rgb('D8CDB0'), rgb('D9A93A'), rgb('FFE07A'), rgb('8A641A')

def binder_cover():
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0)); px = im.load()
    for y in range(4, 28):
        for x in range(6, 25):
            v = 232
            if y == 4: v = 255
            elif y == 27: v = 190
            elif x == 24: v = 205
            if x <= 10: v = 150 if x < 10 else 175                         # spine, darker, with a fold groove
            elif x == 11: v = 200
            n = ((x * 7 + y * 13) % 5) - 2                                 # faint leather grain
            v = max(0, min(255, v + n * 3))
            px[x, y] = (v, v, v, 255)
    return im

def binder_trim(emblem=None):
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0)); px = im.load()
    for x in range(5, 26):                                                 # outline of the cover
        px[x, 3] = INK; px[x, 28] = INK
    for y in range(3, 29): px[5, y] = INK; px[25, y] = INK
    for y in range(5, 29):                                                 # page block on the right
        for x in (26, 27): px[x, y] = PAGE if (y % 3) else PAGE2
        px[28, y] = INK
    px[26, 4] = INK; px[27, 4] = INK
    for x in range(7, 28):                                                 # page block along the bottom
        px[x, 29] = PAGE if (x % 3) else PAGE2
        px[x, 30] = INK
    for x in (26, 27, 28): px[x, 29] = PAGE2 if x != 28 else INK
    for y0 in (7, 23):                                                     # spine bands
        for x in range(6, 11):
            px[x, y0] = GOLD_HI; px[x, y0 + 1] = GOLD; px[x, y0 + 2] = GOLD_LO
    for (x, y) in ((8, 14), (8, 17)): px[x, y] = GOLD_LO                   # stitches
    for dx, dy in ((0, 0), (1, 0), (2, 0), (2, 1), (2, 2)):                # corner guards (right side)
        px[22 + dx - 2, 4 + dy] = GOLD; px[22 + dx - 2, 27 - dy] = GOLD
    px[22, 4] = GOLD_HI; px[22, 27] = GOLD_LO
    for y in range(9, 22):                                                 # emblem plate
        for x in range(12, 23):
            edge = x in (12, 22) or y in (9, 21)
            px[x, y] = GOLD if edge else rgb('1C1C24')
    px[12, 9] = GOLD_HI; px[22, 21] = GOLD_LO
    if emblem: blit(px, emblem, 13 + 0, 11)                                # 8x8 at x 13..20 -> centre inside the 9x11 inner plate
    else:
        for (x, y) in ((17, 14), (16, 15), (17, 15), (18, 15), (17, 16)): px[x, y] = GOLD
    return im

def save(im, path): path.parent.mkdir(parents=True, exist_ok=True); im.save(path)

def main():
    save(binder_cover(), TEX / 'item/binder.png')
    save(binder_trim(), TEX / 'item/binder_trim.png')
    for k, p in SETS.items():
        save(pack(k, p), TEX / f'item/pack/{k}.png')
        s, t, b = box(k, p)
        save(s, TEX / f'block/{k}_booster_box_side.png'); save(t, TEX / f'block/{k}_booster_box_top.png'); save(b, TEX / f'block/{k}_booster_box_bottom.png')
        save(binder_trim(EMB8[k]), TEX / f'item/binder_{k}.png')
        print('written', k)

if __name__ == '__main__':
    main()
