package com.cardbound.arena.client;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The background of one battle location. PUBLIC API, client side only. Register with {@link LocationScenes#register}.
 * (No code needed for simple ones: a JSON file does it, see LOCATIONS.md.)
 */
public interface LocationScene {
    /**
     * Draw the scene into the box {@code x0,y0 .. x1,y1} (the whole lane of this location, usually about a third of the screen wide and
     * as tall as the screen). Everything else (name sign, cards) is drawn on top. The box is clipped for you, but draw inside it anyway.
     * Called every frame: keep it cheap, derive any randomness from {@code seed} (stable per lane) instead of {@code Math.random()}
     * so the scene does not flicker, and animate with {@code time} (game ticks with fractions).
     */
    void draw(GuiGraphics gg, int x0, int y0, int x1, int y1, float time, long seed);
}
