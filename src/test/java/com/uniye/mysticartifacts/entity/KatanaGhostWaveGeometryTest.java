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
        testVisualGeometryConstants();
        testOrientationMapping();
        testGroundTargetHitFromEyeLevel();
        testStandingOnGroundSpawnClear();
        testSpawnClearanceAgainstWallAndGround();
        testSpawnClearanceUpDownAndSlopes();
        testCoreBlockingIgnoresTerrainWingGraze();
        testCoreBlockingStopsAtWallsAndObstacles();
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
        check(KatanaGhostWaveGeometry.containsLocalPoint(1.49F, 0.56F), "upper tip should be solid");
        check(KatanaGhostWaveGeometry.containsLocalPoint(-1.49F, 0.56F), "lower tip should be solid");
        float[] upperTip = worldPoint(o, 1.49F, 0.56F, 0.0F);
        float[] lowerTip = worldPoint(o, -1.49F, 0.56F, 0.0F);
        check(upperTip[1] > 1.0F && lowerTip[1] < -1.0F, "tips should spread vertically along local +X");
        check(upperTip[2] < -0.5F && lowerTip[2] < -0.5F, "tips should trail behind flight direction");
        float upper = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(upperTip[0], upperTip[1], upperTip[2], 0.03, 0.05, 0.03));
        float lower = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(lowerTip[0], lowerTip[1], lowerTip[2], 0.03, 0.05, 0.03));
        check(finiteInUnit(upper), "upper tip should hit, got " + upper);
        check(finiteInUnit(lower), "lower tip should hit, got " + lower);
    }

    private static void testOutsideMisses() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        // 局部 +Z 是平面法线（水平侧向 world X），超出碰撞厚度 ±0.16 不命中
        float outsideThickness = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.45, 0.0, 0.45, 0.05, 0.10, 0.05));
        // 局部 +X 是竖直轴，超出月牙竖直范围 ±1.6 不命中
        float outsideVertical = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 2.00, 0.45, 0.10, 0.10, 0.05));
        float behindWings = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 0.0, -1.0, 0.20, 0.10, 0.05));
        check(!Float.isFinite(outsideThickness), "outside lateral thickness must not hit, got " + outsideThickness);
        check(!Float.isFinite(outsideVertical), "outside vertical span must not hit, got " + outsideVertical);
        check(!Float.isFinite(behindWings), "behind the wings must not hit, got " + behindWings);
        // 旧映射中位于“平面上方”的点，在新映射中落在竖直月牙刃身内
        float verticalInside = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 1, box(0.0, 0.40, 0.45, 0.05, 0.05, 0.05));
        check(verticalInside == 0.0F, "point above old plane must lie inside vertical crescent, got " + verticalInside);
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
        check(wingLengthSqr > 1.5F * 1.5F, "wings must span the vertical in-plane axis");
        checkNear(0.0F, dot3(o.fx, o.fy, o.fz, fx, fy, fz), EPS,
                "placed plane normal must stay perpendicular to flight direction");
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
        // 月牙上尖（局部 +X 竖直方向）撞墙 -> 整道剑气消散
        float edgeWallT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0, 0, 0, o, 0, 0, 4, box(0.0, 1.45, 2.1, 0.50, 0.35, 0.10));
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
        slabBoxes.add(box(0.0, 0.05, 2.1, 1.0, 0.05, 0.1));
        float slabT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, slabBoxes);
        check(finiteInUnit(slabT), "slab bottom shape should hit crescent blade, got " + slabT);

        // 模拟栅栏组合形状：细柱位于上尖端命中，另一根位于竖直范围外不命中
        List<KatanaGhostWaveGeometry.Bounds> fenceBoxes = new ArrayList<>();
        fenceBoxes.add(box(0.0, 1.48, 2.1, 0.05, 0.03, 0.1));
        fenceBoxes.add(box(0.0, -2.5, 2.1, 0.05, 0.10, 1.0));
        float fenceT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, fenceBoxes);
        check(finiteInUnit(fenceT), "thin fence post at tip should hit, got " + fenceT);

        List<KatanaGhostWaveGeometry.Bounds> outsideOnly = new ArrayList<>();
        outsideOnly.add(box(0.0, -2.5, 2.1, 0.05, 0.10, 1.0));
        float gapT = KatanaGhostWaveGeometry.sweepSegmentsVsBoxes(
                0, 0, 0, o, 0, 0, 4, outsideOnly);
        check(!Float.isFinite(gapT), "thin obstacle outside vertical extent must not hit, got " + gapT);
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

    private static void testVisualGeometryConstants() {
        check(KatanaGhostWaveGeometry.VISUAL_THICKNESS == 0.0F, "visual thickness must be zero");
        check(KatanaGhostWaveGeometry.VISUAL_EDGE_HALF_WIDTH > 0.0F
                        && KatanaGhostWaveGeometry.VISUAL_EDGE_HALF_WIDTH <= 0.02F,
                "edge visibility compensation must be extremely thin");
        check(KatanaGhostWaveGeometry.THICKNESS == 0.32F,
                "collision thickness stays separate from the visual plane");
    }

    private static void testOrientationMapping() {
        KatanaGhostWaveGeometry.Orientation o = orientation(0, 0, 1, 0);
        checkNear(0.0F, o.rx, EPS, "horizontal +X x");
        checkNear(1.0F, o.ry, EPS, "horizontal +X maps to world up");
        checkNear(0.0F, o.rz, EPS, "horizontal +X z");
        checkNear(0.0F, o.ux, EPS, "horizontal +Y x");
        checkNear(0.0F, o.uy, EPS, "horizontal +Y y");
        checkNear(-1.0F, o.uz, EPS, "horizontal +Y maps opposite flight");
        checkNear(1.0F, o.fx, EPS, "horizontal +Z maps to lateral normal");
        checkNear(0.0F, o.fy, EPS, "horizontal normal stays horizontal");
        checkNear(0.0F, o.fz, EPS, "horizontal normal stays horizontal");
        checkNear(0.0F, dot3(o.rx, o.ry, o.rz, 0, 0, 1), EPS, "in-plane +X perpendicular to flight");
        checkNear(0.0F, dot3(o.fx, o.fy, o.fz, 0, 0, 1), EPS, "normal perpendicular to flight");
        KatanaGhostWaveGeometry.Bounds extent = KatanaGhostWaveGeometry.bounds(0, 0, 0, o);
        checkNear(KatanaGhostWaveGeometry.THICKNESS, (float) (extent.maxX() - extent.minX()), 0.01F,
                "collision thickness lies along lateral normal");
        checkNear(KatanaGhostWaveGeometry.WIDTH, (float) (extent.maxY() - extent.minY()), 0.2F,
                "crescent width spans vertically");
        checkNear(KatanaGhostWaveGeometry.HEIGHT, (float) (extent.maxZ() - extent.minZ()), 0.2F,
                "crescent height spans along flight axis");
        float sin35 = (float) Math.sin(Math.toRadians(35.0));
        float cos35 = (float) Math.cos(Math.toRadians(35.0));
        for (float roll : new float[]{35.0F, -35.0F}) {
            KatanaGhostWaveGeometry.Orientation rolled = orientation(0, 0, 1, roll);
            float sign = roll > 0 ? -1.0F : 1.0F;
            checkNear(sign * sin35, rolled.rx, 1.0E-3F, "rolled +X leans sideways");
            checkNear(cos35, rolled.ry, 1.0E-3F, "rolled +X keeps vertical component");
            checkNear(cos35, rolled.fx, 1.0E-3F, "rolled normal keeps lateral projection");
            checkNear(roll > 0 ? sin35 : -sin35, rolled.fy, 1.0E-3F, "rolled normal tilts vertically");
            checkNear(0.0F, dot3(rolled.fx, rolled.fy, rolled.fz, 0, 0, 1), 1.0E-3F, "rolled normal perpendicular to flight");
            checkNear(0.0F, dot3(rolled.rx, rolled.ry, rolled.rz, 0, 0, 1), 1.0E-3F, "rolled +X perpendicular to flight");
            checkNear(0.0F, dot3(rolled.fx, rolled.fy, rolled.fz, rolled.rx, rolled.ry, rolled.rz), 1.0E-3F,
                    "rolled axes stay orthogonal");
            checkNear(-1.0F, dot3(rolled.ux, rolled.uy, rolled.uz, 0, 0, 1), 1.0E-3F, "rolled +Y stays -flight");
        }
    }

    private static void testGroundTargetHitFromEyeLevel() {
        KatanaGhostWaveGeometry.Bounds ground = new KatanaGhostWaveGeometry.Bounds(-10, 149, -10, 10, 150, 10);
        KatanaGhostWaveGeometry.Bounds pig = new KatanaGhostWaveGeometry.Bounds(0.05, 150.0, 3.0, 0.95, 150.9, 3.9);
        List<KatanaGhostWaveGeometry.Bounds> boxes = List.of(ground);
        for (float roll : new float[]{0.0F, 35.0F, -35.0F}) {
            KatanaGhostWaveGeometry.Orientation o = orientation(0.0F, 0.0F, 1.0F, roll);
            double clear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                    0.5D, 151.62D, 0.5D, o, 0.0D, 0.0D, 1.0D, 1.0D, 0.0D, 0.1D, boxes);
            check(Double.isFinite(clear) && clear >= 0.9D,
                    "standing eye-level spawn must be clear near d=1.0, roll=" + roll + " got " + clear);
            double sx = 0.5D;
            double sy = 151.62D;
            double sz = 0.5D + clear;
            check(!KatanaGhostWaveGeometry.overlapsBoxes(sx, sy, sz, o, boxes),
                    "spawn shape must not intersect ground, roll=" + roll);
            float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                    sx, sy, sz, o, 0.0D, 0.0D, 2.5D, pig);
            check(finiteInUnit(hit) && hit > 0.0F && hit < 1.0F,
                    "ground pig 0.9 high must be hit once in sweep, roll=" + roll + " got " + hit);
            float backward = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                    sx, sy, sz, o, 0.0D, 0.0D, -2.5D, pig);
            check(!Float.isFinite(backward),
                    "pig behind spawn must not be hit, roll=" + roll + " got " + backward);
        }
    }

    private static void testStandingOnGroundSpawnClear() {
        KatanaGhostWaveGeometry.Bounds ground = new KatanaGhostWaveGeometry.Bounds(
                -16, -1, -16, 16, 0, 32);
        float[] pitches = {0.0F, -10.0F, -20.0F, -30.0F, -45.0F};
        float[] rolls = {0.0F, 20.0F, -20.0F, 35.0F, -35.0F};
        for (float pitchDeg : pitches) {
            double pitchRad = Math.toRadians(pitchDeg);
            double ly = Math.sin(pitchRad);
            double lz = Math.cos(pitchRad);
            for (float roll : rolls) {
                KatanaGhostWaveGeometry.Orientation o = orientation(0.0F, (float) ly, (float) lz, roll);
                List<KatanaGhostWaveGeometry.Bounds> boxes = List.of(ground);
                double clear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                        0.0D, 1.62D, 0.0D, o, 0.0D, ly, lz, 1.0D, 0.0D, 0.1D, boxes);
                if (Double.isFinite(clear)) {
                    double cx = ly * clear;
                    double cy = 1.62D + ly * clear;
                    double cz = lz * clear;
                    check(clear >= 0.0D && clear <= 1.0D,
                            "resolved spawn distance must stay in [0,1], got " + clear);
                    check(!KatanaGhostWaveGeometry.overlapsBoxes(cx, cy, cz, o, boxes),
                            "resolved spawn must not embed in flat ground, pitch=" + pitchDeg + " roll=" + roll);
                    float hit = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                            cx, cy, cz, o, 0.0D, ly * 2.5D, lz * 2.5D, ground);
                    check(!(hit <= 0.0F),
                            "resolved standing launch must not overlap ground at t=0, hit=" + hit);
                    if (pitchDeg == 0.0F) {
                        check(clear >= 0.9D, "horizontal standing spawn should stay near d=1, got " + clear);
                    }
                } else {
                    check(KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D, 0.0D, o, boxes),
                            "NaN clear distance must mean eye position overlaps ground, pitch="
                                    + pitchDeg + " roll=" + roll);
                }
            }
        }
    }
    private static void testSpawnClearanceAgainstWallAndGround() {
        KatanaGhostWaveGeometry.Bounds ground = new KatanaGhostWaveGeometry.Bounds(-16, -1, -16, 16, 0, 32);
        KatanaGhostWaveGeometry.Bounds wall = new KatanaGhostWaveGeometry.Bounds(-8, 0, 1.5, 8, 4, 2.5);
        KatanaGhostWaveGeometry.Orientation o = orientation(0.0F, 0.0F, 1.0F, 0.0F);
        List<KatanaGhostWaveGeometry.Bounds> boxes = List.of(ground, wall);
        double clear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                0.0D, 1.62D, 0.0D, o, 0.0D, 0.0D, 1.0D, 1.0D, 0.0D, 0.1D, boxes);
        check(Double.isFinite(clear) && clear > 0.0D && clear < 1.0D,
                "wall ahead should pull the spawn back, got " + clear);
        check(!KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D, clear, o, boxes),
                "resolved spawn must not embed in wall or ground");
        float[] apex = worldPoint(o, 0.0F, KatanaGhostWaveGeometry.outerY(12), 0.0F);
        check(clear + apex[2] <= 1.5D + 1.0E-3D,
                "resolved spawn must keep convex apex before wall face, apexZ=" + (clear + apex[2]));
        KatanaGhostWaveGeometry.Bounds closeWall = new KatanaGhostWaveGeometry.Bounds(-8, 0, 0.4, 8, 4, 1.4);
        double close = KatanaGhostWaveGeometry.findClearSpawnDistance(
                0.0D, 1.62D, 0.0D, o, 0.0D, 0.0D, 1.0D, 1.0D, 0.0D, 0.1D,
                List.of(ground, closeWall));
        check(Double.isNaN(close), "blocked spawn should return NaN instead of piercing wall, got " + close);
        float overlapT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                0.0D, 1.62D, 0.35D, o, 0.0D, 0.0D, 2.5D, closeWall);
        check(overlapT <= 0.0F, "fallback spawn overlapping wall must be detected at t=0, got " + overlapT);
    }
    private static void testSpawnClearanceUpDownAndSlopes() {
        KatanaGhostWaveGeometry.Bounds ground = new KatanaGhostWaveGeometry.Bounds(-16, -1, -16, 16, 0, 32);
        KatanaGhostWaveGeometry.Orientation down = orientation(0.0F, -1.0F, 0.0F, 30.0F);
        double downClear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                0.0D, 1.62D, 0.0D, down, 0.0D, -1.0D, 0.0D, 1.0D, 0.0D, 0.1D, List.of(ground));
        check(Double.isFinite(downClear) && downClear < 1.0D,
                "downward aim should pull spawn back above ground, got " + downClear);
        check(!KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D - downClear, 0.0D, down, List.of(ground)),
                "downward resolved spawn must be clear of ground");
        KatanaGhostWaveGeometry.Orientation up = orientation(0.0F, 1.0F, 0.0F, -30.0F);
        double upClear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                0.0D, 1.62D, 0.0D, up, 0.0D, 1.0D, 0.0D, 1.0D, 0.0D, 0.1D, List.of(ground));
        check(Double.isFinite(upClear) && upClear > 0.0D, "upward launch should resolve finite spawn, got " + upClear);
        check(!KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D + upClear, 0.0D, up, List.of(ground)),
                "upward resolved spawn must stay clear");
        KatanaGhostWaveGeometry.Bounds ceiling = new KatanaGhostWaveGeometry.Bounds(-16, 2.5, -16, 16, 3.5, 16);
        double ceilingClear = KatanaGhostWaveGeometry.findClearSpawnDistance(
                0.0D, 1.62D, 0.0D, up, 0.0D, 1.0D, 0.0D, 1.0D, 0.0D, 0.1D, List.of(ground, ceiling));
        check(Double.isFinite(ceilingClear) && ceilingClear < 0.3D,
                "ceiling should pull upward spawn down, got " + ceilingClear);
        check(!KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D + ceilingClear, 0.0D, up,
                        List.of(ground, ceiling)),
                "ceiling resolved spawn must be clear");
    }
    private static void testCoreBlockingIgnoresTerrainWingGraze() {
        KatanaGhostWaveGeometry.Bounds ground = new KatanaGhostWaveGeometry.Bounds(-16, -1, -16, 16, 0, 32);
        KatanaGhostWaveGeometry.Bounds ceiling3 = new KatanaGhostWaveGeometry.Bounds(-16, 3, -16, 16, 4, 32);
        List<KatanaGhostWaveGeometry.Bounds> room = List.of(ground, ceiling3);
        // 3 格高室内水平发射：完整月牙上尖会擦到天花板，但核心畅通，首个 tick 不应被阻挡
        for (float roll : new float[]{0.0F, 20.0F, -20.0F, 35.0F, -35.0F}) {
            KatanaGhostWaveGeometry.Orientation o = orientation(0.0F, 0.0F, 1.0F, roll);
            KatanaGhostWaveGeometry.Bounds swept = KatanaGhostWaveGeometry.coreSweptBounds(
                    0.0D, 1.62D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D);
            List<KatanaGhostWaveGeometry.Bounds> boxes = new ArrayList<>();
            for (KatanaGhostWaveGeometry.Bounds roomBox : room) {
                if (swept.intersects(roomBox)) {
                    boxes.add(roomBox);
                }
            }
            float hit = KatanaGhostWaveGeometry.sweepCoreVsBoxes(
                    0.0D, 1.62D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D, room);
            check(!Float.isFinite(hit), "3-high room horizontal fire must not be blocked by ceiling graze, roll="
                    + roll + " hit=" + hit);
            if (roll == 0.0F) {
                check(KatanaGhostWaveGeometry.overlapsBoxes(0.0D, 1.62D, 0.0D, o, room),
                        "roll=0 full crescent still overlaps ceiling in 3-high room");
            }
        }

        // 俯射地面目标：翼缘先扫地不再终止剑气，逐 tick 模拟确认目标先被完整月牙命中、核心之后才可能撞地
        double[] distances = {2.0D, 3.0D, 5.0D, 8.0D};
        for (double distance : distances) {
            double eyeY = 1.62D;
            double targetY = 0.45D;
            double dx = 0.0D;
            double dy = targetY - eyeY;
            double dz = distance;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double lx = dx / len;
            double ly = dy / len;
            double lz = dz / len;
            for (float roll : new float[]{0.0F, 35.0F, -35.0F}) {
                KatanaGhostWaveGeometry.Orientation o = orientation((float) lx, (float) ly, (float) lz, roll);
                KatanaGhostWaveGeometry.Bounds pig = new KatanaGhostWaveGeometry.Bounds(
                        0.1D, 0.0D, distance - 0.4D, 0.9D, 0.9D, distance + 0.4D);
                double px = 0.5D;
                double py = eyeY;
                double pz = 0.5D;
                double mx = lx * 2.5D;
                double my = ly * 2.5D;
                double mz = lz * 2.5D;
                boolean hitTarget = false;
                boolean blockedFirst = false;
                for (int tick = 0; tick < 16 && !hitTarget && !blockedFirst; tick++) {
                    float coreBlock = KatanaGhostWaveGeometry.sweepCoreVsBoxes(
                            px, py, pz, lx, ly, lz, mx, my, mz, List.of(ground));
                    float targetT = KatanaGhostWaveGeometry.sweepSegmentsVsBox(
                            px, py, pz, o, mx, my, mz, pig);
                    if (Float.isFinite(targetT) && targetT < coreBlock) {
                        hitTarget = true;
                    } else if (coreBlock <= 1.0F) {
                        blockedFirst = true;
                    } else {
                        px += mx;
                        py += my;
                        pz += mz;
                    }
                }
                check(hitTarget && !blockedFirst, "ground target " + distance + " must be hit before core ground block, roll="
                        + roll + " hit=" + hitTarget + " blocked=" + blockedFirst);
            }
        }
        // 明确俯射时核心最终仍会撞地（不是永远穿地）
        double pitchRad = Math.toRadians(-30.0D);
        double ly = Math.sin(pitchRad);
        double lz = Math.cos(pitchRad);
        float groundHit = KatanaGhostWaveGeometry.sweepCoreVsBoxes(
                0.0D, 1.62D, 0.0D, 0.0D, ly, lz, 0.0D, ly * 2.5D, lz * 2.5D, List.of(ground));
        if (Float.isFinite(groundHit)) {
            check(groundHit > 0.35F, "downward core should travel a reasonable distance before ground, got " + groundHit);
        }
    }

    private static void testCoreBlockingStopsAtWallsAndObstacles() {
        KatanaGhostWaveGeometry.Bounds wall = new KatanaGhostWaveGeometry.Bounds(-5, 0, 2.0, 5, 4, 3.0);
        float wallHit = KatanaGhostWaveGeometry.sweepCoreVsBox(
                0.0D, 1.62D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D, wall);
        check(finiteInUnit(wallHit) && wallHit > 0.0F,
                "full wall ahead must stop the core, got " + wallHit);
        float expected = (float) ((2.0D - KatanaGhostWaveGeometry.CORE_FORWARD_OFFSET
                - KatanaGhostWaveGeometry.CORE_RADIUS) / 2.5D);
        checkNear(expected, wallHit, 1.0E-3F, "wall core hit time");

        KatanaGhostWaveGeometry.Bounds fence = new KatanaGhostWaveGeometry.Bounds(-0.2, 0, 2.0, 0.2, 1.5, 2.2);
        float fenceHit = KatanaGhostWaveGeometry.sweepCoreVsBox(
                0.0D, 1.62D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D, fence);
        check(finiteInUnit(fenceHit), "1.5-high fence should block the core, got " + fenceHit);

        KatanaGhostWaveGeometry.Bounds slab = new KatanaGhostWaveGeometry.Bounds(-2, 0, 2.0, 2, 0.5, 3.0);
        float slabHit = KatanaGhostWaveGeometry.sweepCoreVsBox(
                0.0D, 1.62D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D, slab);
        check(!Float.isFinite(slabHit), "wave at eye level may pass over a low slab, got " + slabHit);

        // 与旧契约一致的浮空高位小墙：仅月牙上翼会擦到，核心畅通，不再让整道剑气消散
        KatanaGhostWaveGeometry.Bounds wingOnly = box(0.0, 1.45, 2.1, 0.50, 0.35, 0.10);
        float wingCoreHit = KatanaGhostWaveGeometry.sweepCoreVsBox(
                0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 4.0D, wingOnly);
        check(!Float.isFinite(wingCoreHit), "wing-only obstacle above core must not stop the wave, got " + wingCoreHit);

        float insideHit = KatanaGhostWaveGeometry.sweepCoreVsBox(
                0.0D, 1.62D, 1.5D, 0.0D, 0.0D, 1.0D, 0.0D, 0.0D, 2.5D, wall);
        check(insideHit == 0.0F, "core spawning inside wall must hit at t=0, got " + insideHit);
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
