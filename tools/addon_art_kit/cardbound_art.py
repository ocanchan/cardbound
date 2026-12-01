#!/usr/bin/env python3
"""Cardbound add-on art kit: one theme JSON -> a complete resource pack in the Cardbound pixel style.

    python3 cardbound_art.py theme.json OUTPUT_FOLDER

Needs Python 3.9+ and Pillow. Read ART_GUIDE_FOR_AI.md first. Writes: booster box, booster pack and set binder sheets,
card textures and card models, a card back, pack.mcmeta and preview.png (look at it before shipping)."""
import json, random, re, sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent)]
from booster_box_layout import REGIONS
from item_sheet_layout import BINDER, PACK
from pack_back import paint_back
S = 4

# ------------------------------------------------------------------ fixed parts of the style (do not theme these)
RARITY = {'common': ('DDE2EA', '7E8494', 1), 'uncommon': ('FFD24D', 'B8841C', 2), 'rare': ('62E8F0', '1E8A9C', 3), 'epic': ('F28AF0', '8E2E9C', 4)}
PAPER, PAPER2, PAPER3 = 'F4EBCB', 'D8CBA0', 'A8996E'
SILVER = ('DBD8D8', '8A8AA0', 'A7B1C6', '747486')
FONT = {k: v.split() for k, v in {
 'A': '010 101 111 101 101', 'B': '110 101 110 101 110', 'C': '011 100 100 100 011', 'D': '110 101 101 101 110', 'E': '111 100 110 100 111',
 'F': '111 100 110 100 100', 'G': '011 100 101 101 011', 'H': '101 101 111 101 101', 'I': '111 010 010 010 111', 'J': '001 001 001 101 010',
 'K': '101 101 110 101 101', 'L': '100 100 100 100 111', 'M': '10001 11011 10101 10001 10001', 'N': '10001 11001 10101 10011 10001',
 'O': '010 101 101 101 010', 'P': '110 101 110 100 100', 'Q': '010 101 101 110 011', 'R': '110 101 110 101 101', 'S': '011 100 010 001 110',
 'T': '111 010 010 010 010', 'U': '101 101 101 101 111', 'V': '101 101 101 010 010', 'W': '10001 10001 10101 10101 01010',
 'X': '101 101 010 101 101', 'Y': '101 101 010 010 010', 'Z': '111 001 010 100 111', '0': '111 101 101 101 111', '1': '010 110 010 010 111',
 '2': '110 001 010 100 111', '3': '110 001 010 001 110', '4': '101 101 111 001 001', '5': '111 100 110 001 110', '6': '011 100 111 101 111',
 '7': '111 001 010 010 010', '8': '111 101 111 101 111', '9': '111 101 111 001 110', ' ': '000 000 000 000 000', '-': '000 000 111 000 000'}.items()}

def c(h):
    h = h.lstrip('#')
    if not re.fullmatch(r'[0-9A-Fa-f]{6}', h): sys.exit(f'bad colour: {h}')
    return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

def text_width(s): return sum(len(FONT[ch][0]) for ch in s) + len(s) - 1

def sprite(spec, where):
    """{"rows": ["..a..", ...], "palette": {"a": "RRGGBB"}} -> image; '.' is transparent."""
    rows, pal = spec['rows'], spec['palette']
    if not rows or len({len(r) for r in rows}) != 1: sys.exit(f'{where}: all rows must have the same length')
    im = Image.new('RGBA', (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != '.':
                if ch not in pal: sys.exit(f'{where}: no palette entry for "{ch}"')
                im.putpixel((x, y), c(pal[ch]))
    return im

class Theme:
    def __init__(self, path):
        t = json.loads(Path(path).read_text(encoding='utf-8'))
        self.dir = Path(path).resolve().parent
        self.ns, self.set, self.title = t['namespace'], t['set'], t['title'].upper()
        for k in (self.ns, self.set):
            if not re.fullmatch(r'[a-z0-9_]+', k): sys.exit('namespace and set: lower-case letters, digits and _ only')
        if self.set in ('overworld', 'nether', 'end', 'mystery', 'default', 'generic'): sys.exit(f'set "{self.set}" is reserved')
        if any(ch not in FONT for ch in self.title) or text_width(self.title) > 44: sys.exit('title: A-Z, 0-9, space, -; at most 44 pixels wide (about 11 letters)')
        self.col = {k: c(v) for k, v in t['colors'].items()}
        for k in ('ink', 'deep', 'field', 'rim', 'trim', 'trim_light', 'trim_dark'):
            if k not in self.col: sys.exit(f'colors.{k} is missing')
        self.sky = [c(v) for v in t['sky']]
        g = t['ground']; self.edge = c(g['edge']); self.top = [c(v) for v in g['top']]; self.under = [c(v) for v in g['under']]
        self.emblem = sprite(t['emblem'], 'emblem'); self.icon = sprite(t['icon'], 'icon')
        if max(self.emblem.size) > 12: sys.exit('emblem: at most 12x12')
        if self.icon.size != (5, 5): sys.exit('icon: exactly 5x5')
        self.props = [sprite(p, 'props') for p in t.get('props', [])]
        for p in self.props:
            if p.width > 13 or p.height > 16: sys.exit('props: at most 13x16')
        self.cards = t.get('cards', [])
        self.rnd = random.Random(self.set)

    # -------------------------------------------------------------- shared scenery
    def paint_sky(self, im):
        d = ImageDraw.Draw(im); w, h = im.size; a, b = self.sky[0], self.sky[-1]
        for y in range(h):
            f = y / max(1, h - 1); d.line([(0, y), (w - 1, y)], fill=tuple(int(a[i] + (b[i] - a[i]) * f) for i in range(3)) + (255,))
    def ground(self, im, y0, x0=0, x1=None, y1=None):
        d = ImageDraw.Draw(im); x1 = im.width - 1 if x1 is None else x1; y1 = im.height - 1 if y1 is None else y1
        for x in range(x0, x1 + 1):
            drip = (0, 1, 0, 0, 2, 1, 0, 1)[x % 8]
            for y in range(y0, y1 + 1):
                k = y - y0
                col = self.edge if k == 0 else self.rnd.choice(self.top) if k <= 1 + drip else self.rnd.choices(self.under, [6, 3, 2, 1][:len(self.under)] + [1] * max(0, len(self.under) - 4))[0]
                d.point((x, y), fill=col)
    def prop(self, im, i, cx, base):
        if self.props:
            p = self.props[i % len(self.props)]; im.paste(p, (cx - p.width // 2, base - p.height + 1), p)
    def scene(self, w, h, ground_rows, props=True):
        im = Image.new('RGBA', (w, h)); self.paint_sky(im); self.ground(im, h - ground_rows)
        if props: self.prop(im, 0, w // 6, h - ground_rows - 1); self.prop(im, 1, w - w // 6, h - ground_rows - 1)
        return im
    def badge(self, im, cx, cy, box):
        """The emblem, integer-scaled into about box x box pixels, with a 1px INK outline."""
        k = max(1, (box + 2) // max(self.emblem.size)); e = self.emblem.resize((self.emblem.width * k, self.emblem.height * k), Image.NEAREST)
        x, y = cx - e.width // 2, cy - e.height // 2
        ink = Image.new('RGBA', e.size, self.col['ink'])
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)): im.paste(ink, (x + dx, y + dy), e)
        im.paste(e, (x, y), e)
    def foil(self, w, h, base=None, line=None):
        im = Image.new('RGBA', (w, h)); base, line = base or self.col['field'], line or self.col['rim']
        for y in range(h):
            for x in range(w): im.putpixel((x, y), line if (x + y) % 8 < 2 else base)
        return im
    def text(self, im, s, cx, y, col=None):
        d = ImageDraw.Draw(im); x = cx - text_width(s) // 2; pts = []
        for ch in s:
            g = FONT[ch]; pts += [(x + i, y + j) for j, r in enumerate(g) for i, bit in enumerate(r) if bit == '1']; x += len(g[0]) + 1
        for px, py in pts:
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1), (1, 1)): d.point((px + dx, py + dy), fill=self.col['ink'])
        for p in pts: d.point(p, fill=col or self.col['trim'])
    def plate(self, im, label):
        d = ImageDraw.Draw(im); d.rectangle([0, 0, im.width - 1, 8], fill=self.col['deep']); d.line([(0, 9), (im.width, 9)], fill=self.col['trim'])
        self.text(im, label, im.width // 2, 2)
    def framed(self, im):
        d = ImageDraw.Draw(im); w, h = im.size; d.rectangle([0, 0, w - 1, h - 1], outline=self.col['trim']); d.rectangle([1, 1, w - 2, h - 2], outline=self.col['ink']); return im
    def diamond(self, d, cx, cy, r, col): d.polygon([(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)], fill=col)

    def crimp(self, w, h, top):
        im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        for x in range(w):
            tooth = (0, 1, 2, 1)[x % 4]; y0, y1 = (tooth, h - 1) if top else (0, h - 1 - tooth)
            d.line([(x, y0), (x, y1)], fill=c(SILVER[0] if x % 2 else SILVER[1]))
        d.line([(0, 3), (w, 3)], fill=c(SILVER[2])); d.line([(0, 4), (w, 4)], fill=c(SILVER[3])); return im

    # -------------------------------------------------------------- booster box
    def box_region(self, name, w, h):
        C = self.col; flat = lambda col: Image.new('RGBA', (w, h), col)
        if name == 'BANNER_FRONT':
            im = self.scene(w, h, 6); self.badge(im, w // 2, 20, 18); self.plate(im, self.title); return self.framed(im)
        if name == 'BANNER_BACK':
            im = self.foil(w, h); self.badge(im, w // 2, 15, 20); self.text(im, 'CARDBOUND', w // 2, 28); return self.framed(im)
        if name == 'LID_TOP':
            im = self.foil(w, h); d = ImageDraw.Draw(im); d.rectangle([3, 3, w - 4, h - 4], outline=C['trim'])
            d.rectangle([6, 6, w - 7, 16], fill=C['deep'], outline=C['trim_dark']); self.text(im, 'CARDBOUND', w // 2, 9, c('FFFFFF'))
            self.badge(im, w // 2, 27, 18); d.rectangle([4, 37, w - 5, 44], fill=C['deep']); self.text(im, self.title, w // 2, 38); return self.framed(im)
        if name == 'LID_UNDER': im = self.foil(w, h, C['deep'], C['field']); self.badge(im, w // 2, h // 2, 24); return im
        if name == 'BOX_FRONT':
            im = flat(C['deep']); self.ground(im, 11); self.text(im, self.title, w // 2, 3); ImageDraw.Draw(im).line([(0, 0), (w, 0)], fill=C['trim']); return im
        if name == 'BOX_BACK':
            im = self.foil(w, h); ImageDraw.Draw(im).rectangle([4, 4, w - 5, h - 5], fill=C['deep'], outline=C['trim'])
            self.text(im, '9 PACKS', w // 2, 8, c('FFFFFF')); self.text(im, 'CARDBOUND', w // 2, 17); return im
        if name in ('SIDE_L', 'SIDE_R'):
            im = self.scene(w, h, 7, False); i = 0 if name == 'SIDE_L' else 1; self.prop(im, i, 38 if i == 0 else 10, h - 8); self.plate(im, 'BOOSTER')
            ImageDraw.Draw(im).rectangle([0, 0, w - 1, h - 1], outline=C['ink']); return im
        if name == 'INNER':
            im = self.foil(w, h, C['ink'], C['deep']); ImageDraw.Draw(im).line([(0, 0), (w, 0)], fill=C['rim']); return im
        if name == 'FLOOR': return flat(C['ink'])
        if name == 'LID_LIP':
            im = flat(C['deep']); d = ImageDraw.Draw(im); d.line([(0, 1), (w, 1)], fill=C['trim']); d.line([(0, h - 2), (w, h - 2)], fill=C['trim_dark'])
            for x in range(5, w - 3, 6): d.rectangle([x, 3, x + 1, 4], fill=C['trim'])
            return im
        if name == 'EDGE': return flat(C['trim_dark'])
        if name == 'PACK_FRONT':                       # no lettering on packs
            im = self.scene(w, h, 12, False); d = ImageDraw.Draw(im); d.rectangle([0, 0, w - 1, 4], fill=C['deep']); self.badge(im, 8, 15, 12)
            d.rectangle([0, 27, w - 1, 31], fill=C['deep']); im.paste(self.crimp(w, 3, True), (0, 0)); im.paste(self.crimp(w, 3, False), (0, h - 3))
            d.line([(0, 3), (0, 28)], fill=C['trim']); d.line([(w - 1, 3), (w - 1, 28)], fill=C['trim_dark']); return im
        if name == 'PACK_END':
            im = flat(C['field']); d = ImageDraw.Draw(im)
            for x in range(w): d.line([(x, 0), (x, 2)], fill=c(SILVER[0] if x % 2 else SILVER[1]))
            d.line([(0, 4), (w, 4)], fill=C['trim']); d.line([(0, h - 1), (w, h - 1)], fill=C['ink']); return im
        if name == 'PACK_SIDE':
            im = flat(C['field']); d = ImageDraw.Draw(im); d.line([(0, 0), (w, 0)], fill=C['rim']); d.line([(0, 3), (w, 3)], fill=C['trim']); d.line([(0, h - 1), (w, h - 1)], fill=C['deep']); return im
        sys.exit(f'unknown box region {name}')

    # -------------------------------------------------------------- booster pack item
    def pack_region(self, name, w, h):
        C = self.col
        if name == 'FRONT':
            im = self.scene(w, h, 14, False); d = ImageDraw.Draw(im)
            d.rectangle([0, 0, w - 1, 4], fill=C['deep']); d.line([(0, 5), (w, 5)], fill=C['trim'])
            d.rectangle([0, h - 5, w - 1, h - 1], fill=C['deep']); d.line([(0, h - 6), (w, h - 6)], fill=C['trim'])
            self.badge(im, w // 2, 20, 22); d.line([(0, 0), (0, h)], fill=C['trim']); d.line([(w - 1, 0), (w - 1, h)], fill=C['trim_dark']); return im
        if name == 'BACK':
            im = Image.new('RGBA', (w, h)); paint_back(ImageDraw.Draw(im), w, h, C['field'], C['rim'], C['ink'], C['trim']); return im   # seal, text lines, plate, barcode
        if name.startswith('SIDE'):
            im = self.foil(w, h, C['field'], C['deep']); ImageDraw.Draw(im).line([(w // 2, 0), (w // 2, h)], fill=C['trim']); return im
        if name == 'EDGE': return Image.new('RGBA', (w, h), C['deep'])
        return self.crimp(w, h, name == 'CRIMP_TOP')

    # -------------------------------------------------------------- set binder
    def binder_region(self, name, w, h):
        C = self.col; flat = lambda col: Image.new('RGBA', (w, h), col)
        if name == 'FRONT':
            im = self.scene(w, h, 12); d = ImageDraw.Draw(im); d.rectangle([9, 17, 26, 34], outline=C['ink'])
            d.rectangle([0, 0, w - 1, h - 1], outline=C['trim']); d.rectangle([1, 1, w - 2, h - 2], outline=C['ink']); return im
        if name == 'BACK':
            im = self.foil(w, h); d = ImageDraw.Draw(im); d.rectangle([3, 3, w - 4, h - 4], outline=C['trim']); self.badge(im, w // 2, h // 2, 24)
            d.rectangle([0, 0, w - 1, h - 1], outline=C['ink']); return im
        if name == 'SPINE':
            im = flat(C['deep']); d = ImageDraw.Draw(im)
            for y in (15, 36): self.diamond(d, w // 2, y, 2, C['trim'])
            self.badge(im, w // 2, h // 2, 8) if max(self.emblem.size) <= 8 else im.paste(self.icon, (w // 2 - 2, h // 2 - 2), self.icon)
            d.line([(0, 0), (0, h)], fill=C['rim']); d.line([(w - 1, 0), (w - 1, h)], fill=C['ink']); return im
        if name == 'HINGE':
            im = flat(C['field']); d = ImageDraw.Draw(im); d.line([(1, 0), (1, h)], fill=C['trim']); d.line([(w - 1, 0), (w - 1, h)], fill=C['ink']); return im
        if name.startswith('PAGES'):
            im = flat(c(PAPER)); d = ImageDraw.Draw(im)
            if h > w:
                for x in range(1, w, 2): d.line([(x, 0), (x, h)], fill=c(PAPER2))
            else:
                for y in range(1, h, 2): d.line([(0, y), (w, y)], fill=c(PAPER2))
            return im
        if name == 'EMBLEM':
            im = flat(C['deep']); d = ImageDraw.Draw(im); d.rectangle([0, 0, w - 1, h - 1], outline=C['trim']); d.rectangle([1, 1, w - 2, h - 2], outline=C['trim_dark'])
            self.badge(im, w // 2, h // 2, 12); return im
        if name == 'EDGE': return flat(C['deep'])
        return flat(C['trim'])                                           # METAL

    def binder_icon(self, front, plate):
        C = self.col; im = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        d.rectangle([13, 6, 54, 61], fill=C['ink']); d.rectangle([14, 7, 19, 57], fill=C['deep']); d.line([(14, 7), (14, 57)], fill=C['rim'])
        im.paste(front.resize((30, 51), Image.NEAREST), (20, 7)); im.paste(plate, (27, 24))
        d.rectangle([50, 9, 52, 58], fill=c(PAPER)); d.line([(51, 9), (51, 58)], fill=c(PAPER2)); d.rectangle([18, 58, 52, 59], fill=c(PAPER3))
        for y in (13, 49): d.rectangle([14, y, 19, y + 2], fill=C['trim'])
        for x, y, dx, dy in ((49, 7, -1, 1), (49, 57, -1, -1)): d.polygon([(x, y), (x + 7 * dx, y), (x, y + 7 * dy)], fill=C['trim'])
        return im

    def sheet(self, layout, painter):
        out = Image.new('RGBA', (256, 256), (0, 0, 0, 0)); parts = {}
        for name, spec in layout.items():
            if name.startswith('ICON'): continue
            x, y, w, h = spec[:4]; parts[name] = painter(name, w * S, h * S); out.paste(parts[name], (x * S, y * S))
        return out, parts

    # -------------------------------------------------------------- cards
    def art(self, spec, sizes, where):
        if 'art' in spec: im = Image.open(self.dir / spec['art']).convert('RGBA')
        elif 'rows' in spec: im = sprite(spec, where)
        else: return None
        if im.size not in sizes: sys.exit(f'{where}: picture must be {" or ".join(f"{a}x{b}" for a, b in sizes)}, not {im.width}x{im.height}')
        return im
    def shell(self, w, h, hi, lo):
        im = Image.new('RGBA', (w, h), self.col['ink']); d = ImageDraw.Draw(im)
        for p in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)): d.point(p, fill=(0, 0, 0, 0))
        d.line([(1, 1), (w - 2, 1)], fill=hi); d.line([(1, 1), (1, h - 2)], fill=hi); d.line([(2, h - 2), (w - 2, h - 2)], fill=lo); d.line([(w - 2, 2), (w - 2, h - 2)], fill=lo)
        return im, d
    @staticmethod
    def canvas(card):
        full = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); full.paste(card, (16, 8)); return full
    def unit(self, spec):
        C = self.col; rar = spec.get('rarity', 'common'); cost = int(spec.get('cost', 1))
        if rar not in RARITY or not 1 <= cost <= 5: sys.exit(f"{spec['id']}: rarity common/uncommon/rare/epic and cost 1 to 5 (the frame has room for 5 pips)")
        hi, lo, gems = c(RARITY[rar][0]), c(RARITY[rar][1]), RARITY[rar][2]
        im, d = self.shell(32, 48, hi, lo); im.paste(self.foil(28, 44).crop((0, 0, 28, 44)), (2, 2))
        for y in range(2, 46):
            for x in range(2, 30): d.point((x, y), fill=C['rim'] if (x + y) % 6 < 2 else C['field'])
        d.rectangle([3, 3, 28, 9], fill=C['deep']); im.paste(self.icon, (4, 4), self.icon)
        for i in range(cost):
            x = 26 - i * 3; d.rectangle([x, 5, x + 1, 7], fill=c('FFD24D')); d.point((x, 5), fill=c('FFF0A0')); d.point((x + 1, 7), fill=c('B8841C'))
        d.rectangle([4, 10, 27, 36], fill=C['ink']); d.rectangle([5, 11, 26, 36], outline=hi)
        art = self.art(spec, [(10, 12), (20, 24)], spec['id'])
        back = Image.new('RGBA', (20, 24)); self.paint_sky(back); self.ground(back, 20)
        if art is None: self.badge(back, 10, 11, 14)
        else:
            art = art.resize((20, 24), Image.NEAREST); back.alpha_composite(art)
        im.paste(back, (6, 12))
        self.ground(im, 37, 3, 28, 41); d.rectangle([3, 42, 28, 45], fill=C['deep'])
        x = 16 - (gems * 5 - 1) // 2
        for i in range(gems):
            cx = x + i * 5 + 1
            for dx, dy, col in ((0, 0, hi), (2, 0, hi), (1, -1, hi), (1, 1, lo), (1, 0, c('FFFFFF'))): d.point((cx + dx, 43 + dy), fill=col)
        if gems >= 3:
            n = 3 if gems == 3 else 5
            for cx, dx in ((2, 1), (29, -1)):
                for cy, dy in ((2, 1), (45, -1)): d.line([(cx, cy), (cx + dx * (n - 1), cy)], fill=hi); d.line([(cx, cy), (cx, cy + dy * (n - 1))], fill=hi)
        return self.canvas(im)
    def location(self, spec):
        C = self.col; im, d = self.shell(48, 32, C['trim'], C['trim_dark']); d.rectangle([3, 3, 45, 21], outline=C['trim'])
        back = self.scene(41, 17, 4); art = self.art(spec, [(41, 17)], spec['id'])
        if art is not None: back.alpha_composite(art)
        im.paste(back, (4, 4)); self.ground(im, 23, 2, 45, 29)
        d.rectangle([3, 23, 11, 29], fill=C['deep'], outline=C['ink'])
        for j, half in enumerate((0, 1, 2, 1, 0)): d.line([(7 - half, 24 + j), (7 + half, 24 + j)], fill=c('62E8F0' if j < 3 else '1E8A9C'))
        d.point((6, 25), fill=c('FFFFFF')); d.rectangle([36, 23, 44, 29], fill=C['deep'], outline=C['ink']); im.paste(self.icon, (38, 24), self.icon)
        return self.canvas(im.rotate(90, expand=True))
    def card_back(self):
        C = self.col; im, d = self.shell(32, 48, C['trim'], C['trim_dark'])
        for y in range(2, 46):
            for x in range(2, 30): d.point((x, y), fill=C['rim'] if (x + y) % 6 < 2 else C['field'])
        d.rectangle([4, 4, 27, 43], outline=C['deep']); d.rectangle([8, 16, 23, 31], fill=C['ink'], outline=C['trim']); self.badge(im, 16, 24, 12)
        for y in (9, 38): self.diamond(d, 16, y, 2, C['trim'])
        for x, dx in ((3, 1), (28, -1)):
            for y, dy in ((3, 1), (44, -1)): d.line([(x, y), (x + dx * 3, y)], fill=C['trim']); d.line([(x, y), (x, y + dy * 3)], fill=C['trim'])
        return im.resize((128, 192), Image.NEAREST)

def main(theme_path, out_dir):
    t = Theme(theme_path); out = Path(out_dir); assets = out / 'assets' / t.ns; made = []
    def save(im, rel):
        p = assets / rel; p.parent.mkdir(parents=True, exist_ok=True); im.save(p)
    def dump(obj, p):
        p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8')
    box, _ = t.sheet(REGIONS, t.box_region); save(box, f'textures/block/booster_box/{t.set}.png')
    pack, parts = t.sheet(PACK, t.pack_region)
    icon = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    icon.paste(parts['CRIMP_TOP'], (16, 4)); icon.paste(parts['FRONT'], (16, 12)); icon.paste(parts['CRIMP_BOTTOM'], (16, 52))
    pack.paste(icon, (PACK['ICON'][0] * S, PACK['ICON'][1] * S)); save(pack, f'textures/item/pack_sheet/{t.set}.png')
    binder, bparts = t.sheet(BINDER, t.binder_region)
    binder.paste(t.binder_icon(bparts['FRONT'], bparts['EMBLEM']), (BINDER['ICON_BASE'][0] * S, BINDER['ICON_BASE'][1] * S))
    save(binder, f'textures/item/binder_sheet/{t.set}.png')
    seen = set()
    for spec in t.cards:
        cid, kind = spec['id'], spec.get('kind', 'unit')
        if not re.fullmatch(r'[a-z0-9_]+', cid) or cid in seen or kind not in ('unit', 'location'): sys.exit(f'bad or repeated card: {cid}')
        seen.add(cid); im = t.unit(spec) if kind == 'unit' else t.location(spec); folder = 'card' if kind == 'unit' else 'location'
        save(im, f'textures/item/{folder}/{cid}.png')
        dump({'parent': 'item/generated', 'textures': {'layer0': f'{t.ns}:item/{folder}/{cid}'}}, assets / f'models/card/{cid}.json'); made.append(im)
    back = t.card_back(); save(back, f'textures/gui/card_back/{t.set}.png')
    hexs = lambda k: '#%02X%02X%02X' % t.col[k][:3]
    dump({'priority': 0, 'match': {'sets': [t.set]}, 'texture': f'{t.ns}:textures/gui/card_back/{t.set}.png',
          'outline': hexs('ink'), 'rim': hexs('rim'), 'field': hexs('field'), 'emblem': hexs('trim')}, assets / f'cardbound/card_backs/{t.set}.json')
    dump({'pack': {'pack_format': 15, 'description': f'Cardbound art: {t.title.title()}'}}, out / 'pack.mcmeta')
    cards = made[:8]; prev = Image.new('RGBA', (1560, 520 + 270 * ((len(cards) + 3) // 4 or 0)), (44, 46, 56, 255))
    for i, im in enumerate((box, pack, binder)): prev.alpha_composite(im.resize((512, 512), Image.NEAREST), (i * 520, 0))
    for i, im in enumerate(cards): prev.alpha_composite(im.resize((256, 256), Image.NEAREST), ((i % 4) * 270, 520 + (i // 4) * 270))
    prev.alpha_composite(back.resize((160, 240), Image.NEAREST), (1200, 540)) if cards else None
    prev.convert('RGB').save(out.parent / f'{out.name}_preview.png')
    print(f'wrote {t.title}: box, pack, binder, card back and {len(made)} cards -> {out}; check {out.name}_preview.png')

if __name__ == '__main__':
    if len(sys.argv) != 3: sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
