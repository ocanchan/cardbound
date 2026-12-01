# Grading Station: model and texture reference

How the Grading Station *looks*: its block models, blockstate, textures, and the numbers in `GradingStationRenderer` that must stay in
step with them. For how it *works* (right-click flow, stages, costs) see [SLABS.md](SLABS.md).

**Status:** the table is new. It is wooden (vanilla `oak_planks`) with the old iron / deepslate / pad textures reused on the machine. No new art yet.

| Kind | File |
|---|---|
| Blockstate | `blockstates/grading_station.json` (16 variants: facing x part x lit) |
| Block models | `models/block/grading_station.json` (main part, 9 elements), `grading_station_extension.json` (output part, 4 elements) |
| Item model | `models/item/grading_station.json` (both parts side by side, own `display` transforms) |
| Textures | `minecraft:block/oak_planks`, and `textures/block/grading_station_{side,base,front,pad}.png` (16x16). `cap`, `glass`, `lens`, `lens_lit` are unused |
| Renderer | `src/main/java/com/cardbound/slab/client/GradingStationRenderer.java` |

The 3D card, hologram curtain, brackets, scan line, progress segments, frames and the finished slab are **not** in the models: the block entity renderer draws them live.

## 1. The table

Two blocks side by side. Seen from the front, the **main** block (machine) is on the left and the **extension** (output) is on the right. The model is
authored for `facing=north` (front on the north face), with the extension at -x. Heights in px from the floor:

| Height | Main block | Extension block |
|---|---|---|
| 15 | rim around the well (iron, 2 px) | |
| 14 | well floor (`pad`, uv `4 3 12 13`), 8 x 10 px | output pad (`pad`, 12 x 14 px) |
| 13-14 | slab plinth, x 2-14, z 1-15 | pad plate, same footprint |
| 10-13 | oak apron / top, z 0.5-16; raised console plate z 0-0.5, x 2-14, y 10.5-12.5 (`front` rows 13-14: the readout) | oak apron / top |
| 0-10 | two oak legs, 3 x 3 px, on the outer (+x) side | two oak legs, on the outer (-x) side |

The apron starts 0.5 px back so the console plate stands proud of it; the renderer paints the four progress segments on the plate at `FRONT + DECAL`.

## 2. Blockstate and block rules

`facing` (north, east, south, west) x `part` (`main`, `extension`) x `lit`. `facing` rotates the model about Y. `lit` has no model of its own (the lit look is
the frames and the readout; the block emits light 9). The extension is at `facing.getCounterClockWise()` from the main block. Placing needs the second block free;
breaking either breaks both; the loot table drops only from `part=main`. Hitbox: 15 px (main), 14 px (extension). Mined with an axe.

## 3. Textures

`oak_planks` is vanilla. The rest are the old files, unchanged, so a few look off:
- `front` still has the old slit and swatches in rows 7-12 (hidden); only rows 13-14 (the readout strip) show.
- `pad` was drawn for a 6 x 8 slot; it is stretched over the 8 x 10 well, and over the whole 12 x 14 output pad.

For new art: redraw `pad` for the well, and give the pad its own texture.

## 4. Renderer constants that depend on the models

| Constant | Value | Must match |
|---|---|---|
| `WELL_FLOOR`, `RIM_TOP` | 14/16, 15/16 | plinth top, rim top (main model) |
| `WELL_HX`, `WELL_HZ` | 4/16, 5/16 | half size of the well opening |
| `PAD_X` | 1.0 | one block to the viewer's right (+x in machine space) |
| `PAD_TOP`, `PAD_HX`, `PAD_HZ` | 14/16, 6/16, 7/16 | output pad (extension model) |
| `FRONT` | 0.5 | front of the machine; the readout is painted at `FRONT + DECAL` on the console plate (y 10.5-12.5 px, x -6..6 px) |
| `FIT` | 0.82 | how much of the well the card fills |
| `CARD_YAW` | 180 | card faces the player; use 0 if reversed |
| `CURTAIN`, `CURTAIN_PAD`, `SWEEP_TICKS` | 0.16, 0.04, 50 | hologram curtain height, overhang, ticks per trip |
| `SLAB_SCALE`, `SLAB_HOVER` | 0.45, 0.08 | finished slab size and float height |

The card's brackets, scan line and curtain width are measured from its own model (`dimsOf`); the slab is the one fixed size.

## 5. Checklist after editing assets

- [ ] The card lies flat in the well with a little floor visible around it.
- [ ] The curtain starts and ends just past the card's two ends.
- [ ] The readout segments sit on the console plate.
- [ ] The slab is carried to the middle of the output pad on the **right** from the front, in all four facings.
- [ ] Placing, breaking either half, and the item in inventory / hand / ground all look right.
