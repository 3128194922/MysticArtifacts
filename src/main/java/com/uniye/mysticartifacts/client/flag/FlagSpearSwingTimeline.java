package com.uniye.mysticartifacts.client.flag;

/**
 * 旗枪四段挥舞动画时间轴（纯 Java，无 Minecraft 依赖）。
 * 四段按攻击次数 1→2→3→4→1 循环；连续攻击中断 {@link #COMBO_RESET_TICKS} tick 后重置。
 * 角度均相对施法者基础朝向：yaw 正值向左、负值向右（Minecraft 约定 yaw 顺时针为负）。
 */
public final class FlagSpearSwingTimeline {
    public static final int COMBO_RESET_TICKS = 40;
    public static final int RECOVERY_TICKS = 8;
    public static final int FX_HOLD_TICKS = 4;
    public static final int FX_FADE_TICKS = 5;
    public static final int MAX_STAGES = 4;

    private FlagSpearSwingTimeline() {
    }

    public enum Stage {
        SWEEP_LEFT(1, 3, 10, 1.00F),
        SWEEP_RIGHT(2, 3, 10, 1.00F),
        RISING_SLASH(3, 3, 12, 0.94F),
        FINISHER(4, 5, 16, 1.14F);

        private final int id;
        private final int windupTicks;
        private final int swingTicks;
        private final float reachScale;

        Stage(int id, int windupTicks, int swingTicks, float reachScale) {
            this.id = id;
            this.windupTicks = windupTicks;
            this.swingTicks = swingTicks;
            this.reachScale = reachScale;
        }

        public int id() {
            return id;
        }

        public int windupTicks() {
            return windupTicks;
        }

        public int swingTicks() {
            return swingTicks;
        }

        public float reachScale() {
            return reachScale;
        }

        /** 从起势到挥舞结束的总 tick（不含收势余辉）。 */
        public int actionTicks() {
            return windupTicks + swingTicks;
        }

        public int totalTicks() {
            return actionTicks() + FX_HOLD_TICKS + RECOVERY_TICKS;
        }
    }

    public static Stage stageById(int id) {
        for (Stage stage : Stage.values()) {
            if (stage.id == id) return stage;
        }
        return null;
    }

    /** 第 attackIndex 次攻击（从 0 开始）对应的阶段。 */
    public static Stage stageForIndex(int attackIndex) {
        int normalized = Math.floorMod(attackIndex, MAX_STAGES);
        return Stage.values()[normalized];
    }

    /** 下一次连击阶段：距上次超过 COMBO_RESET_TICKS 则回到第一段。 */
    public static int nextComboStage(int previousStage, long ticksSincePrevious, long comboResetTicks) {
        int current = Math.floorMod(previousStage, MAX_STAGES);
        if (ticksSincePrevious > comboResetTicks) {
            return 1;
        }
        return current + 1 > MAX_STAGES ? 1 : current + 1;
    }

    public static float clamp01(float value) {
        return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
    }

    /** 起势进度 0..1（easeIn）。 */
    public static float windupProgress(Stage stage, float ageTicks) {
        if (stage == null) return 0.0F;
        float raw = clamp01(ageTicks / stage.windupTicks);
        return raw * raw;
    }

    /** 挥舞原始线性进度 0..1（起势结束前为 0，挥舞结束后为 1）。 */
    public static float swingLinear(Stage stage, float ageTicks) {
        if (stage == null) return 0.0F;
        return clamp01((ageTicks - stage.windupTicks) / stage.swingTicks);
    }

    /** 挥舞缓动进度：快速出手、末端减速。 */
    public static float swingProgress(Stage stage, float ageTicks) {
        float raw = swingLinear(stage, ageTicks);
        return 1.0F - (float) Math.pow(1.0F - raw, 2.2D);
    }

    /** 整个动作结束后的收势进度 0..1。 */
    public static float recoveryProgress(Stage stage, float ageTicks) {
        if (stage == null) return 1.0F;
        float raw = clamp01((ageTicks - stage.actionTicks()) / (float) RECOVERY_TICKS);
        return raw * raw * (3.0F - 2.0F * raw);
    }

    /** 挥舞阶段相对基础 yaw 的偏移（度）。 */
    public static float yawOffset(Stage stage, float progress) {
        if (stage == null) return 0.0F;
        float p = clamp01(progress);
        return switch (stage) {
            case SWEEP_LEFT -> 68.0F - 132.0F * p;
            case SWEEP_RIGHT -> -68.0F + 132.0F * p;
            case RISING_SLASH -> -18.0F + 42.0F * p;
            case FINISHER -> 78.0F - 156.0F * p;
        };
    }

    /** 挥舞阶段相对基础 pitch 的偏移（度）；RISING_SLASH 为绝对俯仰 -40°→+55°。 */
    public static float pitchOffset(Stage stage, float progress, float basePitch) {
        if (stage == null) return 0.0F;
        float p = clamp01(progress);
        return switch (stage) {
            case SWEEP_LEFT -> 14.0F - 4.0F * p;
            case SWEEP_RIGHT -> 18.0F - 10.0F * p;
            case RISING_SLASH -> -40.0F + 95.0F * p;
            case FINISHER -> 22.0F - 34.0F * p;
        };
    }

    /** 武器长度/半径缩放：终结重击更大。 */
    public static float radiusScale(Stage stage, float progress) {
        if (stage == null) return 1.0F;
        float p = clamp01(progress);
        float base = stage.reachScale;
        return switch (stage) {
            case FINISHER -> base * (0.92F + 0.16F * p);
            case RISING_SLASH -> base * (0.96F + 0.08F * p);
            default -> base * (0.94F + 0.08F * p);
        };
    }

    /** 起势时武器后拉比例 0..1（挥舞开始后回落）。 */
    public static float windupPull(Stage stage, float ageTicks) {
        if (stage == null) return 0.0F;
        float windup = windupProgress(stage, ageTicks);
        float swing = swingProgress(stage, ageTicks);
        return windup * (1.0F - swing);
    }

    /** 特效是否仍在显示窗口内。 */
    public static boolean fxAlive(Stage stage, float ageTicks) {
        return stage != null && ageTicks >= 0.0F && ageTicks <= stage.totalTicks() + FX_FADE_TICKS;
    }

    /** Ribbon 可见窗口：返回 [tail, head]，两者均在 0..1 内；无可见部分时 tail>=head。 */
    public static float[] ribbonWindow(Stage stage, float ageTicks, float length, float[] out) {
        if (stage == null) {
            out[0] = 0.0F;
            out[1] = 0.0F;
            return out;
        }
        float head = swingProgress(stage, ageTicks);
        float end = stage.actionTicks();
        float tail = Math.max(0.0F, head - length);
        if (ageTicks > end + FX_HOLD_TICKS) {
            float trailFade = clamp01((ageTicks - end - FX_HOLD_TICKS) / (float) FX_FADE_TICKS);
            tail = Math.max(tail, head - length * (1.0F - trailFade));
        }
        out[0] = Math.min(Math.max(0.0F, tail), 1.0F);
        out[1] = Math.max(0.0F, Math.min(1.0F, head));
        return out;
    }
}
