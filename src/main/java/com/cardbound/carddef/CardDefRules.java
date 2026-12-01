package com.cardbound.carddef;

import java.util.ArrayList;
import java.util.List;

/**
 * The pure-Java rules behind card definitions (no Minecraft classes, so they run in {@code ./gradlew defTests}):
 * names, set keys, stat limits, rarity names, and splitting / reassembling the sync JSON into packet-sized pieces.
 */
public final class CardDefRules {
    public static final int MAX_COST = 20, MAX_ATTACK = 999, MAX_HEALTH = 999;
    /** One sync packet carries at most this many characters (a string packet is capped by the 1 MiB packet limit; 3 bytes per character in the worst case). */
    public static final int SYNC_CHUNK_CHARS = 200_000;
    private static final String[] RARITIES = {"common", "uncommon", "rare", "epic"};

    private CardDefRules() {}

    /** "iron_golem" becomes "Iron Golem"; only the last path segment is used ("sub/dragon_x" becomes "Dragon X"). */
    public static String humanize(String path) {
        int slash = path.lastIndexOf('/');
        String last = slash >= 0 ? path.substring(slash + 1) : path;
        StringBuilder sb = new StringBuilder();
        for (String w : last.split("[_\\s]+")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    /** A set key is empty (no set) or lower-case letters, digits and underscores. */
    public static boolean validSetKey(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_')) return false;
        }
        return true;
    }

    /** 0 common, 1 uncommon, 2 rare, 3 epic (the order of Minecraft's Rarity), or -1 if the name is none of them. */
    public static int rarityIndex(String s) {
        String t = s.trim().toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < RARITIES.length; i++) if (RARITIES[i].equals(t)) return i;
        return -1;
    }

    /** Null if the stats of a unit card are fine, else what is wrong. */
    public static String checkStats(int cost, int attack, int health) {
        if (cost < 1 || cost > MAX_COST) return "cost " + cost + " is outside 1.." + MAX_COST;
        if (attack < 0 || attack > MAX_ATTACK) return "attack " + attack + " is outside 0.." + MAX_ATTACK;
        if (health < 1 || health > MAX_HEALTH) return "health " + health + " is outside 1.." + MAX_HEALTH;
        return null;
    }

    /** Sleeves per binder page. */
    public static final int SLEEVES_PER_PAGE = 9;

    /** Pages needed for this many cards or slots (9 a page, at least 1). */
    public static int pagesFor(int count) { return Math.max(1, (Math.max(0, count) + SLEEVES_PER_PAGE - 1) / SLEEVES_PER_PAGE); }

    /**
     * The length of a set binder: the pages it asks for, but never fewer than the cards inside need (a binder never deletes cards) and never more
     * than the configured maximum, unless the cards inside already need more than that.
     */
    public static int binderPages(int requested, int neededByContents, int configuredMax) {
        int cap = Math.max(configuredMax, neededByContents);
        return Math.max(1, Math.min(cap, Math.max(requested, neededByContents)));
    }

    /** Splits {@code s} into pieces of at most {@code max} characters without cutting a surrogate pair. Always returns at least one piece. */
    public static List<String> split(String s, int max) {
        if (max < 2) throw new IllegalArgumentException("max must be at least 2");
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            int end = Math.min(s.length(), i + max);
            if (end < s.length() && Character.isHighSurrogate(s.charAt(end - 1))) end--;
            out.add(s.substring(i, end));
            i = end;
        }
        if (out.isEmpty()) out.add("");
        return out;
    }

    /** Puts the pieces of one sync back together, in order. A piece out of order throws the transfer away (the next sync starts clean). */
    public static final class ChunkAssembler {
        private StringBuilder buf = new StringBuilder();
        private int next = 0;

        /** The whole text once the last piece arrived, else null. */
        public synchronized String accept(int index, int total, String part) {
            if (total <= 0 || index < 0 || index >= total) { reset(); return null; }
            if (index == 0) reset();
            if (index != next) { reset(); return null; }
            buf.append(part);
            next++;
            if (next == total) {
                String out = buf.toString();
                reset();
                return out;
            }
            return null;
        }

        private void reset() { buf = new StringBuilder(); next = 0; }
    }
}
