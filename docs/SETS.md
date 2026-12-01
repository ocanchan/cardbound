# The framework's own card sets

Cardbound ships three sets of its own, so it works without Buddycards: **Overworld**, **Nether** and **End**. Each has 18 cards
(8 common, 5 uncommon, 3 rare, 2 epic) and one booster pack, 54 cards in all. They are ordinary framework cards, so duels,
binders, deck boxes, displays and slabs all work with them.

| Set | Key | Pack | Card back |
|---|---|---|---|
| Overworld | `overworld` | `cardbound:overworld_booster` | green |
| Nether | `nether` | `cardbound:nether_booster` | red |
| End | `end` | `cardbound:end_booster` | purple |

Packs have no crafting recipe. Get them from the creative tab, commands, or loot tables / trades / rewards you add yourself.

## Booster boxes and set binders
Each set also has a **booster box** (`cardbound:<set>_booster_box`) and a **set binder** (`cardbound:<set>_binder`).
**Booster box:** a placeable block that stacks up to 4 layers (place another box on top). Each layer holds 6 packs (`BoosterBoxBlock.PACKS_PER_LAYER`):
right-click with an empty hand to take the top layer's packs; breaking it drops one box per layer.
**Set binder:** a dyeable binder that only takes cards of its set. The box and binder art is made by `tools/make_set_art.py` from the booster pack textures.

## Booster packs
Every Cardbound card shares one back (`cardbound/card_backs/cardbound.json`), whatever its set. Right-click to open: **4 cards**. Each card is rolled by rarity: common 60, uncommon 28, rare 10, epic 2 (weights).
The last card of a pack is always at least uncommon. **Every pack holds at least one foil card** (a random card of the five, foil look 1 / 2 / 3 at 70 / 22 / 8%), and each other card has a further 5% chance. Opening a pack plays the pack opening animation (see CARDS.md). Cards go into your inventory, or drop
at your feet if it is full. Numbers are in `BoosterPackItem`.

## Mystery booster
`cardbound:mystery_booster` and its box `cardbound:mystery_booster_box` (9 packs) draw from **every set, add-ons included**: the pools of all registered
`BoosterPackItem`s, every unit card definition, and any other item a card provider calls a card (other mods' cards too). Each card id counts once.
Same rules as other packs (4 cards, rarity rolled first, last card at least uncommon, one guaranteed foil), so larger sets appear more often.
A location card (1 pack in 3) can be from any set. Nothing needs to register with it. In the creative tab, or `/give @s cardbound:mystery_booster_box`.

## Cards
Item ids are `cardbound:<id>` (`zombie`, `iron_golem`, `ender_dragon`, ...). The list is `SetCards.java`; names are in the lang file;
cost / attack / health / abilities are in `data/cardbound/cardbound/cards/cardbound_sets.json`, so a data pack can rebalance them.
All of them follow the budget in DATA_GUIDE.md (checked: `/cardbound validate` should report nothing).

**Adding a card:** add it to `SetCards.ALL`, a picture `tools/card_art/card/<id>.png` (then run `tools/make_card_frames.py`, which writes `textures/item/card/<id>.png`: 64x64, the card 32x48 pixels at x=16, y=8, the same on-screen size as a Buddycards card), a model `models/item/<id>.json`,
a lang name and a profile line. Frames follow docs/ART_STYLE.md: set border and ground strip, one pip per cost point at the top right,
rarity gems at the bottom (1 silver, 2 gold, 3 aqua, 4 magenta).

## Locations
Each set has **5 location cards** (15 in all). A location card is also a battle location with the same id: `cardbound:sunlit_meadow` is
both the item and the location, so the rules are in `data/cardbound/cardbound/locations/<id>.json` (see LOCATIONS.md) and a data pack can
change or disable them (`"weight": 0`). They use the built-in background of their set (`scene_like`). They are not unit cards: no deck, no
binder, no booster pack; the playmat takes them in the location slot only (and takes nothing else there).

| Set | Locations |
|---|---|
| Overworld | Sunlit Meadow, Quiet Village, Dark Forest, Windy Peak, Desert Temple |
| Nether | Nether Wastes, Crimson Forest, Warped Forest, Basalt Deltas, Nether Fortress |
| End | Outer Islands, End City, Chorus Grove, The Void, Dragon's Perch |

The art is drawn as a landscape card turned a quarter, so it fits the portrait card shape, with the ground strip, location diamond and set icon along its lower edge (ART_STYLE.md). The item textures are 64x64 (`textures/item/location/<id>.png`), the card drawn 32x48 pixels at x=16, y=8 (Buddycards card size).
