package com.uniye.mysticartifacts.entity;

import java.util.List;

/**
 * 妖刀鬼刀剑气的纯数学几何：月牙轮廓、姿态基、滚转与分段扫掠碰撞（SAT）。
 *
 * <p>该类位于 common 侧，不引用任何客户端类；服务端伤害/方块判定与客户端渲染
 * 共用同一份轮廓与尺寸常量，避免两套参数漂移。</p>
 *
 * <p>轮廓来源：{@code assets/mysticartifacts/textures/entity/katana_ghost_wave.png}
 * （128×64，二进制 Alpha）的 Alpha 蒙版离线提取。沿刀身水平方向等分为
 * {@value #SEGMENTS} 段、{@value #SEGMENTS} + 1 个站点，每个站点记录贴图空间
 * {@code u}（向右）与上下边界的 {@code v}（向下）。与 128×64 原图逐列对比，
 * 最大轮廓误差约 1.77 像素 ≈ 0.044 格（要求 ≤ 0.1 格）。</p>
 */
public final class KatanaGhostWaveGeometry {
    /** 剑气整体宽度（画布横向，对应贴图 U 轴）。 */
    public static final float WIDTH = 3.2F;
    /** 剑气整体高度（画布纵向，对应贴图 V 轴）。 */
    public static final float HEIGHT = 1.6F;
    /** 有效碰撞厚度（沿 forward 方向），仅用于服务端伤害/方块判定，与视觉平面厚度分离。 */
    public static final float THICKNESS = 0.32F;
    /** 视觉厚度：0，渲染只生成单层平面月牙。 */
    public static final float VISUAL_THICKNESS = 0.0F;
    /** 轴向视角可见性补偿刃线的半厚度（沿平面法线 ±0.01 格，总宽 0.02 格）。 */
    public static final float VISUAL_EDGE_HALF_WIDTH = 0.01F;
    /** 月牙沿水平方向的分段数（16~24 区间内取 24）。 */
    public static final int SEGMENTS = 24;
    public static final float HALF_WIDTH = WIDTH * 0.5F;
    public static final float HALF_HEIGHT = HEIGHT * 0.5F;
    public static final float HALF_THICKNESS = THICKNESS * 0.5F;
    /**
     * 方块阻挡核心半径：只用月牙中心偏前的小球体判定是否撞到墙/障碍。
     * 月牙整体宽 3.2 格且随飞行方向倾斜，翼缘在俯射/贴地/低顶棚场景会先擦到方块；
     * 若整道月牙碰到任意方块就停止，剑气会刚生成即消散。核心判定允许翼缘视觉擦过地面/天花板，
     * 但前方被核心撞到的墙体/障碍仍会终止剑气（伤害仍使用完整月牙体积）。
     */
    public static final float CORE_RADIUS = 0.22F;
    /** 核心球心沿飞行方向相对月牙中心的偏移，贴近月牙凸刃以保持撞墙位置直观。 */
    public static final float CORE_FORWARD_OFFSET = 0.45F;

    private static final float SAT_EPSILON = 1.0E-4F;

    /** 25 个站点的贴图 U 坐标（覆盖不透明列 3..124，左右对称）。 */
    public static final float[] STATION_U = {
            0.023438F, 0.063151F, 0.102865F, 0.142578F, 0.182292F,
            0.222005F, 0.261719F, 0.301432F, 0.341146F, 0.380859F,
            0.420573F, 0.460286F, 0.500000F, 0.539714F, 0.579427F,
            0.619141F, 0.658854F, 0.698568F, 0.738281F, 0.777995F,
            0.817708F, 0.857422F, 0.897135F, 0.936849F, 0.976562F
    };

    /** 上边界（凹侧 / 月牙内部凹陷的透明侧），贴图 V 坐标。 */
    public static final float[] INNER_V = {
            0.062500F, 0.187500F, 0.281250F, 0.359375F, 0.421875F,
            0.468750F, 0.515625F, 0.546875F, 0.562500F, 0.593750F,
            0.593750F, 0.609375F, 0.609375F, 0.609375F, 0.593750F,
            0.593750F, 0.562500F, 0.546875F, 0.515625F, 0.468750F,
            0.421875F, 0.359375F, 0.281250F, 0.187500F, 0.062500F
    };

    /** 下边界（凸侧 / 月牙外沿），贴图 V 坐标。 */
    public static final float[] OUTER_V = {
            0.125000F, 0.406250F, 0.562500F, 0.671875F, 0.750000F,
            0.812500F, 0.859375F, 0.890625F, 0.906250F, 0.937500F,
            0.937500F, 0.953125F, 0.953125F, 0.953125F, 0.937500F,
            0.937500F, 0.906250F, 0.890625F, 0.859375F, 0.812500F,
            0.750000F, 0.671875F, 0.562500F, 0.406250F, 0.125000F
    };

    private static final float[] LOCAL_X = new float[SEGMENTS + 1];
    private static final float[] INNER_Y = new float[SEGMENTS + 1];
    private static final float[] OUTER_Y = new float[SEGMENTS + 1];
    private static final float LOCAL_MIN_X;
    private static final float LOCAL_MAX_X;
    private static final float LOCAL_MIN_Y;
    private static final float LOCAL_MAX_Y;
    private static final Segment[] WAVE_SEGMENTS;

    static {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (int i = 0; i <= SEGMENTS; i++) {
            LOCAL_X[i] = (STATION_U[i] - 0.5F) * WIDTH;
            INNER_Y[i] = (0.5F - INNER_V[i]) * HEIGHT;
            OUTER_Y[i] = (0.5F - OUTER_V[i]) * HEIGHT;
            minX = Math.min(minX, LOCAL_X[i]);
            maxX = Math.max(maxX, LOCAL_X[i]);
            minY = Math.min(minY, Math.min(INNER_Y[i], OUTER_Y[i]));
            maxY = Math.max(maxY, Math.max(INNER_Y[i], OUTER_Y[i]));
        }
        LOCAL_MIN_X = minX;
        LOCAL_MAX_X = maxX;
        LOCAL_MIN_Y = minY;
        LOCAL_MAX_Y = maxY;

        Segment[] segments = new Segment[SEGMENTS];
        for (int s = 0; s < SEGMENTS; s++) {
            segments[s] = buildSegment(s);
        }
        WAVE_SEGMENTS = segments;
    }

    private KatanaGhostWaveGeometry() {
    }

    private static Segment buildSegment(int index) {
        float xL = LOCAL_X[index];
        float xR = LOCAL_X[index + 1];
        float outerL = OUTER_Y[index];
        float outerR = OUTER_Y[index + 1];
        float innerL = INNER_Y[index];
        float innerR = INNER_Y[index + 1];
        float h = HALF_THICKNESS;

        // 8 顶点：0..3 正面(+Z)，4..7 背面(-Z)；每面顺序为 外左、外右、内右、内左
        float[] vertices = new float[8 * 3];
        put(vertices, 0, xL, outerL, h);
        put(vertices, 1, xR, outerR, h);
        put(vertices, 2, xR, innerR, h);
        put(vertices, 3, xL, innerL, h);
        put(vertices, 4, xL, outerL, -h);
        put(vertices, 5, xR, outerR, -h);
        put(vertices, 6, xR, innerR, -h);
        put(vertices, 7, xL, innerL, -h);

        float dx = xR - xL;
        float outerDy = outerR - outerL;
        float innerDy = innerR - innerL;

        // 4 个不重复的局部面法线：前后共用 Z 轴，左右端盖共用 X 轴
        float[] faceAxes = new float[4 * 3];
        putNormalized(faceAxes, 0, 0.0F, 0.0F, 1.0F);
        putNormalized(faceAxes, 1, outerDy, -dx, 0.0F);
        putNormalized(faceAxes, 2, -innerDy, dx, 0.0F);
        putNormalized(faceAxes, 3, 1.0F, 0.0F, 0.0F);

        // 4 个不重复的局部边方向：深度 Z、外沿、内沿、端部竖边
        float[] edgeDirs = new float[4 * 3];
        putNormalized(edgeDirs, 0, 0.0F, 0.0F, 1.0F);
        putNormalized(edgeDirs, 1, dx, outerDy, 0.0F);
        putNormalized(edgeDirs, 2, dx, innerDy, 0.0F);
        putNormalized(edgeDirs, 3, 0.0F, 1.0F, 0.0F);

        return new Segment(vertices, faceAxes, edgeDirs);
    }

    private static void put(float[] array, int vertex, float x, float y, float z) {
        int base = vertex * 3;
        array[base] = x;
        array[base + 1] = y;
        array[base + 2] = z;
    }

    private static void putNormalized(float[] array, int axis, float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-6F) {
            x = 0.0F;
            y = 0.0F;
            z = 1.0F;
            length = 1.0F;
        }
        int base = axis * 3;
        array[base] = x / length;
        array[base + 1] = y / length;
        array[base + 2] = z / length;
    }

    // ---- 轮廓访问（渲染网格与调试共用） ----

    public static int stationCount() {
        return SEGMENTS + 1;
    }

    public static float localX(int station) {
        return LOCAL_X[station];
    }

    public static float innerY(int station) {
        return INNER_Y[station];
    }

    public static float outerY(int station) {
        return OUTER_Y[station];
    }

    public static float textureU(int station) {
        return STATION_U[station];
    }

    public static float innerTextureV(int station) {
        return INNER_V[station];
    }

    public static float outerTextureV(int station) {
        return OUTER_V[station];
    }

    public static float segmentVertex(int segment, int vertex, int axis) {
        return WAVE_SEGMENTS[segment].vertices[vertex * 3 + axis];
    }

    public static float localCenterX() {
        return (LOCAL_MIN_X + LOCAL_MAX_X) * 0.5F;
    }

    public static float localCenterY() {
        return (LOCAL_MIN_Y + LOCAL_MAX_Y) * 0.5F;
    }

    public static float localHalfWidth() {
        return (LOCAL_MAX_X - LOCAL_MIN_X) * 0.5F;
    }

    public static float localHalfHeight() {
        return (LOCAL_MAX_Y - LOCAL_MIN_Y) * 0.5F;
    }

    public static float localMinX() {
        return LOCAL_MIN_X;
    }

    public static float localMaxX() {
        return LOCAL_MAX_X;
    }

    public static float localMinY() {
        return LOCAL_MIN_Y;
    }

    public static float localMaxY() {
        return LOCAL_MAX_Y;
    }

    /** 局部坐标 (x,y) 是否位于月牙不透明刃身内（按分段线性轮廓判断）。 */
    public static boolean containsLocalPoint(float x, float y) {
        if (x < LOCAL_MIN_X || x > LOCAL_MAX_X) {
            return false;
        }
        int segment = 0;
        while (segment < SEGMENTS - 1 && x > LOCAL_X[segment + 1]) {
            segment++;
        }
        float x0 = LOCAL_X[segment];
        float x1 = LOCAL_X[segment + 1];
        float f = x1 <= x0 ? 0.0F : (x - x0) / (x1 - x0);
        float inner = INNER_Y[segment] + (INNER_Y[segment + 1] - INNER_Y[segment]) * f;
        float outer = OUTER_Y[segment] + (OUTER_Y[segment + 1] - OUTER_Y[segment]) * f;
        return y <= inner && y >= outer;
    }

    /** 沿发射射线搜索最大的不嵌入方块盒子的出生距离；无可用位置返回 NaN。 */
    public static double findClearSpawnDistance(double baseX, double baseY, double baseZ,
                                                Orientation orientation,
                                                double dirX, double dirY, double dirZ,
                                                double desiredDistance, double minimumDistance,
                                                double step, List<Bounds> boxes) {
        if (!(desiredDistance >= minimumDistance) || !(step > 1.0E-4D)) {
            return Double.NaN;
        }
        double length = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        if (!(length > 1.0E-6D) || Double.isNaN(length) || Double.isInfinite(length)) {
            return Double.NaN;
        }
        double dx = dirX / length;
        double dy = dirY / length;
        double dz = dirZ / length;
        for (double d = desiredDistance; d >= minimumDistance - 1.0E-6D; d -= step) {
            double cx = baseX + dx * d;
            double cy = baseY + dy * d;
            double cz = baseZ + dz * d;
            if (!overlapsBoxes(cx, cy, cz, orientation, boxes)) {
                return d;
            }
        }
        return Double.NaN;
    }

    /** 静态姿态（零位移）下月牙是否与任意方块盒子相交。 */
    public static boolean overlapsBoxes(double cx, double cy, double cz, Orientation orientation,
                                        List<Bounds> boxes) {
        if (boxes == null || boxes.isEmpty()) {
            return false;
        }
        Bounds shape = bounds(cx, cy, cz, orientation).inflate(SAT_EPSILON);
        for (int index = 0; index < boxes.size(); index++) {
            Bounds box = boxes.get(index);
            if (!shape.intersects(box)) {
                continue;
            }
            if (Float.isFinite(sweepSegmentsVsBox(cx, cy, cz, orientation, 0.0D, 0.0D, 0.0D, box))) {
                return true;
            }
        }
        return false;
    }

    // ---- 姿态基 ----

    /**
     * 由飞行方向与滚转角构建弹体局部正交基。
     *
     * <p>局部坐标映射：{@code +X} 为平面内竖直轴（月牙宽度 / 两尖方向，水平飞行时即世界上方），
     * {@code +Y} 为飞行反方向（局部凸刃位于 -Y，因此凸刃朝飞行方向、两尖在后），
     * {@code +Z} 为月牙平面法线（碰撞厚度方向，roll=0 时为水平侧向）。
     * 月牙平面由局部 +X 与局部 +Y 张成，始终包含飞行轴；滚转围绕飞行方向旋转局部 +X 与局部 +Z。
     * 垂直或接近垂直方向时使用水平回退轴，保证结果有限、无 NaN。</p>
     */
    public static Orientation orientation(float dirX, float dirY, float dirZ, float rollDegrees) {
        double fx = dirX;
        double fy = dirY;
        double fz = dirZ;
        double length = Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (!(length > 1.0E-6D) || Double.isNaN(length) || Double.isInfinite(length)) {
            fx = 0.0D;
            fy = 0.0D;
            fz = 1.0D;
            length = 1.0D;
        }
        fx /= length;
        fy /= length;
        fz /= length;

        // baseRight = normalize(worldUp × forward), worldUp = (0,1,0)
        double rx = fz;
        double ry = 0.0D;
        double rz = -fx;
        double rightLength = Math.sqrt(rx * rx + rz * rz);
        if (!(rightLength > 1.0E-5D)) {
            // 正上/正下等垂直方向：使用固定水平轴，避免叉乘退化为零向量
            rx = 1.0D;
            ry = 0.0D;
            rz = 0.0D;
            rightLength = 1.0D;
        }
        rx /= rightLength;
        ry /= rightLength;
        rz /= rightLength;

        // baseUp = forward × baseRight
        double ux = fy * rz - fz * ry;
        double uy = fz * rx - fx * rz;
        double uz = fx * ry - fy * rx;

        double roll = Double.isFinite(rollDegrees) ? Math.toRadians(rollDegrees) : 0.0D;
        double cos = Math.cos(roll);
        double sin = Math.sin(roll);
        // 绕飞行方向滚转：rolledRx 为法线（局部 +Z），rolledFx 为平面内竖直轴（局部 +X）
        double rolledRx = rx * cos + ux * sin;
        double rolledRy = ry * cos + uy * sin;
        double rolledRz = rz * cos + uz * sin;
        double rolledFx = ux * cos - rx * sin;
        double rolledFy = uy * cos - ry * sin;
        double rolledFz = uz * cos - rz * sin;

        return new Orientation(
                (float) rolledRx, (float) rolledRy, (float) rolledRz,
                (float) rolledFx, (float) rolledFy, (float) rolledFz,
                (float) -fx, (float) -fy, (float) -fz);
    }

    // ---- 世界坐标包围盒 ----

    /** 弹体位于 (cx,cy,cz) 时的世界坐标外包围盒（覆盖月牙主体）。 */
    public static Bounds bounds(double cx, double cy, double cz, Orientation orientation) {
        double localCenterX = localCenterX();
        double localCenterY = localCenterY();
        double halfWidth = localHalfWidth();
        double halfHeight = localHalfHeight();

        double wx = cx + orientation.rx * localCenterX + orientation.ux * localCenterY;
        double wy = cy + orientation.ry * localCenterX + orientation.uy * localCenterY;
        double wz = cz + orientation.rz * localCenterX + orientation.uz * localCenterY;

        double ex = Math.abs(orientation.rx) * halfWidth
                + Math.abs(orientation.ux) * halfHeight
                + Math.abs(orientation.fx) * HALF_THICKNESS;
        double ey = Math.abs(orientation.ry) * halfWidth
                + Math.abs(orientation.uy) * halfHeight
                + Math.abs(orientation.fy) * HALF_THICKNESS;
        double ez = Math.abs(orientation.rz) * halfWidth
                + Math.abs(orientation.uz) * halfHeight
                + Math.abs(orientation.fz) * HALF_THICKNESS;
        return new Bounds(wx - ex, wy - ey, wz - ez, wx + ex, wy + ey, wz + ez);
    }

    /** 从 origin 平移 motion 到下一位置期间的扫掠世界包围盒（用于宽阶段查询）。 */
    public static Bounds sweptBounds(double ox, double oy, double oz, Orientation orientation,
                                     double mx, double my, double mz) {
        Bounds start = bounds(ox, oy, oz, orientation);
        Bounds end = bounds(ox + mx, oy + my, oz + mz, orientation);
        return start.union(end);
    }

    // ---- 扫掠碰撞（精确阶段） ----

    /**
     * 计算整道月牙与单个 AABB 的最早碰撞参数 t∈[0,1]；无碰撞返回 {@link Float#POSITIVE_INFINITY}。
     */
    public static float sweepSegmentsVsBox(double ox, double oy, double oz, Orientation orientation,
                                           double mx, double my, double mz, Bounds box) {
        float[] worldVertices = new float[24];
        float[] axes = new float[21 * 3];
        float best = Float.POSITIVE_INFINITY;
        for (int segment = 0; segment < SEGMENTS; segment++) {
            int axisCount = prepareSegment(segment, ox, oy, oz, orientation, worldVertices, axes);
            float hit = sweepPrepared(worldVertices, axes, axisCount,
                    (float) mx, (float) my, (float) mz, box);
            if (hit < best) {
                best = hit;
                if (best <= 0.0F) {
                    return 0.0F;
                }
            }
        }
        return best;
    }

    /**
     * 计算整道月牙与多个 AABB（方块 VoxelShape 拆出的碰撞盒）的最早碰撞参数。
     * 每个分段只构造一次世界坐标几何，再依次与该 tick 扫掠范围内的所有盒子求交。
     */
    /** 核心球体从起点扫掠到终点覆盖的世界包围盒，用于按需收集附近方块。 */
    public static Bounds coreSweptBounds(double ox, double oy, double oz,
                                         double dirX, double dirY, double dirZ,
                                         double mx, double my, double mz) {
        double length = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        double fx = 0.0D;
        double fy = 0.0D;
        double fz = 1.0D;
        if (length > 1.0E-6D && Double.isFinite(length)) {
            fx = dirX / length;
            fy = dirY / length;
            fz = dirZ / length;
        }
        double sx = ox + fx * CORE_FORWARD_OFFSET;
        double sy = oy + fy * CORE_FORWARD_OFFSET;
        double sz = oz + fz * CORE_FORWARD_OFFSET;
        double ex = sx + mx;
        double ey = sy + my;
        double ez = sz + mz;
        double r = CORE_RADIUS;
        return new Bounds(
                Math.min(sx, ex) - r, Math.min(sy, ey) - r, Math.min(sz, ez) - r,
                Math.max(sx, ex) + r, Math.max(sy, ey) + r, Math.max(sz, ez) + r);
    }

    /** 核心球体沿位移 motion 扫掠单个方块盒的最早命中参数 t∈[0,1]；无碰撞返回正无穷。 */
    public static float sweepCoreVsBox(double ox, double oy, double oz,
                                       double dirX, double dirY, double dirZ,
                                       double mx, double my, double mz, Bounds box) {
        if (box == null) {
            return Float.POSITIVE_INFINITY;
        }
        double length = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        double fx = 0.0D;
        double fy = 0.0D;
        double fz = 1.0D;
        if (length > 1.0E-6D && Double.isFinite(length)) {
            fx = dirX / length;
            fy = dirY / length;
            fz = dirZ / length;
        }
        double sx = ox + fx * CORE_FORWARD_OFFSET;
        double sy = oy + fy * CORE_FORWARD_OFFSET;
        double sz = oz + fz * CORE_FORWARD_OFFSET;
        double r = CORE_RADIUS;
        double minX = box.minX - r;
        double minY = box.minY - r;
        double minZ = box.minZ - r;
        double maxX = box.maxX + r;
        double maxY = box.maxY + r;
        double maxZ = box.maxZ + r;
        double tMin = 0.0D;
        double tMax = 1.0D;
        // 逐轴 slab 求交；起点已膨胀盒内时 tMin 保持 0，表示首 tick 即被阻挡。
        double[] starts = {sx, sy, sz};
        double[] motions = {mx, my, mz};
        double[] mins = {minX, minY, minZ};
        double[] maxs = {maxX, maxY, maxZ};
        for (int axis = 0; axis < 3; axis++) {
            double start = starts[axis];
            double motion = motions[axis];
            if (Math.abs(motion) <= 1.0E-9D) {
                if (start < mins[axis] || start > maxs[axis]) {
                    return Float.POSITIVE_INFINITY;
                }
                continue;
            }
            double t1 = (mins[axis] - start) / motion;
            double t2 = (maxs[axis] - start) / motion;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return Float.POSITIVE_INFINITY;
            }
        }
        return (float) tMin;
    }

    /** 核心球体扫掠一组方块盒的最早命中参数；全部未命中返回正无穷。 */
    public static float sweepCoreVsBoxes(double ox, double oy, double oz,
                                         double dirX, double dirY, double dirZ,
                                         double mx, double my, double mz, List<Bounds> boxes) {
        if (boxes == null || boxes.isEmpty()) {
            return Float.POSITIVE_INFINITY;
        }
        float best = Float.POSITIVE_INFINITY;
        for (int index = 0; index < boxes.size(); index++) {
            float hit = sweepCoreVsBox(ox, oy, oz, dirX, dirY, dirZ, mx, my, mz, boxes.get(index));
            if (hit < best) {
                best = hit;
                if (best <= 0.0F) {
                    return 0.0F;
                }
            }
        }
        return best;
    }

    public static float sweepSegmentsVsBoxes(double ox, double oy, double oz, Orientation orientation,
                                             double mx, double my, double mz, List<Bounds> boxes) {
        if (boxes == null || boxes.isEmpty()) {
            return Float.POSITIVE_INFINITY;
        }
        float[] worldVertices = new float[24];
        float[] axes = new float[21 * 3];
        float best = Float.POSITIVE_INFINITY;
        float fmx = (float) mx;
        float fmy = (float) my;
        float fmz = (float) mz;
        for (int segment = 0; segment < SEGMENTS; segment++) {
            int axisCount = prepareSegment(segment, ox, oy, oz, orientation, worldVertices, axes);
            for (int index = 0; index < boxes.size(); index++) {
                float hit = sweepPrepared(worldVertices, axes, axisCount, fmx, fmy, fmz, boxes.get(index));
                if (hit < best) {
                    best = hit;
                    if (best <= 0.0F) {
                        return 0.0F;
                    }
                }
            }
        }
        return best;
    }

    /** 将第 segment 个分段变换到世界坐标并生成 SAT 轴，返回轴数量。 */
    private static int prepareSegment(int segment, double ox, double oy, double oz,
                                      Orientation o, float[] worldVertices, float[] axes) {
        Segment data = WAVE_SEGMENTS[segment];
        float[] localVertices = data.vertices;
        for (int vertex = 0; vertex < 8; vertex++) {
            int base = vertex * 3;
            float lx = localVertices[base];
            float ly = localVertices[base + 1];
            float lz = localVertices[base + 2];
            worldVertices[base] = (float) (ox + o.rx * lx + o.ux * ly + o.fx * lz);
            worldVertices[base + 1] = (float) (oy + o.ry * lx + o.uy * ly + o.fy * lz);
            worldVertices[base + 2] = (float) (oz + o.rz * lx + o.uz * ly + o.fz * lz);
        }

        int axisCount = 0;
        // 棱柱面法线（4 个唯一轴）
        for (int i = 0; i < 4; i++) {
            int base = i * 3;
            axisCount = addRotatedAxis(axes, axisCount, data.faceAxes[base], data.faceAxes[base + 1],
                    data.faceAxes[base + 2], o);
        }
        // AABB 面法线（世界三轴）
        axisCount = addAxis(axes, axisCount, 1.0F, 0.0F, 0.0F);
        axisCount = addAxis(axes, axisCount, 0.0F, 1.0F, 0.0F);
        axisCount = addAxis(axes, axisCount, 0.0F, 0.0F, 1.0F);
        // 棱柱边方向 × 世界三轴
        for (int i = 0; i < 4; i++) {
            int base = i * 3;
            float lx = data.edgeDirs[base];
            float ly = data.edgeDirs[base + 1];
            float lz = data.edgeDirs[base + 2];
            float ex = o.rx * lx + o.ux * ly + o.fx * lz;
            float ey = o.ry * lx + o.uy * ly + o.fy * lz;
            float ez = o.rz * lx + o.uz * ly + o.fz * lz;
            // e × (1,0,0)
            axisCount = addCrossAxis(axes, axisCount, 0.0F, ez, -ey);
            // e × (0,1,0)
            axisCount = addCrossAxis(axes, axisCount, -ez, 0.0F, ex);
            // e × (0,0,1)
            axisCount = addCrossAxis(axes, axisCount, ey, -ex, 0.0F);
        }
        return axisCount;
    }

    private static int addRotatedAxis(float[] axes, int axisCount, float lx, float ly, float lz,
                                      Orientation o) {
        float wx = o.rx * lx + o.ux * ly + o.fx * lz;
        float wy = o.ry * lx + o.uy * ly + o.fy * lz;
        float wz = o.rz * lx + o.uz * ly + o.fz * lz;
        return addAxis(axes, axisCount, wx, wy, wz);
    }

    private static int addAxis(float[] axes, int axisCount, float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-6F) {
            return axisCount;
        }
        int base = axisCount * 3;
        axes[base] = x / length;
        axes[base + 1] = y / length;
        axes[base + 2] = z / length;
        return axisCount + 1;
    }

    private static int addCrossAxis(float[] axes, int axisCount, float x, float y, float z) {
        return addAxis(axes, axisCount, x, y, z);
    }

    /** 用 SAT 对已准备好的世界坐标棱柱与静态 AABB 求最早接触时间 t。 */
    private static float sweepPrepared(float[] worldVertices, float[] axes, int axisCount,
                                       float mx, float my, float mz, Bounds box) {
        float boxCenterX = (float) ((box.minX() + box.maxX()) * 0.5D);
        float boxCenterY = (float) ((box.minY() + box.maxY()) * 0.5D);
        float boxCenterZ = (float) ((box.minZ() + box.maxZ()) * 0.5D);
        float boxHalfX = (float) ((box.maxX() - box.minX()) * 0.5D);
        float boxHalfY = (float) ((box.maxY() - box.minY()) * 0.5D);
        float boxHalfZ = (float) ((box.maxZ() - box.minZ()) * 0.5D);

        float tMin = 0.0F;
        float tMax = 1.0F;
        for (int axis = 0; axis < axisCount; axis++) {
            int base = axis * 3;
            float nx = axes[base];
            float ny = axes[base + 1];
            float nz = axes[base + 2];

            float aMin = Float.POSITIVE_INFINITY;
            float aMax = Float.NEGATIVE_INFINITY;
            for (int vertex = 0; vertex < 8; vertex++) {
                int offset = vertex * 3;
                float projection = worldVertices[offset] * nx
                        + worldVertices[offset + 1] * ny
                        + worldVertices[offset + 2] * nz;
                if (projection < aMin) {
                    aMin = projection;
                }
                if (projection > aMax) {
                    aMax = projection;
                }
            }

            float boxProjection = boxCenterX * nx + boxCenterY * ny + boxCenterZ * nz;
            float boxRadius = Math.abs(nx) * boxHalfX + Math.abs(ny) * boxHalfY
                    + Math.abs(nz) * boxHalfZ + SAT_EPSILON;
            float bMin = boxProjection - boxRadius;
            float bMax = boxProjection + boxRadius;

            float motionProjection = nx * mx + ny * my + nz * mz;
            if (Math.abs(motionProjection) < 1.0E-7F) {
                if (aMax < bMin || aMin > bMax) {
                    return Float.POSITIVE_INFINITY;
                }
                continue;
            }
            float t1 = (bMin - aMax) / motionProjection;
            float t2 = (bMax - aMin) / motionProjection;
            if (t1 > t2) {
                float swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return Float.POSITIVE_INFINITY;
            }
        }
        return tMin;
    }

    private static final class Segment {
        final float[] vertices;
        final float[] faceAxes;
        final float[] edgeDirs;

        Segment(float[] vertices, float[] faceAxes, float[] edgeDirs) {
            this.vertices = vertices;
            this.faceAxes = faceAxes;
            this.edgeDirs = edgeDirs;
        }
    }

    /** 弹体局部正交基（已应用滚转）；三个字段依次为局部 +Z（法线）/ +X（平面竖直轴）/ +Y（飞行反方向）轴的世界列向量。 */
    public static final class Orientation {
        /** 局部 +Z 轴：月牙平面法线（碰撞厚度方向，roll=0 时为水平侧向）。 */
        public final float fx;
        public final float fy;
        public final float fz;
        /** 局部 +X 轴：平面内竖直轴 / 两尖方向（水平飞行时即世界上方）。 */
        public final float rx;
        public final float ry;
        public final float rz;
        /** 局部 +Y 轴：飞行反方向（凸刃位于局部 -Y，两翼在后）。 */
        public final float ux;
        public final float uy;
        public final float uz;

        Orientation(float fx, float fy, float fz,
                    float rx, float ry, float rz,
                    float ux, float uy, float uz) {
            this.fx = fx;
            this.fy = fy;
            this.fz = fz;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
            this.ux = ux;
            this.uy = uy;
            this.uz = uz;
        }

        public boolean isFinite() {
            return Float.isFinite(fx) && Float.isFinite(fy) && Float.isFinite(fz)
                    && Float.isFinite(rx) && Float.isFinite(ry) && Float.isFinite(rz)
                    && Float.isFinite(ux) && Float.isFinite(uy) && Float.isFinite(uz);
        }

        public float getForwardX() { return fx; }
        public float getForwardY() { return fy; }
        public float getForwardZ() { return fz; }
        public float getRightX() { return rx; }
        public float getRightY() { return ry; }
        public float getRightZ() { return rz; }
        public float getUpX() { return ux; }
        public float getUpY() { return uy; }
        public float getUpZ() { return uz; }
    }

    /** 轴对齐包围盒（世界坐标）。 */
    public record Bounds(double minX, double minY, double minZ,
                         double maxX, double maxY, double maxZ) {
        public Bounds union(Bounds other) {
            return new Bounds(
                    Math.min(minX, other.minX), Math.min(minY, other.minY), Math.min(minZ, other.minZ),
                    Math.max(maxX, other.maxX), Math.max(maxY, other.maxY), Math.max(maxZ, other.maxZ));
        }

        public Bounds inflate(double amount) {
            return new Bounds(minX - amount, minY - amount, minZ - amount,
                    maxX + amount, maxY + amount, maxZ + amount);
        }

        public boolean intersects(Bounds other) {
            return this.minX <= other.maxX && this.maxX >= other.minX
                    && this.minY <= other.maxY && this.maxY >= other.minY
                    && this.minZ <= other.maxZ && this.maxZ >= other.minZ;
        }
    }
}
