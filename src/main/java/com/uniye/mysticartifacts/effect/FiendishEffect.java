package com.uniye.mysticartifacts.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 小恶魔苏打（Fiendish Soda）提供的「魔化」效果。
 *
 * <p>效果本身不逐 tick 结算：下一次由持有者造成的伤害会在
 * {@link com.uniye.mysticartifacts.event.FiendishEvents} 中按倍率放大，
 * 同时消耗该效果并播放暴击粒子。</p>
 */
public class FiendishEffect extends MobEffect {
    public static final int COLOR = 0xFF57F9;

    public FiendishEffect() {
        super(MobEffectCategory.BENEFICIAL, COLOR);
    }
}
