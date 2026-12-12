package com.shadowmonarch.mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.shadowmonarch.mod.ShadowMonarchMod;
import com.shadowmonarch.mod.capability.PlayerShadowData;
import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.capability.ShadowSoldier;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketKeyAction;
import com.shadowmonarch.mod.network.PacketShadowCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class ShadowArmyScreen extends Screen {
    private static final ResourceLocation SYSTEM_PANEL_TEX =
            new ResourceLocation(ShadowMonarchMod.MODID, "textures/gui/system_panel.png");
    private static final ResourceLocation SYSTEM_SLOT_TEX =
            new ResourceLocation(ShadowMonarchMod.MODID, "textures/gui/system_slot.png");

    private int scrollOffset = 0;
    private static final int ITEMS_PER_PAGE = 4;

    public ShadowArmyScreen() {
        super(Component.translatable("gui.shadowmonarch.title"));
    }

    @Override
    protected void init() {
        super.init();
        rebuildWidgets();
    }

    private PlayerShadowData getData() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        return mc.player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).orElse(null);
    }

    @Override
    protected void rebuildWidgets() {
        this.clearWidgets();
        PlayerShadowData data = getData();
        if (data == null) return;

        List<ShadowSoldier> army = new ArrayList<>(data.getArmy());
        int centerX = this.width / 2;
        int panelW = 420;
        int panelX = centerX - panelW / 2;
        int panelY = 14;
        int panelH = this.height - 28;

        // Solo Leveling System ability quick-triggers (Domain [Z], Exchange [X], Ruler's Authority [C], Recall All [V])
        int skillY = panelY + 42;
        int skillBtnW = 96;
        int gap = 6;
        int skillsStartX = centerX - ((skillBtnW * 4 + gap * 3) / 2);

        this.addRenderableWidget(Button.builder(Component.translatable("gui.shadowmonarch.skill_domain"),
                b -> ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_DOMAIN)))
                .bounds(skillsStartX, skillY, skillBtnW, 18).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.shadowmonarch.skill_exchange"),
                b -> {
                    ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_EXCHANGE));
                    this.onClose();
                })
                .bounds(skillsStartX + (skillBtnW + gap), skillY, skillBtnW, 18).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.shadowmonarch.skill_authority"),
                b -> ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_AUTHORITY)))
                .bounds(skillsStartX + (skillBtnW + gap) * 2, skillY, skillBtnW, 18).build());

        this.addRenderableWidget(Button.builder(Component.translatable("gui.shadowmonarch.skill_recall_all"),
                b -> {
                    ModNetwork.sendToServer(new PacketKeyAction(PacketKeyAction.ACTION_TOGGLE_ALL));
                    this.minecraft.tell(this::rebuildWidgets);
                })
                .bounds(skillsStartX + (skillBtnW + gap) * 3, skillY, skillBtnW, 18).build());

        // Army scroll & row controls
        int listStartY = skillY + 26;
        int rowStep = 34;

        if (scrollOffset > 0) {
            this.addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
                scrollOffset = Math.max(0, scrollOffset - 1);
                rebuildWidgets();
            }).bounds(panelX + panelW - 26, listStartY, 18, 18).build());
        }
        if (scrollOffset + ITEMS_PER_PAGE < army.size()) {
            this.addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
                scrollOffset++;
                rebuildWidgets();
            }).bounds(panelX + panelW - 26, listStartY + rowStep * (ITEMS_PER_PAGE - 1) + 10, 18, 18).build());
        }

        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            int idx = scrollOffset + i;
            if (idx >= army.size()) break;

            ShadowSoldier soldier = army.get(idx);
            int rowY = listStartY + i * rowStep;
            int btnY = rowY + 6;
            int rightBaseX = centerX + 12;

            int cost = soldier.getUpgradeCost();
            Button upBtn = Button.builder(
                    Component.translatable("gui.shadowmonarch.upgrade", cost),
                    b -> {
                        ModNetwork.sendToServer(new PacketShadowCommand(PacketShadowCommand.CMD_UPGRADE, soldier.getShadowId()));
                        this.minecraft.tell(this::rebuildWidgets);
                    }
            ).bounds(rightBaseX, btnY, 72, 18).build();
            upBtn.active = data.getShadowEssence() >= cost;
            this.addRenderableWidget(upBtn);

            Component toggleLabel = soldier.isSummoned()
                    ? Component.translatable("gui.shadowmonarch.dismiss")
                    : Component.translatable("gui.shadowmonarch.summon");
            this.addRenderableWidget(Button.builder(toggleLabel, b -> {
                int cmd = soldier.isSummoned() ? PacketShadowCommand.CMD_DISMISS : PacketShadowCommand.CMD_SUMMON;
                ModNetwork.sendToServer(new PacketShadowCommand(cmd, soldier.getShadowId()));
                soldier.setSummoned(!soldier.isSummoned());
                rebuildWidgets();
            }).bounds(rightBaseX + 75, btnY, 46, 18).build());

            Button tpBtn = Button.builder(Component.translatable("gui.shadowmonarch.exchange_btn"), b -> {
                ModNetwork.sendToServer(new PacketShadowCommand(PacketShadowCommand.CMD_EXCHANGE, soldier.getShadowId()));
                this.onClose();
            }).bounds(rightBaseX + 124, btnY, 24, 18).build();
            tpBtn.active = soldier.isSummoned();
            this.addRenderableWidget(tpBtn);

            this.addRenderableWidget(Button.builder(Component.literal("§cX"), b -> {
                ModNetwork.sendToServer(new PacketShadowCommand(PacketShadowCommand.CMD_RELEASE, soldier.getShadowId()));
                data.removeSoldier(soldier.getShadowId());
                rebuildWidgets();
            }).bounds(rightBaseX + 151, btnY, 16, 18).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Закрити"), b -> this.onClose())
                .bounds(centerX - 42, panelY + panelH - 26, 84, 18).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        PlayerShadowData data = getData();
        int centerX = this.width / 2;
        int panelW = 420;
        int panelX = centerX - panelW / 2;
        int panelY = 14;
        int panelH = this.height - 28;

        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.96F);
        graphics.blit(SYSTEM_PANEL_TEX, panelX, panelY, 0, 0, panelW, panelH, panelW, panelH);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        // Solo Leveling System header
        graphics.drawCenteredString(this.font, "§b§l[ СИСТЕМА ] §f" + this.title.getString(), centerX, panelY + 10, 0x9BE3FF);

        if (data != null) {
            boolean hasHeart = data.hasMonarchHeart();
            String heartTag = hasHeart ? " §4[Серце Монарха: x5]" : "";
            graphics.drawCenteredString(this.font,
                    "§7Есенція тіней: §b" + data.getShadowEssence() + " §8| §7Тіней в армії: §d" + data.getArmy().size() + heartTag,
                    centerX, panelY + 24, 0xD0E8FF);

            List<ShadowSoldier> army = data.getArmy();
            int listStartY = panelY + 68;
            int rowStep = 34;

            for (int i = 0; i < ITEMS_PER_PAGE; i++) {
                int idx = scrollOffset + i;
                if (idx >= army.size()) break;

                ShadowSoldier s = army.get(idx);
                int rowY = listStartY + i * rowStep;
                int slotW = 204;
                int slotH = 30;
                int slotX = panelX + 14;

                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.92F);
                graphics.blit(SYSTEM_SLOT_TEX, slotX, rowY, 0, 0, slotW, slotH, slotW, slotH);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

                String statusIcon = s.isSummoned() ? "§a● " : "§8○ ";
                graphics.drawString(this.font,
                        statusIcon + "§b" + s.getCustomName() + " §6[Lv." + s.getLevel() + "]",
                        slotX + 8, rowY + 5, 0xFFFFFF);
                graphics.drawString(this.font,
                        Component.translatable("gui.shadowmonarch.stats",
                                "§a" + s.getScaledMaxHealth(hasHeart),
                                "§c" + s.getScaledAttackDamage(hasHeart),
                                "§e" + s.getScaledMoveSpeed(hasHeart)),
                        slotX + 8, rowY + 17, 0xB8D8F8);
            }
        }

        RenderSystem.disableBlend();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
