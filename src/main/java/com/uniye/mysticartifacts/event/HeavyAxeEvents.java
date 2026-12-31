package com.uniye.mysticartifacts.event;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.HeavyAxeFallLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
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
 * 只在 LivingFallEvent 中抬高等效距离并设置倍率，由原版按 fall 伤害结算；
 * 免摔、免疫、事件取消与跳跃提升等机制一律保留，不绕过。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class HeavyAxeEvents {
    public static final String TAG_FALL_AMP_UNTIL = "mysticartifacts:heavy_axe_fall_until";
    public static final String TAG_FALL_AIRBORNE = "mysticartifacts:heavy_axe_fall_airborne";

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
        data.putBoolean(TAG_FALL_AIRBORNE, !target.onGround());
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
            clearFallState(entity);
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
        float multiplier = HeavyAxeFallLogic.multipliedMultiplier(
                event.getDamageMultiplier(), Config.HeavyAxeFallDamageMultiplier);
        boolean dealsDamage = HeavyAxeFallLogic.fallDamage(distance, multiplier) > 0;
        clearFallState(entity);

        if (dealsDamage) {
            // 清除刚命中攻击留下的受击无敌帧，保证短摔也能完整结算这次等效摔伤。
            entity.invulnerableTime = 0;
        }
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
        if (entity.isInWater() || entity.isInLava()) {
            clearFallState(entity);
            return;
        }
        if (!data.getBoolean(TAG_FALL_AIRBORNE) && !entity.onGround()) {
            data.putBoolean(TAG_FALL_AIRBORNE, true);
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

    private static boolean isCreativeInvulnerable(LivingEntity entity) {
        return entity instanceof Player player
                && (player.getAbilities().invulnerable || player.isSpectator());
    }

    private static void clearFallState(LivingEntity entity) {
        TRACKED.remove(entity.getUUID());
        CompoundTag data = entity.getPersistentData();
        data.remove(TAG_FALL_AMP_UNTIL);
        data.remove(TAG_FALL_AIRBORNE);
    }
}