package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.entity.KatanaGhostWaveGeometry;
import com.uniye.mysticartifacts.entity.KatanaSlashEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 鬼刀血月剑气渲染器（鬼刀剑气 STYLE_GHOST 与居合冲刺刀光 STYLE_DASH 共用）：
 * <ul>
 *   <li>第一层实体刃身：新贴图 {@code katana_ghost_wave.png} 完整显示，白顶点色保留原图层次，
 *       立体网格带正反面与窄侧面，正常透明混合、深度写入、隔墙不显示；</li>
 *   <li>第二层能量辉光：加法混合，放大 1.06 倍、透明度 0.18，轻微红色，单次绘制避免过曝；</li>
 *   <li>第三层短尾迹：沿局部 +Y（飞行反方向）偏移 0.28 / 0.65 格，透明度 0.22 / 0.09，逐层略缩，
 *       不横向漂移；远距离自动关闭辉光与残影，不改变服务端碰撞。</li>
 * </ul>
 * 碰撞与飞行继续使用 {@link KatanaSlashEntity#getWaveOrientation()} 的真实方向/滚转；
 * 渲染在共享姿态上额外叠加固定约 30 度的局部 X 负角视觉倾斜，让第一人称能看到月牙红白刃面，
 * 该倾斜不参与服务端碰撞、速度或飞行方向计算。
 */
public final class KatanaGhostWaveRenderer {
    public static final ResourceLocation TEXTURE = new ResourceLocation(
            MysticArtifacts.MODID, "textures/entity/katana_ghost_wave.png");
    private static final RenderType BODY_TYPE = KatanaRenderTypes.ghostBody(TEXTURE);
    private static final RenderType ADDITIVE_TYPE = KatanaRenderTypes.ghostAdditive(TEXTURE);

    private static final float VISUAL_TILT_X_DEGREES = -30.0F;
    private static final float VISUAL_TILT_X_RADIANS = (float) Math.toRadians(VISUAL_TILT_X_DEGREES);
    private static final float TILTED_NORMAL_Y = -(float) Math.sin(VISUAL_TILT_X_RADIANS);
    private static final float TILTED_NORMAL_Z = (float) Math.cos(VISUAL_TILT_X_RADIANS);

    private static final float GLOW_SCALE = 1.06F;
    private static final float GLOW_ALPHA = 0.18F;
    private static final float GLOW_RED = 1.0F;
    private static final float GLOW_GREEN = 0.28F;
    private static final float GLOW_BLUE = 0.28F;

    private static final float TRAIL_NEAR_OFFSET = 0.28F;
    private static final float TRAIL_NEAR_ALPHA = 0.22F;
    private static final float TRAIL_NEAR_SCALE = 0.96F;
    private static final float TRAIL_FAR_OFFSET = 0.65F;
    private static final float TRAIL_FAR_ALPHA = 0.09F;
    private static final float TRAIL_FAR_SCALE = 0.92F;
    private static final float TRAIL_RED = 1.0F;
    private static final float TRAIL_GREEN = 0.20F;
    private static final float TRAIL_BLUE = 0.20F;

    /** 超过 32 格关闭辉光与残影，只保留实体刃身。 */
    private static final double FAR_EFFECT_DISTANCE_SQR = 32.0D * 32.0D;
    private static final float SIDE_SURFACE_OFFSET = KatanaGhostWaveGeometry.HALF_THICKNESS + 0.002F;
    /** 仅开发/测试用的分段碰撞轮廓叠加显示（由系统属性或探针静态方法开启）。 */
    private static volatile boolean debugOutlines = Boolean.getBoolean("mysticartifacts.debugGhostWave");

    private KatanaGhostWaveRenderer() {
    }

    public static void render(KatanaSlashEntity entity, float partialTicks,
                              PoseStack poseStack, MultiBufferSource buffer) {
        KatanaGhostWaveGeometry.Orientation orientation = entity.getWaveOrientation();
        poseStack.pushPose();
        poseStack.mulPoseMatrix(toMatrix(orientation));
        float baseSize = entity.getBaseSize();
        if (baseSize > 0.0F && baseSize != 1.0F) {
            poseStack.scale(baseSize, baseSize, 1.0F);
        }

        int fullBright = LightTexture.FULL_BRIGHT;
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(VISUAL_TILT_X_DEGREES));
        KatanaGhostWaveMesh.renderBody(poseStack, buffer.getBuffer(BODY_TYPE), fullBright, 1.0F);
        poseStack.popPose();

        Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = cameraPos.x - entity.getX();
        double dy = cameraPos.y - entity.getY();
        double dz = cameraPos.z - entity.getZ();
        double distanceSqr = dx * dx + dy * dy + dz * dz;
        if (distanceSqr <= FAR_EFFECT_DISTANCE_SQR) {
            // 观察者在弹体正面还是背面：把加法图层贴到朝向镜头的那一侧表面外侧，
            // 既避免与主体共面闪烁，也避免双面各画一次导致加法过曝。
            double normalX = orientation.ux * TILTED_NORMAL_Y + orientation.fx * TILTED_NORMAL_Z;
            double normalY = orientation.uy * TILTED_NORMAL_Y + orientation.fy * TILTED_NORMAL_Z;
            double normalZ = orientation.uz * TILTED_NORMAL_Y + orientation.fz * TILTED_NORMAL_Z;
            double facing = dx * normalX + dy * normalY + dz * normalZ;
            float side = facing >= 0.0D ? 1.0F : -1.0F;
            double normalOffsetX = 0.0D;
            double normalOffsetY = TILTED_NORMAL_Y * side * SIDE_SURFACE_OFFSET;
            double normalOffsetZ = TILTED_NORMAL_Z * side * SIDE_SURFACE_OFFSET;

            // 第二层：能量辉光
            poseStack.pushPose();
            poseStack.translate(normalOffsetX, normalOffsetY, normalOffsetZ);
            poseStack.mulPose(Axis.XP.rotationDegrees(VISUAL_TILT_X_DEGREES));
            poseStack.scale(GLOW_SCALE, GLOW_SCALE, 1.0F);
            KatanaGhostWaveMesh.renderPlane(poseStack, buffer.getBuffer(ADDITIVE_TYPE), fullBright,
                    (int) (GLOW_RED * 255.0F), (int) (GLOW_GREEN * 255.0F), (int) (GLOW_BLUE * 255.0F),
                    GLOW_ALPHA);
            poseStack.popPose();

            // 第三层：短距离尾迹（沿局部 +Y，即飞行反方向偏移）
            renderTrail(poseStack, buffer, fullBright, normalOffsetX, normalOffsetY, normalOffsetZ,
                    TRAIL_NEAR_OFFSET, TRAIL_NEAR_ALPHA, TRAIL_NEAR_SCALE);
            renderTrail(poseStack, buffer, fullBright, normalOffsetX, normalOffsetY, normalOffsetZ,
                    TRAIL_FAR_OFFSET, TRAIL_FAR_ALPHA, TRAIL_FAR_SCALE);
        }

        if (debugOutlines) {
            // 略微放大避免调试线框与实体表面共面被深度测试遮挡
            poseStack.pushPose();
            poseStack.scale(1.02F, 1.02F, 1.02F);
            KatanaGhostWaveMesh.renderDebugLines(poseStack, buffer.getBuffer(RenderType.lines()),
                    0, 255, 255, 0.9F);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void renderTrail(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                    double normalOffsetX, double normalOffsetY, double normalOffsetZ,
                                    float backOffset, float alpha, float scale) {
        poseStack.pushPose();
        poseStack.translate(normalOffsetX, backOffset + normalOffsetY, normalOffsetZ);
        poseStack.mulPose(Axis.XP.rotationDegrees(VISUAL_TILT_X_DEGREES));
        poseStack.scale(scale, scale, 1.0F);
        KatanaGhostWaveMesh.renderPlane(poseStack, buffer.getBuffer(ADDITIVE_TYPE), packedLight,
                (int) (TRAIL_RED * 255.0F), (int) (TRAIL_GREEN * 255.0F), (int) (TRAIL_BLUE * 255.0F),
                alpha);
        poseStack.popPose();
    }

    public static void setDebugOutlines(boolean enabled) {
        debugOutlines = enabled;
    }

    private static Matrix4f toMatrix(KatanaGhostWaveGeometry.Orientation o) {
        // 列主序：列 0 = right，列 1 = up，列 2 = forward，列为局部轴到世界轴的旋转
        return new Matrix4f(
                o.rx, o.ry, o.rz, 0.0F,
                o.ux, o.uy, o.uz, 0.0F,
                o.fx, o.fy, o.fz, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F);
    }
}
