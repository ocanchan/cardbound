# Booster box textures: map and guideline

Each set's box uses **one texture sheet**: `assets/<namespace>/textures/block/booster_box/<set>.png`, base size **64x64**. Everything on the box (walls, lid, banner, packs) is cut from that one image.

* **Paint over `docs/booster_box_template_64.png`** (the real sheet, one colour per region). `docs/booster_box_map.png` is the same layout, labelled and enlarged: use it as a reference, not as the texture.
* **1 pixel of the sheet = 1/16 of a block.** Draw at 64x64, or at any multiple (128, 256, 512): keep the same layout scaled up evenly. The models use relative UVs, so no model change is needed.
* A re-skin needs no Java: a resource pack that contains `assets/cardbound/textures/block/booster_box/overworld.png` replaces the Overworld box art.

## The regions (base 64x64 pixels)

| Region | Position (x, y) | Size | Where it appears |
|---|---|---|---|
| `BANNER_FRONT` | 0, 0 | 14x9 | The big display art, shown when the lid is open (facing you) |
| `BANNER_BACK` | 16, 0 | 14x9 | The back of the standing banner |
| `LID_TOP` | 32, 0 | 14x12 | Top of the closed box. **Top of the art points to the back of the box** |
| `LID_UNDER` | 48, 0 | 14x12 | Underside of the lid (barely visible) |
| `BOX_FRONT` | 0, 14 | 12x5 | Front wall, outside: the set name / logo band |
| `BOX_BACK` | 14, 14 | 12x7 | Back wall, outside |
| `SIDE_L` | 28, 14 | 12x7 | Left wall, outside. Front of the box is on the **left** of the region |
| `SIDE_R` | 42, 14 | 12x7 | Right wall, outside. Front of the box is on the **right** of the region |
| `INNER` | 0, 23 | 12x7 | Inside of all four walls (the low front wall uses the bottom 5 rows) |
| `FLOOR` | 14, 23 | 12x10 | The tray floor, mostly hidden by packs. **Top of the art points to the back** |
| `LID_LIP` | 28, 23 | 12x2 | The strip of the closed lid that hangs over the front wall |
| `EDGE` | 44, 23 | 4x4 | **One flat cardboard colour.** Every thin edge and rim uses a single pixel of it |
| `PACK_FRONT` | 50, 23 | 4x8 | The visible face of **every** pack (all 9 share it). **Top of the art points to the back** |
| `PACK_END` | 56, 23 | 4x2 | The thin end of a pack seen from the front |
| `PACK_SIDE` | 56, 26 | 8x2 | The long side of a pack, seen once a neighbour is taken |

## Rules

1. **Keep to the layout.** Do not move or resize regions; a region's size must equal the face it covers (the generator checks this). Leave at least 1 pixel between regions (the template already does), and paint to the very edge of each region.
2. **Fill `EDGE` with one solid colour.** It is used for rims and edges, so a pattern there shows up as noise.
3. **Faces that look "up" (`LID_TOP`, `FLOOR`, `PACK_FRONT`) are drawn upright as seen from the front of the box:** the top of your drawing points to the back. The arrows on the map show it.
4. **Left and right walls are separate** (`SIDE_L`, `SIDE_R`) so text reads correctly on both. `INNER` is shared by all four inner walls, so keep it plain or symmetric.
5. **Transparency:** only fully transparent or fully opaque pixels (the model renders as cutout). Nothing on the box needs to be see-through, so the simplest choice is no transparency at all.
6. **Packs are tiny.** The pack face is 4x8 pixels on the base sheet: one strong colour, one stripe, a simple mark. For a detailed pack, work at 256x256 (the pack face is then 16x32).
7. **Keep it consistent with the set:** use the same colours as the set's pack item (`textures/item/pack_sheet/<set>.png`) and binder (`textures/item/binder_sheet/<set>.png`), so the box, packs and binder read as one set.

## Making a set's box

```
# models, blockstate and item model for set "ember" in your own namespace, using your own sheet
python3 tools/make_booster_box_models.py ember --ns mypack --out path/to/mypack/assets
```

This writes `models/block/booster_box/ember/` (12 models), `blockstates/ember_booster_box.json` and `models/item/ember_booster_box.json`, and the sheet is expected at `assets/mypack/textures/block/booster_box/ember.png`. The Java side is `new BoosterBoxBlock(() -> pack.get(), props)` plus a `BlockItem`: see `docs/ADDON_GUIDE.md`.

## Regenerating the template

`python3 tools/make_booster_box_template.py` rewrites the template and the labelled map; `--builtin` also rewrites the `default` placeholder sheet. The Overworld, Nether and End boxes are painted by `tools/make_overworld_box_art.py` and `tools/make_nether_end_box_art.py` (style: ART_STYLE.md). The layout lives in `tools/booster_box_layout.py`: change it there, then regenerate both the template and the models.
