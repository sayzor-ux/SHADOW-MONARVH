package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.shadow.ShadowArmyManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PacketSyncShadowEntityFlag {
    private final int entityId;
    private final boolean isShadow;

    public PacketSyncShadowEntityFlag(int entityId, boolean isShadow) {
        this.entityId = entityId;
        this.isShadow = isShadow;
    }

    public PacketSyncShadowEntityFlag(FriendlyByteBuf buf) {
        this.entityId = buf.readInt();
        this.isShadow = buf.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(isShadow);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Entity e = mc.level.getEntity(entityId);
                if (e != null) {
                    e.getPersistentData().putBoolean(ShadowArmyManager.TAG_IS_SHADOW, isShadow);
                }
            }
        });
        return true;
    }
}
