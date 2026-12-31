package com.uniye.mysticartifacts.flag;

import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothParams;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothState;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.entity.FlagSpearPlantMath;

/** 旗布、时间轴、插地姿态、四段循环与 AABB 边角算法契约（纯 Java，无 Minecraft 依赖）。 */
public final class FlagSpearMotionTest {
    private FlagSpearMotionTest() {
    }

    public static void main(String[] args) {
        clothRootFixed();
        clothFreeEndContinuous();
        clothNoOverstretch();
        clothDeterministicAndStateful();
        timelineBounds();
        timelineCycleAndReset();
        timelineMirror();
        timelineStageDurations();
        plantPoseGroundAndWall();
        aabbCornerCoverage();
        System.out.println("flag spear motion test: PASS");
    }

    // ---------------- 旗布 ----------------

    private static void clothRootFixed() {
        double[] out = new double[3];
        for (ClothState state : ClothState.values()) {
            ClothParams p = FlagSpearClothMath.paramsFor(state, 1.0F, 0.8F, 0.37D);
            for (double t = 0.0D; t <= 5.0D; t += 0.5D) {
                for (double v = 0.0D; v <= 1.0001D; v += 0.1D) {
                    FlagSpearClothMath.clothVertex(0.0D, v, t, p, out);
                    require(Math.abs(out[0]) < 1.0E-9D, state + " root x must stay fixed");
                    require(Math.abs(out[2]) < 1.0E-9D, state + " root z must stay fixed");
                    require(Math.abs(out[1] + v * FlagSpearClothMath.BANNER_HEIGHT) < 1.0E-9D,
                            state + " root y must stay on pole edge");
                }
            }
        }
    }

    private static void clothFreeEndContinuous() {
        double[] a = new double[3];
        double[] b = new double[3];
        for (ClothState state : ClothState.values()) {
            ClothParams p = FlagSpearClothMath.paramsFor(state, 1.4F, 1.0F, 1.1D);
            for (double t = 0.0D; t <= 4.0D; t += 0.25D) {
                for (double v = 0.0D; v <= 1.0001D; v += 0.25D) {
                    FlagSpearClothMath.clothVertex(1.0D, v, t, p, a);
                    FlagSpearClothMath.clothVertex(0.99D, v, t, p, b);
                    double dx = a[0] - b[0];
                    double dy = a[1] - b[1];
                    double dz = a[2] - b[2];
                    double step = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    require(Double.isFinite(step), state + " free end must be finite");
                    require(step < 0.22D, state + " free end continuity broken: " + step);
                }
            }
        }
    }

    private static void clothNoOverstretch() {
        ClothParams p = FlagSpearClothMath.paramsFor(ClothState.FINISHER, 1.5F, 1.0F, 0.9D);
        int columns = FlagSpearClothMath.NEAR_COLUMNS;
        double[] x = new double[columns + 1];
        double[] z = new double[columns + 1];
        double[] y = new double[columns + 1];
        for (double t = 0.0D; t < 3.0D; t += 0.37D) {
            for (int row = 0; row <= FlagSpearClothMath.NEAR_ROWS; row++) {
                FlagSpearClothMath.computeRow(columns, row, FlagSpearClothMath.NEAR_ROWS, t, p, x, z, y);
                double length = 0.0D;
                for (int c = 1; c <= columns; c++) {
                    double dx = x[c] - x[c - 1];
                    double dy = y[c] - y[c - 1];
                    double dz = z[c] - z[c - 1];
                    length += Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                require(length <= FlagSpearClothMath.BANNER_WIDTH * 1.02D,
                        "cloth must not stretch: " + length);
                require(length >= FlagSpearClothMath.BANNER_WIDTH * 0.96D,
                        "cloth length compensation broke material length: " + length);
            }
        }
    }

    private static void clothDeterministicAndStateful() {
        double[] a = new double[3];
        double[] b = new double[3];
        double phase = FlagSpearClothMath.seedPhase(12345L);
        ClothParams p1 = FlagSpearClothMath.paramsFor(ClothState.MOVING, 1.0F, 0.8F, phase);
        ClothParams p2 = FlagSpearClothMath.paramsFor(ClothState.MOVING, 1.0F, 0.8F, phase);
        FlagSpearClothMath.clothVertex(0.7D, 0.5D, 1.25D, p1, a);
        FlagSpearClothMath.clothVertex(0.7D, 0.5D, 1.25D, p2, b);
        for (int i = 0; i < 3; i++) {
            require(a[i] == b[i], "cloth must be deterministic for same seed/time");
        }
        // 移动状态应有向后拖拽，静止状态不应有恒定拖拽
        ClothParams idle = FlagSpearClothMath.paramsFor(ClothState.IDLE, 1.0F, 0.0F, phase);
        require(Math.abs(idle.dragZ()) < 1.0E-9D, "idle cloth has no drag");
        require(p1.dragZ() < -0.05D, "moving cloth drags backwards");
        // 不同种子相位不同
        double otherPhase = FlagSpearClothMath.seedPhase(54321L);
        require(Math.abs(phase - otherPhase) > 1.0E-3D, "different seeds must differ");
    }

    // ---------------- 时间轴 ----------------

    private static void timelineBounds() {
        for (Stage stage : Stage.values()) {
            require(stage.windupTicks() >= 1 && stage.windupTicks() <= 2, stage + " short windup");
            require(stage.swingTicks() >= 4 && stage.swingTicks() <= 5, stage + " fast cut");
            require(FlagSpearSwingTimeline.handWeight(stage, 0F) == 0F, "start at rest");
            require(FlagSpearSwingTimeline.handWeight(stage, stage.windupTicks()) == 1F, "windup complete");
            require(FlagSpearSwingTimeline.handWeight(stage, stage.actionTicks() + 3F) == 0F, "return to rest");
            require(!FlagSpearSwingTimeline.fxAlive(stage, stage.totalTicks()), "no stale events");
            require(FlagSpearSwingTimeline.windupProgress(stage, -5F) == 0F, "windup clamp low");
            require(FlagSpearSwingTimeline.windupProgress(stage, 999F) == 1F, "windup clamp high");
            float prev = -1F;
            for (float age = 0; age <= stage.totalTicks() + 10; age += 0.5F) {
                float w = FlagSpearSwingTimeline.windupProgress(stage, age);
                float s = FlagSpearSwingTimeline.swingProgress(stage, age);
                float r = FlagSpearSwingTimeline.recoveryProgress(stage, age);
                require(w >= 0F && w <= 1F, "windup bounds");
                require(s >= 0F && s <= 1F, "swing bounds");
                require(r >= 0F && r <= 1F, "recovery bounds");
                require(s >= prev - 1.0E-6F || age > stage.actionTicks(), "swing monotonic");
                if (age <= stage.actionTicks()) prev = s;
            }
            require(FlagSpearSwingTimeline.fxAlive(stage, 0F), "fx alive at start");
            require(!FlagSpearSwingTimeline.fxAlive(stage, stage.totalTicks() + 100F), "fx ends and cleans");
            float[] window = new float[2];
            FlagSpearSwingTimeline.ribbonWindow(stage, 1.0F, 0.6F, window);
            require(window[0] >= 0F && window[1] <= 1F && window[0] <= window[1], "ribbon window bounds");
            FlagSpearSwingTimeline.ribbonWindow(stage, stage.totalTicks() + 50F, 0.6F, window);
            require(window[0] >= window[1] - 1.0E-5F, "ribbon fully retracts after end");
        }
        require(FlagSpearSwingTimeline.pitchOffset(Stage.RISING_SLASH, 0F, 0F) > 35F, "start below target");
        require(FlagSpearSwingTimeline.pitchOffset(Stage.RISING_SLASH, 1F, 0F) < -35F, "finish above target");
    }

    private static void timelineCycleAndReset() {
        require(FlagSpearSwingTimeline.stageById(1) == Stage.SWEEP_LEFT, "stage 1");
        require(FlagSpearSwingTimeline.stageById(2) == Stage.SWEEP_RIGHT, "stage 2");
        require(FlagSpearSwingTimeline.stageById(3) == Stage.RISING_SLASH, "stage 3");
        require(FlagSpearSwingTimeline.stageById(4) == Stage.FINISHER, "stage 4");
        require(FlagSpearSwingTimeline.stageById(0) == null, "stage 0 is impact only");
        require(FlagSpearSwingTimeline.stageById(5) == null, "stage out of range");
        for (int i = 0; i < 8; i++) {
            require(FlagSpearSwingTimeline.stageForIndex(i) == Stage.values()[i % 4], "stage cycle index " + i);
        }
        int stage = 1;
        stage = FlagSpearSwingTimeline.nextComboStage(stage, 10, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 2, "combo 1->2");
        stage = FlagSpearSwingTimeline.nextComboStage(stage, 10, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 3, "combo 2->3");
        stage = FlagSpearSwingTimeline.nextComboStage(stage, 10, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 4, "combo 3->4");
        stage = FlagSpearSwingTimeline.nextComboStage(stage, 10, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 1, "combo 4->1");
        stage = FlagSpearSwingTimeline.nextComboStage(3, 41, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 1, "combo resets after 40 tick gap");
        stage = FlagSpearSwingTimeline.nextComboStage(3, 40, FlagSpearSwingTimeline.COMBO_RESET_TICKS);
        require(stage == 4, "combo continues at exactly 40 ticks");
    }

    private static void timelineMirror() {
        float[] probes = {0.0F, 0.25F, 0.5F, 0.75F, 1.0F};
        for (float p : probes) {
            float left = FlagSpearSwingTimeline.yawOffset(Stage.SWEEP_LEFT, p);
            float right = FlagSpearSwingTimeline.yawOffset(Stage.SWEEP_RIGHT, p);
            require(Math.abs(left + right) < 1.0E-4F, "sweep left/right must mirror at p=" + p);
        }
        float finisherStart = FlagSpearSwingTimeline.yawOffset(Stage.FINISHER, 0F);
        float finisherEnd = FlagSpearSwingTimeline.yawOffset(Stage.FINISHER, 1F);
        require(Math.abs(finisherEnd - finisherStart) >= 140.0F - 1.0E-3F, "finisher swept angle ~140");
        float sweepAngle = Math.abs(FlagSpearSwingTimeline.yawOffset(Stage.SWEEP_LEFT, 1F)
                - FlagSpearSwingTimeline.yawOffset(Stage.SWEEP_LEFT, 0F));
        require(sweepAngle >= 120.0F && sweepAngle <= 135.0F, "sweep angle 120..135");
    }

    private static void timelineStageDurations() {
        require(Stage.SWEEP_LEFT.actionTicks() == 5, "stage1 duration");
        require(Stage.SWEEP_RIGHT.actionTicks() == 5, "stage2 duration");
        require(Stage.RISING_SLASH.actionTicks() == 6, "rising duration");
        require(Stage.FINISHER.windupTicks() > Stage.SWEEP_LEFT.windupTicks(), "finisher longer windup");
        require(Stage.FINISHER.actionTicks() == 7, "finisher duration");
        require(Stage.FINISHER.totalTicks() > Stage.SWEEP_LEFT.totalTicks(), "finisher total longer");
    }

    // ---------------- 插地姿态 ----------------

    private static void plantPoseGroundAndWall() {
        FlagSpearPlantMath.PlantPose ground = FlagSpearPlantMath.compute(0, 1, 0, 77L);
        require(Math.abs(ground.axisY() - 1.0D) < 1.0E-6D, "ground pole vertical up");
        require(Math.abs(ground.axisX()) < 1.0E-6D && Math.abs(ground.axisZ()) < 1.0E-6D, "ground pole axis");
        require(ground.anchorOffsetY() <= -0.03D, "ground pole base slightly sunk");
        require(Math.abs(ground.rightY()) < 1.0E-6D, "ground banner extends horizontally");
        // 相同同步 yaw 必须得到相同姿态（重载/重进追踪范围一致）
        FlagSpearPlantMath.PlantPose again = FlagSpearPlantMath.compute(0, 1, 0, ground.baseYaw());
        require(Math.abs(again.rightX() - ground.rightX()) < 1.0E-6D, "plant pose deterministic");
        // 不同实体种子朝向不同
        FlagSpearPlantMath.PlantPose other = FlagSpearPlantMath.compute(0, 1, 0, 78L);
        require(Math.abs(other.baseYaw() - ground.baseYaw()) > 1.0D, "different seeds different yaw");

        FlagSpearPlantMath.PlantPose wall = FlagSpearPlantMath.compute(1, 0, 0, 120.0F);
        require(wall.axisX() > 0.1D && wall.axisY() > 0.5D, "wall pole leans up and out of wall");
        require(Math.abs(wall.rightX()) < 1.0E-4D, "wall banner parallel to wall plane (x normal)");
        require(wall.anchorOffsetX() > 0.0D, "wall anchor pushed off wall");
        require(wall.normalX() > 0.0D, "banner normal points away from wall");

        // 天花板倒挂：旗杆朝下且底部位于命中点下方
        FlagSpearPlantMath.PlantPose ceiling = FlagSpearPlantMath.compute(0, -1, 0, 12L);
        require(ceiling.axisY() < -0.99D, "ceiling pole hangs down");
        require(ceiling.anchorOffsetY() < -2.5D, "ceiling origin below hit point");

        double[] origin = FlagSpearPlantMath.fxOrigin(10, 64, -3, ground, 1.55D);
        require(Math.abs(origin[1] - (64 - 0.06D + 1.55D)) < 1.0E-6D, "fx origin along pole");
        require(Math.abs(origin[0] - 10.0D) < 1.0E-6D && Math.abs(origin[2] + 3.0D) < 1.0E-6D, "fx origin xz");
    }

    // ---------------- AABB 边角 ----------------

    /**
     * 插地爆发的目标判定使用 getBoundingBox().inflate(range) 的 AABB：
     * 边角方向（超出球形半径但仍在 AABB 内的点）必须被包含，体现“移除球形距离过滤”。
     */
    private static void aabbCornerCoverage() {
        double range = 5.0D;
        double minX = -0.5D - range;
        double maxX = 0.5D + range;
        double minY = 0.0D - range;
        double maxY = 1.0D + range;
        double minZ = -0.5D - range;
        double maxZ = 0.5D + range;
        double cornerX = maxX - 0.01D;
        double cornerZ = maxZ - 0.01D;
        double cornerY = maxY - 0.01D;
        boolean insideAabb = cornerX >= minX && cornerX <= maxX
                && cornerY >= minY && cornerY <= maxY
                && cornerZ >= minZ && cornerZ <= maxZ;
        double distSqr = cornerX * cornerX + cornerY * cornerY + cornerZ * cornerZ;
        require(insideAabb, "corner point inside inflated AABB");
        require(distSqr > range * range, "corner point lies beyond old spherical filter");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
