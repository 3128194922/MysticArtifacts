package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.entity.FlagSpearEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** 投掷旗枪的 32×32 贴图由交叉的枪身和一面可摆动的旗帜组成。 */
public class FlagSpearEntityRenderer extends CustomOutlineRenderer<FlagSpearEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(MysticArtifacts.MODID, "textures/entity/flag_spear.png");
    private static final float PIXEL = 3.0F / 32.0F;

    public FlagSpearEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderContents(FlagSpearEntity entity, float entityYaw, float partialTicks,
                                  PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));

        poseStack.mulPose(Axis.XP.rotationDegrees(30.0F));
        poseStack.scale(PIXEL, PIXEL, PIXEL);

        VertexConsumer vertices = ItemRenderer.getFoilBuffer(buffer, RenderType.entityCutoutNoCull(TEXTURE),
                false, entity.getItem().hasFoil());
        PoseStack.Pose pose = poseStack.last();
        shaft(pose, vertices, packedLight);

        // 每段共用上一段的边，旗根与枪杆相接，向燕尾逐渐加大摆幅。
        float time = (entity.tickCount + partialTicks) * 0.18F;
        float previousZ = 0.0F;
        for (int u = 11; u < 29; u += 3) {
            float distance = u + 3 - 11;
            float z = Mth.sin(time - distance * 0.32F) * distance * 0.09F;
            strip(pose, vertices, packedLight, u, u + 3, 8, 20, previousZ, z);
            previousZ = z;
        }

        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        shaft(poseStack.last(), vertices, packedLight);
        poseStack.popPose();
    }

    private static void shaft(PoseStack.Pose pose, VertexConsumer vertices, int light) {
        strip(pose, vertices, light, 6, 13, 0, 8, 0, 0);
        strip(pose, vertices, light, 8, 11, 8, 32, 0, 0);
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer vertices, int light,
                              int left, int right, int top, int bottom, float leftZ, float rightZ) {
        vertex(pose, vertices, light, left, top, leftZ);
        vertex(pose, vertices, light, left, bottom, leftZ);
        vertex(pose, vertices, light, right, bottom, rightZ);
        vertex(pose, vertices, light, right, top, rightZ);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vertices, int light, int u, int v, float z) {
        // 贴图枪杆中心为 u=9.5。箭的本地前方是 +X，碰撞点留在枪尖内一像素。
        vertices.vertex(pose.pose(), 1.0F - v, 9.5F - u, z)
                .color(255, 255, 255, 255).uv(u / 32.0F, v / 32.0F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(), 0.0F, 0.0F, 1.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(FlagSpearEntity entity) {
        return TEXTURE;
    }
}
