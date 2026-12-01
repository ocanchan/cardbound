# Handoff: where the work stands and what to do next

Read this first if you are picking the project up (another agent or a person). It is written to be followed in order.

**Important:** the sandbox an earlier session worked in does not persist. **The source zip (`cardbound-2_0_0-source.zip`) is the only copy of the work.** Ask the owner to upload it, unzip it, and work from there. Nothing in it has been compiled against Forge or run in game.

## 1. What this project is

**Cardbound** is a Forge 1.20.1 (47.3.0) card framework mod (mod id `cardbound`): Deck Box, binders, slabs, displays, playmats, pack opening, card providers, the Arena (3-location battle), and **Showdown** (a simpler duel: Power 1-10, seven types, 16 cards + 5 locations, `/duel`). Showdown used to be a separate mod and was merged in as 2.0.0. Buddycards support is optional; **Player Animator is required** (Showdown's table poses).

**The goal this work serves:** let an addon (for example a 1,000-card Pokemon set) be **data files plus a resource pack, with no Java and no second mod**, so a server can add cards and players install nothing new. That is impossible with one registered Forge item per card (Forge refuses clients missing the server's registry entries), so cards became **definitions in data carried by one item**.

**The person you are working for** is on a phone, has no PC, and cannot build or test. Everything below was written and checked in a sandbox with no Forge, no Gradle and no Minecraft. Be honest about that in every changelog entry and answer.

## 2. State right now (version 2.0.0, unreleased)

**Done (code written, not built):**

1. Showdown merged into Cardbound (package `com.cardbound.showdown.*`, `Showdown.init()` called from the `Cardbound` constructor). See `CHANGELOG.md` for what changed for players.
2. **Definition-based cards** (this task). Summary: `docs/CARD_DEFINITIONS.md`.

**Verified in the sandbox (real runs):**
* `ShowdownCoreTest` (Showdown rules core) passes: 18,323 checks. `CardDefRulesTest` (definition rules, sync chunking, binder page rules) passes: 9,516 checks.
* All 169 Java files parse (no syntax errors); all `com.cardbound` imports and fully-qualified references resolve to real files; every member of my new classes that other code calls exists.
* Assets are consistent: all 69 built-in definitions have a `models/card/*.json` whose texture exists, and the legacy item model still exists; all JSON parses.

**NOT verified (nobody has done this):**
* **It has never been compiled against Forge/Minecraft.** Expect some compile errors on the first real build (wrong imports, a Forge API signature that differs). Fix them; they should be small.
* **Nothing has been run in game.** The riskiest part is rendering (section 5).

## 3. What was built (file map)

New, package `com.cardbound.carddef`:
* `CardDefRules` (pure Java: name/set/rarity/stat rules, sync splitting + `ChunkAssembler`), `CardKind`, `CardDefinition` (record + parse/validate/toJson), `CardDefinitions` (lookup: server data first, else the client's synced copy), `CarrierConfig` (`cardbound-carriers.toml`, `packsUseCarriers`), `CardItem` (the carrier item class, two registered: `cardbound:card` UNIT and `cardbound:location_card` LOCATION), `CardCarriers` (registry + creative-tab stacks), `DefinitionCardProvider` (the `CardProvider` for unit carriers).
* `com.cardbound.card.CardIdentity` (**use this, never `ForgeRegistries.ITEMS.getKey(stack.getItem())`, to mean "which card"**: `of`, `same`, `isLocation`, `isLocationItem`).
* `com.cardbound.sets.DataBoosterItem` (`cardbound:booster`, `{PackSet:"set"}`) and `com.cardbound.storage.DataBinderItem` (`cardbound:set_binder`, `{BinderSet:"set"}`; extends `BinderItem`, which gained a `setKeyOf(ItemStack)` hook; pages: the `BinderPages` tag, else one per 9 unit cards of the set, clamped by `maxBinderPages` in `cardbound-carriers.toml` (rule in `CardDefRules.binderPages`, tested); cover colour from the set key; tinted in `StorageClient.colors`).
* `com.cardbound.client.CardModels` (client: scans `models/card/**` in all resource packs, installs a per-CardId model on the carriers).
* Assets: `models/card/*.json` (69), `models/item/{card,location_card,booster}.json`, `textures/item/{card,location}/missing.png`, `textures/item/pack/generic.png`, lang keys; data `data/cardbound/cardbound/card_defs/cardbound_sets.json` (the 54 units + 15 locations, generated from `SetCards`/`SetLocations` + lang + the profile file; stats match the profile file exactly).
* `examples/data-only-addon/` (a datapack + resource pack with no Java; **the first thing to test**), `tools/make_card_models.py`, `docs/CARD_DEFINITIONS.md`, `.github/workflows/build.yml` (cloud build, untested), test `src/test/java/com/cardbound/carddef/CardDefRulesTest.java`, Gradle task `defTests`.

Modified: `FrameworkData` (defs map, `DefLoader` for `cardbound/card_defs`, `resolveIds`, sync JSON now has `"defs"`), `DataSyncPacket` (now **chunked**: `index,total,part`), `FrameworkNetwork.PROTOCOL` 3 to **4**, `DataEvents`, `CardProfiles` (identity via `CardIdentity`; a profile file wins over a definition), `BoosterPackItem` (Entry gained a `cardId`; hooks `packSet/packPool/packUsesCarriers`; friendly message for an empty pack instead of an exception), `FoilModels` (calls `CardModels.install` first; location test via `CardIdentity.isLocationItem`), `FrameworkCommand` (`give`, `givepack`, `givebinder`, `defs`; `validate` knows definitions), `CardStorageMenu` (copy limits and location slots via `CardIdentity`), `DeckBoxItem`, `CardDisplayBlock`, `PlaymatBlock`, `DeckParts`, `ShowdownService`, `FrameworkShowdownProvider`, `CardBacks`, `SlabItems` (creative tab), `Cardbound` (registers carriers, config, provider).

**Binder shelf + lectern (planned):** models exist (`docs/BINDER_FURNITURE.md`); the blocks do not. Plan: `BinderShelfBlock` (facing, 4 slots (real binders are 3 thick), block entity holding binder stacks, renderer draws the real binder items spine-out) and `BinderLecternBlock` (facing, `has_binder`, block entity with the binder and the current spread; renderer draws boards, leaf and cards like `BinderScreen` at 0.84 scale; click left/right to turn the page). The new 3D deck box models are live and untested.

## 4. Decisions already made (do not reopen without a reason)

* **Two carriers, not one** (unit and location): the item type enforces "a location never enters a unit slot".
* **Additive migration.** Original per-card items stay registered and keep working; new content uses carriers. A built-in card and its definition have the same id (`cardbound:zombie`), so `CardIdentity.same` treats them as one card. No automatic conversion of old stacks (Forge missing-mappings cannot add NBT anyway).
* **Art arrives in a resource pack** (server `resource-pack` setting), found by the convention `assets/<ns>/models/card/<path>.json` for card id `<ns>:<path>`. A packet cannot add textures after startup (they are stitched into the atlas at load), so do not try to sync PNGs in packets.
* **Profile files win over definition numbers** (so balance can still be rebalanced by data pack, keyed by the same id).
* **Built-in packs stay on the original items** unless `packsUseCarriers=true`, because carrier rendering is unproven.
* **Booster boxes for definition sets are disabled for now** (the owner's call): no generic box block. The built-in sets' boxes were rebuilt as display boxes with a lid (`BoosterBoxBlock`: `facing`, `open`, `packs` 1..9; models from `tools/make_booster_box_models.py`, one 64x64 sheet per set, layout in `tools/booster_box_layout.py` and `docs/BOOSTER_BOX_TEXTURES.md`; the three built-in sheets are placeholders; untested). Revisit a generic box for addon sets only if asked.
* **Showdown's rule stays:** collection data (rarity, foil, grade, slab) never changes Power or type in a duel.
* Names use lang key `item.<ns>.<path>` with the definition's `name` as fallback, so old translations keep working.

## 5. Do these next, in order

**Step 1: get it to build.** The owner has no PC. Options: upload the project to a GitHub repository (from a phone browser) with the two jars in `libs/` (`player-animation-lib-forge-*.jar` required; Buddycards jar optional) and run the **build** workflow (`.github/workflows/build.yml`, never run: it may need a tweak). Or a PC with `gradlew` from the Forge 1.20.1 MDK (Gradle 8.x, Java 17). Fix every compile error. Likely trouble spots, all things I wrote without a compiler:
  * `CardModels`: `ModelEvent.RegisterAdditional#register(ResourceLocation)`, `ResourceManager#listResources(String, Predicate)`, `BakedModelWrapper`, the `ItemOverrides#resolve` signature.
  * `CardItem`: `Component.translatableWithFallback`, `ResourceLocation.tryParse`.
  * `FrameworkCommand`: `SharedSuggestionProvider.suggestResource/suggest`, `ResourceLocationArgument`.
  * `DataSyncPacket` (a record with `DistExecutor.unsafeRunWhenOn` and a private static helper); `FrameworkNetwork` registration lines that name `encode/decode/handle` (they were not changed but the record shape was).
  * `BoosterPackItem`: the `Entry` record with a second constructor; `DataBoosterItem` super-constructor lambda.
  * Run `gradle coreTests defTests` too.

**Step 2: test in game, in this order** (use `examples/data-only-addon/`):
  1. World with Cardbound + Player Animator only. Log should say `loaded 73 card definitions` (69 built-in + the 4 of the example datapack; 69 without it) and `found N card models`.
  2. `/cardbound defs`; `/cardbound give cardbound:zombie`. **The carrier must show the Zombie picture, name "Zombie", in the inventory, in hand, on the ground, in a display, a slab, a binder, with foil** (`/cardbound foil 2` while holding it). This is the rendering spike. If the card is a "?" card, check the log line from `CardModels.install` and the model key type (plain id vs `#standalone`); if foil is missing, the order of `CardModels.install` vs the foil wrapper in `FoilModels.bake` is the suspect.
  3. Enable the example resource pack, `/cardbound give mypack:ember_drake` and `mypack:magma_vent`; open a `/cardbound givepack mypack`. Then `/cardbound givebinder mypack` and `/cardbound givebinder mypack 12` (12 pages; the tooltip shows the page count): it must open, accept only mypack cards, show a colour from the set key, dye and wash like a normal binder, and keep its cards after relog (the container is the item's NBT). Also try the example recipe (Binder + Amethyst Shard).
  4. Put carrier cards in a Deck Box (units in the grid, the location in the location slot), start `/duel bot`. Check copy limits (two different carrier cards must not count as "the same card") and that Showdown reads their types/power.
  5. Dedicated server + one client with only Cardbound: join, confirm the definitions sync (`/cardbound defs` on the client side is op-only: check names/rarity in tooltips instead), and that the resource pack download works.
  5b. Boxes: place `/give @s cardbound:overworld_booster_box`; it must be closed (flat lid); right-click opens it, then each click takes one pack (top of a stack first, left to right); check the hitbox, z-fighting, the item icon, and that breaking a sealed box drops the box and an opened one drops the packs left.
  6. Set `packsUseCarriers=true`, open an Overworld pack: the cards must be carriers and render.

**Step 3: remaining work, by value** (none of this exists yet):
  * **Arcade addon**: `CardboundPool`/`ItemPool` enumerate registered items; they need to also offer definition-based cards (`CardItem.create(def)`) and the generic booster.
  * **Creative tab refresh** after the client's definitions arrive (the tab is built when opened; `/cardbound give` works regardless).
  * **Sync optimisation**: send a content hash first and skip the download when the client's cached copy matches (chunking already solves the size problem).
  * **Showdown stats for definition sets**: a deterministic type from the card id hash, and the agreed middle ground for Power: author-set base in 3..7 (default 5) plus a per-match roll of -1/0/+1 made by the server at match start (nothing stored on the stack; a config switch for strict no-randomness). Type advantage (x2 / x0.5) dominates a 3..7 spread, so commons stay viable. Hook: `ShowdownProfiles` / `FrameworkShowdownProvider`, and `ShowdownData`.
  * **Optional**: convert old per-card stacks to carriers on first touch; make Player Animator optional (guard the table client code and set the dependency `mandatory=false`).

## 6. Working agreements

* Changelog style: entries go under `## Unreleased (next: 2.0.0)` in `CHANGELOG.md`; `/cardbound changelog` and `/duel changelog` show the first non-"Unreleased" section, so do not rename the sections casually. **Say what is tested and what is not.**
* Docs live in `docs/`; keep `docs/CARD_DEFINITIONS.md` and this file current.
* Plain-Java logic goes in classes without Minecraft imports so it can be tested without Forge (`CardDefRules`, `showdown/core`). Add a check to the matching test class.
* In the sandbox there is no `javac` command, but this works: `java -m jdk.compiler/com.sun.tools.javac.Main -d /tmp/out <files>`. That compiles and runs the pure-Java tests; the rest can only be syntax-checked (expect thousands of "does not exist" errors from missing Forge classes, and make sure no *other* kind of error appears).
* Do not use registry ids to identify cards (`CardIdentity.of`), and do not compare cards with `getItem() ==` (`CardIdentity.same`).
* The owner prefers short answers and "just build it". Ask one question at most.

## 7. Paste this to start a new chat

> I'm continuing work on my Minecraft Forge 1.20.1 mod **Cardbound** (version 2.0.0, unreleased). I'm uploading the project zip. Please unzip it and read `HANDOFF.md` first, then `docs/CARD_DEFINITIONS.md` and the top of `CHANGELOG.md`. Short summary: Showdown (my duel game mode) was merged into Cardbound, and cards can now be data files (definitions) carried by two items (`cardbound:card`, `cardbound:location_card`), plus a generic booster (`cardbound:booster`) and set binder (`cardbound:set_binder`, with `BinderSet` and `BinderPages` tags), so addons need no Java and the server can send the art as a resource pack. Booster boxes for data sets are deliberately disabled for now. **None of it has been compiled or run in game**, and I have no PC (I'm on a phone), so the next job is to get it building (GitHub Actions workflow is included, untested), fix compile errors, and test with `examples/data-only-addon/`. Keep answers short, and always say what is tested and what is not.

## 8. Backlog snapshot (also in section 5)

Get it building, then in-game tests (rendering first). Then: Arcade addon vendors selling definition cards; creative tab refresh after client sync; sync hash to skip re-downloads; Showdown type/power for definition sets (deterministic type from id hash, author base power 3..7 plus a per-match -1/0/+1 server roll, config switch for none); optional: convert old stacks to carriers, make Player Animator optional. Booster boxes for data sets: disabled on purpose.
