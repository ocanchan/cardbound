# Cardbound Showdown (rules v0.5)

Showdown is part of Cardbound since 2.0; setup and commands are in [SHOWDOWN_OVERVIEW.md](SHOWDOWN_OVERVIEW.md).

Source of truth: `CARDBOUND_SHOWDOWN_RULES_v0_5.md`. The engine is `core/ShowdownMatch` (pure Java, no Minecraft); `./gradlew coreTests` runs its tests.

## Starting a duel
Hold a full Deck Box (16 cards). `/duel bot` plays a practice match alone against a bot (random picks, a shuffled copy of your deck). For two players:
both hold a full Deck Box, one right-clicks a playmat to sit, the other right-clicks the same playmat to start; or `/duel challenge <player>` + `/duel accept`.

## Match
- Main deck: exactly 16 cards (a full Deck Box). Location deck: the 5 different location cards in the Deck Box's location slots (the match does not start until all 5 are in; a Buddycards Deckbox gets 5 random Cardbound locations).
- Opening hand: 5 cards. Rounds 2-5 start with a 2-card draw. Round 1 has no draw.
- Round: reveal location -> both players secretly pick 2 hand cards (Slot 1, Slot 2) -> Slot 1 vs Slot 1 and Slot 2 vs Slot 2 resolve independently.
- Clash: base Power (the copy's hidden strength tier, 1-5), classification matchup (x2 / x1 / x0.5), then the location's Power change, exact comparison. Higher wins the location's VP (1, or 2 at Death Pit). Equal = no VP.
- Played cards go to the bottom of their owner's deck (never lost, never destroyed).
- Locations: rounds 1 and 3 from A's deck, 2 and 4 from B's, each random and unused; round 5 is Death Pit.
- End: after a fully resolved round, a player with 5+ VP wins; after round 5 the higher VP wins; equal VP is a draw.

## Types
Machine > Beast > Mythic > Warrior > Phantom > Arcana > Machine. Neutral has no advantage or disadvantage. Power is each copy's hidden strength tier: fragile 1, weak 2, standard 3, strong 4, super 5, rolled when the card is pulled from a pack and never shown to players. Grade, foil, rarity and slab status never matter.

## Locations (data packs)
`data/<mod>/cardbound/showdown_locations/<name>.json`, where `<mod>:<name>` is the item id of the location card (a location card without a file can't be used):
```json
{ "name": "Iron Foundry", "description": "Machine cards get +1 Power this round.",
  "effect": { "kind": "type_modifier", "type": "machine", "power": 2 } }
```
Effect kinds: `type_modifier` (type, power; negative = penalty), `cycle_disabled`, `none`.

## Provisional (rules section 12 undecided)
Timeout (first 2 cards), forfeit/disconnect handling, negative final Power (not clamped), deck-return order (Slot 1 then Slot 2).

## Playing on the table

With two Cardbound playmat halves facing each other (directly adjacent, face to face, no gap), each player right-clicks their own half holding a full Deck Box; when both have, the Showdown starts on the table. Slot 1 faces Slot 1: your Slot 1 is your left play slot, your opponent's is on their right.

- **Hand:** a fan of cards at the bottom of the screen; the circle above each card shows its type colour (strength is hidden). Scroll to choose.
- **Lineup:** right-click Slot 1 or Slot 2 to lay the chosen card face down (a card already there goes back to your hand), left-click a slot to take it back, `R` locks both in (locked is final, as in the lineup screen). The opponent's two cards appear face down when they lock in.
- **Round:** all four cards flip together; the location is shown over the seam; clash 1 then clash 2 show matchup and location modifier over the cards (no strength or scores), then the winner and the VP; the cards go to the bottom of their decks.
- **Leaving:** walking away from the table cancels the duel as before. A Forfeit key (unbound by default) forfeits when pressed twice.
- **Practice:** `/duel bot` uses a playmat half within 4 blocks as the table.

The server decides everything; the table only draws what the existing packets say. `ClientHooks` routes `ShowdownRoundOpenPacket`, `ShowdownStatusPacket`, `ShowdownRoundResultPacket` and `ShowdownClosePacket` to `TableClient` while a player is bound to a table, and to the old screens otherwise.
