package com.uniye.mysticartifacts.client.spear;

import com.uniye.mysticartifacts.client.flag.FlagSpearClientState;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.item.impl.FlagSpearItem;
import com.uniye.mysticartifacts.item.impl.SpearItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 第三人称姿态：旗枪的充能挥击和普通长矛的蓄力举起。
 * 静止/挥击使用原版手臂动作；僵尸保留前伸手臂，由 zombie_holding 模型让矛沿手臂向前。
 */
public final class SpearThirdPersonPose {
    private SpearThirdPersonPose() {
    }

    public static void apply(HumanoidModel<?> model, LivingEntity entity) {
        if (!(entity instanceof Player)) return;

        ItemStack stack = entity.getMainHandItem();
        if (stack.getItem() instanceof FlagSpearItem) {
            if (!entity.isUsingItem()) applyFlagSwing(model, entity);
            return;
        }
        if (!(stack.getItem() instanceof SpearItem)) return;
        if (!entity.isUsingItem() || !(entity.getUseItem().getItem() instanceof SpearItem)) return;

        HumanoidArm arm = entity.getMainArm();
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        int sign = arm == HumanoidArm.RIGHT ? 1 : -1;

        // 与原版 THROW_SPEAR / 僵尸手臂一致的举起姿态，副手不受影响
        part.xRot = -Mth.HALF_PI + model.head.xRot;
        part.yRot = sign * (model.head.yRot - 0.1F);
        part.zRot = 0.0F;
    }

    private static void applyFlagSwing(HumanoidModel<?> model, LivingEntity entity) {
        long now = entity.level().getGameTime();
        float partial = Minecraft.getInstance().getFrameTime();
        var fx = FlagSpearClientState.playerSwing(entity.getId(), now, partial);
        if (fx == null) return;
        Stage stage = fx.stage();
        float age = fx.ageTicks(now, partial);
        float weight = FlagSpearSwingTimeline.handWeight(stage, age);
        if (weight <= 0.0F) return;
        float swing = FlagSpearSwingTimeline.swingProgress(stage, age);
        boolean right = entity.getMainArm() == HumanoidArm.RIGHT;
        ModelPart arm = right ? model.rightArm : model.leftArm;
        // 与枪芒共用进度；围绕肩关节挥动，保持握点与杆轴的夹角。
        float yaw = FlagSpearSwingTimeline.yawOffset(stage, swing) * Mth.DEG_TO_RAD;
        float pitch = FlagSpearSwingTimeline.pitchOffset(stage, swing, fx.pitch()) * Mth.DEG_TO_RAD;
        float roll = stage == Stage.FINISHER ? 0.95F : 0.62F;
        arm.xRot = Mth.lerp(weight, arm.xRot, -1.38F + pitch + model.head.xRot * 0.25F);
        arm.yRot = Mth.lerp(weight, arm.yRot, yaw * 0.86F);
        arm.zRot = Mth.lerp(weight, arm.zRot, right ? -roll : roll);
    }
}
