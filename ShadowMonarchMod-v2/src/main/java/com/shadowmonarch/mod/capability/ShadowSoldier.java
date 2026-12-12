package com.shadowmonarch.mod.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

public class ShadowSoldier {
    private UUID shadowId;
    private String entityTypeId;
    private String customName;
    private int level;
    private double baseMaxHealth;
    private double baseAttackDamage;
    private double baseMoveSpeed;
    private boolean summoned;
    private UUID activeEntityUuid;
    private CompoundTag savedEntityNbt;

    public ShadowSoldier(UUID shadowId, String entityTypeId, String customName, int level,
                         double baseMaxHealth, double baseAttackDamage, double baseMoveSpeed,
                         CompoundTag savedEntityNbt) {
        this.shadowId = shadowId;
        this.entityTypeId = entityTypeId;
        this.customName = customName;
        this.level = level;
        this.baseMaxHealth = baseMaxHealth;
        this.baseAttackDamage = baseAttackDamage;
        this.baseMoveSpeed = baseMoveSpeed;
        this.summoned = false;
        this.activeEntityUuid = null;
        this.savedEntityNbt = savedEntityNbt != null ? savedEntityNbt : new CompoundTag();
    }

    public UUID getShadowId() { return shadowId; }
    public String getEntityTypeId() { return entityTypeId; }
    public String getCustomName() { return customName; }
    public void setCustomName(String customName) { this.customName = customName; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public boolean isSummoned() { return summoned; }
    public void setSummoned(boolean summoned) { this.summoned = summoned; }
    public UUID getActiveEntityUuid() { return activeEntityUuid; }
    public void setActiveEntityUuid(UUID activeEntityUuid) { this.activeEntityUuid = activeEntityUuid; }
    public CompoundTag getSavedEntityNbt() { return savedEntityNbt; }

    public double getScaledMaxHealth(boolean hasHeart) {
        double mult = hasHeart ? 5.0 : 1.0;
        return Math.round(baseMaxHealth * (1.0 + (level - 1) * 0.25) * mult * 10.0) / 10.0;
    }

    public double getScaledAttackDamage(boolean hasHeart) {
        double mult = hasHeart ? 5.0 : 1.0;
        return Math.round(baseAttackDamage * (1.0 + (level - 1) * 0.22) * mult * 10.0) / 10.0;
    }

    public double getScaledMoveSpeed(boolean hasHeart) {
        double mult = hasHeart ? 1.45 : 1.0;
        return Math.min(0.75, Math.round(baseMoveSpeed * (1.0 + (level - 1) * 0.04) * mult * 100.0) / 100.0);
    }

    public int getUpgradeCost() {
        return level * 5;
    }

    public EntityType<?> resolveEntityType() {
        return ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(entityTypeId));
    }

    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("ShadowId", shadowId);
        tag.putString("EntityType", entityTypeId);
        tag.putString("CustomName", customName);
        tag.putInt("Level", level);
        tag.putDouble("BaseHP", baseMaxHealth);
        tag.putDouble("BaseATK", baseAttackDamage);
        tag.putDouble("BaseSPD", baseMoveSpeed);
        tag.putBoolean("Summoned", summoned);
        if (activeEntityUuid != null) {
            tag.putUUID("ActiveEntity", activeEntityUuid);
        }
        if (savedEntityNbt != null) {
            tag.put("SavedNbt", savedEntityNbt);
        }
        return tag;
    }

    public static ShadowSoldier fromNBT(CompoundTag tag) {
        ShadowSoldier s = new ShadowSoldier(
                tag.getUUID("ShadowId"),
                tag.getString("EntityType"),
                tag.getString("CustomName"),
                tag.getInt("Level"),
                tag.getDouble("BaseHP"),
                tag.getDouble("BaseATK"),
                tag.getDouble("BaseSPD"),
                tag.contains("SavedNbt") ? tag.getCompound("SavedNbt") : new CompoundTag()
        );
        s.setSummoned(tag.getBoolean("Summoned"));
        if (tag.hasUUID("ActiveEntity")) {
            s.setActiveEntityUuid(tag.getUUID("ActiveEntity"));
        }
        return s;
    }
}
