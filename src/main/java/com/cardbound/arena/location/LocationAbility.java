package com.cardbound.arena.location;

import com.cardbound.arena.ArenaMatch;
import com.cardbound.arena.ArenaMatch.Fighter;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The rules a location adds to a battle. PUBLIC API, server side. Every method is optional: override only what you need.
 * An ability must be <b>symmetrical</b> (treat both players the same), because both players see and plan around it.
 *
 * <p>Order of one combat round at ONE location (the arena runs the 3 locations one after another):
 * <ol>
 *   <li>{@link #onReveal} for every card that was just flipped (before the fight),</li>
 *   <li>the attacks, simultaneous. For each attacking card: {@link #pickTarget}, then {@link #modifyDamage},</li>
 *   <li>{@link #afterAttacks} (end-of-round effects such as healing or burning),</li>
 *   <li>cards at 0 HP are defeated: removed from the board into their owner's graveyard,</li>
 *   <li>{@link #afterDefeats} with the cards that were just defeated here.</li>
 * </ol>
 * Exceptions thrown by a hook are logged and swallowed, a buggy addon cannot crash the server.
 */
public interface LocationAbility {
    /** How many of the 4 card slots per side can be used here (1 to 4). Slots 0 and 1 are the ones nearest the name sign. */
    default int slots() { return ArenaMatch.SLOTS; }

    /** A card was just revealed here. Change {@code card.atk}, {@code card.hp}, {@code card.maxHp} directly. */
    default void onReveal(LocationContext ctx, Fighter card) {}

    /**
     * Choose who {@code attacker} hits. {@code enemies} = the enemy cards that were alive at the start of the round, ordered by slot
     * (never empty; their {@code hpAtRoundStart} is the HP at the start of the round). Return one of them, or {@code null}
     * for the default (the enemy in the same slot, else the first one).
     */
    default @Nullable Fighter pickTarget(LocationContext ctx, Fighter attacker, List<Fighter> enemies) { return null; }

    /** Change the damage of one attack. Return the new damage (below 0 is treated as 0). */
    default int modifyDamage(LocationContext ctx, Fighter attacker, Fighter target, int damage) { return damage; }

    /** After all attacks, before defeats: heal or hurt cards with {@link LocationContext#heal} / {@link LocationContext#hurt}. */
    default void afterAttacks(LocationContext ctx) {}

    /** After the defeated cards left the board. {@code fallen} = the cards that were just defeated here (each knows its {@code side}). */
    default void afterDefeats(LocationContext ctx, List<Fighter> fallen) {}
}
