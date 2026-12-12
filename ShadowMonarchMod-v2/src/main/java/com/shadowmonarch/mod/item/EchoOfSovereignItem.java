package com.shadowmonarch.mod.item;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketSyncShadowData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class EchoOfSovereignItem extends Item {
    public EchoOfSovereignItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        if (!level.isClientSide) {
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 0.55F);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        // Throttled every 2 ticks for smooth 60+ FPS even on weak PCs
        if (level.isClientSide && remainingUseDuration % 2 == 0) {
            double angle = (32 - remainingUseDuration) * 0.5;
            double radius = 1.25;
            for (int i = 0; i < 2; i++) {
                double a = angle + (i * Math.PI);
                double px = entity.getX() + Math.cos(a) * radius;
                double pz = entity.getZ() + Math.sin(a) * radius;
                double py = entity.getY() + ((32 - remainingUseDuration) / 32.0) * 2.0;
                level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, px, py, pz, 0, 0.04, 0);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer serverPlayer) {
            ServerLevel serverLevel = serverPlayer.serverLevel();

            serverPlayer.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                if (!data.isMonarch()) {
                    data.setMonarch(true);
                    data.addEssence(20);
                    serverPlayer.sendSystemMessage(Component.translatable("msg.shadowmonarch.awakened"));
                } else {
                    data.addEssence(15);
                    serverPlayer.sendSystemMessage(Component.translatable("msg.shadowmonarch.already_awakened"));
                }
                ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), serverPlayer);
            });

            // Single clean burst packet (low particle count, high visual impact)
            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 24, 0.9, 0.9, 0.9, 0.12);
            serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.7F, 0.75F);

            serverPlayer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false));

            if (!serverPlayer.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }
}
