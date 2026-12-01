package com.cardbound.showdown.server;

import com.cardbound.showdown.Showdown;
import com.cardbound.showdown.ShowdownConfig;
import com.cardbound.showdown.core.ShowdownMatch;
import com.cardbound.showdown.core.ShowdownRules;
import com.cardbound.storage.DeckBoxItem;
import com.cardbound.showdown.net.*;
import com.cardbound.showdown.table.TableMode;
import com.cardbound.display.PlaymatBlock;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * Server-authoritative duels played with a Deck Box or a Buddycards Deckbox: invitations, the playmat seats, reading the decks.
 * The deck is read from the Deckbox's NBT on the server; cards are never consumed or transferred.
 *
 * The BATTLE runs on Cardbound Showdown ({@link ShowdownService}). This class only decides who plays with which deck and where, starts the match, and reacts when it ends.
 */
@Mod.EventBusSubscriber(modid = Showdown.MOD_ID)
public final class DuelManager {
    public static final int DECK_SIZE = ShowdownRules.DECK_SIZE;   // a full Deckbox (both Deck Boxes hold 16)
    private static final int MAX_DECK = 48;
    private static final int CHALLENGE_TICKS = 20 * 30;
    private static final double TABLE_RANGE = 8.0;

    private record Challenge(UUID from, long expire, List<ItemStack> deck) {}
    private record Seat(UUID player, ResourceKey<Level> dim, BlockPos pos, long expire, List<ItemStack> deck) {}

    private static final class Duel {
        final UUID a, b;
        boolean bot;                          // /duel bot: b is the practice bot, not a player
        BlockPos table;                       // null for /duel commands
        ResourceKey<Level> dim;
        Duel(UUID a, UUID b) { this.a = a; this.b = b; }
    }

    private static final Map<UUID, Challenge> CHALLENGES = new HashMap<>(); // keyed by target
    private static final Map<UUID, Duel> DUELS = new HashMap<>();           // keyed by each participant
    private static final Map<String, Seat> SEATS = new HashMap<>();         // keyed by dim + pos
    /** A player waiting at one half of a playmat. Two halves facing each other make the table. */
    private record HalfSeat(UUID player, ResourceKey<Level> dim, BlockPos pos, Direction facing, long expire, List<ItemStack> deck) {}
    private static final Map<String, HalfSeat> HALF_SEATS = new HashMap<>();

    private DuelManager() {}

    // ---------- deckbox ----------
    public static boolean isDeckbox(ItemStack s) {
        return !s.isEmpty() && (s.getItem() instanceof DeckBoxItem || isBuddycardsDeckbox(s));
    }

    /** A Buddycards Deckbox, found by its registry name so Buddycards is not needed to compile or to run. */
    private static boolean isBuddycardsDeckbox(ItemStack s) {
        var key = ForgeRegistries.ITEMS.getKey(s.getItem());
        return key != null && key.getNamespace().equals("buddycards") && key.getPath().contains("deckbox");
    }

    /**
     * Reads a Deckbox (its NBT "Items" list, same layout as a chest): the cards in deck order, then the location cards from its
     * location slots (see {@link DeckParts}). A Buddycards Deckbox has no location slots, so it gets five random Cardbound locations.
     */
    public static List<ItemStack> readDeck(ItemStack box) {
        List<ItemStack> out = new ArrayList<>(), locs = new ArrayList<>();
        CompoundTag tag = box.getTag();
        if (tag != null) readItems(tag, out, locs);
        if (isBuddycardsDeckbox(box)) locs = randomLocations();
        out.addAll(locs);
        return out;
    }

    private static void readItems(CompoundTag tag, List<ItemStack> out, List<ItemStack> locs) {
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack st = ItemStack.of(list.getCompound(i));
            if (DeckParts.isLocation(st)) {
                if (locs.size() < ShowdownRules.LOCATION_DECK_SIZE) { ItemStack one = st.copy(); one.setCount(1); locs.add(one); }
                continue;
            }
            if (!CardStats.isCard(st)) continue;
            for (int c = 0; c < Math.min(st.getCount(), 8) && out.size() < MAX_DECK; c++) {
                ItemStack one = st.copy();
                one.setCount(1);
                out.add(one);
            }
        }
    }

    /** Five different Cardbound location cards at random, for a Deckbox that cannot hold any. */
    private static List<ItemStack> randomLocations() {
        List<ItemStack> all = new ArrayList<>();
        for (com.cardbound.sets.SetLocations.LocDef d : com.cardbound.sets.SetLocations.ALL) {
            var item = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("cardbound", d.id()));
            if (item != null) all.add(new ItemStack(item));
        }
        Collections.shuffle(all);
        return new ArrayList<>(all.subList(0, Math.min(ShowdownRules.LOCATION_DECK_SIZE, all.size())));
    }

    /** Deck from the Deckbox the player is holding (main hand, then off hand), or null if none. */
    public static List<ItemStack> heldDeck(ServerPlayer p) {
        if (isDeckbox(p.getMainHandItem())) return readDeck(p.getMainHandItem());
        if (isDeckbox(p.getOffhandItem())) return readDeck(p.getOffhandItem());
        return null;
    }

    private static boolean checkDeck(ServerPlayer p, List<ItemStack> deck) {
        if (deck == null) {
            p.displayClientMessage(Component.literal("Hold a Deck Box (or a Buddycards Deckbox) in your hand to duel.").withStyle(ChatFormatting.RED), true);
            return false;
        }
        ShowdownService.DeckCheck c = ShowdownService.checkDeck(deck);
        if (!c.ok()) {
            p.displayClientMessage(Component.literal(c.problem() + (hasSlab(p) ? " (Slabs can't be played: crack them first.)" : "")).withStyle(ChatFormatting.RED), true);
            return false;
        }
        return true;
    }

    /** True if the held Deck Box contains a graded slab (slabs are sealed collectibles, not playable cards). */
    private static boolean hasSlab(ServerPlayer p) {
        ItemStack box = isDeckbox(p.getMainHandItem()) ? p.getMainHandItem() : p.getOffhandItem();
        CompoundTag tag = box.getTag();
        if (tag == null) return false;
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) if (ItemStack.of(list.getCompound(i)).getItem() instanceof com.cardbound.slab.SlabItem) return true;
        return false;
    }

    // ---------- playmat table ----------
    private static String seatKey(ResourceKey<Level> dim, BlockPos pos) { return dim.location() + "@" + pos.asLong(); }

    private static boolean near(ServerPlayer p, ResourceKey<Level> dim, BlockPos pos, double range) {
        return p.level().dimension().equals(dim) && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= range * range;
    }

    /** Called when a player right-clicks a playmat holding a Deckbox. Cardbound playmat halves (Showdown mode) go to {@link #useHalf}; any other single-block playmat is one seat. */
    public static void useTable(ServerPlayer p, BlockPos pos) {
        MinecraftServer server = p.getServer();
        ResourceKey<Level> dim = p.level().dimension();
        String key = seatKey(dim, pos);

        if (DUELS.containsKey(p.getUUID())) {
            p.displayClientMessage(Component.literal("You're already in a duel."), true);
            return;
        }
        BlockState clicked = p.level().getBlockState(pos);
        if (clicked.getBlock() instanceof PlaymatBlock && useHalf(p, pos, clicked)) return;
        Seat existing = SEATS.get(key);
        if (existing != null && existing.player.equals(p.getUUID())) { // toggle off
            SEATS.remove(key);
            p.displayClientMessage(Component.literal("You stood up from the playmat."), true);
            return;
        }
        if (!ModNetwork.hasAddon(p)) {
            p.displayClientMessage(Component.literal("Cardbound Showdown must be installed on your client to duel.").withStyle(ChatFormatting.RED), true);
            return;
        }
        List<ItemStack> deck = heldDeck(p);
        if (!checkDeck(p, deck)) return;

        SEATS.values().removeIf(sv -> sv.player.equals(p.getUUID())); // only one seat per player

        if (existing != null) {
            ServerPlayer host = server.getPlayerList().getPlayer(existing.player);
            if (host != null && !DUELS.containsKey(host.getUUID()) && near(host, dim, pos, TABLE_RANGE)
                    && ModNetwork.hasAddon(host)) {
                SEATS.remove(key);
                startDuel(server, host, existing.deck, p, deck, dim, pos);
                return;
            }
        }
        SEATS.put(key, new Seat(p.getUUID(), dim, pos, server.getTickCount() + CHALLENGE_TICKS * 2, deck));
        p.sendSystemMessage(Component.literal("You sit at the playmat with your full Deckbox (" + DeckParts.cards(deck).size()
                + " cards). Another player can right-click it holding a Deckbox to duel you (right-click again to leave).")
                .withStyle(ChatFormatting.GOLD));
    }

    // ---------- playmat halves: each player sits at their own half, the two halves face each other ----------
    /**
     * Right-click on one half of a Cardbound playmat. Returns true if handled. The other player right-clicks the half that faces
     * this one (directly adjacent, face to face); then the Showdown is played on the two halves in the world.
     */
    private static boolean useHalf(ServerPlayer p, BlockPos pos, BlockState st) {
        MinecraftServer server = p.getServer();
        ResourceKey<Level> dim = p.level().dimension();
        String key = seatKey(dim, pos);
        Direction facing = st.getValue(PlaymatBlock.FACING);

        HalfSeat existing = HALF_SEATS.get(key);
        if (existing != null && existing.player.equals(p.getUUID())) {                 // toggle off
            HALF_SEATS.remove(key);
            p.displayClientMessage(Component.literal("You stood up from the playmat."), true);
            return true;
        }
        if (!ModNetwork.hasAddon(p)) return false;                                     // the old path says why
        if (existing != null) {
            p.displayClientMessage(Component.literal("Someone is already waiting at this half of the playmat. Use the half facing it."), true);
            return true;
        }
        List<ItemStack> deck = heldDeck(p);
        if (!checkDeck(p, deck)) return true;

        HALF_SEATS.values().removeIf(sv -> sv.player.equals(p.getUUID()));             // one seat per player
        SEATS.values().removeIf(sv -> sv.player.equals(p.getUUID()));

        for (HalfSeat s : new ArrayList<>(HALF_SEATS.values())) {
            if (!s.dim.equals(dim) || s.facing != facing.getOpposite() || !facesEachOther(s.pos, s.facing, pos)) continue;
            ServerPlayer host = server.getPlayerList().getPlayer(s.player);
            if (host == null || DUELS.containsKey(host.getUUID()) || !ModNetwork.hasAddon(host)
                    || !near(host, dim, s.pos, TABLE_RANGE) || !near(p, dim, pos, TABLE_RANGE)) continue;
            HALF_SEATS.remove(seatKey(dim, s.pos));
            BlockPos mid = new BlockPos((s.pos.getX() + pos.getX()) / 2, s.pos.getY(), (s.pos.getZ() + pos.getZ()) / 2);
            startDuel(server, host, s.deck, p, deck, dim, mid, s.pos, pos);
            return true;
        }
        HALF_SEATS.put(key, new HalfSeat(p.getUUID(), dim, pos, facing, server.getTickCount() + CHALLENGE_TICKS * 2, deck));
        p.sendSystemMessage(Component.literal("You sit at your half of the playmat with your full Deck Box (" + DeckParts.cards(deck).size()
                + " cards). Your opponent right-clicks the half that faces yours, across the table (right-click again to leave).")
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** True if {@code to} is a playmat half in front of {@code from} (which faces {@code f}), the very next block ahead (face to face, no gap). */
    private static boolean facesEachOther(BlockPos from, Direction f, BlockPos to) {
        int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        int ahead = dx * f.getStepX() + dz * f.getStepZ();
        Direction r = f.getClockWise();
        int lateral = dx * r.getStepX() + dz * r.getStepZ();
        return ahead == 1 && lateral == 0;
    }

    /** The playmat half nearest to a player within {@code radius} blocks, or null. Used by /duel bot to find a table. */
    private static BlockPos nearestHalf(ServerPlayer p, int radius) {
        BlockPos c = p.blockPosition(), best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-radius, -2, -radius), c.offset(radius, 2, radius))) {
            if (!(p.level().getBlockState(q).getBlock() instanceof PlaymatBlock)) continue;
            double d = p.distanceToSqr(q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5);
            if (d < bestD) { bestD = d; best = q.immutable(); }
        }
        return best;
    }

    private static void startDuel(MinecraftServer server, ServerPlayer a, List<ItemStack> deckA,
                                  ServerPlayer b, List<ItemStack> deckB, ResourceKey<Level> dim, BlockPos table) {
        startDuel(server, a, deckA, b, deckB, dim, table, null, null);
    }

    /** matA / matB: the two playmat halves when the duel is played on the table in the world (null otherwise). */
    private static void startDuel(MinecraftServer server, ServerPlayer a, List<ItemStack> deckA,
                                  ServerPlayer b, List<ItemStack> deckB, ResourceKey<Level> dim, BlockPos table,
                                  BlockPos matA, BlockPos matB) {
        Duel d = new Duel(a.getUUID(), b.getUUID());
        d.dim = dim;
        d.table = table;
        boolean started;
        if (matA != null) TableMode.onMatchStart(a, b, matA, matB, false);   // before the first round, so the clients know the table
        started = ShowdownService.start(server, a, deckA, b, deckB, new ShowdownService.Listener() {
            @Override
            public void onFinished(MinecraftServer srv, ServerPlayer pa, ServerPlayer pb, ShowdownMatch.Result r) {
                DUELS.remove(d.a);
                DUELS.remove(d.b);
                TableMode.onMatchEnd(srv, d.a, d.b);
                finishShowdown(srv, d, pa, pb, r);
            }

            @Override
            public void onCancelled(MinecraftServer srv, String reason) {
                DUELS.remove(d.a);
                DUELS.remove(d.b);
                TableMode.onMatchEnd(srv, d.a, d.b);
            }
        });
        if (!started && matA != null) TableMode.onMatchEnd(server, d.a, d.b);
        if (!started) return;
        DUELS.put(d.a, d);
        DUELS.put(d.b, d);
    }

    private static void celebrate(MinecraftServer server, Duel d) {
        if (d.table != null && server.getLevel(d.dim) != null) {
            ServerLevel lvl = server.getLevel(d.dim);
            lvl.sendParticles(ParticleTypes.FIREWORK, d.table.getX() + 0.5, d.table.getY() + 1.2, d.table.getZ() + 0.5, 40, 0.5, 0.4, 0.5, 0.05);
            lvl.playSound(null, d.table, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    /** Fireworks at the playmat and the Showdown result in chat. */
    private static void finishShowdown(MinecraftServer server, Duel d, ServerPlayer pa, ServerPlayer pb, ShowdownMatch.Result r) {
        celebrate(server, d);
        if (pa == null && pb == null) return;
        String na = pa == null ? "?" : pa.getName().getString(), nb = pb == null ? (d.bot ? "Practice Bot" : "?") : pb.getName().getString();
        Component msg;
        if (r.outcome() == ShowdownMatch.Outcome.DRAW) {
            msg = Component.literal("Showdown finished: " + na + " and " + nb + " drew " + r.vpA() + "-" + r.vpB() + " VP!");
        } else {
            boolean aWon = r.outcome() == ShowdownMatch.Outcome.A_WINS;
            msg = Component.literal("Showdown finished: " + (aWon ? na : nb) + " beat " + (aWon ? nb : na) + " "
                    + Math.max(r.vpA(), r.vpB()) + "-" + Math.min(r.vpA(), r.vpB()) + " VP"
                    + (r.forfeitedBy() != null ? " (forfeit)" : "") + "!");
        }
        msg = msg.copy().withStyle(ChatFormatting.GOLD);
        if (pa != null) pa.sendSystemMessage(msg);
        if (pb != null) pb.sendSystemMessage(msg);
    }

    // ---------- commands (fallback, no playmat needed; still uses the held Deckbox) ----------
    public static int challenge(CommandSourceStack src, ServerPlayer target) throws CommandSyntaxException {
        ServerPlayer me = src.getPlayerOrException();
        if (me == target) { me.sendSystemMessage(Component.literal("You can't duel yourself.").withStyle(ChatFormatting.RED)); return 0; }
        if (DUELS.containsKey(me.getUUID()) || DUELS.containsKey(target.getUUID())) {
            me.sendSystemMessage(Component.literal("One of you is already in a duel.").withStyle(ChatFormatting.RED)); return 0;
        }
        if (!ModNetwork.hasAddon(me) || !ModNetwork.hasAddon(target)) {
            me.sendSystemMessage(Component.literal("Both players need the Cardbound Showdown addon installed.").withStyle(ChatFormatting.RED)); return 0;
        }
        List<ItemStack> deck = heldDeck(me);
        if (!checkDeck(me, deck)) return 0;

        CHALLENGES.put(target.getUUID(), new Challenge(me.getUUID(), src.getServer().getTickCount() + CHALLENGE_TICKS, deck));
        me.sendSystemMessage(Component.literal("Challenge sent to " + target.getName().getString() + ".").withStyle(ChatFormatting.GOLD));
        target.sendSystemMessage(Component.literal(me.getName().getString() + " challenges you to a Cardbound Showdown duel! Hold a Deckbox, then ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[Accept]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/duel accept"))))
                .append(Component.literal(" "))
                .append(Component.literal("[Decline]").withStyle(Style.EMPTY.withColor(ChatFormatting.RED).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/duel decline")))));
        return 1;
    }

    public static int accept(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer me = src.getPlayerOrException();
        Challenge c = CHALLENGES.get(me.getUUID());
        if (c == null) { me.sendSystemMessage(Component.literal("No pending challenge.").withStyle(ChatFormatting.RED)); return 0; }
        List<ItemStack> myDeck = heldDeck(me);
        if (!checkDeck(me, myDeck)) return 0;
        CHALLENGES.remove(me.getUUID());
        ServerPlayer other = src.getServer().getPlayerList().getPlayer(c.from);
        if (other == null || DUELS.containsKey(other.getUUID()) || DUELS.containsKey(me.getUUID())) {
            me.sendSystemMessage(Component.literal("That challenge is no longer valid.").withStyle(ChatFormatting.RED)); return 0;
        }
        startDuel(src.getServer(), other, c.deck, me, myDeck, me.level().dimension(), null);
        return 1;
    }

    /** {@code /duel bot}: a practice Showdown against the server's bot, for one player (hold a full Deck Box). */
    public static int practice(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer me = src.getPlayerOrException();
        if (DUELS.containsKey(me.getUUID())) {
            me.sendSystemMessage(Component.literal("You're already in a duel.").withStyle(ChatFormatting.RED)); return 0;
        }
        if (!ModNetwork.hasAddon(me)) {
            me.sendSystemMessage(Component.literal("Cardbound Showdown must be installed on your client to duel.").withStyle(ChatFormatting.RED)); return 0;
        }
        List<ItemStack> deck = heldDeck(me);
        if (!checkDeck(me, deck)) return 0;

        Duel d = new Duel(me.getUUID(), ShowdownService.BOT_ID);
        d.bot = true;
        // a playmat half within a few blocks becomes the table: the bot sits on the half across from it
        BlockPos half = nearestHalf(me, 4);
        if (half != null) {
            Direction f = me.level().getBlockState(half).getValue(PlaymatBlock.FACING);
            BlockPos botHalf = half.relative(f);
            boolean virtual = !(me.level().getBlockState(botHalf).getBlock() instanceof PlaymatBlock);
            TableMode.onMatchStart(me, null, half, botHalf, virtual);
        }
        boolean started = ShowdownService.startVsBot(src.getServer(), me, deck, new ShowdownService.Listener() {
            @Override
            public void onFinished(MinecraftServer srv, ServerPlayer pa, ServerPlayer pb, ShowdownMatch.Result r) {
                DUELS.remove(d.a);
                DUELS.remove(d.b);
                TableMode.onMatchEnd(srv, d.a, d.b);
                finishShowdown(srv, d, pa, pb, r);
            }

            @Override
            public void onCancelled(MinecraftServer srv, String reason) {
                DUELS.remove(d.a);
                DUELS.remove(d.b);
                TableMode.onMatchEnd(srv, d.a, d.b);
            }
        });
        if (!started) {
            TableMode.onMatchEnd(src.getServer(), d.a, d.b);
            return 0;
        }
        DUELS.put(d.a, d);
        DUELS.put(d.b, d);
        return 1;
    }

    public static int decline(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer me = src.getPlayerOrException();
        Challenge c = CHALLENGES.remove(me.getUUID());
        if (c == null) { me.sendSystemMessage(Component.literal("No pending challenge.").withStyle(ChatFormatting.RED)); return 0; }
        ServerPlayer other = src.getServer().getPlayerList().getPlayer(c.from);
        if (other != null) other.sendSystemMessage(Component.literal(me.getName().getString() + " declined your duel.").withStyle(ChatFormatting.GRAY));
        return 1;
    }

    // ---------- housekeeping ----------
    private static void cancel(MinecraftServer server, Duel d, String reason) {
        DUELS.remove(d.a);
        DUELS.remove(d.b);
        ShowdownService.cancel(server, d.a, reason);           // tells both players, closes the select screens
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ShowdownService.tick(e.getServer());       // selection timers, every tick
        if (e.getServer().getTickCount() % 20 == 0) tick(e.getServer());   // seats, challenges and table distance, once a second
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        CHALLENGES.entrySet().removeIf(e -> e.getValue().expire < now);
        SEATS.values().removeIf(sv -> sv.expire < now);
        HALF_SEATS.values().removeIf(sv -> sv.expire < now);
        if (DUELS.isEmpty()) return;
        for (Duel d : new HashSet<>(DUELS.values())) {
            if (d.table != null) {
                ServerPlayer pa = server.getPlayerList().getPlayer(d.a), pb = server.getPlayerList().getPlayer(d.b);
                if (pa == null || pb == null || !near(pa, d.dim, d.table, TABLE_RANGE + 4) || !near(pb, d.dim, d.table, TABLE_RANGE + 4)) {
                    cancel(server, d, "The duel was cancelled: a player left the playmat.");
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        CHALLENGES.remove(id);
        SEATS.values().removeIf(sv -> sv.player.equals(id));
        HALF_SEATS.values().removeIf(sv -> sv.player.equals(id));
        CHALLENGES.values().removeIf(c -> c.from.equals(id));
        Duel d = DUELS.get(id);
        if (d != null && e.getEntity().getServer() != null) {
            var server = e.getEntity().getServer();
            // leaving a Showdown match is a forfeit: the other player wins
            if (!ShowdownService.forfeit(server, id, e.getEntity().getName().getString() + " left the duel."))
                cancel(server, d, e.getEntity().getName().getString() + " left the duel.");
        }
    }
}
