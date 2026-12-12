package com.shadowmonarch.mod.item;

import com.shadowmonarch.mod.capability.ShadowDataProvider;
import com.shadowmonarch.mod.network.ModNetwork;
import com.shadowmonarch.mod.network.PacketSyncShadowData;
import com.shadowmonarch.mod.shadow.ShadowArmyManager;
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

public class HeartOfMonarchItem extends Item {
    public HeartOfMonarchItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 36;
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
            level.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide && remainingUseDuration % 2 == 0) {
            double angle = (36 - remainingUseDuration) * 0.6;
            double radius = 1.5;
            for (int i = 0; i < 3; i++) {
                double a = angle + (i * (Math.PI * 2.0 / 3.0));
                double px = entity.getX() + Math.cos(a) * radius;
                double pz = entity.getZ() + Math.sin(a) * radius;
                double py = entity.getY() + ((36 - remainingUseDuration) / 36.0) * 2.3;
                level.addParticle(ParticleTypes.DRAGON_BREATH, px, py, pz, 0, 0.05, 0);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer serverPlayer) {
            ServerLevel serverLevel = serverPlayer.serverLevel();

            serverPlayer.getCapability(ShadowDataProvider.PLAYER_SHADOW_DATA).ifPresent(data -> {
                data.setMonarch(true);
                data.setHasMonarchHeart(true); // Unlocks permanent 5x power multiplier!
                data.addEssence(100);

                // Immediately amplify any currently summoned shadows 5x
                ShadowArmyManager.refreshAllSummonedStats(serverPlayer, data);

                serverPlayer.sendSystemMessage(Component.translatable("msg.shadowmonarch.heart_awakened"));
                ModNetwork.sendToPlayer(new PacketSyncShadowData(data.serializeNBT()), serverPlayer);
            });

            serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, serverPlayer.getX(), serverPlayer.getY() + 1.1, serverPlayer.getZ(), 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.DRAGON_BREATH, serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(), 32, 1.1, 1.1, 1.1, 0.15);
            serverLevel.playSound(null, serverPlayer.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.9F, 0.7F);

            serverPlayer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 2400, 2, false, false));
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2400, 2, false, false));
            serverPlayer.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2400, 0, false, false));

            if (!serverPlayer.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }
}
