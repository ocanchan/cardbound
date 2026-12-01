package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class StorageMenus {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, Cardbound.MOD_ID);

    public static final RegistryObject<MenuType<CardStorageMenu>> DECK_BOX = MENUS.register("deck_box",
            () -> IForgeMenuType.create((id, inv, buf) -> CardStorageMenu.client(StorageMenus.DECK_BOX.get(), id, inv, buf)));
    public static final RegistryObject<MenuType<CardStorageMenu>> BINDER = MENUS.register("binder",
            () -> IForgeMenuType.create((id, inv, buf) -> CardStorageMenu.client(StorageMenus.BINDER.get(), id, inv, buf)));

    private StorageMenus() {}

    public static void register(IEventBus bus) { MENUS.register(bus); }
}
