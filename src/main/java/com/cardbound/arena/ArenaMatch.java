package com.cardbound.arena;

import com.cardbound.CardProfiles;
import com.cardbound.arena.location.LocationAbility;
import com.cardbound.arena.location.LocationContext;
import com.cardbound.arena.location.LocationDef;
import com.cardbound.arena.location.Locations;
import com.cardbound.arena.net.ArenaSyncPacket;
import com.cardbound.Cardbound;
import com.cardbound.api.AbilityDef;
import com.cardbound.api.AbilityDef.Effect;
import com.cardbound.api.AbilityDef.Timing;
import com.cardbound.api.ConditionCheck;
import com.cardbound.api.EffectContext;
import com.cardbound.api.EffectHandler;
import com.cardbound.api.TargetResolver;
import com.cardbound.api.CardProfile;
import com.cardbound.api.Unit;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * One 3-location card battle (Marvel Snap style), server side. Pure game state: no networking, no timers.
 * {@link ArenaService} owns the players/timers and calls into this. Part of the Cardbound (docs/ARENA.md).
 *
 * Each side brings its whole shuffled deck, starts with {@link #START_HAND} cards and draws {@link #DRAW_PER_TURN} after
 * every turn (never above {@link #MAX_HAND}). Every card has a COST, ATTACK, HEALTH and data-driven abilities
 * ({@link CardProfile}). A turn:
 *  1. DEPLOY (hidden): spend this turn's energy ({@link #energyForTurn}) on cards from your hand, then end the turn.
 *     Dropping a card onto your own revealed Mount makes it that Mount's rider.
 *  2. REVEAL: new cards flip, location abilities ({@code onReveal}) and Reveal abilities fire, riders merge into their Mount.
 *  3. BATTLE: every living card attacks (Swift cards first, then the rest); all hits of a step land together, then Battle
 *     effects (heal, thorns, statuses) apply together. Locations may pick targets and change damage; then their
 *     {@code afterAttacks} runs (heal / burn cards).
 *  4. DEFEAT: units at 0 HP are defeated; Defeat abilities fire in waves (max {@link #MAX_WAVES}); locations get {@code afterDefeats}.
 *  5. AFTERMATH: burn/poison tick, a unit killed by them is defeated, then Aftermath abilities fire.
 *  Defeated cards leave the board for their owner's graveyard. After the last turn each location is held by the side with
 *  more HP left standing; most locations wins (tie: most total HP left, then draw).
 */
public final class ArenaMatch {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int LOCATIONS = 3;
    public static final int SLOTS = 4;               // card slots per side per location (the UI supports 1-4)
    public static final int TURNS = 5;
    public static final int ENERGY_BONUS = 2;        // energy of turn t = t + ENERGY_BONUS
    public static final int MAX_WAVES = 3;           // Defeat chains stop after this many waves
    public static final int START_HAND = 7;          // cards in hand at the start
    public static final int DRAW_PER_TURN = 1;       // cards drawn after every turn...
    public static final int MAX_HAND = 7;            // ...but never above this many unplayed cards

    public static int energyForTurn(int turn) { return turn + ENERGY_BONUS; }

    public static final int PHASE_DEPLOY = 0, PHASE_BATTLE = 1, PHASE_CANCELLED = 2;   // PHASE_BATTLE = match is over, results are in

    /** Slot states in snapshots: nothing / enemy card not revealed yet / my card not revealed yet / revealed. */
    public static final int EMPTY = 0, HIDDEN = 1, PENDING = 2, REVEALED = 3;

    /** Status bits sent with every revealed unit (the client draws them as small icons). */
    public static final int F_SHIELD = 1, F_BURN = 2, F_POISON = 4, F_STUNNED = 8, F_MOUNTED = 16, F_RIDER_PENDING = 32;

    /** Client playback timing (ticks): stagger between hits, the lunge itself, and pauses before/after a location. */
    public static final int HIT_STAGGER = 7, LUNGE_T = 16, LOC_LEAD = 8, LOC_TAIL = 10, EFFECT_STAGGER = 3;

    /**
     * Ticks the client needs to play the combat of one location: {@code attacks} lunging hits, then the {@code effects}
     * (location abilities that heal or damage cards, recorded as hits without an attacker, atkSlot -1).
     */
    public static int locTicks(int attacks, int effects) {
        if (attacks + effects <= 0) return 0;
        int t = LOC_LEAD + LOC_TAIL;
        if (attacks > 0) t += (attacks - 1) * HIT_STAGGER + LUNGE_T;
        if (effects > 0) t += 8 + effects * EFFECT_STAGGER;
        return t;
    }

    /** Ticks the clients need to play the latest round (used for the turn timer). */
    public int combatTicks() {
        int[] atk = new int[LOCATIONS], eff = new int[LOCATIONS];
        for (Hit h : lastHits) { if (h.atkSlot() < 0) eff[h.loc()]++; else atk[h.loc()]++; }
        int t = 10;
        for (int l = 0; l < LOCATIONS; l++) t += locTicks(atk[l], eff[l]);
        return t;
    }

    /** A card on the board. */
    public static final class Fighter implements Unit {
        public final int side, handIdx;
        public final ItemStack stack;
        public int loc, slot, atk, hp, maxHp, burn, age;
        public int hpAtRoundStart;                    // HP when the current combat round began (location abilities: "most/least HP" targeting)
        public final List<AbilityDef> abilities = new ArrayList<>();
        public boolean revealed, shield, stunned, stunNext, poison, reviveUsed, mounted, defeated;
        boolean hookSeen;                              // already passed to a location's afterDefeats
        public int riderHand = -1;                    // >= 0: a card was dropped onto this Mount this turn and merges at Reveal
        public ItemStack rider = ItemStack.EMPTY;     // the pending or merged rider (for tooltips)
        Fighter killer;
        public final Map<String, Integer> statuses = new HashMap<>();   // custom statuses added by addons (turns left)

        Fighter(int side, int handIdx, ItemStack stack, int loc, int slot) {
            this.side = side; this.handIdx = handIdx; this.stack = stack; this.loc = loc; this.slot = slot;
            CardProfile p = CardProfiles.profile(stack);
            this.atk = p.attack(); this.hp = p.health(); this.maxHp = p.health();
            this.abilities.addAll(p.abilities());
        }

        public boolean alive() { return hp > 0; }

        boolean passive(String name) {
            for (AbilityDef a : abilities) if (a.timing == Timing.PASSIVE && name.equals(a.passive)) return true;
            return false;
        }

        // ----- Unit: the view custom effects from addons get -----
        @Override public int side() { return side; }
        @Override public int location() { return loc; }
        @Override public int slot() { return slot; }
        @Override public int attack() { return atk; }
        @Override public int health() { return hp; }
        @Override public int maxHealth() { return maxHp; }
        @Override public ItemStack card() { return stack; }
        @Override public void addAttack(int delta) { atk = Math.max(0, atk + delta); }
        @Override public void addHealth(int delta) { hp = Math.max(0, hp + delta); maxHp = Math.max(1, maxHp + delta); }
        @Override public void heal(int amount) { if (alive() && amount > 0) hp = Math.min(maxHp, hp + amount); }
        @Override public void damage(int amount, Unit cause) {
            if (!alive() || amount <= 0) return;
            int before = hp;
            hp = Math.max(0, hp - amount);
            if (hp == 0 && before > 0 && killer == null && cause instanceof Fighter f) killer = f;
        }
        @Override public boolean hasPassive(String keyword) { return passive(keyword); }
        @Override public boolean hasAbility(ResourceLocation id) {
            for (AbilityDef a : abilities) if (a.id.equals(id)) return true;
            return false;
        }
        @Override public boolean hasStatus(String id) { return statusTurns(id) > 0; }
        @Override public int statusTurns(String id) {
            return switch (id) {
                case "burn" -> burn;
                case "poison" -> poison ? 99 : 0;
                case "stun" -> stunNext ? 1 : 0;
                case "shield" -> shield ? 1 : 0;
                default -> statuses.getOrDefault(id, 0);
            };
        }
        @Override public void setStatus(String id, int turns) {
            switch (id) {
                case "burn" -> burn = Math.max(0, turns);
                case "poison" -> poison = turns > 0;
                case "stun" -> stunNext = turns > 0;
                case "shield" -> shield = turns > 0;
                default -> { if (turns <= 0) statuses.remove(id); else statuses.put(id, turns); }
            }
        }
    }

    public static final class Side {
        public final List<ItemStack> deck;                        // draw pile, next card = index 0
        public final List<ItemStack> hand = new ArrayList<>();    // every card drawn so far, in draw order (append-only, so hand indices stay valid)
        public final List<ItemStack> graveyard = new ArrayList<>();
        final Fighter[][] board = new Fighter[LOCATIONS][SLOTS];   // null = empty slot
        final boolean[] used;                                      // hand index -> already played this match
        int spent;
        boolean ready;

        Side(List<ItemStack> fullDeck, Random rng) {
            this.deck = new ArrayList<>(fullDeck);
            Collections.shuffle(this.deck, rng);
            this.used = new boolean[this.deck.size()];
        }

        /** Unplayed cards in hand. */
        public int inHand() {
            int n = 0;
            for (int i = 0; i < hand.size(); i++) if (!used[i]) n++;
            return n;
        }

        void draw() {
            if (deck.isEmpty() || inHand() >= MAX_HAND) return;
            hand.add(deck.remove(0));
        }

        int living(int loc) {
            int n = 0;
            for (Fighter f : board[loc]) if (f != null && f.alive()) n++;
            return n;
        }

        int hpAt(int loc) {
            int sum = 0;
            for (Fighter f : board[loc]) if (f != null && f.revealed && f.alive()) sum += f.hp;
            return sum;
        }
    }

    /**
     * One attack. attacker: 0 = player A, 1 = player B. {@code dmg} is the damage that really landed (0 = blocked).
     * A LOCATION EFFECT (heal, burn) is recorded the same way with atkSlot = -1 and tgtLoc = loc: dmg above 0 hurts the card,
     * dmg below 0 heals it, and "attacker" is the side that does NOT own the target card (so clients can tell whose card it is).
     */
    public record Hit(int loc, int attacker, int atkSlot, int tgtLoc, int tgtSlot, int dmg, int hpBefore, int hpAfter) {}

    /** A card defeated this turn (already moved to its owner's graveyard, its slot is free). side: 0 = A, 1 = B. */
    public record Death(int loc, int side, int slot, ItemStack stack, int atk, int maxHp, List<String> abilities, int flags, ItemStack rider) {}

    public record LocResult(int hpA, int hpB, int outcomeA) {}
    public record MatchResult(List<LocResult> locations, int outcomeA) {}

    public final List<LocationDef> locations;
    public final Side[] sides = new Side[2];                      // 0 = player A, 1 = player B
    public int turn = 1;
    public int phase = PHASE_DEPLOY;
    public int round = 0;                                         // number of combat rounds fought so far
    public List<Hit> lastHits = List.of();                        // what happened in the most recent round
    public List<Death> lastDeaths = List.of();                    // who was defeated in the most recent round
    public MatchResult result;
    private List<Hit> roundHits = new ArrayList<>();              // collected while a round is being resolved

    /** Each side brings its whole deck; it is shuffled here and the opening hand is drawn. */
    public ArenaMatch(List<ItemStack> deckA, List<ItemStack> deckB, Random rng) {
        this.locations = new ArrayList<>(Locations.pick(LOCATIONS, rng));
        sides[0] = new Side(deckA, rng);
        sides[1] = new Side(deckB, rng);
        for (Side side : sides) for (int i = 0; i < START_HAND; i++) side.draw();
    }

    // ---------- player actions (return true if the board changed) ----------
    public int energyLeft(int s) { return Math.max(0, energyForTurn(turn) - sides[s].spent); }

    /** Usable card slots per side at a location (the Cave only allows 2). */
    public int slotLimit(int loc) {
        try {
            return Math.max(1, Math.min(SLOTS, locations.get(loc).ability().slots()));
        } catch (RuntimeException ex) {
            LOGGER.warn("Location ability {} failed in slots()", locations.get(loc).id(), ex);
            return SLOTS;
        }
    }

    /** Max living units one side may have at a location: the location's slot limit, or less while a revealed Contain unit is alive there. */
    public int capacity(int loc) {
        int cap = slotLimit(loc);
        for (Side side : sides)
            for (Fighter f : side.board[loc])
                if (f != null && f.revealed && f.alive() && f.passive("contain")) cap = Math.min(cap, passiveValue(f, "contain", 2));
        return cap;
    }

    private static int passiveValue(Fighter f, String name, int dflt) {
        for (AbilityDef a : f.abilities) if (a.timing == Timing.PASSIVE && name.equals(a.passive)) return a.value > 0 ? a.value : dflt;
        return dflt;
    }

    private int freeSlot(Side side, int loc) {
        for (int k = 0; k < slotLimit(loc); k++) if (side.board[loc][k] == null || !side.board[loc][k].alive()) return k;
        return -1;
    }

    /**
     * Deploy hand card {@code handIdx} to location {@code loc}. {@code slot} < 0 = first free slot. If {@code slot} holds
     * one of your own revealed Mounts the card rides it instead (a Mount can never be a rider; one rider per Mount).
     */
    public boolean deploy(int s, int handIdx, int loc, int slot) {
        Side me = sides[s];
        if (phase != PHASE_DEPLOY || me.ready) return false;
        if (handIdx < 0 || handIdx >= me.hand.size() || me.used[handIdx]) return false;
        if (loc < 0 || loc >= LOCATIONS) return false;
        ItemStack card = me.hand.get(handIdx);
        CardProfile pr = CardProfiles.profile(card);
        if (pr.cost() > energyLeft(s)) return false;

        if (slot >= 0 && slot < SLOTS) {
            Fighter m = me.board[loc][slot];
            if (m != null && m.revealed && m.alive()) {
                if (!m.passive("mount") || m.mounted || m.riderHand >= 0) return false;
                if (pr.hasPassive("mount")) return false;
                m.riderHand = handIdx;
                m.rider = card;
                me.used[handIdx] = true;
                me.spent += pr.cost();
                return true;
            }
        }
        int k = (slot >= 0 && slot < slotLimit(loc) && (me.board[loc][slot] == null || !me.board[loc][slot].alive())) ? slot : freeSlot(me, loc);
        if (k < 0 || me.living(loc) >= capacity(loc)) return false;
        me.board[loc][k] = new Fighter(s, handIdx, card, loc, k);
        me.used[handIdx] = true;
        me.spent += pr.cost();
        return true;
    }

    /** Take back a card deployed this turn (or a rider waiting on a Mount); the energy comes back. */
    public boolean retract(int s, int loc, int slot) {
        Side me = sides[s];
        if (phase != PHASE_DEPLOY || me.ready || loc < 0 || loc >= LOCATIONS || slot < 0 || slot >= SLOTS) return false;
        Fighter f = me.board[loc][slot];
        if (f == null) return false;
        if (!f.revealed) {
            me.board[loc][slot] = null;
            me.used[f.handIdx] = false;
            me.spent -= CardProfiles.profile(f.stack).cost();
            return true;
        }
        if (f.riderHand >= 0 && !f.mounted) {
            me.used[f.riderHand] = false;
            me.spent -= CardProfiles.profile(f.rider).cost();
            f.riderHand = -1;
            f.rider = ItemStack.EMPTY;
            return true;
        }
        return false;
    }

    public boolean endTurn(int s) {
        if (phase != PHASE_DEPLOY || sides[s].ready) return false;
        sides[s].ready = true;
        return true;
    }

    public boolean bothReady() { return sides[0].ready && sides[1].ready; }
    public boolean isLastTurn() { return turn >= TURNS; }

    /**
     * Both players ended the turn: Reveal, Battle, Defeat, Aftermath, defeated cards go to the graveyard, then both draw and
     * the next turn starts (or the match ends after the last turn).
     */
    public void advance() {
        roundHits = new ArrayList<>();
        reveal();
        battle();
        locationsAfterAttacks();
        defeat(MAX_WAVES);
        locationsAfterDefeats();
        aftermath();
        sweepToGraveyard();
        lastHits = List.copyOf(roundHits);
        round++;

        if (isLastTurn()) {
            phase = PHASE_BATTLE;
            result = decide();
            return;
        }
        turn++;
        for (Side side : sides) {
            side.ready = false;
            side.spent = 0;
            for (int i = 0; i < DRAW_PER_TURN; i++) side.draw();
        }
    }

    // ---------- lookups ----------
    /** Revealed living units of one side at one location, in slot order. */
    private List<Fighter> livingList(int side, int loc) {
        List<Fighter> out = new ArrayList<>();
        for (Fighter f : sides[side].board[loc]) if (f != null && f.revealed && f.alive()) out.add(f);
        return out;
    }

    private List<Fighter> resolveTargets(String target, Fighter src, Fighter other, Effect effect) {
        List<Fighter> out = new ArrayList<>();
        switch (target) {
            case "self" -> out.add(src);
            case "adjacent_allies" -> {
                List<Fighter> al = livingList(src.side, src.loc);
                int i = al.indexOf(src);
                if (i >= 0) {
                    if (i > 0) out.add(al.get(i - 1));
                    if (i + 1 < al.size()) out.add(al.get(i + 1));
                }
            }
            case "allies_here" -> out.addAll(livingList(src.side, src.loc));
            case "other_allies_here" -> { for (Fighter f : livingList(src.side, src.loc)) if (f != src) out.add(f); }
            case "strongest_enemy_here" -> {
                Fighter best = null;
                for (Fighter f : livingList(1 - src.side, src.loc))
                    if (best == null || f.atk > best.atk || (f.atk == best.atk && f.hp > best.hp)) best = f;
                if (best != null) out.add(best);
            }
            case "weakest_enemy_here" -> {
                Fighter best = null;
                for (Fighter f : livingList(1 - src.side, src.loc)) if (best == null || f.hp < best.hp) best = f;
                if (best != null) out.add(best);
            }
            case "all_enemies_here" -> out.addAll(livingList(1 - src.side, src.loc));
            case "weakest_enemy_anywhere" -> {
                Fighter best = null;
                for (int l = 0; l < LOCATIONS; l++)
                    for (Fighter f : livingList(1 - src.side, l)) if (best == null || f.hp < best.hp) best = f;
                if (best != null) out.add(best);
            }
            case "hit_target", "attacker", "killer" -> { if (other != null) out.add(other); }
            default -> {                                           // a custom target registered by an addon
                TargetResolver custom = Cardbound.target(target);
                if (custom != null) {
                    try {
                        for (Unit u : custom.resolve(new Ctx(src, other, 0, effect, List.of()))) if (u instanceof Fighter f) out.add(f);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("Cardbound: custom target {} failed: {}", target, ex.toString());
                    }
                }
            }
        }
        return out;
    }

    // ---------- effects ----------
    /** Resolves an ability's targets NOW and queues the changes, so everything of one step lands together. */
    private void queueEffects(Fighter src, AbilityDef ab, Fighter other, int dealt, List<Runnable> queue) {
        for (Effect e : ab.effects) {
            if (e.action().equals("revive") || e.action().equals("attack_bonus")) continue;   // handled where they apply
            if (e.action().equals("shift")) { queue.add(() -> shift(src)); continue; }
            List<Fighter> targets = resolveTargets(e.target(), src, other, e);
            queue.add(() -> apply(e, src, other, targets, dealt));
        }
    }

    private void apply(Effect e, Fighter src, Fighter other, List<Fighter> targets, int dealt) {
        int amount = e.amountIsDamage() ? dealt : e.amount();
        switch (e.action()) {
            case "buff" -> {
                for (Fighter t : targets) {
                    t.atk = Math.max(0, t.atk + e.attack());
                    if (e.health() != 0) { t.hp = Math.max(0, t.hp + e.health()); t.maxHp += e.health(); }
                }
            }
            case "damage" -> {
                for (Fighter t : targets) {
                    if (!t.alive()) continue;
                    t.hp = Math.max(0, t.hp - amount);
                    if (t.hp == 0 && t.killer == null) t.killer = src;
                }
            }
            case "heal" -> { for (Fighter t : targets) if (t.alive()) t.hp = Math.min(t.maxHp, t.hp + amount); }
            case "status" -> {
                for (Fighter t : targets) {
                    switch (e.status()) {
                        case "burn" -> t.burn = Math.max(t.burn, e.turns() > 0 ? e.turns() : 2);
                        case "poison" -> t.poison = true;
                        case "stun" -> t.stunNext = true;
                        case "shield" -> t.shield = true;
                        default -> { }
                    }
                }
            }
            default -> {                                           // a custom action registered by an addon
                EffectHandler custom = Cardbound.action(e.action());
                if (custom != null) {
                    try {
                        custom.apply(new Ctx(src, other, dealt, e, targets));
                    } catch (RuntimeException ex) {
                        LOGGER.warn("Cardbound: custom action {} failed: {}", e.action(), ex.toString());
                    }
                }
            }
        }
    }

    /** What custom effects from addons see. */
    private final class Ctx implements EffectContext {
        private final Fighter src, other;
        private final int dealt;
        private final Effect effect;
        private final List<Unit> targets = new ArrayList<>();

        Ctx(Fighter src, Fighter other, int dealt, Effect effect, List<Fighter> targets) {
            this.src = src; this.other = other; this.dealt = dealt; this.effect = effect;
            this.targets.addAll(targets);
        }

        @Override public Unit source() { return src; }
        @Override public List<Unit> targets() { return targets; }
        @Override public Unit other() { return other; }
        @Override public int dealt() { return dealt; }
        @Override public JsonObject params() { return effect != null ? effect.raw() : new JsonObject(); }
        @Override public int intParam(String key, int dflt) {
            JsonObject p = params();
            try { return p.has(key) ? p.get(key).getAsInt() : dflt; } catch (RuntimeException ex) { return dflt; }
        }
        @Override public String stringParam(String key, String dflt) {
            JsonObject p = params();
            return p.has(key) && p.get(key).isJsonPrimitive() ? p.get(key).getAsString() : dflt;
        }
        @Override public List<Unit> unitsAt(int location, int side) {
            if (location < 0 || location >= LOCATIONS || side < 0 || side > 1) return List.of();
            return new ArrayList<Unit>(livingList(side, location));
        }
        @Override public int locationCount() { return LOCATIONS; }
    }

    private boolean conditionHolds(Effect e, Fighter a, Fighter t) {
        String c = e.condition();
        if (c.isEmpty()) return true;
        if (c.equals("target_has_more_health")) return t.hp > a.hp;
        ConditionCheck custom = Cardbound.condition(c);
        if (custom == null) return false;
        try {
            return custom.test(new Ctx(a, t, 0, e, List.of()));
        } catch (RuntimeException ex) {
            LOGGER.warn("Cardbound: custom condition {} failed: {}", c, ex.toString());
            return false;
        }
    }

    /** Move a unit to the other location where its side is most behind (needs room there). */
    private void shift(Fighter f) {
        if (!f.alive()) return;
        Side me = sides[f.side];
        int bestLoc = -1, bestDiff = Integer.MAX_VALUE;
        for (int l = 0; l < LOCATIONS; l++) {
            if (l == f.loc || me.living(l) >= capacity(l) || freeSlot(me, l) < 0) continue;
            int diff = me.hpAt(l) - sides[1 - f.side].hpAt(l);
            if (diff < bestDiff) { bestDiff = diff; bestLoc = l; }
        }
        if (bestLoc < 0) return;
        me.board[f.loc][f.slot] = null;
        int k = freeSlot(me, bestLoc);
        me.board[bestLoc][k] = f;
        f.loc = bestLoc;
        f.slot = k;
    }

    // ---------- 2. reveal ----------
    private void reveal() {
        List<Fighter> fresh = new ArrayList<>();
        for (Side side : sides)
            for (Fighter[] row : side.board)
                for (Fighter f : row) if (f != null && !f.revealed) { f.revealed = true; fresh.add(f); }
        for (Fighter f : fresh) {                                  // the location may change a freshly flipped card (not animated)
            try {
                locations.get(f.loc).ability().onReveal(new LocCtx(f.loc), f);
            } catch (RuntimeException ex) {
                LOGGER.warn("Location ability {} failed in onReveal()", locations.get(f.loc).id(), ex);
            }
        }

        List<Object[]> fire = new ArrayList<>();                   // {source, ability}
        for (Fighter f : fresh) {
            if (f.passive("shield")) f.shield = true;
            for (AbilityDef a : f.abilities) if (a.timing == Timing.REVEAL) fire.add(new Object[]{f, a});
        }
        for (Side side : sides)                                    // riders merge into their Mount; their Reveal abilities fire from it
            for (Fighter[] row : side.board)
                for (Fighter m : row) {
                    if (m == null || !m.alive() || m.riderHand < 0 || m.mounted) continue;
                    CardProfile rp = CardProfiles.profile(m.rider);
                    m.atk += rp.attack();
                    m.hp += rp.health();
                    m.maxHp += rp.health();
                    m.mounted = true;
                    m.riderHand = -1;
                    for (AbilityDef a : rp.abilities()) {
                        if (!m.abilities.contains(a)) m.abilities.add(a);
                        if (a.timing == Timing.PASSIVE && "shield".equals(a.passive)) m.shield = true;
                        if (a.timing == Timing.REVEAL) fire.add(new Object[]{m, a});
                    }
                }
        List<Runnable> queue = new ArrayList<>();
        for (Object[] fa : fire) queueEffects((Fighter) fa[0], (AbilityDef) fa[1], null, 0, queue);
        queue.forEach(Runnable::run);
    }

    // ---------- 3. battle ----------
    private record Post(Fighter attacker, Fighter target, int dealt) {}

    private Fighter targetFor(Fighter a) {
        List<Fighter> en = livingList(1 - a.side, a.loc);
        if (!en.isEmpty()) {
            for (Fighter x : en) if (x.passive("taunt")) return x;     // a Taunt beats the location's targeting rule
            try {
                Fighter pick = locations.get(a.loc).ability().pickTarget(new LocCtx(a.loc), a, List.copyOf(en));
                if (pick != null && en.contains(pick)) return pick;
            } catch (RuntimeException ex) {
                LOGGER.warn("Location ability {} failed in pickTarget()", locations.get(a.loc).id(), ex);
            }
            List<Fighter> mine = livingList(a.side, a.loc);
            int i = Math.max(0, mine.indexOf(a));
            return i < en.size() ? en.get(i) : en.get(0);
        }
        if (a.passive("snipe")) {                                   // nothing here: hit the weakest enemy somewhere else
            Fighter best = null;
            for (int l = 0; l < LOCATIONS; l++)
                if (l != a.loc) for (Fighter f : livingList(1 - a.side, l)) if (best == null || f.hp < best.hp) best = f;
            return best;
        }
        return null;
    }

    private int attackBonus(Fighter a, Fighter t) {
        int bonus = 0;
        for (AbilityDef ab : a.abilities) {
            if (ab.timing != Timing.BATTLE || !"before_attack".equals(ab.when)) continue;
            for (Effect e : ab.effects) {
                if (!e.action().equals("attack_bonus")) continue;
                if (conditionHolds(e, a, t)) bonus += e.amount();
            }
        }
        return bonus;
    }

    private void queueBattle(Fighter src, Fighter other, String when, int dealt, List<Runnable> queue) {
        for (AbilityDef ab : src.abilities)
            if (ab.timing == Timing.BATTLE && when.equals(ab.when)) queueEffects(src, ab, other, dealt, queue);
    }

    private int locationDamage(Fighter a, Fighter t, int dmg) {
        try {
            return Math.max(0, locations.get(a.loc).ability().modifyDamage(new LocCtx(a.loc), a, t, dmg));
        } catch (RuntimeException ex) {
            LOGGER.warn("Location ability {} failed in modifyDamage()", locations.get(a.loc).id(), ex);
            return dmg;
        }
    }

    private void battle() {
        List<Hit> hits = roundHits;
        for (Side side : sides)
            for (Fighter[] row : side.board) for (Fighter f : row) if (f != null && f.alive()) f.hpAtRoundStart = f.hp;
        for (int step = 0; step < 2; step++) {                      // step 0: Swift units hit first; step 1: everyone else
            boolean swiftStep = step == 0;
            List<Fighter> attackers = new ArrayList<>();
            for (int l = 0; l < LOCATIONS; l++)
                for (int k = 0; k < SLOTS; k++)
                    for (int s = 0; s < 2; s++) {
                        Fighter f = sides[s].board[l][k];
                        if (f != null && f.revealed && f.alive() && !f.stunned && f.passive("swift") == swiftStep) attackers.add(f);
                    }
            List<Fighter> targets = new ArrayList<>();
            List<Integer> damage = new ArrayList<>();
            for (Fighter a : attackers) {
                Fighter t = targetFor(a);
                targets.add(t);
                damage.add(t == null ? 0 : locationDamage(a, t, Math.max(0, a.atk + attackBonus(a, t))));
            }
            List<Post> post = new ArrayList<>();
            for (int i = 0; i < attackers.size(); i++) {            // 1) every hit of this step lands together
                Fighter a = attackers.get(i), t = targets.get(i);
                if (t == null) continue;
                int dmg = damage.get(i), before = t.hp, dealt;
                if (t.shield && dmg > 0) { t.shield = false; dealt = 0; }
                else {
                    t.hp = Math.max(0, t.hp - dmg);
                    dealt = before - t.hp;
                    if (t.hp == 0 && before > 0 && t.killer == null) t.killer = a;
                }
                hits.add(new Hit(a.loc, a.side, a.slot, t.loc, t.slot, dealt, before, t.hp));
                if (dealt > 0) post.add(new Post(a, t, dealt));
            }
            List<Runnable> queue = new ArrayList<>();               // 2) then Battle effects (heal, thorns, statuses) apply together
            for (Post p : post) {
                queueBattle(p.attacker(), p.target(), "attack", p.dealt(), queue);
                queueBattle(p.target(), p.attacker(), "hit", p.dealt(), queue);
            }
            queue.forEach(Runnable::run);
        }
    }

    // ---------- locations: end of battle / after defeats ----------
    private void locationsAfterAttacks() {
        for (int l = 0; l < LOCATIONS; l++) {
            try {
                locations.get(l).ability().afterAttacks(new LocCtx(l));
            } catch (RuntimeException ex) {
                LOGGER.warn("Location ability {} failed in afterAttacks()", locations.get(l).id(), ex);
            }
        }
    }

    /** Tells each location which cards were just defeated there, then resolves anything its ability killed (hurt in a hook). */
    private void locationsAfterDefeats() {
        boolean any = false;
        for (int l = 0; l < LOCATIONS; l++) {
            List<Fighter> fallen = new ArrayList<>();
            for (Side side : sides)
                for (Fighter f : side.board[l]) if (f != null && f.defeated && !f.alive() && !f.hookSeen) { f.hookSeen = true; fallen.add(f); }
            if (fallen.isEmpty()) continue;
            any = true;
            try {
                locations.get(l).ability().afterDefeats(new LocCtx(l), List.copyOf(fallen));
            } catch (RuntimeException ex) {
                LOGGER.warn("Location ability {} failed in afterDefeats()", locations.get(l).id(), ex);
            }
        }
        if (any) defeat(1);                                         // cards killed from inside a hook are defeated right away
    }

    /** What a location ability gets to see and do; heals/hurts are recorded as effect hits for the client to animate. */
    private final class LocCtx implements LocationContext {
        private final int loc;

        LocCtx(int loc) { this.loc = loc; }

        @Override public int location() { return loc; }
        @Override public int turn() { return turn; }
        @Override public int round() { return round + 1; }
        @Override public List<Fighter> fighters(int side) { return livingList(side, loc); }

        @Override
        public void heal(Fighter f, int amount) {
            if (f == null || amount <= 0 || !f.revealed || !f.alive() || f.hp >= f.maxHp) return;
            int before = f.hp;
            f.hp = Math.min(f.maxHp, f.hp + amount);
            roundHits.add(new Hit(loc, 1 - f.side, -1, loc, f.slot, -(f.hp - before), before, f.hp));
        }

        @Override
        public void hurt(Fighter f, int amount) {
            if (f == null || amount <= 0 || !f.revealed || !f.alive()) return;
            int before = f.hp;
            f.hp = Math.max(0, f.hp - amount);
            roundHits.add(new Hit(loc, 1 - f.side, -1, loc, f.slot, before - f.hp, before, f.hp));
        }
    }

    // ---------- 4. defeat ----------
    private boolean revive(Fighter f) {
        for (AbilityDef ab : f.abilities) {
            if (ab.timing != Timing.DEFEAT) continue;
            for (Effect e : ab.effects) {
                if (!e.action().equals("revive")) continue;
                f.hp = Math.max(1, e.health() > 0 ? e.health() : 1);
                f.maxHp = Math.max(f.maxHp, f.hp);
                f.reviveUsed = true;
                f.killer = null;
                return true;
            }
        }
        return false;
    }

    private void defeat(int maxWaves) {
        for (int wave = 0; wave < maxWaves; wave++) {
            List<Fighter> dead = new ArrayList<>();
            for (Side side : sides)
                for (Fighter[] row : side.board)
                    for (Fighter f : row) if (f != null && f.revealed && !f.alive() && !f.defeated) dead.add(f);
            if (dead.isEmpty()) return;
            List<Fighter> gone = new ArrayList<>();
            for (Fighter f : dead) if (f.reviveUsed || !revive(f)) gone.add(f);
            List<Runnable> queue = new ArrayList<>();
            for (Fighter f : gone) {
                f.defeated = true;
                for (AbilityDef ab : f.abilities) if (ab.timing == Timing.DEFEAT) queueEffects(f, ab, f.killer, 0, queue);
            }
            queue.forEach(Runnable::run);
        }
    }

    // ---------- 5. aftermath ----------
    private void aftermath() {
        for (Side side : sides)
            for (Fighter[] row : side.board)
                for (Fighter f : row) {
                    if (f == null || !f.revealed || !f.alive()) continue;
                    if (f.burn > 0) { f.hp = Math.max(0, f.hp - 1); f.burn--; }
                    if (f.poison) f.hp = Math.max(0, f.hp - 1);
                }
        defeat(1);                                                  // a unit killed by burn or poison is defeated right away
        List<Runnable> queue = new ArrayList<>();
        for (Side side : sides)
            for (Fighter[] row : side.board)
                for (Fighter f : row) {
                    if (f == null || !f.revealed || !f.alive()) continue;
                    for (AbilityDef ab : f.abilities) if (ab.timing == Timing.AFTERMATH) queueEffects(f, ab, null, 0, queue);
                }
        queue.forEach(Runnable::run);
        for (Side side : sides)
            for (Fighter[] row : side.board)
                for (Fighter f : row) {
                    if (f == null || !f.revealed || !f.alive()) continue;
                    f.age++;
                    f.statuses.replaceAll((k, v) -> v - 1);          // custom statuses count down
                    f.statuses.values().removeIf(v -> v <= 0);
                    f.stunned = f.stunNext;                         // a stun lands on the NEXT turn's attack
                    f.stunNext = false;
                }
    }

    // ---------- graveyard ----------
    /**
     * End of the turn: every defeated card (and the rider it carried) leaves the board for its owner's graveyard and its slot is free.
     * The clients get a {@link Death} for each so they can finish the fall animation before the card flies to the pile.
     */
    private void sweepToGraveyard() {
        List<Death> deaths = new ArrayList<>();
        for (int s = 0; s < 2; s++)
            for (int l = 0; l < LOCATIONS; l++)
                for (int k = 0; k < SLOTS; k++) {
                    Fighter f = sides[s].board[l][k];
                    if (f == null || f.alive()) continue;
                    deaths.add(new Death(l, s, k, f.stack, f.atk, f.maxHp, abilityIds(f), flagsOf(f, false), f.mounted ? f.rider : ItemStack.EMPTY));
                    sides[s].graveyard.add(f.stack);
                    if (f.mounted && !f.rider.isEmpty()) sides[s].graveyard.add(f.rider);
                    sides[s].board[l][k] = null;
                }
        lastDeaths = deaths;
    }

    // ---------- end of match ----------
    private MatchResult decide() {
        List<LocResult> out = new ArrayList<>();
        int winsA = 0, winsB = 0, hpA = 0, hpB = 0;
        for (int l = 0; l < LOCATIONS; l++) {
            int a = sides[0].hpAt(l), b = sides[1].hpAt(l);
            int o = Integer.compare(a, b);
            if (o > 0) winsA++; else if (o < 0) winsB++;
            hpA += a; hpB += b;
            out.add(new LocResult(a, b, o));
        }
        int overall = winsA != winsB ? Integer.compare(winsA, winsB) : Integer.compare(hpA, hpB);
        return new MatchResult(out, overall);
    }

    // ---------- what each player is allowed to see ----------
    private static List<String> abilityIds(Fighter f) {
        List<String> ids = new ArrayList<>();
        for (AbilityDef a : f.abilities) ids.add(a.id.toString());
        return ids;
    }

    private static int flagsOf(Fighter f, boolean riderPending) {
        return (f.shield ? F_SHIELD : 0) | (f.burn > 0 ? F_BURN : 0) | (f.poison ? F_POISON : 0)
                | (f.stunned ? F_STUNNED : 0) | (f.mounted ? F_MOUNTED : 0) | (riderPending ? F_RIDER_PENDING : 0);
    }

    private static ArenaSyncPacket.Slot slotOf(Fighter f, boolean mine) {
        if (f == null) return ArenaSyncPacket.Slot.EMPTY;
        if (!f.revealed) {
            return mine ? new ArenaSyncPacket.Slot(PENDING, f.stack, 0, 0, 0, List.of(), 0, ItemStack.EMPTY)
                    : ArenaSyncPacket.Slot.EMPTY;               // unrevealed enemy: no card, and no hint WHERE it was deployed
        }
        boolean pending = mine && f.riderHand >= 0;
        return new ArenaSyncPacket.Slot(REVEALED, f.stack, f.atk, f.hp, f.maxHp, abilityIds(f), flagsOf(f, pending),
                (f.mounted || pending) ? f.rider : ItemStack.EMPTY);
    }

    /** Snapshot for player {@code viewer} (0 = A, 1 = B). The opponent's cards deployed this turn are not sent at all (they look like empty slots). */
    public ArenaSyncPacket snapshot(int viewer, String opponent, int ticksLeft) {
        Side me = sides[viewer], opp = sides[1 - viewer];
        List<ArenaSyncPacket.Loc> locs = new ArrayList<>();
        for (int l = 0; l < LOCATIONS; l++) {
            ArenaSyncPacket.Slot[] mine = new ArenaSyncPacket.Slot[SLOTS], theirs = new ArenaSyncPacket.Slot[SLOTS];
            for (int k = 0; k < SLOTS; k++) {
                mine[k] = slotOf(me.board[l][k], true);
                theirs[k] = slotOf(opp.board[l][k], false);
            }
            LocationDef d = locations.get(l);
            locs.add(new ArenaSyncPacket.Loc(d.id().toString(), d.name(), d.description(), d.sceneTheme(), d.abilityTitle(), d.abilityText(),
                    slotLimit(l), mine, theirs));
        }
        List<ArenaSyncPacket.Hit> hits = new ArrayList<>();
        for (Hit h : lastHits) {
            hits.add(new ArenaSyncPacket.Hit(h.loc(), h.attacker() == viewer, h.atkSlot(), h.tgtLoc(), h.tgtSlot(), h.dmg(), h.hpBefore(), h.hpAfter()));
        }
        List<ArenaSyncPacket.Death> deaths = new ArrayList<>();
        for (Death d : lastDeaths) {
            deaths.add(new ArenaSyncPacket.Death(d.loc(), d.side() == viewer, d.slot(), d.stack(), d.atk(), d.maxHp(), d.abilities(), d.flags(), d.rider()));
        }
        List<ArenaSyncPacket.Result> results = new ArrayList<>();
        int overall = 0;
        if (result != null) {
            for (LocResult r : result.locations()) {
                results.add(viewer == 0 ? new ArenaSyncPacket.Result(r.outcomeA(), r.hpA(), r.hpB())
                        : new ArenaSyncPacket.Result(-r.outcomeA(), r.hpB(), r.hpA()));
            }
            overall = (viewer == 0 ? 1 : -1) * result.outcomeA();
        }
        return new ArenaSyncPacket(phase, opponent, "", turn, TURNS, energyLeft(viewer), energyForTurn(turn), ticksLeft,
                me.ready, opp.ready, locs, new ArrayList<>(me.hand), Arrays.copyOf(me.used, me.hand.size()), round, hits,
                deaths, new ArrayList<>(me.graveyard), new ArrayList<>(opp.graveyard), me.deck.size(), opp.deck.size(), opp.inHand(),
                results, overall);
    }
}
