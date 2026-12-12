package com.shadowmonarch.mod.shadow;

import com.shadowmonarch.mod.capability.PlayerShadowData;
import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.capability.ShadowSoldier;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketSyncShadowData;
import com.shadowmonarch.mod.network.PacketSyncShadowSpawnAnim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public class ShadowArmyManager {
    public static final String TAG_IS_SHADOW = "ShadowMonarch_IsShadow";
    public static final String TAG_OWNER_UUID = "ShadowMonarch_Owner";
    public static final String TAG_SHADOW_ID = "ShadowMonarch_ShadowId";

    private static final Map<UUID, List<DeadSoulRecord>> RECENT_SOULS = new HashMap<>();

    public record DeadSoulRecord(String entityTypeId, String displayName, Vec3 pos,
                                 double maxHp, double atk, double spd,
                                 CompoundTag cleanNbt, long expireTick) {}

    public static void recordKilledEntity(ServerPlayer killer, LivingEntity entity) {
        if (entity instanceof Player) return;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null) return;

        double maxHp = entity.getAttribute(Attributes.MAX_HEALTH) != null ? entity.getAttributeValue(Attributes.MAX_HEALTH) : 20.0;
        double atk = entity.getAttribute(Attributes.ATTACK_DAMAGE) != null ? entity.getAttributeValue(Attributes.ATTACK_DAMAGE) : 5.0;
        double spd = entity.getAttribute(Attributes.MOVEMENT_SPEED) != null ? entity.getAttributeValue(Attributes.MOVEMENT_SPEED) : 0.28;

        CompoundTag savedNbt = new CompoundTag();
        try {
            entity.saveWithoutId(savedNbt);
        } catch (Exception ignored) {}

        // Strip transient, position, death, and AI-lock tags so ANY modded entity spawns cleanly alive
        String[] stripKeys = {
                "UUID", "Pos", "Motion", "Rotation", "Health", "AbsorptionAmount",
                "DeathTime", "HurtTime", "HurtByTimestamp", "ActiveEffects",
                "Passengers", "Leash", "Brain", "SleepingX", "SleepingY", "SleepingZ",
                // Modded boss / dragon / creature death & phase flags (Ice & Fire, Cataclysm, Mowzie's, Twilight Forest, etc.)
                "DeathStage", "ModelDead", "Sleeping", "Tamed", "Sitting",
                "IsDead", "Dead", "Dying", "DeathTicks", "AnimationTick", "AnimationState",
                "BossPhase", "Phase", "Invulnerable", "AngerTime", "AngryAt"
        };
        for (String k : stripKeys) {
            savedNbt.remove(k);
        }

        String name = entity.hasCustomName() && entity.getCustomName() != null
                ? entity.getCustomName().getString()
                : entity.getType().getDescription().getString();

        DeadSoulRecord record = new DeadSoulRecord(
                key.toString(),
                name,
                entity.position(),
                Math.max(10.0, maxHp),
                Math.max(3.5, atk),
                Math.max(0.24, spd),
                savedNbt,
                entity.level().getGameTime() + 600
        );

        List<DeadSoulRecord> list = RECENT_SOULS.computeIfAbsent(killer.getUUID(), k -> new ArrayList<>());
        if (list.size() > 30) list.remove(0);
        list.add(record);
    }

    public static void tryExtractShadow(ServerPlayer player) {
        player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            if (!data.isMonarch()) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                return;
            }

            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            List<DeadSoulRecord> list = RECENT_SOULS.getOrDefault(player.getUUID(), Collections.emptyList());
            list.removeIf(r -> r.expireTick() < now);

            DeadSoulRecord closest = null;
            double bestDist = 18.0 * (data.hasMonarchHeart() ? 1.5 : 1.0);
            for (DeadSoulRecord r : list) {
                double d = r.pos().distanceTo(player.position());
                if (d <= bestDist) {
                    bestDist = d;
                    closest = r;
                }
            }

            if (closest == null) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.no_soul"));
                return;
            }

            list.remove(closest);

            // With Monarch Heart: 100% extraction success rate; otherwise 90%
            float chance = data.hasMonarchHeart() ? 1.0f : 0.90f;
            if (level.random.nextFloat() <= chance) {
                ShadowSoldier soldier = new ShadowSoldier(
                        UUID.randomUUID(),
                        closest.entityTypeId(),
                        "Тінь: " + closest.displayName(),
                        1,
                        closest.maxHp(),
                        closest.atk(),
                        closest.spd(),
                        closest.cleanNbt()
                );
                data.addSoldier(soldier);
                data.addEssence(data.hasMonarchHeart() ? 10 : 4);

                summonShadow(player, data, soldier, closest.pos());

                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, closest.pos().x, closest.pos().y + 0.8, closest.pos().z, 18, 0.6, 0.8, 0.6, 0.06);
                level.playSound(null, player.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.6F, 0.65F);

                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.arise_success", closest.displayName()));
            } else {
                level.sendParticles(ParticleTypes.SMOKE, closest.pos().x, closest.pos().y + 0.5, closest.pos().z, 12, 0.4, 0.4, 0.4, 0.04);
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.arise_fail"));
            }

            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), player);
        });
    }

    public static void summonShadow(ServerPlayer owner, PlayerShadowData data, ShadowSoldier soldier, Vec3 spawnPos) {
        ServerLevel level = owner.serverLevel();
        dismissShadowEntityOnly(level, soldier);

        EntityType<?> type = soldier.resolveEntityType();
        if (type == null) return;

        Entity created = type.create(level);
        if (!(created instanceof LivingEntity living)) return;

        try {
            CompoundTag nbt = soldier.getSavedEntityNbt().copy();
            living.load(nbt);
        } catch (Exception ignored) {}

        // Make tameable/rideable vanilla & modded mobs recognize owner automatically
        prepareTamedAndRideableState(living, owner);

        living.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        living.setUUID(UUID.randomUUID());
        living.setInvulnerable(false);
        living.deathTime = 0;
        living.hurtTime = 0;

        CompoundTag persistent = living.getPersistentData();
        persistent.putBoolean(TAG_IS_SHADOW, true);
        persistent.putUUID(TAG_OWNER_UUID, owner.getUUID());
        persistent.putUUID(TAG_SHADOW_ID, soldier.getShadowId());

        living.setCustomName(Component.literal("§5[Lv." + soldier.getLevel() + "] §d" + soldier.getCustomName()));
        living.setCustomNameVisible(true);

        applyStatsToEntity(living, soldier, data.hasMonarchHeart());

        if (living instanceof Mob mob) {
            mob.setPersistenceRequired();
            configureShadowAI(mob, owner);
        }

        level.addFreshEntity(living);
        float poolRad = data.hasMonarchHeart() ? 5.5F : 3.8F;
        ModNetwork.sendToAllTracking(new PacketSyncShadowSpawnAnim(living.getId(), 24, true, owner.getUUID(), poolRad, 22), living);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spawnPos.x, spawnPos.y + 0.6, spawnPos.z, 10, 0.4, 0.6, 0.4, 0.04);

        soldier.setSummoned(true);
        soldier.setActiveEntityUuid(living.getUUID());
    }

    private static void prepareTamedAndRideableState(LivingEntity entity, ServerPlayer owner) {
        if (entity instanceof TamableAnimal tamable) {
            tamable.setTame(true);
            tamable.setOwnerUUID(owner.getUUID());
            tamable.setOrderedToSit(false);
        }
        if (entity instanceof AbstractHorse horse) {
            horse.setTamed(true);
            horse.setOwnerUUID(owner.getUUID());
        }
        // Universal NBT patch for modded tameable/rideable creatures (Ice & Fire Dragons, Alex's Mobs, Mowzie's, etc.)
        try {
            CompoundTag patch = new CompoundTag();
            entity.saveWithoutId(patch);
            if (patch.contains("Tamed")) patch.putBoolean("Tamed", true);
            if (patch.contains("OwnerUUID")) patch.putUUID("OwnerUUID", owner.getUUID());
            if (patch.contains("Owner")) patch.putUUID("Owner", owner.getUUID());
            if (patch.contains("Saddled")) patch.putBoolean("Saddled", true);
            if (patch.contains("Saddle")) patch.putBoolean("Saddle", true);
            if (patch.contains("Sitting")) patch.putBoolean("Sitting", false);
            if (patch.contains("Sleeping")) patch.putBoolean("Sleeping", false);
            if (patch.contains("ModelDead")) patch.putBoolean("ModelDead", false);
            if (patch.contains("DeathStage")) patch.putInt("DeathStage", 0);
            if (patch.contains("AgeTicks") && patch.getInt("AgeTicks") < 50000) {
                patch.putInt("AgeTicks", 50000);
            }
            entity.load(patch);
        } catch (Exception ignored) {}
    }

    public static boolean tryMountShadow(ServerPlayer player, Mob shadowMob) {
        if (!isAlliedShadow(shadowMob, player.getUUID())) return false;
        if (player.isVehicle() || shadowMob.isVehicle()) return false;

        prepareTamedAndRideableState(shadowMob, player);
        shadowMob.setTarget(null);
        player.startRiding(shadowMob, true);
        return true;
    }

    public static void dismissShadow(ServerPlayer owner, PlayerShadowData data, ShadowSoldier soldier) {
        dismissShadowEntityOnly(owner.serverLevel(), soldier);
        soldier.setSummoned(false);
        soldier.setActiveEntityUuid(null);
    }

    private static void dismissShadowEntityOnly(ServerLevel level, ShadowSoldier soldier) {
        if (soldier.getActiveEntityUuid() != null) {
            Entity existing = level.getEntity(soldier.getActiveEntityUuid());
            if (existing != null) {
                level.sendParticles(ParticleTypes.SMOKE, existing.getX(), existing.getY() + 0.5, existing.getZ(), 6, 0.3, 0.4, 0.3, 0.03);
                existing.discard();
            }
        }
    }

    public static void toggleAllShadows(ServerPlayer owner) {
        owner.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            if (!data.isMonarch()) {
                owner.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                return;
            }
            boolean anySummoned = data.getArmy().stream().anyMatch(ShadowSoldier::isSummoned);
            int total = data.getArmy().size();
            int index = 0;
            for (ShadowSoldier s : data.getArmy()) {
                if (anySummoned) {
                    dismissShadow(owner, data, s);
                } else {
                    double angle = (index * Math.PI * 2.0) / Math.max(1, total);
                    double radius = 2.0 + (index / 8) * 1.5;
                    Vec3 offset = owner.position().add(Math.cos(angle) * radius, 0.2, Math.sin(angle) * radius);
                    summonShadow(owner, data, s, offset);
                    index++;
                }
            }
            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), owner);
        });
    }

    public static void upgradeSoldier(ServerPlayer owner, UUID shadowId) {
        owner.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            data.getSoldier(shadowId).ifPresent(soldier -> {
                int cost = soldier.getUpgradeCost();
                if (data.getShadowEssence() >= cost) {
                    data.addEssence(-cost);
                    soldier.setLevel(soldier.getLevel() + 1);

                    if (soldier.isSummoned() && soldier.getActiveEntityUuid() != null) {
                        Entity e = owner.serverLevel().getEntity(soldier.getActiveEntityUuid());
                        if (e instanceof LivingEntity living && living.isAlive()) {
                            applyStatsToEntity(living, soldier, data.hasMonarchHeart());
                            living.setCustomName(Component.literal("§5[Lv." + soldier.getLevel() + "] §d" + soldier.getCustomName()));
                        }
                    }
                    owner.serverLevel().playSound(null, owner.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.3F);
                    ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), owner);
                }
            });
        });
    }

    public static void refreshAllSummonedStats(ServerPlayer owner, PlayerShadowData data) {
        ServerLevel level = owner.serverLevel();
        for (ShadowSoldier soldier : data.getArmy()) {
            if (soldier.isSummoned() && soldier.getActiveEntityUuid() != null) {
                Entity e = level.getEntity(soldier.getActiveEntityUuid());
                if (e instanceof LivingEntity living && living.isAlive()) {
                    applyStatsToEntity(living, soldier, data.hasMonarchHeart());
                }
            }
        }
    }

    public static void applyStatsToEntity(LivingEntity entity, ShadowSoldier soldier, boolean hasHeart) {
        AttributeInstance hpAttr = entity.getAttribute(Attributes.MAX_HEALTH);
        if (hpAttr != null) {
            hpAttr.setBaseValue(soldier.getScaledMaxHealth(hasHeart));
            entity.setHealth((float) soldier.getScaledMaxHealth(hasHeart));
        }
        AttributeInstance atkAttr = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atkAttr != null) {
            atkAttr.setBaseValue(soldier.getScaledAttackDamage(hasHeart));
        }
        AttributeInstance spdAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spdAttr != null) {
            spdAttr.setBaseValue(soldier.getScaledMoveSpeed(hasHeart));
        }
    }

    /**
     * Ability 1: Monarch's Domain (Домен Монарха)
     */
    public static void activateMonarchsDomain(ServerPlayer player) {
        player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            if (!data.isMonarch()) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                return;
            }
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            if (now < data.getDomainCooldownEnd()) {
                long sec = (data.getDomainCooldownEnd() - now) / 20 + 1;
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.cooldown", sec));
                return;
            }

            int mult = data.getPowerMultiplier();
            int duration = 300 * mult;
            int amp = data.hasMonarchHeart() ? 4 : 1;
            double radius = 24.0 * mult;

            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, amp, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, Math.min(3, amp), false, false));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, Math.min(3, amp), false, false));

            AABB box = player.getBoundingBox().inflate(radius);
            List<LivingEntity> shadows = level.getEntitiesOfClass(LivingEntity.class, box, m -> isAlliedShadow(m, player.getUUID()));
            for (LivingEntity s : shadows) {
                s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, amp, false, false));
                s.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, Math.min(3, amp), false, false));
                s.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, duration, Math.min(3, amp), false, false));
                s.heal(s.getMaxHealth() * (data.hasMonarchHeart() ? 1.0F : 0.35F));
            }

            for (int i = 0; i < 16; i++) {
                double a = (i * Math.PI * 2.0) / 16.0;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        player.getX() + Math.cos(a) * 4.0, player.getY() + 0.3, player.getZ() + Math.sin(a) * 4.0,
                        1, 0, 0.1, 0, 0.02);
            }
            ModNetwork.sendToAllTracking(new PacketSyncShadowSpawnAnim(-1, 0, true, player.getUUID(), (float) Math.min(12.0, 4.5 * mult), 45), player);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.7F, 0.5F);

            data.setDomainCooldownEnd(now + (data.hasMonarchHeart() ? 120 : 400));
            player.sendSystemMessage(Component.translatable("msg.shadowmonarch.domain_active"));
            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), player);
        });
    }

    /**
     * Ability 2: Shadow Exchange (Обмін Тінями)
     */
    public static void activateShadowExchange(ServerPlayer player, UUID targetShadowId) {
        player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            if (!data.isMonarch()) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                return;
            }
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            if (now < data.getExchangeCooldownEnd()) {
                long sec = (data.getExchangeCooldownEnd() - now) / 20 + 1;
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.cooldown", sec));
                return;
            }

            LivingEntity chosenEntity = null;
            if (targetShadowId != null) {
                Optional<ShadowSoldier> opt = data.getSoldier(targetShadowId);
                if (opt.isPresent() && opt.get().isSummoned() && opt.get().getActiveEntityUuid() != null) {
                    Entity e = level.getEntity(opt.get().getActiveEntityUuid());
                    if (e instanceof LivingEntity le && le.isAlive()) chosenEntity = le;
                }
            }

            if (chosenEntity == null) {
                double bestDist = -1;
                for (ShadowSoldier s : data.getArmy()) {
                    if (s.isSummoned() && s.getActiveEntityUuid() != null) {
                        Entity e = level.getEntity(s.getActiveEntityUuid());
                        if (e instanceof LivingEntity le && le.isAlive()) {
                            double d = le.distanceToSqr(player);
                            if (d > bestDist) {
                                bestDist = d;
                                chosenEntity = le;
                            }
                        }
                    }
                }
            }

            if (chosenEntity == null) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.exchange_none"));
                return;
            }

            Vec3 playerPos = player.position();
            Vec3 shadowPos = chosenEntity.position();

            player.teleportTo(shadowPos.x, shadowPos.y, shadowPos.z);
            chosenEntity.teleportTo(playerPos.x, playerPos.y, playerPos.z);

            level.sendParticles(ParticleTypes.PORTAL, shadowPos.x, shadowPos.y + 1.0, shadowPos.z, 15, 0.4, 0.7, 0.4, 0.1);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.7F);

            data.setExchangeCooldownEnd(now + (data.hasMonarchHeart() ? 40 : 200));
            player.sendSystemMessage(Component.translatable("msg.shadowmonarch.exchange_done"));
            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), player);
        });
    }

    /**
     * Ability 3: Ruler's Authority (Влада Правителя)
     */
    public static void activateRulersAuthority(ServerPlayer player) {
        player.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
            if (!data.isMonarch()) {
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.not_monarch"));
                return;
            }
            ServerLevel level = player.serverLevel();
            long now = level.getGameTime();
            if (now < data.getAuthorityCooldownEnd()) {
                long sec = (data.getAuthorityCooldownEnd() - now) / 20 + 1;
                player.sendSystemMessage(Component.translatable("msg.shadowmonarch.cooldown", sec));
                return;
            }

            int mult = data.getPowerMultiplier();
            double range = 10.0 + (mult * 2.5);
            float damage = 8.0F * mult;
            double knockback = 1.6 * Math.min(3.0, mult * 0.6);

            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 center = eye.add(look.scale(range * 0.5));
            AABB box = new AABB(eye, eye.add(look.scale(range))).inflate(3.5);

            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e != player && !isAlliedShadow(e, player.getUUID()));

            for (LivingEntity target : targets) {
                target.hurt(player.damageSources().magic(), damage);
                target.push(look.x * knockback, 0.45, look.z * knockback);
                target.hurtMarked = true;
            }

            level.sendParticles(ParticleTypes.SONIC_BOOM, center.x, center.y, center.z, 1, 0, 0, 0, 0);
            level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.75F, 1.1F);

            data.setAuthorityCooldownEnd(now + (data.hasMonarchHeart() ? 30 : 120));
            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), player);
        });
    }

    public static void configureShadowAI(Mob mob, ServerPlayer owner) {
        mob.setTarget(null);
        try {
            mob.targetSelector.removeAllGoals(g -> true);
        } catch (Exception ignored) {}

        if (mob instanceof PathfinderMob pathMob) {
            boolean hasAttackGoal = pathMob.goalSelector.getAvailableGoals().stream()
                    .anyMatch(g -> g.getGoal() instanceof MeleeAttackGoal);
            if (!hasAttackGoal) {
                pathMob.goalSelector.addGoal(2, new MeleeAttackGoal(pathMob, 1.25D, true));
            }
            pathMob.goalSelector.addGoal(0, new FloatGoal(pathMob));
            pathMob.goalSelector.addGoal(3, new FollowShadowOwnerGoal(pathMob, owner.getUUID(), 1.2D, 4.5F, 28.0F));
        }

        mob.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(mob, LivingEntity.class, 12, true, false, target -> {
            if (target == null || !target.isAlive()) return false;
            if (target.getUUID().equals(owner.getUUID())) return false;
            if (isAlliedShadow(target, owner.getUUID())) return false;
            return target instanceof Enemy || target == owner.getLastHurtMob() || target == owner.getLastHurtByMob();
        }));
    }

    public static boolean isShadow(Entity entity) {
        return entity != null && entity.getPersistentData().getBoolean(TAG_IS_SHADOW);
    }

    public static boolean isAlliedShadow(Entity entity, UUID ownerUuid) {
        if (!isShadow(entity)) return false;
        CompoundTag tag = entity.getPersistentData();
        return tag.hasUUID(TAG_OWNER_UUID) && tag.getUUID(TAG_OWNER_UUID).equals(ownerUuid);
    }

    public static UUID getOwnerUuid(Entity entity) {
        if (!isShadow(entity)) return null;
        CompoundTag tag = entity.getPersistentData();
        return tag.hasUUID(TAG_OWNER_UUID) ? tag.getUUID(TAG_OWNER_UUID) : null;
    }

    public static void tickNonMobShadowControl(LivingEntity living) {
        UUID ownerId = getOwnerUuid(living);
        if (ownerId == null || !(living.level() instanceof ServerLevel level)) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null || !owner.isAlive()) return;

        if ((living.tickCount + living.getId()) % 12 == 0) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    living.getX(), living.getY() + living.getBbHeight() * 0.45, living.getZ(),
                    1, living.getBbWidth() * 0.25, living.getBbHeight() * 0.25, living.getBbWidth() * 0.25, 0.005);
        }
        if ((living.tickCount + living.getId()) % 10 != 0) return;

        if (living.distanceToSqr(owner) > 784.0 && owner.onGround()) {
            living.teleportTo(owner.getX() + (level.random.nextDouble() - 0.5) * 3.0,
                    owner.getY(),
                    owner.getZ() + (level.random.nextDouble() - 0.5) * 3.0);
        }
    }

    public static void tickUniversalShadowControl(Mob mob) {
        UUID ownerId = getOwnerUuid(mob);
        if (ownerId == null || !(mob.level() instanceof ServerLevel level)) return;

        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner == null || !owner.isAlive()) return;

        // 1. If the Monarch is riding this shadow
        if (mob.getFirstPassenger() == owner) {
            mob.setTarget(null);
            mob.fallDistance = 0.0F;
            owner.fallDistance = 0.0F;

            float forward = owner.zza;
            float strafe = owner.xxa;
            mob.setYRot(owner.getYRot());
            mob.yRotO = mob.getYRot();
            mob.setXRot(owner.getXRot() * 0.5F);
            mob.setYBodyRot(mob.getYRot());
            mob.setYHeadRot(mob.getYRot());

            ResourceLocation typeKey = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
            String typeName = typeKey != null ? typeKey.toString() : "";
            boolean canFly = mob instanceof FlyingAnimal
                    || mob.isNoGravity()
                    || typeName.contains("dragon")
                    || typeName.contains("griffin")
                    || typeName.contains("hippogryph")
                    || typeName.contains("wyvern");

            if (canFly) {
                mob.setNoGravity(true);
                Vec3 look = owner.getLookAngle();
                double speed = 0.75;
                Vec3 move = Vec3.ZERO;
                if (forward > 0.01F) {
                    move = move.add(look.scale(speed * forward));
                } else if (forward < -0.01F) {
                    move = move.add(look.scale(speed * 0.5 * forward));
                }
                if (Math.abs(strafe) > 0.01F) {
                    Vec3 side = new Vec3(-look.z, 0, look.x).normalize().scale(speed * 0.6 * strafe);
                    move = move.add(side);
                }
                mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6).add(move.scale(0.4)));
            } else {
                mob.setSpeed((float) mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                mob.travel(new Vec3(strafe, 0.0D, forward));
            }
            return;
        } else if (mob.isNoGravity() && !(mob instanceof FlyingAnimal)) {
            mob.setNoGravity(false);
        }

        // 2. Staggered ambient particle
        int phase = (mob.tickCount + mob.getId()) % 12;
        if (phase == 0) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    mob.getX(), mob.getY() + mob.getBbHeight() * 0.45, mob.getZ(),
                    1, mob.getBbWidth() * 0.25, mob.getBbHeight() * 0.25, mob.getBbWidth() * 0.25, 0.005);
        }

        // 3. Staggered AI & Brain sync (supports both Goal-based and Brain-based modded mobs!)
        if ((mob.tickCount + mob.getId()) % 10 != 0) return;

        LivingEntity currentTarget = mob.getTarget();
        if (currentTarget != null && (currentTarget.getUUID().equals(ownerId) || isAlliedShadow(currentTarget, ownerId))) {
            mob.setTarget(null);
            clearBrainAttackTarget(mob);
            currentTarget = null;
        }

        LivingEntity chosenTarget = null;
        LivingEntity ownerTarget = owner.getLastHurtMob();
        if (ownerTarget != null && ownerTarget.isAlive() && !ownerTarget.getUUID().equals(ownerId)
                && !isAlliedShadow(ownerTarget, ownerId) && ownerTarget.distanceToSqr(mob) < 900.0) {
            chosenTarget = ownerTarget;
        } else if (owner.getLastHurtByMob() != null && owner.getLastHurtByMob().isAlive()
                && !owner.getLastHurtByMob().getUUID().equals(ownerId)
                && !isAlliedShadow(owner.getLastHurtByMob(), ownerId) && owner.getLastHurtByMob().distanceToSqr(mob) < 900.0) {
            chosenTarget = owner.getLastHurtByMob();
        } else if (currentTarget == null || !currentTarget.isAlive()) {
            AABB box = mob.getBoundingBox().inflate(16.0);
            List<LivingEntity> hostiles = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !(e instanceof Player) && !isShadow(e)
                            && (e instanceof Enemy || (e instanceof Mob m && m.getTarget() == owner)));
            if (!hostiles.isEmpty()) {
                chosenTarget = hostiles.get(0);
            }
        }

        if (chosenTarget != null) {
            mob.setTarget(chosenTarget);
            syncBrainAttackTarget(mob, chosenTarget);
        }

        double distSq = mob.distanceToSqr(owner);
        if (distSq > 784.0 && owner.onGround()) {
            mob.teleportTo(owner.getX() + (level.random.nextDouble() - 0.5) * 3.0,
                    owner.getY(),
                    owner.getZ() + (level.random.nextDouble() - 0.5) * 3.0);
        } else if (distSq > 36.0 && mob.getTarget() == null) {
            mob.getNavigation().moveTo(owner, 1.25);
            if (!(mob instanceof PathfinderMob)) {
                mob.getMoveControl().setWantedPosition(owner.getX(), owner.getY(), owner.getZ(), 1.25);
            }
        }
    }

    private static void syncBrainAttackTarget(Mob mob, LivingEntity target) {
        try {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
            mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
        } catch (Exception ignored) {}
    }

    private static void clearBrainAttackTarget(Mob mob) {
        try {
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
        } catch (Exception ignored) {}
    }
}
