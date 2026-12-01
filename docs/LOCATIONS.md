# Battle locations: how to add your own

Every arena match draws **3 locations** from a pool. A location has a **name**, a **description**, one **ability** (its rules) and a **scene** (its background).
This addon registers six (Overworld, Cave, Nether, The End, Ancient City, Ocean) the same way your addon does. Read [ADDON_GUIDE.md](ADDON_GUIDE.md) first for setup, and [ARENA.md](ARENA.md) for the turn order.

A location is identified by an id like `yourmod:mushroom_cavern`. The same id ties together its three parts:

```
data/yourmod/cardbound/locations/mushroom_cavern.json     rules + texts   (server, data pack)
assets/yourmod/cardbound/locations/mushroom_cavern.json   background      (client, resource pack)
Java: Locations.register(...) / LocationScenes.register(...)   (instead of / on top of the files)
```

You can provide just the rules (the location then uses a built-in background or a generated one), just a background for an existing location, or both.

---

## 1. Rules + texts: the data pack file

`data/<namespace>/cardbound/locations/<name>.json`, reloaded with `/reload`. The id is `<namespace>:<name>`.

```json
{
  "name": "Mushroom Cavern",
  "description": "Glowing spores drift through a damp cavern.",
  "weight": 1,
  "scene_like": "cave",
  "ability": {
    "name": "Spore Bloom",
    "text": "optional, written for you if you leave it out",
    "effects": [
      { "type": "heal_all", "amount": 1 },
      { "type": "attack_on_reveal", "amount": -1 }
    ]
  }
}
```

| field | | meaning |
|---|---|---|
| `name` | required | shown on the sign (max 48 characters) |
| `description` | optional | flavour line in the tooltip (max 96) |
| `weight` | optional, default 1 | how likely it is drawn; `2` = twice as likely, `0` = never (disables a location with this id) |
| `scene_like` | optional | built-in background for players who do not have your scene: `overworld`, `cave`, `nether`, `end`, `ancient_city`, `ocean` (default: a generated gradient) |
| `ability` | optional | no `ability` = a plain location |
| `ability.name` | optional | the short title shown on the sign under the name (default: the location name; max 48) |
| `ability.text` | optional | the rules text in the tooltip (max 160). Left out, it is **generated from the effects** |
| `ability.effects` | required with `ability` | a list of effects, see below. They combine |

### Effects

All effects apply to **both** players' cards at that location. `amount` defaults to 1.

| `type` | extra fields | what it does |
|---|---|---|
| `heal_all` | `amount` | at the end of each battle every living card here heals `amount` HP (not above its max) |
| `hurt_all` | `amount` | at the end of each battle every living card here takes `amount` damage (can defeat cards) |
| `attack_on_reveal` | `amount` (can be negative) | cards revealed here get `amount` attack |
| `hp_on_reveal` | `amount` (can be negative) | cards revealed here get `amount` max HP and HP (never below 1) |
| `damage_change` | `amount` (default -1), `min` (default 0) | every attack here deals `amount` more (negative = less) damage, never below `min` |
| `max_slots` | `count` (1 to 4, default 2) | only `count` card slots per side can be used here; the others are shown as locked |
| `target` | `mode`: `highest_hp`, `lowest_hp` or `front` | attackers hit the enemy with the most / least HP, or all hit the front enemy card, instead of the one in their slot |
| `heal_on_defeat` | `amount` | for each card of a player defeated here, that player's other cards here heal `amount` |
| `hurt_enemies_on_defeat` | `amount` | for each card defeated here, every enemy card of its owner here takes `amount` damage |

The six built-ins in these terms: Overworld = `heal_all 1`; Cave = `max_slots 2`; Nether = `attack_on_reveal 1` + `hurt_all 1`;
The End = `target highest_hp`; Ancient City = `heal_on_defeat 1`; Ocean = `damage_change -1, min 1`.

An invalid file is logged (`Skipping battle location yourmod:x: effects[1]: unknown effect type "explode"`) and skipped.

---

## 2. Background: the scene file

`assets/<namespace>/cardbound/locations/<name>.json` (same id as the location), reloaded with F3+T. Every part is optional, but at least one is needed.
Layers are drawn in this order: sky, glow, ground, particles, vignette. The scene fills the location's lane (a third of the screen wide, full height);
the name sign and the cards are drawn on top, so keep the middle readable.

```json
{
  "sky":       { "top": "#1B1030", "bottom": "#3A1F5C" },
  "glow":      { "color": "#FF88FF", "x": 0.5, "y": 0.25, "radius": 70, "strength": 0.5, "pulse": true },
  "ground":    { "textures": ["minecraft:textures/block/mycelium_top.png", "minecraft:textures/block/dirt.png"], "height": 0.2, "tile": 16, "tint": "#FFFFFF" },
  "particles": { "color": "#FFB0FF", "count": 30, "direction": "up", "speed": 0.25, "size": 2 },
  "vignette":  "#000000"
}
```

| part | fields |
|---|---|
| `sky` | `top`, `bottom`: vertical gradient colours |
| `glow` | `color`, `x` / `y` (0 to 1, position in the lane), `radius` in pixels, `strength` (0 to 1), `pulse` (true = breathes) |
| `ground` | `textures`: one or two **16x16 block textures** (two are mixed randomly per tile); `height`: fraction of the lane height covered (0 to 0.9); `tile`: size of one tile in pixels (default 16); `tint`: optional colour multiplied onto the textures |
| `particles` | `color`, `count` (max 200), `direction` `up` or `down`, `speed`, `size` in pixels (floating, twinkling specks: spores, embers, snow, rain...) |
| `vignette` | a colour: darkens the edges of the lane |

Colours are `#RRGGBB` or `#AARRGGBB`. Textures are normal resource locations (`namespace:textures/...png`), from vanilla, your addon or a resource pack.
Animated textures (like water) show their first frame. A missing texture is simply not drawn.

You can also give an **existing** location (including the built-ins) a new background: a resource pack with `assets/cardbound/cardbound/locations/ocean.json`.

Which background is used: a scene registered in Java, else this JSON file, else the built-in scene named by `scene_like` / `sceneTheme`, else a gradient generated from the id.

---

## 3. Java: custom rules

For anything the effects above cannot express. Register in `FMLCommonSetupEvent` (inside `enqueueWork`):

```java
Locations.register(LocationDef.builder(new ResourceLocation("mymod", "thunder_peak"), "Thunder Peak")
        .description("Storm clouds roll over the summit.")
        .ability("Lightning",                                   // title on the sign
                 "At the end of each battle lightning hits the card with the most HP for 2 damage.",   // tooltip text (null = generated from the building blocks)
                 new LightningStrike())
        .sceneTheme(5)                                          // background for players without your scene (0-5, or -1 = generated)
        .weight(1)
        .build());
```

### `LocationAbility`

Implement only the hooks you need; all have a default. They run inside the turn described in ARENA.md, one location at a time:

| turn step | hook | you can |
|---|---|---|
| Reveal | `onReveal(ctx, card)` | change a freshly flipped card: `card.atk`, `card.hp`, `card.maxHp` (not animated). Runs before the Reveal abilities. |
| Battle | `pickTarget(ctx, attacker, enemies)` | return who `attacker` hits (one of `enemies`, the cards alive at the start of the round, by slot), or `null` for the default. A **Taunt** beats you. |
| Battle | `modifyDamage(ctx, attacker, target, damage)` | return the new damage of that attack (below 0 counts as 0). Runs after attack bonuses and before a Shield. |
| Battle | `afterAttacks(ctx)` | after the whole Battle step: end-of-round effects with `ctx.heal(card, n)` / `ctx.hurt(card, n)`. Cards you hurt to 0 are defeated in the next step. |
| Defeat | cards at 0 HP are defeated, their Defeat abilities fire | |
| Defeat | `afterDefeats(ctx, fallen)` | react to the cards just defeated here (`fallen`, each knows its `side`); cards you `hurt` to 0 here are defeated right after (their Defeat abilities fire; `afterDefeats` is not called again for them) |
| Aftermath | (no hook) | cards that die from burn or poison here are not passed to `afterDefeats` |
| end of turn | defeated cards go to their owner's graveyard | |
| any time | `slots()` | how many of the 4 card slots per side can be used (1 to 4) |

* All attacks of a round are **simultaneous**: who is alive, and the HP used for "most/least HP", is taken at the start of the round. A card that dies this round still lands its own hit.
* **Default target:** the enemy card in the same slot, else the first living enemy.
* `LocationContext` gives you `location()` (0 to 2), `turn()`, `round()`, `fighters(side)` (living revealed cards of side 0 or 1 at this location, by slot), and `heal` / `hurt`.
  `heal` and `hurt` are shown to the players as a green `+N` / orange `-N` on the card, in order, after the attacks. Do not change `card.hp` directly in `afterAttacks`/`afterDefeats`: nothing would be shown.
* `Fighter` (`com.cardbound.arena.ArenaMatch.Fighter`): `atk`, `hp`, `maxHp`, `hpAtRoundStart`, `side` (0 or 1), `loc`, `slot`, `stack` (the card `ItemStack`).
* **Symmetric, deterministic, no exceptions** (see the guide). Exceptions are logged and swallowed.

```java
static final class LightningStrike implements LocationAbility {
    @Override
    public void afterAttacks(LocationContext ctx) {
        Fighter strongest = null;
        for (int side = 0; side < 2; side++)
            for (Fighter f : ctx.fighters(side))
                if (strongest == null || f.hp > strongest.hp) strongest = f;
        if (strongest != null) ctx.hurt(strongest, 2);
    }
}
```

### Building blocks: `Abilities`

The effects of the JSON file are plain Java too, so you can mix them with your own code. `Abilities.all(List.of(a, b, c))` combines abilities (smallest slot limit wins,
the first non-null `pickTarget` wins, damage changes chain, the rest run one after another).

`healAll(n)`, `hurtAll(n)`, `attackOnReveal(n)`, `hpOnReveal(n)`, `damageChange(delta, min)`, `targetHighestHp()`, `targetLowestHp()`, `targetFront()`,
`maxSlots(n)`, `healOnDefeat(n)`, `hurtEnemiesOnDefeat(n)`.

### `Locations`

`register(def)`, `unregister(id)`, `get(id)`, `all()`. A data pack file with the same id replaces a location registered in code; if the file is gone after a `/reload`, the code one is back.

---

## 4. Java: a hand-drawn background

Client only. Register in `FMLClientSetupEvent` (inside `enqueueWork`). A registered scene wins over a JSON scene of the same id.

```java
LocationScenes.register(new ResourceLocation("mymod", "thunder_peak"), (gg, x0, y0, x1, y1, time, seed) -> {
    gg.fillGradient(x0, y0, x1, y1, 0xFF14182B, 0xFF3C4668);            // sky
    if (((long) (time / 6f) + seed) % 23 == 0) gg.fill(x0, y0, x1, y1, 0x30FFFFFF);   // a flash now and then
});
```

`LocationScene.draw(GuiGraphics gg, int x0, int y0, int x1, int y1, float time, long seed)`: draw inside the box (it is clipped for you). It runs **every frame**:
keep it cheap, animate with `time` (ticks with fractions) and take randomness from `seed` (stable per lane) rather than `Math.random()`, or the scene flickers.
If your scene throws, the game logs it once and draws the fallback.

---

## 5. What players see

* The **sign** in the middle of each lane shows the location name and, in small gold text, the ability title.
* **Hovering** the sign shows the description, `Ability: <title>`, the rules text and how much HP each side holds there.
* Slots beyond `slots()` are drawn dark with an `x`; cards cannot be placed there.
* After every reveal the battle plays out: attacks (cards lunge), then your heals and burns, then defeated cards fall into the graveyard.
* At the end of the match each location is held by the side with more HP left standing there; most locations wins.

## 6. Checklist

* [ ] Both players are treated the same.
* [ ] The ability fits in two sentences and under 160 characters.
* [ ] `weight` is sensible (give it `100` while testing, then `1`).
* [ ] The data file is at `data/<ns>/cardbound/locations/`, the scene at `assets/<ns>/cardbound/locations/`, same file name.
* [ ] You tested with `/reload` and F3+T and read the log for `Skipping ...` lines.
* [ ] A dedicated server has your addon (rules); clients have it too if they should see your background.
