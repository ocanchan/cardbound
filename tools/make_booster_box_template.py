#!/usr/bin/env python3
"""Makes the paintable texture template and the labelled map, and (with --builtin) the placeholder sheets of the three built-in sets.

  python3 tools/make_booster_box_template.py            -> docs/booster_box_template_64.png (paint over this) and docs/booster_box_map.png (labelled guide)
  python3 tools/make_booster_box_template.py --builtin  -> also writes assets/cardbound/textures/block/booster_box/default.png (placeholder)
Needs Pillow."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from booster_box_layout import *
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
DOCS = os.path.join(HERE, "..", "docs")
TEX = os.path.join(HERE, "..", "src", "main", "resources", "assets", "cardbound", "textures", "block", "booster_box")

def check_layout():
    names = list(REGIONS)
    for r in names:
        x, y, w, h, _ = REGIONS[r]
        assert x >= 0 and y >= 0 and x + w <= SHEET and y + h <= SHEET, f"{r} is outside the sheet"
    for i, a in enumerate(names):
        for b in names[i + 1:]:
            ax, ay, aw, ah, _ = REGIONS[a]; bx, by, bw, bh, _ = REGIONS[b]
            assert ax + aw + 1 <= bx or bx + bw + 1 <= ax or ay + ah + 1 <= by or by + bh + 1 <= ay, f"{a} and {b} touch or overlap (keep a 1 px gap)"

COLORS = {"BANNER_FRONT": (214, 120, 190), "BANNER_BACK": (160, 120, 200), "LID_TOP": (235, 170, 110), "LID_UNDER": (170, 140, 110),
          "BOX_FRONT": (110, 190, 230), "BOX_BACK": (120, 160, 220), "SIDE_L": (130, 210, 150), "SIDE_R": (130, 230, 120),
          "INNER": (170, 170, 170), "FLOOR": (200, 200, 130), "LID_LIP": (240, 150, 150), "EDGE": (150, 110, 70),
          "PACK_FRONT": (250, 220, 90), "PACK_END": (240, 170, 60), "PACK_SIDE": (220, 140, 40)}

def font(size):
    for p in ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"):
        if os.path.exists(p): return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def paintable():
    im = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    for r, (x, y, w, h, _) in REGIONS.items():
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=COLORS[r] + (255,))
        d.rectangle([x, y, x + w - 1, y + h - 1], outline=tuple(int(c * .6) for c in COLORS[r]) + (255,))
    return im

def labelled(scale=12):
    S = SHEET * scale
    im = Image.new("RGBA", (S, S), (40, 40, 48, 255))
    d = ImageDraw.Draw(im)
    for i in range(0, SHEET + 1, 8):                                        # 8 px grid
        d.line([(i * scale, 0), (i * scale, S)], fill=(60, 60, 70, 255)); d.line([(0, i * scale), (S, i * scale)], fill=(60, 60, 70, 255))
    f1, f2 = font(max(11, scale)), font(max(9, scale * 3 // 4))
    back_arrow = ("LID_TOP", "FLOOR", "PACK_FRONT")
    for r, (x, y, w, h, desc) in REGIONS.items():
        box = [x * scale, y * scale, (x + w) * scale - 1, (y + h) * scale - 1]
        d.rectangle(box, fill=COLORS[r] + (255,), outline=(0, 0, 0, 255), width=2)
        label = r.replace("_", " ")
        tw = d.textlength(label, font=f1)
        if tw < w * scale - 6 and h * scale > 2 * scale: d.text((box[0] + 4, box[1] + 3), label, fill=(0, 0, 0, 255), font=f1)
        else: d.text((box[0], box[3] + 4), label, fill=(255, 255, 255, 255), font=f2)
        d.text((box[0] + 4, box[3] - scale - 2) if h > 3 and tw < w * scale - 6 else (box[0], box[3] + 4 + scale), f"{w}x{h}", fill=(0, 0, 0, 255) if h > 3 and tw < w * scale - 6 else (230, 230, 230, 255), font=f2)
        if r in back_arrow and h >= 8:                                          # the art's top points to the back of the box
            cx = (box[0] + box[2]) // 2
            d.line([(cx, box[1] + scale * 2), (cx, box[1] + scale * 4)], fill=(0, 0, 0, 255), width=3)
            d.polygon([(cx, box[1] + scale * 1.2), (cx - 6, box[1] + scale * 2.4), (cx + 6, box[1] + scale * 2.4)], fill=(0, 0, 0, 255))
            d.text((cx - 18, box[1] + scale * 4.2), "BACK", fill=(0, 0, 0, 255), font=f2)
    d.text((8, S - scale * 3), "1 square = 1 pixel at 64x64   |   keep 1 px between regions   |   see docs/BOOSTER_BOX_TEXTURES.md", fill=(230, 230, 230, 255), font=f2)
    return im

def placeholder(base):
    """A simple flat placeholder sheet in the set's colour so the built-in boxes show something until real art exists."""
    dark = tuple(int(c * .55) for c in base); light = tuple(min(255, int(c * 1.25) + 20) for c in base)
    im = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    def fill(r, col, border=dark, stripes=False):
        x, y, w, h, _ = REGIONS[r]
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=col + (255,))
        if border: d.rectangle([x, y, x + w - 1, y + h - 1], outline=border + (255,))
        if stripes:
            for k in range(-h, w, 4): d.line([(x + k, y + h - 1), (x + k + h - 1, y)], fill=light + (255,))
        d.rectangle([x, y, x + w - 1, y + h - 1], outline=border + (255,)) if border else None
    for r in ("BOX_FRONT", "BOX_BACK", "SIDE_L", "SIDE_R"): fill(r, base)
    fill("BANNER_FRONT", dark, light, stripes=True); fill("BANNER_BACK", base)
    fill("LID_TOP", base, dark, stripes=True); fill("LID_UNDER", dark); fill("LID_LIP", dark, light)
    fill("INNER", tuple(int(c * .4) for c in base), None); fill("FLOOR", tuple(int(c * .3) for c in base), None)
    fill("EDGE", dark, None)
    fill("PACK_FRONT", light, dark); fill("PACK_END", dark, None); fill("PACK_SIDE", base, None)
    x, y, w, h, _ = REGIONS["PACK_FRONT"]; d.rectangle([x + 1, y + 3, x + w - 2, y + 4], fill=dark + (255,))   # a stripe so the pack reads as a pack
    return im

if __name__ == "__main__":
    check_layout()
    os.makedirs(DOCS, exist_ok=True)
    paintable().save(os.path.join(DOCS, "booster_box_template_64.png"))
    labelled().save(os.path.join(DOCS, "booster_box_map.png"))
    print("wrote docs/booster_box_template_64.png and docs/booster_box_map.png")
    if "--builtin" in sys.argv:
        os.makedirs(TEX, exist_ok=True)
        for name, col in (("default", (0x3A, 0x6E, 0xA5)),):
            placeholder(col).save(os.path.join(TEX, name + ".png"))
        print("wrote the default placeholder sheet (painted sets: tools/make_*_box_art.py)")
