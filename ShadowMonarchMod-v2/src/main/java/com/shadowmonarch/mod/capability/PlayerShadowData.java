package com.shadowmonarch.mod.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PlayerShadowData {
    private boolean isMonarch = false;
    private boolean hasMonarchHeart = false;
    private int shadowEssence = 0;
    private long domainCooldownEnd = 0;
    private long exchangeCooldownEnd = 0;
    private long authorityCooldownEnd = 0;
    private final List<ShadowSoldier> army = new ArrayList<>();

    public boolean isMonarch() { return isMonarch; }
    public void setMonarch(boolean monarch) { isMonarch = monarch; }

    public boolean hasMonarchHeart() { return hasMonarchHeart; }
    public void setHasMonarchHeart(boolean hasMonarchHeart) { this.hasMonarchHeart = hasMonarchHeart; }

    public int getPowerMultiplier() {
        return hasMonarchHeart ? 5 : 1;
    }

    public int getShadowEssence() { return shadowEssence; }
    public void setShadowEssence(int shadowEssence) { this.shadowEssence = Math.max(0, shadowEssence); }
    public void addEssence(int amount) { this.shadowEssence = Math.max(0, this.shadowEssence + amount); }

    public long getDomainCooldownEnd() { return domainCooldownEnd; }
    public void setDomainCooldownEnd(long t) { this.domainCooldownEnd = t; }

    public long getExchangeCooldownEnd() { return exchangeCooldownEnd; }
    public void setExchangeCooldownEnd(long t) { this.exchangeCooldownEnd = t; }

    public long getAuthorityCooldownEnd() { return authorityCooldownEnd; }
    public void setAuthorityCooldownEnd(long t) { this.authorityCooldownEnd = t; }

    public List<ShadowSoldier> getArmy() { return army; }

    public Optional<ShadowSoldier> getSoldier(UUID shadowId) {
        return army.stream().filter(s -> s.getShadowId().equals(shadowId)).findFirst();
    }

    public void addSoldier(ShadowSoldier soldier) {
        army.add(soldier);
    }

    public void removeSoldier(UUID shadowId) {
        army.removeIf(s -> s.getShadowId().equals(shadowId));
    }

    public void copyFrom(PlayerShadowData source) {
        this.isMonarch = source.isMonarch;
        this.hasMonarchHeart = source.hasMonarchHeart;
        this.shadowEssence = source.shadowEssence;
        this.domainCooldownEnd = source.domainCooldownEnd;
        this.exchangeCooldownEnd = source.exchangeCooldownEnd;
        this.authorityCooldownEnd = source.authorityCooldownEnd;
        this.army.clear();
        for (ShadowSoldier s : source.army) {
            this.army.add(ShadowSoldier.fromNBT(s.toNBT()));
        }
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("IsMonarch", isMonarch);
        tag.putBoolean("HasHeart", hasMonarchHeart);
        tag.putInt("Essence", shadowEssence);
        tag.putLong("DomainCD", domainCooldownEnd);
        tag.putLong("ExchangeCD", exchangeCooldownEnd);
        tag.putLong("AuthorityCD", authorityCooldownEnd);
        ListTag list = new ListTag();
        for (ShadowSoldier s : army) {
            list.add(s.toNBT());
        }
        tag.put("Army", list);
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        this.isMonarch = tag.getBoolean("IsMonarch");
        this.hasMonarchHeart = tag.getBoolean("HasHeart");
        this.shadowEssence = tag.getInt("Essence");
        this.domainCooldownEnd = tag.getLong("DomainCD");
        this.exchangeCooldownEnd = tag.getLong("ExchangeCD");
        this.authorityCooldownEnd = tag.getLong("AuthorityCD");
        this.army.clear();
        ListTag list = tag.getList("Army", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            this.army.add(ShadowSoldier.fromNBT(list.getCompound(i)));
        }
    }
}
