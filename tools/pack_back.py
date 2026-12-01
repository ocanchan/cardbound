"""The back of a booster pack (32x40 px of the 256x256 pack sheet, region BACK = 8x10 model pixels).

What a real foil pack back has, in Cardbound's pixel style (hard edges, opaque pixels, NO lettering):
  * a silver seal running down the middle (the fin seal of a real pack),
  * small text lines, left: a description block and fine print; right: a logo plate, two text lines, two tiny marks,
  * a barcode in the lower right.
Everything is coloured from the set's own palette, so it can be called by any generator:

    from pack_back import paint_back
    paint_back(ImageDraw.Draw(im), 32, 40, field=..., rim=..., ink=..., trim=...)   # colours are RGBA tuples

Run as a script it repaints the BACK of an existing pack sheet in place, taking the colours from that sheet
(field/rim from the old foil back, trim from its frame, ink = its darkest colour):

    python3 pack_back.py path/to/pack_sheet/<set>.png [more sheets...]
"""
import sys
from PIL import Image, ImageDraw

SILVER = [(0xDB, 0xD8, 0xD8, 255), (0x8A, 0x8A, 0xA0, 255), (0xA7, 0xB1, 0xC6, 255), (0x74, 0x74, 0x86, 255)]
PAPER, PAPER2 = (0xF4, 0xEB, 0xCB, 255), (0xD8, 0xCB, 0xA0, 255)
BACK_BOX = (12, 0, 8, 10)          # x, y, w, h in model pixels (see item_sheet_layout.PACK); 1 model pixel = 4 texture pixels

def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)

def paint_back(d, w, h, field, rim, ink, trim):
    """Paints the pack back into d (a draw on a w x h image, 32x40 for 256 sheets). Fixed layout in texture pixels."""
    k = w // 32                                       # sheets of 512 etc.: every length below is multiplied by k
    shade = mix(field, ink, .45)                      # darker band along both outer edges (two flat steps, no gradient)
    R = lambda x0, y0, x1, y1, col: d.rectangle([x0 * k, y0 * k, (x1 + 1) * k - 1, (y1 + 1) * k - 1], fill=col)
    R(0, 0, 31, 39, field)
    R(0, 0, 5, 39, shade); R(26, 0, 31, 39, shade)
    R(0, 0, 0, 39, ink); R(31, 0, 31, 39, ink)       # outline
    R(1, 0, 1, 39, mix(rim, field, .4)); R(30, 0, 30, 39, mix(rim, field, .4))
    # silver seal, x 13..18, with dark lines beside it
    for i, x in enumerate(range(13, 19)):
        for y in range(40):
            band = (y // 2 + i) % 4
            col = SILVER[0] if i % 2 == 0 else SILVER[2]
            if band == 0: col = SILVER[0]                                   # highlight
            elif band == 2: col = SILVER[1] if i % 2 == 0 else SILVER[3]    # shade
            R(x, y, x, y, col)
    R(12, 0, 12, 39, ink); R(19, 0, 19, 39, ink)

    def lines(x0, x1, y0, n, col, seed):
        for j in range(n):
            ln = (x1 - x0 + 1) - ((j * 5 + seed) % 3)
            if j == n - 1: ln = max(3, ln // 2)
            R(x0, y0 + j * 2, x0 + ln - 1, y0 + j * 2, col)
    lines(3, 10, 3, 6, PAPER, 0)                      # left: description block
    lines(3, 10, 17, 3, PAPER2, 1)                    # left: fine print
    lines(3, 10, 26, 5, PAPER2, 2)
    R(21, 3, 27, 8, ink)                              # right: logo plate with the set's trim colour
    for dy in range(-2, 3):
        hw = 2 - abs(dy)
        R(24 - hw, 6 + dy, 24 + hw, 6 + dy, trim)
    lines(21, 28, 11, 3, PAPER, 1)
    lines(21, 28, 18, 2, PAPER2, 2)
    for r, row in enumerate(("01110", "10001", "10001", "10001", "01110")):                    # tiny mark: ring
        for c, v in enumerate(row):
            if v == "1": R(21 + c, 22 + r, 21 + c, 22 + r, PAPER)
    R(23, 24, 23, 24, PAPER)                          # ring centre
    for r, row in enumerate(("010", "111", "010")):                                            # tiny mark: diamond
        for c, v in enumerate(row):
            if v == "1": R(27 + c, 23 + r, 27 + c, 23 + r, PAPER2)
    R(20, 28, 29, 37, PAPER)                          # barcode
    for i, v in enumerate((1, 0, 1, 1, 0, 1, 0, 1, 1, 0)):
        if v: R(20 + i, 29, 20 + i, 34, ink)
    for i in (0, 2, 5, 9): R(20 + i, 35, 20 + i, 36, ink)
    for x in range(21, 29, 2): R(x, 37, x, 37, SILVER[1])

def repaint_sheet(path):
    """Repaints BACK of a 256x256 pack sheet made by the Cardbound art kit. Colours come from the old back:
    its foil stripes (x+y)%8<2 are the rim colour and the rest the field colour, the frame at (2,2) is the trim colour."""
    im = Image.open(path).convert("RGBA")
    if im.size != (256, 256): sys.exit(f"{path}: expected a 256x256 pack sheet, got {im.width}x{im.height}")
    x, y, w, h = (v * 4 for v in BACK_BOX)
    old = im.crop((x, y, x + w, y + h)); px = old.load()
    rim, field, trim = px[0, 0], px[0, 2], px[2, 2]
    ink = min((px[i, j] for i in range(w) for j in range(h)), key=lambda p: sum(p[:3]))
    back = Image.new("RGBA", (w, h)); paint_back(ImageDraw.Draw(back), w, h, field, rim, ink, trim)
    im.paste(back, (x, y))
    im.save(path)
    return field, rim, ink, trim

if __name__ == "__main__":
    if len(sys.argv) < 2: sys.exit(__doc__)
    for p in sys.argv[1:]: print(p, [("#%02X%02X%02X" % c[:3]) for c in repaint_sheet(p)])
