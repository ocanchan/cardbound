package com.cardbound.pack;

import com.cardbound.Cardbound;
import com.cardbound.card.CardProviders;
import com.cardbound.sets.BoosterPackItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Gives packs from OTHER mods (Buddycards, its add-ons, anything with a card pack item) the same opening animation, without touching their code:
 * when a player right-clicks a pack, their cards are counted, and at the end of the same tick the cards that appeared are sent to the client.
 * If no cards appeared (a pack box being placed, an empty hand) nothing happens. Framework packs call {@link PackReveal#send} themselves and are skipped here.
 * Cards that another mod or an automation gives the player on that very tick can show up in the reveal too.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class PackWatcher {
    /** An item whose name has "pack" or "booster" as a whole word: gfl_main_pack, base_pack, overworld_booster. Not "backpack". */
    private static final Pattern PACK_NAME = Pattern.compile("(^|_)(pack|booster)(_|$)");

    private static final Map<UUID, Map<String, Integer>> PENDING = new HashMap<>();

    private PackWatcher() {}

    private static boolean isPack(ItemStack s) {
        if (s.isEmpty() || s.getItem() instanceof BoosterPackItem) return false;
        var key = ForgeRegistries.ITEMS.getKey(s.getItem());
        return key != null && PACK_NAME.matcher(key.getPath()).find();
    }

    private static String key(ItemStack s) {
        var id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id + (s.hasTag() ? s.getTag().toString() : "");
    }

    private static Map<String, Integer> count(Inventory inv, Map<String, ItemStack> samples) {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!CardProviders.isCard(s)) continue;
            String k = key(s);
            counts.merge(k, s.getCount(), Integer::sum);
            if (samples != null) samples.putIfAbsent(k, s);
        }
        return counts;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRightClick(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || e.getLevel().isClientSide()) return;
        if (!isPack(e.getItemStack())) return;
        PENDING.putIfAbsent(sp.getUUID(), count(sp.getInventory(), null));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        for (var entry : PENDING.entrySet()) {
            ServerPlayer sp = e.getServer().getPlayerList().getPlayer(entry.getKey());
            if (sp != null) finish(sp, entry.getValue());
        }
        PENDING.clear();
    }

    private static void finish(ServerPlayer sp, Map<String, Integer> before) {
        Map<String, ItemStack> samples = new HashMap<>();
        Map<String, Integer> after = count(sp.getInventory(), samples);
        List<ItemStack> pulled = new ArrayList<>();

        for (var en : after.entrySet()) {
            int gained = en.getValue() - before.getOrDefault(en.getKey(), 0);
            for (int i = 0; i < gained && pulled.size() < 32; i++) pulled.add(samples.get(en.getKey()).copy());
        }
        // cards dropped on the ground because the inventory was full
        for (ItemEntity ie : sp.level().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(6),
                ie -> ie.tickCount <= 3 && CardProviders.isCard(ie.getItem()))) {
            for (int i = 0; i < ie.getItem().getCount() && pulled.size() < 32; i++) pulled.add(ie.getItem().copy());
        }
        PackReveal.send(sp, pulled);
    }
}
