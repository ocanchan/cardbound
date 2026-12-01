package com.cardbound.display;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where the cards sit on the stepped stands (12) and the wall displays (6), per placement direction, in block space (0..1).
 * The numbers are taken from the Buddycards 4.3.2 stands and displays so cards sit exactly where they do there. The key is the direction
 * the player was looking when placing (so the cards face the opposite way); slots run row by row, top row first.
 */
final class DisplayLayouts {
    private DisplayLayouts() {}

    static final Map<Direction, List<Vec3>> STAND = new EnumMap<>(Direction.class);
    static {
        STAND.put(Direction.NORTH, List.of(
                new Vec3(0.1875, 0.6875, 0.125),
                new Vec3(0.5, 0.6875, 0.12),
                new Vec3(0.8125, 0.6875, 0.125),
                new Vec3(0.1875, 0.5625, 0.375),
                new Vec3(0.5, 0.5625, 0.37),
                new Vec3(0.8125, 0.5625, 0.375),
                new Vec3(0.1875, 0.4375, 0.625),
                new Vec3(0.5, 0.4375, 0.62),
                new Vec3(0.8125, 0.4375, 0.625),
                new Vec3(0.1875, 0.3125, 0.875),
                new Vec3(0.5, 0.3125, 0.87),
                new Vec3(0.8125, 0.3125, 0.875)));
        STAND.put(Direction.EAST, List.of(
                new Vec3(0.875, 0.6875, 0.1875),
                new Vec3(0.88, 0.6875, 0.5),
                new Vec3(0.875, 0.6875, 0.8125),
                new Vec3(0.625, 0.5625, 0.1875),
                new Vec3(0.63, 0.5625, 0.5),
                new Vec3(0.625, 0.5625, 0.8125),
                new Vec3(0.375, 0.4375, 0.1875),
                new Vec3(0.38, 0.4375, 0.5),
                new Vec3(0.375, 0.4375, 0.8125),
                new Vec3(0.125, 0.3125, 0.1875),
                new Vec3(0.13, 0.3125, 0.5),
                new Vec3(0.125, 0.3125, 0.8125)));
        STAND.put(Direction.SOUTH, List.of(
                new Vec3(0.8125, 0.6875, 0.875),
                new Vec3(0.5, 0.6875, 0.88),
                new Vec3(0.1875, 0.6875, 0.875),
                new Vec3(0.8125, 0.5625, 0.625),
                new Vec3(0.5, 0.5625, 0.63),
                new Vec3(0.1875, 0.5625, 0.625),
                new Vec3(0.8125, 0.4375, 0.375),
                new Vec3(0.5, 0.4375, 0.38),
                new Vec3(0.1875, 0.4375, 0.375),
                new Vec3(0.8125, 0.3125, 0.125),
                new Vec3(0.5, 0.3125, 0.13),
                new Vec3(0.1875, 0.3125, 0.125)));
        STAND.put(Direction.WEST, List.of(
                new Vec3(0.125, 0.6875, 0.8125),
                new Vec3(0.12, 0.6875, 0.5),
                new Vec3(0.125, 0.6875, 0.1875),
                new Vec3(0.375, 0.5625, 0.8125),
                new Vec3(0.37, 0.5625, 0.5),
                new Vec3(0.375, 0.5625, 0.1875),
                new Vec3(0.625, 0.4375, 0.8125),
                new Vec3(0.62, 0.4375, 0.5),
                new Vec3(0.625, 0.4375, 0.1875),
                new Vec3(0.875, 0.3125, 0.8125),
                new Vec3(0.87, 0.3125, 0.5),
                new Vec3(0.875, 0.3125, 0.1875)));
    }

    static final Map<Direction, List<Vec3>> WALL = new EnumMap<>(Direction.class);
    static {
        WALL.put(Direction.NORTH, List.of(
                new Vec3(0.1875, 0.75, 0.125),
                new Vec3(0.5, 0.75, 0.13),
                new Vec3(0.8125, 0.75, 0.125),
                new Vec3(0.1875, 0.25, 0.125),
                new Vec3(0.5, 0.25, 0.13),
                new Vec3(0.8125, 0.25, 0.125)));
        WALL.put(Direction.EAST, List.of(
                new Vec3(0.875, 0.75, 0.1875),
                new Vec3(0.87, 0.75, 0.5),
                new Vec3(0.875, 0.75, 0.8125),
                new Vec3(0.875, 0.25, 0.1875),
                new Vec3(0.87, 0.25, 0.5),
                new Vec3(0.875, 0.25, 0.8125)));
        WALL.put(Direction.SOUTH, List.of(
                new Vec3(0.8125, 0.75, 0.875),
                new Vec3(0.5, 0.75, 0.87),
                new Vec3(0.1875, 0.75, 0.875),
                new Vec3(0.8125, 0.25, 0.875),
                new Vec3(0.5, 0.25, 0.87),
                new Vec3(0.1875, 0.25, 0.875)));
        WALL.put(Direction.WEST, List.of(
                new Vec3(0.125, 0.75, 0.8125),
                new Vec3(0.13, 0.75, 0.5),
                new Vec3(0.125, 0.75, 0.1875),
                new Vec3(0.125, 0.25, 0.8125),
                new Vec3(0.13, 0.25, 0.5),
                new Vec3(0.125, 0.25, 0.1875)));
    }
}
