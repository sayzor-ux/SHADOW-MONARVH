package com.shadowmonarch.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.shadowmonarch.mod.ShadowMonarchMod;
import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketKeyAction;
import com.shadowmonarch.mod.shadow.ShadowArmyManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = ShadowMonarchMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    public static final KeyMapping KEY_EXTRACT = new KeyMapping(
            "key.shadowmonarch.extract",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.shadowmonarch"
    );

    public static final KeyMapping KEY_ARMY_GUI = new KeyMapping(
            "key.shadowmonarch.army_gui",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            "key.categories.shadowmonarch"
    );

    public static final KeyMapping KEY_RECALL_ALL = new KeyMapping(
            "key.shadowmonarch.recall_all",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            "key.categories.shadowmonarch"
    );

    public static final KeyMapping KEY_DOMAIN = new KeyMapping(
            "key.shadowmonarch.domain",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            "key.categories.shadowmonarch"
    );

    public static final KeyMapping KEY_EXCHANGE = new KeyMapping(
            "key.shadowmonarch.exchange",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            "key.categories.shadowmonarch"
    );

    public static final KeyMapping KEY_AUTHORITY = new KeyMapping(
            "key.shadowmonarch.rulers_authority",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_C,
            "key.categories.shadowmonarch"
    );

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_EXTRACT);
        event.register(KEY_ARMY_GUI);
        event.register(KEY_RECALL_ALL);
        event.register(KEY_DOMAIN);
        event.register(KEY_EXCHANGE);
        event.register(KEY_AUTHORITY);
    }

    @Mod.EventBusSubscriber(modid = ShadowMonarchMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class ClientForgeEvents {

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;

            ShadowVisualState.tickClient();

            while (KEY_EXTRACT.consumeClick()) {
                ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_ARISE));
            }
            while (KEY_RECALL_ALL.consumeClick()) {
                ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_TOGGLE_ALL));
            }
            while (KEY_DOMAIN.consumeClick()) {
                ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_DOMAIN));
            }
            while (KEY_EXCHANGE.consumeClick()) {
                ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_EXCHANGE));
            }
            while (KEY_AUTHORITY.consumeClick()) {
                ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_AUTHORITY));
            }
            while (KEY_ARMY_GUI.consumeClick()) {
                mc.player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                    if (!data.isMonarch()) {
                        mc.player.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                    } else {
                        mc.setScreen(new ShadowArmyScreen());
                    }
                });
            }
        }

        @SubscribeEvent
        public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
            if (ShadowArmyManager.isShadow(event.getEntity())) {
                float emerge = ShadowVisualState.getEmergeProgress(event.getEntity().getId(), event.getPartialTick());
                if (emerge < 0.999F) {
                    PoseStack poseStack = event.getPoseStack();
                    poseStack.pushPose();
                    float height = Math.max(0.8F, event.getEntity().getBbHeight());
                    poseStack.translate(0.0D, -height * (1.0F - emerge), 0.0D);
                }
                RenderSystem.setShaderColor(0.20F, 0.07F, 0.40F, 0.90F);
            }
        }

        @SubscribeEvent
        public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
            if (ShadowArmyManager.isShadow(event.getEntity())) {
                float emerge = ShadowVisualState.getEmergeProgress(event.getEntity().getId(), event.getPartialTick());
                if (emerge < 0.999F) {
                    event.getPoseStack().popPose();
                }
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
            Map<UUID, ShadowVisualState.PoolExpandState> pools = ShadowVisualState.getPlayerPools();
            if (pools.isEmpty()) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;

            Vec3 cam = event.getCamera().getPosition();
            float partialTick = event.getPartialTick();
            PoseStack poseStack = event.getPoseStack();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);

            Tesselator tesselator = Tesselator.getInstance();
            BufferBuilder buffer = tesselator.getBuilder();

            for (Map.Entry<UUID, ShadowVisualState.PoolExpandState> entry : pools.entrySet()) {
                Player p = mc.level.getPlayerByUUID(entry.getKey());
                if (p == null) continue;

                ShadowVisualState.PoolExpandState state = entry.getValue();
                float radius = state.targetRadius * state.progress;
                if (radius <= 0.05F) continue;

                double px = Mth.lerp(partialTick, p.xo, p.getX()) - cam.x;
                double py = Mth.lerp(partialTick, p.yo, p.getY()) - cam.y + 0.03D;
                double pz = Mth.lerp(partialTick, p.zo, p.getZ()) - cam.z;

                poseStack.pushPose();
                poseStack.translate(px, py, pz);
                Matrix4f mat = poseStack.last().pose();

                int segments = 36;
                float alphaCenter = 0.85F * state.progress;
                buffer.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
                buffer.vertex(mat, 0.0F, 0.0F, 0.0F).color(0.03F, 0.01F, 0.08F, alphaCenter).endVertex();
                for (int i = 0; i <= segments; i++) {
                    double angle = (i * Math.PI * 2.0) / segments;
                    float vx = (float) (Math.cos(angle) * radius);
                    float vz = (float) (Math.sin(angle) * radius);
                    buffer.vertex(mat, vx, 0.0F, vz).color(0.18F, 0.05F, 0.38F, 0.15F * state.progress).endVertex();
                }
                tesselator.end();
                poseStack.popPose();
            }

            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}
