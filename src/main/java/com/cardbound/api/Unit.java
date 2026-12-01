package com.cardbound.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** A card on the board, as a custom effect sees it. Implemented by the game mode (e.g. the Arena in Cardbound Showdown). */
public interface Unit {
    int side();                       // 0 or 1
    int location();
    int slot();
    int attack();
    int health();
    int maxHealth();
    boolean alive();
    ItemStack card();

    /** Changes attack (never below 0). */
    void addAttack(int delta);
    /** Changes health AND max health (a buff); a negative delta that brings health to 0 defeats the unit. */
    void addHealth(int delta);
    /** Deals damage. {@code cause} gets the credit for a defeat (may be null). */
    void damage(int amount, Unit cause);
    /** Heals up to max health. */
    void heal(int amount);

    boolean hasStatus(String id);
    int statusTurns(String id);
    /** Sets a status for {@code turns} turns (0 clears it). Built-ins: burn, poison, stun, shield. Any other id is a custom status that simply counts down each Aftermath. */
    void setStatus(String id, int turns);

    boolean hasPassive(String keyword);
    boolean hasAbility(ResourceLocation id);
}
