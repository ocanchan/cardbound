#!/usr/bin/env python3
"""Generates the booster box models, blockstate and item model for one set; all faces use ONE texture sheet (see booster_box_layout.py,
docs/BOOSTER_BOX_TEXTURES.md).

  python3 tools/make_booster_box_models.py <set> [--sheet <texture id>] [--ns <namespace>] [--out <assets dir>]

  <set>      set key; the block is <ns>:<set>_booster_box
  --sheet    texture id of the sheet (default <ns>:block/booster_box/<set>, i.e. assets/<ns>/textures/block/booster_box/<set>.png)
  --ns       namespace the models/blockstate are written for (default cardbound)
  --out      the assets folder to write into (default: this project's src/main/resources/assets)

Block state expected: facing=north|east|south|west, open=true|false, packs=1..9. A new box is placed closed (open=false, packs=9).
Pack i is drawn while open=true and packs >= i. The packs lie flat in 3 stacks of 3: the top layer goes first (left to right = 9,8,7),
then the middle (6,5,4), then the bottom (3,2,1)."""
import argparse, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from booster_box_layout import *

def uv(region, w=None, h=None, dx=0, dy=0):
    """UV rectangle (model units 0..16) for a w x h pixel piece of a region (default: the whole region), starting dx,dy inside it."""
    x, y, rw, rh, _ = REGIONS[region]
    w = rw if w is None else w
    h = rh if h is None else h
    k = 16.0 / SHEET
    return [round((x + dx) * k, 4), round((y + dy) * k, 4), round((x + dx + w) * k, 4), round((y + dy + h) * k, 4)]

def solid():
    """A 1x1 pixel inside EDGE: for faces that are plain cardboard."""
    return uv("EDGE", 1, 1, 1, 1)

def face(region, w=None, h=None, dx=0, dy=0, rotation=None, edge=False):
    f = {"uv": solid() if edge else uv(region, w, h, dx, dy), "texture": "#sheet"}
    if rotation: f["rotation"] = rotation
    return f

def dims(a, b):
    return {"x": b[0] - a[0], "y": b[1] - a[1], "z": b[2] - a[2]}

def element(a, b, faces):
    return {"from": a, "to": b, "faces": faces}

def build():
    shell, lid_open, lid_closed, packs = [], [], [], {}
    # floor (only the top face is ever seen)
    shell.append(element([2, 0, 3], [14, 1, 13], {"up": face("FLOOR", rotation=180)}))
    # walls
    shell.append(element([1, 0, 2], [2, SIDE_H, 14], {"west": face("SIDE_L"), "east": face("INNER"), "up": face(None, edge=True),
                                                    "north": face(None, edge=True), "south": face(None, edge=True)}))
    shell.append(element([14, 0, 2], [15, SIDE_H, 14], {"east": face("SIDE_R"), "west": face("INNER"), "up": face(None, edge=True),
                                                      "north": face(None, edge=True), "south": face(None, edge=True)}))
    shell.append(element([2, 0, 2], [14, FRONT_H, 3], {"north": face("BOX_FRONT"), "south": face("INNER", 12, FRONT_H, 0, SIDE_H - FRONT_H),
                                                     "up": face(None, edge=True)}))
    shell.append(element([2, 0, 13], [14, SIDE_H, 14], {"south": face("BOX_BACK"), "north": face("INNER"), "up": face(None, edge=True)}))
    # open lid: the standing banner at the back
    lid_open.append(element([1, SIDE_H, 13], [15, BANNER_TOP, 14],
                            {"north": face("BANNER_FRONT"), "south": face("BANNER_BACK"), "up": face(None, edge=True),
                             "east": face(None, edge=True), "west": face(None, edge=True)}))
    # closed lid: flat over the box, plus the lip over the low front wall
    lid_closed.append(element([1, SIDE_H, 2], [15, SIDE_H + 1, 14],
                              {"up": face("LID_TOP", rotation=180), "down": face("LID_UNDER"), "north": face(None, edge=True),
                               "south": face(None, edge=True), "east": face(None, edge=True), "west": face(None, edge=True)}))
    lid_closed.append(element([2, FRONT_H, 2], [14, SIDE_H, 3], {"north": face("LID_LIP"), "east": face(None, edge=True), "west": face(None, edge=True)}))
    # 9 packs lying flat: 3 spots across, each a stack of 3; the left pack of a layer is taken first
    for layer in range(3):
        for col, x in enumerate(PACK_X):
            n = layer * 3 + (3 - col)
            y0 = 1 + PACK_THICK * layer
            packs[n] = element([x, y0, PACK_Z0], [x + PACK_W, y0 + PACK_THICK, PACK_Z0 + PACK_LEN],
                               {"up": face("PACK_FRONT", rotation=180), "north": face("PACK_END"),
                                "east": face("PACK_SIDE"), "west": face("PACK_SIDE")})
    return shell, lid_open, lid_closed, packs

def check(elements):
    """Every face that uses a region must be exactly the size of its uv rectangle (1 px = 1 model unit)."""
    k = SHEET / 16.0
    for e in elements:
        d = dims(e["from"], e["to"])
        for name, f in e["faces"].items():
            u = f["uv"]
            uw, uh = (u[2] - u[0]) * k, (u[3] - u[1]) * k
            if abs(uw - 1) < 1e-6 and abs(uh - 1) < 1e-6: continue      # a solid-colour pixel
            w, h = {"north": (d["x"], d["y"]), "south": (d["x"], d["y"]), "east": (d["z"], d["y"]), "west": (d["z"], d["y"]),
                    "up": (d["x"], d["z"]), "down": (d["x"], d["z"])}[name]
            if f.get("rotation") == 180: pass                           # 180 degrees keeps the size
            assert abs(uw - w) < 1e-6 and abs(uh - h) < 1e-6, f"{e['from']}->{e['to']} {name}: face {w}x{h} but uv {uw}x{uh}"

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("set"); ap.add_argument("--sheet"); ap.add_argument("--ns", default="cardbound"); ap.add_argument("--out"); ap.add_argument("--block", help="block name if it is not <set>_booster_box")
    a = ap.parse_args()
    out = a.out or os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets")
    sheet = a.sheet or f"{a.ns}:block/booster_box/{a.set}"
    shell, lid_open, lid_closed, packs = build()
    for part in (shell, lid_open, lid_closed, list(packs.values())): check(part)
    root = os.path.join(out, a.ns)
    md = os.path.join(root, "models", "block", "booster_box", a.set)
    for d in (md, os.path.join(root, "blockstates"), os.path.join(root, "models", "item")): os.makedirs(d, exist_ok=True)

    def model(elements, display=None):
        m = {"parent": "block/block", "render_type": "minecraft:cutout", "textures": {"sheet": sheet, "particle": sheet}, "elements": elements}
        if display: m["display"] = display
        return m
    def w(path, obj):
        with open(path, "w") as f: json.dump(obj, f, indent=2)

    w(os.path.join(md, "shell.json"), model(shell))
    w(os.path.join(md, "lid_open.json"), model(lid_open))
    w(os.path.join(md, "lid_closed.json"), model(lid_closed))
    for i, e in packs.items(): w(os.path.join(md, f"pack_{i}.json"), model([e]))
    w(os.path.join(md, "full.json"), model(shell + lid_closed, {
        "gui": {"rotation": [30, 225, 0], "scale": [0.62, 0.62, 0.62]}, "fixed": {"rotation": [0, 180, 0], "scale": [0.55, 0.55, 0.55]},
        "ground": {"scale": [0.4, 0.4, 0.4]}, "thirdperson_righthand": {"scale": [0.4, 0.4, 0.4]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.45, 0.45, 0.45]}}))
    w(os.path.join(root, "models", "item", f"{a.block or a.set + '_booster_box'}.json"), {"parent": f"{a.ns}:block/booster_box/{a.set}/full"})

    yrot = {"north": 0, "east": 90, "south": 180, "west": 270}
    parts = []
    def part(face_name, y, when, name):
        ap_ = {"model": f"{a.ns}:block/booster_box/{a.set}/{name}"}
        if y: ap_["y"] = y
        parts.append({"when": {"AND": [{"facing": face_name}] + when} if when else {"facing": face_name}, "apply": ap_})
    for fc, y in yrot.items():
        part(fc, y, [], "shell")
        part(fc, y, [{"open": "true"}], "lid_open")
        part(fc, y, [{"open": "false"}], "lid_closed")
        for i in range(1, 10):
            part(fc, y, [{"open": "true"}, {"packs": "|".join(str(k) for k in range(i, 10))}], f"pack_{i}")
    w(os.path.join(root, "blockstates", f"{a.block or a.set + '_booster_box'}.json"), {"multipart": parts})
    print(f"wrote set {a.set}: 12 models, {len(parts)} blockstate parts, sheet {sheet}; every face size matches its texture region")

if __name__ == "__main__":
    main()
