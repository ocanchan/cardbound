package com.cardbound.sets;

import net.minecraft.world.item.Rarity;

import java.util.ArrayList;
import java.util.List;

/**
 * The framework's own card sets: Overworld, Nether and End, 18 cards each (8 common, 5 uncommon, 3 rare, 2 epic).
 * This is only the card list; the cost / attack / health / abilities used in duels are in
 * {@code data/cardbound/cardbound/cards/cardbound_sets.json}, so a data pack can rebalance them. Card names are in the lang file.
 * Generated from one table together with the textures, so keep the three in step if you add a card.
 */
public final class SetCards {
    /** A card: item id, set key ("overworld", "nether" or "end"), cost, attack, health, rarity. */
    public record Def(String id, String set, int cost, int attack, int health, Rarity rarity) {}

    public static final String[] SETS = {"overworld", "nether", "end"};

    public static final List<Def> ALL = List.of(
        new Def("zombie", "overworld", 1, 2, 1, Rarity.COMMON),
        new Def("spider", "overworld", 2, 2, 2, Rarity.COMMON),
        new Def("creeper", "overworld", 3, 3, 2, Rarity.COMMON),
        new Def("skeleton", "overworld", 2, 2, 1, Rarity.COMMON),
        new Def("cow", "overworld", 1, 0, 1, Rarity.COMMON),
        new Def("sheep", "overworld", 1, 1, 1, Rarity.COMMON),
        new Def("chicken", "overworld", 1, 0, 1, Rarity.COMMON),
        new Def("villager", "overworld", 2, 1, 2, Rarity.COMMON),
        new Def("wolf", "overworld", 3, 3, 2, Rarity.UNCOMMON),
        new Def("witch", "overworld", 3, 2, 2, Rarity.UNCOMMON),
        new Def("pillager", "overworld", 3, 3, 2, Rarity.UNCOMMON),
        new Def("slime", "overworld", 3, 2, 2, Rarity.UNCOMMON),
        new Def("bee", "overworld", 2, 1, 1, Rarity.UNCOMMON),
        new Def("iron_golem", "overworld", 4, 2, 4, Rarity.RARE),
        new Def("ravager", "overworld", 4, 4, 2, Rarity.RARE),
        new Def("axolotl", "overworld", 3, 2, 2, Rarity.RARE),
        new Def("elder_guardian", "overworld", 5, 3, 4, Rarity.EPIC),
        new Def("warden", "overworld", 5, 4, 3, Rarity.EPIC),
        new Def("piglin", "nether", 1, 2, 1, Rarity.COMMON),
        new Def("zombified_piglin", "nether", 2, 2, 1, Rarity.COMMON),
        new Def("magma_cube", "nether", 2, 1, 2, Rarity.COMMON),
        new Def("blaze", "nether", 2, 2, 1, Rarity.COMMON),
        new Def("strider", "nether", 1, 0, 1, Rarity.COMMON),
        new Def("wither_skeleton", "nether", 3, 3, 2, Rarity.COMMON),
        new Def("hoglin", "nether", 3, 4, 4, Rarity.COMMON),
        new Def("ghast", "nether", 3, 2, 1, Rarity.COMMON),
        new Def("piglin_brute", "nether", 3, 3, 2, Rarity.UNCOMMON),
        new Def("zoglin", "nether", 3, 3, 2, Rarity.UNCOMMON),
        new Def("crimson_fungus", "nether", 2, 1, 1, Rarity.UNCOMMON),
        new Def("soul_wisp", "nether", 2, 1, 1, Rarity.UNCOMMON),
        new Def("ember", "nether", 3, 2, 2, Rarity.UNCOMMON),
        new Def("piglin_champion", "nether", 4, 4, 3, Rarity.RARE),
        new Def("magma_colossus", "nether", 4, 3, 2, Rarity.RARE),
        new Def("fortress_guard", "nether", 4, 3, 2, Rarity.RARE),
        new Def("wither", "nether", 5, 3, 3, Rarity.EPIC),
        new Def("wither_rose", "nether", 5, 4, 3, Rarity.EPIC),
        new Def("endermite", "end", 1, 2, 1, Rarity.COMMON),
        new Def("enderman", "end", 3, 2, 2, Rarity.COMMON),
        new Def("shulker", "end", 2, 1, 1, Rarity.COMMON),
        new Def("chorus_fruit", "end", 1, 0, 1, Rarity.COMMON),
        new Def("ender_pearl", "end", 1, 0, 1, Rarity.COMMON),
        new Def("end_stone_brute", "end", 2, 3, 2, Rarity.COMMON),
        new Def("phantom", "end", 2, 2, 1, Rarity.COMMON),
        new Def("dragons_breath", "end", 2, 1, 2, Rarity.COMMON),
        new Def("shulker_sentry", "end", 3, 2, 2, Rarity.UNCOMMON),
        new Def("void_wraith", "end", 3, 2, 2, Rarity.UNCOMMON),
        new Def("chorus_plant", "end", 2, 1, 1, Rarity.UNCOMMON),
        new Def("end_crystal", "end", 3, 2, 2, Rarity.UNCOMMON),
        new Def("void_stalker", "end", 3, 2, 1, Rarity.UNCOMMON),
        new Def("end_city_guardian", "end", 4, 2, 3, Rarity.RARE),
        new Def("purpur_knight", "end", 4, 3, 3, Rarity.RARE),
        new Def("ender_lord", "end", 4, 3, 2, Rarity.RARE),
        new Def("ender_dragon", "end", 5, 3, 3, Rarity.EPIC),
        new Def("dragon_egg", "end", 5, 2, 3, Rarity.EPIC)
    );

    public static List<Def> of(String set) {
        List<Def> out = new ArrayList<>();
        for (Def d : ALL) if (d.set().equals(set)) out.add(d);
        return out;
    }

    private SetCards() {}
}
