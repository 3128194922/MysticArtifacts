package com.uniye.mysticartifacts.client.flag;

import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;

/** 旗枪攻击特效与网格配置（纯常量与纯函数，便于契约测试与性能调优）。 */
public final class FlagSpearTrailProfile {
    /** 客户端同时存在的挥舞事件上限，超出丢弃最旧。 */
    public static final int MAX_SWINGS = 24;
    /** 单个 Ribbon 沿弧长的采样段数。 */
    public static final int RIBBON_SAMPLES = 28;
    /** 白金核心相对赤红层的宽度比例（宽度减半）。 */
    public static final float CORE_WIDTH_RATIO = 0.5F;
    /** 赤红/鎏金 Ribbon 占整个挥舞弧长的比例。 */
    public static final float RIBBON_LENGTH = 0.72F;
    /** 终结重击 Ribbon 更长更宽。 */
    public static final float FINISHER_RIBBON_LENGTH = 0.84F;
    /** 弧面内缘占外缘半径的比例。 */
    public static final float INNER_RADIUS_RATIO = 0.49F;
    /** 终结重击/上挑时内缘更靠外，形成更锐利的弧面。 */
    public static final float RISING_INNER_RATIO = 0.62F;
    /** 外缘略微超出实际伤害范围。 */
    public static final float OUTER_OVERSHOOT = 1.06F;
    /** 终结重击沿外弧的符文数量（8~14）。 */
    public static final int FINISHER_RUNES = 12;
    /** 终结重击外缘符号起始出现进度。 */
    public static final float RUNE_START_PROGRESS = 0.36F;
    /** 碎片数量。 */
    public static final int FRAGMENT_COUNT = 14;
    /** 距离分级：近距完整细节，中距降级，远距只保留主层。 */
    public static final double NEAR_DISTANCE_SQR = 16.0D * 16.0D;
    public static final double MID_DISTANCE_SQR = 32.0D * 32.0D;
    public static final double FAR_DISTANCE_SQR = 56.0D * 56.0D;
    /** 超过该距离不再绘制。 */
    public static final double CULL_DISTANCE_SQR = 64.0D * 64.0D;
    /** 事件结束后保留的余辉 tick。 */
    public static final float FX_LIFETIME_MARGIN = 14.0F;

    private FlagSpearTrailProfile() {
    }

    /** 第一人称准星周围约 9° 留空，至 19° 平滑恢复亮度。 */
    public static float aimVisibility(double forward, double distanceSqr) {
        if (forward <= 0.0D || distanceSqr < 1.0E-6D) return 0.0F;
        double sinSqr = 1.0D - forward * forward / distanceSqr;
        float t = FlagSpearSwingTimeline.clamp01((float) ((sinSqr - 0.025D) / 0.08D));
        return t * t * (3.0F - 2.0F * t);
    }

    public static float ribbonLength(Stage stage) {
        return stage == Stage.FINISHER ? FINISHER_RIBBON_LENGTH : RIBBON_LENGTH;
    }

    public static float innerRadiusRatio(Stage stage) {
        return stage == Stage.RISING_SLASH ? RISING_INNER_RATIO : INNER_RADIUS_RATIO;
    }

    public static double radiusAt(float range) {
        return Math.max(0.5D, range);
    }

    /** 按距离选择 Ribbon 采样数。 */
    public static int samplesForDistance(double distanceSqr) {
        if (distanceSqr <= NEAR_DISTANCE_SQR) return RIBBON_SAMPLES;
        if (distanceSqr <= MID_DISTANCE_SQR) return RIBBON_SAMPLES / 2;
        return 8;
    }
}
