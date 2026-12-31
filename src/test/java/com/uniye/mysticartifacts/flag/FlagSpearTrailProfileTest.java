package com.uniye.mysticartifacts.flag;

import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.client.flag.FlagSpearTrailProfile;

public final class FlagSpearTrailProfileTest {
    private FlagSpearTrailProfileTest() {
    }

    public static void main(String[] args) {
        requireEquals(24, FlagSpearTrailProfile.MAX_SWINGS, "max simultaneous swings");
        requireEquals(28, FlagSpearTrailProfile.RIBBON_SAMPLES, "ribbon samples");
        requireClose(0.5D, FlagSpearTrailProfile.CORE_WIDTH_RATIO, "core width ratio");
        requireEquals(12, FlagSpearTrailProfile.FINISHER_RUNES, "finisher rune count");
        if (FlagSpearTrailProfile.FINISHER_RUNES < 8 || FlagSpearTrailProfile.FINISHER_RUNES > 14) {
            throw new AssertionError("finisher rune count must be within 8..14");
        }
        requireClose(28, FlagSpearTrailProfile.samplesForDistance(100.0D), "near samples");
        requireClose(14, FlagSpearTrailProfile.samplesForDistance(625.0D), "mid samples");
        requireClose(8, FlagSpearTrailProfile.samplesForDistance(2500.0D), "far samples");
        if (FlagSpearTrailProfile.ribbonLength(Stage.FINISHER) <= FlagSpearTrailProfile.ribbonLength(Stage.SWEEP_LEFT)) {
            throw new AssertionError("finisher ribbon should be longer than normal sweep");
        }
        if (FlagSpearTrailProfile.innerRadiusRatio(Stage.RISING_SLASH) <= FlagSpearTrailProfile.innerRadiusRatio(Stage.SWEEP_LEFT)) {
            throw new AssertionError("rising slash should have a sharper inner radius");
        }
        requireClose(5.0D, FlagSpearTrailProfile.radiusAt(5.0F), "radius");
        requireClose(0, FlagSpearTrailProfile.aimVisibility(5, 25), "clear crosshair");
        requireClose(0, FlagSpearTrailProfile.aimVisibility(0, 0), "at camera");
        requireClose(1, FlagSpearTrailProfile.aimVisibility(3, 25), "visible peripheral trail");
        float previous = 0;
        for (int i = 0; i < 90; i++) {
            double cos = Math.cos(Math.toRadians(i));
            float visibility = FlagSpearTrailProfile.aimVisibility(cos, 1);
            if (visibility < previous || visibility > 1) throw new AssertionError("aim fade " + i);
            requireClose(visibility, FlagSpearTrailProfile.aimVisibility(5 * cos, 25), "distance independent");
            previous = visibility;
        }
        requireClose(0.5D, FlagSpearTrailProfile.radiusAt(0.0F), "radius clamp");
    }

    private static void requireEquals(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void requireClose(double expected, double actual, String label) {
        if (Math.abs(expected - actual) > 1.0E-6D) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
