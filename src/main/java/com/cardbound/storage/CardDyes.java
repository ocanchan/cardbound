package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Dyeing for {@link CardDyeable} items: the recipe serializer and the water cauldron wash. */
public final class CardDyes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Cardbound.MOD_ID);

    public static final RegistryObject<RecipeSerializer<CardDyeRecipe>> SERIALIZER =
            SERIALIZERS.register("card_dye", () -> new SimpleCraftingRecipeSerializer<>(CardDyeRecipe::new));

    /** Registered here beside the dye recipe: deck box + booster pack. */
    public static final RegistryObject<RecipeSerializer<SetDeckBoxRecipe>> SET_DECK_BOX =
            SERIALIZERS.register("set_deck_box", () -> new SimpleCraftingRecipeSerializer<>(SetDeckBoxRecipe::new));

    /** Nine booster packs of one kind in a 3 x 3 grid make that pack's booster box. */
    public static final RegistryObject<RecipeSerializer<com.cardbound.sets.BoosterBoxRecipe>> BOOSTER_BOX =
            SERIALIZERS.register("booster_box", () -> new SimpleCraftingRecipeSerializer<>(com.cardbound.sets.BoosterBoxRecipe::new));

    /** A water cauldron washes the dye off one item and uses a level of water. Put it in {@code CauldronInteraction.WATER} for your item. */
    public static final CauldronInteraction WASH = (state, level, pos, player, hand, stack) -> {
        if (!(stack.getItem() instanceof CardDyeable d) || !d.hasCustomColor(stack)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            d.clearColor(stack);
            player.awardStat(Stats.CLEAN_ARMOR);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    };

    private CardDyes() {}

    public static void register(IEventBus bus) { SERIALIZERS.register(bus); }
}
