package com.cardbound.showdown.server;

import com.cardbound.showdown.Showdown;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Turns a playmat block into the duel table: Cardbound's playmat, right-click it holding a Deck Box (a Buddycards Deckbox also works, see {@link DuelManager#isDeckbox}).
 * Cancelling the click also keeps the removed/unfinished vanilla battle menu from opening,
 * and stops the Deckbox's own GUI from opening when used on the mat.
 */
@Mod.EventBusSubscriber(modid = Showdown.MOD_ID)
public final class PlaymatHandler {
    private PlaymatHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        var id = ForgeRegistries.BLOCKS.getKey(e.getLevel().getBlockState(e.getPos()).getBlock());
        if (id == null || !id.getPath().contains("playmat")) return;
        if (!id.getNamespace().equals("cardbound")) return;
        // Cardbound's playmat also takes cards, dye and so on: only a Deckbox in hand turns it into the duel table
        if (!DuelManager.isDeckbox(e.getEntity().getMainHandItem())) return;

        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!e.getLevel().isClientSide() && e.getEntity() instanceof ServerPlayer sp) {
            DuelManager.useTable(sp, e.getPos());
        }
    }
}
