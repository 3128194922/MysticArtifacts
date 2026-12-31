package com.uniye.mysticartifacts.item.impl;

import com.uniye.mysticartifacts.Config;
import com.uniye.mysticartifacts.event.HeavyAxeEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 重斧：钻石斧面板，命中时把目标沿「攻击者 → 目标」方向击飞并抬高，
 * 同时标记目标下一次落地按固定额外摔落距离与倍率结算摔落伤害。
 */
public class HeavyAxeItem extends AxeItem {
    public HeavyAxeItem(Tier tier, float attackDamage, float attackSpeed, Properties properties) {
        super(tier, attackDamage, attackSpeed, properties);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (player.level() instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle();
            serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    entity.getX(), entity.getY(0.66D), entity.getZ(),
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
            serverLevel.sendParticles(ParticleTypes.CRIT,
                    entity.getX(), entity.getY(0.66D), entity.getZ(),
                    10, look.x * 0.35D, look.y * 0.35D, look.z * 0.35D, 0.15D);
        }
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker != target) {
            Vec3 away = target.position().subtract(attacker.position());
            double dx = away.x;
            double dz = away.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal < 1.0E-4D) {
                Vec3 look = attacker.getLookAngle();
                dx = look.x;
                dz = look.z;
                horizontal = Math.sqrt(dx * dx + dz * dz);
            }
            if (horizontal >= 1.0E-4D) {
                target.setDeltaMovement(
                        dx / horizontal * Config.HeavyAxeLaunchHorizontal,
                        Config.HeavyAxeLaunchVertical,
                        dz / horizontal * Config.HeavyAxeLaunchHorizontal
                );
                target.hurtMarked = true;
                if (target instanceof ServerPlayer serverPlayer) {
                    serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(target));
                }
            }
            if (target.level() instanceof ServerLevel serverLevel) {
                target.getPersistentData().putLong(HeavyAxeEvents.TAG_FALL_AMP_UNTIL,
                        serverLevel.getGameTime() + Config.HeavyAxeFallAmpDurationTicks);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        tooltipComponents.add(Component.translatable("tooltip.mysticartifacts.heavy_axe.desc")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltipComponents, isAdvanced);
    }
}
