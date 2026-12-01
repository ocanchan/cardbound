package com.cardbound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** Shared drawing helpers. */
public final class CardGfx {
    private CardGfx() {}

    public static int rarityColor(ItemStack s) {
        Rarity r = s.getRarity();
        Integer c = r.color.getColor();
        return c == null ? 0xFFFFFF : c;
    }

    public static int withAlpha(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    /** Pulsing glow rectangle in screen space around a card of half-size {@code half}. */
    public static void glow(GuiGraphics gg, int cx, int cy, int halfW, int halfH, int rgb, float time, int strength) {
        float pulse = 0.7f + 0.3f * (float) Math.sin(time * 0.2f);
        for (int k = 1; k <= 8; k++) {
            int a = (int) (strength * pulse * (1f - k / 9f));
            int pad = k * 3;
            gg.fill(cx - halfW - pad, cy - halfH - pad, cx + halfW + pad, cy + halfH + pad, withAlpha(rgb, a));
        }
    }

    public static void sparkles(GuiGraphics gg, int cx, int cy, int radius, float time, int rgb) {
        for (int i = 0; i < 14; i++) {
            long h = (i * 73856093L) ^ ((long) (time / 4f) * 19349663L);
            int dx = (int) (Math.floorMod(h, 2 * radius + 1) - radius);
            int dy = (int) (Math.floorMod(h >> 8, 2 * radius + 1) - radius);
            gg.fill(cx + dx, cy + dy, cx + dx + 2, cy + dy + 2, withAlpha(rgb, 200));
        }
    }

    public static void playClick(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    public static void playReveal(ItemStack s) {
        var sm = Minecraft.getInstance().getSoundManager();
        switch (s.getRarity()) {
            case EPIC -> sm.play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f));
            case RARE -> sm.play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4f));
            case UNCOMMON -> sm.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f));
            default -> sm.play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, 1.2f));
        }
    }
}
