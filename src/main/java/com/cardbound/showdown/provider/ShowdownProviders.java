package com.cardbound.showdown.provider;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The list of Showdown card providers. PUBLIC API: {@link #register} from your mod constructor.
 *
 * Resolution policy (deterministic, documented): providers registered with {@link #register} are asked in registration order and
 * the first one that supports the stack wins. The built-in fallback ({@link FrameworkShowdownProvider}, which makes every card the
 * Cardbound framework knows playable) is asked last, so an addon's own provider always beats it. If two normal providers claim
 * the same item a warning is logged once; fix it by making them mutually exclusive.
 */
public final class ShowdownProviders {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final List<ShowdownCardProvider> ALL = new CopyOnWriteArrayList<>();
    private static volatile ShowdownCardProvider fallback;
    private static final Set<ResourceLocation> WARNED = new HashSet<>();

    private ShowdownProviders() {}

    public static void register(ShowdownCardProvider p) {
        ALL.removeIf(o -> o.id().equals(p.id()));
        ALL.add(p);
    }

    /** Sets the provider that is asked after all the others (the framework-backed one). */
    public static void registerFallback(ShowdownCardProvider p) { fallback = p; }

    /** The provider for this stack, or null if no provider supports it (the item is then not a Showdown card). */
    public static ShowdownCardProvider find(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        ShowdownCardProvider found = null;
        for (ShowdownCardProvider p : ALL) {
            if (!safeSupports(p, s)) continue;
            if (found == null) found = p;
            else warnAmbiguous(s.getItem(), found, p);
        }
        if (found != null) return found;
        ShowdownCardProvider fb = fallback;
        return fb != null && safeSupports(fb, s) ? fb : null;
    }

    private static boolean safeSupports(ShowdownCardProvider p, ItemStack s) {
        try {
            return p.supports(s);
        } catch (RuntimeException ex) {
            LOGGER.warn("Showdown: provider {} threw in supports(): {}", p.id(), ex.toString());
            return false;
        }
    }

    private static void warnAmbiguous(Item item, ShowdownCardProvider first, ShowdownCardProvider second) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        if (key != null && WARNED.add(key))
            LOGGER.warn("Showdown: providers {} and {} both claim {}; using {} (the first registered). Make them mutually exclusive.",
                    first.id(), second.id(), key, first.id());
    }
}
