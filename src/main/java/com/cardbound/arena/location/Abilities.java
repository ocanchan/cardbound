package com.cardbound.arena.location;

import com.cardbound.arena.ArenaMatch;
import com.cardbound.arena.ArenaMatch.Fighter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Ready-made building blocks for {@link LocationAbility}. PUBLIC API.
 * They are exactly what the JSON "effects" of a data pack location create (see LOCATIONS.md), and what the built-in locations use.
 * Combine several with {@link #all}.
 */
public final class Abilities {
    private Abilities() {}

    /** Implemented by the building blocks so {@link #describe} can write the rules text for you. */
    interface Described { String describe(); }

    /** A rules text for an ability made of the building blocks here ("" if it is custom code). */
    public static String describe(LocationAbility ability) {
        return ability instanceof Described d ? d.describe() : "";
    }

    private static String hp(int n) { return n + " HP"; }

    /** At the end of each battle every living card here heals {@code amount} HP. */
    public static LocationAbility healAll(int amount) {
        return new Described2() {
            @Override public void afterAttacks(LocationContext c) { for (int s = 0; s < 2; s++) for (Fighter f : c.fighters(s)) c.heal(f, amount); }
            @Override public String describe() { return "At the end of each battle, every card here heals " + hp(amount) + "."; }
        };
    }

    /** At the end of each battle every living card here takes {@code amount} damage (can defeat cards). */
    public static LocationAbility hurtAll(int amount) {
        return new Described2() {
            @Override public void afterAttacks(LocationContext c) { for (int s = 0; s < 2; s++) for (Fighter f : c.fighters(s)) c.hurt(f, amount); }
            @Override public String describe() { return "Every card here takes " + amount + " damage at the end of each battle."; }
        };
    }

    /** Cards revealed here get {@code amount} attack (negative = weaker). */
    public static LocationAbility attackOnReveal(int amount) {
        return new Described2() {
            @Override public void onReveal(LocationContext c, Fighter f) { f.atk = Math.max(0, f.atk + amount); }
            @Override public String describe() { return "Cards revealed here get " + signed(amount) + " attack."; }
        };
    }

    /** Cards revealed here get {@code amount} max HP and HP (negative = frailer, never below 1). */
    public static LocationAbility hpOnReveal(int amount) {
        return new Described2() {
            @Override public void onReveal(LocationContext c, Fighter f) {
                f.maxHp = Math.max(1, f.maxHp + amount);
                f.hp = Math.max(1, f.hp + amount);
            }
            @Override public String describe() { return "Cards revealed here get " + signed(amount) + " HP."; }
        };
    }

    /** Every attack here deals {@code delta} more (negative = less) damage, but never below {@code min}. */
    public static LocationAbility damageChange(int delta, int min) {
        return new Described2() {
            @Override public int modifyDamage(LocationContext c, Fighter a, Fighter t, int dmg) { return Math.max(min, dmg + delta); }
            @Override public String describe() {
                return delta < 0 ? "Attacks here deal " + (-delta) + " less damage" + (min > 0 ? " (minimum " + min + ")." : ".")
                                 : "Attacks here deal " + delta + " more damage.";
            }
        };
    }

    /** Attackers here hit the enemy with the most HP (at the start of the round). */
    public static LocationAbility targetHighestHp() {
        return new Described2() {
            @Override public @Nullable Fighter pickTarget(LocationContext c, Fighter a, List<Fighter> enemies) {
                Fighter best = null;
                for (Fighter f : enemies) if (best == null || f.hpAtRoundStart > best.hpAtRoundStart) best = f;
                return best;
            }
            @Override public String describe() { return "Attackers here hit the enemy card with the most HP."; }
        };
    }

    /** Attackers here hit the enemy with the least HP (at the start of the round). */
    public static LocationAbility targetLowestHp() {
        return new Described2() {
            @Override public @Nullable Fighter pickTarget(LocationContext c, Fighter a, List<Fighter> enemies) {
                Fighter best = null;
                for (Fighter f : enemies) if (best == null || f.hpAtRoundStart < best.hpAtRoundStart) best = f;
                return best;
            }
            @Override public String describe() { return "Attackers here hit the enemy card with the least HP."; }
        };
    }

    /** Attackers here all hit the first living enemy card (lowest slot), ignoring which slot they stand in. */
    public static LocationAbility targetFront() {
        return new Described2() {
            @Override public @Nullable Fighter pickTarget(LocationContext c, Fighter a, List<Fighter> enemies) { return enemies.get(0); }
            @Override public String describe() { return "Attackers here all hit the front enemy card."; }
        };
    }

    /** Only {@code count} (1 to 4) card slots per side can be used here. */
    public static LocationAbility maxSlots(int count) {
        int n = Math.max(1, Math.min(ArenaMatch.SLOTS, count));
        return new Described2() {
            @Override public int slots() { return n; }
            @Override public String describe() { return "Only " + n + " card slot" + (n == 1 ? "" : "s") + " per side here."; }
        };
    }

    /** For each card of a player that is defeated here, that player's other cards here heal {@code amount} HP. */
    public static LocationAbility healOnDefeat(int amount) {
        return new Described2() {
            @Override public void afterDefeats(LocationContext c, List<Fighter> fallen) {
                for (int s = 0; s < 2; s++) {
                    int n = 0;
                    for (Fighter f : fallen) if (f.side == s) n++;
                    if (n > 0) for (Fighter f : c.fighters(s)) c.heal(f, amount * n);
                }
            }
            @Override public String describe() { return "When a card here is defeated, its owner's other cards here heal " + hp(amount) + "."; }
        };
    }

    /** For each card defeated here, every enemy card of its owner here takes {@code amount} damage. */
    public static LocationAbility hurtEnemiesOnDefeat(int amount) {
        return new Described2() {
            @Override public void afterDefeats(LocationContext c, List<Fighter> fallen) {
                for (int s = 0; s < 2; s++) {
                    int n = 0;
                    for (Fighter f : fallen) if (f.side == s) n++;
                    if (n > 0) for (Fighter f : c.fighters(1 - s)) c.hurt(f, amount * n);
                }
            }
            @Override public String describe() { return "When a card here is defeated, every enemy card here takes " + amount + " damage."; }
        };
    }

    /** Several abilities in one. Slots: the smallest limit wins. Targeting: the first one that picks a target. Damage changes chain in order. */
    public static LocationAbility all(List<LocationAbility> parts) {
        List<LocationAbility> list = List.copyOf(parts);
        return new Combined(list);
    }

    // ------------------------------------------------------------------------------------------------ internals
    private static String signed(int n) { return (n >= 0 ? "+" : "") + n; }

    /** Base class so every block is a LocationAbility that can describe itself. */
    private abstract static class Described2 implements LocationAbility, Described {}

    private static final class Combined implements LocationAbility, Described {
        private final List<LocationAbility> parts;
        Combined(List<LocationAbility> parts) { this.parts = parts; }

        @Override public int slots() {
            int n = ArenaMatch.SLOTS;
            for (LocationAbility a : parts) n = Math.min(n, a.slots());
            return n;
        }
        @Override public void onReveal(LocationContext c, Fighter f) { for (LocationAbility a : parts) a.onReveal(c, f); }
        @Override public @Nullable Fighter pickTarget(LocationContext c, Fighter atk, List<Fighter> enemies) {
            for (LocationAbility a : parts) { Fighter t = a.pickTarget(c, atk, enemies); if (t != null) return t; }
            return null;
        }
        @Override public int modifyDamage(LocationContext c, Fighter a, Fighter t, int dmg) {
            for (LocationAbility p : parts) dmg = p.modifyDamage(c, a, t, dmg);
            return dmg;
        }
        @Override public void afterAttacks(LocationContext c) { for (LocationAbility a : parts) a.afterAttacks(c); }
        @Override public void afterDefeats(LocationContext c, List<Fighter> fallen) { for (LocationAbility a : parts) a.afterDefeats(c, fallen); }
        @Override public String describe() {
            List<String> texts = new ArrayList<>();
            for (LocationAbility a : parts) { String d = Abilities.describe(a); if (!d.isEmpty()) texts.add(d); }
            return String.join(" ", texts);
        }
    }
}
