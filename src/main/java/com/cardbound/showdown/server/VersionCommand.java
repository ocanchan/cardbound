package com.cardbound.showdown.server;

import com.cardbound.showdown.Showdown;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.cardbound.showdown.provider.ShowdownProfiles;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * /duel version   -> the installed version
 * /duel changelog -> the newest entry of CHANGELOG.md (bundled into the jar by build.gradle)
 * /duel rules     -> the Showdown rules and the type cycle
 * /duel card      -> the Showdown profile (type; the hidden strength only for operators) of the card in your hand, or why it can't be used
 * Kept separate from DuelCommand so that file can still be deleted for a playmat-only setup.
 */
@Mod.EventBusSubscriber(modid = Showdown.MOD_ID)
public final class VersionCommand {
    private VersionCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("duel")
                .then(Commands.literal("version").executes(c -> {
                    say(c.getSource(), "Cardbound Showdown " + Showdown.versionLabel() + " (" + Showdown.version() + ")");
                    return 1;
                }))
                .then(Commands.literal("rules").executes(c -> {
                    say(c.getSource(), "Cardbound Showdown (rules v0.5): 16-card deck, 5-card hand (draw 2 at the start of rounds 2-5), 5 different locations each.");
                    say(c.getSource(), "Each round has a revealed location, then you secretly pick 2 cards (Slot 1, Slot 2): two clashes, 1 VP per clash won. Round 5 is Death Pit: 2 VP per clash won.");
                    say(c.getSource(), "First to 5 VP after a full round wins, or the most VP after round 5. Played cards go to the bottom of your deck.");
                    say(c.getSource(), "Types: Machine > Beast > Mythic > Warrior > Phantom > Arcana > Machine. Advantage x2, disadvantage x0.5, else x1. Neutral is always x1. Every card copy has a hidden strength rolled when it is pulled; grade, foil and rarity never change it.");
                    return 1;
                }))
                .then(Commands.literal("card").executes(c -> {
                    ItemStack held = c.getSource().getPlayerOrException().getMainHandItem();
                    var r = ShowdownProfiles.resolve(held);
                    if (r.ok()) say(c.getSource(), r.card().name() + " (" + r.card().id() + "): " + r.card().type().displayName()
                            + (c.getSource().hasPermission(2) ? ", strength " + com.cardbound.card.CardStrength.fromPower(r.card().power()).id() : ""));
                    else say(c.getSource(), "Not playable: " + r.problem());
                    return 1;
                }))
                .then(Commands.literal("changelog").executes(c -> {
                    say(c.getSource(), "Cardbound Showdown " + Showdown.versionLabel());
                    for (String line : latestEntry()) say(c.getSource(), line);
                    return 1;
                })));
    }

    private static void say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
    }

    /** The lines of the first "## " section of CHANGELOG.md that is not "Unreleased", with the markdown dressing removed. */
    static List<String> latestEntry() {
        List<String> out = new ArrayList<>();
        try (InputStream in = VersionCommand.class.getResourceAsStream("/CHANGELOG.md")) {
            if (in == null) { out.add("(no changelog bundled)"); return out; }
            boolean inside = false;
            for (String raw : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (raw.startsWith("## ")) {
                    if (inside) break;
                    if (raw.toLowerCase().contains("unreleased")) continue;
                    inside = true;
                    continue;
                }
                if (!inside || raw.isBlank()) continue;
                if (raw.startsWith("### ")) out.add(raw.substring(4) + ":");
                else out.add(raw.replaceFirst("^\\s*[-*] ", "  - "));
            }
        } catch (IOException ex) {
            out.add("(could not read the changelog)");
        }
        return out;
    }
}
