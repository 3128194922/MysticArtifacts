package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothParams;
import com.uniye.mysticartifacts.client.flag.FlagSpearClothMath.ClothState;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import com.uniye.mysticartifacts.entity.FlagSpearEntity;
import com.uniye.mysticartifacts.entity.FlagSpearPlantMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.AxisAngle4f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * 旗枪幻影实体渲染器（替换原版 ThrownItemRenderer）：
 * <ul>
 *   <li>飞行：枪尖沿速度方向，旗布沿飞行反方向拖曳；</li>
 *   <li>插地：使用同步的命中面法线/命中点/旗面朝向重建固定姿态（地面近似垂直向上、
 *       旗杆底部轻微插入地面，墙面平行旗面并离墙），支持追踪范围重进与区块/存档重载；</li>
 *   <li>插地挥舞：旗杆根部固定，上半部分按四段动作有限倾斜并回弹，旗布收拢后快速展开。</li>
 * </ul>
 */
public final class FlagSpearEntityRenderer extends EntityRenderer<FlagSpearEntity> {
    public FlagSpearEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FlagSpearEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Minecraft minecraft = Minecraft.getInstance();
        double gameTime = minecraft.level == null ? 0.0D : minecraft.level.getGameTime() + partialTick;
        double time = gameTime / 20.0D;
        boolean planted = entity.isPlanted();

        poseStack.pushPose();
        if (planted) {
            renderPlanted(entity, partialTick, poseStack, buffer, packedLight, gameTime, time);
        } else {
            renderFlying(entity, poseStack, buffer, packedLight, time);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private void renderFlying(FlagSpearEntity entity, PoseStack poseStack, MultiBufferSource buffer,
                              int packedLight, double time) {
        Vec3 motion = entity.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-6D) {
            motion = new Vec3(entity.getLookAngle().x, entity.getLookAngle().y, entity.getLookAngle().z);
        }
        if (motion.lengthSqr() < 1.0E-6D) {
            motion = new Vec3(0.0D, 0.0D, 1.0D);
        }
        Vec3 dir = motion.normalize();
        // 旋转局部 +Y 到速度方向
        double dot = Math.max(-1.0D, Math.min(1.0D, dir.y));
        double angle = Math.acos(dot);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) angle, (float) dir.z, 0.0F, (float) -dir.x)));
        // 模型中心（y=1.4）对齐实体位置
        poseStack.translate(0.0D, -1.4D, 0.0D);

        long seed = entity.getId() * 0x9E3779B97F4A7C15L;
        ClothParams params = FlagSpearClothMath.paramsFor(ClothState.FLYING, 1.0F, 0.0F,
                FlagSpearClothMath.seedPhase(seed));
        // 旗布向飞行反方向（局部 -Y）拖曳：绕 Z 旋转旗面约 -78°
        FlagSpearModel.RenderState state = new FlagSpearModel.RenderState(
                params, time, 0.0F, 0.0F, 1, time,
                FlagSpearClothMath.seedPhase(seed ^ 0x5DEECE66DL), -78.0F);
        FlagSpearModel.render(poseStack, buffer, packedLight, 0, state);
    }

    private void renderPlanted(FlagSpearEntity entity, float partialTick, PoseStack poseStack,
                               MultiBufferSource buffer, int packedLight, double gameTime, double time) {
        FlagSpearPlantMath.PlantPose plant = entity.getPlantPose();
        Vec3 hit = entity.getPlantHitPos();
        double ax = hit.x + plant.anchorOffsetX() - entity.getX();
        double ay = hit.y + plant.anchorOffsetY() - entity.getY();
        double az = hit.z + plant.anchorOffsetZ() - entity.getZ();
        poseStack.translate(ax, ay, az);
        // 局部基：列 0 = 旗面展开方向，列 1 = 旗杆轴，列 2 = 旗面法向
        poseStack.mulPoseMatrix(new Matrix4f(
                (float) plant.rightX(), (float) plant.rightY(), (float) plant.rightZ(), 0.0F,
                (float) plant.axisX(), (float) plant.axisY(), (float) plant.axisZ(), 0.0F,
                (float) plant.normalX(), (float) plant.normalY(), (float) plant.normalZ(), 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F));

        long seed = entity.getId() * 0x9E3779B97F4A7C15L;
        double phase = FlagSpearClothMath.seedPhase(seed);

        ClothState clothState = ClothState.PLANTED;
        float intensity = 1.0F;
        float energy = 0.0F;
        float charge = 0.0F;
        float leanDeg = 0.0F;
        float rollDeg = 0.0F;

        // 插地瞬间的旗杆短暂振动（约 5 tick）
        int plantTick = entity.getPlantTick();
        float sincePlant = plantTick > 0 ? (float) (gameTime - plantTick) : 999.0F;
        if (sincePlant >= 0.0F && sincePlant < 10.0F) {
            float decay = 1.0F - sincePlant / 10.0F;
            float shake = (float) Math.sin(sincePlant * 2.6F) * decay;
            leanDeg += shake * 3.2F;
            rollDeg += shake * 1.6F;
        }

        // 插地周期挥舞：按实体同步的阶段与起始刻驱动
        int stageId = entity.getAttackStage();
        Stage stage = FlagSpearSwingTimeline.stageById(stageId);
        if (stage != null) {
            float age = (float) (gameTime - entity.getAttackStart());
            if (age >= 0.0F && age <= stage.totalTicks()) {
                float windup = FlagSpearSwingTimeline.windupProgress(stage, age);
                float swing = FlagSpearSwingTimeline.swingProgress(stage, age);
                float recovery = FlagSpearSwingTimeline.recoveryProgress(stage, age);
                energy = FlagSpearSwingTimeline.windupPull(stage, age) * (entity.getAttackStage() > 0 ? 0.85F : 0.0F);
                charge = 0.20F + 0.12F * (float) Math.sin(swing * Math.PI);
                float scale = stage == Stage.FINISHER ? 1.35F : 1.0F;
                float leanTarget = (float) Math.sin(swing * Math.PI);
                // 第 1/4 段向一侧倾斜，第 2 段反向，第 3 段上挑前后倾
                float dir = switch (stage) {
                    case SWEEP_LEFT -> -1.0F;
                    case SWEEP_RIGHT -> 1.0F;
                    case RISING_SLASH -> 0.0F;
                    case FINISHER -> -0.6F;
                };
                leanDeg += (-windup * 7.0F + leanTarget * 11.0F * scale) * dir * (1.0F - recovery);
                rollDeg += (float) Math.sin(swing * Math.PI) * 4.0F * dir;
                if (age < stage.windupTicks()) {
                    clothState = ClothState.WINDUP;
                } else if (age <= stage.actionTicks()) {
                    clothState = switch (stage) {
                        case SWEEP_LEFT -> ClothState.SWEEP;
                        case SWEEP_RIGHT -> ClothState.REVERSE;
                        case RISING_SLASH -> ClothState.SWEEP;
                        case FINISHER -> ClothState.FINISHER;
                    };
                    intensity = stage == Stage.FINISHER ? 1.4F : 1.15F;
                } else {
                    clothState = ClothState.RECOVERY;
                }
                if (recovery > 0.0F) {
                    energy *= (1.0F - recovery);
                    charge *= (1.0F - recovery * 0.7F);
                }
            }
        }

        // 旗杆根部固定：倾斜围绕根部铰链发生（在平移之后、绘制之前）
        if (Math.abs(leanDeg) > 0.01F || Math.abs(rollDeg) > 0.01F) {
            poseStack.rotateAround(new Quaternionf(new AxisAngle4f((float) Math.toRadians(leanDeg), 0.0F, 0.0F, 1.0F)),
                    0.0F, 0.0F, 0.0F);
            poseStack.rotateAround(new Quaternionf(new AxisAngle4f((float) Math.toRadians(rollDeg), 1.0F, 0.0F, 0.0F)),
                    0.0F, 0.0F, 0.0F);
        }

        ClothParams params = FlagSpearClothMath.paramsFor(clothState, intensity, 0.0F, phase);
        FlagSpearModel.RenderState state = new FlagSpearModel.RenderState(
                params, time, charge, energy, 1, time,
                FlagSpearClothMath.seedPhase(seed ^ 0x5DEECE66DL), 0.0F);
        FlagSpearModel.render(poseStack, buffer, packedLight, 0, state);
    }

    @Override
    public ResourceLocation getTextureLocation(FlagSpearEntity entity) {
        return FlagSpearRenderTypes.TEX_POLE;
    }
}
