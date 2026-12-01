package com.cardbound.showdown.core;

import java.util.List;

/**
 * One resolved battle round: its location, its two clashes, and the VP totals after it. {@code deckIndexA}/{@code deckIndexB}
 * are the positions in each player's SUBMITTED deck list of the cards played in Slot 1 and Slot 2, so the server can map them back to item stacks.
 */
public record RoundResult(int round, Location location, List<ClashResult> clashes, List<Integer> deckIndexA, List<Integer> deckIndexB,
                          int totalVpA, int totalVpB) {
    public int gainedA() { int n = 0; for (ClashResult c : clashes) n += c.vpA(); return n; }
    public int gainedB() { int n = 0; for (ClashResult c : clashes) n += c.vpB(); return n; }
}
