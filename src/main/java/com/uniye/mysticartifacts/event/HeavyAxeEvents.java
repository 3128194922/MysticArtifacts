package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 重斧命中后的一段时间内，被击飞目标的落地摔落伤害按配置倍率放大。
 * 通过实体持久化数据记录截止游戏刻，避免额外实体/能力注册。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class HeavyAxeEvents {
    public static final String TAG_FALL_AMP_UNTIL = "mysticartifacts:heavy_axe_fall_until";

    /** 原版摔落高度修正：前 3 格不造成伤害，伤害 = ceil((摔落高度 - 3 - 跳跃提升) × 倍率)。 */
    private static final float VANILLA_FALL_GRACE = 3.0F;
    /**
     * 保底有效伤害。取 0.5 是因为原版 {@code Mth.ceil} 向上取整，任何 (0, 1] 区间的有效伤害
     * 都会结算为 1 点，同时避免取整边界（恰好 1.0 可能因浮点误差变成 2 点）。
     */
    private static final float MIN_EFFECTIVE_DAMAGE = 0.5F;

    private HeavyAxeEvents() {
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL)) {
            return;
        }
        long until = data.getLong(TAG_FALL_AMP_UNTIL);
        data.remove(TAG_FALL_AMP_UNTIL);
        if (entity.level().isClientSide) {
            return;
        }
        if (entity.level().getGameTime() > until) {
            return;
        }

        float multiplier = event.getDamageMultiplier() * (float) Config.HeavyAxeFallDamageMultiplier;
        if (multiplier <= 0.0F) {
            return;
        }

        // 原版摔落高度修正会先扣掉 3 格（以及跳跃提升等级）；被击飞的目标若撞到天花板、
        // 被墙挡住或落在高台上，实际落差往往不足 3 格，修正后就变成 0 点伤害、白飞一次。
        // 这里按原版公式反推最小有效落差，保证被击飞后的这次落地必然结算一次摔落伤害；
        // 正常空地击飞（落差约 4.9 格）高于该下限，数值行为不变。
        MobEffectInstance jump = entity.getEffect(MobEffects.JUMP);
        float jumpBoost = jump == null ? 0.0F : (float) (jump.getAmplifier() + 1);
        float minDistance = VANILLA_FALL_GRACE + jumpBoost + MIN_EFFECTIVE_DAMAGE / multiplier;
        if (event.getDistance() < minDistance) {
            event.setDistance(minDistance);
        }
        event.setDamageMultiplier(multiplier);
    }
}
