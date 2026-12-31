package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 重斧命中后的一段时间内，被击飞目标的摔落伤害按配置倍率放大。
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
        if (entity.level().getGameTime() <= until) {
            event.setDamageMultiplier(event.getDamageMultiplier() * (float) Config.HeavyAxeFallDamageMultiplier);
        }
    }
}
