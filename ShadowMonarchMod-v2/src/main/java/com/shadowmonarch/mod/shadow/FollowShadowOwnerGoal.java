package com.shadowmonarch.mod.shadow;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;
import java.util.UUID;

public class FollowShadowOwnerGoal extends Goal {
    private final PathfinderMob mob;
    private final UUID ownerUuid;
    private final double speedModifier;
    private final float stopDistance;
    private final float teleportDistance;
    private ServerPlayer owner;

    public FollowShadowOwnerGoal(PathfinderMob mob, UUID ownerUuid, double speedModifier, float stopDistance, float teleportDistance) {
        this.mob = mob;
        this.ownerUuid = ownerUuid;
        this.speedModifier = speedModifier;
        this.stopDistance = stopDistance;
        this.teleportDistance = teleportDistance;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.isVehicle()) return false;
        if (mob.getTarget() != null && mob.getTarget().isAlive()) return false;
        if (!(mob.level() instanceof ServerLevel level)) return false;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(ownerUuid);
        if (player == null || player.isSpectator()) return false;
        if (mob.distanceToSqr(player) < (stopDistance * stopDistance)) return false;
        this.owner = player;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (mob.isVehicle()) return false;
        if (mob.getTarget() != null && mob.getTarget().isAlive()) return false;
        if (owner == null || !owner.isAlive()) return false;
        return mob.distanceToSqr(owner) > (stopDistance * stopDistance);
    }

    @Override
    public void tick() {
        if (owner == null) return;
        // Pathfind every 5 ticks instead of every tick to keep server TPS and client FPS high
        if (mob.tickCount % 5 != 0) return;

        mob.getLookControl().setLookAt(owner, 10.0F, (float) mob.getMaxHeadXRot());
        double distSq = mob.distanceToSqr(owner);
        if (distSq >= (teleportDistance * teleportDistance) && owner.onGround()) {
            mob.teleportTo(owner.getX() + 1.5, owner.getY(), owner.getZ() + 1.5);
            mob.getNavigation().stop();
        } else {
            mob.getNavigation().moveTo(owner, speedModifier);
        }
    }
}
