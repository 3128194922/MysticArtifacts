package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.entity.KatanaSlashEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 武士刀刀光实体渲染入口：居合冲刺刀光沿用原有程序化半月弧；
 * 鬼刀剑气（{@link KatanaSlashEntity#STYLE_GHOST}）交由
 * {@link KatanaGhostWaveRenderer} 渲染独立血月剑气弹体。
 */
public class KatanaSlashRenderer extends EntityRenderer<KatanaSlashEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            MysticArtifacts.MODID, "textures/entity/katana_slash.png");
    private static final RenderType LUMINOUS = KatanaRenderTypes.luminous(TEXTURE);
    private static final float FORWARD_ALIGNMENT_DEGREES = 180.0F;
    private static final float DEFAULT_LIFETIME = 10.0F;

    public KatanaSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(KatanaSlashEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.getStyle() == KatanaSlashEntity.STYLE_GHOST) {
            KatanaGhostWaveRenderer.render(entity, partialTicks, poseStack, buffer);
            return;
        }

        float age = entity.tickCount + partialTicks;
        float progress = Mth.clamp(age / DEFAULT_LIFETIME, 0.0F, 1.0F);
        float baseAlpha = 1.0F;
        int segments = renderSegments(entity);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(
                -Mth.lerp(partialTicks, entity.yRotO, entity.getYRot()) - 90.0F
                        + FORWARD_ALIGNMENT_DEGREES));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTicks, entity.xRotO, entity.getXRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getRotationRoll()));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getRotationOffset() - 135.0F * progress));
        poseStack.scale(1.0F, 0.25F, 1.0F);
        poseStack.scale(entity.getBaseSize(), 1.0F, 1.0F);

        KatanaSlashMesh.renderBloodArcLayer(poseStack, buffer.getBuffer(LUMINOUS), packedLight,
                0xFF0000, baseAlpha, -0.46F - progress * 0.12F, 1.0F,
                1.0F, 1.0F, 1.0F, segments);
        poseStack.popPose();
    }

    private static int renderSegments(KatanaSlashEntity entity) {
        double distanceSqr = Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition().distanceToSqr(entity.position());
        return KatanaSlashRenderProfile.segmentsForDistanceSqr(distanceSqr);
    }

    @Override
    public ResourceLocation getTextureLocation(KatanaSlashEntity entity) {
        return entity.getStyle() == KatanaSlashEntity.STYLE_GHOST
                ? KatanaGhostWaveRenderer.TEXTURE
                : TEXTURE;
    }
}
