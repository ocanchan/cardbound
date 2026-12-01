# Cardbound add-on art: instructions for AI agents

Goal: make a new set that looks like it ships with Cardbound. You write **one theme JSON**; `cardbound_art.py` paints everything.
Do not paint the sheets freehand and do not use image generators: they break the layouts and the pixel style.

## Workflow
1. Pick a namespace and a set key (lower-case, digits, `_`). Reserved set keys: `overworld nether end mystery default generic`.
2. Copy `theme_example.json` and change it (schema below).
3. Run `python3 cardbound_art.py mytheme.json out/mypack_art` (needs Pillow; keep the two `*_layout.py` files and `pack_back.py` beside the script).
4. **Open `mypack_art_preview.png` and check it** (checklist below). Fix the JSON and run again.
5. Zip the *contents* of the output folder: that is the resource pack. Card definitions go in a data pack (below).

## Style rules
* Hard-edged pixel art. Every pixel is fully opaque or fully transparent. Scale by whole numbers with nearest-neighbour only.
* Light from the top left: lighter pixels top/left, darker bottom/right.
* Outlines use the dark set colour `ink`, never pure black.
* A set repeats three things everywhere: its colours, its ground strip and its emblem.
* **No letters or initials on packs.** Boxes carry the set name. (The script never writes lettering on packs and rejects titles that do not fit.)
* Original art only: no logos, characters or lettering copied from other games or brands.
* Each set is self-contained: do not put another set's emblem or ground on yours.

## Theme JSON
| Key | Meaning | Rules |
|---|---|---|
| `namespace`, `set`, `title` | ids and the name printed on the box | title: A-Z, 0-9, space, `-`; about 11 letters at most |
| `colors.ink` | outline | very dark, tinted with the set hue |
| `colors.deep` | name plates | dark |
| `colors.field` / `rim` | foil base / foil stripe | mid-dark / clearly lighter |
| `colors.trim` / `trim_light` / `trim_dark` | frames and lettering | light, readable on `deep` / near white / mid |
| `sky` | top and bottom colour behind scenes | two colours; must contrast with the emblem |
| `ground.edge` | 1 px lit top line | brightest ground colour |
| `ground.top` | surface layer | 2 close shades |
| `ground.under` | body | 3 or 4 close shades, first is most common |
| `emblem` | `rows` + `palette`; `.` = transparent | at most 12x12; 8x8 or smaller also shows on the binder spine; one bold shape |
| `icon` | tiny set mark on cards | exactly 5x5 |
| `props` | scenery sprites (tree, crystal, tower...) | at most 13x16 each, 2 is ideal, drawn standing on the ground |
| `cards` | list of cards | see below |

## Cards
`{ "id": "snow_fox", "kind": "unit", "cost": 2, "rarity": "common" }` plus a picture, either `rows` + `palette` inside the JSON,
or `"art": "pictures/snow_fox.png"` (path relative to the JSON).
* Unit picture: **10x12** (doubled, matches the built-in cards) or **20x24**. Transparent pixels show the set's sky and ground.
* Location (`"kind": "location"`) picture: **41x17**, upright landscape. Omit it to get sky, ground and props.
* A unit without a picture shows the emblem: acceptable as a placeholder only. Give every shipped card its own picture.
* Picture style: one large front-facing head or body filling most of the window, 4 to 7 flat colours, 1 to 2 shade steps, big readable eyes.
* Frame facts: pips = cost (1 to 5); gem count and trim = rarity (silver 1, gold 2, aqua 3, magenta 4). Do not change them.

## What gets written (inside `assets/<namespace>/`)
| File | Used by |
|---|---|
| `textures/block/booster_box/<set>.png` | `cardbound:set_booster_box{BoxSet:"<set>"}` |
| `textures/item/pack_sheet/<set>.png` | `cardbound:booster{PackSet:"<set>"}` |
| `textures/item/binder_sheet/<set>.png` | `cardbound:set_binder{BinderSet:"<set>"}` (shows as painted until dyed) |
| `textures/item/card/…`, `textures/item/location/…`, `models/card/<id>.json` | the cards |
| `textures/gui/card_back/<set>.png`, `cardbound/card_backs/<set>.json` | this set's card back |

No block or item models are needed for boxes, packs or binders.

## Matching data pack (needed for the cards to exist)
`data/<namespace>/cardbound/card_defs/<set>.json`, with the same ids, `set`, rarity and cost:
```json
{ "cards": {
  "snow_fox":    { "kind": "unit", "name": "Snow Fox", "set": "frost", "rarity": "common", "cost": 2, "attack": 2, "health": 2 },
  "frozen_lake": { "kind": "location", "name": "Frozen Lake", "set": "frost", "rarity": "rare", "description": "A quiet frozen lake." }
} }
```
`pack.mcmeta` with `"pack_format": 15`. Full format: Cardbound's `docs/CARD_DEFINITIONS.md`. Cards of every installed set,
including yours, also appear in the Mystery booster; nothing to register.

## Pack back
The pack back is painted by `pack_back.py` (keep it beside `cardbound_art.py`): flat `field` colour, a silver seal down the middle, text *lines*
(not letters), a logo plate in `ink` + `trim`, two tiny marks and a barcode. You do not paint it and no theme key controls it; it follows
`field`, `rim`, `ink` and `trim`, so choose those so the cream text lines and the `ink` barcode bars stay readable on `field`.
To repaint a sheet made with an older kit: `python3 pack_back.py path/to/pack_sheet/<set>.png` (256x256 sheets only, colours are read from the old back).
Check in the preview that the back looks clearly different from the front (silver seal visible, no scene, no emblem).

## Check the preview before finishing
- [ ] Box title is readable and not clipped.
- [ ] Emblem stands out against both the sky and the foil.
- [ ] Ground reads as one material.
- [ ] No lettering on the pack, and the pack back shows the silver seal, text lines and barcode.
- [ ] Every unit card is recognisable at a glance and its definition's cost and rarity match.
- [ ] In game: F3+T, `/cardbound defs`, `/cardbound givebox <set>`, `/cardbound givepack <set>`, `/cardbound givebinder <set>`.

Layout maps for hand-painting (only if the user asks): `booster_box_map.png`, `pack_map.png`, `binder_map.png`.
