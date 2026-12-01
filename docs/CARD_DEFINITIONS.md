# Card definitions (cards from data, no item per card)

Since 2.0 a card can be **a data file instead of a registered item**. One registered item per kind carries every card; the stack's `CardId` tag says which card it is, and the card's **definition** (a JSON file) says what it is. An addon made of data files and a resource pack needs **no Java and no second mod**, and the server can add cards without every player installing a new jar.

The original one-item-per-card cards (`SetCards`, Buddycards, add-on items) still work exactly as before. Both kinds can be mixed in one deck, binder and duel. A built-in card and its definition-based twin have the same id (`cardbound:zombie`) and count as the same card for copy limits.

> **Status: written, not yet built or run in game.** See `HANDOFF.md` for what has and has not been verified.

## The pieces

| Item | What it is |
|---|---|
| `cardbound:card` | carrier of every **unit** card. NBT: `{CardId:"mypack:dragon"}` |
| `cardbound:location_card` | carrier of every **location** card. NBT: `{CardId:"mypack:volcano"}` |
| `cardbound:booster` | a booster pack of any set that has definitions. NBT: `{PackSet:"myset"}` |
| `cardbound:set_binder` | a binder for any set that has definitions. NBT: `{BinderSet:"myset"}`, optionally `BinderPages` |

Foil and grade stay per-copy tags (`CardMeta`), so a foil carrier card is the same stack plus a foil tag.

## 1. The definition (data pack, server side)

`data/<namespace>/cardbound/card_defs/<name>.json`. One file per card (the file name is the card id), or a bulk file with a `cards` map (what the built-in `cardbound_sets.json` does; an id without a namespace gets the file's namespace).

```json
{ "kind": "unit", "name": "Dragon", "set": "myset", "rarity": "epic",
  "cost": 5, "attack": 4, "health": 3, "abilities": ["rally"] }
```
```json
{ "kind": "location", "name": "Volcano", "set": "myset", "rarity": "rare",
  "description": "Cards revealed here get +1 attack." }
```

| Field | Meaning |
|---|---|
| `kind` | `"unit"` (default) or `"location"` |
| `name` | display name. Default: the id's last word(s), e.g. `iron_golem` becomes "Iron Golem". A lang key `item.<ns>.<path>` overrides it, so resource-pack translations work |
| `set` | set key: lower-case letters, digits, `_`. Decides the pack the card comes from and the card back theme. May be empty |
| `rarity` | `common` (default), `uncommon`, `rare`, `epic`. Decides the pack odds and the name colour |
| `cost` 1..20, `attack` 0..999, `health` 1..999 | required for units (the Arena's numbers). Showdown ignores them (it has its own profile file) |
| `abilities` | Arena abilities, ids as in `data/<ns>/cardbound/abilities/` (no namespace means `cardbound:`) |
| `description` | tooltip line (locations); `item.<ns>.<path>.tip` overrides it |

A broken file is skipped with a warning in the log, not a crash. `/cardbound defs` lists what loaded (per set); `/cardbound validate` also checks that a definition's abilities exist.

**Rebalancing a card by data pack still works**: a profile in `data/<ns>/cardbound/cards/` (and a Showdown profile in `.../showdown/`) is keyed by the same card id and wins over the definition's numbers.

## 2. The art (resource pack, client side)

For each card, two files, in any resource pack:

* `assets/<ns>/models/card/<path>.json` (the model; this is how the client finds the card):
  ```json
  { "parent": "item/generated", "textures": { "layer0": "<ns>:item/card/<path>" } }
  ```
* `assets/<ns>/textures/item/card/<path>.png` (the picture; the built-in cards use 64x64 for units and locations (see ART_STYLE.md), with locations drawn turned a quarter so they fit the portrait card shape. Location cards use `item/location/<path>` by convention).

The card with id `<ns>:<path>` is drawn with the model `<ns>:card/<path>`. No model for a CardId: the card is drawn as the plain "?" carrier card, with its real name and stats (it still works, it just has no picture). `tools/make_card_models.py` writes the model files for a folder of PNGs.

### Sending the art from the server (so players install nothing new)

Players need only Cardbound (and Player Animator). The server owner:

1. Puts the definitions in a data pack (in the world's `datapacks/` folder).
2. Zips the art as a resource pack and hosts it at a direct download URL.
3. In `server.properties`: `resource-pack=<url>`, `resource-pack-sha1=<sha1 of the zip>`, and `require-resource-pack=true` if the art is mandatory.

Players download it on joining. Models are baked when resources load, which is why the art has to come in a resource pack (a packet cannot add textures after the game has started).

## 3. Getting the cards

* **Commands (operators):** `/cardbound give <id> [count]`, `/cardbound givepack <set> [count]`, `/cardbound givebinder <set> [pages]`, `/cardbound givebox <set>`, `/cardbound defs`.
* **Creative tab:** every definition that has no original item of the same id, and, for every set with unit definitions, a `cardbound:booster` if the set has no original booster pack and a `cardbound:set_binder` if it has no original binder. (The tab is built when it is opened; if you join a server and an addon's cards are missing, reopen the inventory or rejoin. The commands always work.)
* **Packs:** `cardbound:booster{PackSet:"myset"}` opens like the framework's packs (4 cards by rarity, one guaranteed foil, a location card 1 time in 3 if the set has one) from the unit definitions of that set. The framework's own Overworld, Nether and End packs keep giving the original items unless `packsUseCarriers = true` in `config/cardbound-carriers.toml`, which makes them draw from the definitions of their set instead (so a data pack that adds a card to `overworld` puts it in that pack).
* **Recipes and loot tables:** craft or drop a card with an item `cardbound:card` and the NBT `{CardId:"mypack:dragon"}` (`nbt` in a recipe result, `set_nbt` in a loot table). The example addon has a recipe for its set binder (`"result": {"item":"cardbound:set_binder","nbt":"{BinderSet:\"mypack\"}"}`).

## Set binders

`cardbound:set_binder{BinderSet:"myset"}` works like the framework's own Overworld/Nether/End binders: it takes only cards of that set (`CardProviders.setKey`) and can be dyed and washed like the others. **Every set has a different number of cards, so the length is per stack:** `{BinderSet:"pokemon",BinderPages:112}` gives 112 pages (9 sleeves a page). Without `BinderPages` it has one page per 9 unit cards of the set. Either way it is never fewer pages than the cards already inside need (a binder never deletes cards) and never more than `maxBinderPages` in `config/cardbound-carriers.toml` (default 60; a 1000-card set needs 112, so raise it to at least 112 for such a set; the maximum is 150). Undyed, its cover colour comes from the set key (every set gets its own colour, the same everywhere). Differences from the built-in ones: it opens with the plain cover (no per-set 3D cover) and its name is "<Set> Binder" (lang `item.cardbound.set_binder.named`). A sleeve holds up to 64 copies of one card. Every sleeve is a slot in the open binder's menu, so raise the cap only as far as your sets need.

## 4. Sync

The server's definitions are sent to each client on join and on `/reload`, in pieces of at most 200,000 characters (a 1,000-card set is about 130,000 characters, one packet). The client uses them for names, rarity and tooltips; the server's copy decides all rules.

## 5. Limits (today)

* **Booster boxes:** definition-based sets use `cardbound:set_booster_box` (`{BoxSet:"set"}`); it gives `cardbound:booster` packs of that set. Per-set textures for the box, booster and set binder: `docs/SET_TEXTURES.md`.
* The Arcade addon's vendors pick from registered items, so they do not sell definition-based cards yet.
* Old per-card item stacks are not converted to carrier stacks (they keep working as they are).
