package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uniye.mysticartifacts.entity.KatanaGhostWaveGeometry;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * 鬼刀血月剑气网格：单层零厚度平面月牙（双面由关闭剔除的 RenderType 处理，只画一次），
 * 外加沿凸刃轮廓的极细发光刃线作为轴向观察的可见性补偿；另保留分段碰撞调试线。
 */
public final class KatanaGhostWaveMesh {
    private static final int STRIDE = 8;
    private static final int VERTICES_PER_QUAD = 6;
    private static final float[] PLANE_VERTICES = buildPlane();
    private static final int PLANE_VERTEX_COUNT = PLANE_VERTICES.length / STRIDE;
    private static final float[] EDGE_VERTICES = buildEdgeLine();
    private static final int EDGE_VERTEX_COUNT = EDGE_VERTICES.length / STRIDE;
    private static final float[] DEBUG_LINES = buildDebugLines();

    private KatanaGhostWaveMesh() {
    }

    public static void renderBody(PoseStack poseStack, VertexConsumer consumer, int packedLight, float alpha) {
        emit(poseStack, consumer, PLANE_VERTICES, 0, PLANE_VERTEX_COUNT,
                packedLight, 255, 255, 255, alpha);
    }

    public static void renderPlane(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                                   int red, int green, int blue, float alpha) {
        emit(poseStack, consumer, PLANE_VERTICES, 0, PLANE_VERTEX_COUNT,
                packedLight, red, green, blue, alpha);
    }

    /** 沿凸刃轮廓的极细发光条（平面法线方向仅 ±VISUAL_EDGE_HALF_WIDTH）。 */
    public static void renderEdgeLine(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                                      int red, int green, int blue, float alpha) {
        emit(poseStack, consumer, EDGE_VERTICES, 0, EDGE_VERTEX_COUNT,
                packedLight, red, green, blue, alpha);
    }
    /** 调试用：逐段碰撞棱柱的 12 条棱线（局部坐标，非视觉几何）。 */
    public static void renderDebugLines(PoseStack poseStack, VertexConsumer consumer,
                                        int red, int green, int blue, float alpha) {
        PoseStack.Pose pose = poseStack.last();
        int packedAlpha = clampAlpha(alpha);
        for (int index = 0; index < DEBUG_LINES.length; index += 3) {
            consumer.vertex(pose.pose(), DEBUG_LINES[index], DEBUG_LINES[index + 1], DEBUG_LINES[index + 2])
                    .color(red, green, blue, packedAlpha)
                    .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                    .endVertex();
        }
    }

    private static void emit(PoseStack poseStack, VertexConsumer consumer, float[] data,
                             int startVertex, int vertexCount, int packedLight,
                             int red, int green, int blue, float alpha) {
        if (alpha <= 0.0F) {
            return;
        }
        PoseStack.Pose pose = poseStack.last();
        int packedAlpha = clampAlpha(alpha);
        int start = startVertex * STRIDE;
        int end = start + vertexCount * STRIDE;
        for (int index = start; index < end; index += STRIDE) {
            consumer.vertex(pose.pose(), data[index], data[index + 1], data[index + 2])
                    .color(red, green, blue, packedAlpha)
                    .uv(data[index + 6], data[index + 7])
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(packedLight)
                    .normal(pose.normal(), data[index + 3], data[index + 4], data[index + 5])
                    .endVertex();
        }
    }

    private static int clampAlpha(float alpha) {
        int packed = (int) (alpha * 255.0F);
        return Math.max(0, Math.min(255, packed));
    }
    private static float[] buildPlane() {
        Builder builder = new Builder(16 * 1024);
        int segments = KatanaGhostWaveGeometry.SEGMENTS;
        for (int s = 0; s < segments; s++) {
            float x0 = KatanaGhostWaveGeometry.localX(s);
            float x1 = KatanaGhostWaveGeometry.localX(s + 1);
            float outer0 = KatanaGhostWaveGeometry.outerY(s);
            float outer1 = KatanaGhostWaveGeometry.outerY(s + 1);
            float inner0 = KatanaGhostWaveGeometry.innerY(s);
            float inner1 = KatanaGhostWaveGeometry.innerY(s + 1);
            float u0 = KatanaGhostWaveGeometry.textureU(s);
            float u1 = KatanaGhostWaveGeometry.textureU(s + 1);
            float vOuter0 = KatanaGhostWaveGeometry.outerTextureV(s);
            float vOuter1 = KatanaGhostWaveGeometry.outerTextureV(s + 1);
            float vInner0 = KatanaGhostWaveGeometry.innerTextureV(s);
            float vInner1 = KatanaGhostWaveGeometry.innerTextureV(s + 1);
            addQuad(builder,
                    x0, outer0, 0.0F, u0, vOuter0,
                    x1, outer1, 0.0F, u1, vOuter1,
                    x1, inner1, 0.0F, u1, vInner1,
                    x0, inner0, 0.0F, u0, vInner0,
                    0.0F, 0.0F, 1.0F);
        }
        return builder.toArray();
    }
    private static float[] buildEdgeLine() {
        Builder builder = new Builder(4 * 1024);
        int segments = KatanaGhostWaveGeometry.SEGMENTS;
        float w = KatanaGhostWaveGeometry.VISUAL_EDGE_HALF_WIDTH;
        for (int s = 0; s < segments; s++) {
            float x0 = KatanaGhostWaveGeometry.localX(s);
            float x1 = KatanaGhostWaveGeometry.localX(s + 1);
            float y0 = KatanaGhostWaveGeometry.outerY(s);
            float y1 = KatanaGhostWaveGeometry.outerY(s + 1);
            float u0 = KatanaGhostWaveGeometry.textureU(s);
            float u1 = KatanaGhostWaveGeometry.textureU(s + 1);
            float v0 = (KatanaGhostWaveGeometry.innerTextureV(s)
                    + KatanaGhostWaveGeometry.outerTextureV(s)) * 0.5F;
            float v1 = (KatanaGhostWaveGeometry.innerTextureV(s + 1)
                    + KatanaGhostWaveGeometry.outerTextureV(s + 1)) * 0.5F;
            addQuad(builder,
                    x0, y0, -w, u0, v0,
                    x1, y1, -w, u1, v1,
                    x1, y1, w, u1, v1,
                    x0, y0, w, u0, v0,
                    0.0F, 0.0F, 1.0F);
        }
        return builder.toArray();
    }
    private static void addQuad(Builder builder,
                                float x0, float y0, float z0, float u0, float v0,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                float expectedX, float expectedY, float expectedZ) {
        float ex1 = x1 - x0;
        float ey1 = y1 - y0;
        float ez1 = z1 - z0;
        float ex2 = x2 - x0;
        float ey2 = y2 - y0;
        float ez2 = z2 - z0;
        float nx = ey1 * ez2 - ez1 * ey2;
        float ny = ez1 * ex2 - ex1 * ez2;
        float nz = ex1 * ey2 - ey1 * ex2;
        if (nx * expectedX + ny * expectedY + nz * expectedZ < 0.0F) {
            float tx = x1; x1 = x3; x3 = tx;
            float ty = y1; y1 = y3; y3 = ty;
            float tz = z1; z1 = z3; z3 = tz;
            float tu = u1; u1 = u3; u3 = tu;
            float tv = v1; v1 = v3; v3 = tv;
            ex1 = x1 - x0; ey1 = y1 - y0; ez1 = z1 - z0;
            ex2 = x2 - x0; ey2 = y2 - y0; ez2 = z2 - z0;
            nx = ey1 * ez2 - ez1 * ey2;
            ny = ez1 * ex2 - ex1 * ez2;
            nz = ex1 * ey2 - ey1 * ex2;
        }
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-8F) {
            return;
        }
        nx /= length;
        ny /= length;
        nz /= length;        builder.vertex(x0, y0, z0, nx, ny, nz, u0, v0);
        builder.vertex(x1, y1, z1, nx, ny, nz, u1, v1);
        builder.vertex(x2, y2, z2, nx, ny, nz, u2, v2);
        builder.vertex(x0, y0, z0, nx, ny, nz, u0, v0);
        builder.vertex(x2, y2, z2, nx, ny, nz, u2, v2);
        builder.vertex(x3, y3, z3, nx, ny, nz, u3, v3);
    }

    private static float[] buildDebugLines() {
        int segments = KatanaGhostWaveGeometry.SEGMENTS;
        int edgesPerSegment = 12;
        float[] lines = new float[segments * edgesPerSegment * 2 * 3];
        int cursor = 0;
        int[][] edges = {
                {0, 1}, {1, 2}, {2, 3}, {3, 0},
                {4, 5}, {5, 6}, {6, 7}, {7, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int segment = 0; segment < segments; segment++) {
            for (int[] edge : edges) {
                for (int endpoint = 0; endpoint < 2; endpoint++) {
                    int vertex = edge[endpoint];
                    for (int axis = 0; axis < 3; axis++) {
                        lines[cursor++] = KatanaGhostWaveGeometry.segmentVertex(segment, vertex, axis);
                    }
                }
            }
        }
        return lines;
    }
    private static final class Builder {
        private float[] data;
        private int size;

        Builder(int initialCapacity) {
            this.data = new float[initialCapacity];
        }

        void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v) {
            if (this.size + STRIDE > this.data.length) {
                float[] grown = new float[this.data.length * 2];
                System.arraycopy(this.data, 0, grown, 0, this.size);
                this.data = grown;
            }
            int base = this.size;
            this.data[base] = x;
            this.data[base + 1] = y;
            this.data[base + 2] = z;
            this.data[base + 3] = nx;
            this.data[base + 4] = ny;
            this.data[base + 5] = nz;
            this.data[base + 6] = u;
            this.data[base + 7] = v;
            this.size += STRIDE;
        }

        float[] toArray() {
            float[] result = new float[this.size];
            System.arraycopy(this.data, 0, result, 0, this.size);
            return result;
        }
    }
}