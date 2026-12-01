package com.cardbound.carddef;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Plain-Java tests of the card definition rules (no Minecraft, no JUnit): {@code ./gradlew defTests}. Prints OK or throws. */
public final class CardDefRulesTest {
    private static int checks = 0;

    private static void eq(Object want, Object got, String what) {
        checks++;
        if (!java.util.Objects.equals(want, got)) throw new AssertionError(what + ": wanted <" + want + "> got <" + got + ">");
    }

    public static void main(String[] args) {
        // humanize
        eq("Iron Golem", CardDefRules.humanize("iron_golem"), "humanize");
        eq("Dragon X", CardDefRules.humanize("sub/dir/dragon_x"), "humanize path");
        eq("Zombie", CardDefRules.humanize("zombie"), "humanize one word");
        eq("", CardDefRules.humanize(""), "humanize empty");
        eq("A B", CardDefRules.humanize("a__b"), "humanize double underscore");

        // set keys
        eq(true, CardDefRules.validSetKey(""), "empty set ok");
        eq(true, CardDefRules.validSetKey("overworld_2"), "set ok");
        eq(false, CardDefRules.validSetKey("Over"), "upper-case set");
        eq(false, CardDefRules.validSetKey("my set"), "space in set");
        eq(false, CardDefRules.validSetKey("a:b"), "colon in set");

        // rarity
        eq(0, CardDefRules.rarityIndex("common"), "common");
        eq(3, CardDefRules.rarityIndex(" EPIC "), "epic trimmed, any case");
        eq(-1, CardDefRules.rarityIndex("legendary"), "unknown rarity");

        // stats
        eq(null, CardDefRules.checkStats(1, 0, 1), "min stats ok");
        eq(null, CardDefRules.checkStats(CardDefRules.MAX_COST, CardDefRules.MAX_ATTACK, CardDefRules.MAX_HEALTH), "max stats ok");
        eq(true, CardDefRules.checkStats(0, 1, 1) != null, "cost 0");
        eq(true, CardDefRules.checkStats(21, 1, 1) != null, "cost 21");
        eq(true, CardDefRules.checkStats(1, -1, 1) != null, "attack -1");
        eq(true, CardDefRules.checkStats(1, 1, 0) != null, "health 0");

        // binder pages
        eq(1, CardDefRules.pagesFor(0), "0 cards is 1 page");
        eq(1, CardDefRules.pagesFor(9), "9 cards is 1 page");
        eq(2, CardDefRules.pagesFor(10), "10 cards is 2 pages");
        eq(112, CardDefRules.pagesFor(1000), "1000 cards is 112 pages");
        eq(60, CardDefRules.binderPages(112, 0, 60), "capped by the configured maximum");
        eq(112, CardDefRules.binderPages(112, 0, 150), "a higher maximum lets a big set have its pages");
        eq(4, CardDefRules.binderPages(4, 0, 60), "an explicit length below the cap is kept");
        eq(7, CardDefRules.binderPages(4, 7, 60), "never fewer pages than the contents need");
        eq(80, CardDefRules.binderPages(112, 80, 60), "contents beyond a lowered maximum are never cut");
        eq(1, CardDefRules.binderPages(0, 0, 60), "at least one page");
        eq(1, CardDefRules.binderPages(-5, 0, 60), "a negative request is one page");

        // split + assemble round trip, including awkward cut points and surrogate pairs
        Random rng = new Random(7);
        for (int round = 0; round < 300; round++) {
            StringBuilder sb = new StringBuilder();
            int len = rng.nextInt(400);
            for (int i = 0; i < len; i++) {
                int k = rng.nextInt(10);
                if (k == 0) sb.appendCodePoint(0x1F600 + rng.nextInt(50));   // an emoji: two chars
                else if (k == 1) sb.append('\u00e9');
                else sb.append((char) ('a' + rng.nextInt(26)));
            }
            String text = sb.toString();
            int max = 2 + rng.nextInt(40);
            List<String> parts = CardDefRules.split(text, max);
            for (String p : parts) {
                checks++;
                if (p.length() > max) throw new AssertionError("piece longer than max");
                if (!p.isEmpty() && Character.isHighSurrogate(p.charAt(p.length() - 1))) throw new AssertionError("cut a surrogate pair");
            }
            CardDefRules.ChunkAssembler asm = new CardDefRules.ChunkAssembler();
            String got = null;
            for (int i = 0; i < parts.size(); i++) {
                String r = asm.accept(i, parts.size(), parts.get(i));
                if (i < parts.size() - 1) eq(null, r, "no result before the last piece");
                else got = r;
            }
            eq(text, got, "round trip");
        }
        eq(1, CardDefRules.split("", 10).size(), "empty text is one empty piece");

        // assembler: a lost piece throws the transfer away, and the next transfer starts clean
        CardDefRules.ChunkAssembler a = new CardDefRules.ChunkAssembler();
        eq(null, a.accept(0, 3, "A"), "piece 0 of 3");
        eq(null, a.accept(2, 3, "C"), "piece 2 arrives, piece 1 was lost");
        eq(null, a.accept(2, 3, "C"), "still discarded");
        eq(null, a.accept(0, 2, "X"), "a new transfer starts");
        eq("XY", a.accept(1, 2, "Y"), "and completes");
        eq("only", a.accept(0, 1, "only"), "single piece transfer");
        eq(null, a.accept(5, 3, "?"), "index out of range");
        eq(null, a.accept(0, 0, "?"), "total 0");

        // a realistic document: 1000 cards fits in a handful of pieces
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 1000; i++) big.append("\"mypack:card_").append(i).append("\":{\"kind\":\"unit\",\"name\":\"Card ").append(i).append("\",\"set\":\"mypack\",\"rarity\":\"common\",\"cost\":2,\"attack\":2,\"health\":2,\"abilities\":[]},");
        List<String> bigParts = CardDefRules.split(big.toString(), CardDefRules.SYNC_CHUNK_CHARS);
        System.out.println("1000-card document: " + big.length() + " chars in " + bigParts.size() + " packet(s)");
        eq(true, bigParts.size() >= 1, "pieces");

        System.out.println("OK: " + checks + " checks passed");
    }
}
