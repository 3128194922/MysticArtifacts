package com.uniye.mysticartifacts.event;

import com.mojang.logging.LogUtils;
import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.HeavyAxeFallLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 重斧击飞后的撞地伤害结算（不再依赖原版 fall 伤害）：
 * <ol>
 *   <li>命中标记：记录生效截止时间，并等待目标真正离地；</li>
 *   <li>离地跟踪：记录离地后最高 Y 与实际下落距离；</li>
 *   <li>落地检测：LivingFallEvent 与 LivingTickEvent 共用统一结算入口 {@link #settleImpact}；</li>
 *   <li>伤害结算：按 {@code HeavyAxeFallDistanceBonus}（默认 10 格）与
 *       {@code HeavyAxeFallDamageMultiplier}（默认 1.5）计算撞地伤害，
 *       用 generic() + hurt() 主动结算（免摔生物同样生效），仅在 hurt 完全未生效时
 *       用 setHealth() 兜底扣血一次；</li>
 *   <li>状态清理：死亡、移除、超时、入水/岩浆、离开关卡、退出/重生、再次击飞或结算完成后清理。</li>
 * </ol>
 *
 * <p>LivingTickEvent 检测到落地后故意延后 1 tick 结算：LivingFallEvent 在同一 tick 的移动阶段触发，
 * 若它已完成结算，状态会被清除，tick 不再重复；若事件未触发或被其他模组取消，
 * 下一 tick 再由 tick 补伤。通过实体持久化数据只保存被标记目标的少量字段，
 * 并用 {@code TRACKED} UUID 集合快速过滤，避免每 tick 为全部生物创建 NBT 数据。</p>
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class HeavyAxeEvents {
    public static final String TAG_FALL_AMP_UNTIL = "mysticartifacts:heavy_axe_fall_until";
    public static final String TAG_FALL_AIRBORNE = "mysticartifacts:heavy_axe_fall_airborne";
    public static final String TAG_FALL_MAX_Y = "mysticartifacts:heavy_axe_fall_max_y";
    public static final String TAG_FALL_DISTANCE = "mysticartifacts:heavy_axe_fall_distance";
    public static final String TAG_FALL_SETTLED = "mysticartifacts:heavy_axe_fall_settled";
    public static final String TAG_FALL_LANDED_TICK = "mysticartifacts:heavy_axe_fall_landed_tick";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<UUID> TRACKED = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<SettlementProbe> SETTLEMENT_PROBE = new ThreadLocal<>();

    private HeavyAxeEvents() {
    }

    // ---------------- 标记 / 事件入口 ----------------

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
        data.putDouble(TAG_FALL_MAX_Y, target.getY());
        data.putDouble(TAG_FALL_DISTANCE, 0.0D);
        data.putBoolean(TAG_FALL_SETTLED, false);
        data.remove(TAG_FALL_LANDED_TICK);
        TRACKED.add(target.getUUID());
    }

    /** 原版落地事件：立即抑制同一次原版摔伤，并走统一撞地结算入口。 */
    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !TRACKED.contains(entity.getUUID())) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL) || data.getBoolean(TAG_FALL_SETTLED)) {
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
            // 未真正离地：不产生额外撞地伤害，保持原版行为
            clearFallState(entity);
            return;
        }
        if (event.isCanceled()) {
            // 其他模组取消了原版落地事件：本次视为 LivingFallEvent 未完成结算，留给 tick 补伤
            return;
        }
        // 有效重斧落地：阻止同次原版摔落伤害重复结算，由统一入口主动结算
        event.setCanceled(true);
        settleImpact(entity, event.getDistance(), event.getDamageMultiplier(), "fall_event");
    }

    /** 每 tick 跟踪离地/最高点/实际下落距离；落地后延后 1 tick 补伤（LivingFallEvent 已完成则不会进入）。 */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !TRACKED.contains(entity.getUUID())) {
            return;
        }
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL) || data.getBoolean(TAG_FALL_SETTLED)) {
            clearFallState(entity);
            return;
        }
        if (entity.isRemoved() || !entity.isAlive() || isCreativeInvulnerable(entity)) {
            clearFallState(entity);
            return;
        }
        long now = entity.level().getGameTime();
        long until = data.getLong(TAG_FALL_AMP_UNTIL);
        if (now > until) {
            clearFallState(entity);
            return;
        }
        if (entity.isInWater() || entity.isInLava()) {
            clearFallState(entity);
            return;
        }

        if (!data.getBoolean(TAG_FALL_AIRBORNE)) {
            if (!entity.onGround()) {
                data.putBoolean(TAG_FALL_AIRBORNE, true);
                data.putDouble(TAG_FALL_MAX_Y, entity.getY());
                data.putDouble(TAG_FALL_DISTANCE, 0.0D);
            }
            return;
        }

        double y = entity.getY();
        double maxY = data.getDouble(TAG_FALL_MAX_Y);
        if (y > maxY) {
            data.putDouble(TAG_FALL_MAX_Y, y);
            maxY = y;
        }

        if (data.contains(TAG_FALL_LANDED_TICK)) {
            // 落地已检测到：等待 LivingFallEvent 所在 tick 完成；仍未结算则 tick 补伤
            if (now > data.getLong(TAG_FALL_LANDED_TICK)) {
                float actualDistance = (float) data.getDouble(TAG_FALL_DISTANCE);
                settleImpact(entity, actualDistance, 1.0F, "tick_fallback");
            }
            return;
        }

        if (entity.onGround()) {
            data.putDouble(TAG_FALL_DISTANCE, Math.max(0.0D, maxY - y));
            data.putLong(TAG_FALL_LANDED_TICK, now);
        }
    }

    // ---------------- 统一撞地结算入口 ----------------

    /**
     * 一次击飞最多结算一次：先置位并清理状态，再计算并应用撞地伤害，防止 LivingFallEvent 与 tick、
     * generic() 与 setHealth()、重斧撞地与同次原版摔伤出现任何双重结算。
     */
    private static void settleImpact(LivingEntity entity, float actualFallDistance,
                                     float baseMultiplier, String trigger) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_FALL_AMP_UNTIL) || data.getBoolean(TAG_FALL_SETTLED)) {
            clearFallState(entity);
            return;
        }
        if (entity.isRemoved() || !entity.isAlive() || isCreativeInvulnerable(entity)) {
            clearFallState(entity);
            return;
        }
        long until = data.getLong(TAG_FALL_AMP_UNTIL);
        boolean expired = entity.level().getGameTime() > until;
        float safeDistance = Float.isFinite(actualFallDistance) && actualFallDistance > 0.0F
                ? actualFallDistance : 0.0F;
        data.putBoolean(TAG_FALL_SETTLED, true);
        data.putDouble(TAG_FALL_DISTANCE, safeDistance);
        clearFallState(entity);
        if (expired) {
            return;
        }

        float distance = HeavyAxeFallLogic.boostedDistance(
                safeDistance, Config.HeavyAxeFallDistanceBonus);
        float multiplier = HeavyAxeFallLogic.multipliedMultiplier(
                baseMultiplier, Config.HeavyAxeFallDamageMultiplier);
        int damage = HeavyAxeFallLogic.fallDamage(distance, multiplier);
        if (damage <= 0) {
            return;
        }
        applyImpactDamage(entity, safeDistance, distance, damage, trigger);
    }

    /**
     * 主动结算撞地伤害：优先 generic() + hurt()；仅当 hurt 完全未生效（生命值与吸收值均未变化）
     * 且伤害事件未被其他模组取消时，才用 setHealth() 直接扣除一次作为兜底。
     */
    private static void applyImpactDamage(LivingEntity entity, float actualDistance,
                                          float effectiveDistance, int damage, String trigger) {
        if (!entity.isAlive() || entity.isRemoved() || isCreativeInvulnerable(entity)) {
            return;
        }
        DamageSource source = entity.damageSources().generic();
        if (entity.isInvulnerableTo(source)) {
            return;
        }
        // 清除击飞命中留下的受击无敌帧，保证短摔也能完整结算本次撞地伤害
        entity.invulnerableTime = 0;
        float healthBefore = entity.getHealth();
        float absorptionBefore = entity.getAbsorptionAmount();
        SettlementProbe probe = new SettlementProbe(entity.getUUID());
        SETTLEMENT_PROBE.set(probe);
        try {
            entity.hurt(source, (float) damage);
        } finally {
            SETTLEMENT_PROBE.remove();
        }
        float healthAfter = entity.getHealth();
        float absorptionAfter = entity.getAbsorptionAmount();
        boolean hurtEffective = healthAfter < healthBefore - 1.0E-4F
                || absorptionAfter < absorptionBefore - 1.0E-4F;
        String path;
        if (hurtEffective) {
            path = "generic";
        } else if (entity.isAlive() && !entity.isRemoved()
                && HeavyAxeFallLogic.needsHealthFallback(healthBefore, healthAfter,
                absorptionBefore, absorptionAfter, probe.canceled)) {
            float newHealth = HeavyAxeFallLogic.fallbackHealth(healthAfter, damage);
            entity.setHealth(newHealth);
            path = "set_health_fallback";
            if (entity.isDeadOrDying()) {
                entity.die(source);
            }
        } else {
            path = probe.canceled ? "canceled_by_event" : "not_applied";
        }
        LOGGER.info(
                "HeavyAxe impact target={} trigger={} actualFall={} effectiveDistance={} damage={} path={} health={}->{} absorption={}->{}",
                entity.getType().toShortString(), trigger, round3(actualDistance), round3(effectiveDistance),
                damage, path, round3(healthBefore), round3(entity.getHealth()),
                round3(absorptionBefore), round3(entity.getAbsorptionAmount()));
    }

    /** 记录结算期间其他模组是否取消了这次 generic 伤害事件（LivingAttackEvent / LivingHurtEvent）。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        noteSettlementCanceled(event.getEntity(), event.isCanceled());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        noteSettlementCanceled(event.getEntity(), event.isCanceled());
    }

    private static void noteSettlementCanceled(LivingEntity entity, boolean canceled) {
        if (!canceled || entity == null) {
            return;
        }
        SettlementProbe probe = SETTLEMENT_PROBE.get();
        if (probe != null && probe.targetUuid.equals(entity.getUUID())) {
            probe.canceled = true;
        }
    }

    // ---------------- 状态清理 ----------------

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
        data.remove(TAG_FALL_DISTANCE);
        data.remove(TAG_FALL_SETTLED);
        data.remove(TAG_FALL_LANDED_TICK);
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0D) / 1000.0D;
    }

    private static final class SettlementProbe {
        private final UUID targetUuid;
        private boolean canceled;

        private SettlementProbe(UUID targetUuid) {
            this.targetUuid = targetUuid;
        }
    }
}
