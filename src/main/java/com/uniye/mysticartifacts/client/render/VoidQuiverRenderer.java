package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.item.impl.VoidQuiverItem;
import com.uniye.mysticartifacts.util.VoidQuiverLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID,
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VoidQuiverRenderer {
    private static final RenderType FIELD_RENDER_TYPE = RenderType.create(
            "mysticartifacts_void_quiver_field",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                            "void_quiver_translucent",
                            () -> {
                                RenderSystem.enableBlend();
                                RenderSystem.defaultBlendFunc();
                            },
                            () -> {
                                RenderSystem.disableBlend();
                                RenderSystem.defaultBlendFunc();
                            }))
                    .setCullState(new RenderStateShard.CullStateShard(false))
                    .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, true))
                    .createCompositeState(false));
    private static final float FIELD_RED = 0x87 / 255.0F;
    private static final float FIELD_GREEN = 0x50 / 255.0F;
    private static final float FIELD_BLUE = 0xCF / 255.0F;
    private static final float FIELD_ALPHA = 0.42F;

    private VoidQuiverRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;

        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick();
        double gameTime = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(FIELD_RENDER_TYPE);
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);

        for (AbstractClientPlayer player : level.players()) {
            if (!VoidQuiverItem.isWearing(player)) continue;
            double playerX = Mth.lerp(partialTick, player.xo, player.getX());
            double playerY = Mth.lerp(partialTick, player.yo, player.getY());
            double playerZ = Mth.lerp(partialTick, player.zo, player.getZ());
            VoidQuiverLogic.FieldRect[] fields = VoidQuiverLogic.fieldRects(
                    playerX,
                    playerY,
                    playerZ,
                    gameTime,
                    player.getId()
            );
            for (VoidQuiverLogic.FieldRect field : fields) {
                renderField(poseStack, consumer, field);
            }
        }

        poseStack.popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        buffers.endBatch(FIELD_RENDER_TYPE);
    }

    private static void renderField(PoseStack poseStack, VertexConsumer consumer,
                                    VoidQuiverLogic.FieldRect field) {
        double tangentX = field.tangentX() * field.halfWidth();
        double tangentZ = field.tangentZ() * field.halfWidth();
        double leftX = field.centerX() - tangentX;
        double leftZ = field.centerZ() - tangentZ;
        double rightX = field.centerX() + tangentX;
        double rightZ = field.centerZ() + tangentZ;
        double bottomY = field.centerY() - field.halfHeight();
        double topY = field.centerY() + field.halfHeight();

        PoseStack.Pose pose = poseStack.last();
        addVertex(consumer, pose, leftX, bottomY, leftZ);
        addVertex(consumer, pose, rightX, bottomY, rightZ);
        addVertex(consumer, pose, rightX, topY, rightZ);
        addVertex(consumer, pose, leftX, topY, leftZ);
    }

    private static void addVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                  double x, double y, double z) {
        Matrix4f matrix = pose.pose();
        consumer.vertex(matrix, (float) x, (float) y, (float) z)
                .color(FIELD_RED, FIELD_GREEN, FIELD_BLUE, FIELD_ALPHA)
                .endVertex();
    }
}
