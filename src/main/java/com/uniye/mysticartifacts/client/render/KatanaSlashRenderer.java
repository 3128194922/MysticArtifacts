package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.uniye.mysticartifacts.entity.KatanaSlashEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * 武士刀刀光实体渲染入口：居合冲刺刀光（{@link KatanaSlashEntity#STYLE_DASH}）
 * 与鬼刀剑气（{@link KatanaSlashEntity#STYLE_GHOST}）统一交由
 * {@link KatanaGhostWaveRenderer} 渲染鬼刀月牙视觉。
 */
public class KatanaSlashRenderer extends EntityRenderer<KatanaSlashEntity> {
    public KatanaSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(KatanaSlashEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        KatanaGhostWaveRenderer.render(entity, partialTicks, poseStack, buffer);
    }

    @Override
    public ResourceLocation getTextureLocation(KatanaSlashEntity entity) {
        return KatanaGhostWaveRenderer.TEXTURE;
    }
}
