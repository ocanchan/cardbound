# Cardbound: data guide

The framework lets any addon (Buddycards add-ons included) give its cards a **cost, attack, health and abilities**, and its sets a
**card back**, with plain JSON files. No code is needed. The game modes that use the framework (today: *Cardbound Showdown*) read these files. Your addon does not have to depend on the framework: if it is not installed, the
files are just ignored.

## 1. Where the files go

| What | Path inside your mod's jar | Loaded from | One file is |
|---|---|---|---|
| Abilities | `data/<yourmod>/cardbound/abilities/<name>.json` | data packs | one ability, id `yourmod:<name>` |
| Card profiles | `data/<yourmod>/cardbound/cards/<name>.json` | data packs | one card **or** a bulk file |
| Card backs | `assets/<yourmod>/cardbound/card_backs/<name>.json` | resource packs | one design |
| Locations (rules) | `data/<yourmod>/cardbound/locations/<name>.json` | data packs | one battle location (see LOCATIONS.md) |
| Locations (looks) | `assets/<yourmod>/cardbound/locations/<name>.json` | resource packs | its background (see LOCATIONS.md) |

Because abilities and cards are *data packs*, a server owner can add or override them with a data pack, and
`/reload` picks changes up. The framework syncs them to every client automatically. Card backs are resource
pack assets, so a resource pack can restyle them.

## 2. Card profiles

**Single card:** the file name is the item id. `data/buddycards/cardbound/cards/buddycard_base1.json` is the
profile of `buddycards:buddycard_base1`.

```json
{ "cost": 2, "attack": 2, "health": 1, "abilities": ["cardbound:rally"] }
```

**Bulk file** (many cards, any file name). Each entry is an object like the one above, or the short form
`[cost, attack, health, ["ability ids"]]`:

```json
{ "cards": {
    "mymod:card_a": { "cost": 1, "attack": 1, "health": 1 },
    "mymod:card_b": [3, 2, 4, ["cardbound:shield", "mymod:frost_nova"]]
} }
```

Ability ids without a namespace mean `cardbound:`. A card with no profile gets a plain stat line worked out
from its Buddycards cost and power, and no abilities.

### The budget (please follow it, it is what keeps duels fair)
- **Cost is 1 to 5** for normal cards (energy is *turn + 2*, so 3 to 7 over a match).
- **A plain card has `attack + health = 2 x cost`.** Cost 1 is 1/1, cost 3 can be 3/3, 4/2 or 2/4.
- **Abilities cost points** (each ability's `price`). `attack + health + (sum of prices) = 2 x cost`.
  A cost-1 card with a 1-point ability is 0/1.
- **Keep the sum of ability prices at or below the card's cost.**
- **No ability?** The card may be a *Brute*: add `+1, +1, +2, +2, +3` stat points at cost 1..5.
- **Rarity, foil and grade never add stats.** Rarity only decides how rich the ability can be.
- Health is at least 1. Attack may be 0.

Run **`/cardbound validate`** (operators) after loading your data. It reports unknown items, unknown
abilities and profiles that are over or under budget.

## 3. Abilities

```json
{
  "name": "Frost Nova",
  "tag": "FRN",
  "description": "On reveal: all enemies here get -1 attack.",
  "timing": "reveal",
  "price": 2,
  "effects": [ { "action": "buff", "target": "all_enemies_here", "attack": -1 } ]
}
```

| Field | Meaning |
|---|---|
| `name` | Shown in tooltips. |
| `tag` | 3 letters shown on the card on the board. |
| `description` | One short sentence for the tooltip. |
| `timing` | `reveal`, `battle`, `defeat`, `aftermath` or `passive` (see below). |
| `when` | Battle abilities only: `attack`, `hit` or `before_attack`. |
| `passive` | Passive abilities only: an engine keyword (below). |
| `value` | Passive abilities only: a number for the keyword (e.g. Contain's limit). |
| `price` | Stat points it costs from the card's budget. |
| `effects` | What it does, in order (not used by passives). |

### Timings (the Arena's turn order)
1. **Deploy** (hidden): players spend energy on cards.
2. **Reveal**: new cards flip. *Reveal* abilities fire, all together.
3. **Battle**: every living card attacks (*Swift* cards first). All hits of a step land together, then *Battle*
   effects apply together.
   - `when: "before_attack"`: changes the attack (`attack_bonus`).
   - `when: "attack"`: after it hurts something. `other` = the unit it hurt.
   - `when: "hit"`: after it is hurt. `other` = the attacker.
4. **Defeat**: units at 0 health are defeated and their *Defeat* abilities fire, in waves (max 3).
   `other` = whoever defeated it.
5. **Aftermath**: burn and poison tick, then *Aftermath* abilities fire for every living unit.

Every step is **simultaneous**: targets are chosen before anything changes.

### Effect actions
| `action` | Fields | Does |
|---|---|---|
| `buff` | `attack`, `health` | Changes attack (never below 0) and health + max health. |
| `damage` | `amount` | Deals damage. |
| `heal` | `amount` | Heals up to max health. `amount` may be `"damage_dealt"`. |
| `status` | `status`, `turns` | `burn` (1 damage a turn), `poison` (1 a turn, permanent), `stun` (skips its next attack), `shield` (ignores the next hit). |
| `shift` | none | Moves the unit to the location where its side is most behind. |
| `revive` | `health` | Defeat only: comes back once with that health. |
| `attack_bonus` | `amount`, `if` | Battle `before_attack` only: extra attack. |
| `yourmod:something` | anything | A custom action registered from Java (see API.md). |

### Targets (`"target"`)
`self`, `adjacent_allies`, `allies_here`, `other_allies_here`, `strongest_enemy_here`, `weakest_enemy_here`,
`all_enemies_here`, `weakest_enemy_anywhere`, `hit_target` (when `attack`), `attacker` (when `hit`), `killer` (Defeat).
Custom targets: `"yourmod:name"` registered from Java.

### Conditions (`"if"`)
`target_has_more_health` (for `attack_bonus`). Custom: `"yourmod:name"`.

### Passive keywords
| `passive` | Does |
|---|---|
| `shield` | Starts with a shield. |
| `taunt` | Enemies at this location must target it. |
| `swift` | Attacks in the first step; whatever it defeats never hits back. |
| `contain` | While alive, each side can have only `value` (default 2) units at this location. |
| `mount` | Another card may be dropped onto it to combine (one rider; a Mount cannot ride). |
| `snipe` | If no enemy is at its location, it hits the weakest enemy at another location. |

### Shipped abilities you can use right now (id `cardbound:<name>`)
`rally 1` `sap 1` `shift 1` `thorns 1` `rage 1` `lifesteal 1` `stun 1` `ignite 1` `last_gift 1` `revenge 1`
`regenerate 1` `last_stand 2` `growth 2` `shield 2` `swift 2` `contain 2` `snipe 3` `taunt 0` `venom 0` `mount 0`
(number = price in stat points).

### Pricing your own ability
Compare it to a shipped one. Roughly: a small +1/-1 effect is 1 point, something that changes who dies (Shield,
Swift, Last Stand, Growth) is 2, something that breaks a rule (Snipe) is 3. Simulations showed Taunt and Venom are weak (0 points) and Shield and Snipe slightly strong, so judge by how it plays, not by the label. If you can, test in a few duels.

## 4. Card backs

```json
{
  "priority": 0,
  "match": {
    "sets": ["nether"],
    "set_prefixes": [],
    "items": [],
    "item_prefixes": ["buddycards:buddycard_nether"]
  },
  "outline": "#3A0F0F",
  "rim": "#9A221C",
  "field": "#5E1511",
  "panel": "#7A1D18",
  "emblem": "#FFA030",
  "emblem_texture": "yourmod:textures/item/some_icon.png"
}
```

- Colours are `#RRGGBB`. `panel` is optional (a mix of `field` and `rim`). `emblem_texture` is optional: a 16x16
  image drawn in the middle instead of the diamond (it may live in another mod; if it is missing the diamond is used).
- **Matching** looks at the card's set name and item id. Most specific wins: exact `items`, then `item_prefixes`,
  then exact `sets`, then `set_prefixes`. `priority` beats specificity, so a resource pack can override any design
  with a higher `priority`.
- **No design?** The set still gets its own colour, derived from the set's name, so it never looks like the base set.
- **A picture instead of colours:** give `"texture": "yourmod:textures/gui/cardback.png"` (any size; the card is 2:3, e.g. 64x96 or
  128x192) and the picture is stretched over the whole card. If you also give colours they are the fallback when the picture is missing.
- **From Java** you can pick or draw a back in code (for example depending on foil): `CardBacks.register(id, priority, provider)`,
  see API.md. A provider with the same priority as a JSON design wins.

## 5. Checklist
1. Item ids in `cards` really exist (`/cardbound validate`).
2. Budget: `attack + health + prices = 2 x cost`.
3. Ability ids spelled right (unknown ids are ignored).
4. `/reload` after changing data packs; resource packs reload with F3+T.
5. Do not copy shipped ability files with the same names: reuse them by id instead.
6. Locations: rules and looks use the same file name; see LOCATIONS.md.
