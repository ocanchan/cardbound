# Per-set textures (data-only sets)

`cardbound:set_booster_box` (`BoxSet`), `cardbound:booster` (`PackSet`) and `cardbound:set_binder` (`BinderSet`) pick a texture sheet by set key.
Put the PNGs in a resource pack. No Java or model files are needed.

| Item | File (`<set>` = the set key, lowercase) | Layout |
|---|---|---|
| Booster box | `assets/<ns>/textures/block/booster_box/<set>.png` | BOOSTER_BOX_TEXTURES.md |
| Booster pack | `assets/<ns>/textures/item/pack_sheet/<set>.png` | BINDER_AND_PACK_TEXTURES.md |
| Set binder | `assets/<ns>/textures/item/binder_sheet/<set>.png` | BINDER_AND_PACK_TEXTURES.md |
| Set deck box | `assets/<ns>/textures/item/deck_box_sheet/<set>.png` | 256x256; regions `R` in `tools/make_deck_box_art.py` |

A set deck box is a Deck Box with `{DeckSet:"<set>"}`, crafted from a Deck Box and one of that set's booster packs. Without a sheet it shows the basic box in a colour made from the set key.

* `tools/addon_art_kit/` paints the box, pack and binder sheets from one theme file (not the deck box sheet yet).
* `<ns>` can be any namespace. If two namespaces have the same file name, one outside `cardbound` wins (then alphabetical).
* No file for a set: the default sheet (`default` box, `generic` pack, `default` binder).
* A custom binder sheet shows exactly as painted until the binder is dyed. After dyeing, the leather regions are multiplied by the dye, like the default binder.
* The open binder's boards and turning page still use the shared leather in the set's colour.
* Reload with F3+T after changing files.

Get the box with `/cardbound givebox <set>`, the creative tab, or `/give @s cardbound:set_booster_box{BoxSet:"myset"}`.
