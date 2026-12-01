"""Single source of truth for the booster box: the geometry and the texture sheet layout.
Used by make_booster_box_models.py (models + blockstate), make_booster_box_template.py (the paintable template and the built-in placeholder sheets)
and read by people (docs/BOOSTER_BOX_TEXTURES.md). Units: 1 = 1/16 block = 1 pixel of the base 64x64 sheet."""

SHEET = 64   # base sheet size in pixels; any multiple (128, 256, ...) works because the models use relative UVs

# name: (x, y, w, h, description)   -- all in base pixels
REGIONS = {
    "BANNER_FRONT": (0, 0, 14, 9,   "Open lid, the side that faces you: the big display art"),
    "BANNER_BACK":  (16, 0, 14, 9,  "Open lid, the back of the banner (seen from behind the box)"),
    "LID_TOP":      (32, 0, 14, 12, "Closed lid, top. Top of the art points to the BACK of the box"),
    "LID_UNDER":    (48, 0, 14, 12, "Closed lid, underside (barely seen)"),
    "BOX_FRONT":    (0, 14, 12, 5,  "Front wall, outside: set name / logo band"),
    "BOX_BACK":     (14, 14, 12, 7, "Back wall, outside"),
    "SIDE_L":       (28, 14, 12, 7, "Left wall, outside (front of the box is on the left of this region)"),
    "SIDE_R":       (42, 14, 12, 7, "Right wall, outside (front of the box is on the right of this region)"),
    "INNER":        (0, 23, 12, 7,  "Inside of every wall (the front wall uses the bottom 5 rows)"),
    "FLOOR":        (14, 23, 12, 10, "Floor of the tray. Top of the art points to the BACK of the box"),
    "LID_LIP":      (28, 23, 12, 2, "Closed lid, the lip that hangs over the front wall"),
    "EDGE":         (44, 23, 4, 4,  "Plain cardboard colour for every thin edge and rim (fill it with ONE flat colour)"),
    "PACK_FRONT":   (50, 23, 4, 8,  "The visible face of every booster pack. Top of the art points to the BACK of the box"),
    "PACK_END":     (56, 23, 4, 2,  "Front edge of a pack (the thin crimped end you see from the front)"),
    "PACK_SIDE":    (56, 26, 8, 2,  "Side edge of a pack (seen when its neighbour has been taken)"),
}

# Geometry of a box facing north (front = -z). Block units.
FRONT_H = 5            # low front wall
SIDE_H = 7             # side and back walls (as high as the pack stacks)
PACK_W, PACK_LEN, PACK_THICK, PACK_Z0 = 4, 8, 2, 4
PACK_X = [2, 6, 10]    # three spots across, touching
BANNER_TOP = 16        # the standing banner goes from SIDE_H to here
