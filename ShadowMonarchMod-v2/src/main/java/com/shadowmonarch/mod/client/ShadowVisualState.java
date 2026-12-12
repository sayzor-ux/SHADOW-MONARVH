package com.shadowmonarch.mod.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ShadowVisualState {
    public static class PoolExpandState {
        public float progress = 0.0F;
        public float targetRadius = 3.5F;
        public int holdTicks = 0;
        public boolean expanding = true;
    }

    private static final Map<UUID, PoolExpandState> PLAYER_POOLS = new HashMap<>();
    private static final Map<Integer, int[]> SHADOW_EMERGE_TICKS = new HashMap<>();

    public static void triggerPlayerPoolExpand(UUID playerUuid, float targetRadius, int holdTicks) {
        PoolExpandState state = PLAYER_POOLS.computeIfAbsent(playerUuid, k -> new PoolExpandState());
        state.targetRadius = Math.max(state.targetRadius, targetRadius);
        state.holdTicks = Math.max(state.holdTicks, holdTicks);
        state.expanding = true;
    }

    public static void startShadowEmergence(int entityId, int totalTicks) {
        SHADOW_EMERGE_TICKS.put(entityId, new int[]{totalTicks, totalTicks});
    }

    public static float getEmergeProgress(int entityId, float partialTick) {
        int[] pair = SHADOW_EMERGE_TICKS.get(entityId);
        if (pair == null) return 1.0F;
        float rem = Math.max(0.0F, pair[0] - partialTick);
        float total = Math.max(1.0F, pair[1]);
        float raw = 1.0F - (rem / total);
        raw = Math.max(0.0F, Math.min(1.0F, raw));
        return 1.0F - (1.0F - raw) * (1.0F - raw);
    }

    public static void tickClient() {
        PLAYER_POOLS.values().removeIf(state -> {
            if (state.expanding) {
                state.progress = Math.min(1.0F, state.progress + 0.08F);
                if (state.progress >= 1.0F) {
                    if (state.holdTicks > 0) {
                        state.holdTicks--;
                    } else {
                        state.expanding = false;
                    }
                }
            } else {
                state.progress = Math.max(0.0F, state.progress - 0.05F);
            }
            return !state.expanding && state.progress <= 0.001F;
        });

        SHADOW_EMERGE_TICKS.entrySet().removeIf(entry -> {
            entry.getValue()[0]--;
            return entry.getValue()[0] <= 0;
        });
    }

    public static Map<UUID, PoolExpandState> getPlayerPools() {
        return PLAYER_POOLS;
    }
}
