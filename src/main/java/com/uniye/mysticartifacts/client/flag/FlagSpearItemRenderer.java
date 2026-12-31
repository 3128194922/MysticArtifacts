package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothParams;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothState;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.item.impl.FlagSpearItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 旗枪物品渲染器（BlockEntityWithoutLevelRenderer）：
 * GUI 仍由原版 separate_transforms 的像素图标模型绘制；非 GUI 视角（第一/第三人称、掉落物、展示框）
 * 使用共享的 {@link FlagSpearModel} 立体模型与实时动态旗布。
 * 只负责客户端视觉，不参与任何服务端判定。
 */
public final class FlagSpearItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final long STACK_SEED = 0x51A6F1A6L;
    private static FlagSpearItemRenderer instance;
    private static float smoothedCharge = 0.0F;

    public FlagSpearItemRenderer() {
        super(null, null);
    }

    public static FlagSpearItemRenderer instance() {
        if (instance == null) {
            instance = new FlagSpearItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int combinedLight, int combinedOverlay) {
        if (!(stack.getItem() instanceof FlagSpearItem)) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        float partialTick = minecraft.getFrameTime();
        double gameTime = level == null ? 0.0D : level.getGameTime() + partialTick;
        double time = gameTime / 20.0D;

        float targetCharge = FlagSpearItem.getCharge(stack) / (float) FlagSpearItem.MAX_CHARGE;
        smoothedCharge += (targetCharge - smoothedCharge) * 0.22F;
        if (smoothedCharge < 0.005F) smoothedCharge = 0.0F;
        float charge = smoothedCharge;

        ClothState clothState = ClothState.IDLE;
        float intensity = 1.0F;
        float motion = 0.0F;
        float energy = 0.0F;
        float poleTurn = 0.0F;
        int gridLevel = displayContext == ItemDisplayContext.GROUND || displayContext == ItemDisplayContext.FIXED
                || displayContext == ItemDisplayContext.HEAD ? 2 : 1;

        LocalPlayer player = minecraft.player;
        if (displayContext.firstPerson() && player != null) {
            gridLevel = 0;
            boolean mainHand = (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                    == (player.getMainArm() == HumanoidArm.RIGHT);
            FlagSpearClientState.SwingFx fx = mainHand ? FlagSpearClientState.activePlayerSwing(partialTick) : null;
            if (fx != null && fx.stage() != null && level != null) {
                Stage stage = fx.stage();
                float age = fx.ageTicks(level.getGameTime(), partialTick);
                // 只绕旗杆自身旋转，避开镜头近裁面，握点和模型尺寸不动。
                float side = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ? 1.0F : -1.0F;
                poleTurn = side * 62.0F * FlagSpearSwingTimeline.handWeight(stage, age);
                energy = FlagSpearSwingTimeline.windupPull(stage, age);
                clothState = clothStateFor(stage, age);
                intensity = clothState == ClothState.FINISHER ? 1.35F : 1.1F;
            } else {
                float speed = horizontalSpeed(player);
                if (speed > 0.06F) {
                    clothState = ClothState.MOVING;
                    motion = Math.min(1.0F, speed / 0.22F);
                }
            }
        } else if (player != null && (displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND)) {
            float speed = horizontalSpeed(player);
            if (speed > 0.06F) {
                clothState = ClothState.MOVING;
                motion = Math.min(1.0F, speed / 0.22F);
            }
        }

        ClothParams params = FlagSpearClothMath.paramsFor(clothState, intensity, motion,
                FlagSpearClothMath.seedPhase(STACK_SEED));
        FlagSpearModel.RenderState state = new FlagSpearModel.RenderState(
                params, time, charge, energy, gridLevel, time,
                FlagSpearClothMath.seedPhase(STACK_SEED ^ 0x5DEECE66DL), 0.0F);

        poseStack.pushPose();
        // ItemRenderer 已在显示变换之后执行 translate(-0.5,-0.5,-0.5)，此处加回 0.5 让模型原点落在手部；
        // 共享模型为 2.8 格世界尺寸，物品空间缩放并沿 Y 居中
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.translate(0.0D, -0.58D, 0.0D);
        if (poleTurn != 0.0F) poseStack.mulPose(Axis.YP.rotationDegrees(poleTurn));
        poseStack.scale(0.42F, 0.42F, 0.42F);
        FlagSpearModel.render(poseStack, buffer, combinedLight, combinedOverlay, state);
        poseStack.popPose();
    }

    private static ClothState clothStateFor(Stage stage, float age) {
        if (age < stage.windupTicks()) return ClothState.WINDUP;
        if (age <= stage.actionTicks()) {
            return switch (stage) {
                case SWEEP_LEFT -> ClothState.SWEEP;
                case SWEEP_RIGHT -> ClothState.REVERSE;
                case RISING_SLASH -> ClothState.SWEEP;
                case FINISHER -> ClothState.FINISHER;
            };
        }
        return ClothState.RECOVERY;
    }

    private static float horizontalSpeed(LocalPlayer player) {
        Vec3 delta = player.getDeltaMovement();
        return (float) Math.sqrt(delta.x * delta.x + delta.z * delta.z);
    }
}
