# Binder shelf, binder lectern, deck box: models

**Status: the shelf and the lectern are now real blocks** (`cardbound:binder_shelf`, `cardbound:binder_lectern`; code in `com.cardbound.furniture`, **not compiled against Forge and not run in game**). Models made by `tools/make_binder_furniture_models.py`, rough preview from `tools/preview_models.py`). The **deck box models are live** (option 1 for now): they replace the old flat deck box sprites. The shelf and lectern have their own oak pixel art in a modern furniture-mod style (`textures/block/binder_furniture/`, painted by `tools/make_furniture_art.py`, nothing copied from other mods). The leather is grey so it can be tinted.

## Binder shelf (`binder_shelf`)
**Use:** right-click the open front with a binder to put it in the slot you click (or the first free one); right-click a binder with an empty hand to take it out, cards and all. Recipe: 6 planks and 2 leather. Drops its binders when broken.

A 1x1x1 cabinet, open at the front, front = north in the model (the blockstate turns it with `facing`). Holds **4 binders** standing spine-out side by side: the real binder model is 3 pixels thick, 9.6 wide and 13.1 high, so 4 is what fits in the 14-pixel interior (6 would overlap). Slot centres (x, 1/16 blocks): **2.75, 6.25, 9.75, 13.25**. To draw a binder in a slot, take the item's closed model (`item/binder3d/closed`, local x across, y up, z thickness) and place it at world x = slot + (z - 8.02), z = 2.5 + (x - 2.92) (the spine faces the front), y = y - 0.45. `tools/preview_models.py` does exactly this and checks that no binder clips the shelf or another binder. The binders are not part of the model: a block entity renderer will draw the real items (dye colour and set cover). Texture slots: `wood`, `top`, `inner`.

## Binder lectern (`binder_lectern`)
**Use:** right-click with a binder to open it on the lectern (the real cards are drawn in the sleeves, `BinderLecternRenderer`); empty hand: click the right half of the book to turn forward, the left half to turn back; sneak + empty hand takes the binder. Recipe: 3 wooden slabs, a book, a plank. Cosmetic: cards cannot be taken out of a lectern binder.

A reading stand with a sloped panel (22.5 degrees, rising to the back) and a lip at the front. Two models: `binder_lectern` (empty) and `binder_lectern_open` (an open binder lying on the panel, shown when the block state `has_binder` is true). The book in the model is the plain boards, lifted 0.05 above the panel (no shared plane to flicker), scaled to fit the panel (the open spread is 18 px wide, so it is drawn at 0.84); the cards in the sleeves and the turning page will be drawn by a renderer using the same sleeve layout as `BinderScreen`, at the same 0.84 scale. Texture slots: `base`, `front`, `sides`, `top`, `wood`, `page`, `leather` (`leather` is dyeable: `tintindex` 0).

## Deck box: four options to choose from
All four have a body that can be dyed (`tintindex` 0), a gold base band, a thin trim seam, the cards standing in the open version and the same hand, head, ground, frame and inventory transforms. Texture slots: `body` (dyeable), `trim`, `cards`, `inside` (the dark inside of a notch). Models: `models/item/deck_box_options/opt<N>_closed.json` and `opt<N>_open.json`.

| Option | Shape | Notch | Open |
|---|---|---|---|
| 1 | a **cube**, 8 x 8 x 8, flush lid | a square notch in the middle of the front top edge (3 wide, 2.5 deep) | lid stands up at the back, cards showing |
| 2 | **tall**, the usual deck box proportions 8 x 11 x 6 | a U-shaped thumb scoop in the lid front, wider toward the top | lid stands up at the back |
| 3 | **flip-top**: a cap that overhangs the body, 8 x 8.5 x 8.75 | a notch in the cap's front apron | the cap is hinged at the back and tipped up 45 degrees |
| 4 | **square front** 8 x 8, 6 deep, with a gold clasp plate | a **pinch notch on both side edges** of the lid | lid stands up at the back |

These four options are kept for reference only. The live deck box (`item/deck_box` and `deck_box_open`) is made by `tools/make_deck_box_art.py`.

## To change a model
Edit `tools/make_binder_furniture_models.py` and run it; run `tools/preview_models.py out.png` for a picture (flat colours with a real depth buffer, not Minecraft's renderer; it also checks that nothing clips).
