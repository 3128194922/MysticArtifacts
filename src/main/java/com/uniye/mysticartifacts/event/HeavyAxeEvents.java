package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 重斧命中后的一段时间内，被击飞目标的下一次落地摔落伤害：
 * 在本次实际摔落距离基础上固定增加 {@code HeavyAxeFallDistanceBonus}（默认 10 格），
 * 再按 {@code HeavyAxeFallDamageMultiplier}（默认 1.5）放大。
 * 通过实体持久化数据记录截止游戏刻，避免额外实体/能力注册。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class HeavyAxeEvents {
    public static final String TAG_FALL_AMP_UNTIL = "mysticartifacts:heavy_axe_fall_until";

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

        // 固定增加摔落距离：无论目标实际被击飞多高、是否撞顶或被墙挡住，
        // 本次落地都按「实际摔落距离 + 10 格」套用原版摔落高度修正与倍率结算。
        float bonus = (float) Config.HeavyAxeFallDistanceBonus;
        if (bonus > 0.0F) {
            event.setDistance(event.getDistance() + bonus);
        }
        event.setDamageMultiplier(multiplier);
    }
}
