package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.init.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 小恶魔苏打的「魔化」效果结算：
 * 持有者造成的下一次伤害乘以配置倍率，随后移除效果并生成暴击粒子。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class FiendishEvents {
    private FiendishEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        Entity sourceEntity = event.getSource().getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (attacker == victim) {
            return;
        }
        MobEffect fiendish = ModEffects.FIENDISH.get();
        if (!attacker.hasEffect(fiendish)) {
            return;
        }

        event.setAmount((float) (event.getAmount() * Config.FiendishDamageMultiplier));
        attacker.removeEffect(fiendish);

        if (victim.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CRIT,
                    victim.getX(), victim.getY(0.5D), victim.getZ(),
                    12, 0.3D, 0.3D, 0.3D, 0.2D);
            serverLevel.sendParticles(ParticleTypes.ENCHANTED_HIT,
                    victim.getX(), victim.getY(0.5D), victim.getZ(),
                    6, 0.25D, 0.25D, 0.25D, 0.15D);
        }
    }
}
