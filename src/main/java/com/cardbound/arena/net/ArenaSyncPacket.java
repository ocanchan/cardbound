package com.cardbound.arena.net;

import com.cardbound.arena.client.ArenaClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: everything the player is allowed to know about the arena right now.
 * Sent after every change; the client just redraws from it. Opponent cards that are still hidden arrive with
 * state HIDDEN and an EMPTY stack, so a modified client cannot peek at them.
 *
 * phase: 0 = deploy, 1 = match over (results are filled in), 2 = cancelled (message says why).
 * {@code round} counts combat rounds; {@code hits} are the attacks of the latest round (the client plays them back
 * once per new round number, the slots already hold the HP AFTER that round). {@code deaths} are the cards defeated in that
 * round (already gone from the slots and in the graveyard). The decks, graveyards and the opponent's hand size are public information.
 */
public record ArenaSyncPacket(int phase, String opponent, String message, int turn, int maxTurn, int energy, int energyMax,
                              int ticksLeft, boolean meReady, boolean oppReady, List<Loc> locs,
                              List<ItemStack> hand, boolean[] handUsed, int round, List<Hit> hits,
                              List<Death> deaths, List<ItemStack> myGrave, List<ItemStack> oppGrave,
                              int myDeck, int oppDeck, int oppHand, List<Result> results, int overall) {

    /** state: 0 empty, 1 hidden (enemy, not revealed yet), 2 pending (mine, not revealed yet), 3 revealed. atk / hp / maxHp / abilities / flags / rider are only sent for revealed cards (the server's live values, so effects can change them). flags: see ArenaMatch.F_*. */
    public record Slot(int state, ItemStack stack, int atk, int hp, int maxHp, List<String> abilities, int flags, ItemStack rider) {
        public static final Slot EMPTY = new Slot(0, ItemStack.EMPTY, 0, 0, 0, List.of(), 0, ItemStack.EMPTY);
    }

    /** One attack of the latest combat round. mine = the attacker is the receiving player's card. */
    public record Hit(int loc, boolean mine, int atkSlot, int tgtLoc, int tgtSlot, int dmg, int hpBefore, int hpAfter) {}

    /** A card defeated in the latest round (already gone from the slots, already in the graveyard). mine = it was the receiving player's card. */
    public record Death(int loc, boolean mine, int slot, ItemStack stack, int atk, int maxHp, List<String> abilities, int flags, ItemStack rider) {}

    /** id = the location's id (the client looks up its scene by it); ability = short title ("" = none), abilityText = rules text, slots = usable card slots per side (the zone has 4). theme = built-in scene hint (-1 = none). */
    public record Loc(String id, String name, String desc, int theme, String ability, String abilityText, int slots, Slot[] mine, Slot[] theirs) {}

    /** Per location, from the receiving player's point of view, once the match is over. outcome: 1 you hold it, -1 they hold it, 0 tie. hp = HP left standing there. */
    public record Result(int outcome, int myHp, int theirHp) {}

    public static ArenaSyncPacket cancelled(String opponent, String reason) {
        return new ArenaSyncPacket(2, opponent, reason, 0, 0, 0, 0, 0, false, false, List.of(), List.of(), new boolean[0], 0, List.of(),
                List.of(), List.of(), List.of(), 0, 0, 0, List.of(), 0);
    }

    // ---------- wire format ----------
    private static void writeSlots(FriendlyByteBuf buf, Slot[] slots) {
        buf.writeVarInt(slots.length);
        for (Slot s : slots) {
            buf.writeVarInt(s.state);
            if (s.state == 2 || s.state == 3) buf.writeItem(s.stack);
            if (s.state == 3) {
                buf.writeVarInt(Math.max(0, s.atk));
                buf.writeVarInt(Math.max(0, s.hp));
                buf.writeVarInt(Math.max(0, s.maxHp));
                buf.writeVarInt(s.abilities.size());
                for (String a : s.abilities) buf.writeUtf(a, 96);
                buf.writeVarInt(s.flags);
                if ((s.flags & 48) != 0) buf.writeItem(s.rider);       // 16 = mounted, 32 = rider waiting
            }
        }
    }

    private static Slot[] readSlots(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 8);
        Slot[] out = new Slot[n];
        for (int i = 0; i < n; i++) {
            int st = buf.readVarInt();
            ItemStack stack = (st == 2 || st == 3) ? buf.readItem() : ItemStack.EMPTY;
            if (st == 3) {
                int atk = buf.readVarInt(), hp = buf.readVarInt(), max = buf.readVarInt();
                int na = Math.min(buf.readVarInt(), 16);
                List<String> abs = new ArrayList<>();
                for (int a = 0; a < na; a++) abs.add(buf.readUtf(96));
                int flags = buf.readVarInt();
                ItemStack rider = (flags & 48) != 0 ? buf.readItem() : ItemStack.EMPTY;
                out[i] = new Slot(st, stack, atk, hp, max, abs, flags, rider);
            } else {
                out[i] = new Slot(st, stack, 0, 0, 0, List.of(), 0, ItemStack.EMPTY);
            }
        }
        return out;
    }

    public static void encode(ArenaSyncPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.phase);
        buf.writeUtf(p.opponent, 64);
        buf.writeUtf(p.message, 160);
        buf.writeVarInt(p.turn);
        buf.writeVarInt(p.maxTurn);
        buf.writeVarInt(p.energy);
        buf.writeVarInt(p.energyMax);
        buf.writeVarInt(p.ticksLeft);
        buf.writeBoolean(p.meReady);
        buf.writeBoolean(p.oppReady);
        buf.writeVarInt(p.locs.size());
        for (Loc l : p.locs) {
            buf.writeUtf(l.id, 96);
            buf.writeUtf(l.name, 48);
            buf.writeUtf(l.desc, 96);
            buf.writeVarInt(l.theme + 1);                         // -1 (none) must survive a VarInt round trip
            buf.writeUtf(l.ability, 48);
            buf.writeUtf(l.abilityText, 160);
            buf.writeVarInt(l.slots);
            writeSlots(buf, l.mine);
            writeSlots(buf, l.theirs);
        }
        buf.writeVarInt(p.hand.size());
        for (int i = 0; i < p.hand.size(); i++) {
            buf.writeItem(p.hand.get(i));
            buf.writeBoolean(p.handUsed[i]);
        }
        buf.writeVarInt(p.round);
        buf.writeVarInt(p.hits.size());
        for (Hit h : p.hits) {
            buf.writeVarInt(h.loc);
            buf.writeBoolean(h.mine);
            buf.writeVarInt(h.atkSlot);
            buf.writeVarInt(h.tgtLoc);
            buf.writeVarInt(h.tgtSlot);
            buf.writeVarInt(h.dmg);
            buf.writeVarInt(h.hpBefore);
            buf.writeVarInt(h.hpAfter);
        }
        buf.writeVarInt(p.deaths.size());
        for (Death d : p.deaths) {
            buf.writeVarInt(d.loc);
            buf.writeBoolean(d.mine);
            buf.writeVarInt(d.slot);
            buf.writeItem(d.stack);
            buf.writeVarInt(d.atk);
            buf.writeVarInt(d.maxHp);
            buf.writeVarInt(d.abilities.size());
            for (String a : d.abilities) buf.writeUtf(a, 96);
            buf.writeVarInt(d.flags);
            buf.writeItem(d.rider);
        }
        writeStacks(buf, p.myGrave);
        writeStacks(buf, p.oppGrave);
        buf.writeVarInt(p.myDeck);
        buf.writeVarInt(p.oppDeck);
        buf.writeVarInt(p.oppHand);
        buf.writeVarInt(p.results.size());
        for (Result r : p.results) {
            buf.writeVarInt(r.outcome + 1);                       // -1..1 -> 0..2
            buf.writeVarInt(r.myHp);
            buf.writeVarInt(r.theirHp);
        }
        buf.writeVarInt(p.overall + 1);
    }

    public static ArenaSyncPacket decode(FriendlyByteBuf buf) {
        int phase = buf.readVarInt();
        String opp = buf.readUtf(64), msg = buf.readUtf(160);
        int turn = buf.readVarInt(), maxTurn = buf.readVarInt(), energy = buf.readVarInt(), energyMax = buf.readVarInt(), ticks = buf.readVarInt();
        boolean me = buf.readBoolean(), them = buf.readBoolean();
        int nl = Math.min(buf.readVarInt(), 8);
        List<Loc> locs = new ArrayList<>();
        for (int i = 0; i < nl; i++) {
            String id = buf.readUtf(96), name = buf.readUtf(48), desc = buf.readUtf(96);
            int theme = buf.readVarInt() - 1;
            String ability = buf.readUtf(48), abilityText = buf.readUtf(160);
            int slots = buf.readVarInt();
            locs.add(new Loc(id, name, desc, theme, ability, abilityText, slots, readSlots(buf), readSlots(buf)));
        }
        int nh = Math.min(buf.readVarInt(), 64);
        List<ItemStack> hand = new ArrayList<>();
        boolean[] used = new boolean[nh];
        for (int i = 0; i < nh; i++) { hand.add(buf.readItem()); used[i] = buf.readBoolean(); }
        int round = buf.readVarInt();
        int nhit = Math.min(buf.readVarInt(), 128);
        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < nhit; i++) {
            hits.add(new Hit(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
        }
        int nd = Math.min(buf.readVarInt(), 64);
        List<Death> deaths = new ArrayList<>();
        for (int i = 0; i < nd; i++) {
            int loc = buf.readVarInt();
            boolean mine = buf.readBoolean();
            int slot = buf.readVarInt();
            ItemStack stack = buf.readItem();
            int atk = buf.readVarInt(), maxHp = buf.readVarInt();
            int na = Math.min(buf.readVarInt(), 16);
            List<String> abs = new ArrayList<>();
            for (int a = 0; a < na; a++) abs.add(buf.readUtf(96));
            deaths.add(new Death(loc, mine, slot, stack, atk, maxHp, abs, buf.readVarInt(), buf.readItem()));
        }
        List<ItemStack> myGrave = readStacks(buf), oppGrave = readStacks(buf);
        int myDeck = buf.readVarInt(), oppDeck = buf.readVarInt(), oppHand = buf.readVarInt();
        int nr = Math.min(buf.readVarInt(), 8);
        List<Result> results = new ArrayList<>();
        for (int i = 0; i < nr; i++) results.add(new Result(buf.readVarInt() - 1, buf.readVarInt(), buf.readVarInt()));
        int overall = buf.readVarInt() - 1;
        return new ArenaSyncPacket(phase, opp, msg, turn, maxTurn, energy, energyMax, ticks, me, them, locs, hand, used, round, hits,
                deaths, myGrave, oppGrave, myDeck, oppDeck, oppHand, results, overall);
    }

    private static void writeStacks(FriendlyByteBuf buf, List<ItemStack> list) {
        buf.writeVarInt(list.size());
        for (ItemStack st : list) buf.writeItem(st);
    }

    private static List<ItemStack> readStacks(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 64);
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(buf.readItem());
        return out;
    }

    public static void handle(ArenaSyncPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ArenaClientHooks.arenaSync(p));
        ctx.get().setPacketHandled(true);
    }
}
