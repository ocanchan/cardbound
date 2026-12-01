#!/usr/bin/env python3
"""Preview of the Grading Station (both blocks) with the overhead scanner gantry and the scan beam. Flat colours per texture slot, real depth buffer;
NOT Minecraft's renderer. Usage: preview_grading_station.py out.png"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "cardbound", "models", "block")
TABLE = np.array(Image.open(os.path.join(A, "..", "..", "textures", "block", "grading_station_table.png")).convert("RGB"))
MACHINE = np.array(Image.open(os.path.join(A, "..", "..", "textures", "block", "grading_station_machine.png")).convert("RGB"))
SHEETS = {"table": TABLE, "machine": MACHINE}
COL = {"table": (184, 140, 84), "wood": (184, 140, 84), "side": (180, 184, 189), "base": (92, 92, 100), "front": (67, 67, 73), "pad": (28, 30, 36), "lens": (42, 138, 88), "cap": (111, 195, 167)}
NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
LIGHT = np.array([-.35, .85, -.4]); LIGHT /= np.linalg.norm(LIGHT)

def quads(e, dx):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]; x0 += dx; x1 += dx
    q = {"north": [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], "south": [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
         "west": [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], "east": [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)],
         "up": [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], "down": [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]}
    for f, p in q.items():
        if f in e["faces"]: yield [np.array(v, float) for v in p], np.array(NORMAL[f], float), e["faces"][f]["texture"][1:], e["faces"][f].get("uv")

def raster(img, zb, pts, col, alpha, w, h, uv=None, sheet=None):
    for tri in ((0, 1, 2), (0, 2, 3)):
        (x0, y0, d0), (x1, y1, d1), (x2, y2, d2) = (pts[i] for i in tri)
        den = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
        if abs(den) < 1e-9: continue
        xs, ys = np.meshgrid(np.arange(max(0, int(min(x0, x1, x2))), min(w, int(max(x0, x1, x2)) + 1)), np.arange(max(0, int(min(y0, y1, y2))), min(h, int(max(y0, y1, y2)) + 1)))
        px, py = xs + .5, ys + .5
        l0 = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) / den; l1 = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) / den; l2 = 1 - l0 - l1
        m = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6); d = l0 * d0 + l1 * d1 + l2 * d2
        if alpha >= 1:
            ok = m & (d < zb[ys, xs] + 0); zb[ys[ok], xs[ok]] = d[ok] - 1e-4
            if uv is None: img[ys[ok], xs[ok]] = col
            else:      # texture lookup: uv corners are bottom-left, bottom-right, top-right, top-left; the sheet is 64 px, uv 0..16
                U = l0 * uv[tri[0]][0] + l1 * uv[tri[1]][0] + l2 * uv[tri[2]][0]; V = l0 * uv[tri[0]][1] + l1 * uv[tri[1]][1] + l2 * uv[tri[2]][1]
                tx = np.clip((U * 4).astype(int), 0, 63); ty = np.clip((V * 4).astype(int), 0, 63)
                img[ys[ok], xs[ok]] = sheet[ty[ok], tx[ok]] * col[0]
        else:
            ok = m & (d < zb[ys, xs] + 1e-3)
            img[ys[ok], xs[ok]] = img[ys[ok], xs[ok]] * (1 - alpha) + np.array(col) * alpha

def render(az, el, beam_z, w=760, h=760, scale=17.0):
    a, t = np.radians(az), np.radians(el)
    v = np.array((-np.sin(a) * np.cos(t), np.sin(t), -np.cos(a) * np.cos(t))); f = -v
    rr = np.cross(f, (0, 1, 0)); rr /= np.linalg.norm(rr); uu = np.cross(rr, f)
    c = np.array((8, 14, 8.0))
    P = lambda p: ((p - c) @ rr * scale + w / 2, h / 2 - (p - c) @ uu * scale, (p - c) @ f)
    img = np.full((h, w, 3), 255.0); zb = np.full((h, w), 1e9)
    main = json.load(open(os.path.join(A, "grading_station.json")))["elements"]; ext = json.load(open(os.path.join(A, "grading_station_extension.json")))["elements"]
    # front (north) toward viewer's left; the output-pad block is on the -x side of the main block
    for els, dx in ((main, 0), (ext, -16)):
        for e in els:
            for q, n, s, uv in quads(e, dx):
                if np.dot(n, v) <= 1e-6: continue
                sh = 0.5 + 0.5 * max(0.0, float(np.dot(n, LIGHT)))
                if s in SHEETS and uv:
                    u0, v0, u1, v1 = uv; corners = [(u0, v1), (u1, v1), (u1, v0), (u0, v0)]
                    raster(img, zb, [P(p) for p in q], (sh,), 1, w, h, corners, SHEETS[s])
                else: raster(img, zb, [P(p) for p in q], np.array(COL[s]) * sh, 1, w, h)
    # card on the well + the scan beam (translucent, depth tested)
    cy = 14.2
    card = [np.array(p, float) for p in ((5.5, cy, 4.2), (10.5, cy, 4.2), (10.5, cy, 11.8), (5.5, cy, 11.8))]
    raster(img, zb, [P(p) for p in card], np.array((236, 232, 222)), 1, w, h)
    lens = np.array((8, 23.25, 8.0)); z = beam_z; w2 = 3.0
    for i in range(4):
        aa, bb = i / 4, (i + 1) / 4
        q = [lens + (np.array((-w2, cy, z)) - lens) * aa, lens + (np.array((w2 + 0.0, cy, z)) - lens) * aa, lens + (np.array((w2, cy, z)) - lens) * bb, lens + (np.array((-w2, cy, z)) - lens) * bb]
        q = [np.array((8 + (p[0] - 8) * (1 if True else 1), p[1], p[2])) for p in q]
        # base width grows from 0 at the lens: scale the x offset by the fraction along the fan
        q = [np.array((8 + (lens[0] - 8) + ((p[0] - 8) if False else 0), p[1], p[2])) + np.array((0, 0, 0)) for p in q]
        pts = []
        for frac, sx in ((aa, -1), (aa, 1), (bb, 1), (bb, -1)):
            pts.append(lens + np.array((sx * w2 * frac, (cy - lens[1]) * frac, (z - lens[2]) * frac)))
        raster(img, zb, [P(p) for p in pts], (61, 255, 140), 0.10 + 0.10 * bb, w, h)
    for sx in (-1, 1):   # bright fan rails + curtain line on the card
        rail = [lens, lens + np.array((0.08, 0, 0)), np.array((8 + sx * w2 + 0.08, cy, z)), np.array((8 + sx * w2, cy, z))]
        raster(img, zb, [P(p) for p in rail], (216, 255, 232), 0.8, w, h)
    line = [np.array((8 - w2, cy + .02, z - .12)), np.array((8 + w2, cy + .02, z - .12)), np.array((8 + w2, cy + .02, z + .12)), np.array((8 - w2, cy + .02, z + .12))]
    raster(img, zb, [P(p) for p in line], (216, 255, 232), 0.95, w, h)
    return Image.fromarray(img.astype(np.uint8))

if __name__ == "__main__":
    out = sys.argv[1]; W = 760
    sheet = Image.new("RGB", (W * 2, W), (255, 255, 255)); d = ImageDraw.Draw(sheet)
    sheet.paste(render(-35, 22, 6.5), (0, 0)); d.text((12, 8), "front-left view, scan sweeping (curtain near the back)", fill=(0, 0, 0))
    sheet.paste(render(-145, 18, 9.5), (W, 0)); d.text((W + 12, 8), "from behind, scan mid-sweep", fill=(0, 0, 0))
    sheet.save(out); print("wrote", out)
