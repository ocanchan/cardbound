# Cardbound Showdown (part of Cardbound)

Showdown is the default duel game mode. Since Cardbound 2.0 it is **part of Cardbound** (it used to be the separate mod `cardboundshowdown`): one jar, one version. `/duel version`, `/duel changelog` and `/cardbound version` all show Cardbound's version, and `CHANGELOG.md` has the Showdown history. Client and server must run the same version (the network protocol is checked at login).
Needs **Player Animator** (`playeranimator`) on the server and every client (table poses). **Buddycards is optional.**

## What is where
* **Showdown** (`com.cardbound.showdown.*`): the default duel ([SHOWDOWN.md](SHOWDOWN.md)), duels on playmats (who sits where, reading the Deck Box, starting and finishing a duel), the table view and the practice bot.
* **The rest of Cardbound**: collection and presentation (Deck Box, slabs, binders, displays, card backs, foil), the pack opening animation, card providers, and the advanced Arena (energy, costs, abilities, locations).

## How to start a duel
You need a **Deck Box with exactly 16 cards and all 5 location slots filled with different location cards** (get an empty one from the creative tab or `/duel deckbox` as an op, fill it in its screen) and every card must have a Showdown profile (Neutral if nobody classified it; `/duel card` shows one).
* **Alone, to try it: hold the Deck Box and run `/duel bot`.** You play a practice match against a bot that uses a shuffled copy of your deck.
* **Two players on a playmat:** both hold their full Deck Box. Player 1 right-clicks a playmat (`cardbound:playmat`, or a Buddycards playmat) to sit down; player 2 right-clicks the **same** playmat to start. Within about 8 blocks, within 60 seconds. Right-click again to stand up.
* **Two players by command:** `/duel challenge <player>`, the other runs `/duel accept` (both holding a full Deck Box).
If nothing happens, the action bar says why (deck not full, a card that can't be used, a slab in the box, Showdown missing on a client).

## Cardbound Showdown in one minute
16-card deck plus 5 location cards, 5-card hand, each round both players secretly pick 2 cards (two clashes, 1 VP each), up to 5 rounds (round 5 is the Death Pit, 2 VP per clash), first to 5 VP wins or most VP after round 5. Every card has **Power 1-10** and **one of seven types**.
`Machine > Beast > Mythic > Warrior > Phantom > Arcana > Machine`: advantage x2, disadvantage x0.5, anything else x1; Neutral is always x1.
Grade, foil and rarity never change Power or type. The server decides everything; **no cards are ever lost, gained or moved.**
Any card mod can join with a data file or a small provider: see [SHOWDOWN.md](SHOWDOWN.md). `/duel rules`, `/duel card`.
**The 117 Buddycards have provisional types (placeholders): edit `data/cardboundshowdown/cardbound/showdown/buddycards_starter.json`.**

## Features
* **Pack opening animation** is part of the Cardbound framework (not this addon).
* **Duels with your Deck Box on the playmat**: hold a **full** framework **Deck Box** (or a Buddycards **Deckbox**, if Buddycards is installed) (all 16 slots filled) and right-click a
  playmat to sit down; a second player does the same on that playmat to start (right-click again to leave; seats expire after 60s; both must stay within
  ~8 blocks). The server reads the Deck Box contents itself. `/duel challenge <player>` still works as a fallback (also needs a held Deck Box);
  delete `DuelCommand.java` for playmat-only.
* `/duel bot` (practice), `/duel version`, `/duel changelog`, `/duel rules`, `/duel card`, `/duel deckbox` (op).

## Build
See the Build section of the main [README](../README.md): Showdown is built with the rest of Cardbound (`./gradlew build`), and `./gradlew coreTests` runs the Showdown rules tests (plain Java, no Minecraft needed).

## Card data
* **Showdown** profiles (type, Power): `data/cardboundshowdown/cardbound/showdown/buddycards_starter.json` (provisional, see above) and any `data/<mod>/cardbound/showdown/*.json`.

## Notes / untested
The rules core is tested (`./gradlew coreTests`). Everything that touches Minecraft was written without being able to compile or run it. Expect to fix small build errors.
