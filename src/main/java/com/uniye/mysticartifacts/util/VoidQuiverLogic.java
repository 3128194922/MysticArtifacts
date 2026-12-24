package com.uniye.mysticartifacts.util;

public final class VoidQuiverLogic {
    public static final int FIELD_COUNT = 4;
    public static final double FIELD_ORBIT_RADIUS = 1.85D;
    public static final double FIELD_RADIUS = 1.40D;
    public static final double FIELD_HEIGHT_OFFSET = 1.35D;
    public static final double FIELD_ANGULAR_SPEED = 0.018D;
    public static final double ARROW_SPEED_BONUS = 0.75D;
    public static final double ARROW_SPEED_MULTIPLIER = 1.0D + ARROW_SPEED_BONUS;
    public static final double ARROW_SEARCH_RANGE = 9.0D;

    public record FieldPoint(double x, double y, double z) {
    }

    private VoidQuiverLogic() {
    }

    public static FieldPoint fieldCenter(double playerX, double playerY, double playerZ,
                                         long gameTime, int playerId, int index) {
        double angle = baseOrbitAngle(gameTime, playerId)
                + index * (Math.PI * 2.0D / FIELD_COUNT);
        return new FieldPoint(
                playerX + Math.cos(angle) * FIELD_ORBIT_RADIUS,
                playerY + FIELD_HEIGHT_OFFSET,
                playerZ + Math.sin(angle) * FIELD_ORBIT_RADIUS
        );
    }

    public static FieldPoint[] fieldCenters(double playerX, double playerY, double playerZ,
                                            long gameTime, int playerId) {
        FieldPoint[] centers = new FieldPoint[FIELD_COUNT];
        for (int index = 0; index < FIELD_COUNT; index++) {
            centers[index] = fieldCenter(playerX, playerY, playerZ, gameTime, playerId, index);
        }
        return centers;
    }

    public static double baseOrbitAngle(long gameTime, int playerId) {
        return gameTime * FIELD_ANGULAR_SPEED + playerId * 0.173D;
    }

    public static boolean segmentIntersectsField(double startX, double startY, double startZ,
                                                  double endX, double endY, double endZ,
                                                  FieldPoint center) {
        double segmentX = endX - startX;
        double segmentY = endY - startY;
        double segmentZ = endZ - startZ;
        double centerOffsetX = center.x() - startX;
        double centerOffsetY = center.y() - startY;
        double centerOffsetZ = center.z() - startZ;

        double segmentLengthSquared = segmentX * segmentX + segmentY * segmentY + segmentZ * segmentZ;
        double interpolation = segmentLengthSquared <= 1.0E-12D
                ? 0.0D
                : clamp(
                        (centerOffsetX * segmentX + centerOffsetY * segmentY + centerOffsetZ * segmentZ)
                                / segmentLengthSquared,
                        0.0D,
                        1.0D
                );

        double closestX = startX + segmentX * interpolation - center.x();
        double closestY = startY + segmentY * interpolation - center.y();
        double closestZ = startZ + segmentZ * interpolation - center.z();
        return closestX * closestX + closestY * closestY + closestZ * closestZ
                <= FIELD_RADIUS * FIELD_RADIUS;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
