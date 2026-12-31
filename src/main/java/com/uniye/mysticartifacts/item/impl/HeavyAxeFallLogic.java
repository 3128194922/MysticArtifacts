package com.uniye.mysticartifacts.item.impl;

public final class HeavyAxeFallLogic {
    public static final float FALL_DAMAGE_THRESHOLD = 3.0F;

    private HeavyAxeFallLogic() {
    }

    public static float boostedDistance(float fallDistance, double bonus) {
        float base = Float.isFinite(fallDistance) && fallDistance > 0.0F ? fallDistance : 0.0F;
        double extra = Double.isFinite(bonus) && bonus > 0.0D ? bonus : 0.0D;
        double total = base + extra;
        return total > Float.MAX_VALUE ? Float.MAX_VALUE : (float) total;
    }

    public static float multipliedMultiplier(float eventMultiplier, double configMultiplier) {
        if (!Float.isFinite(eventMultiplier) || eventMultiplier <= 0.0F
                || !Double.isFinite(configMultiplier) || configMultiplier <= 0.0D) {
            return 0.0F;
        }
        double total = eventMultiplier * configMultiplier;
        return total > Float.MAX_VALUE ? Float.MAX_VALUE : (float) total;
    }

    public static int fallDamage(float boostedDistance, float multiplier) {
        if (!Float.isFinite(boostedDistance) || !Float.isFinite(multiplier) || multiplier <= 0.0F) {
            return 0;
        }
        float raw = (boostedDistance - FALL_DAMAGE_THRESHOLD) * multiplier;
        if (!(raw > 0.0F)) {
            return 0;
        }
        if (raw >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        int damage = (int) raw;
        return raw > (float) damage ? damage + 1 : damage;
    }

    /**
     * 撞地伤害经 generic() + hurt() 后是否完全没有生效（生命值吸收值均未变化）。
     * 其他模组取消伤害事件时不得兜底直接扣血；护甲减伤/吸收抵消等已生效情形也不得再次扣血。
     */
    public static boolean needsHealthFallback(float healthBefore, float healthAfter,
                                              float absorptionBefore, float absorptionAfter,
                                              boolean attackEventCanceled) {
        if (attackEventCanceled) {
            return false;
        }
        if (!Float.isFinite(healthBefore) || !Float.isFinite(healthAfter)
                || !Float.isFinite(absorptionBefore) || !Float.isFinite(absorptionAfter)) {
            return false;
        }
        boolean healthUnchanged = healthAfter >= healthBefore - 1.0E-4F;
        boolean absorptionUnchanged = absorptionAfter >= absorptionBefore - 1.0E-4F;
        return healthUnchanged && absorptionUnchanged;
    }

    /** 直接扣血兜底：按计算伤害扣除当前生命值，最低为 0（随后由调用方走正常死亡流程）。 */
    public static float fallbackHealth(float currentHealth, int damage) {
        if (!Float.isFinite(currentHealth) || damage <= 0) {
            return currentHealth;
        }
        return Math.max(0.0F, currentHealth - (float) damage);
    }
}
