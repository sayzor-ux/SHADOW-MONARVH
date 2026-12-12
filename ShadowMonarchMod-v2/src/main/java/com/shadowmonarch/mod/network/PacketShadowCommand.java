package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.shadow.ShadowArmyManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class PacketShadowCommand {
    public static final int CMD_SUMMON = 1;
    public static final int CMD_DISMISS = 2;
    public static final int CMD_UPGRADE = 3;
    public static final int CMD_RELEASE = 4;
    public static final int CMD_EXCHANGE = 5;

    private final int command;
    private final UUID shadowId;

    public PacketShadowCommand(int command, UUID shadowId) {
        this.command = command;
        this.shadowId = shadowId;
    }

    public PacketShadowCommand(FriendlyByteBuf buf) {
        this.command = buf.readInt();
        this.shadowId = buf.readUUID();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(command);
        buf.writeUUID(shadowId);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;

            player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                if (!data.isMonarch()) return;

                if (command == CMD_UPGRADE) {
                    ShadowArmyManager.upgradeSoldier(player, shadowId);
                    return;
                }
                if (command == CMD_EXCHANGE) {
                    ShadowArmyManager.activateShadowExchange(player, shadowId);
                    return;
                }

                data.getSoldier(shadowId).ifPresent(soldier -> {
                    if (command == CMD_SUMMON) {
                        ShadowArmyManager.summonShadow(player, data, soldier, player.position().add(1.5, 0.2, 1.5));
                    } else if (command == CMD_DISMISS) {
                        ShadowArmyManager.dismissShadow(player, data, soldier);
                    } else if (command == CMD_RELEASE) {
                        ShadowArmyManager.dismissShadow(player, data, soldier);
                        data.removeSoldier(shadowId);
                    }
                    ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), player);
                });
            });
        });
        return true;
    }
}
