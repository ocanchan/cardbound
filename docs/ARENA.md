# The Arena: rules, and how a game mode starts a match

The Arena is Cardbound's 3-location card battle (Marvel Snap style). It lives in `com.cardbound.arena`.
A **game mode** (like *Cardbound Showdown*) decides who plays with which deck and where, calls one method, and gets told how
it ended. The Arena does everything else: the rules, the timers, the network, the screens.

## 1. Starting a match (for game modes)

```java
import com.cardbound.arena.ArenaListener;
import com.cardbound.arena.ArenaMatch;
import com.cardbound.arena.ArenaService;

boolean started = ArenaService.start(server, playerA, deckA, playerB, deckB, new ArenaListener() {
    @Override
    public void onFinished(MinecraftServer server, ServerPlayer a, ServerPlayer b, ArenaMatch match) {
        int outcome = match.result.outcomeA();          // 1 = A won, -1 = B won, 0 = draw
        // give rewards, play fireworks, ...
    }

    @Override
    public void onCancelled(MinecraftServer server, ServerPlayer a, ServerPlayer b, String reason) {
        // forfeit, a player logged out, or you called ArenaService.cancel(...)
    }
});
```

* `deckA` / `deckB` are plain `List<ItemStack>` of cards (any `CardProvider`). **Read them from wherever you like** (a Deckbox, a datapack,
  a fixed list). The Arena never moves, consumes or changes the real items. It shuffles the deck itself and deals the hand.
* `start` returns `false` (and does nothing) if a player is already in a match or a deck is empty. Opens the arena screen on both clients.
* `ArenaService.inMatch(uuid)` and `ArenaService.cancel(server, uuid, reason)` let you stop a match yourself (for example when the
  players walk away from the table). The listener's `onCancelled` is called, both players are told `reason`.
* Both players need the framework installed (it is a mandatory mod for both sides, so they do).
* A card that has no profile in the data (other addons, the holiday set) still plays: a plain 2 x cost stat line and no abilities.

## 2. The rules

### Decks, hand, draw, graveyard
* A deck is shuffled by the match. Each player starts with **7 cards** (`ArenaMatch.START_HAND`) and draws **1** after every turn
  (`DRAW_PER_TURN`), but never holds more than **7 unplayed** cards (`MAX_HAND`).
* A defeated card goes to its owner's **graveyard** (a pile on screen: hover it for the list) and its slot is free again.
  If it was carrying a Mount rider, the rider goes too. Cards never come back, except through abilities that revive.

### Energy and cost
Energy of turn `t` is `t + 2` (3 to 7 over the 5 turns, `ENERGY_BONUS`). Every card has a **cost**; you may play as many cards as
you can afford in one turn. Unspent energy is lost. Card stats and costs come from data files (DATA_GUIDE.md).

### The turn: Deploy, Reveal, Battle, Defeat, Aftermath
Each step is **simultaneous**: targets are chosen before anything changes.

| Step | What happens |
|---|---|
| **Deploy** (hidden) | Both players secretly put cards onto locations (drag a card, or click it and then a zone) and press End Turn. The opponent sees nothing, not even where. Click a card you played this turn to take it back. Dropping a card onto your own revealed **Mount** makes it that Mount's rider. 45 seconds per turn (`ArenaService.TURN_TICKS`). |
| **Reveal** | New cards flip. Location `onReveal` hooks run, then **Reveal** abilities fire together. Riders merge into their Mount. |
| **Battle** | Every living card attacks one enemy card at its location (**Swift** cards first, then everyone else). Default target: the enemy in the same slot position, else the first one; a **Taunt** must be hit; a location can choose targets and change damage; a card with nothing to hit **Snipes** the weakest enemy elsewhere. All hits of a step land together, then **Battle** effects (heal, thorns, ...) apply together. Then each location's `afterAttacks` runs. |
| **Defeat** | Units at 0 health are defeated and their **Defeat** abilities fire, in waves (at most 3, `MAX_WAVES`). Then each location's `afterDefeats` runs and anything it killed is defeated too. |
| **Aftermath** | Burn and poison tick (a unit killed by them is defeated), then **Aftermath** abilities fire for every living unit. |
| **End of turn** | Defeated cards go to the graveyard, both players draw, the next turn starts. |

A hit that does nothing (a Shield, or damage reduced to 0) shows **BLOCKED** on the card.

### Mount, Contain, Snipe, Taunt (passive keywords)
* **Mount:** a Mount can carry one rider. Drag a card onto your revealed Mount: at Reveal the rider's attack and health are added to the Mount.
  A Mount can never be a rider. Click the Mount again before ending the turn to take the rider back.
* **Contain:** while it lives, each side may have at most `value` units (default 2) at that location.
* **Snipe:** when nothing is in front of it, it hits the weakest enemy at another location.
* **Taunt:** enemies at this location must target it (it beats a location's targeting rule).
The others (Swift, Shield, Venom, Ignite, ...) are in DATA_GUIDE.md.

### Locations
Every match draws 3 different locations; each can have one **ability** (heal every card, only 2 slots, enemies hit the highest HP, ...).
Addons add their own. See LOCATIONS.md.

### Winning
After the 5th turn each location is held by the side with more **HP left standing** there. Most locations wins; tie: most total HP left;
still tied: a draw.

## 3. What the player sees
* **Header:** the phase tabs (Deploy, Reveal, Battle), the turn, the timer, and the hint line with your **energy**.
* **Hand:** cards fan along the bottom with a **cost badge**, attack and health pill; hover for the full tooltip with the ability texts.
* **Board:** each card shows its attack/health pill and small **ability tags**; statuses show as badges. After every reveal the battle plays out:
  cards lunge at their targets, damage numbers pop, heals and burns float up, defeated cards fall into the graveyard pile. Click to skip.
* **Piles:** the deck (right) and graveyard (left), yours at the bottom and the enemy's at the top.

## 4. Tuning
The numbers are constants in `ArenaMatch` (`TURNS`, `START_HAND`, `DRAW_PER_TURN`, `MAX_HAND`, `ENERGY_BONUS`, `MAX_WAVES`, `SLOTS`)
and `ArenaService.TURN_TICKS`. Card stats and abilities are DATA (DATA_GUIDE.md); locations are data or Java (LOCATIONS.md).

## 5. For the curious: networking
The server is the only authority. A client only sends `ArenaActionPacket` (deploy, retract, end turn, forfeit); every one is validated.
The server sends each player their own `ArenaSyncPacket`, which never contains the opponent's unrevealed cards. After each turn the packet carries
the list of hits and defeats plus the board AFTER the turn, and a round counter, so the client plays each round exactly once.
Both packets travel on the framework's own channel; a game mode adds no packets for the Arena.
