package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.HeavyAxeFallLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 重斧命中后的一段时间内，被击飞目标实际离地再落地时：
 * 在本次实际摔落距离基础上固定增加 {@code HeavyAxeFallDistanceBonus}（默认 10 格），
 * 再按 {@code HeavyAxeFallDamageMultiplier}（默认 1.5）放大。
 * 优先在 LivingFallEvent 中抬高等效距离；免摔生物不触发该事件（或原版不结算伤害）时，
 * 在 LivingTickEvent 检测到实际离地后落地再兜底直接结算。
 * 通过实体持久化数据记录截止游戏刻与离地状态，避免额外实体/能力注册。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class HeavyAxeEvents {
    public static final String TAG_FALL_AMP_UNTIL = "mysticartifacts:heavy_axe_fall_until";
    public static final String TAG_FALL_AIRBORNE = "mysticartifacts:heavy_axe_fall_airborne";
    public static final String TAG_FALL_MAX_Y = "mysticartifacts:heavy_axe_fall_max_y";

    private static final Set<UUID> TRACKED = ConcurrentHashMap.newKeySet();

    private HeavyAxeEvents() {
    }

    public static void markLaunched(LivingEntity target, ServerLevel level) {
        clearFallState(target);
        if (!target.isAlive() || isCreativeInvulnerable(target)) {
            return;
        }
        CompoundTag data = target.getPersistentData();
        data.putLong(TAG_FALL_AMP_UNTIL,
                level.getGameTime() + Config.HeavyAxeFallAmpDurationTicks);
        boolean airborne = !target.onGround();
        data.putBoolean(TAG_FALL_AIRBORNE, airborne);
        if (airborne) {
            data.putDouble(TAG_FALL_MAX_Y, target.getY());
        }
        TRACKED.add(target.getUUID());
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !TRACKED.contains(entity.getUUID())) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL)) {
            return;
        }
        if (event.isCanceled()) {
            clearFallState(entity);
            return;
        }
        if (entity.isRemoved() || !entity.isAlive() || isCreativeInvulnerable(entity)) {
            clearFallState(entity);
            return;
        }
        long until = data.getLong(TAG_FALL_AMP_UNTIL);
        if (entity.level().getGameTime() > until) {
            clearFallState(entity);
            return;
        }
        if (!data.getBoolean(TAG_FALL_AIRBORNE)) {
            clearFallState(entity);
            return;
        }

        float distance = HeavyAxeFallLogic.boostedDistance(
                event.getDistance(), Config.HeavyAxeFallDistanceBonus);
        float baseMultiplier = event.getDamageMultiplier();
        boolean multiplierZeroed = baseMultiplier <= 0.0F;
        float multiplier = HeavyAxeFallLogic.multipliedMultiplier(
                multiplierZeroed ? 1.0F : baseMultiplier, Config.HeavyAxeFallDamageMultiplier);
        clearFallState(entity);

        // 免摔生物原版拒绝 fall 伤害，直接走 helper 用 generic 模拟等效撞地。
        if (HeavyAxeFallLogic.shouldApplyDirectDamage(
                entity.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE))) {
            applyDirectFallDamage(entity, distance, multiplier);
            return;
        }

        // 事件倍率被清零或跳跃提升把等效距离减到零伤时，原版结算不会扣血，直接兜底。
        // 状态已提前清除，tick 不会再次结算，避免双扣。
        float vanillaDistance = distance;
        if (entity.hasEffect(MobEffects.JUMP)) {
            vanillaDistance -= entity.getEffect(MobEffects.JUMP).getAmplifier() + 1;
        }
        if (multiplierZeroed
                || HeavyAxeFallLogic.fallDamage(vanillaDistance, multiplier) <= 0) {
            applyDirectFallDamage(entity, distance, multiplier);
            return;
        }

        // 清除刚命中攻击留下的受击无敌帧，保证短摔也能完整结算这次等效摔伤。
        entity.invulnerableTime = 0;
        event.setDistance(distance);
        event.setDamageMultiplier(multiplier);
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        // 只对命中过的目标读取持久化数据，避免所有生物 tick 无条件分配 persistentData。
        if (entity.level().isClientSide || !TRACKED.contains(entity.getUUID())) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL)) {
            clearFallState(entity);
            return;
        }
        if (entity.isRemoved() || !entity.isAlive() || isCreativeInvulnerable(entity)) {
            clearFallState(entity);
            return;
        }
        long until = data.getLong(TAG_FALL_AMP_UNTIL);
        if (entity.level().getGameTime() > until) {
            clearFallState(entity);
            return;
        }

        if (!data.getBoolean(TAG_FALL_AIRBORNE)) {
            if (!entity.onGround()) {
                data.putBoolean(TAG_FALL_AIRBORNE, true);
                data.putDouble(TAG_FALL_MAX_Y, entity.getY());
            }
            return;
        }

        if (entity.isInWater() || entity.isInLava()) {
            clearFallState(entity);
            return;
        }

        if (entity.onGround()) {
            double maxY = data.contains(TAG_FALL_MAX_Y) ? data.getDouble(TAG_FALL_MAX_Y) : entity.getY();
            float actualDistance = (float) Math.max(0.0D, maxY - entity.getY());
            clearFallState(entity);
            applyFallbackDamage(entity, actualDistance);
            return;
        }

        double maxY = data.getDouble(TAG_FALL_MAX_Y);
        if (entity.getY() > maxY) {
            data.putDouble(TAG_FALL_MAX_Y, entity.getY());
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity entity)) {
            return;
        }
        if (!TRACKED.contains(entity.getUUID())) {
            return;
        }
        clearFallState(entity);
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        clearFallState(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        clearFallState(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        clearFallState(event.getEntity());
    }

    private static void applyFallbackDamage(LivingEntity entity, float actualDistance) {
        float distance = HeavyAxeFallLogic.boostedDistance(
                actualDistance, Config.HeavyAxeFallDistanceBonus);
        float multiplier = HeavyAxeFallLogic.multipliedMultiplier(
                1.0F, Config.HeavyAxeFallDamageMultiplier);
        applyDirectFallDamage(entity, distance, multiplier);
    }

    private static void applyDirectFallDamage(LivingEntity entity, float distance, float multiplier) {
        if (!entity.isAlive() || isCreativeInvulnerable(entity)) {
            return;
        }
        int damage = HeavyAxeFallLogic.fallDamage(distance, multiplier);
        if (damage <= 0) {
            return;
        }
        // 原版 Entity.isInvulnerableTo 会拒绝 IS_FALL 与 FALL_DAMAGE_IMMUNE，
        // 鸡等免摔生物直接 hurt(fall) 无效；改用 generic 伤害模拟等效撞地，创造无敌仍保留。
        DamageSource source = entity.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)
                ? entity.damageSources().generic()
                : entity.damageSources().fall();
        entity.invulnerableTime = 0;
        entity.hurt(source, (float) damage);
    }

    private static boolean isCreativeInvulnerable(LivingEntity entity) {
        return entity instanceof Player player
                && (player.getAbilities().invulnerable || player.isSpectator());
    }

    private static void clearFallState(LivingEntity entity) {
        TRACKED.remove(entity.getUUID());
        CompoundTag data = entity.getPersistentData();
        data.remove(TAG_FALL_AMP_UNTIL);
        data.remove(TAG_FALL_AIRBORNE);
        data.remove(TAG_FALL_MAX_Y);
    }
}
