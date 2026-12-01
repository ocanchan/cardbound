package com.cardbound.showdown.server;

import com.cardbound.showdown.Showdown;
import net.minecraft.commands.Commands;
import net.minecraft.world.item.ItemStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Showdown.MOD_ID)
public final class DuelCommand {
    private DuelCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("duel")
                .then(Commands.literal("challenge")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> DuelManager.challenge(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("accept").executes(c -> DuelManager.accept(c.getSource())))
                .then(Commands.literal("bot").executes(c -> DuelManager.practice(c.getSource())))
                .then(Commands.literal("deckbox").requires(src -> src.hasPermission(2)).executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    ItemStack box = new ItemStack(com.cardbound.storage.CardItems.DECK_BOX.get());
                    if (!p.getInventory().add(box)) p.drop(box, false);
                    return 1;
                }))
                .then(Commands.literal("decline").executes(c -> DuelManager.decline(c.getSource()))));
    }
}
