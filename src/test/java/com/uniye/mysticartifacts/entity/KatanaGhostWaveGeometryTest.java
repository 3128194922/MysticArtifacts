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
        testConvexLeadsAndFollowsAim();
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
        float[] center = worldPoint(o, 0.0F, -0.45F, 0.0F);
        checkNear(0.45F, center[2], EPS, "convex center band should lie ahead along flight direction");
        checkNear(0.0F, center[0], EPS, "center band lateral");
        checkNear(0.0F, center[1], EPS, "center band vertical");
        float atStart = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(center[0], center[1], center[2], 0.10, 0.06, 0.05));
        check(atStart == 0.0F, "center blade overlapping at t=0 should hit immediately, got " + atStart);
        float onPath = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 0.0, 1.0, 0.10, 0.06, 0.05));
        check(finiteInUnit(onPath) && onPath > 0.1F && onPath < 0.4F,
                "center blade in path should hit around t=0.225, got " + onPath);
    }

    private static void testConcaveCavityMisses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        check(!KatanaGhostWaveGeometry.containsLocalPoint(0.0F, 0.15F), "cavity should be empty");
        // 凹腔位于月牙开口一侧（局部 +Y -> 世界 -飞行方向），扫掠前进时始终留在腔体后方
        float[] cavity = worldPoint(o, 0.0F, 0.15F, 0.0F);
        float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(cavity[0], cavity[1], cavity[2], 0.25, 0.06, 0.12));
        check(!Float.isFinite(hit), "concave transparent cavity must not hit, got " + hit);
    }

    private static void testTipsHit() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        check(KatanaGhostWaveGeometry.containsLocalPoint(1.49F, 0.56F), "right tip should be solid");
        check(KatanaGhostWaveGeometry.containsLocalPoint(-1.49F, 0.56F), "left tip should be solid");
        float[] rightTip = worldPoint(o, 1.49F, 0.56F, 0.0F);
        float[] leftTip = worldPoint(o, -1.49F, 0.56F, 0.0F);
        check(rightTip[2] < -0.5F && leftTip[2] < -0.5F, "tips should trail behind flight direction");
        float right = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(rightTip[0], rightTip[1], rightTip[2], 0.03, 0.05, 0.03));
        float left = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(leftTip[0], leftTip[1], leftTip[2], 0.03, 0.05, 0.03));
        check(finiteInUnit(right), "right tip should hit, got " + right);
        check(finiteInUnit(left), "left tip should hit, got " + left);
    }

    private static void testOutsideMisses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        float farSide = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(2.40, 0.0, 0.45, 0.10, 0.10, 0.05));
        float abovePlane = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 0.40, 0.45, 0.20, 0.05, 0.05));
        float behindWings = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 0.0, -1.0, 0.20, 0.10, 0.05));
        check(!Float.isFinite(farSide), "outside right of crescent must not hit, got " + farSide);
        check(!Float.isFinite(abovePlane), "outside crescent thickness plane must not hit, got " + abovePlane);
        check(!Float.isFinite(behindWings), "behind the wings must not hit, got " + behindWings);
    }

    private static void testRollChangesCollision() {
        KatanaGhostWaveGeometry.Orientation unrolled = orientation(0, 0, 1, 0);
        KatanaGhostWaveGeometry.Orientation rolled = orientation(0, 0, 1, 35);
        float[] rolledTip = worldPoint(rolled, 1.49F, 0.56F, 0.0F);
        KatanaGhostWaveGeometry.Bounds rolledTipBox = box(
                rolledTip[0], rolledTip[1], rolledTip[2], 0.03, 0.03, 0.03);
        float rolledHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, rolled, 0, 0, 1, rolledTipBox);
        float unrolledHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, unrolled, 0, 0, 1, rolledTipBox);
        check(finiteInUnit(rolledHit), "35-degree rolled tip box should hit rolled wave, got " + rolledHit);
        check(!Float.isFinite(unrolledHit), "rolled tip box must miss unrolled wave, got " + unrolledHit);
        float[] flatTip = worldPoint(unrolled, 1.49F, 0.56F, 0.0F);
        float unrolledTipHit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, unrolled, 0, 0, 1, box(flatTip[0], flatTip[1], flatTip[2], 0.03, 0.03, 0.03));
        float rolledTipMiss = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, rolled, 0, 0, 1, box(flatTip[0], flatTip[1], flatTip[2], 0.03, 0.03, 0.03));
        check(finiteInUnit(unrolledTipHit), "unrolled tip box should hit unrolled wave");
        check(!Float.isFinite(rolledTipMiss), "unrolled tip box must miss rolled wave, got " + rolledTipMiss);
    }

    private static void testConvexLeadsAndFollowsAim() {
        float[] dir = {0.3F, 0.4F, 0.8F};
        float len = length(dir[0], dir[1], dir[2]);
        float fx = dir[0] / len;
        float fy = dir[1] / len;
        float fz = dir[2] / len;
        KatanaGhostWaveGeometry.Orientation o = orientation(fx, fy, fz, 25.0F);
        float[] apex = worldPoint(o, 0.0F, -0.70F, 0.0F);
        float[] wingRight = worldPoint(o, 1.49F, 0.56F, 0.0F);
        float[] wingLeft = worldPoint(o, -1.49F, 0.56F, 0.0F);
        check(dot(apex, fx, fy, fz) > 0.5F, "convex apex must point along flight direction");
        check(dot(wingRight, fx, fy, fz) < -0.5F, "right wing must trail behind flight direction");
        check(dot(wingLeft, fx, fy, fz) < -0.5F, "left wing must trail behind flight direction");
        float wingLengthSqr = wingRight[0] * wingRight[0] + wingRight[1] * wingRight[1]
                + wingRight[2] * wingRight[2];
        check(wingLengthSqr > 1.5F * 1.5F, "wings must spread laterally");
    }

    private static void testVerticalAndNearVerticalNoNaN() {
        float[][] directions = {
                {0.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 0.0F},
                {0.02F, 0.9997F, 0.02F}, {-0.01F, -0.9999F, 0.03F}
        };
        for (float[] direction : directions) {
            float dirLength = length(direction[0], direction[1], direction[2]);
            float fx = direction[0] / dirLength;
            float fy = direction[1] / dirLength;
            float fz = direction[2] / dirLength;
            for (float roll : new float[]{0.0F, 35.0F, -35.0F}) {
                KatanaGhostWaveGeometry.Orientation o = orientation(fx, fy, fz, roll);
                check(o.isFinite(), "orientation must be finite for " + direction[1] + " roll " + roll);
                checkNear(1.0F, length(o.fx, o.fy, o.fz), 1.0E-4F, "local +Z axis length");
                checkNear(1.0F, length(o.rx, o.ry, o.rz), 1.0E-4F, "local +X axis length");
                checkNear(1.0F, length(o.ux, o.uy, o.uz), 1.0E-4F, "local +Y axis length");
                checkNear(0.0F, dot3(o.fx, o.fy, o.fz, o.rx, o.ry, o.rz), 1.0E-4F, "axis +Z·+X");
                checkNear(0.0F, dot3(o.fx, o.fy, o.fz, o.ux, o.uy, o.uz), 1.0E-4F, "axis +Z·+Y");
                checkNear(0.0F, dot3(o.rx, o.ry, o.rz, o.ux, o.uy, o.uz), 1.0E-4F, "axis +X·+Y");
                checkNear(-1.0F, dot3(o.ux, o.uy, o.uz, fx, fy, fz), 1.0E-4F,
                        "local +Y is opposite flight");
                float[] wp = worldPoint(o, 0.0F, -0.45F, 0.0F);
                float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                        0, 0, 0, o, fx, fy, fz, box(wp[0], wp[1], wp[2], 0.05, 0.05, 0.05));
                check(hit == 0.0F, "vertical wave should hit band box at origin, got " + hit);
            }
        }
    }

    private static void testHighSpeedSweep() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 10);
        // 弹体沿 +Z 一次扫过 8 格，小目标位于 5 格处
        float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 8, box(0.0, 0.0, 5.0, 0.05, 0.05, 0.05));
        check(finiteInUnit(hit), "high-speed sweep should hit target at 5 blocks, got " + hit);
        check(hit > 0.45F && hit < 0.65F, "high-speed sweep hit time should track target: got " + hit);
        float beyond = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 8, box(0.0, 0.0, 9.0, 0.05, 0.05, 0.05));
        check(!Float.isFinite(beyond), "target beyond sweep end must not hit, got " + beyond);
    }

    private static void testWallBeforeAndBehindTarget() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        KatanaGhostWaveGeometry.Bounds wall = box(0, 0, 2.1, 0.5, 0.35, 0.1);
        float wallT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(0, 0, 0, o, 0, 0, 4, wall);
        float frontTargetT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0, 0, 1.0, 0.15, 0.15, 0.15));
        float behindTargetT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0, 0, 2.7, 0.15, 0.15, 0.15));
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
                0, 0, 0, o, 0, 0, 4, box(1.48, 0.0, 2.1, 0.03, 0.03, 0.1));
        check(finiteInUnit(edgeWallT), "crescent tip edge should hit wall, got " + edgeWallT);
        // 位于凹腔开口侧（月牙后方）的窄柱 -> 允许穿过
        float cavityPillarT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0.0, 0.0, -0.2, 0.08, 0.06, 0.10));
        check(!Float.isFinite(cavityPillarT), "narrow pillar behind blade cavity should pass, got " + cavityPillarT);
    }

    private static void testNonFullBlockShapeBoxes() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        // 模拟台阶/薄板：只占下半格高度，仍与月牙刃身相交
        List<KatanaGhostWaveGeometry.Bounds> slabBoxes = new ArrayList<>();
        slabBoxes.add(box(0.0, 0.0, 2.1, 1.0, 0.05, 0.1));
        float slabT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, slabBoxes);
        check(finiteInUnit(slabT), "slab bottom shape should hit crescent blade, got " + slabT);

        // 模拟栅栏组合形状：细柱位于尖端命中，另一根位于横向范围外不命中
        List<KatanaGhostWaveGeometry.Bounds> fenceBoxes = new ArrayList<>();
        fenceBoxes.add(box(1.48, 0.0, 2.1, 0.03, 0.05, 0.1));
        fenceBoxes.add(box(-2.0, 0.0, 2.1, 0.05, 0.10, 1.0));
        float fenceT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, fenceBoxes);
        check(finiteInUnit(fenceT), "thin fence post at tip should hit, got " + fenceT);

        List<KatanaGhostWaveGeometry.Bounds> outsideOnly = new ArrayList<>();
        outsideOnly.add(box(-2.0, 0.0, 2.1, 0.05, 0.10, 1.0));
        float gapT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, outsideOnly);
        check(!Float.isFinite(gapT), "thin obstacle outside lateral extent must not hit, got " + gapT);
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

    private static float[] worldPoint(KatanaGhostWaveGeometry.Orientation o, float lx, float ly, float lz) {
        return new float[]{
                o.rx * lx + o.ux * ly + o.fx * lz,
                o.ry * lx + o.uy * ly + o.fy * lz,
                o.rz * lx + o.uz * ly + o.fz * lz
        };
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

    private static float dot(float[] point, float x, float y, float z) {
        return point[0] * x + point[1] * y + point[2] * z;
    }

    private static float dot3(float ax, float ay, float az, float bx, float by, float bz) {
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
