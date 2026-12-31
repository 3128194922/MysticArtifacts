package com.uniye.mysticartifacts.client.flag;

/**
 * 旗面程序化变形纯数学实现（不依赖任何 Minecraft 类，可独立编译测试）。
 *
 * <p>局部坐标：旗杆沿 +Y，旗布自旗杆向 +X 展开，Z 为旗面法向摆动方向。
 * u 为旗杆根部(0)到自由端(1)的归一化距离，v 为旗布上缘(0)到下缘(1)的归一化距离。</p>
 */
public final class FlagSpearClothMath {
    public static final double BANNER_WIDTH = 1.65D;
    public static final double BANNER_HEIGHT = 1.05D;
    public static final double BANNER_TOP_Y = 2.22D;
    public static final double POLE_RADIUS = 0.034D;
    public static final double POLE_BOTTOM_Y = 0.10D;
    public static final double POLE_TOP_Y = 2.46D;
    public static final double TOTAL_LENGTH = 2.80D;
    public static final double BLADE_LENGTH = 0.38D;

    /** 近/中/远三档网格细分。 */
    public static final int NEAR_COLUMNS = 24;
    public static final int NEAR_ROWS = 12;
    public static final int MID_COLUMNS = 12;
    public static final int MID_ROWS = 6;
    public static final int FAR_COLUMNS = 6;
    public static final int FAR_ROWS = 3;

    public enum ClothState {
        IDLE,
        MOVING,
        WINDUP,
        SWEEP,
        REVERSE,
        FINISHER,
        RECOVERY,
        FLYING,
        PLANTED,
        PLANTED_ATTACK
    }

    /**
     * 一组旗布形变参数。
     *
     * @param amplitude 主波振幅（格）
     * @param speed     时间速度
     * @param frequency 沿 u 方向的空间频率
     * @param sag       重力下垂（格）
     * @param dragZ     向局部 Z 方向的恒定拖拽（惯性延迟）
     * @param dragY     向下的额外拖拽
     * @param fold      收拢/翻折量（正为向后收拢，负为向前翻）
     * @param phase     固定相位（由实体种子生成，禁止每帧随机）
     */
    public record ClothParams(double amplitude, double speed, double frequency,
                              double sag, double dragZ, double dragY, double fold, double phase) {
        public ClothParams withPhase(double value) {
            return new ClothParams(amplitude, speed, frequency, sag, dragZ, dragY, fold, value);
        }

        public ClothParams withDragZ(double value) {
            return new ClothParams(amplitude, speed, frequency, sag, value, dragY, fold, phase);
        }

        public ClothParams withAmplitude(double value) {
            return new ClothParams(value, speed, frequency, sag, dragZ, dragY, fold, phase);
        }
    }

    private FlagSpearClothMath() {
    }

    public static double seedPhase(long seed) {
        long mixed = seed * 0x9E3779B97F4A7C15L;
        mixed ^= mixed >>> 33;
        mixed *= 0xFF51AFD7ED558CCDL;
        mixed ^= mixed >>> 33;
        return (mixed & 0xFFFFFFL) / (double) 0x1000000L * Math.PI * 2.0D;
    }

    /** 按状态取参数；intensity 0..1 缩放振幅（充能/挥舞强度），motion 0..1 为移动速度归一化。 */
    public static ClothParams paramsFor(ClothState state, float intensity, float motion, double phase) {
        double k = Math.max(0.0D, Math.min(1.5D, intensity));
        double m = Math.max(0.0D, Math.min(1.0D, motion));
        return switch (state) {
            case IDLE -> new ClothParams(0.085D + 0.02D * k, 2.1D, 4.6D, 0.035D, 0.0D, 0.0D, 0.0D, phase);
            case MOVING -> new ClothParams(0.09D + 0.10D * m, 3.4D + 2.6D * m, 5.2D, 0.04D,
                    -0.30D * m, 0.05D * m, -0.06D * m, phase);
            case WINDUP -> new ClothParams(0.07D, 6.5D, 6.0D, 0.03D, 0.0D, 0.02D, 0.26D, phase);
            case SWEEP -> new ClothParams(0.17D + 0.06D * k, 9.5D, 5.4D, 0.02D, 0.0D, -0.03D, -0.05D, phase);
            case REVERSE -> new ClothParams(0.18D + 0.06D * k, 10.5D, 5.8D, 0.02D, 0.0D, -0.03D, -0.12D, phase);
            case FINISHER -> new ClothParams(0.22D + 0.05D * k, 11.5D, 5.0D, 0.015D, 0.0D, -0.05D, -0.16D, phase);
            case RECOVERY -> new ClothParams(0.13D, 6.0D, 5.0D, 0.03D, 0.0D, 0.02D, 0.16D, phase);
            case FLYING -> new ClothParams(0.12D + 0.05D * k, 8.0D, 5.6D, 0.02D,
                    0.10D, 0.02D, 0.0D, phase);
            case PLANTED -> new ClothParams(0.11D + 0.03D * k, 2.8D, 4.8D, 0.03D, 0.0D, 0.0D, 0.0D, phase);
            case PLANTED_ATTACK -> new ClothParams(0.20D + 0.06D * k, 10.0D, 5.2D, 0.015D,
                    0.0D, -0.04D, -0.10D, phase);
        };
    }

    /** 未做长度补偿的原始 XZ/Y 偏移：out[0]=z, out[1]=y(向上为正)。 */
    private static void rawZy(double u, double v, double time, ClothParams p, double[] out) {
        double weight = Math.pow(u, 1.4D);
        double phase = p.phase();
        double speed = p.speed();
        double freq = p.frequency();
        double waveA = Math.sin(time * speed - u * freq + phase);
        double waveB = Math.sin(time * speed * 1.7D - u * 10.0D + v * 2.0D + phase * 1.3D);
        double waveC = Math.sin(time * speed * 0.6D - u * 4.0D + v * 1.5D + phase * 0.7D);
        double amp = p.amplitude();
        double z = weight * (waveA * amp + waveB * amp * 0.28D + waveC * amp * 0.15D)
                + p.dragZ() * u * u
                + p.fold() * Math.sin(u * Math.PI) * Math.sin(v * Math.PI * 0.9D + 0.2D);
        double y = -(p.sag() + p.dragY()) * u * u + waveB * 0.035D * weight;
        out[0] = z;
        out[1] = y;
    }

    private static final double ARC_EPS = 1.0D / 64.0D;

    /**
     * 写入单个顶点的局部偏移（相对旗杆根部的稳定坐标）：
     * out[0]=x（已做弧长补偿，根部严格为 0）, out[1]=y(相对旗面上缘向下为负), out[2]=z。
     */
    /** 写入单个顶点的局部偏移（相对旗杆根部的稳定坐标）：
     * out[0]=x（已做弧长补偿，根部严格为 0）, out[1]=y(相对旗面上缘向下为负), out[2]=z。 */
    public static void clothVertex(double u, double v, double time, ClothParams p, double[] out) {
        double cu = Math.max(0.0D, Math.min(1.0D, u));
        double[] a = SCRATCH_A.get();
        double[] b = SCRATCH_B.get();
        int steps = 32;
        double total = 0.0D;
        double cum = 0.0D;
        double prev = arcSpeed(0.0D, v, time, p, a, b);
        for (int i = 1; i <= steps; i++) {
            double s0 = (i - 1) / (double) steps;
            double s1 = i / (double) steps;
            double cur = arcSpeed(s1, v, time, p, a, b);
            double area = (prev + cur) * 0.5D / steps;
            total += area;
            if (s1 <= cu) {
                cum += area;
            } else if (s0 < cu) {
                cum += area * (cu - s0) * steps;
            }
            prev = cur;
        }
        rawZy(cu, v, time, p, a);
        double stretch = total > 1.0E-9D ? total / BANNER_WIDTH : 1.0D;
        out[0] = Math.min(BANNER_WIDTH, cu * BANNER_WIDTH / Math.max(1.0D, stretch));
        out[1] = -v * BANNER_HEIGHT + a[1];
        out[2] = cu <= 0.0D ? 0.0D : a[0];
    }

    /** 用于测试/网格的原始波偏移。 */
    public static void rawOffset(double u, double v, double time, ClothParams p, double[] out) {
        rawZy(u, v, time, p, out);
    }

    private static double arcSpeed(double s, double v, double time, ClothParams p,
                                   double[] a, double[] b) {
        double u0 = Math.max(0.0D, Math.min(1.0D, s));
        double lo;
        double hi;
        if (u0 >= 1.0D - 1.0E-9D) {
            lo = 1.0D - ARC_EPS;
            hi = 1.0D;
        } else if (u0 <= 1.0E-9D) {
            lo = 0.0D;
            hi = ARC_EPS;
        } else {
            lo = u0;
            hi = Math.min(1.0D, u0 + ARC_EPS);
        }
        rawZy(lo, v, time, p, a);
        rawZy(hi, v, time, p, b);
        double inv = 1.0D / Math.max(1.0E-9D, hi - lo);
        double dz = (b[0] - a[0]) * inv;
        double dy = (b[1] - a[1]) * inv;
        return Math.sqrt(BANNER_WIDTH * BANNER_WIDTH + dz * dz + dy * dy);
    }

    private static final ThreadLocal<double[]> SCRATCH_A = ThreadLocal.withInitial(() -> new double[2]);
    private static final ThreadLocal<double[]> SCRATCH_B = ThreadLocal.withInitial(() -> new double[2]);
    private static final ThreadLocal<double[]> SCRATCH_CUM = ThreadLocal.withInitial(() -> new double[64]);

    /**
     * 计算一整行的 X 弧长补偿与 Z/Y 偏移，供网格构建复用（避免每顶点重复积分）。
     * xOut/zOut/yOut 长度至少 columns；返回该行总弧长相对宽度的比例（压缩系数）。
     */
    public static double computeRow(int columns, int row, int rows, double time, ClothParams p,
                                    double[] xOut, double[] zOut, double[] yOut) {
        double v = rows <= 0 ? 0.0D : row / (double) rows;
        double[] a = SCRATCH_A.get();
        double width = BANNER_WIDTH;
        double segW = width / columns;
        for (int col = 0; col <= columns; col++) {
            double u = col / (double) columns;
            rawZy(u, v, time, p, a);
            zOut[col] = a[0];
            yOut[col] = -v * BANNER_HEIGHT + a[1];
        }
        // 先求 Z/Y 摆动带来的“褶皱余量”，再压缩 X 方向，使 3D 折线总长收敛回原始宽度（不拉伸、不断裂）
        double xTotal = width;
        for (int iteration = 0; iteration < 6; iteration++) {
            double dx = xTotal / columns;
            double length = 0.0D;
            for (int col = 1; col <= columns; col++) {
                double dz = zOut[col] - zOut[col - 1];
                double dy = yOut[col] - yOut[col - 1];
                length += Math.sqrt(dx * dx + dz * dz + dy * dy);
            }
            if (length <= 1.0E-9D) break;
            xTotal *= width / length;
            if (xTotal > width) xTotal = width;
        }
        double segX = xTotal / columns;
        for (int col = 0; col <= columns; col++) {
            xOut[col] = col * segX;
        }
        double stretchFactor = xTotal > 1.0E-9D ? width / xTotal : 1.0D;
        return stretchFactor;
    }
}