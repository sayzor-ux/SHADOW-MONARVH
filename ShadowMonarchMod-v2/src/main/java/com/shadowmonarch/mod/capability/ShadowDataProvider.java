package com.shadowmonarch.mod.capability;

import com.shadowmonarch.mod.ShadowMonarchMod;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketSyncShadowData;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ShadowDataProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    public static final Capability<PlayerShadowData> PLAYER_SHADOW_DATA =
            CapabilityManager.get(new CapabilityToken<>() {});

    private PlayerShadowData data = null;
    private final LazyOptional<PlayerShadowData> optional = LazyOptional.of(this::createData);

    private PlayerShadowData createData() {
        if (this.data == null) {
            this.data = new PlayerShadowData();
        }
        return this.data;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == PLAYER_SHADOW_DATA) {
            return optional.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        return createData().serializeNBT();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        createData().deserializeNBT(nbt);
    }

    @SubscribeEvent
    public void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            if (!event.getObject().getCapability(PLAYER_SHADOW_DATA).isPresent()) {
                event.addCapability(new ResourceLocation(ShadowMonarchMod.MODID, "shadow_data"), new ShadowDataProvider());
            }
        }
    }

    @SubscribeEvent
    public void onPlayerCloned(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(PLAYER_SHADOW_DATA).ifPresent(oldStore -> {
            event.getEntity().getCapability(PLAYER_SHADOW_DATA).ifPresent(newStore -> {
                newStore.copyFrom(oldStore);
            });
        });
        event.getOriginal().invalidateCaps();
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(d ->
                    ModNetwork.sendToPlayer(new PacketSyncShadowData(d.serializeNBT()), sp));
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(d ->
                    ModNetwork.sendToPlayer(new PacketSyncShadowData(d.serializeNBT()), sp));
        }
    }
}
