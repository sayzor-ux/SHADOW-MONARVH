package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.shadow.ShadowArmyManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PacketKeyAction {
    public static final int ACTION_ARISE = 1;
    public static final int ACTION_TOGGLE_ALL = 2;
    public static final int ACTION_DOMAIN = 3;
    public static final int ACTION_EXCHANGE = 4;
    public static final int ACTION_AUTHORITY = 5;

    private final int action;

    public PacketKeyAction(int action) {
        this.action = action;
    }

    public PacketKeyAction(FriendlyByteBuf buf) {
        this.action = buf.readInt();
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(this.action);
    }

    public boolean handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            switch (action) {
                case ACTION_ARISE -> ShadowArmyManager.tryExtractShadow(player);
                case ACTION_TOGGLE_ALL -> ShadowArmyManager.toggleAllShadows(player);
                case ACTION_DOMAIN -> ShadowArmyManager.activateMonarchsDomain(player);
                case ACTION_EXCHANGE -> ShadowArmyManager.activateShadowExchange(player, null);
                case ACTION_AUTHORITY -> ShadowArmyManager.activateRulersAuthority(player);
            }
        });
        return true;
    }
}
