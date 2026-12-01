package com.cardbound.data;

import com.cardbound.Cardbound;
import com.cardbound.api.AbilityDef;
import com.cardbound.carddef.CardDefinition;
import com.cardbound.carddef.CardDefinitions;
import com.cardbound.carddef.CardItem;
import com.cardbound.carddef.CardKind;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.storage.DataBinderItem;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** /cardbound version | changelog (everyone), abilities | validate | defs | give | givepack | givebinder [pages] (operators). Validate is the data author's friend. */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class FrameworkCommand {
    private FrameworkCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cardbound")
                .then(Commands.literal("version").executes(c -> {
                    say(c.getSource(), "Cardbound " + Cardbound.versionLabel() + " (" + Cardbound.version() + ")");
                    return 1;
                }))
                .then(Commands.literal("changelog").executes(c -> {
                    say(c.getSource(), "Cardbound " + Cardbound.versionLabel());
                    for (String line : latestChangelogEntry()) say(c.getSource(), line);
                    return 1;
                }))
                .then(Commands.literal("foil").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("level", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 3)).executes(c -> setMeta(c.getSource(),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "level"), true))))
                .then(Commands.literal("grade").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("tier", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 4)).executes(c -> setMeta(c.getSource(),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "tier"), false))))
                .then(Commands.literal("abilities").requires(s -> s.hasPermission(2)).executes(c -> abilities(c.getSource())))
                .then(Commands.literal("validate").requires(s -> s.hasPermission(2)).executes(c -> validate(c.getSource())))
                .then(Commands.literal("defs").requires(s -> s.hasPermission(2)).executes(c -> defs(c.getSource())))
                .then(Commands.literal("give").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("card", ResourceLocationArgument.id())
                                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(CardDefinitions.all().stream().map(CardDefinition::id).toList(), b))
                                .executes(c -> give(c.getSource(), ResourceLocationArgument.getId(c, "card"), 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                        .executes(c -> give(c.getSource(), ResourceLocationArgument.getId(c, "card"), IntegerArgumentType.getInteger(c, "count"))))))
                .then(Commands.literal("givebinder").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("set", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CardDefinitions.sets(), b))
                                .executes(c -> giveBinder(c.getSource(), StringArgumentType.getString(c, "set"), 0))
                                .then(Commands.argument("pages", IntegerArgumentType.integer(1, 150))
                                        .executes(c -> giveBinder(c.getSource(), StringArgumentType.getString(c, "set"), IntegerArgumentType.getInteger(c, "pages"))))))
                .then(Commands.literal("givebox").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("set", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CardDefinitions.sets(), b))
                                .executes(c -> giveBox(c.getSource(), StringArgumentType.getString(c, "set")))))
                .then(Commands.literal("givepack").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("set", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CardDefinitions.sets(), b))
                                .executes(c -> givePack(c.getSource(), StringArgumentType.getString(c, "set"), 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 16))
                                        .executes(c -> givePack(c.getSource(), StringArgumentType.getString(c, "set"), IntegerArgumentType.getInteger(c, "count")))))));
    }

    /** /cardbound foil 0-3 and grade 0-4: set the framework foil or grade of the card in your hand (testing and giveaways). */
    private static int setMeta(CommandSourceStack src, int v, boolean foil) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var held = src.getPlayerOrException().getMainHandItem();
        if (!com.cardbound.card.CardProviders.isCard(held) && !(foil && com.cardbound.card.CardIdentity.isLocation(held))) { say(src, "Hold a card in your main hand"); return 0; }
        if (foil) com.cardbound.card.CardMeta.setFoil(held, v); else com.cardbound.card.CardMeta.setGrade(held, v);
        say(src, (foil ? "Foil " : "Grade ") + v);
        return 1;
    }

    private static void say(CommandSourceStack src, String text) {
        src.sendSuccess(() -> Component.literal(text), false);
    }

    /** The lines of the first "## " section of CHANGELOG.md that is not "Unreleased", with the markdown dressing removed. */
    static List<String> latestChangelogEntry() {
        List<String> out = new ArrayList<>();
        try (java.io.InputStream in = FrameworkCommand.class.getResourceAsStream("/CHANGELOG.md")) {
            if (in == null) { out.add("(no changelog bundled)"); return out; }
            boolean inside = false;
            for (String raw : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) {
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
        } catch (java.io.IOException ex) {
            out.add("(could not read the changelog)");
        }
        return out;
    }

    private static int abilities(CommandSourceStack src) {
        List<AbilityDef> list = new ArrayList<>(FrameworkData.SERVER.allAbilities());
        list.sort(Comparator.comparing(a -> a.id.toString()));
        src.sendSuccess(() -> Component.literal(list.size() + " abilities, " + FrameworkData.SERVER.cardCount() + " card profiles loaded"), false);
        for (AbilityDef a : list) {
            src.sendSuccess(() -> Component.literal(a.id + "  [" + a.timing.label + ", " + a.price + " pt]  " + a.name), false);
        }
        return list.size();
    }

    /** Checks every card profile: item exists, abilities exist, stats + ability prices stay near the 2 x cost budget. */
    private static int defs(CommandSourceStack src) {
        java.util.TreeMap<String, int[]> bySet = new java.util.TreeMap<>();
        for (CardDefinition d : CardDefinitions.all()) bySet.computeIfAbsent(d.set().isEmpty() ? "(no set)" : d.set(), k -> new int[2])[d.kind() == CardKind.UNIT ? 0 : 1]++;
        say(src, CardDefinitions.all().size() + " card definitions");
        bySet.forEach((set, n) -> say(src, "  " + set + ": " + n[0] + " units, " + n[1] + " locations"));
        return 1;
    }

    private static int give(CommandSourceStack src, ResourceLocation id, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CardDefinition d = CardDefinitions.get(id);
        if (d == null) { say(src, "No card definition " + id + " (try /cardbound defs)"); return 0; }
        ServerPlayer p = src.getPlayerOrException();
        ItemStack stack = CardItem.create(d);
        stack.setCount(count);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        say(src, "Gave " + count + " x " + d.name());
        return 1;
    }

    private static int giveBinder(CommandSourceStack src, String set, int pages) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (CardDefinitions.ofSet(set, CardKind.UNIT).isEmpty()) { say(src, "No unit card definitions in set '" + set + "'"); return 0; }
        ServerPlayer p = src.getPlayerOrException();
        ItemStack stack = DataBinderItem.of(set, pages);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        say(src, "Gave a " + set + " binder with " + ((DataBinderItem) stack.getItem()).pages(stack) + " pages");
        return 1;
    }

    private static int giveBox(CommandSourceStack src, String set) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (CardDefinitions.ofSet(set, CardKind.UNIT).isEmpty()) { say(src, "No unit card definitions in set '" + set + "'"); return 0; }
        ServerPlayer p = src.getPlayerOrException();
        ItemStack stack = com.cardbound.sets.SetBoosterBoxItem.of(set);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        say(src, "Gave a " + set + " booster box");
        return 1;
    }

    private static int givePack(CommandSourceStack src, String set, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (CardDefinitions.ofSet(set, CardKind.UNIT).isEmpty()) { say(src, "No unit card definitions in set '" + set + "'"); return 0; }
        ServerPlayer p = src.getPlayerOrException();
        ItemStack stack = DataBoosterItem.of(set);
        stack.setCount(count);
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        say(src, "Gave " + count + " x " + set + " booster pack");
        return 1;
    }

    private static int validate(CommandSourceStack src) {
        FrameworkData d = FrameworkData.SERVER;
        List<String> issues = new ArrayList<>();
        for (Map.Entry<ResourceLocation, FrameworkData.Entry> e : d.entries()) {
            ResourceLocation id = e.getKey();
            FrameworkData.Entry c = e.getValue();
            if (!ForgeRegistries.ITEMS.containsKey(id) && d.def(id) == null) { issues.add(id + ": no such item or card definition (is its mod installed?)"); continue; }
            int price = 0;
            for (ResourceLocation a : c.abilities()) {
                AbilityDef def = d.ability(a);
                if (def == null) issues.add(id + ": unknown ability " + a); else price += def.price;
            }
            int total = c.attack() + c.health() + price, budget = 2 * c.cost();
            if (c.cost() > 7) issues.add(id + ": cost " + c.cost() + " is more than the most energy a turn can give");
            if (total > budget + 3) issues.add(id + ": over budget (attack + health + ability prices = " + total + ", budget " + budget + " + up to 3)");
            else if (total < budget - 1) issues.add(id + ": under budget (" + total + " of " + budget + ")");
        }
        for (CardDefinition def : d.allDefs())
            for (ResourceLocation ab : def.abilities())
                if (d.ability(ab) == null) issues.add(def.id() + ": definition lists unknown ability " + ab);
        int n = issues.size();
        src.sendSuccess(() -> Component.literal(d.cardCount() + " card profiles and " + d.defCount() + " card definitions checked, " + n + " issue(s)"), false);
        for (int i = 0; i < Math.min(n, 12); i++) {
            String line = issues.get(i);
            src.sendSuccess(() -> Component.literal(" - " + line), false);
        }
        if (n > 12) src.sendSuccess(() -> Component.literal(" ... and " + (n - 12) + " more (see the log)"), false);
        return n;
    }
}
