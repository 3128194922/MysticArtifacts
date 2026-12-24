package com.uniye.mysticartifacts.util;

public final class VoidQuiverLogic {
    public static final int FIELD_COUNT = 4;
    public static final double FIELD_ORBIT_RADIUS = 2.0D;
    public static final double FIELD_WIDTH = 1.025D;
    public static final double FIELD_HEIGHT = 0.75D;
    public static final double FIELD_BOTTOM_OFFSET = 1.125D;
    public static final double FIELD_ANGULAR_SPEED = 0.025D;
    public static final double ARROW_SPEED_BONUS = 0.75D;
    public static final double ARROW_SPEED_MULTIPLIER = 1.0D + ARROW_SPEED_BONUS;
    public static final double ARROW_SEARCH_RANGE = 9.0D;

    public record FieldRect(double centerX, double centerY, double centerZ,
                            double normalX, double normalZ,
                            double tangentX, double tangentZ,
                            double halfWidth, double halfHeight) {
    }

    private VoidQuiverLogic() {
    }

    public static FieldRect fieldRect(double playerX, double playerY, double playerZ,
                                      double gameTime, int playerId, int index) {
        double angle = baseOrbitAngle(gameTime, playerId)
                + index * (Math.PI * 2.0D / FIELD_COUNT);
        double normalX = Math.cos(angle);
        double normalZ = Math.sin(angle);
        return new FieldRect(
                playerX + normalX * FIELD_ORBIT_RADIUS,
                playerY + FIELD_BOTTOM_OFFSET + FIELD_HEIGHT * 0.5D,
                playerZ + normalZ * FIELD_ORBIT_RADIUS,
                normalX,
                normalZ,
                -normalZ,
                normalX,
                FIELD_WIDTH * 0.5D,
                FIELD_HEIGHT * 0.5D
        );
    }

    public static FieldRect[] fieldRects(double playerX, double playerY, double playerZ,
                                         double gameTime, int playerId) {
        FieldRect[] fields = new FieldRect[FIELD_COUNT];
        for (int index = 0; index < FIELD_COUNT; index++) {
            fields[index] = fieldRect(playerX, playerY, playerZ, gameTime, playerId, index);
        }
        return fields;
    }

    public static double baseOrbitAngle(double gameTime, int playerId) {
        return gameTime * FIELD_ANGULAR_SPEED + playerId * 0.173D;
    }

    public static double fieldAimYawDegrees(double gameTime, int playerId) {
        double yaw = Math.toDegrees(baseOrbitAngle(gameTime, playerId) - Math.PI * 0.5D);
        yaw %= 360.0D;
        if (yaw > 180.0D) yaw -= 360.0D;
        if (yaw <= -180.0D) yaw += 360.0D;
        return yaw;
    }

    public static boolean segmentIntersectsField(double startX, double startY, double startZ,
                                                  double endX, double endY, double endZ,
                                                  FieldRect field) {
        double segmentX = endX - startX;
        double segmentY = endY - startY;
        double segmentZ = endZ - startZ;
        double denominator = segmentX * field.normalX() + segmentZ * field.normalZ();
        if (Math.abs(denominator) <= 1.0E-9D) return false;

        double centerOffsetX = field.centerX() - startX;
        double centerOffsetZ = field.centerZ() - startZ;
        double interpolation = (centerOffsetX * field.normalX() + centerOffsetZ * field.normalZ())
                / denominator;
        if (interpolation < 0.0D || interpolation > 1.0D) return false;

        double hitX = startX + segmentX * interpolation;
        double hitY = startY + segmentY * interpolation;
        double hitZ = startZ + segmentZ * interpolation;
        double tangentOffset = (hitX - field.centerX()) * field.tangentX()
                + (hitZ - field.centerZ()) * field.tangentZ();
        double verticalOffset = hitY - field.centerY();
        return Math.abs(tangentOffset) <= field.halfWidth()
                && Math.abs(verticalOffset) <= field.halfHeight();
    }
}
