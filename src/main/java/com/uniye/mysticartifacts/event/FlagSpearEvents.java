package com.uniye.mysticartifacts.event;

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

import java.util.List;

/**
 * 旗枪充能攻击：持有充能时左键攻击触发范围爆发（与插地爆发同款），
 * 范围为插地爆发的两倍，每次有效充能攻击消耗 1 层并推进四段挥舞序列。
 * 范围判定使用玩家 AABB.inflate(range)，不再附加球形距离过滤；主目标仍由原版近战处理。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID)
public final class FlagSpearEvents {
    private static final double CHARGE_RANGE_MULTIPLIER = 2.0D;
    private static final String NBT_LAST_SWING_TICK = "FlagSpearLastSwingTick";
    private static final String NBT_LAST_SWING_STAGE = "FlagSpearLastSwingStage";

    private FlagSpearEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.isCanceled() || !(event.getTarget() instanceof LivingEntity primaryTarget)) return;

        ItemStack stack = player.getMainHandItem();
        if (!stack.is(ModItems.FLAG_SPEAR.get())) return;

        int charge = FlagSpearItem.getCharge(stack);
        if (charge <= 0) return;

        int updatedCharge = charge - 1;
        FlagSpearItem.setCharge(stack, updatedCharge);
        // 立即回传充能层数，让客户端握持余辉/纹章呼吸随消耗即时变化
        FlagSpearChargeSyncPacket.send(player, player.getInventory().selected, updatedCharge, FlagSpearItem.MAX_CHARGE);

        long gameTime = player.level().getGameTime();
        int stageId = nextStage(player, gameTime);
        Stage stage = FlagSpearSwingTimeline.stageById(stageId);
        if (stage == null) return;

        double range = Config.FlagSpearBurstRange * CHARGE_RANGE_MULTIPLIER;
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB searchArea = player.getBoundingBox().inflate(range);
        List<LivingEntity> candidates = player.level().getEntitiesOfClass(
                LivingEntity.class,
                searchArea,
                candidate -> isValidCandidate(player, primaryTarget, candidate)
        );

        DamageSource source = ModDamageTypes.getSource(player.level(), ModDamageTypes.SPEAR, player, player);
        boolean anyHit = false;
        for (LivingEntity candidate : candidates) {
            if (candidate.hurt(source, damage)) {
                anyHit = true;
            }
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            Vec3 origin = player.position().add(0.0D, player.getBbHeight() * 0.55D, 0.0D);
            byte flags = (byte) (FlagSpearTrailPacket.FLAG_CHARGED
                    | FlagSpearTrailPacket.FLAG_HIT
                    | (anyHit ? 0 : FlagSpearTrailPacket.FLAG_QUIET));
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
            serverLevel.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    ModSounds.FLAG_SPEAR_BURST.get(),
                    SoundSource.PLAYERS,
                    0.9F,
                    1.0F
            );
        }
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

    private static boolean isValidCandidate(Player player, LivingEntity primaryTarget, LivingEntity candidate) {
        return candidate != player
                && candidate != primaryTarget
                && candidate.isAlive()
                && !candidate.isSpectator()
                && !candidate.isInvulnerable()
                && (!(candidate instanceof Player targetPlayer) || player.canHarmPlayer(targetPlayer));
    }
}
