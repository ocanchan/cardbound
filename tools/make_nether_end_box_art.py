#!/usr/bin/env python3
"""Paints the Nether and End booster box sheets (256x256), reusing the layout of make_overworld_box_art.py.
python3 tools/make_nether_end_box_art.py"""
import random, sys
from pathlib import Path
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parent))
import make_overworld_box_art as b
c = b.c

b.FONT.update({'H': '101101111101101'})
_text = b.text

THEMES = {
    'nether': dict(name='NETHER',
        INK='1C0606', GOLD='FFA030', GOLDH='FFD98A', GOLDL='A84A14', DEEP='3A0F0F', FIELD='5E1511', RIM='9A221C', HI='B83A28', LIME='E8833A',
        sky=('2A0508', 'A8331A'), top=['7A2424', '8E2E2A', '641B1D'], side=['7A2424', '641B1D', '8E2E2A', '45100F'], inner='2A0A09', floor='1C0606'),
    'end': dict(name='END',
        INK='0E0620', GOLD='E8B0FF', GOLDH='F8E4FF', GOLDL='8A4FB0', DEEP='1E0F3A', FIELD='3E1C6E', RIM='6A32A8', HI='D65BD6', LIME='F2F0B8',
        sky=('05020E', '2E1654'), top=['DDE0A4', 'C9CC8C', 'EEF0BC'], side=['C9CC8C', 'B4B778', 'DDE0A4', '8F9260'], inner='160B2C', floor='0E0620'),
}

def paint_set(key):
    t = THEMES[key]
    rnd = random.Random(11 if key == 'nether' else 23)
    for k in ('INK', 'GOLD', 'GOLDH', 'GOLDL', 'DEEP', 'FIELD', 'RIM', 'HI', 'LIME'): setattr(b, k, c(t[k]))

    def text(d, s, cx, y, col=None, sx=1, sy=1, shadow=None):
        s = {'OVERWORLD': t['name']}.get(s, s)
        _text(d, s, cx, y, col or b.GOLD, sx, sy, shadow or b.INK)
    b.text = text

    def sky(d, w, h):
        lo, hi = c(t['sky'][0]), c(t['sky'][1])
        for y in range(h):
            f = y / max(1, h - 1)
            d.line([(0, y), (w - 1, y)], fill=tuple(int(lo[i] + (hi[i] - lo[i]) * f) for i in range(3)) + (255,))
        for _ in range(w * h // 55):
            d.point((rnd.randrange(w), rnd.randrange(h)), fill=c(rnd.choice(['FF7A20', 'FFC050'] if key == 'nether' else ['FFFFFF', 'D65BD6', '8A6AC0'])))

    def ground(d, w, h, top, offset=0):
        for x in range(w):
            drip = (0, 1, 0, 0, 2, 1, 0, 1)[(x + offset) % 8]
            for y in range(top, h):
                k = y - top
                if key == 'nether':
                    if k == 0: col = c('FFC050')
                    elif k <= 1 + drip: col = c(rnd.choice(['FF8A1E', 'F2651A']))                 # lava along the top
                    else: col = c(rnd.choices(t['side'], (6, 3, 2, 1))[0])
                else:
                    col = c('F4F6C8') if k == 0 else c(rnd.choices(t['side'], (6, 3, 2, 1))[0])
                d.point((x, y), fill=col)

    def emblem(d, cx, cy, u):
        """Isometric block: netherrack with a flame, or end stone with an eye."""
        top = [(cx, cy - 2*u), (cx + 2*u, cy - u), (cx, cy), (cx - 2*u, cy - u)]
        left = [(cx - 2*u, cy - u), (cx, cy), (cx, cy + 2*u), (cx - 2*u, cy + u)]
        right = [(cx + 2*u, cy - u), (cx, cy), (cx, cy + 2*u), (cx + 2*u, cy + u)]
        s = t['side']
        d.polygon(left, fill=c(s[0])); d.polygon(right, fill=c(s[3])); d.polygon(top, fill=c(t['top'][0]))
        for _ in range(u * u):
            x = rnd.randint(cx - u, cx + u); y = rnd.randint(cy - u - u//2, cy - u + u//2); d.point((x, y), fill=c(rnd.choice(t['top'])))
        for line in (top + [top[0]], left + [left[0]], right + [right[0]]): d.line(line, fill=b.INK)
        if key == 'nether':                                   # flame rising from the block
            d.polygon([(cx - u, cy - u), (cx - u//2 - 1, cy - 2*u), (cx - 1, cy - u - u//2), (cx + 1, cy - 3*u), (cx + u, cy - u - 1), (cx, cy - u//2)], fill=c('F2651A'))
            d.polygon([(cx - u//2, cy - u), (cx + 1, cy - 2*u), (cx + u//2, cy - u), (cx, cy - u//2 - 1)], fill=c('FFD24D'))
        else:                                                 # eye on the top face
            d.ellipse([cx - u, cy - u - u//2, cx + u, cy - u + u//2], fill=c('2F8F7A'), outline=b.INK)
            d.ellipse([cx - u//3, cy - u - u//3, cx + u//3, cy - u + u//3], fill=c('0E0620'))
            d.point((cx - 1, cy - u - 1), fill=c('FFFFFF'))

    def fungus(d, x, base, warped=False):
        d.rectangle([x - 1, base - 9, x + 1, base], fill=c('E8C8A0' if warped else '8A4A4A'))
        cols = ['14B4A0', '0E7A70', '2EE0C0'] if warped else ['B01E28', '7A121C', 'E0404A']
        for x0, y0, x1, y1 in ((-6, -11, 6, -8), (-4, -14, 4, -12)):
            for yy in range(base + y0, base + y1 + 1):
                for xx in range(x + x0, x + x1 + 1): d.point((xx, yy), fill=c(rnd.choices(cols, (5, 3, 1))[0]))
        for dx in (-5, 3): d.line([(x + dx, base - 7), (x + dx, base - 5)], fill=c(cols[1]))

    def chorus(d, x, base):
        stem, tip = c('8A5A9A'), c('E0B8E8')
        for r in ([x - 1, base - 10, x + 1, base], [x - 5, base - 7, x - 1, base - 6], [x - 5, base - 12, x - 4, base - 7],
                  [x + 1, base - 5, x + 5, base - 4], [x + 4, base - 9, x + 5, base - 5]): d.rectangle(r, fill=stem)
        for px, py in ((x - 6, base - 15), (x - 2, base - 13), (x + 3, base - 12)):
            d.rectangle([px, py, px + 3, py + 3], fill=tip, outline=c('6A3A7A'))

    def banner(d, w, h):
        sky(d, w, h)
        if key == 'nether':
            for x0, x1, y in ((14, 20, 15), (35, 43, 19), (22, 25, 22)):                     # basalt spires
                d.rectangle([x0, y, x1, 31], fill=c('3A3038')); d.line([(x0, y), (x0, 31)], fill=c('5A4E58'))
            d.rectangle([44, 10, 48, 13], fill=c('FFC050')); d.point((45, 11), fill=c('FFF0A0'))  # glowstone
            ground(d, w, h, 30); fungus(d, 8, 29); fungus(d, 48, 29, True)
        else:
            for x, top in ((17, 14), (39, 18)):                                               # obsidian pillars with crystals
                d.rectangle([x - 3, top, x + 3, 31], fill=c('140C24')); d.line([(x - 3, top), (x - 3, 31)], fill=c('3A2458'))
                d.rectangle([x - 1, top - 3, x + 1, top - 1], fill=c('FF9AF0')); d.point((x, top - 2), fill=c('FFFFFF'))
            ground(d, w, h, 30); chorus(d, 8, 29); chorus(d, 48, 29)
        emblem(d, 28, 26, 4)
        d.rectangle([0, 0, w - 1, 8], fill=b.DEEP); d.line([(0, 9), (w, 9)], fill=b.GOLD)
        text(d, 'OVERWORLD', 28, 2)
        b.frame(d, w, h, b.GOLD, b.INK)

    def side(front_left, word):
        def paint(d, w, h):
            sky(d, w, h)
            far = 30 if front_left else 4
            d.rectangle([far, 15, far + 9, 20], fill=c('3A3038' if key == 'nether' else '9A9D68'))
            ground(d, w, h, 21, 3)
            x = 38 if front_left else 9
            if key == 'nether': fungus(d, x, 20, not front_left)
            else: chorus(d, x, 20)
            d.rectangle([0, 0, w - 1, 8], fill=b.DEEP); d.line([(0, 9), (w, 9)], fill=b.GOLD)
            text(d, word, w // 2, 2)
            d.rectangle([0, 0, w - 1, h - 1], outline=b.INK)
        return paint

    def inner(d, w, h): b.foil(d, w, h, c(t['inner']), b.DEEP); d.line([(0, 0), (w, 0)], fill=b.RIM)
    def floor(d, w, h): d.rectangle([0, 0, w - 1, h - 1], fill=c(t['floor']))
    # the shared painters read these module globals when they run
    b.sky, b.ground, b.emblem = sky, ground, emblem
    b.foil.__defaults__ = (b.FIELD, b.RIM)
    b.frame.__defaults__ = (b.GOLD, b.INK)
    paint = dict(b.PAINT, BANNER_FRONT=banner, SIDE_L=side(True, 'BOOSTER'), SIDE_R=side(False, 'BOOSTER'), INNER=inner, FLOOR=floor)

    sheet = Image.new('RGBA', (64 * b.S,) * 2, (0, 0, 0, 0))
    for name, (x, y, w, h, _) in b.REGIONS.items():
        im = Image.new('RGBA', (w * b.S, h * b.S), (0, 0, 0, 0))
        paint[name](ImageDraw.Draw(im), w * b.S, h * b.S)
        im.putalpha(255)
        sheet.paste(im, (x * b.S, y * b.S))
    sheet.save(b.HERE.parent / f'src/main/resources/assets/cardbound/textures/block/booster_box/{key}.png')

if __name__ == '__main__':
    for key in THEMES: paint_set(key)
