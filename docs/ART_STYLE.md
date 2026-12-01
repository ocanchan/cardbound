# Cardbound art style

Follow this for new cards, packs and boxes so they match the Overworld, Nether and End sets.

## Core rules
* Pixel art with hard edges: no blur, gradients only as flat 1-pixel steps (skies), no half-transparent pixels.
* Resize with nearest-neighbour only.
* Same pixel density everywhere: 4 texture pixels per 1 Minecraft model pixel (box and pack sheets 256x256, card textures 64x64).
* Light comes from the top left: bright edge on top and left, dark edge on bottom and right.
* Dark outlines use the set's INK colour, not pure black.
* Each set repeats the same three things: its colours, its ground strip and its emblem.
* **No initials or text on packs.** Boxes carry the full set name.

## Set colours
| Use | Overworld | Nether | End |
|---|---|---|---|
| INK (outline) | `#0E2A12` | `#1C0606` | `#0E0620` |
| DEEP (plates) | `#123A14` | `#3A0F0F` | `#1E0F3A` |
| FIELD (foil base) | `#1F5F22` | `#5E1511` | `#3E1C6E` |
| RIM (foil stripe, cards) | `#2F8F32` | `#8E2620` | `#5E2E96` |
| RIM (foil stripe, boxes and packs) | `#2F8F32` | `#9A221C` | `#6A32A8` |
| Trim (boxes, packs) | `#FFD24D` | `#FFA030` | `#E8B0FF` |
| Ground | grass over dirt | lava edge over netherrack | end stone |
| Emblem | grass block | netherrack block with flame | end stone block with eye |
| Scenery | blue sky, clouds, oaks, mountain | red sky, fungi, basalt, glowstone | starry void, chorus, obsidian pillars |

## Unit cards (32x48 card at 16,8 in a 64x64 texture)
Map: `card_unit_map.png`. Blank frames: `card_templates/unit_<set>_<rarity>.png`.
* 1 px outline in the rarity colour (lit side bright, shadow side dark) inside the INK edge.
* Border: diagonal foil stripes in FIELD and RIM.
* Top plate: 5x5 set icon on the left, one 2x3 gold pip per cost point (1 to 5) from the right.
* Picture: 20x24 (or 10x12 doubled) on its own background, framed in the rarity colour.
* Ground strip, then the rarity plate with gems.

| Rarity | Colour (bright / dark) | Gems | Extra |
|---|---|---|---|
| Common | `#DDE2EA` / `#7E8494` | 1 | none |
| Uncommon | `#FFD24D` / `#B8841C` | 2 | none |
| Rare | `#62E8F0` / `#1E8A9C` | 3 | short corner accents |
| Epic | `#F28AF0` / `#8E2E9C` | 4 | long corner accents |

Cardbound Showdown draws over the card: Power covers the top-left 13x13 pixels and the type bar covers the bottom 10 rows. Keep anything important in the picture clear of both.

## Location cards
Map: `card_location_map.png` (shown upright). Blank frames: `card_templates/location_<set>.png` (already turned sideways, as the game uses them).
* Drawn upright at 48x32, then turned 90 degrees counter-clockwise into the 32x48 card.
* Picture: a 41x17 landscape with no characters up close: sky, horizon, two to five large shapes.
* Lower strip: aqua diamond on the left, ground in the middle, set icon on the right.
* Trim is gold for Overworld and Nether, lilac for End.

## Booster packs
Layout: `BINDER_AND_PACK_TEXTURES.md`.
* Front: dark band top and bottom with a trim line, scenery and ground between, large emblem in the middle.
* Back: flat set colour with a **silver seal down the middle**, small text lines (not letters), a logo plate, two tiny marks and a barcode, like the back of a real foil pack. Painted by `tools/pack_back.py` (`BINDER_AND_PACK_TEXTURES.md`, "Pack back"). It is plain on purpose, so front and back cannot be confused while the pack turns.
* Silver crimped seals with transparent jagged edges. Inventory icon = the front seen flat.

## Booster boxes
Layout: `BOOSTER_BOX_TEXTURES.md`.
* Banner: title plate, then a scene with the emblem in front.
* Front: set name over the ground strip. Sides: "BOOSTER" over scenery.
* Lid: "CARDBOUND", emblem, set name. Edges: one flat dark trim colour.
* Lettering: the 3x5 pixel font in `make_overworld_box_art.py` (wider N and W), with an INK shadow.

## Mystery set (cards from every set)
Painted by `tools/make_mystery_art.py`. It belongs to **no** set, so it carries no Overworld, Nether, End or add-on motifs.
* INK `#08040F`, DEEP `#140C2A`, FIELD `#241650`, RIM `#46288C`, accent `#8A56E0`, trim `#D9B0FF`.
* Near-black void with sine-wave ribbons of violet light and stars; a violet crystal floor; four-point sparkles.
* Emblem: an octagon portal gem with a white question mark.
* Box title MYSTERY, back "ALL SETS". No lettering on the pack.

## New add-on sets
Use the kit in `tools/addon_art_kit/` and follow `ART_GUIDE_FOR_AI.md` there (written so another AI agent can do it unaided).

## Basic binder and basic card back
Painted by `tools/make_basic_art.py`.
* Card back (32x48 at 4x): dark checker field, bevelled silver frame, gold-ended bars, four studs, a faceted gold and silver gem, three set colour pips.
  It is written to `card_back/base.png` and `card_back/cardbound.png`. The earlier Cardbound back is kept as `cardbound_classic.png`.
* Basic binder: grey striped leather (dyed in game), gold fittings and the card back's gem, drawn smaller on a dark plate (never dyed).

## Set binders (Overworld, Nether, End)
Painted by `tools/make_set_binder_art.py`; full colour, never dyed on the closed book.
* Front: the set's scene and ground, emblem on a raised plate. Back: striped foil, trim frame, large emblem.
* Spine: small emblem between two trim diamonds (no name: the metal bands would cover it). Trim-coloured bands and corners.

## Making art
```
python3 tools/make_card_frames.py                 # all built-in cards from tools/card_art/
python3 tools/make_card_frames.py templates       # blank frames and card maps
python3 tools/make_card_frames.py unit mymob overworld 3 rare picture.png out.png
python3 tools/make_card_frames.py location myplace nether picture.png out.png
python3 tools/make_overworld_box_art.py
python3 tools/make_nether_end_box_art.py
python3 tools/make_pack_art.py                    # packs (also repaints the Nether and End boxes)
python3 tools/make_mystery_art.py
python3 tools/make_basic_art.py
python3 tools/make_set_binder_art.py
```
These scripts **overwrite** their textures. If you hand-paint a built-in texture, keep a copy, or edit the picture or script instead.
A new set needs its own entry in `SET` and `ICON` in `make_card_frames.py`.
