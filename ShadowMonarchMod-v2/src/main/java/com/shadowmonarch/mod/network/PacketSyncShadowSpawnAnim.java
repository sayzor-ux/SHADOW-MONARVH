package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.client.ShadowVisualState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class PacketSyncShadowSpawnAnim {
    private final int entityId;
    private final int durationTicks;
    private final boolean expandPool;
    private final UUID ownerUuid;
    private final float poolRadius;
    private final int poolHoldTicks;

    public PacketSyncShadowSpawnAnim(int entityId, int durationTicks, boolean expandPool, UUID ownerUuid, float poolRadius, int poolHoldTicks) {
        this.entityId = entityId;
        this.durationTicks = durationTicks;
        this.expandPool = expandPool;
        this.ownerUuid = ownerUuid;
        this.poolRadius = poolRadius;
        this.poolHoldTicks = poolHoldTicks;
    }

    public PacketSyncShadowSpawnAnim(FriendlyByteBuf buf) {
        this.entityId = buf.readInt();
        this.durationTicks = buf.readInt();
        this.expandPool = buf.readBoolean();
        this.ownerUuid = buf.readBoolean() ? buf.readUUID() : null;
        this.poolRadius = buf.readFloat();
        this.poolHoldTicks = buf.readInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeInt(durationTicks);
        buf.writeBoolean(expandPool);
        buf.writeBoolean(ownerUuid != null);
        if (ownerUuid != null) {
            buf.writeUUID(ownerUuid);
        }
        buf.writeFloat(poolRadius);
        buf.writeInt(poolHoldTicks);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            if (entityId >= 0) {
                ShadowVisualState.startShadowEmergence(entityId, durationTicks);
            }
            if (expandPool && ownerUuid != null) {
                ShadowVisualState.triggerPlayerPoolExpand(ownerUuid, poolRadius, poolHoldTicks);
            }
        });
        return true;
    }
}
