# Binder and booster pack textures: map and guideline

Each binder and each pack uses **one texture sheet**, base size **64x64** (or 128, 256, 512 with the layout scaled evenly).

* Binder: `assets/<namespace>/textures/item/binder_sheet/<name>.png`
* Pack: `assets/<namespace>/textures/item/pack_sheet/<name>.png`
* Built-in names: binders `default`, `overworld`, `nether`, `end`; packs `generic`, `overworld`, `nether`, `end`.
* Paint over `docs/binder_template_64.png` or `docs/pack_template_64.png`. The `_map.png` files are labelled references only.
* To paint over a built-in 128x128 binder sheet, keep it at 128x128 (every position and size doubles).
* A resource pack that replaces a sheet re-skins the item; no Java change is needed.

## Binder regions
| Region | Position (x, y) | Size | Where it appears |
|---|---|---|---|
| `FRONT` | 0, 0 | 9x13 | Front cover, outside (closed and while opening). Spine is on the LEFT |
| `BACK` | 12, 0 | 9x13 | Back cover, outside. Spine is on the RIGHT |
| `SPINE` | 24, 0 | 3x13 | Spine, seen from the side. Front cover is on the RIGHT |
| `HINGE` | 32, 0 | 1x13 | Narrow strip where the spine meets the front and back covers |
| `PAGES_SIDE` | 38, 0 | 2x12 | Page edges on the open side |
| `PAGES_TOP` | 46, 0 | 8x2 | Page edges on top and bottom. Spine is on the LEFT |
| `EMBLEM` | 0, 22 | 4x4 | Raised plate in the middle of the front cover (leave empty to hide it) |
| `EDGE` | 12, 22 | 4x4 | Thin cover edges: ONE flat colour |
| `METAL` | 24, 22 | 4x4 | Spine bands and corner guards: ONE flat colour |
| `ICON_BASE` | 0, 34 | 16x16 | Inventory icon, leather layer (dyed on dyeable binders) |
| `ICON_TRIM` | 24, 34 | 16x16 | Inventory icon, detail layer on top (never dyed) |

## Pack regions
| Region | Position (x, y) | Size | Where it appears |
|---|---|---|---|
| `FRONT` | 0, 0 | 8x10 | Front of the pack |
| `BACK` | 12, 0 | 8x10 | Back of the pack: silver seal down the middle, text lines, barcode (see "Pack back" below) |
| `SIDE_L` | 24, 0 | 2x10 | Left side (as seen from the front) |
| `SIDE_R` | 32, 0 | 2x10 | Right side (as seen from the front) |
| `CRIMP_TOP` | 0, 18 | 8x2 | Sealed top strip, both faces. Transparent pixels make a jagged edge |
| `CRIMP_BOTTOM` | 12, 18 | 8x2 | Sealed bottom strip, both faces |
| `EDGE` | 24, 18 | 4x4 | Top and bottom of the pouch: ONE flat colour |
| `ICON` | 0, 30 | 16x16 | Inventory icon (transparent around the pack) |

## Rules
1. Do not move or resize regions. Leave the gaps between them empty.
2. Use only fully transparent or fully opaque pixels.
3. **Dye:** only the basic binder art (`default`: binder, blank binder, set binders without a sheet) is dyed. The Overworld, Nether and End binders are full colour. On dyeable art, `FRONT`, `BACK`, `SPINE`, `HINGE`, `EDGE` and `ICON_BASE` are multiplied by the binder colour, so paint those in greys.
   `EMBLEM`, `METAL`, the page edges and `ICON_TRIM` keep their painted colours. For full-colour art run the `binder` command without `--dye`.
4. The inside pages of the open binder are shared art (`textures/item/binder3d/page.png`) and are not on the sheet. The edges of the open boards and the turning leaf still use the shared leather in the binder's colour.
5. The booster box has its own pack regions (see BOOSTER_BOX_TEXTURES.md); they are separate from the pack item sheet.

## Commands
```
python3 tools/make_item_sheets.py binder ember --ns mypack --out path/to/assets          # full colour
python3 tools/make_item_sheets.py binder ember --ns mypack --out path/to/assets --dye    # dyeable
python3 tools/make_item_sheets.py pack ember --ns mypack --out path/to/assets
python3 tools/make_item_sheets.py templates
python3 tools/make_item_sheets.py builtin     # rewrites the built-in binder and pack models and the generic pack sheet; painted sheets are kept
```
These write the models for items `ember_binder` and `ember_booster`. For an add-on binder's open cover, also register
`models/item/binder3d/cover_ember_binder` and call `StorageClient.addCover` (see ADDON_GUIDE.md).

## Pack back (how it is made)
The back is drawn by code, not by hand: `tools/pack_back.py` (a copy sits in the add-on art kit). It paints the 32x40 `BACK` region
of the pack sheet from the set's four colours, so every set gets the same layout and only the colours change. Layout, in texture pixels:

| Where (x, y) | What | Colour |
|---|---|---|
| whole region | flat base, darker band on the outer 6 px of each side (two flat steps, no gradient), 1 px outline | `field`, `field` mixed 45% to `ink`, `ink` |
| x 13..18, full height | **silver seal**, the fin seal of a real pack: light and shade bands that step every 2 px, a dark line each side | the four crimp silvers, `ink` |
| x 3..10, y 3..14 | description text: 6 lines, last one short | cream `F4EBCB` |
| x 3..10, y 17..22 and 26..35 | fine print: 3 and 5 lines | dim cream `D8CBA0` |
| x 21..27, y 3..8 | logo plate: `ink` square with a small diamond | `ink`, `trim` |
| x 21..28, y 11..16 and 18..21 | two text blocks | cream, dim cream |
| x 21..25 / 27..29, y 22..26 | two tiny marks: a ring with a dot, a small diamond | cream, dim cream |
| x 20..29, y 28..37 | **barcode**: cream plate, 1 px `ink` bars, two guard bars that run lower, a grey digit row | cream, `ink`, silver |

Rules: the lines stand for text, they are not letters (no lettering on packs); only whole opaque pixels; no regulator marks or real logos.
The front keeps the scene; the back is plain on purpose so the two faces cannot be mixed up while the pack turns in the opening animation.

To repaint a pack made earlier (any 256x256 sheet from the art kit; the colours are read from its old back: foil stripes = `rim` and `field`, frame = `trim`, darkest colour = `ink`):
```
python3 tools/pack_back.py path/to/assets/<ns>/textures/item/pack_sheet/<set>.png
```
Generators call `paint_back(draw, 32, 40, field, rim, ink, trim)` themselves: `tools/make_pack_art.py` (Overworld, Nether, End),
`tools/make_mystery_art.py` and the add-on art kit's `cardbound_art.py`, so regenerating keeps the new back.
