package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothParams;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * 旗枪共享模型：物品渲染、实体渲染（飞行/插地/插地挥舞）共用同一套网格与旗布计算，
 * 保证尺寸、纹理与方向一致。
 *
 * <p>局部坐标：原点在旗杆底部；+Y 为旗杆方向（总长 2.8 格）；旗布向 +X 展开；Z 为旗布摆动法向。
 * 全部为 Java 实时生成顶点，不使用第三方骨骼动画库或预烘焙动画。</p>
 */
public final class FlagSpearModel {
    public static final float POLE_HALF = 0.034F;
    private static final float BANNER_ROOT_X = 0.036F;
    private static final float BANNER_TOP_Y = (float) FlagSpearClothMath.BANNER_TOP_Y;

    // 行缓存（渲染线程单线程使用）
    private static final double[] ROW_X = new double[FlagSpearClothMath.NEAR_COLUMNS + 1];
    private static final double[] ROW_Z = new double[FlagSpearClothMath.NEAR_COLUMNS + 1];
    private static final double[] ROW_Y = new double[FlagSpearClothMath.NEAR_COLUMNS + 1];

    private FlagSpearModel() {
    }

    /**
     * 一次渲染所需的全部动态参数。
     *
     * @param params       旗布形变参数
     * @param clothTime    旗布动画时间（秒，游戏 tick 驱动，暂停时静止）
     * @param charge       充能强度 0..1（旗杆余辉、纹章呼吸、能量线）
     * @param energy       蓄力能量线强度 0..1
     * @param gridLevel    0=24x12 近距，1=12x6 中距，2=6x3 远距
     * @param ribbonTime   飘带动画时间（秒）
     * @param ribbonPhase  飘带固定相位
     */
    public record RenderState(ClothParams params, double clothTime, float charge, float energy,
                              int gridLevel, double ribbonTime, double ribbonPhase, float bannerSweepDeg) {
        public static RenderState idle(double time, long seed, float charge) {
            return new RenderState(
                    FlagSpearClothMath.paramsFor(FlagSpearClothMath.ClothState.IDLE, 1.0F, 0.0F,
                            FlagSpearClothMath.seedPhase(seed)),
                    time, charge, 0.0F, 0, time, FlagSpearClothMath.seedPhase(seed ^ 0x5DEECE66DL), 0.0F);
        }

        public RenderState withGridLevel(int level) {
            return new RenderState(params, clothTime, charge, energy, level, ribbonTime, ribbonPhase, bannerSweepDeg);
        }

        public RenderState withSweep(float deg) {
            return new RenderState(params, clothTime, charge, energy, gridLevel, ribbonTime, ribbonPhase, deg);
        }

        public RenderState withEnergy(float value) {
            return new RenderState(params, clothTime, charge, value, gridLevel, ribbonTime, ribbonPhase, bannerSweepDeg);
        }
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int overlay,
                              RenderState state) {
        PoseStack.Pose pose = poseStack.last();
        int light = packedLight;
        // 枪杆 / 枪尖 / 尾刃
        VertexConsumer pole = buffer.getBuffer(FlagSpearRenderTypes.pole());
        renderPole(pole, pose, light, overlay);
        VertexConsumer blade = buffer.getBuffer(FlagSpearRenderTypes.blade());
        renderBlades(blade, pose, light, overlay);
        // 旗布（双面裁切）+ 同期生成自发光纹章层（共用顶点与 UV）
        VertexConsumer banner = buffer.getBuffer(FlagSpearRenderTypes.banner());
        float emissiveAlpha = state.charge() <= 0.01F ? 0.0F
                : state.charge() * (0.55F + 0.25F * (float) Math.sin(state.clothTime() * 2.2D));
        VertexConsumer emissive = emissiveAlpha > 0.015F
                ? buffer.getBuffer(FlagSpearRenderTypes.bannerEmissive()) : null;
        renderBanner(banner, emissive, pose, light, overlay, state, emissiveAlpha);
        // 枪尖根部飘带
        VertexConsumer ribbon = buffer.getBuffer(FlagSpearRenderTypes.ribbon());
        renderRibbon(ribbon, pose, light, overlay, state);
        // 旗杆能量线（充能余辉 / 蓄力自下而上滚动）
        float energyStrength = Math.max(state.charge() * 0.55F, state.energy());
        if (energyStrength > 0.02F) {
            VertexConsumer energy = buffer.getBuffer(FlagSpearRenderTypes.energyLine());
            renderEnergyLine(energy, pose, state, energyStrength);
        }
    }

    // ---------------- 旗杆 ----------------

    private static void renderPole(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay) {
        float r = POLE_HALF;
        float[] cx = {r, -r, -r, r};
        float[] cz = {r, r, -r, -r};
        float yTop = 2.42F;
        float yBottom = 0.10F;
        float vTop = 0.0F;
        float vBottom = 1.0F;
        for (int side = 0; side < 4; side++) {
            int next = (side + 1) & 3;
            float u0 = side * 0.25F;
            float u1 = (side + 1) * 0.25F;
            // 世界尺寸极小的内缩，避免相邻面采样串色
            float uIn0 = u0 + 0.0008F;
            float uIn1 = u1 - 0.0008F;
            quad(vc, pose, cx[side], yBottom, cz[side], cx[next], yBottom, cz[next],
                    cx[next], yTop, cz[next], cx[side], yTop, cz[side],
                    uIn0, vBottom, uIn1, vBottom, uIn1, vTop, uIn0, vTop,
                    light, overlay, 1F, 1F, 1F, 1F,
                    cx[side] + cx[next], 0F, cz[side] + cz[next]);
        }
    }

    // ---------------- 枪尖 / 尾刃 ----------------

    private static void renderBlades(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay) {
        // 主枪尖：blade.png 左侧 [0,40)x[0,64)，脊线 x=19，尖 y=1，接杆 y=59
        tent(vc, pose, light, overlay, 0F, 40F, 19.5F, 0.625F, 0F, 1F,
                -0.12F, 0.12F, px -> 2.82F - px * 0.0072F, 0.030F);
        // 尾刃：blade.png 右侧 [40,64)x[0,48)，脊线 x=51，尖 y=1，接杆 y=41，上下翻转朝下
        tent(vc, pose, light, overlay, 40F, 64F, 51F, 1.0F, 0F, 0.75F,
                -0.075F, 0.075F, px -> (px - 1F) * 0.0035F, 0.022F);
    }

    private interface YMapper {
        float map(float pixelY);
    }

    /**
     * 沿中脊折成帐篷截面的双面金属刃片，背面镜像 U，保留贴图 Alpha 轮廓。
     *
     * @param pxLeft   贴图矩形左像素 X
     * @param pxRight  贴图矩形右像素 X
     * @param ridgePx  脊线像素 X
     * @param uMax     矩形右边界 U（左边界 U 从 uMax-比例推得由调用方保证）
     */
    private static void tent(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay,
                             float pxLeft, float pxRight, float ridgePx, float uRightEdge, float vMin, float vMax,
                             float localLeftX, float localRightX, YMapper yMap, float ridgeZ) {
        float yTop = yMap.map(1F);
        float yBottom = yMap.map(pxLeft >= 40F ? 41F : 64F);
        float xLeft = localLeftX;
        float xRight = localRightX;
        float ridgeFrac = (ridgePx - pxLeft) / Math.max(1F, pxRight - pxLeft);
        float xRidge = xLeft + (xRight - xLeft) * ridgeFrac;
        // U 边界：主刃 [0,0.625)，尾刃 [0.625,1.0)
        float uMin = pxLeft >= 40F ? 0.625F : 0.0F;
        float uMax = uRightEdge;
        float uRidge = uMin + (uMax - uMin) * ridgeFrac;
        float vTopTex = vMin;
        float vBottomTex = vMax;

        // 正面：左半 + 右半
        quad(vc, pose, xLeft, yBottom, 0F, xRidge, yBottom, ridgeZ,
                xRidge, yTop, ridgeZ, xLeft, yTop, 0F,
                uMin, vBottomTex, uRidge, vBottomTex, uRidge, vTopTex, uMin, vTopTex,
                light, overlay, 1F, 1F, 1F, 1F, -0.5F, 0.2F, 1F);
        quad(vc, pose, xRidge, yBottom, ridgeZ, xRight, yBottom, 0F,
                xRight, yTop, 0F, xRidge, yTop, ridgeZ,
                uRidge, vBottomTex, uMax, vBottomTex, uMax, vTopTex, uRidge, vTopTex,
                light, overlay, 1F, 1F, 1F, 1F, 0.5F, 0.2F, 1F);
        // 背面（镜像 U 顺序，Z 取负）
        quad(vc, pose, xRidge, yBottom, -ridgeZ, xLeft, yBottom, 0F,
                xLeft, yTop, 0F, xRidge, yTop, -ridgeZ,
                uRidge, vBottomTex, uMin, vBottomTex, uMin, vTopTex, uRidge, vTopTex,
                light, overlay, 0.9F, 0.9F, 0.9F, 1F, -0.5F, -0.2F, -1F);
        quad(vc, pose, xRight, yBottom, 0F, xRidge, yBottom, -ridgeZ,
                xRidge, yTop, -ridgeZ, xRight, yTop, 0F,
                uMax, vBottomTex, uRidge, vBottomTex, uRidge, vTopTex, uMax, vTopTex,
                light, overlay, 0.9F, 0.9F, 0.9F, 1F, 0.5F, -0.2F, -1F);
    }

    // ---------------- 旗布 ----------------

    private static void renderBanner(VertexConsumer body, VertexConsumer emissive, PoseStack.Pose pose,
                                     int light, int overlay, RenderState state, float emissiveAlpha) {
        int columns;
        int rows;
        switch (Math.max(0, Math.min(2, state.gridLevel()))) {
            case 0 -> { columns = FlagSpearClothMath.NEAR_COLUMNS; rows = FlagSpearClothMath.NEAR_ROWS; }
            case 1 -> { columns = FlagSpearClothMath.MID_COLUMNS; rows = FlagSpearClothMath.MID_ROWS; }
            default -> { columns = FlagSpearClothMath.FAR_COLUMNS; rows = FlagSpearClothMath.FAR_ROWS; }
        }
        ClothParams params = state.params();
        double time = state.clothTime();
        // 逐行计算弧长补偿后的顶点，再串成四边形（只计算一次，共用给实体层与自发光层）
        float[] prevX = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        float[] prevY = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        float[] prevZ = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        float[] curX = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        float[] curY = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        float[] curZ = new float[FlagSpearClothMath.NEAR_COLUMNS + 1];
        double uInset = 0.5D / 128.0D;
        double vInset = 0.5D / 80.0D;
        double sweepRad = Math.toRadians(state.bannerSweepDeg());
        float sweepCos = (float) Math.cos(sweepRad);
        float sweepSin = (float) Math.sin(sweepRad);

        for (int row = 0; row <= rows; row++) {
            FlagSpearClothMath.computeRow(columns, row, rows, time, params, ROW_X, ROW_Z, ROW_Y);
            for (int col = 0; col <= columns; col++) {
                float dx = (float) ROW_X[col];
                float dy = (float) ROW_Y[col];
                float rx = dx * sweepCos - dy * sweepSin;
                float ry = dx * sweepSin + dy * sweepCos;
                curX[col] = BANNER_ROOT_X + rx;
                curY[col] = BANNER_TOP_Y + ry;
                curZ[col] = (float) ROW_Z[col];
            }
            if (row > 0) {
                double v0 = (row - 1) / (double) rows;
                double v1 = row / (double) rows;
                float vv0 = (float) (vInset + (1.0D - 2.0D * vInset) * v0);
                float vv1 = (float) (vInset + (1.0D - 2.0D * vInset) * v1);
                for (int col = 0; col < columns; col++) {
                    double u0 = col / (double) columns;
                    double u1 = (col + 1) / (double) columns;
                    float uu0 = (float) (uInset + (1.0D - 2.0D * uInset) * u0);
                    float uu1 = (float) (uInset + (1.0D - 2.0D * uInset) * u1);
                    // 实体层：顶点顺序上左→下左→下右→上右（UV: 左上(v0)→左下(v1)→右下(v1)→右上(v0)）
                    quad(body, pose,
                            prevX[col], prevY[col], prevZ[col],
                            curX[col], curY[col], curZ[col],
                            curX[col + 1], curY[col + 1], curZ[col + 1],
                            prevX[col + 1], prevY[col + 1], prevZ[col + 1],
                            uu0, vv0, uu0, vv1, uu1, vv1, uu1, vv0,
                            light, overlay, 1F, 1F, 1F, 1F, 0F, 0F, 1F);
                    if (emissive != null && emissiveAlpha > 0.015F) {
                        quad(emissive, pose,
                                prevX[col], prevY[col], prevZ[col],
                                curX[col], curY[col], curZ[col],
                                curX[col + 1], curY[col + 1], curZ[col + 1],
                                prevX[col + 1], prevY[col + 1], prevZ[col + 1],
                                uu0, vv0, uu0, vv1, uu1, vv1, uu1, vv0,
                                LightTexture.FULL_BRIGHT, overlay,
                                1F, 0.90F, 0.70F, emissiveAlpha, 0F, 0F, 1F);
                    }
                }
            }
            float[] tx = prevX; prevX = curX; curX = tx;
            float[] ty = prevY; prevY = curY; curY = ty;
            float[] tz = prevZ; prevZ = curZ; curZ = tz;
        }
    }

    // ---------------- 飘带 ----------------

    private static void renderRibbon(VertexConsumer vc, PoseStack.Pose pose, int light, int overlay,
                                     RenderState state) {
        int segments = 6;
        float length = 0.55F;
        float halfHeight = 0.075F;
        double t = state.ribbonTime();
        double phase = state.ribbonPhase();
        float prevX = 0F;
        float prevY = 0F;
        float prevZ = 0F;
        for (int i = 0; i <= segments; i++) {
            float s = i / (float) segments;
            float x = 0.03F + s * length;
            float y = 2.42F + (float) (0.05D * Math.sin(t * 4.2D + s * 4.0D + phase) * s)
                    - 0.04F * s * s;
            float z = (float) (0.06D * Math.sin(t * 5.0D - s * 6.0D + phase) * s);
            if (i > 0) {
                float u0 = (i - 1) / (float) segments;
                float u1 = i / (float) segments;
                quad(vc, pose,
                        prevX, prevY + halfHeight, prevZ,
                        prevX, prevY - halfHeight, prevZ,
                        x, y - halfHeight, z,
                        x, y + halfHeight, z,
                        u0, 0F, u0, 1F, u1, 1F, u1, 0F,
                        light, overlay, 1F, 1F, 1F, 1F, 0F, 0F, 1F);
            }
            prevX = x;
            prevY = y;
            prevZ = z;
        }
    }

    // ---------------- 能量线 ----------------

    private static void renderEnergyLine(VertexConsumer vc, PoseStack.Pose pose, RenderState state,
                                         float strength) {
        float r = POLE_HALF + 0.010F;
        float yTop = 2.44F;
        float yBottom = 0.04F;
        int strips = 6;
        double scroll = state.clothTime() * 0.85D;
        for (int side = 0; side < 4; side++) {
            float a0 = (float) (side * Math.PI * 0.5D + Math.PI * 0.25D);
            float a1 = (float) ((side + 1) * Math.PI * 0.5D + Math.PI * 0.25D);
            float x0 = (float) Math.cos(a0) * r;
            float z0 = (float) Math.sin(a0) * r;
            float x1 = (float) Math.cos(a1) * r;
            float z1 = (float) Math.sin(a1) * r;
            for (int i = 0; i < strips; i++) {
                float v0 = i / (float) strips;
                float v1 = (i + 1) / (float) strips;
                float ya = yBottom + (yTop - yBottom) * v0;
                float yb = yBottom + (yTop - yBottom) * v1;
                float va = (float) ((v0 * 1.5D - scroll) - Math.floor(v0 * 1.5D - scroll));
                float vb = (float) ((v1 * 1.5D - scroll) - Math.floor(v1 * 1.5D - scroll));
                // 能量自下而上滚动：V 朝向枪尖（V=0 顶部）
                float ta = 1.0F - va;
                float tb = 1.0F - vb;
                float u0 = side * 0.25F + 0.02F;
                float u1 = (side + 1) * 0.25F - 0.02F;
                quad(vc, pose,
                        x0, ya, z0, x1, ya, z1, x1, yb, z1, x0, yb, z0,
                        u0, ta, u0, tb, u1, tb, u1, ta,
                        LightTexture.FULL_BRIGHT, 0,
                        1F, 0.86F, 0.42F, Math.min(1F, strength), 0F, 0F, 1F);
            }
        }
    }

    // ---------------- 顶点工具 ----------------

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float u1, float v1, float u2, float v2, float u3, float v3, float u4, float v4,
                             int light, int overlay,
                             float r, float g, float b, float a,
                             float nx, float ny, float nz) {
        vertex(vc, pose, x1, y1, z1, u1, v1, light, overlay, r, g, b, a, nx, ny, nz);
        vertex(vc, pose, x2, y2, z2, u2, v2, light, overlay, r, g, b, a, nx, ny, nz);
        vertex(vc, pose, x3, y3, z3, u3, v3, light, overlay, r, g, b, a, nx, ny, nz);
        vertex(vc, pose, x4, y4, z4, u4, v4, light, overlay, r, g, b, a, nx, ny, nz);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               int light, int overlay,
                               float r, float g, float b, float a,
                               float nx, float ny, float nz) {
        vc.vertex(pose.pose(), x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }
}
