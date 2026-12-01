package com.cardbound.card;

import com.cardbound.carddef.CardDefRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a player is told about a card when hovering it in a binder: name, "rarity code . strength", set, then the card's own tooltip lines.
 * Rarity codes: C common, U uncommon, R rare, E epic; a full-art card has its own code, FR (full rare) or FE (full-art epic).
 * A card is full art if its provider says so ({@link CardProvider#fullArt}), if its stack carries a true {@code FullArt} tag, or if its item id
 * has "fullart" / "full_art" in it.
 */
public final class CardInfo {
    private CardInfo() {}

    /** True while {@link #tooltip} reads the card's own lines, so the inventory tooltip hook does not add rarity / set a second time. */
    private static boolean building;

    public static boolean isBuilding() { return building; }

    /** The two lines every card shows under its name in any tooltip: "rarity code . strength" and the set. */
    public static List<Component> headerLines(ItemStack s) {
        List<Component> out = new ArrayList<>();
        out.add(rarityStrengthLine(s));
        String set = setName(s);
        if (!set.isEmpty()) out.add(Component.literal("Set: ").withStyle(ChatFormatting.DARK_GRAY).append(Component.literal(set).withStyle(ChatFormatting.AQUA)));
        return out;
    }

    /** Rarity colour: common as is (grey), uncommon green, rare blue, epic purple. */
    public static ChatFormatting rarityColor(ItemStack s) {
        return switch (s.getRarity()) {
            case UNCOMMON -> ChatFormatting.GREEN;
            case RARE -> ChatFormatting.BLUE;
            case EPIC -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GRAY;
        };
    }

    /** Strength colour: standard as is (grey), stronger green, weaker red. */
    public static ChatFormatting strengthColor(ItemStack s) {
        return switch (CardMeta.strength(s)) {
            case STRONG, SUPER -> ChatFormatting.GREEN;
            case WEAK -> ChatFormatting.RED;
            case FRAGILE -> ChatFormatting.DARK_RED;
            default -> ChatFormatting.GRAY;
        };
    }

    /** "R . Strong" with the rarity code and the strength each in their own colour. */
    public static net.minecraft.network.chat.MutableComponent rarityStrengthLine(ItemStack s) {
        return Component.literal(rarityCode(s)).withStyle(rarityColor(s))
                .append(Component.literal(" \u2022 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(strengthName(s)).withStyle(strengthColor(s)));
    }

    public static boolean isFullArt(ItemStack s) {
        CardProvider p = CardProviders.find(s);
        if (p != null && p.fullArt(s)) return true;
        CompoundTag t = s.getTag();
        if (t != null && (t.getBoolean("FullArt") || t.getBoolean("fullart") || t.getBoolean("full_art"))) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id != null) {
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (path.contains("fullart") || path.contains("full_art")) return true;
        }
        return false;
    }

    /** C, U, R, E, or FR / FE for full-art rares and epics (a full-art common or uncommon keeps its plain code). */
    public static String rarityCode(ItemStack s) {
        boolean full = isFullArt(s);
        Rarity r = s.getRarity();
        if (r == Rarity.EPIC) return full ? "FE" : "E";
        if (r == Rarity.RARE) return full ? "FR" : "R";
        if (r == Rarity.UNCOMMON) return "U";
        return "C";
    }

    /** "Standard", "Strong"... (a copy with no rolled strength counts as Standard). */
    public static String strengthName(ItemStack s) {
        String id = CardMeta.strength(s).id();
        return Character.toUpperCase(id.charAt(0)) + id.substring(1);
    }

    /** The set's display name, or "" if the card has none. */
    public static String setName(ItemStack s) {
        String key = CardProviders.setKey(s);
        return key == null || key.isEmpty() ? "" : CardDefRules.humanize(key);
    }

    /** The full hover text of a card, in this order: name, "C . Standard", "Set: Overworld", then whatever else the card's own tooltip says. */
    public static List<Component> tooltip(ItemStack s) {
        List<Component> out = new ArrayList<>();
        ChatFormatting color = s.getRarity().color;
        out.add(s.getHoverName().copy().withStyle(color));
        out.addAll(headerLines(s));
        LocalPlayer p = Minecraft.getInstance().player;
        building = true;
        List<Component> own;
        try { own = s.getTooltipLines(p, TooltipFlag.Default.NORMAL); } finally { building = false; }
        for (int i = 1; i < own.size(); i++) out.add(own.get(i));       // line 0 is the name again
        return out;
    }
}
