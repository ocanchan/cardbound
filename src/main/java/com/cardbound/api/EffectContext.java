package com.cardbound.api;

import com.google.gson.JsonObject;

import java.util.List;

/** Everything a custom effect needs. */
public interface EffectContext {
    /** The unit whose ability this is. */
    Unit source();
    /** The units the effect's "target" resolved to (empty for a custom target resolver, which builds this list). */
    List<Unit> targets();
    /** The other unit involved: the one that was hit (when "attack"), the attacker (when "hit"), the killer (Defeat). May be null. */
    Unit other();
    /** Damage dealt by the hit that triggered this (0 outside Battle). */
    int dealt();
    /** The effect's own JSON, for fields you invent. */
    JsonObject params();
    int intParam(String key, int dflt);
    String stringParam(String key, String dflt);
    /** Living, revealed units of one side at one location. */
    List<Unit> unitsAt(int location, int side);
    int locationCount();
}
