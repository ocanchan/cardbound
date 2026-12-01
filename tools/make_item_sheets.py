#!/usr/bin/env python3
"""Binder and booster pack texture sheets: one 64x64 sheet (or a multiple) per binder and per pack.

  python3 tools/make_item_sheets.py templates                 -> docs/{binder,pack}_template_64.png and docs/{binder,pack}_map.png
  python3 tools/make_item_sheets.py builtin                   -> built-in sheets (from the existing art) and their models
  python3 tools/make_item_sheets.py binder NAME [--ns NS] [--out ASSETS] [--dye]
  python3 tools/make_item_sheets.py pack NAME [--ns NS] [--out ASSETS]
NAME is the sheet name (e.g. ember); models are written for items ember_binder / ember_booster. Needs Pillow."""
import argparse, json, sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from item_sheet_layout import *            # noqa: E402,F403
from make_booster_box_template import font  # noqa: E402

DOCS = HERE.parent / "docs"
ASSETS = HERE.parent / "src/main/resources/assets"
CB = "cardbound"

def check(layout):
    items = list(layout.items())
    for i, (a, (ax, ay, aw, ah, _)) in enumerate(items):
        assert ax >= 0 and ay >= 0 and ax + aw <= SHEET and ay + ah <= SHEET, f"{a} is outside the sheet"
        for b, (bx, by, bw, bh, _) in items[i + 1:]:
            assert ax + aw + 1 <= bx or bx + bw + 1 <= ax or ay + ah + 1 <= by or by + bh + 1 <= ay, f"{a} and {b} touch"

def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8")

# ---------------------------------------------------------------- templates
def template(layout):
    im = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    for r, (x, y, w, h, _) in layout.items():
        c = COLORS[r]
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c + (255,),
                    outline=tuple(int(v * .6) for v in c) + (255,) if w > 2 and h > 2 else None)
    return im

def labelled(layout, doc, s=12):
    S = SHEET * s
    im = Image.new("RGBA", (S, S), (40, 40, 48, 255)); d = ImageDraw.Draw(im)
    for i in range(0, SHEET + 1, 8):
        d.line([(i * s, 0), (i * s, S)], fill=(60, 60, 70)); d.line([(0, i * s), (S, i * s)], fill=(60, 60, 70))
    f = font(11)
    for r, (x, y, w, h, _) in layout.items():
        d.rectangle([x * s, y * s, (x + w) * s - 1, (y + h) * s - 1], fill=COLORS[r] + (255,), outline=(0, 0, 0), width=2)
        d.text((x * s, (y + h) * s + 4), r.replace("_", " "), fill=(255, 255, 255), font=f)
        d.text((x * s, (y + h) * s + 18), f"{w}x{h} at {x},{y}", fill=(200, 200, 210), font=f)
    d.text((8, S - 30), f"1 square = 1 pixel at 64x64   |   keep 1 px between regions   |   see docs/{doc}", fill=(230, 230, 230), font=f)
    return im

def templates():
    for kind, layout in (("binder", BINDER), ("pack", PACK)):
        check(layout)
        template(layout).save(DOCS / f"{kind}_template_64.png")
        labelled(layout, "BINDER_AND_PACK_TEXTURES.md").save(DOCS / f"{kind}_map.png")

# ---------------------------------------------------------------- models
def face(layout, r, tint=False, flip=False):
    x, y, w, h, _ = layout[r]
    k = 16 / SHEET
    u0, u1 = x * k, (x + w) * k
    f = {"uv": [u1 if flip else u0, y * k, u0 if flip else u1, (y + h) * k], "texture": "#sheet"}
    if tint: f["tintindex"] = 0
    return f

def el(a, b, faces): return {"from": list(a), "to": list(b), "faces": faces}
def every(f): return {d: dict(f) for d in ("north", "south", "east", "west", "up", "down")}

def flat_icon(layers):
    """A flat 16x16 inventory picture cut out of the sheet: layers = [(face, z)]."""
    return [el((0, 0, z), (16, 16, z), {"south": f}) for f, z in layers]

def binder_closed(dye):
    B = lambda r, **k: face(BINDER, r, **k)
    lea = lambda r, **k: B(r, tint=dye, **k)
    e = lea("EDGE")
    els = [
        el((4, 1.5, 9), (13, 14.5, 9.5), {"south": lea("FRONT"), "north": e, "east": e, "up": e, "down": e}),
        el((4, 1.5, 6.5), (13, 14.5, 7), {"north": lea("BACK"), "south": e, "east": e, "up": e, "down": e}),
        el((3, 1.5, 6.5), (4, 14.5, 9.5), {"west": lea("SPINE"), "south": lea("HINGE"), "north": lea("HINGE", flip=True), "east": e, "up": e, "down": e}),
        el((4, 2, 7), (12, 14, 9), {"east": B("PAGES_SIDE"), "up": B("PAGES_TOP"), "down": B("PAGES_TOP")}),
    ]
    for y in (3.2, 11.6): els.append(el((2.92, y, 6.42), (4.08, y + 1.2, 9.58), every(B("METAL"))))
    for y0, y1 in ((1.45, 2.9), (13.1, 14.55)):
        for z0, z1 in ((9.2, 9.55), (6.45, 6.8)): els.append(el((11.7, y0, z0), (13.05, y1, z1), every(B("METAL"))))
    els.append(el((6.5, 6, 9.5), (10.5, 10, 9.62), {"south": B("EMBLEM")}))
    return els

def binder_cover(dye):
    """The front cover of the open book (pivots on the spine at x = 8); its inside is the shared page art."""
    B = lambda r, **k: face(BINDER, r, **k)
    e = B("EDGE", tint=dye)
    els = [el((8, 1.5, 8), (17, 14.5, 8.5), {"south": B("FRONT", tint=dye), "north": {"uv": [16, 0, 0, 16], "texture": "#page"},
                                              "east": e, "west": e, "up": e, "down": e}),
           el((10.5, 6, 8.5), (14.5, 10, 8.62), {"south": B("EMBLEM")})]
    for y0, y1 in ((1.45, 2.9), (13.1, 14.55)): els.append(el((15.7, y0, 8.2), (17.05, y1, 8.55), every(B("METAL"))))
    return els

def write_binder(item, sheet, ns, out, dye):
    import make_binder_3d as old             # reuse the tuned hand / ground / frame transforms
    tex = f"{ns}:item/binder_sheet/{sheet}"
    icon = [(face(BINDER, "ICON_BASE", tint=dye), 8), (face(BINDER, "ICON_TRIM"), 8.01)]
    dump(out / ns / f"models/item/{item}.json", {
        "loader": "forge:separate_transforms", "gui_light": "front",
        "base": {"textures": {"sheet": tex, "particle": tex}, "elements": binder_closed(dye), "display": old.DISPLAY},
        "perspectives": {"gui": {"textures": {"sheet": tex, "particle": tex}, "elements": flat_icon(icon)}}})
    dump(out / ns / f"models/item/binder3d/cover_{item}.json", {
        "textures": {"sheet": tex, "page": f"{CB}:item/binder3d/page", "particle": tex}, "elements": binder_cover(dye)})

def pack_elements():
    P = lambda r, **k: face(PACK, r, **k)
    return [
        el((4, 3, 7), (12, 13, 9), {"south": P("FRONT"), "north": P("BACK"), "west": P("SIDE_L"), "east": P("SIDE_R"), "up": P("EDGE"), "down": P("EDGE")}),
        el((4, 13, 7.75), (12, 15, 8.25), {"south": P("CRIMP_TOP"), "north": P("CRIMP_TOP", flip=True)}),
        el((4, 1, 7.75), (12, 3, 8.25), {"south": P("CRIMP_BOTTOM"), "north": P("CRIMP_BOTTOM", flip=True)}),
    ]

HELD = {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]}
FIRST = {"rotation": [0, -25, 0], "translation": [1.13, 3.2, 1.13], "scale": [0.55, 0.55, 0.55]}
PACK_DISPLAY = {"thirdperson_righthand": HELD, "thirdperson_lefthand": HELD, "firstperson_righthand": FIRST, "firstperson_lefthand": FIRST,
                "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]}, "fixed": {"rotation": [0, 180, 0]},
                "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7]}}

def write_pack(item, sheet, ns, out):
    tex = f"{ns}:item/pack_sheet/{sheet}"
    dump(out / ns / f"models/item/{item}.json", {
        "loader": "forge:separate_transforms", "gui_light": "front",
        "base": {"textures": {"sheet": tex, "particle": tex}, "elements": pack_elements(), "display": PACK_DISPLAY},
        "perspectives": {"gui": {"textures": {"sheet": tex, "particle": tex}, "elements": flat_icon([(face(PACK, "ICON"), 8)])}}})

# ---------------------------------------------------------------- built-in sheets, cut from the existing art
BINDERS = {"binder": "default", "blank_binder": "default", "set_binder": "default",
           "overworld_binder": "overworld", "nether_binder": "nether", "end_binder": "end"}
PACKS = {"booster": "generic", "overworld_booster": "overworld", "nether_booster": "nether", "end_booster": "end",
         "mystery_booster": "mystery"}

def box(layout, r, s): x, y, w, h, _ = layout[r]; return (x * s, y * s, (x + w) * s, (y + h) * s)

def put(sheet, layout, r, art, s):
    b = box(layout, r, s)
    sheet.paste(art.convert("RGBA").resize((b[2] - b[0], b[3] - b[1]), Image.NEAREST), b[:2])

def builtin_binder_sheet(name):
    T = ASSETS / CB / "textures/item"; s = 2        # 128x128, so the 32x32 icons and 8x8 emblem carry over 1:1
    im = Image.new("RGBA", (SHEET * s,) * 2, (0, 0, 0, 0))
    leather, edge = Image.open(T / "binder3d/leather.png"), Image.open(T / "binder3d/edge.png")
    for r in ("FRONT", "BACK", "SPINE", "HINGE", "EDGE"):
        x0, y0, x1, y1 = box(BINDER, r, s)
        put(im, BINDER, r, Image.new("RGBA", (1, 1), (190, 190, 190, 255)) if r in ("EDGE", "HINGE") else leather.crop((0, 0, 16, 16)).resize((x1 - x0, y1 - y0), Image.NEAREST), s)
    for r in ("PAGES_SIDE", "PAGES_TOP"):
        x0, y0, x1, y1 = box(BINDER, r, s); put(im, BINDER, r, edge.crop((0, 0, x1 - x0, y1 - y0)), s)
    suffix = "" if name == "default" else "_" + name
    trim3d = Image.open(T / f"binder3d/trim{suffix}.png").convert("RGBA")
    put(im, BINDER, "EMBLEM", trim3d.crop((0, 0, 8, 8)), s)
    put(im, BINDER, "METAL", Image.new("RGBA", (1, 1), trim3d.getpixel((11, 3))), s)
    put(im, BINDER, "ICON_BASE", Image.open(T / "binder.png"), s)
    put(im, BINDER, "ICON_TRIM", Image.open(T / ("binder_trim.png" if name == "default" else f"binder_{name}.png")), s)
    return im

def builtin_pack_sheet(name):
    src = Image.open(ASSETS / CB / f"textures/item/pack/{name}.png").convert("RGBA")
    im = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0))
    body = src.crop((4, 3, 12, 13))
    put(im, PACK, "FRONT", body, 1)
    base = body.getpixel((2, 1))
    back = Image.new("RGBA", (8, 10), base); d = ImageDraw.Draw(back)
    d.line([(4, 0), (4, 9)], fill=body.getpixel((0, 1)))      # back seam
    put(im, PACK, "BACK", back, 1)
    for r in ("SIDE_L", "SIDE_R", "EDGE"): put(im, PACK, r, Image.new("RGBA", (1, 1), body.getpixel((0, 1))), 1)
    put(im, PACK, "CRIMP_TOP", src.crop((4, 1, 12, 3)), 1)
    put(im, PACK, "CRIMP_BOTTOM", src.crop((4, 13, 12, 15)), 1)
    put(im, PACK, "ICON", src, 1)
    return im

def builtin_models():
    for item, sheet in BINDERS.items(): write_binder(item, sheet, CB, ASSETS, sheet == "default")   # only the basic art is dyed
    for item, sheet in PACKS.items(): write_pack(item, sheet, CB, ASSETS)
    # set_binder opens with the plain cover (cover_binder), so it needs no cover of its own
    (ASSETS / CB / "models/item/binder3d/cover_set_binder.json").unlink(missing_ok=True)

def builtin():
    for folder, names, make in (("binder_sheet", set(BINDERS.values()), builtin_binder_sheet), ("pack_sheet", set(PACKS.values()), builtin_pack_sheet)):
        out = ASSETS / CB / "textures/item" / folder; out.mkdir(parents=True, exist_ok=True)
        for n in sorted(names):
            if folder == "pack_sheet" and n != "generic": continue      # painted by make_pack_art.py: never overwrite
            if folder == "binder_sheet": continue                       # painted by make_basic_art.py and make_set_binder_art.py
            make(n).save(out / f"{n}.png")
    builtin_models()

if __name__ == "__main__":
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("cmd", choices=["templates", "builtin", "binder", "pack"]); a.add_argument("name", nargs="?")
    a.add_argument("--ns", default=CB); a.add_argument("--out", type=Path, default=ASSETS); a.add_argument("--dye", action="store_true")
    o = a.parse_args()
    check(BINDER); check(PACK)
    if o.cmd == "templates": templates()
    elif o.cmd == "builtin": builtin()
    else:
        if not o.name: a.error("give a sheet name")
        if o.cmd == "binder": write_binder(f"{o.name}_binder", o.name, o.ns, o.out, o.dye)
        else: write_pack(f"{o.name}_booster", o.name, o.ns, o.out)
    print("done")
