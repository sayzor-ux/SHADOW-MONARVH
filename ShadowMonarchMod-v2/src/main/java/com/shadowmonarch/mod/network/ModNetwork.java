package com.shadowmonarch.mod.network;

import com.shadowmonarch.mod.ShadowMonarchMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static SimpleChannel INSTANCE;
    private static int packetId = 0;

    private static int id() {
        return packetId++;
    }

    public static void register() {
        SimpleChannel net = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(ShadowMonarchMod.MODID, "messages"))
                .networkProtocolVersion(() -> "2.0")
                .clientAcceptedVersions(s -> true)
                .serverAcceptedVersions(s -> true)
                .simpleChannel();

        INSTANCE = net;

        net.messageBuilder(PacketKeyAction.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(PacketKeyAction::new)
                .encoder(PacketKeyAction::toBytes)
                .consumerMainThread(PacketKeyAction::handle)
                .add();

        net.messageBuilder(PacketShadowCommand.class, id(), NetworkDirection.PLAY_TO_SERVER)
                .decoder(PacketShadowCommand::new)
                .encoder(PacketShadowCommand::toBytes)
                .consumerMainThread(PacketShadowCommand::handle)
                .add();

        net.messageBuilder(PacketSyncShadowData.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(PacketSyncShadowData::new)
                .encoder(PacketSyncShadowData::toBytes)
                .consumerMainThread(PacketSyncShadowData::handle)
                .add();

        net.messageBuilder(PacketSyncShadowEntityFlag.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(PacketSyncShadowEntityFlag::new)
                .encoder(PacketSyncShadowEntityFlag::toBytes)
                .consumerMainThread(PacketSyncShadowEntityFlag::handle)
                .add();

        net.messageBuilder(PacketSyncShadowSpawnAnim.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(PacketSyncShadowSpawnAnim::new)
                .encoder(PacketSyncShadowSpawnAnim::toBytes)
                .consumerMainThread(PacketSyncShadowSpawnAnim::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static <MSG> void sendToAllTracking(MSG message, Entity entity) {
        INSTANCE.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), message);
    }
}
