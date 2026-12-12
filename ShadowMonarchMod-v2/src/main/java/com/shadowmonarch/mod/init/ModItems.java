package com.shadowmonarch.mod.init;

import com.shadowmonarch.mod.ShadowMonarchMod;
import com.shadowmonarch.mod.item.EchoOfSovereignItem;
import com.shadowmonarch.mod.item.HeartOfMonarchItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ShadowMonarchMod.MODID);

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ShadowMonarchMod.MODID);

    public static final RegistryObject<Item> ECHO_OF_SOVEREIGN = ITEMS.register("echo_of_sovereign",
            () -> new EchoOfSovereignItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<Item> HEART_OF_MONARCH = ITEMS.register("heart_of_monarch",
            () -> new HeartOfMonarchItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final RegistryObject<CreativeModeTab> SHADOW_TAB = CREATIVE_TABS.register("shadow_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.shadowmonarch"))
                    .icon(() -> new ItemStack(HEART_OF_MONARCH.get()))
                    .displayItems((params, output) -> {
                        output.accept(ECHO_OF_SOVEREIGN.get());
                        output.accept(HEART_OF_MONARCH.get());
                    })
                    .build());
}
