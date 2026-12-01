package com.cardbound.arena.location;

import com.cardbound.arena.ArenaMatch.Fighter;

import java.util.List;

/**
 * What a {@link LocationAbility} can see and do. PUBLIC API.
 * One context belongs to ONE location of ONE match, for the duration of one hook call; do not keep it.
 */
public interface LocationContext {
    /** Index of this location on the board (0 = left ... 2 = right). */
    int location();

    /** The turn that is being played (1-based). */
    int turn();

    /** The combat round that is being fought (1-based, equals the turn). */
    int round();

    /**
     * The living, revealed cards of one player at this location, ordered by slot. {@code side} is 0 or 1 (the two players).
     * A fresh list each call, safe to loop over while healing/hurting.
     */
    List<Fighter> fighters(int side);

    /**
     * Heals a card by up to {@code amount} (never above its max HP). Shown to the players as a green "+N" on the card.
     * Ignored for dead cards, cards at full HP and amounts of 0 or less.
     * Only animated from {@code afterAttacks} / {@code afterDefeats}; in {@code onReveal} the change still happens but is not animated.
     */
    void heal(Fighter card, int amount);

    /**
     * Hurts a card by {@code amount}. Shown as an orange "-N" on the card. A card that reaches 0 HP is defeated and moved to its
     * owner's graveyard: in {@code afterAttacks} together with the other defeats of the round (and then shows up in {@code afterDefeats});
     * in {@code afterDefeats} right after that hook returns ({@code afterDefeats} is not called again for those cards).
     * Ignored for dead cards and amounts of 0 or less. Only animated from {@code afterAttacks} / {@code afterDefeats}.
     */
    void hurt(Fighter card, int amount);
}
