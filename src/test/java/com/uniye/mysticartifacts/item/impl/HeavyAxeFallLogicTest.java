package com.uniye.mysticartifacts.item.impl;

public final class HeavyAxeFallLogicTest {
    private HeavyAxeFallLogicTest() {
    }

    public static void main(String[] args) {
        requireNear(10.5F, HeavyAxeFallLogic.boostedDistance(0.5F, 10.0D),
                "very short fall is raised by the configured bonus");
        requireNear(10.0F, HeavyAxeFallLogic.boostedDistance(0.0F, 10.0D),
                "zero fall distance still receives the bonus");
        requireNear(0.0F, HeavyAxeFallLogic.boostedDistance(-4.0F, 0.0D),
                "invalid negative distance cannot create damage");
        requireNear(12.5F, HeavyAxeFallLogic.boostedDistance(2.5F, 10.0D),
                "airborne fall height is preserved when adding bonus");

        requireNear(1.5F, HeavyAxeFallLogic.multipliedMultiplier(1.0F, 1.5D),
                "default fall multiplier applies once");
        requireNear(3.0F, HeavyAxeFallLogic.multipliedMultiplier(2.0F, 1.5D),
                "existing event multiplier is composed, not replaced");
        requireNear(0.0F, HeavyAxeFallLogic.multipliedMultiplier(0.0F, 1.5D),
                "zero event multiplier stays zero");
        requireNear(0.0F, HeavyAxeFallLogic.multipliedMultiplier(1.0F, -1.0D),
                "invalid config multiplier cannot heal or damage");

        requireEquals(0, HeavyAxeFallLogic.fallDamage(3.0F, 1.5F),
                "fall at the vanilla threshold deals no damage");
        requireEquals(1, HeavyAxeFallLogic.fallDamage(3.1F, 1.0F),
                "any positive fall above the threshold deals at least one");
        requireEquals(12, HeavyAxeFallLogic.fallDamage(10.5F, 1.5F),
                "short launched fall gets full boosted equivalent damage");
        requireEquals(11, HeavyAxeFallLogic.fallDamage(10.0F, 1.5F),
                "minimum boosted distance deals expected damage");
        requireEquals(18, HeavyAxeFallLogic.fallDamage(15.0F, 1.5F),
                "real fall height plus bonus and multiplier stacks");
        requireTrue(HeavyAxeFallLogic.fallDamage(10.0F, 1.5F) > 6,
                "short-fall boosted damage exceeds a typical axe hit so it cannot be absorbed entirely by i-frames");
        requireNear(0.0F, HeavyAxeFallLogic.multipliedMultiplier(0.0F, 1.5D),
                "zero event multiplier such as a slime block stays zero and is not bypassed");
        requireNear(0.0F, HeavyAxeFallLogic.multipliedMultiplier(1.0F, 0.0D),
                "zero config multiplier disables fall damage instead of forcing it");
        requireNear(0.3F, HeavyAxeFallLogic.multipliedMultiplier(0.2F, 1.5D),
                "soft landing blocks keep their reduced multiplier");
        requireEquals(0, HeavyAxeFallLogic.fallDamage(10.5F, 0.0F),
                "a zeroed multiplier deals no damage");
        requireEquals(12, HeavyAxeFallLogic.fallDamage(
                        HeavyAxeFallLogic.boostedDistance(0.5F, 10.0D),
                        HeavyAxeFallLogic.multipliedMultiplier(1.0F, 1.5D)),
                "short launched fall reaches vanilla fall damage calculation with boosted distance and multiplier");

        // ---- generic() 完全无效时才允许直接扣血兜底 ----
        requireTrue(HeavyAxeFallLogic.needsHealthFallback(20.0F, 20.0F, 0.0F, 0.0F, false),
                "unchanged health and absorption triggers the direct health fallback");
        requireTrue(!HeavyAxeFallLogic.needsHealthFallback(20.0F, 8.0F, 0.0F, 0.0F, false),
                "damage already applied by generic hurt must not be deducted again");
        requireTrue(!HeavyAxeFallLogic.needsHealthFallback(20.0F, 20.0F, 4.0F, 0.0F, false),
                "damage absorbed by absorption hearts counts as applied");
        requireTrue(!HeavyAxeFallLogic.needsHealthFallback(20.0F, 20.0F, 0.0F, 0.0F, true),
                "another mod cancelling the damage event must not be bypassed");
        requireTrue(!HeavyAxeFallLogic.needsHealthFallback(Float.NaN, 20.0F, 0.0F, 0.0F, false),
                "invalid health values never trigger the fallback");
        requireNear(9988.0F, HeavyAxeFallLogic.fallbackHealth(10000.0F, 12),
                "fallback deducts exactly the computed damage");
        requireNear(0.0F, HeavyAxeFallLogic.fallbackHealth(5.0F, 12),
                "fallback clamps health at zero so the normal death flow runs");
        requireNear(5.0F, HeavyAxeFallLogic.fallbackHealth(5.0F, 0),
                "zero damage fallback leaves health untouched");
    }

    private static void require(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void requireTrue(boolean value, String message) {
        require(value, message);
    }

    private static void requireEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void requireNear(float expected, float actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-4D) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }
}
