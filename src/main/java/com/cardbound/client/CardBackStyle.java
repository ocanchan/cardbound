package com.cardbound.client;

import net.minecraft.client.gui.GuiGraphics;

/**
 * How one card back looks when you draw it yourself in Java. PUBLIC API (client side). Most addons never need this: a JSON file in
 * {@code assets/<ns>/cardbound/card_backs/} covers colours, an emblem picture and whole-card pictures.
 *
 * <p>Drawing contract: the pose is already centred on the card and scaled so that one unit is one pixel of a <b>32 x 48 grid</b>:
 * x from -16 to 16, y from -24 to 24, (0, 0) = centre of the card. Draw inside that rectangle (the card is 2:3). Do not push a
 * different scale before drawing. {@code gg.fill(...)} and {@code gg.blit(...)} work as usual. It is called every frame on the
 * render thread; keep it cheap.
 */
public interface CardBackStyle {
    /** @param time a steady clock in game ticks (with fractions), e.g. for a shimmer. Most backs ignore it. */
    void draw(GuiGraphics gg, float time);
}
