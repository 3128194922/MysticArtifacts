package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * 旗枪客户端扩展：安装自定义物品渲染器，并接管第一人称手部变换，
 * 用同一挥舞时间轴驱动明显的起势、挥出、回带，避免与原版攻击动画重复挥舞。
 */
public final class FlagSpearItemClient implements IClientItemExtensions {
    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return HumanoidModel.ArmPose.ITEM;
    }

    @Override
    public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
        return FlagSpearItemRenderer.instance();
    }

    /**
     * 第一人称手部变换：返回 true 后跳过原版物品手臂变换（含原版攻击挥舞），
     * 避免重复挥舞与双重变换；不影响其他物品。
     */
    @Override
    public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm,
                                           ItemStack itemInHand, float partialTick, float equipProcess,
                                           float swingProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // 相机空间基础持握位置（右手在右下，左手镜像）
        poseStack.translate(side * 0.60F, -0.50F + equipProcess * -0.6F, -0.70F);

        // 行进轻微起伏
        float walk = player.walkDist - player.walkDistO;
        float bob = (float) Math.sin((player.walkDist + walk * partialTick) * (float) Math.PI) * 0.012F;
        poseStack.translate(0.0F, -Math.abs(bob), 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -14.0F));

        // 充能攻击由主手触发，双持时副手保持原来的持握姿态。
        FlagSpearClientState.SwingFx fx = arm == player.getMainArm()
                ? FlagSpearClientState.activePlayerSwing(partialTick) : null;
        if (fx != null && fx.stage() != null) {
            Stage stage = fx.stage();
            float age = fx.ageTicks(player.level().getGameTime(), partialTick);
            float swing = FlagSpearSwingTimeline.swingProgress(stage, age);
            float weight = FlagSpearSwingTimeline.handWeight(stage, age);
            float cut = 4.0F * swing * (1.0F - swing);
            float sweep = FlagSpearSwingTimeline.yawOffset(stage, swing) / 78.0F;
            float rise = stage == Stage.RISING_SLASH ? (2.0F * swing - 1.0F) : 0.0F;
            float drive = stage == Stage.FINISHER ? 1.25F : 1.0F;
            // 握点沿屏幕下沿前送；旗布向持枪侧翻出，大幅横扫交给世界中的枪芒。
            poseStack.translate(side * weight * (0.015F + sweep * 0.11F - cut * 0.05F),
                    weight * (-0.10F - cut * 0.12F * drive + rise * 0.11F),
                    -weight * cut * 0.14F);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * weight * sweep * 9.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(weight * (rise * 9.0F - cut * 12.0F)));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-side * weight * (5.0F + cut * 12.0F * drive + sweep * 6.0F)));
        } else {
            // 无充能普通攻击：仅轻微惯性摆动，不产生与充能攻击同强度的表现
            float s = (float) Math.sin(Math.sqrt(Math.max(0.0F, swingProcess)) * (float) Math.PI);
            poseStack.translate(side * s * 0.03F, -s * 0.10F, -s * 0.05F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(-side * s * 8.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-s * 6.0F));
        }

        // 静止呼吸
        float breathe = (float) Math.sin((player.level().getGameTime() + partialTick) * 0.08D) * 0.004F;
        poseStack.translate(0.0F, breathe, 0.0F);
        return true;
    }
}
