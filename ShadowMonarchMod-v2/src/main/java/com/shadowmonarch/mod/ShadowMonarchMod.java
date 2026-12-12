package com.shadowmonarch.mod;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.event.ShadowEvents;
import com.shadowmonarch.mod.init.ModItems;
import com.shadowmonarch.mod.network.ModNetwork;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ShadowMonarchMod.MODID)
public class ShadowMonarchMod {
    public static final String MODID = "shadowmonarch";

    public ShadowMonarchMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModItems.ITEMS.register(modEventBus);
        ModItems.CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(new ShadowEvents());
        MinecraftForge.EVENT_BUS.register(new ShadowDataProvider());
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
