# Cardbound

An independent card framework (Forge 1.20.1): cards, sets, packs, binders, deck boxes, slabs, playmats and displays. Its only required mod besides Forge is Player Animator (for the Showdown table poses). Buddycards is optional: its cards are supported through `compat.buddycards`, loaded only when it is installed. **Version 2.0.0.**

- **Card profiles** (cost / attack / health) and **abilities**, as data files any addon can ship. 20 ready-made abilities to reuse by id.
- **Card back designs**: colours or a picture, as data files, with an automatic colour for sets nobody designed. A small Java API for custom backs.
- **The Arena**: the 3-location card battle (energy and costs, Deploy, Reveal, Battle, Defeat, Aftermath, hands that draw, a graveyard).
  It runs the abilities, the timers, the network and the arena screen. A game mode starts a match with one call (`ArenaService.start`).
- **Battle locations**: 6 built in, each with an ability (Fertile Fields, Cramped, Scorching, Void, Mourning, Tides). Addons add their own,
  rules and looks, with JSON or Java.
- **Showdown** (`/duel`): the default duel game mode, included since 2.0 (it used to be a separate mod): a hidden strength tier on every card copy (fragile to super, rolled per pull), seven types, a Deck Box of 16 cards plus 5 location cards, duels on playmats and a practice bot. See [docs/SHOWDOWN_OVERVIEW.md](docs/SHOWDOWN_OVERVIEW.md).
- **Cards from data** (since 2.0, untested in game): a card can be a JSON file plus art in a resource pack instead of a registered item, so an addon needs no Java and no second mod. See [docs/CARD_DEFINITIONS.md](docs/CARD_DEFINITIONS.md) and [HANDOFF.md](HANDOFF.md).
- **Pack opening animation** for the framework's own booster packs and, automatically, for packs of other mods (`PackReveal`, `PackWatcher`). Packs always hold at least one foil card.
- **Graded slabs**: seal a graded card (copper, gold, diamond, netherite) in a PSA-style slab. One shared item and look for every addon.
- A tiny **Java API** for custom effects, and **`/cardbound validate`** which checks your data.
  `/cardbound version` and `/cardbound changelog` show the version and the latest changes.

Start with [docs/ADDON_GUIDE.md](docs/ADDON_GUIDE.md). Then: [docs/DATA_GUIDE.md](docs/DATA_GUIDE.md) (cards, abilities, card backs, no code),
[docs/LOCATIONS.md](docs/LOCATIONS.md) (battle locations), [docs/API.md](docs/API.md) (custom effects and card backs in Java),
[docs/ARENA.md](docs/ARENA.md) (the rules, and how a game mode starts a match), [docs/SLABS.md](docs/SLABS.md) (grading and slabs), [docs/GRADING_STATION_ASSETS.md](docs/GRADING_STATION_ASSETS.md) (grading station model and textures), [docs/DISPLAYS.md](docs/DISPLAYS.md) (card stands and wall displays). `examples/example_addon` is a complete tiny addon.

*Cardbound Showdown* is a game mode included in Cardbound: it plays its own rules on Cardbound's cards, Deck Box and playmat. The Arena stays available to any other game mode.

## Build
Java 17. Put the compile-time jars in `libs/` (see `libs/PUT_JARS_HERE.txt`): **`player-animation-lib-forge-*.jar` is required** (Showdown's table), `Buddycards-1_20_1-4_3_2.jar` is optional (only to compile `compat.buddycards`). Copy `gradlew`, `gradlew.bat` and `gradle/` from the Forge 1.20.1 (47.3.0) MDK.
**Gradle 8.x** (ForgeGradle 6 does not work with Gradle 9): `gradlew build`; the jar is in `build/libs/`. `gradlew coreTests defTests` runs the Showdown rules tests and the card definition tests (plain Java, no Minecraft). Install the jar on the server and every
client, together with Player Animator. Buddycards is not required.

To use it from your addon: add `cardbound` as a dependency in your `mods.toml`, and put the framework jar in your `libs/` folder if you call
the Java API. Data-only addons need none of that (see docs/ADDON_GUIDE.md).
# cardbound
