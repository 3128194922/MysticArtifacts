package com.uniye.mysticartifacts.entity;

/**
 * 旗枪插地姿态纯数学：根据命中面法线与稳定种子给出旗杆朝向基与插地点偏移。
 * 服务端与客户端共用，保证多人环境与重载后姿态一致。
 *
 * <p>局部坐标：+Y 为旗杆自底向枪尖方向，+X 为旗面展开方向，Z 为旗面法向。</p>
 */
public final class FlagSpearPlantMath {
    /** 地面插旗时旗杆底部轻微插入地面的深度。 */
    public static final double GROUND_SINK = 0.06D;
    /** 墙面插旗时旗杆底部离墙面的偏移。 */
    public static final double WALL_OFFSET = 0.12D;
    /** 墙面插旗时旗杆向外的倾角系数（normal 分量 / up 分量）。 */
    public static final float WALL_LEAN_NORMAL = 0.30F;
    public static final float WALL_LEAN_UP = 0.95F;

    private FlagSpearPlantMath() {
    }

    public record PlantPose(double axisX, double axisY, double axisZ,
                            double rightX, double rightY, double rightZ,
                            double normalX, double normalY, double normalZ,
                            double anchorOffsetX, double anchorOffsetY, double anchorOffsetZ,
                            float baseYaw, float basePitch) {
    }

    public static float plantYaw(double nx, double ny, double nz, long seed) {
        if (Math.abs(ny) > 0.7D) {
            double yaw = (seed * 137.508D) % 360.0D;
            if (yaw < 0.0D) yaw += 360.0D;
            return (float) yaw;
        }
        // 墙面：旗面平行于墙面，沿水平方向展开
        double len = Math.sqrt(nx * nx + nz * nz);
        if (len < 1.0E-6D) return 0.0F;
        double tx = -nz / len;
        double tz = nx / len;
        return (float) Math.toDegrees(Math.atan2(-tx, tz));
    }

    public static PlantPose compute(double nx, double ny, double nz, long seed) {
        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1.0E-6D || !Double.isFinite(nLen)) {
            nx = 0.0D;
            ny = 1.0D;
            nz = 0.0D;
            nLen = 1.0D;
        }
        nx /= nLen;
        ny /= nLen;
        nz /= nLen;
        return compute(nx, ny, nz, plantYaw(nx, ny, nz, seed));
    }

    /** 使用已同步/持久化的 yaw 计算插地姿态，保证重载、重进追踪范围后朝向一致。 */
    public static PlantPose compute(double nx, double ny, double nz, float syncedYaw) {
        double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLen < 1.0E-6D || !Double.isFinite(nLen)) {
            nx = 0.0D;
            ny = 1.0D;
            nz = 0.0D;
            nLen = 1.0D;
        }
        nx /= nLen;
        ny /= nLen;
        nz /= nLen;

        double ax;
        double ay;
        double az;
        double ox;
        double oy;
        double oz;
        double rx;
        double ry;
        double rz;
        float baseYaw;

        if (Math.abs(ny) > 0.7D) {
            // 地面 / 天花板：旗杆垂直于命中面
            ax = 0.0D;
            ay = ny > 0.0D ? 1.0D : -1.0D;
            az = 0.0D;
            if (ny > 0.0D) {
                // 地面：底部插入地面，原点即底部
                ox = 0.0D;
                oy = -GROUND_SINK;
                oz = 0.0D;
            } else {
                // 天花板：倒挂，原点（底部）在命中点下方 2.8 格
                ox = 0.0D;
                oy = -2.80D;
                oz = 0.0D;
            }
            baseYaw = Float.isFinite(syncedYaw) ? syncedYaw : 0.0F;
            double yawRad = Math.toRadians(baseYaw);
            // 旗布展开方向沿 +X 绕 Y 旋转
            rx = Math.cos(yawRad);
            ry = 0.0D;
            rz = -Math.sin(yawRad);
        } else {
            // 墙面 / 斜面：旗杆自下向上斜靠，旗面平行于墙面并离开墙面
            double ly = WALL_LEAN_UP;
            double ln = WALL_LEAN_NORMAL;
            double l = Math.sqrt(ln * ln + ly * ly);
            ay = ly / l;
            ax = nx * ln / l;
            az = nz * ln / l;
            // 原点在命中点下方，让旗面主体处于命中点上方并离墙
            ox = nx * WALL_OFFSET;
            oy = -0.55D;
            oz = nz * WALL_OFFSET;
            baseYaw = Float.isFinite(syncedYaw) ? syncedYaw : 0.0F;
            // 旗面方向沿墙面水平切向
            double len = Math.sqrt(nx * nx + nz * nz);
            double tx = -nz / len;
            double tz = nx / len;
            rx = tx;
            ry = 0.0D;
            rz = tz;
        }

        // 归一化 right 并去掉与 axis 的平行分量
        double dot = rx * ax + ry * ay + rz * az;
        rx -= ax * dot;
        ry -= ay * dot;
        rz -= az * dot;
        double rLen = Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rLen < 1.0E-6D) {
            rx = 1.0D;
            ry = 0.0D;
            rz = 0.0D;
        } else {
            rx /= rLen;
            ry /= rLen;
            rz /= rLen;
        }
        // 旗面法向 = right × axis，保证右手系；朝外分量用于把旗面推出墙面
        double fx = ry * az - rz * ay;
        double fy = rz * ax - rx * az;
        double fz = rx * ay - ry * ax;
        // 让法向整体朝向命中面外侧（与 normal 同向）
        double fdot = fx * nx + fy * ny + fz * nz;
        if (fdot < 0.0D) {
            rx = -rx;
            ry = -ry;
            rz = -rz;
            fx = -fx;
            fy = -fy;
            fz = -fz;
        }

        float basePitch = (float) Math.toDegrees(Math.asin(Math.max(-1.0D, Math.min(1.0D, ay))));
        return new PlantPose(ax, ay, az, rx, ry, rz, fx, fy, fz, ox, oy, oz, baseYaw, basePitch);
    }

    /** 插地旗枪挥舞特效原点：旗面中上部（局部 y≈1.6）。 */
    public static double[] fxOrigin(double hitX, double hitY, double hitZ, PlantPose pose, double localY) {
        double x = hitX + pose.anchorOffsetX + pose.axisX * localY;
        double y = hitY + pose.anchorOffsetY + pose.axisY * localY;
        double z = hitZ + pose.anchorOffsetZ + pose.axisZ * localY;
        return new double[]{x, y, z};
    }
}
