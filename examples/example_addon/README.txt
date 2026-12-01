A complete example addon. Copy the folders you need into your own mod's src/main/resources (rename "mymod").

DATA ONLY (no code, no dependency needed):
  data/mymod/cardbound/cards/example_cards.json           card stats + abilities
      ice_golem: cost 3, 2/2 + Frost Nova (2 points)  -> 2 + 2 + 2 = 6 = 2 x cost
      snow_sprite: cost 1, 0/1 + Rally (1 point)       -> 0 + 1 + 1 = 2 = 2 x cost
      plain_yeti: cost 2, 3/2, no ability (a Brute: 4 + 1 = 5)
  data/mymod/cardbound/abilities/frost_nova.json          an ability built from the ready-made effects
  assets/mymod/cardbound/card_backs/frost_set.json        a card back
  data/mymod/cardbound/locations/mushroom_cavern.json     a battle location: its RULES (heal 1 per battle, revealed cards -1 attack)
  assets/mymod/cardbound/locations/mushroom_cavern.json   the same location's LOOKS (purple sky, mycelium ground, pink spores)

JAVA (only for what data cannot say; needs the framework jar in libs/ and a dependency in mods.toml):
  java/com/example/mymod/MyMod.java    "Thunder Peak": a location with custom rules, a hand-drawn background,
                                       and a golden card back for foil cards.

Docs: docs/ADDON_GUIDE.md (start here), DATA_GUIDE.md, LOCATIONS.md, API.md, ARENA.md.
