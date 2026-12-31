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

        FlagSpearClientState.SwingFx fx = FlagSpearClientState.activePlayerSwing(partialTick);
        if (fx != null && fx.stage() != null) {
            Stage stage = fx.stage();
            float age = fx.ageTicks(player.level().getGameTime(), partialTick);
            float windup = FlagSpearSwingTimeline.windupProgress(stage, age);
            float swing = FlagSpearSwingTimeline.swingProgress(stage, age);
            float recovery = FlagSpearSwingTimeline.recoveryProgress(stage, age);
            float settle = 1.0F - recovery;

            // 起势：重心下沉，武器拉向腰后/肩侧
            poseStack.translate(-side * 0.10F * windup, -0.07F * windup, 0.12F * windup);
            float yawOffset = FlagSpearSwingTimeline.yawOffset(stage, swing) * 0.52F;
            float pitchOffset = FlagSpearSwingTimeline.pitchOffset(stage, swing, 0.0F) * 0.40F;
            // 收势向斜后方回带
            float back = recovery * 1.0F;
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (yawOffset + windup * 22.0F - back * 18.0F)));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitchOffset + windup * 14.0F - back * 10.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * (windup * 18.0F + swing * -8.0F + back * 10.0F)));
            poseStack.translate(0.0F, settle * 0.0F - recovery * 0.03F, settle * 0.0F - recovery * 0.05F);
        } else {
            // 无充能普通攻击：仅轻微惯性摆动，不产生与充能攻击同强度的表现
            float s = (float) Math.sin(Math.sqrt(Math.max(0.0F, swingProcess)) * (float) Math.PI);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * s * 14.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(s * 10.0F));
            poseStack.translate(0.0F, -s * 0.04F, s * 0.05F);
        }

        // 静止呼吸
        float breathe = (float) Math.sin((player.level().getGameTime() + partialTick) * 0.08D) * 0.004F;
        poseStack.translate(0.0F, breathe, 0.0F);
        return true;
    }
}
