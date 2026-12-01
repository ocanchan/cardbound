# Cardbound: Java API

Data covers most abilities. When you need something it cannot say, register your own **action**, **target** or
**condition** in your mod's constructor (the framework must be installed; add it to `mods.toml` as a dependency
and put its jar in your `libs/` folder to compile).

```java
import com.cardbound.Cardbound;

public MyMod() {
    Cardbound.registerAction(new ResourceLocation("mymod", "chill"), ctx -> {
        for (Unit u : ctx.targets()) { u.addAttack(-ctx.intParam("amount", 1)); u.setStatus("mymod:chilled", 2); }
    });
    Cardbound.registerTarget(new ResourceLocation("mymod", "lowest_attack_enemy_here"), ctx -> {
        Unit best = null;
        for (Unit u : ctx.unitsAt(ctx.source().location(), 1 - ctx.source().side()))
            if (best == null || u.attack() < best.attack()) best = u;
        return best == null ? List.of() : List.of(best);
    });
    Cardbound.registerCondition(new ResourceLocation("mymod", "target_is_burning"),
            ctx -> ctx.other() != null && ctx.other().hasStatus("burn"));
}
```

Then use them from data like any built-in:

```json
{ "name": "Chill", "tag": "CHL", "timing": "reveal", "price": 1,
  "description": "On reveal: the weakest enemy here gets -2 attack.",
  "effects": [ { "action": "mymod:chill", "target": "mymod:lowest_attack_enemy_here", "amount": 2 } ] }
```

## What you get
- `EffectContext`: `source()`, `targets()`, `other()`, `dealt()`, `params()` (the effect's own JSON), `intParam`,
  `stringParam`, `unitsAt(location, side)`, `locationCount()`.
- `Unit`: `side()`, `location()`, `slot()`, `attack()`, `health()`, `maxHealth()`, `alive()`, `card()`, `addAttack`,
  `addHealth` (buff: raises max health too), `damage(amount, cause)`, `heal`, `hasStatus`, `statusTurns`,
  `setStatus`, `hasPassive`, `hasAbility`.
- Custom statuses (any id you like) are tracked for you and count down each Aftermath.

## Rules for handlers
- **Server side only**, called by the game mode while it resolves a step. Never keep a `Unit` between calls.
- **Deterministic.** No `Random`, no clock: both players must see the same result.
- **Change units only through `Unit` methods.** The game mode handles defeats, ordering and animation.
- **Be quick and never throw.** An exception skips your effect.
- An unknown custom action/target/condition id is ignored by the game mode (the ability still shows in tooltips).

## Card backs from Java
Data covers colours and pictures (DATA_GUIDE.md section 4). In Java you can pick or draw a back in code. Register from `FMLClientSetupEvent`
inside `enqueueWork` (client classes must not load on a dedicated server):

```java
CardBacks.register(new ResourceLocation("mymod", "gold_foil"), 10, card ->
        CardMeta.foil(card) > 0 ? new GoldFoilBack() : null);        // null = "not mine", the other designs are considered

final class GoldFoilBack implements CardBackStyle {
    @Override
    public void draw(GuiGraphics gg, float time) {                          // the pose is a 32 x 48 grid centred on the card: x -16..16, y -24..24
        gg.fill(-16, -24, 16, 24, 0xFF5A4300);
        gg.fill(-14, -22, 14, 22, 0xFFE8B923);
    }
}
```
`CardBacks.register(id, priority, provider)` / `unregister(id)`; priority uses the same scale as the JSON designs (default 0), a provider beats a JSON
design of the same priority. `CardBacks.setNameOf(stack)` gives the card's set name in lower case. A provider that throws is logged once and skipped.

## Battle locations from Java
Custom location rules (`LocationAbility`), a hand-drawn background (`LocationScene`) and the registries are in LOCATIONS.md.

## Running matches (game modes)
`ArenaService.start(server, playerA, deckA, playerB, deckB, listener)` starts a match, see ARENA.md.

## Who runs abilities?
The framework describes abilities and **runs them in its Arena** (`com.cardbound.arena`) with the turn order in DATA_GUIDE.md and ARENA.md; it calls your
handlers for custom ids. Another game mode can read the same data (`FrameworkData`, `CardProfiles.profile(stack)`) and decide its own rules.
