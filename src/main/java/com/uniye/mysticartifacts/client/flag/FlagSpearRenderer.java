package com.uniye.mysticartifacts.client.flag;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uniye.mysticartifacts.MysticArtifacts;
import com.uniye.mysticartifacts.client.flag.FlagSpearClientState.SwingFx;
import com.uniye.mysticartifacts.client.flag.FlagSpearSwingTimeline.Stage;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * 旗枪攻击特效渲染器（原 FlagSpearRenderer 重写，移除旧球面轨迹）：
 * 所有层由同一挥舞时间轴与 seed 驱动，仅客户端生成、不参与服务端判定。
 * <ul>
 *   <li>Layer 2/3：赤红外缘（常规混合）、鎏金笔触（加法）、白热核心（加法，宽度减半）Ribbon Mesh；</li>
 *   <li>Layer 6：终结重击沿外弧 12 个独立符文（rune_atlas 4×4 图集）；</li>
 *   <li>Layer 7：尾部破碎碎片（fragment 2×2 图集）与 slash_noise 循环采样溶解层；</li>
 *   <li>Layer 8：地面赤色尘光（ground_wave）；枪尖爆闪（sparkle）。</li>
 * </ul>
 * 距离分级降低采样与层数；同时存在的挥舞数量由 {@link FlagSpearClientState} 有界限制。
 */
@Mod.EventBusSubscriber(modid = MysticArtifacts.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FlagSpearRenderer {
    private static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;
    private static final float[] WINDOW = new float[2];
    private static final double[] DIR_A = new double[4];
    private static final double[] DIR_B = new double[4];

    private FlagSpearRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;

        List<SwingFx> swings = FlagSpearClientState.snapshot(level);
        if (swings.isEmpty()) return;

        Camera camera = minecraft.gameRenderer.getMainCamera();
        Vec3 cameraPos = camera.getPosition();
        Vector3f camRight = new Vector3f(camera.getLeftVector()).negate();
        Vector3f camUp = new Vector3f(camera.getUpVector());
        float partialTick = event.getPartialTick();
        double now = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource buffer = minecraft.renderBuffers().bufferSource();

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        PoseStack.Pose pose = poseStack.last();

        boolean drewRed = false;
        boolean drewGold = false;
        boolean drewCore = false;
        boolean drewNoise = false;
        boolean drewRune = false;
        boolean drewSparkle = false;
        boolean drewFragment = false;
        boolean drewGround = false;

        for (SwingFx fx : swings) {
            double dx = fx.origin().x - cameraPos.x;
            double dy = fx.origin().y - cameraPos.y;
            double dz = fx.origin().z - cameraPos.z;
            double distSqr = dx * dx + dy * dy + dz * dz;
            if (distSqr > FlagSpearTrailProfile.CULL_DISTANCE_SQR) continue;

            double ageTicks = now - fx.startGameTime();
            Stage stage = fx.stage();
            if (stage == null) {
                if (fx.stageId() == 0 && ageTicks >= 0.0D && ageTicks <= fx.duration() + 4) {
                    drawPlantImpact(buffer, pose, fx, ageTicks, distSqr, camRight, camUp);
                    drewSparkle = true;
                    drewGround = true;
                    drewFragment = true;
                }
                continue;
            }
            float age = (float) ageTicks;
            if (!FlagSpearSwingTimeline.fxAlive(stage, age)) continue;
            boolean local = !fx.planted() && minecraft.options.getCameraType().isFirstPerson()
                    && camera.getEntity() == minecraft.player && minecraft.player != null
                    && fx.sourceEntityId() == minecraft.player.getId();
            Camera aimCamera = local ? camera : null;
            int samples = FlagSpearTrailProfile.samplesForDistance(distSqr);
            float distanceFade = distSqr > FlagSpearTrailProfile.MID_DISTANCE_SQR ? 0.6F : 1.0F;
            // quiet 表示没有额外的范围命中；单体挥击仍保留清晰的枪芒。
            float quiet = fx.quiet() ? (fx.charged() ? 0.86F : 0.5F) : 1.0F;
            float intensity = quiet * distanceFade * (fx.charged() ? 1.05F : 1.0F)
                    * (stage == Stage.FINISHER ? 1.12F : 1.0F) * (local ? 0.84F : 1.0F);
            float tailFade = age > stage.actionTicks() + FlagSpearSwingTimeline.FX_HOLD_TICKS
                    ? 1.0F - FlagSpearSwingTimeline.clamp01(
                    (age - stage.actionTicks() - FlagSpearSwingTimeline.FX_HOLD_TICKS)
                            / (float) FlagSpearSwingTimeline.FX_FADE_TICKS)
                    : 1.0F;
            if (tailFade <= 0.01F) continue;

            float ribbonLen = FlagSpearTrailProfile.ribbonLength(stage);
            FlagSpearSwingTimeline.ribbonWindow(stage, age, ribbonLen, WINDOW);
            float tail = WINDOW[0];
            float head = WINDOW[1];
            if (head - tail <= 0.01F) continue;

            float innerRatio = local ? 0.68F : FlagSpearTrailProfile.innerRadiusRatio(stage);

            // Layer 2：赤红外缘（常规透明混合）
            drawRibbon(buffer.getBuffer(FlagSpearRenderTypes.slashRed()), pose, fx, stage, tail, head, samples,
                    innerRatio, FlagSpearTrailProfile.OUTER_OVERSHOOT, 1.0F * intensity * tailFade,
                    1F, 1F, 1F, 1.0F, false, aimCamera);
            drewRed = true;

            // Layer 3：鎏金笔触（加法混合）
            drawRibbon(buffer.getBuffer(FlagSpearRenderTypes.slashGold()), pose, fx, stage, tail, head, samples,
                    innerRatio + 0.03F, FlagSpearTrailProfile.OUTER_OVERSHOOT * 0.99F,
                    0.95F * intensity * tailFade, 1F, 1F, 1F, 0.7F, false, aimCamera);
            drewGold = true;

            // Layer 4：白热核心（加法混合，宽度按 CORE_WIDTH_RATIO 取赤红层一半）
            float coreMargin = (1.0F - FlagSpearTrailProfile.CORE_WIDTH_RATIO) * 0.5F;
            drawRibbon(buffer.getBuffer(FlagSpearRenderTypes.slashCore()), pose, fx, stage, tail, head, samples,
                    innerRatio + (FlagSpearTrailProfile.OUTER_OVERSHOOT - innerRatio) * coreMargin,
                    FlagSpearTrailProfile.OUTER_OVERSHOOT
                            - (FlagSpearTrailProfile.OUTER_OVERSHOOT - innerRatio) * coreMargin,
                    0.95F * intensity * tailFade, 1F, 0.97F, 0.86F, 1.0F, false, aimCamera);
            drewCore = true;

            if (!local && distSqr <= FlagSpearTrailProfile.MID_DISTANCE_SQR) {
                // Layer 7a：尾部噪声溶解层（slash_noise 循环采样）
                drawRibbon(buffer.getBuffer(FlagSpearRenderTypes.slashNoise()), pose, fx, stage,
                        Math.max(0.0F, tail - 0.06F), Math.min(1.0F, tail + (head - tail) * 0.55F), 12,
                        innerRatio - 0.04F, FlagSpearTrailProfile.OUTER_OVERSHOOT * 1.03F,
                        0.42F * intensity * tailFade, 1F, 1F, 1F, 1.35F, true, null);
                drewNoise = true;

                // Layer 7b：破碎金属碎片
                if (distSqr <= FlagSpearTrailProfile.NEAR_DISTANCE_SQR) {
                    drawFragments(buffer.getBuffer(FlagSpearRenderTypes.fragment()), pose, fx, stage, age,
                            tail, head, innerRatio, intensity * tailFade, camRight, camUp);
                    drewFragment = true;
                }

                // Layer 6：终结重击外弧符文（8~14，按进度依次亮起）
                if (stage == Stage.FINISHER) {
                    drawRunes(buffer.getBuffer(FlagSpearRenderTypes.rune()), pose, fx, stage, age, head,
                            intensity * tailFade, camRight, camUp);
                    drewRune = true;
                }

                // 枪尖爆闪：第三段上挑峰值与终结重击峰值
                if (shouldSparkle(stage, age)) {
                    drawSparkle(buffer.getBuffer(FlagSpearRenderTypes.sparkle()), pose, fx, stage, age,
                            intensity * tailFade, camRight, camUp);
                    drewSparkle = true;
                }

                // Layer 8：低矮赤色地面尘光
                if (stage == Stage.FINISHER || fx.planted()) {
                    drawGroundWave(buffer.getBuffer(FlagSpearRenderTypes.groundWave()), pose, fx, stage, tail, head,
                            intensity * tailFade, distSqr);
                    drewGround = true;
                }
            }
        }

        poseStack.popPose();

        if (drewRed) buffer.endBatch(FlagSpearRenderTypes.slashRed());
        if (drewGold) buffer.endBatch(FlagSpearRenderTypes.slashGold());
        if (drewCore) buffer.endBatch(FlagSpearRenderTypes.slashCore());
        if (drewNoise) buffer.endBatch(FlagSpearRenderTypes.slashNoise());
        if (drewRune) buffer.endBatch(FlagSpearRenderTypes.rune());
        if (drewSparkle) buffer.endBatch(FlagSpearRenderTypes.sparkle());
        if (drewFragment) buffer.endBatch(FlagSpearRenderTypes.fragment());
        if (drewGround) buffer.endBatch(FlagSpearRenderTypes.groundWave());
    }

    // ---------------- 轨迹数学 ----------------

    /** 计算挥舞进度 t 时的武器指向与半径：out = {dx,dy,dz,radius}。 */
    private static void swingDir(SwingFx fx, Stage stage, float t, double[] out) {
        float yaw = fx.yaw() + FlagSpearSwingTimeline.yawOffset(stage, t);
        float basePitch = Math.max(-35.0F, Math.min(35.0F, fx.pitch())) * 0.25F;
        float pitch = FlagSpearSwingTimeline.pitchOffset(stage, t, fx.pitch()) + basePitch;
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);
        double cp = Math.cos(pr);
        out[0] = -Math.sin(yr) * cp;
        out[1] = -Math.sin(pr);
        out[2] = Math.cos(yr) * cp;
        out[3] = fx.range() * FlagSpearSwingTimeline.radiusScale(stage, t);
    }

    /** 生成一段弧形带状 Ribbon。 */
    private static void drawRibbon(VertexConsumer vc, PoseStack.Pose pose, SwingFx fx, Stage stage,
                                   float tail, float head, int samples,
                                   float innerRatio, float outerRatio, float alpha,
                                   float r, float g, float b, float uRepeat, boolean noisePattern, Camera aimCamera) {
        Matrix4f m = pose.pose();
        int n = Math.max(4, samples);
        float prevInnerX = 0, prevInnerY = 0, prevInnerZ = 0;
        float prevOuterX = 0, prevOuterY = 0, prevOuterZ = 0;
        float prevU = 0, prevV0 = 0, prevV1 = 0, prevAlpha = 0;
        boolean hasPrev = false;
        double[] d = DIR_A;
        for (int i = 0; i < n; i++) {
            float s = i / (float) (n - 1);
            float t = tail + (head - tail) * s;
            swingDir(fx, stage, t, d);
            // 弧线沿枪尖掠过，尾端收成一笔，前锋展开后迅速收尖。
            float taper = 0.86F + 0.14F * s;
            float width = Math.min(1.0F, Math.min(s * 1.65F, (1.0F - s) * 6.0F));
            float outerR = (float) d[3] * outerRatio * taper;
            float innerR = outerR - (float) d[3] * (outerRatio - innerRatio) * width;
            float ox = (float) fx.origin().x;
            float oy = (float) fx.origin().y;
            float oz = (float) fx.origin().z;
            float innerX = ox + (float) d[0] * innerR;
            float innerY = oy + (float) d[1] * innerR;
            float innerZ = oz + (float) d[2] * innerR;
            // 外缘略微上扬：让扇形弧面朝向施法者/后方镜头倾斜，第三人称也能看到完整宽度
            float lift = (aimCamera != null ? 0.58F : stage == Stage.FINISHER ? 1.25F : 0.85F) * width;
            float innerLift = -0.12F * width;
            float outerX = ox + (float) d[0] * outerR;
            float outerY = oy + (float) d[1] * outerR + lift;
            float outerZ = oz + (float) d[2] * outerR;
            innerY += innerLift;

            float u = s * uRepeat;
            float v0 = noisePattern ? (0.10F + (float) Math.sin(t * 17.0D + fx.seed() * 0.001D) * 0.06F) : 0.0F;
            float v1 = noisePattern ? 0.90F : 1.0F;
            float edge = noisePattern ? 1.0F
                    : Math.min(1.0F, Math.min(s / 0.16F, (1.0F - s) / 0.16F));
            float localAlpha = alpha * edge;
            if (aimCamera != null) {
                // 根据实际镜头、玩家移动和俯仰让开准星，不只在固定的挥舞进度降亮。
                Vec3 eye = aimCamera.getPosition();
                Vector3f look = aimCamera.getLookVector();
                double x = (innerX + outerX) * 0.5D - eye.x;
                double y = (innerY + outerY) * 0.5D - eye.y;
                double z = (innerZ + outerZ) * 0.5D - eye.z;
                double dot = x * look.x + y * look.y + z * look.z;
                localAlpha *= FlagSpearTrailProfile.aimVisibility(dot, x * x + y * y + z * z);
            }

            if (hasPrev) {
                // 从上一采样到当前采样构成一个四边形；u 映射：尾左→锋右
                vertex(vc, pose, m, prevInnerX, prevInnerY, prevInnerZ, prevU, prevV0, prevAlpha, r, g, b);
                vertex(vc, pose, m, prevOuterX, prevOuterY, prevOuterZ, prevU, prevV1, prevAlpha, r, g, b);
                vertex(vc, pose, m, outerX, outerY, outerZ, u, v1, localAlpha, r, g, b);
                vertex(vc, pose, m, innerX, innerY, innerZ, u, v0, localAlpha, r, g, b);
            }
            prevInnerX = innerX; prevInnerY = innerY; prevInnerZ = innerZ;
            prevOuterX = outerX; prevOuterY = outerY; prevOuterZ = outerZ;
            prevU = u; prevV0 = v0; prevV1 = v1;
            prevAlpha = localAlpha;
            hasPrev = true;
        }
    }

    // ---------------- 符文 ----------------

    private static void drawRunes(VertexConsumer vc, PoseStack.Pose pose, SwingFx fx, Stage stage, float age,
                                  float head, float intensity, Vector3f camRight, Vector3f camUp) {
        int count = FlagSpearTrailProfile.FINISHER_RUNES;
        double[] d = DIR_A;
        double now = Minecraft.getInstance().level == null ? 0.0D : Minecraft.getInstance().level.getGameTime();
        for (int i = 0; i < count; i++) {
            float ti = FlagSpearTrailProfile.RUNE_START_PROGRESS
                    + (1.0F - FlagSpearTrailProfile.RUNE_START_PROGRESS) * (i + 0.5F) / count;
            float progressAlong = (head - ti) / 0.16F;
            if (progressAlong <= 0.0F) continue;
            float visible = Math.min(1.0F, progressAlong);
            float fadeOut = 1.0F - FlagSpearSwingTimeline.clamp01((progressAlong - 0.7F) / 0.8F);
            if (fadeOut <= 0.02F || visible <= 0.02F) continue;
            swingDir(fx, stage, ti, d);
            float radius = (float) d[3] * (FlagSpearTrailProfile.OUTER_OVERSHOOT + 0.07F + progressAlong * 0.10F);
            float cx = (float) fx.origin().x + (float) d[0] * radius;
            float cy = (float) fx.origin().y + (float) d[1] * radius;
            float cz = (float) fx.origin().z + (float) d[2] * radius;
            float pop = 0.75F + 0.25F * (float) Math.sin(visible * Math.PI);
            float size = 0.24F * pop * (0.85F + 0.15F * (i % 3));
            float rotation = (float) (now * 0.12D) + i * 0.55F;
            int cell = i % 16;
            int col = cell % 4;
            int row = cell / 4;
            float u0 = (32 * col + 0.5F) / 128.0F;
            float u1 = (32 * col + 31.5F) / 128.0F;
            float v0 = (32 * row + 0.5F) / 128.0F;
            float v1 = (32 * row + 31.5F) / 128.0F;
            float alpha = Math.min(1.0F, visible * 1.4F) * fadeOut * intensity;
            billboard(vc, pose, cx, cy, cz, camRight, camUp, size, rotation, u0, v0, u1, v1,
                    1.0F, 0.86F, 0.45F, alpha);
        }
    }

    // ---------------- 碎片 ----------------

    private static void drawFragments(VertexConsumer vc, PoseStack.Pose pose, SwingFx fx, Stage stage, float age,
                                      float tail, float head, float innerRatio, float intensity,
                                      Vector3f camRight, Vector3f camUp) {
        int count = FlagSpearTrailProfile.FRAGMENT_COUNT;
        // 遵循客户端粒子设置
        Minecraft mc = Minecraft.getInstance();
        int option = mc.options.particles().get().getId();
        if (option == 2) {
            count = count / 2;
        } else if (option == 1) {
            count = (int) (count * 0.75F);
        }

        double[] d = DIR_A;
        float span = Math.max(0.02F, head - tail);
        for (int i = 0; i < count; i++) {
            float r1 = hash01(fx.seed(), i, 11L);
            float r2 = hash01(fx.seed(), i, 23L);
            float r3 = hash01(fx.seed(), i, 37L);
            float r4 = hash01(fx.seed(), i, 53L);
            // 位置落在 Ribbon 尾段到中后段，越靠尾越快消散
            float t = tail + span * (0.10F + 0.80F * r1);
            float agePast = (head - t) / Math.max(0.15F, span);
            float life = 1.0F - FlagSpearSwingTimeline.clamp01((agePast - 0.35F - r2 * 0.3F) / 0.65F);
            if (life <= 0.03F || t > head) continue;
            swingDir(fx, stage, t, d);
            float radius = (float) d[3] * (innerRatio * 0.8F + (1.15F - innerRatio * 0.8F) * (0.35F + 0.75F * r3));
            float drift = (agePast * 0.55F + r4 * 0.25F) * span;
            float cx = (float) fx.origin().x + (float) d[0] * (radius + drift);
            float cy = (float) fx.origin().y + (float) d[1] * (radius + drift) - 0.18F * agePast * agePast + 0.12F * r2;
            float cz = (float) fx.origin().z + (float) d[2] * (radius + drift);
            float size = (0.055F + 0.075F * r2) * (stage == Stage.FINISHER ? 1.25F : 1.0F);
            float rotation = (float) (age * (0.35D + r3 * 0.25D)) * (r4 > 0.5F ? 1F : -1F) + i;
            int cell = i & 3;
            int col = cell & 1;
            int row = cell >> 1;
            float u0 = (32 * col + 0.5F) / 64.0F;
            float u1 = (32 * col + 31.5F) / 64.0F;
            float v0 = (32 * row + 0.5F) / 64.0F;
            float v1 = (32 * row + 31.5F) / 64.0F;
            float alpha = Math.min(1.0F, life * 1.3F) * intensity;
            billboard(vc, pose, cx, cy, cz, camRight, camUp, size, rotation, u0, v0, u1, v1,
                    1.0F, 0.92F, 0.78F, alpha);
        }
    }

    // ---------------- 枪尖爆闪 ----------------

    private static boolean shouldSparkle(Stage stage, float age) {
        if (stage == Stage.RISING_SLASH) {
            float t = FlagSpearSwingTimeline.swingProgress(stage, age);
            return t > 0.62F && t < 0.98F;
        }
        if (stage == Stage.FINISHER) {
            float t = FlagSpearSwingTimeline.swingProgress(stage, age);
            return t > 0.48F && t < 0.92F;
        }
        return false;
    }

    private static void drawSparkle(VertexConsumer vc, PoseStack.Pose pose, SwingFx fx, Stage stage, float age,
                                    float intensity, Vector3f camRight, Vector3f camUp) {
        float t = FlagSpearSwingTimeline.swingProgress(stage, age);
        float peak = stage == Stage.RISING_SLASH ? 0.82F : 0.72F;
        float d = Math.abs(t - peak) / 0.24F;
        if (d >= 1.0F) return;
        float k = 1.0F - d;
        double[] dir = DIR_A;
        swingDir(fx, stage, t, dir);
        float radius = (float) dir[3] * FlagSpearTrailProfile.OUTER_OVERSHOOT;
        float cx = (float) fx.origin().x + (float) dir[0] * radius;
        float cy = (float) fx.origin().y + (float) dir[1] * radius;
        float cz = (float) fx.origin().z + (float) dir[2] * radius;
        float size = (0.28F + 0.42F * k) * (stage == Stage.FINISHER ? 1.3F : 1.0F);
        float rotation = age * 0.45F;
        float alpha = intensity * Math.min(1.0F, k * 1.6F);
        billboard(vc, pose, cx, cy, cz, camRight, camUp, size, rotation, 0F, 0F, 1F, 1F,
                1.0F, 0.96F, 0.82F, alpha);
    }

    // ---------------- 地面尘光 ----------------

    private static void drawGroundWave(VertexConsumer vc, PoseStack.Pose pose, SwingFx fx, Stage stage,
                                       float tail, float head, float intensity, double distSqr) {
        double[] d = DIR_A;
        // 估算地面高度：插地旗枪原点在旗面中上部；玩家原点在胸口
        float groundY = (float) (fx.origin().y - (fx.planted() ? 1.52D : 0.96D));
        float cx = (float) fx.origin().x;
        float cz = (float) fx.origin().z;
        int samples = distSqr <= FlagSpearTrailProfile.NEAR_DISTANCE_SQR ? 16 : 8;
        float height = stage == Stage.FINISHER ? 0.42F : 0.28F;
        float prevX = 0, prevZ = 0;
        boolean hasPrev = false;
        for (int i = 0; i < samples; i++) {
            float s = i / (float) (samples - 1);
            float t = tail + (head - tail) * s;
            swingDir(fx, stage, t, d);
            float radius = (float) d[3] * (0.80F + 0.26F * s);
            float x = cx + (float) d[0] * radius;
            float z = cz + (float) d[2] * radius;
            float edge = Math.min(1.0F, Math.min(s / 0.2F, (1.0F - s) / 0.2F));
            float alpha = 0.42F * intensity * edge;
            if (hasPrev) {
                float u0 = (i - 1) / (float) (samples - 1) * 2.0F;
                float u1 = i / (float) (samples - 1) * 2.0F;
                // 垂直低矮弧面：V=1 贴地，V=0 向上
                quad(vc, pose, prevX, groundY, prevZ, x, groundY, z, x, groundY + height, z, prevX, groundY + height, prevZ,
                        u0, 1F, u1, 1F, u1, 0F, u0, 0F, alpha, 1F, 1F, 1F);
            }
            prevX = x;
            prevZ = z;
            hasPrev = true;
        }
    }

    // ---------------- 插地冲击 ----------------

    private static void drawPlantImpact(MultiBufferSource.BufferSource buffer, PoseStack.Pose pose, SwingFx fx,
                                        double ageTicks, double distSqr, Vector3f camRight, Vector3f camUp) {
        float p = (float) Math.min(1.0D, ageTicks / (fx.duration() + 2.0D));
        float fade = 1.0F - p;
        float range = fx.range();
        float cx = (float) fx.origin().x;
        float cy = (float) fx.origin().y;
        float cz = (float) fx.origin().z;
        float groundY = (float) (fx.origin().y - 1.50D);
        // 地面扩散尘光（低矮环带）
        VertexConsumer ground = buffer.getBuffer(FlagSpearRenderTypes.groundWave());
        int segments = 20;
        float r0 = range * (0.30F + 0.55F * p);
        float r1 = range * (0.55F + 0.70F * p);
        float height = 0.30F * fade + 0.08F;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (Math.PI * 2.0D * i / segments);
            float a1 = (float) (Math.PI * 2.0D * (i + 1) / segments);
            float x0 = cx + (float) Math.cos(a0) * r0;
            float z0 = cz + (float) Math.sin(a0) * r0;
            float x1 = cx + (float) Math.cos(a1) * r0;
            float z1 = cz + (float) Math.sin(a1) * r0;
            float x2 = cx + (float) Math.cos(a1) * r1;
            float z2 = cz + (float) Math.sin(a1) * r1;
            float x3 = cx + (float) Math.cos(a0) * r1;
            float z3 = cz + (float) Math.sin(a0) * r1;
            float u0 = i / (float) segments * 3.0F;
            float u1 = (i + 1) / (float) segments * 3.0F;
            quad(ground, pose, x0, groundY, z0, x3, groundY, z3, x3, groundY + height, z3, x0, groundY + height, z0,
                    u0, 1F, u0 + 0.1F, 1F, u1 - 0.1F, 0F, u1, 0F, 0.55F * fade, 1F, 0.72F, 0.55F);
        }
        // 金色碎屑（fragment 图集）
        VertexConsumer frag = buffer.getBuffer(FlagSpearRenderTypes.fragment());
        for (int i = 0; i < 8; i++) {
            float h1 = hash01(fx.seed(), i, 71L);
            float h2 = hash01(fx.seed(), i, 91L);
            float ang = (float) (h1 * Math.PI * 2.0D);
            float dist = (0.25F + 0.9F * p) * (0.6F + 0.9F * h2);
            float fxX = cx + (float) Math.cos(ang) * dist;
            float fz = cz + (float) Math.sin(ang) * dist;
            float fy = groundY + 0.10F + 0.55F * h2 * p * (1.0F - p) + 0.08F;
            float size = 0.06F + 0.06F * h2;
            int cell = i & 3;
            float u0 = (32 * (cell & 1) + 0.5F) / 64.0F;
            float u1 = (32 * (cell & 1) + 31.5F) / 64.0F;
            float v0 = (32 * (cell >> 1) + 0.5F) / 64.0F;
            float v1 = (32 * (cell >> 1) + 31.5F) / 64.0F;
            billboard(frag, pose, fxX, fy, fz, camRight, camUp, size, i * 0.7F + p * 2.0F,
                    u0, v0, u1, v1, 1F, 0.85F, 0.5F, fade);
        }
        // 枪尖方向的白金闪光
        if (ageTicks <= 8.0D) {
            VertexConsumer sparkle = buffer.getBuffer(FlagSpearRenderTypes.sparkle());
            float k = 1.0F - (float) (ageTicks / 8.0D);
            billboard(sparkle, pose, cx, cy + 0.15F, cz, camRight, camUp, 0.55F * (0.4F + 0.6F * k),
                    (float) ageTicks * 0.3F, 0F, 0F, 1F, 1F, 1F, 0.95F, 0.8F, k);
        }
    }

    // ---------------- 基础绘制 ----------------

    private static void billboard(VertexConsumer vc, PoseStack.Pose pose, float cx, float cy, float cz,
                                  Vector3f right, Vector3f up, float size, float rotationRad,
                                  float u0, float v0, float u1, float v1,
                                  float r, float g, float b, float a) {
        float cos = (float) Math.cos(rotationRad);
        float sin = (float) Math.sin(rotationRad);
        float rx = (right.x() * cos + up.x() * sin) * size;
        float ry = (right.y() * cos + up.y() * sin) * size;
        float rz = (right.z() * cos + up.z() * sin) * size;
        float ux = (-right.x() * sin + up.x() * cos) * size;
        float uy = (-right.y() * sin + up.y() * cos) * size;
        float uz = (-right.z() * sin + up.z() * cos) * size;
        Matrix4f m = pose.pose();
        vertex(vc, pose, m, cx - rx - ux, cy - ry - uy, cz - rz - uz, u0, v1, a, r, g, b);
        vertex(vc, pose, m, cx + rx - ux, cy + ry - uy, cz + rz - uz, u1, v1, a, r, g, b);
        vertex(vc, pose, m, cx + rx + ux, cy + ry + uy, cz + rz + uz, u1, v0, a, r, g, b);
        vertex(vc, pose, m, cx - rx + ux, cy - ry + uy, cz - rz + uz, u0, v0, a, r, g, b);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float u1, float v1, float u2, float v2, float u3, float v3, float u4, float v4,
                             float a, float r, float g, float b) {
        Matrix4f m = pose.pose();
        vertex(vc, pose, m, x1, y1, z1, u1, v1, a, r, g, b);
        vertex(vc, pose, m, x2, y2, z2, u2, v2, a, r, g, b);
        vertex(vc, pose, m, x3, y3, z3, u3, v3, a, r, g, b);
        vertex(vc, pose, m, x4, y4, z4, u4, v4, a, r, g, b);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Matrix4f m,
                               float x, float y, float z, float u, float v, float a,
                               float r, float g, float b) {
        vc.vertex(m, x, y, z)
                .color(r, g, b, Math.max(0.0F, Math.min(1.0F, a)))
                .uv(u, v)
                .overlayCoords(0)
                .uv2(FULL_BRIGHT)
                .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    private static float hash01(long seed, int index, long salt) {
        long h = seed ^ (index * 0x9E3779B97F4A7C15L) ^ (salt * 0xBF58476D1CE4E5B9L);
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 40) / (float) (1L << 24);
    }

    /** 保留给探针/调试使用的批次刷新辅助（正常由渲染事件内部完成）。 */
    static RenderType[] renderTypesForDebug() {
        return new RenderType[]{
                FlagSpearRenderTypes.slashRed(), FlagSpearRenderTypes.slashGold(),
                FlagSpearRenderTypes.slashCore(), FlagSpearRenderTypes.slashNoise(),
                FlagSpearRenderTypes.rune(), FlagSpearRenderTypes.sparkle(),
                FlagSpearRenderTypes.fragment(), FlagSpearRenderTypes.groundWave()
        };
    }
}
