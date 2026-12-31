package com.uniye.mysticartifacts.event;

import com.mojang.logging.LogUtils;
import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.init.ModDamageTypes;
import com.uniye.mysticartifacts.init.ModItems;
import com.uniye.mysticartifacts.init.ModSounds;
import com.uniye.mysticartifacts.item.impl.FlagSpearItem;
import com.uniye.mysticartifacts.network.FlagSpearChargeSyncPacket;
import com.uniye.mysticartifacts.network.FlagSpearTrailPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.List;

/**
 * 旗枪充能攻击：持有充能时左键（命中实体或空挥/点方块）触发范围挥舞，
 * 以插地旗枪 {@code FlagSpearEntity.burst()} 为基准：范围为配置的 {@code FlagSpearBurstRange * 2.0}，
 * 每次有效挥舞消耗 1 层并推进四段挥舞序列；伤害类型、攻击力与阵营过滤规则与插地爆发一致。
 *
 * <p>命中实体时主目标仍由原版近战结算，范围列表排除主目标；空挥时范围内全部合法目标都由范围结算。
 * 所有校验（充能、攻击冷却、同 tick 去重、目标筛选、伤害）只在服务端执行，客户端仅发送输入请求。</p>
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class FlagSpearEvents {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double CHARGE_RANGE_MULTIPLIER = 2.0D;
    private static final float MIN_ATTACK_STRENGTH = 0.9F;
    private static final String NBT_LAST_SWING_TICK = "FlagSpearLastSwingTick";
    private static final String NBT_LAST_SWING_STAGE = "FlagSpearLastSwingStage";

    private FlagSpearEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.isCanceled() || !(event.getTarget() instanceof LivingEntity primaryTarget)) return;
        performChargedSwing(player, primaryTarget);
    }

    /** 空挥请求（左键空气/方块）的服务端入口，校验与结算统一走 {@link #performChargedSwing}。 */
    public static boolean requestEmptySwing(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel)) return false;
        return performChargedSwing(player, null);
    }

    /**
     * 统一的强化范围挥舞入口。
     *
     * @param primaryTarget 原版近战命中的主目标（由原版结算，范围列表排除以免重复伤害）；空挥时为 null
     * @return 是否完成了一次有效强化挥舞（消耗充能并广播表现）
     */
    public static boolean performChargedSwing(ServerPlayer player, LivingEntity primaryTarget) {
        if (!(player.level() instanceof ServerLevel serverLevel)) return false;
        if (!player.isAlive() || player.isSpectator()) return false;

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.FLAG_SPEAR.get())) return false;

        int charge = FlagSpearItem.getCharge(stack);
        if (charge <= 0) return false;

        // 服务端攻击冷却门禁：阻止高频发包绕过原版攻击节奏
        if (player.getAttackStrengthScale(0.5F) < MIN_ATTACK_STRENGTH) return false;

        long gameTime = serverLevel.getGameTime();
        var data = player.getPersistentData();
        if (data.contains(NBT_LAST_SWING_TICK) && gameTime <= data.getLong(NBT_LAST_SWING_TICK)) {
            // 同一 tick 被多个入口（实体攻击事件、空挥包）重复触发时只结算一次
            return false;
        }

        int updatedCharge = charge - 1;
        FlagSpearItem.setCharge(stack, updatedCharge);
        // 立即回传充能层数，让客户端握持余辉/纹章呼吸随消耗即时变化
        FlagSpearChargeSyncPacket.send(player, player.getInventory().selected, updatedCharge, FlagSpearItem.MAX_CHARGE);

        int stageId = nextStage(player, gameTime);
        Stage stage = FlagSpearSwingTimeline.stageById(stageId);
        if (stage == null) return false;

        double range = Config.FlagSpearBurstRange * CHARGE_RANGE_MULTIPLIER;
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB searchArea = player.getBoundingBox().inflate(range);
        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                candidate -> isValidCandidate(player, primaryTarget, candidate)
        );

        DamageSource source = ModDamageTypes.getSource(serverLevel, ModDamageTypes.SPEAR, player, player);
        boolean anyHit = false;
        for (LivingEntity candidate : candidates) {
            // 与插地爆发一致：清空受击无敌帧，保证每次合法挥舞都能完整结算
            candidate.invulnerableTime = 0;
            if (candidate.hurt(source, damage)) {
                anyHit = true;
            }
        }
        boolean effectiveHit = anyHit || primaryTarget != null;

        Vec3 origin = player.position().add(0.0D, player.getBbHeight() * 0.55D, 0.0D);
        byte flags = (byte) (FlagSpearTrailPacket.FLAG_CHARGED
                | (effectiveHit ? FlagSpearTrailPacket.FLAG_HIT : FlagSpearTrailPacket.FLAG_QUIET));
        FlagSpearTrailPacket.send(
                serverLevel,
                player.getId(),
                FlagSpearTrailPacket.SOURCE_PLAYER,
                stageId,
                flags,
                origin,
                player.getYRot(),
                player.getXRot(),
                (float) range,
                stage.totalTicks(),
                gameTime,
                player.getRandom().nextLong()
        );
        // 与插地爆发一致的音效分级：命中用满强度，空挥降低强度避免噪声
        serverLevel.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                ModSounds.FLAG_SPEAR_BURST.get(),
                SoundSource.PLAYERS,
                effectiveHit ? 0.9F : 0.28F,
                effectiveHit ? 1.0F : 0.85F
        );
        if (primaryTarget == null) {
            // 空挥：由服务端广播挥手动画并重置攻击节奏；命中实体时挥臂与节奏重置由原版处理
            player.swing(InteractionHand.MAIN_HAND);
            player.resetAttackStrengthTicker();
        }
        LOGGER.info("FlagSpear charged swing player={} source={} stage={} charge={}->{} range={} primary={} aoeHits={} tick={}",
                player.getGameProfile().getName(), primaryTarget == null ? "empty" : "entity", stageId,
                charge, updatedCharge, round3(range), primaryTarget == null ? "-" : primaryTarget.getType().toShortString(),
                candidates.size(), gameTime);
        return true;
    }

    /** 按有效充能攻击次数推进四段循环；连续攻击中断超过阈值后重置为第一段。 */
    private static int nextStage(ServerPlayer player, long gameTime) {
        var data = player.getPersistentData();
        boolean hasHistory = data.contains(NBT_LAST_SWING_TICK);
        long previousTick = data.getLong(NBT_LAST_SWING_TICK);
        int previousStage = data.getInt(NBT_LAST_SWING_STAGE);
        int next;
        if (!hasHistory) {
            next = 1;
        } else {
            next = FlagSpearSwingTimeline.nextComboStage(previousStage,
                    gameTime - previousTick, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        }
        data.putLong(NBT_LAST_SWING_TICK, gameTime);
        data.putInt(NBT_LAST_SWING_STAGE, next);
        return next;
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0D) / 1000.0D;
    }

    private static boolean isValidCandidate(Player player, LivingEntity primaryTarget, LivingEntity candidate) {
        return candidate != player
                && candidate != primaryTarget
                && candidate.isAlive()
                && !candidate.isSpectator()
                && !candidate.isInvulnerable()
                && (!(candidate instanceof Player targetPlayer) || player.canHarmPlayer(targetPlayer));
    }
}
