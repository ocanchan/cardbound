# Making an addon for the Cardbound

> **Art for a new set:** `tools/addon_art_kit/ART_GUIDE_FOR_AI.md` turns one theme file into box, pack, binder, card and card back art.

Everything here is **data first**: most addons never write Java. This page is the map; the details are in the other docs.

| You want to add | Needs code? | Runs on | Reference |
|---|---|---|---|
| A **card's stats** (cost, attack, health) and **abilities** | no (JSON) | server (synced to clients) | [DATA_GUIDE.md](DATA_GUIDE.md) |
| A **new ability** built from the ready-made effects | no (JSON) | server | [DATA_GUIDE.md](DATA_GUIDE.md) |
| An effect JSON cannot say (custom action, target, condition) | Java | server | [API.md](API.md) |
| A **card back** (a picture or colours, per set / mod / item) | no (JSON) or a little Java | client | [DATA_GUIDE.md](DATA_GUIDE.md#4-card-backs), [API.md](API.md) |
| A **battle location** with its own rules (heal, burn, slot limits, targeting, ...) | no (JSON) for combinations of the ready-made effects, Java for anything else | server (rules) + client (looks) | [LOCATIONS.md](LOCATIONS.md) |
| The **look** of a location (sky, ground, particles, glow, or hand-drawn) | no (JSON) or Java | client | [LOCATIONS.md](LOCATIONS.md) |
| A **game mode** that runs matches on the Arena | Java | server | [ARENA.md](ARENA.md) |
| **Graded slabs** (seal a graded card in a PSA-style slab) | no: the Slab Case item does it; Java to create or draw slabs | server + client | [SLABS.md](SLABS.md) |

> **Version 1.2.** The parts documented in these files are the public API and are kept as stable as possible. Breaking changes are
> listed in [CHANGELOG.md](../CHANGELOG.md). Anything not documented (the arena screen, packets, `ArenaMatch` internals) is internal.

## 1. A working example in 2 minutes
[`examples/example_addon`](../examples/example_addon) is a complete tiny addon. Copy what you need into your own mod's `src/main/resources`
(rename `mymod`): cards, an ability, a card back, a battle location (rules + looks), and `ExampleAddon.java` for the Java parts.

## 2. File locations

```
data/<your_mod>/cardbound/abilities/<name>.json    an ability                server  (data pack, /reload)
data/<your_mod>/cardbound/cards/<name>.json        card stats + abilities    server  (data pack, /reload)
data/<your_mod>/cardbound/locations/<name>.json    a location's rules        server  (data pack, /reload)
assets/<your_mod>/cardbound/card_backs/<name>.json a card back               client  (resource pack, F3+T)
assets/<your_mod>/cardbound/locations/<name>.json  a location's looks        client  (resource pack, F3+T)
```
Your addon does **not** have to depend on the framework for data files: if the framework is missing they are simply never read.

## 3. Java setup (only if you need it)
Put the framework jar in your project's `libs/` folder and compile against it, the same way as any other mod jar:

```groovy
dependencies {
    minecraft 'net.minecraftforge:forge:1.20.1-47.3.0'
    compileOnly fileTree(dir: 'libs', include: ['*.jar'])      // cardbound-1.20.1-1.2.0.jar 
}
```
and in your `META-INF/mods.toml`:

```toml
[[dependencies.yourmod]]
modId="cardbound"
mandatory=true
versionRange="[1.1,)"
ordering="AFTER"
side="BOTH"
```
If your addon should also work **without** the framework, set `mandatory=false` and keep every call to `com.cardbound.*` inside a class
that is only touched when `ModList.get().isLoaded("cardbound")`.

### Where to register
| What | Where | Why |
|---|---|---|
| `Locations.register(...)`, `Cardbound.registerAction/Target/Condition(...)` | your mod constructor or `FMLCommonSetupEvent` (inside `enqueueWork`) | the **server** needs them, and a dedicated server has no client setup |
| `LocationScenes.register(...)`, `CardBacks.register(...)` | `FMLClientSetupEvent` (inside `enqueueWork`) | client-only classes must not load on a dedicated server |

The public Java API is exactly these:
* `com.cardbound.Cardbound`: `registerAction`, `registerTarget`, `registerCondition`
* `com.cardbound.api`: `Unit`, `EffectContext`, `EffectHandler`, `TargetResolver`, `ConditionCheck`, `CardProfile`
* `com.cardbound.arena`: `ArenaService`, `ArenaListener`, `ArenaMatch.Fighter` (the card on the board, as passed to location hooks)
* `com.cardbound.arena.location`: `Locations`, `LocationDef`, `LocationAbility`, `LocationContext`, `Abilities`
* `com.cardbound.arena.client`: `LocationScenes`, `LocationScene`
* `com.cardbound.client`: `CardBacks`, `CardBackProvider`, `CardBackStyle`
* `com.cardbound.slab`: `Slabs`, `SlabGrade`, `SlabCreatedEvent`
* `com.cardbound.slab.client`: `SlabGfx`

## 4. Who needs the addon installed?
* **Card backs** and **location looks** are drawn on the client: a player only sees them if their game has your addon (or a resource pack with the files).
* **Cards, abilities and location rules** run on the **server** and are synced: a dedicated server needs your addon (or a data pack with the JSON).
* A player **without** your addon can still play a match that uses your location. The match packet carries the location's name, description,
  ability text and slot limit, so they see the sign and tooltip; they just get a fallback background. You add no network packets.

## 5. Testing
* **Assets** (card backs, scenes): change a file, press **F3+T**. **Data** (cards, abilities, locations): **/reload**. Errors are logged as
  `Skipping ...` and never crash the game. `/cardbound validate` checks cards and abilities (operators).
* **Make your location show up:** every match draws 3 of the pool. While testing give it a high `weight` (e.g. `100`).
* **Disable a built-in location:** ship a data file with the same id and `"weight": 0`, e.g. `data/cardbound/cardbound/locations/ocean.json` containing `{ "name": "Ocean", "weight": 0 }`.
* `/cardbound version` and `/cardbound changelog` show the installed version and the latest changes.

## 6. Rules of good additions
* **Locations be symmetrical.** Both players see the location before they play and plan around it.
* **Keep numbers small.** Cards have 1 to ~6 attack and health; "1" is a big deal. Follow the stat budget in DATA_GUIDE.md.
* **Keep texts short:** location name 48, description 96, ability title 48, ability text 160 characters (longer is trimmed).
* **Be deterministic** in Java handlers: no `Random`, no clock. Both players must see the same result.
* **Do not throw.** Exceptions are logged and swallowed, but the effect then does not do what it says.


## A standalone add-on (no Buddycards)
Everything an add-on needs is in Cardbound, so a card set can depend on Cardbound alone (`mods.toml`: `modId="cardbound"`, `mandatory=true`, `versionRange="[1.5,)"`).

- **Cards:** `class MyCard extends Item implements FrameworkCard` (cost, power, `setKey()`, `pack()`). Item model: `{"parent": "minecraft:item/generated", "textures": {"layer0": "mymod:item/cards/x"}}`, art on the 8x12 card area of the texture (any size). Foil, slabs, displays, duels and binders work with no other code.
- **Packs:** `new BoosterPackItem("myset", () -> List.of(new BoosterPackItem.Entry(cardRegistryObject, Rarity.RARE), ...), new Item.Properties().stacksTo(16))`: 4 cards, the last at least uncommon, one guaranteed foil, the opening animation. If a rarity has no card, the next rarity down is used.
- **Boxes:** `new BoosterBoxBlock(() -> pack.get(), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOL))` + a `BlockItem`, a loot table that drops the box item, and a blockstate with `facing`, `open` (true/false) and `packs` (1..9). Placed closed with 9 packs; right-click opens the lid, then takes one pack at a time; breaking a sealed box drops the box, breaking an opened one drops the packs left. Generate the models, blockstate and item model with `python3 tools/make_booster_box_models.py <set> --ns <yourns> --out <your assets dir>`; the art is one 64x64 sheet at `assets/<ns>/textures/block/booster_box/<set>.png` (layout and rules: `docs/BOOSTER_BOX_TEXTURES.md`).
- **Binders:** `new BinderItem(new Item.Properties().stacksTo(1), "myset", 0x583F82)`: the 3D binder, only takes cards of that set, dyeable. Register `StorageClient.TINT` for the binder items in a client color handler. Item model, two options:
  - *Flat book icon* (simplest): `layer0` = `cardbound:item/binder` (the grey leather book cover, dyed with the binder colour), `layer1` = your own never-dyed detail layer (outline, page edges, emblem; see `tools/make_set_art.py`).
  - *The 3D closed binder in the hand* (what the built-in set binders use): copy `models/item/overworld_binder.json` and point `textures.trim` (and the `gui` perspective's `layer1`) at your own art. The trim texture is 16x16: emblem plate in the top-left 8x8 (see `trim_tex` in `tools/make_binder_3d.py`), plain gold top-right. No code needed.
  - *The open book:* the binder screen draws the item's own models (`binder3d/board_left`, `board_right`, `leaf` are shared; the front cover is `binder3d/cover_<item name>` with your trim). For your own cover: ship `models/item/binder3d/cover_<item path>.json` in your namespace (copy `cover_overworld_binder.json`, change `textures.trim`), register it in a `ModelEvent.RegisterAdditional` handler and call `StorageClient.addCover(new ResourceLocation(modId, itemPath))` once in client setup. Without that the binder opens with the plain `cover_binder`.
  - *Length:* `new BinderItem(props, setKey, color, BinderItem.pagesForCards(cardCount))`: one page per 9 cards.
- **Data:** card profiles, Showdown profiles, locations and card backs stay data files under `data|assets/<mod>/cardbound/`.
- The Magic, Gundam and Girls' Frontline add-ons are examples of this (`*Items.java`, `*CardItem.java`).
