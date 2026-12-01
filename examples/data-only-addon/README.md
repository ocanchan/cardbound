# Data-only addon (example)

A card set made of two folders and no Java:

* `datapack/` : the definitions (put it in the world's `datapacks/` folder, or on a dedicated server in `world/datapacks/`). Four cards (three units and a location, set `mypack`) and a recipe for the set's binder.
* `resourcepack/` : the art. On a server, zip it, host the zip, and set `resource-pack`, `resource-pack-sha1` and `require-resource-pack` in `server.properties`. In single player, put the folder in `resourcepacks/` and enable it.

Players need only Cardbound (and Player Animator). Try it:

```
/cardbound defs                    (shows: mypack: 3 units, 1 locations)
/cardbound give mypack:ember_drake
/cardbound give mypack:magma_vent
/cardbound givepack mypack         (a booster of the set; opening it gives the cards above)
/cardbound givebinder mypack       (a binder that takes only mypack cards; also craftable: a Binder + an Amethyst Shard)
```
Full format: `docs/CARD_DEFINITIONS.md`.
