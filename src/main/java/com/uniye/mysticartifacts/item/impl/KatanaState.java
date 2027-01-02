package com.uniye.mysticartifacts.item.impl;

import com.uniye.mysticartifacts.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 血魔剑双模式状态：普通模式 / 二阶段（鬼刀模式）。
 *
 * <p>能量显示在耐久条上；主手持有血魔剑时玩家每次恢复生命都会按实际恢复量回复能量，
 * 能量达到上限（默认 10 点）后潜行右键聚合进入二阶段。
 * 二阶段下剑气与居合消耗能量，能量耗尽立即退出。</p>
 */
public final class KatanaState {
    /** 二阶段每次技能消耗的能量。 */
    public static final double CHARGE_PER_USE = 1.0D;
    /** 保留常量供 KatanaCircleSlashEntity 引用（圆斩已不再由血魔剑触发）。 */
    public static final int CIRCLE_ATTACK_DURATION_TICKS = 9;

    private static final String ENERGY_TAG = "KatanaEnergy";
    /** 二阶段结束时间戳（沿用旧 tag key，兼容已有存档的二阶段状态语义）。 */
    private static final String GHOST_UNTIL_TAG = "KatanaOpenUntil";
    private static final String AUTO_PARRY_TAG = "KatanaAutoParryLeft";

    private KatanaState() {
    }

    public static double maxCharge() {
        return Math.max(1, Config.KatanaMaxCharge);
    }

    public static double clampEnergy(double energy) {
        return Math.max(0.0D, Math.min(maxCharge(), energy));
    }

    public static boolean isFull(ItemStack stack) {
        return getEnergy(stack) >= maxCharge();
    }

    /** 聚合冲刺条件（纯函数）：能量已满且不在二阶段。 */
    public static boolean canDash(double energy, boolean open) {
        return energy >= maxCharge() && !open;
    }

    /** 从能量数值中扣除消耗（纯函数），不足时归零。 */
    public static double consumeEnergy(double energy, double cost) {
        return clampEnergy(energy - Math.max(0.0D, cost));
    }

    public static double getEnergy(ItemStack stack) {
        return stack.hasTag() ? clampEnergy(stack.getTag().getDouble(ENERGY_TAG)) : 0.0D;
    }

    public static void setEnergy(ItemStack stack, double energy) {
        stack.getOrCreateTag().putDouble(ENERGY_TAG, clampEnergy(energy));
    }

    /**
     * 增加能量并返回新值。用于主手持有时的治疗回复；恢复量可以带小数。
     */
    public static double addEnergy(ItemStack stack, double amount) {
        double newEnergy = clampEnergy(getEnergy(stack) + Math.max(0.0D, amount));
        setEnergy(stack, newEnergy);
        return newEnergy;
    }

    /** 消耗能量，不足时返回 false。 */
    public static boolean consumeCharge(ItemStack stack, double amount) {
        double cost = Math.max(0.0D, amount);
        if (getEnergy(stack) < cost) {
            return false;
        }
        setEnergy(stack, clampEnergy(getEnergy(stack) - cost));
        return true;
    }

    // ---- 二阶段状态 ----

    public static boolean isOpen(ItemStack stack, Level level) {
        long ghostUntil = getGhostUntil(stack);
        long currentTick = level != null ? level.getGameTime() : 0L;
        return ghostUntil > currentTick;
    }

    public static boolean isOpen(ItemStack stack, Level level, Entity holder) {
        long ghostUntil = getGhostUntil(stack);
        long currentTick = level != null ? level.getGameTime()
                : holder != null ? holder.level().getGameTime() : 0L;
        return ghostUntil > currentTick;
    }

    /** 无 Level 环境（属性计算等）使用：tag 存在即视为二阶段，过期由 clearExpired 清理。 */
    public static boolean hasGhostTag(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(GHOST_UNTIL_TAG);
    }

    /** 进入二阶段，同时重置本次的自动完美弹反次数。 */
    public static void openGhost(ItemStack stack, Level level) {
        if (level == null) {
            return;
        }
        stack.getOrCreateTag().putLong(GHOST_UNTIL_TAG, level.getGameTime() + Math.max(1, Config.KatanaGhostDurationTicks));
        stack.getOrCreateTag().putInt(AUTO_PARRY_TAG, Math.max(0, Config.KatanaGhostAutoParryMax));
    }

    public static void close(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(GHOST_UNTIL_TAG);
        tag.remove(AUTO_PARRY_TAG);
    }

    public static void clearExpired(ItemStack stack, long gameTime) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        if (tag.getLong(GHOST_UNTIL_TAG) <= gameTime) {
            tag.remove(GHOST_UNTIL_TAG);
            tag.remove(AUTO_PARRY_TAG);
        }
        setEnergy(stack, getEnergy(stack));
    }

    // ---- 二阶段自动完美弹反 ----

    public static int getAutoParryLeft(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(AUTO_PARRY_TAG) : 0;
    }

    public static void consumeAutoParry(ItemStack stack) {
        if (!stack.hasTag()) {
            return;
        }
        stack.getTag().putInt(AUTO_PARRY_TAG, Math.max(0, getAutoParryLeft(stack) - 1));
    }

    private static long getGhostUntil(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getLong(GHOST_UNTIL_TAG) : 0L;
    }
}
