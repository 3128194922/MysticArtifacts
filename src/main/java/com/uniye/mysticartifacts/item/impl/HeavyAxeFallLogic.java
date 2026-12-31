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

    public static boolean shouldApplyDirectDamage(boolean fallImmune) {
        return fallImmune;
    }
}
