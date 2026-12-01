"""Single source of truth for the binder and booster pack texture sheets (same idea as booster_box_layout.py).
Units: 1 = 1/16 block = 1 pixel of the base 64x64 sheet. name: (x, y, w, h, description)"""
SHEET = 64

BINDER = {
    "FRONT":      (0, 0, 9, 13,    "Front cover, outside (closed and while opening). Spine is on the LEFT"),
    "BACK":       (12, 0, 9, 13,   "Back cover, outside. Spine is on the RIGHT"),
    "SPINE":      (24, 0, 3, 13,   "Spine, seen from the side. Front cover is on the RIGHT"),
    "HINGE":      (32, 0, 1, 13,   "Narrow strip where the spine meets the front and back covers"),
    "PAGES_SIDE": (38, 0, 2, 12,   "Page edges on the open side"),
    "PAGES_TOP":  (46, 0, 8, 2,    "Page edges on top and bottom. Spine is on the LEFT"),
    "EMBLEM":     (0, 22, 4, 4,    "Raised plate in the middle of the front cover (leave empty to hide it)"),
    "EDGE":       (12, 22, 4, 4,   "Thin cover edges: ONE flat colour"),
    "METAL":      (24, 22, 4, 4,   "Spine bands and corner guards: ONE flat colour"),
    "ICON_BASE":  (0, 34, 16, 16,  "Inventory icon, leather layer (dyed on dyeable binders)"),
    "ICON_TRIM":  (24, 34, 16, 16, "Inventory icon, detail layer on top (never dyed)"),
}

PACK = {
    "FRONT":        (0, 0, 8, 10,   "Front of the pack"),
    "BACK":         (12, 0, 8, 10,  "Back of the pack: silver seal down the middle, text lines, barcode (pack_back.py)"),
    "SIDE_L":       (24, 0, 2, 10,  "Left side (as seen from the front)"),
    "SIDE_R":       (32, 0, 2, 10,  "Right side (as seen from the front)"),
    "CRIMP_TOP":    (0, 18, 8, 2,   "Sealed top strip, both faces. Transparent pixels make a jagged edge"),
    "CRIMP_BOTTOM": (12, 18, 8, 2,  "Sealed bottom strip, both faces"),
    "EDGE":         (24, 18, 4, 4,  "Top and bottom of the pouch: ONE flat colour"),
    "ICON":         (0, 30, 16, 16, "Inventory icon (transparent around the pack)"),
}

COLORS = {"FRONT": (214, 120, 190), "BACK": (160, 120, 200), "SPINE": (130, 210, 150), "HINGE": (130, 230, 120),
          "PAGES_SIDE": (200, 200, 130), "PAGES_TOP": (235, 220, 150), "EMBLEM": (235, 170, 110), "EDGE": (150, 110, 70),
          "METAL": (250, 220, 90), "ICON_BASE": (110, 190, 230), "ICON_TRIM": (240, 150, 150),
          "SIDE_L": (130, 210, 150), "SIDE_R": (130, 230, 120), "CRIMP_TOP": (110, 190, 230), "CRIMP_BOTTOM": (120, 160, 220),
          "ICON": (240, 150, 150)}
