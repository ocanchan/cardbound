package com.cardbound.showdown.table.client;

import com.cardbound.showdown.table.TableMode;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Player poses through Player Animator. Animation files: assets/cardbound/player_animation/*.json */
public final class TableAnimations {
    private static final ResourceLocation LAYER = new ResourceLocation("cardbound", "table");
    private static final ResourceLocation HOLD = new ResourceLocation("cardbound", "card_hold");
    private static final ResourceLocation PLACE = new ResourceLocation("cardbound", "card_place");
    private static final int PLACE_TICKS = 14;

    /** players who should go back to the hold pose once their place animation is over -> game time */
    private static final Map<UUID, Long> RETURN_TO_HOLD = new HashMap<>();

    private TableAnimations() {}

    public static void register() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 42, player -> new ModifierLayer<>());
    }

    @SuppressWarnings("unchecked")
    public static void play(AbstractClientPlayer p, int anim) {
        ModifierLayer<IAnimation> layer = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(LAYER);
        if (layer == null) return;
        if (anim == TableMode.ANIM_STOP) {
            layer.setAnimation(null);
            RETURN_TO_HOLD.remove(p.getUUID());
            return;
        }
        KeyframeAnimation a = PlayerAnimationRegistry.getAnimation(anim == TableMode.ANIM_HOLD ? HOLD : PLACE);
        if (a == null) return;   // animation file missing or failed to parse: check the log
        layer.setAnimation(new KeyframeAnimationPlayer(a)
                .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                .setFirstPersonConfiguration(new FirstPersonConfiguration()
                        .setShowRightArm(true).setShowLeftArm(true)
                        .setShowRightItem(false).setShowLeftItem(false)));
        if (anim == TableMode.ANIM_PLACE && p.level() != null) {
            RETURN_TO_HOLD.put(p.getUUID(), p.level().getGameTime() + PLACE_TICKS);
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || RETURN_TO_HOLD.isEmpty()) return;
        long now = mc.level.getGameTime();
        RETURN_TO_HOLD.entrySet().removeIf(en -> {
            if (now < en.getValue()) return false;
            Player pl = mc.level.getPlayerByUUID(en.getKey());
            if (pl instanceof AbstractClientPlayer acp && TableClient.bound) play(acp, TableMode.ANIM_HOLD);
            return true;
        });
    }
}
