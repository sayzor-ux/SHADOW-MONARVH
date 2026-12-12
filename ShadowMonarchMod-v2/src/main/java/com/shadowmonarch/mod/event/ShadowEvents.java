package com.shadowmonarch.mod.event;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketSyncShadowData;
import com.shadowmonarch.mod.network.PacketSyncShadowEntityFlag;
import com.shadowmonarch.mod.shadow.ShadowArmyManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

public class ShadowEvents {

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || event.getHand() != InteractionHand.MAIN_HAND) return;
        Entity rawTarget = event.getTarget();
        if (rawTarget instanceof PartEntity<?> part) {
            rawTarget = part.getParent();
        }
        if (event.getEntity() instanceof ServerPlayer player && rawTarget instanceof Mob mob) {
            if (ShadowArmyManager.isAlliedShadow(mob, player.getUUID())) {
                if (ShadowArmyManager.tryMountShadow(player, mob)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;

        LivingEntity deadEntity = event.getEntity();

        if (!(deadEntity instanceof Player) && !ShadowArmyManager.isShadow(deadEntity)) {
            ServerPlayer monarch = resolveMonarchKiller(event.getSource().getEntity(), event.getSource().getDirectEntity(), deadEntity);

            if (monarch != null) {
                ServerPlayer finalMonarch = monarch;
                monarch.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                    if (data.isMonarch()) {
                        ShadowArmyManager.recordKilledEntity(finalMonarch, deadEntity);
                    }
                });
            }
        }

        if (ShadowArmyManager.isShadow(deadEntity)) {
            CompoundTag tag = deadEntity.getPersistentData();
            if (tag.hasUUID(ShadowArmyManager.TAG_OWNER_UUID) && tag.hasUUID(ShadowArmyManager.TAG_SHADOW_ID)) {
                UUID ownerId = tag.getUUID(ShadowArmyManager.TAG_OWNER_UUID);
                UUID shadowId = tag.getUUID(ShadowArmyManager.TAG_SHADOW_ID);
                if (deadEntity.level() instanceof ServerLevel sl) {
                    ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(ownerId);
                    if (owner != null) {
                        owner.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                            data.getSoldier(shadowId).ifPresent(s -> {
                                s.setSummoned(false);
                                s.setActiveEntityUuid(null);
                            });
                            data.addEssence(data.hasMonarchHeart() ? 5 : 1);
                            ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), owner);
                        });
                    }
                }
            }
        }
    }

    private ServerPlayer resolveMonarchKiller(Entity sourceEntity, Entity directEntity, LivingEntity deadEntity) {
        if (!(deadEntity.level() instanceof ServerLevel sl)) return null;

        Entity[] candidates = new Entity[]{
                sourceEntity,
                directEntity,
                deadEntity.getKillCredit(),
                deadEntity.getLastHurtByMob()
        };

        for (Entity c : candidates) {
            if (c == null) continue;
            if (c instanceof PartEntity<?> part) {
                c = part.getParent();
            }
            if (c instanceof ServerPlayer sp) {
                return sp;
            }
            if (c instanceof Projectile proj && proj.getOwner() != null) {
                Entity projOwner = proj.getOwner();
                if (projOwner instanceof ServerPlayer sp) return sp;
                if (ShadowArmyManager.isShadow(projOwner)) {
                    UUID ownerId = ShadowArmyManager.getOwnerUuid(projOwner);
                    if (ownerId != null) return sl.getServer().getPlayerList().getPlayer(ownerId);
                }
            }
            if (ShadowArmyManager.isShadow(c)) {
                UUID ownerId = ShadowArmyManager.getOwnerUuid(c);
                if (ownerId != null) {
                    return sl.getServer().getPlayerList().getPlayer(ownerId);
                }
            }
            if (c instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null) {
                ServerPlayer ownerPlayer = sl.getServer().getPlayerList().getPlayer(ownable.getOwnerUUID());
                if (ownerPlayer != null) return ownerPlayer;
            }
        }
        return null;
    }

    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity().level().isClientSide) return;
        LivingEntity living = event.getEntity();
        if (ShadowArmyManager.isShadow(living)) {
            if (living.isOnFire() && living.level().canSeeSky(living.blockPosition())) {
                living.clearFire();
            }
            if (living instanceof Mob mob) {
                ShadowArmyManager.tickUniversalShadowControl(mob);
            } else {
                ShadowArmyManager.tickNonMobShadowControl(living);
            }
        }
    }

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) return;
        Entity target = event.getEntity();
        if (target instanceof PartEntity<?> part) target = part.getParent();

        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof PartEntity<?> part) attacker = part.getParent();
        if (attacker instanceof Projectile proj && proj.getOwner() != null) attacker = proj.getOwner();
        if (attacker == null) return;

        if (ShadowArmyManager.isShadow(target)) {
            UUID ownerId = ShadowArmyManager.getOwnerUuid(target);
            if (ownerId != null && (attacker.getUUID().equals(ownerId) || ShadowArmyManager.isAlliedShadow(attacker, ownerId))) {
                event.setCanceled(true);
            }
        }
        if (ShadowArmyManager.isShadow(attacker)) {
            UUID ownerId = ShadowArmyManager.getOwnerUuid(attacker);
            if (ownerId != null && (target.getUUID().equals(ownerId) || ShadowArmyManager.isAlliedShadow(target, ownerId))) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && ShadowArmyManager.isShadow(mob)) {
            UUID ownerId = ShadowArmyManager.getOwnerUuid(mob);
            if (ownerId != null && event.getNewTarget() != null) {
                if (event.getNewTarget().getUUID().equals(ownerId) || ShadowArmyManager.isAlliedShadow(event.getNewTarget(), ownerId)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity living && ShadowArmyManager.isShadow(living)) {
            ModNetwork.sendToAllTracking(new PacketSyncShadowEntityFlag(living.getId(), true), living);
        }
    }

    @SubscribeEvent
    public void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity living && ShadowArmyManager.isShadow(living) && event.getEntity() instanceof ServerPlayer sp) {
            ModNetwork.sendToPlayer(new PacketSyncShadowEntityFlag(living.getId(), true), sp);
        }
    }
}
