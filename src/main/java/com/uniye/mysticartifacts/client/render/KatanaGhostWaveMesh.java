package com.uniye.mysticartifacts.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.uniye.mysticartifacts.entity.KatanaGhostWaveGeometry;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * 鬼刀血月剑气的预计算立体网格。
 *
 * <p>直接从 {@link KatanaGhostWaveGeometry} 的同一份月牙轮廓生成：
 * 实体刃身由正面、背面与窄侧面组成轻量立体网格（有实际厚度，侧面可见）；
 * 辉光/残影复用同一轮廓的单层平面网格，配合关闭剔除的加法混合，
 * 前后任一方向只绘制一次，避免双面叠加过曝。</p>
 *
 * <p>所有顶点数据在类加载时一次性构建，渲染循环中不创建几何集合。</p>
 */
public final class KatanaGhostWaveMesh {
    private static final int STRIDE = 8; // x,y,z,nx,ny,nz,u,v
    private static final int VERTICES_PER_QUAD = 6;
    private static final float HALF_THICKNESS = KatanaGhostWaveGeometry.HALF_THICKNESS;
    /** 侧面统一采样贴图暗红描边像素，避免逐段取色造成侧面“梯子”条纹。 */
    private static final float RIM_U = 0.50390625F; // 像素列 64 中心
    private static final float RIM_OUTER_V = 0.9453125F; // 像素行 60 中心（外沿暗红）
    private static final float RIM_INNER_V = 0.6171875F; // 像素行 39 中心（内沿暗红）

    private static final float[] BODY_VERTICES = buildBody();
    private static final int BODY_VERTEX_COUNT = BODY_VERTICES.length / STRIDE;
    private static final int PLANE_VERTEX_COUNT = KatanaGhostWaveGeometry.SEGMENTS * VERTICES_PER_QUAD;
    private static final float[] DEBUG_LINES = buildDebugLines();

    private KatanaGhostWaveMesh() {
    }

    /** 第一层：实体刃身（正面 + 背面 + 侧面），保留贴图原色，顶点颜色为白色。 */
    public static void renderBody(PoseStack poseStack, VertexConsumer consumer, int packedLight, float alpha) {
        emit(poseStack, consumer, BODY_VERTICES, 0, BODY_VERTEX_COUNT,
                packedLight, 255, 255, 255, alpha);
    }

    /** 第二/三层：单层月牙平面（辉光与短尾迹），配加法混合使用。 */
    public static void renderPlane(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                                   int red, int green, int blue, float alpha) {
        // 平面顶点位于 BODY_VERTICES 的最前部（正面面片）
        emit(poseStack, consumer, BODY_VERTICES, 0, PLANE_VERTEX_COUNT,
                packedLight, red, green, blue, alpha);
    }

    /** 调试用：逐段棱柱的 12 条棱线（局部坐标）。 */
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

    private static float[] buildBody() {
        Builder builder = new Builder(32 * 1024);
        int segments = KatanaGhostWaveGeometry.SEGMENTS;

        // 1) 正面面片（+Z），位于数组最前部，供 renderPlane 复用
        for (int s = 0; s < segments; s++) {
            addFrontQuad(builder, s, HALF_THICKNESS, 0.0F, 0.0F, 1.0F);
        }
        // 2) 背面面片（-Z），纹理镜像自然由背面观察得到
        for (int s = 0; s < segments; s++) {
            addBackQuad(builder, s);
        }
        // 3) 外侧（凸侧/下沿）窄边
        for (int s = 0; s < segments; s++) {
            addOuterRim(builder, s);
        }
        // 4) 内侧（凹侧/上沿）窄边
        for (int s = 0; s < segments; s++) {
            addInnerRim(builder, s);
        }
        // 5) 左右端盖
        addEndCap(builder, 0, -1.0F);
        addEndCap(builder, segments, 1.0F);

        return builder.toArray();
    }

    /** 平面网格（辉光/残影）位于 Z=0，顶点数与正面面片一致。 */
    private static void addFrontQuad(Builder builder, int segment, float z, float nx, float ny, float nz) {
        float x0 = KatanaGhostWaveGeometry.localX(segment);
        float x1 = KatanaGhostWaveGeometry.localX(segment + 1);
        float outer0 = KatanaGhostWaveGeometry.outerY(segment);
        float outer1 = KatanaGhostWaveGeometry.outerY(segment + 1);
        float inner0 = KatanaGhostWaveGeometry.innerY(segment);
        float inner1 = KatanaGhostWaveGeometry.innerY(segment + 1);
        float u0 = KatanaGhostWaveGeometry.textureU(segment);
        float u1 = KatanaGhostWaveGeometry.textureU(segment + 1);
        float vOuter0 = KatanaGhostWaveGeometry.outerTextureV(segment);
        float vOuter1 = KatanaGhostWaveGeometry.outerTextureV(segment + 1);
        float vInner0 = KatanaGhostWaveGeometry.innerTextureV(segment);
        float vInner1 = KatanaGhostWaveGeometry.innerTextureV(segment + 1);

        addQuad(builder,
                x0, outer0, z, u0, vOuter0,
                x1, outer1, z, u1, vOuter1,
                x1, inner1, z, u1, vInner1,
                x0, inner0, z, u0, vInner0,
                nx, ny, nz);
    }

    private static void addBackQuad(Builder builder, int segment) {
        float x0 = KatanaGhostWaveGeometry.localX(segment);
        float x1 = KatanaGhostWaveGeometry.localX(segment + 1);
        float outer0 = KatanaGhostWaveGeometry.outerY(segment);
        float outer1 = KatanaGhostWaveGeometry.outerY(segment + 1);
        float inner0 = KatanaGhostWaveGeometry.innerY(segment);
        float inner1 = KatanaGhostWaveGeometry.innerY(segment + 1);
        float u0 = KatanaGhostWaveGeometry.textureU(segment);
        float u1 = KatanaGhostWaveGeometry.textureU(segment + 1);
        float vOuter0 = KatanaGhostWaveGeometry.outerTextureV(segment);
        float vOuter1 = KatanaGhostWaveGeometry.outerTextureV(segment + 1);
        float vInner0 = KatanaGhostWaveGeometry.innerTextureV(segment);
        float vInner1 = KatanaGhostWaveGeometry.innerTextureV(segment + 1);

        addQuad(builder,
                x0, outer0, -HALF_THICKNESS, u0, vOuter0,
                x1, outer1, -HALF_THICKNESS, u1, vOuter1,
                x1, inner1, -HALF_THICKNESS, u1, vInner1,
                x0, inner0, -HALF_THICKNESS, u0, vInner0,
                0.0F, 0.0F, -1.0F);
    }

    private static void addOuterRim(Builder builder, int segment) {
        float x0 = KatanaGhostWaveGeometry.localX(segment);
        float x1 = KatanaGhostWaveGeometry.localX(segment + 1);
        float y0 = KatanaGhostWaveGeometry.outerY(segment);
        float y1 = KatanaGhostWaveGeometry.outerY(segment + 1);
        addQuad(builder,
                x0, y0, HALF_THICKNESS, RIM_U, RIM_OUTER_V,
                x1, y1, HALF_THICKNESS, RIM_U, RIM_OUTER_V,
                x1, y1, -HALF_THICKNESS, RIM_U, RIM_OUTER_V,
                x0, y0, -HALF_THICKNESS, RIM_U, RIM_OUTER_V,
                y1 - y0, -(x1 - x0), 0.0F);
    }

    private static void addInnerRim(Builder builder, int segment) {
        float x0 = KatanaGhostWaveGeometry.localX(segment);
        float x1 = KatanaGhostWaveGeometry.localX(segment + 1);
        float y0 = KatanaGhostWaveGeometry.innerY(segment);
        float y1 = KatanaGhostWaveGeometry.innerY(segment + 1);
        addQuad(builder,
                x0, y0, HALF_THICKNESS, RIM_U, RIM_INNER_V,
                x1, y1, HALF_THICKNESS, RIM_U, RIM_INNER_V,
                x1, y1, -HALF_THICKNESS, RIM_U, RIM_INNER_V,
                x0, y0, -HALF_THICKNESS, RIM_U, RIM_INNER_V,
                -(y1 - y0), x1 - x0, 0.0F);
    }

    private static void addEndCap(Builder builder, int station, float outwardX) {
        float x = KatanaGhostWaveGeometry.localX(station);
        float inner = KatanaGhostWaveGeometry.innerY(station);
        float outer = KatanaGhostWaveGeometry.outerY(station);
        float u = KatanaGhostWaveGeometry.textureU(station);
        float vInner = KatanaGhostWaveGeometry.innerTextureV(station);
        float vOuter = KatanaGhostWaveGeometry.outerTextureV(station);
        addQuad(builder,
                x, outer, HALF_THICKNESS, u, vOuter,
                x, inner, HALF_THICKNESS, u, vInner,
                x, inner, -HALF_THICKNESS, u, vInner,
                x, outer, -HALF_THICKNESS, u, vOuter,
                outwardX, 0.0F, 0.0F);
    }

    /**
     * 写入一个四边形（两个三角形），按期望法线方向确认绕序，保证实体刃身正面剔除正确。
     * 顶点法线使用该四边形的真实几何法线。
     */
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
            // 反转绕序：交换 p1 与 p3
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
        nz /= length;

        builder.vertex(x0, y0, z0, nx, ny, nz, u0, v0);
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
