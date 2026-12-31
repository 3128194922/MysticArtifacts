package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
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

/** 鬼刀血月剑气渲染器：单层零厚度平面月牙 + 极细发光刃线，无固定视觉倾角、无平行残影。 */
public final class KatanaGhostWaveRenderer {
    public static final ResourceLocation TEXTURE = new ResourceLocation(
            MysticArtifacts.MODID, "textures/entity/katana_ghost_wave.png");
    private static final RenderType BODY_TYPE = KatanaRenderTypes.ghostBody(TEXTURE);
    private static final RenderType ADDITIVE_TYPE = KatanaRenderTypes.ghostAdditive(TEXTURE);    private static final float GLOW_SCALE = 1.06F;
    private static final float GLOW_ALPHA = 0.18F;
    private static final float GLOW_RED = 1.0F;
    private static final float GLOW_GREEN = 0.28F;
    private static final float GLOW_BLUE = 0.28F;

    private static final float EDGE_ALPHA = 0.62F;
    private static final float EDGE_RED = 1.0F;
    private static final float EDGE_GREEN = 0.55F;
    private static final float EDGE_BLUE = 0.50F;
    private static final float VISUAL_SURFACE_OFFSET = 0.003F;
    private static final double FAR_EFFECT_DISTANCE_SQR = 32.0D * 32.0D;
    private static volatile boolean debugOutlines = Boolean.getBoolean("mysticartifacts.debugGhostWave");

    private KatanaGhostWaveRenderer() {
    }
    public static void render(KatanaSlashEntity entity, float partialTicks,
                              PoseStack poseStack, MultiBufferSource buffer) {
        float alpha = entity.getFadeAlpha(partialTicks);
        if (alpha <= 0.001F) {
            return;
        }
        KatanaGhostWaveGeometry.Orientation orientation = entity.getWaveOrientation();
        poseStack.pushPose();
        poseStack.mulPoseMatrix(toMatrix(orientation));
        float baseSize = entity.getBaseSize();
        if (baseSize > 0.0F && baseSize != 1.0F) {
            poseStack.scale(baseSize, baseSize, 1.0F);
        }
        int fullBright = LightTexture.FULL_BRIGHT;
        KatanaGhostWaveMesh.renderBody(poseStack, buffer.getBuffer(BODY_TYPE), fullBright, alpha);
        KatanaGhostWaveMesh.renderEdgeLine(poseStack, buffer.getBuffer(ADDITIVE_TYPE), fullBright,
                (int) (EDGE_RED * 255.0F), (int) (EDGE_GREEN * 255.0F), (int) (EDGE_BLUE * 255.0F),
                EDGE_ALPHA * alpha);
        Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = cameraPos.x - entity.getX();
        double dy = cameraPos.y - entity.getY();
        double dz = cameraPos.z - entity.getZ();
        double distanceSqr = dx * dx + dy * dy + dz * dz;
        if (distanceSqr <= FAR_EFFECT_DISTANCE_SQR) {
            double normalX = orientation.fx;
            double normalY = orientation.fy;
            double normalZ = orientation.fz;
            double facing = dx * normalX + dy * normalY + dz * normalZ;
            double side = facing >= 0.0D ? 1.0D : -1.0D;
            poseStack.pushPose();
            poseStack.translate(0.0D, 0.0D, side * VISUAL_SURFACE_OFFSET);
            poseStack.scale(GLOW_SCALE, GLOW_SCALE, 1.0F);
            KatanaGhostWaveMesh.renderPlane(poseStack, buffer.getBuffer(ADDITIVE_TYPE), fullBright,
                    (int) (GLOW_RED * 255.0F), (int) (GLOW_GREEN * 255.0F), (int) (GLOW_BLUE * 255.0F),
                    GLOW_ALPHA * alpha);
            poseStack.popPose();
        }
        if (debugOutlines) {
            poseStack.pushPose();
            poseStack.scale(1.02F, 1.02F, 1.02F);
            KatanaGhostWaveMesh.renderDebugLines(poseStack, buffer.getBuffer(RenderType.lines()),
                    0, 255, 255, 0.9F * alpha);
            poseStack.popPose();
        }
        poseStack.popPose();
    }
    public static void setDebugOutlines(boolean enabled) {
        debugOutlines = enabled;
    }

    private static Matrix4f toMatrix(KatanaGhostWaveGeometry.Orientation o) {
        return new Matrix4f(
                o.rx, o.ry, o.rz, 0.0F,
                o.ux, o.uy, o.uz, 0.0F,
                o.fx, o.fy, o.fz, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F);
    }
}