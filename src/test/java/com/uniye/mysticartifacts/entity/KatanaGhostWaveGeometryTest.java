package com.uniye.mysticartifacts.entity;

import java.util.ArrayList;
import java.util.List;

/**
 * 鬼刀血月剑气几何/碰撞纯逻辑单元测试（不依赖 Minecraft 运行时）。
 * 运行方式见 Docs/KatanaGhostWave.md。
 */
public final class KatanaGhostWaveGeometryTest {
    private static final float INF = Float.POSITIVE_INFINITY;
    private static final float EPS = 1.0E-4F;

    private KatanaGhostWaveGeometryTest() {
    }

    public static void main(String[] args) {
        testFrontCenterBladeHits();
        testConcaveCavityMisses();
        testTipsHit();
        testOutsideMisses();
        testRollChangesCollision();
        testVerticalAndNearVerticalNoNaN();
        testHighSpeedSweep();
        testWallBeforeAndBehindTarget();
        testCrescentEdgeHitsWallAndCavityPasses();
        testNonFullBlockShapeBoxes();
        testRangeConfigurationHelper();
        testTextureContourConsistency();
        System.out.println("PASS: Katana ghost wave geometry and sweep collision tests");
    }

    private static void testFrontCenterBladeHits() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        check(KatanaGhostWaveGeometry.containsLocalPoint(0.0F, -0.45F), "center band should be solid");
        float atStart = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0, -0.45, 0, 0.10, 0.06, 0.05));
        check(atStart == 0.0F, "center blade overlapping at t=0 should hit immediately, got " + atStart);
        float onPath = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0, -0.45, 0.5, 0.10, 0.06, 0.05));
        check(finiteInUnit(onPath) && onPath > 0.2F && onPath < 0.45F,
                "center blade in path should hit around t=0.3, got " + onPath);
    }

    private static void testConcaveCavityMisses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        check(!KatanaGhostWaveGeometry.containsLocalPoint(0.0F, 0.15F), "cavity should be empty");
        float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0, 0.15, 0.3, 0.25, 0.12, 0.06));
        check(!Float.isFinite(hit), "concave transparent cavity must not hit, got " + hit);
    }

    private static void testTipsHit() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        check(KatanaGhostWaveGeometry.containsLocalPoint(1.49F, 0.56F), "right tip should be solid");
        check(KatanaGhostWaveGeometry.containsLocalPoint(-1.49F, 0.56F), "left tip should be solid");
        float right = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(1.49, 0.56, 0.5, 0.025, 0.025, 0.05));
        float left = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(-1.49, 0.56, 0.5, 0.025, 0.025, 0.05));
        check(finiteInUnit(right), "right tip should hit, got " + right);
        check(finiteInUnit(left), "left tip should hit, got " + left);
    }

    private static void testOutsideMisses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        float below = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0, -0.90, 0.5, 0.2, 0.05, 0.05));
        float farSide = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(2.40, 0.0, 0.5, 0.1, 0.2, 0.05));
        float aboveTips = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0, 0.78, 0.5, 0.2, 0.03, 0.05));
        check(!Float.isFinite(below), "outside below crescent must not hit, got " + below);
        check(!Float.isFinite(farSide), "outside right of crescent must not hit, got " + farSide);
        check(!Float.isFinite(aboveTips), "above crescent must not hit, got " + aboveTips);
    }

    private static void testRollChangesCollision() {
        KatanaGhostWaveGeometry.Orientation unrolled = orientation(0, 0, 1, 0);
        KatanaGhostWaveGeometry.Orientation rolled = orientation(0, 0, 1, 35);
        float localX = 1.49F;
        float localY = 0.56F;
        float wx = rolled.rx * localX + rolled.ux * localY;
        float wy = rolled.ry * localX + rolled.uy * localY;
        float wz = rolled.rz * localX + rolled.uz * localY;
        KatanaGhostWaveGeometry.Bounds rolledTipBox = box(wx, wy, wz, 0.02, 0.02, 0.06);
        float rolledHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, rolled, 0, 0, 1, rolledTipBox);
        float unrolledHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, unrolled, 0, 0, 1, rolledTipBox);
        check(finiteInUnit(rolledHit), "35-degree rolled tip box should hit rolled wave, got " + rolledHit);
        check(!Float.isFinite(unrolledHit), "rolled tip box must miss unrolled wave, got " + unrolledHit);
        float unrolledTipHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, unrolled, 0, 0, 1, box(localX, localY, 0, 0.02, 0.02, 0.06));
        float rolledTipMiss = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, rolled, 0, 0, 1, box(localX, localY, 0, 0.02, 0.02, 0.06));
        check(finiteInUnit(unrolledTipHit), "unrolled tip box should hit unrolled wave");
        check(!Float.isFinite(rolledTipMiss), "unrolled tip box must miss rolled wave, got " + rolledTipMiss);
    }

    private static void testVerticalAndNearVerticalNoNaN() {
        float[][] directions = {
                {0.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 0.0F},
                {0.02F, 0.9997F, 0.02F}, {-0.01F, -0.9999F, 0.03F}
        };
        for (float[] direction : directions) {
            for (float roll : new float[]{0.0F, 35.0F, -35.0F}) {
                KatanaGhostWaveGeometry.Orientation o = orientation(direction[0], direction[1], direction[2], roll);
                check(o.isFinite(), "orientation must be finite for " + direction[1] + " roll " + roll);
                checkNear(1.0F, length(o.fx, o.fy, o.fz), 1.0E-4F, "forward length");
                checkNear(1.0F, length(o.rx, o.ry, o.rz), 1.0E-4F, "right length");
                checkNear(1.0F, length(o.ux, o.uy, o.uz), 1.0E-4F, "up length");
                checkNear(0.0F, dot(o.fx, o.fy, o.fz, o.rx, o.ry, o.rz), 1.0E-4F, "forward·right");
                checkNear(0.0F, dot(o.fx, o.fy, o.fz, o.ux, o.uy, o.uz), 1.0E-4F, "forward·up");
                checkNear(0.0F, dot(o.rx, o.ry, o.rz, o.ux, o.uy, o.uz), 1.0E-4F, "right·up");
                float localX = 0.0F;
                float localY = -0.45F;
                float wx = o.rx * localX + o.ux * localY;
                float wy = o.ry * localX + o.uy * localY;
                float wz = o.rz * localX + o.uz * localY;
                float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                        0, 0, 0, o, o.fx, o.fy, o.fz, box(wx, wy, wz, 0.05, 0.05, 0.05));
                check(hit == 0.0F, "vertical wave should hit band box at origin, got " + hit);
            }
        }
    }

    private static void testHighSpeedSweep() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 10);
        float wx = o.ux * -0.45F;
        float wy = o.uy * -0.45F;
        float wz = o.uz * -0.45F;
        // 弹体沿 +Z 一次扫过 8 格，小目标位于 5 格处
        KatanaGhostWaveGeometry.Bounds target = box(wx, wy, wz + 5.0D, 0.05, 0.05, 0.05);
        float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, o, 0, 0, 8, target);
        check(finiteInUnit(hit), "high-speed sweep should hit target at 5 blocks, got " + hit);
        checkNear(5.0F / 8.0F, hit, 0.04F, "high-speed sweep hit time");
        float beyond = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 8, box(wx, wy, wz + 9.0D, 0.05, 0.05, 0.05));
        check(!Float.isFinite(beyond), "target beyond sweep end must not hit, got " + beyond);
    }

    private static void testWallBeforeAndBehindTarget() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        KatanaGhostWaveGeometry.Bounds wall = box(0, -0.45, 2.1, 0.5, 0.35, 0.1);
        float wallT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, o, 0, 0, 4, wall);
        float frontTargetT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0, -0.45, 1.0, 0.15, 0.15, 0.15));
        float behindTargetT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0, -0.45, 2.7, 0.15, 0.15, 0.15));
        check(finiteInUnit(wallT), "wall should be hit, got " + wallT);
        check(finiteInUnit(frontTargetT) && frontTargetT < wallT,
                "target before wall should hit earlier than block: target=" + frontTargetT + " wall=" + wallT);
        check(finiteInUnit(behindTargetT) && behindTargetT > wallT,
                "target behind wall must be later than block: target=" + behindTargetT + " wall=" + wallT);
    }

    private static void testCrescentEdgeHitsWallAndCavityPasses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        // 月牙右尖边缘撞墙 -> 整道剑气消散
        float edgeWallT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(1.48, 0.56, 2.1, 0.03, 0.03, 0.1));
        check(finiteInUnit(edgeWallT), "crescent tip edge should hit wall, got " + edgeWallT);
        // 中心凹陷空腔内的窄柱 -> 允许穿过
        float cavityPillarT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0.0, 0.15, 2.1, 0.08, 0.10, 0.1));
        check(!Float.isFinite(cavityPillarT), "narrow pillar in transparent cavity should pass, got " + cavityPillarT);
    }

    private static void testNonFullBlockShapeBoxes() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        // 模拟台阶/薄板：只占下半格高度，仍与月牙下沿相交
        List<KatanaGhostWaveGeometry.Bounds> slabBoxes = new ArrayList<>();
        slabBoxes.add(box(0.0, -0.75, 2.1, 1.0, 0.05, 0.1));
        float slabT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, slabBoxes);
        check(finiteInUnit(slabT), "slab bottom shape should hit crescent lower edge, got " + slabT);

        // 模拟栅栏组合形状：细柱位于尖端命中，另一根位于凹陷内不命中
        List<KatanaGhostWaveGeometry.Bounds> fenceBoxes = new ArrayList<>();
        fenceBoxes.add(box(1.48, 0.56, 2.1, 0.03, 0.05, 0.1));
        fenceBoxes.add(box(0.0, 0.15, 2.1, 0.05, 0.10, 1.0));
        float fenceT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, fenceBoxes);
        check(finiteInUnit(fenceT), "thin fence post at tip should hit, got " + fenceT);

        List<KatanaGhostWaveGeometry.Bounds> cavityOnly = new ArrayList<>();
        cavityOnly.add(box(0.0, 0.15, 2.1, 0.05, 0.10, 1.0));
        float gapT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, cavityOnly);
        check(!Float.isFinite(gapT), "thin obstacle only in cavity must not hit, got " + gapT);
    }

    private static void testRangeConfigurationHelper() {
        check(KatanaGhostWaveGeometry.effectiveGhostRange(12.0D) == 12.0D, "configured range 12 kept");
        check(KatanaGhostWaveGeometry.effectiveGhostRange(5.0D) == 5.0D, "configured range 5 kept");
        check(KatanaGhostWaveGeometry.effectiveGhostRange(64.0D) == 64.0D, "configured range 64 kept");
        check(KatanaGhostWaveGeometry.effectiveGhostRange(0.0D) == 12.0D, "zero range falls back to 12");
        check(KatanaGhostWaveGeometry.effectiveGhostRange(-3.0D) == 12.0D, "negative range falls back to 12");
    }

    private static void testTextureContourConsistency() {
        check(KatanaGhostWaveGeometry.STATION_U.length == KatanaGhostWaveGeometry.SEGMENTS + 1,
                "station count must be SEGMENTS + 1");
        check(KatanaGhostWaveGeometry.INNER_V.length == KatanaGhostWaveGeometry.STATION_U.length,
                "inner contour length");
        check(KatanaGhostWaveGeometry.OUTER_V.length == KatanaGhostWaveGeometry.STATION_U.length,
                "outer contour length");
        for (int i = 0; i <= KatanaGhostWaveGeometry.SEGMENTS; i++) {
            check(KatanaGhostWaveGeometry.INNER_V[i] <= KatanaGhostWaveGeometry.OUTER_V[i],
                    "inner boundary must be above outer boundary at station " + i);
            checkNear(1.0F,
                    KatanaGhostWaveGeometry.STATION_U[i]
                            + KatanaGhostWaveGeometry.STATION_U[KatanaGhostWaveGeometry.SEGMENTS - i],
                    1.0E-3F, "contour horizontal symmetry");
            checkNear(KatanaGhostWaveGeometry.INNER_V[i],
                    KatanaGhostWaveGeometry.INNER_V[KatanaGhostWaveGeometry.SEGMENTS - i],
                    1.0E-3F, "inner contour mirror symmetry");
            checkNear(KatanaGhostWaveGeometry.OUTER_V[i],
                    KatanaGhostWaveGeometry.OUTER_V[KatanaGhostWaveGeometry.SEGMENTS - i],
                    1.0E-3F, "outer contour mirror symmetry");
        }
        check(KatanaGhostWaveGeometry.WIDTH == 3.2F && KatanaGhostWaveGeometry.HEIGHT == 1.6F
                        && KatanaGhostWaveGeometry.THICKNESS == 0.32F,
                "fixed wave dimensions");
    }

    // ---- helpers ----

    private static KatanaGhostWaveGeometry.Orientation orientation(float fx, float fy, float fz, float roll) {
        return KatanaGhostWaveGeometry.orientation(fx, fy, fz, roll);
    }

    private static KatanaGhostWaveGeometry.Bounds box(double cx, double cy, double cz,
                                                      double hx, double hy, double hz) {
        return new KatanaGhostWaveGeometry.Bounds(cx - hx, cy - hy, cz - hz,
                cx + hx, cy + hy, cz + hz);
    }

    private static boolean finiteInUnit(float t) {
        return Float.isFinite(t) && t >= 0.0F && t <= 1.0F;
    }

    private static float length(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    private static float dot(float ax, float ay, float az, float bx, float by, float bz) {
        return ax * bx + ay * by + az * bz;
    }

    private static void checkNear(float expected, float actual, float tolerance, String message) {
        if (Math.abs(expected - actual) > tolerance) {
            throw new AssertionError(message + ": expected " + expected + " ± " + tolerance + ", got " + actual);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
