package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PacketSyncShadowData {
    private final CompoundTag dataTag;

    public PacketSyncShadowData(CompoundTag dataTag) {
        this.dataTag = dataTag;
    }

    public PacketSyncShadowData(FriendlyByteBuf buf) {
        this.dataTag = buf.readNbt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeNbt(dataTag);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && dataTag != null) {
                mc.player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(d -> d.deserializeNBT(dataTag));
            }
        });
        return true;
    }
}
