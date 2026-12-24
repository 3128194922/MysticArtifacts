package com.uniye.mysticartifacts.util;

public final class VoidQuiverLogicTest {
    private VoidQuiverLogicTest() {
    }

    public static void main(String[] args) {
        requireEquals(4, VoidQuiverLogic.FIELD_COUNT, "four force fields");
        requireNear(1.75D, VoidQuiverLogic.ARROW_SPEED_MULTIPLIER, "75 percent speed increase");
        requireNear(2.05D, VoidQuiverLogic.FIELD_WIDTH, "rectangular field width");
        requireNear(1.5D, VoidQuiverLogic.FIELD_HEIGHT, "rectangular field height");

        VoidQuiverLogic.FieldRect[] fields = VoidQuiverLogic.fieldRects(
                0.0D, 64.0D, 0.0D, 100.0D, 7
        );
        requireEquals(4, fields.length, "all four rectangular fields are generated");
        for (int index = 0; index < fields.length; index++) {
            VoidQuiverLogic.FieldRect field = fields[index];
            requireFinite(field.centerX(), "field x is finite");
            requireFinite(field.centerY(), "field y is finite");
            requireFinite(field.centerZ(), "field z is finite");
            requireNear(64.0D + VoidQuiverLogic.FIELD_BOTTOM_OFFSET
                            + VoidQuiverLogic.FIELD_HEIGHT * 0.5D,
                    field.centerY(),
                    "field follows player height");
            double radius = Math.hypot(field.centerX(), field.centerZ());
            requireNear(VoidQuiverLogic.FIELD_ORBIT_RADIUS, radius, "field stays on orbit radius");
            requireNear(1.0D, Math.hypot(field.normalX(), field.normalZ()), "normal is unit length");
            requireNear(1.0D, Math.hypot(field.tangentX(), field.tangentZ()), "tangent is unit length");
            requireNear(0.0D, field.normalX() * field.tangentX() + field.normalZ() * field.tangentZ(),
                    "normal and tangent are perpendicular");
            requireNear(VoidQuiverLogic.FIELD_WIDTH * 0.5D, field.halfWidth(), "field half width");
            requireNear(VoidQuiverLogic.FIELD_HEIGHT * 0.5D, field.halfHeight(), "field half height");
        }

        VoidQuiverLogic.FieldRect field = fields[0];
        double beforeX = field.centerX() - field.normalX() * 2.0D;
        double beforeZ = field.centerZ() - field.normalZ() * 2.0D;
        double afterX = field.centerX() + field.normalX() * 2.0D;
        double afterZ = field.centerZ() + field.normalZ() * 2.0D;
        requireTrue(VoidQuiverLogic.segmentIntersectsField(
                        beforeX, field.centerY(), beforeZ,
                        afterX, field.centerY(), afterZ,
                        field
                ),
                "segment crossing the rectangular plane inside its bounds hits");
        requireTrue(VoidQuiverLogic.segmentIntersectsField(
                        afterX, field.centerY(), afterZ,
                        beforeX, field.centerY(), beforeZ,
                        field
                ),
                "segment crossing the rectangle from either side hits");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        beforeX, field.centerY(), beforeZ,
                        field.centerX() - field.normalX() * 0.1D,
                        field.centerY(),
                        field.centerZ() - field.normalZ() * 0.1D,
                        field
                ),
                "segment stopping before the rectangle does not hit");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        field.centerX() + field.tangentX() * (field.halfWidth() + 0.2D)
                                - field.normalX() * 2.0D,
                        field.centerY(),
                        field.centerZ() + field.tangentZ() * (field.halfWidth() + 0.2D)
                                - field.normalZ() * 2.0D,
                        field.centerX() + field.tangentX() * (field.halfWidth() + 0.2D)
                                + field.normalX() * 2.0D,
                        field.centerY(),
                        field.centerZ() + field.tangentZ() * (field.halfWidth() + 0.2D)
                                + field.normalZ() * 2.0D,
                        field
                ),
                "segment crossing outside rectangle width does not hit");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        beforeX, field.centerY() + field.halfHeight() + 0.2D, beforeZ,
                        afterX, field.centerY() + field.halfHeight() + 0.2D, afterZ,
                        field
                ),
                "segment crossing above rectangle height does not hit");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        beforeX, field.centerY(), beforeZ,
                        beforeX + field.tangentX() * 4.0D,
                        field.centerY(),
                        beforeZ + field.tangentZ() * 4.0D,
                        field
                ),
                "segment parallel to the rectangle does not hit");

        for (VoidQuiverLogic.FieldRect candidate : fields) {
            double distance = 10.0D / Math.hypot(candidate.normalX(), candidate.normalZ());
            requireTrue(VoidQuiverLogic.segmentIntersectsField(
                            0.0D, 65.62D, 0.0D,
                            candidate.normalX() * distance,
                            65.62D,
                            candidate.normalZ() * distance,
                            candidate
                    ),
                    "arrow aimed through a field center crosses its shrunken rectangle");
        }

        double gapYaw = VoidQuiverLogic.baseOrbitAngle(100.0D, 7)
                + Math.PI / 4.0;
        double gapEndX = Math.cos(gapYaw) * 10.0D;
        double gapEndZ = Math.sin(gapYaw) * 10.0D;
        for (VoidQuiverLogic.FieldRect candidate : fields) {
            requireFalse(VoidQuiverLogic.segmentIntersectsField(
                            0.0D, 65.62D, 0.0D,
                            gapEndX, 65.62D, gapEndZ,
                            candidate
                    ),
                    "arrow through the gap between shrunken fields misses");
        }

        for (VoidQuiverLogic.FieldRect candidate : fields) {
            requireFalse(VoidQuiverLogic.segmentIntersectsField(
                            0.0D, 68.0D, 0.0D,
                            10.0D, 68.0D, 0.0D,
                            candidate
                    ),
                    "shot above the rectangular cage misses every field");
        }

        VoidQuiverLogic.FieldRect[] nextTickFields = VoidQuiverLogic.fieldRects(
                0.0D, 64.0D, 0.0D, 101.0D, 7
        );
        requireTrue(Math.abs(nextTickFields[0].centerX() - fields[0].centerX()) > 1.0E-5D
                        || Math.abs(nextTickFields[0].centerZ() - fields[0].centerZ()) > 1.0E-5D,
                "fields orbit over time");
        requireNear(-1.0D,
                fields[0].normalX() * fields[2].normalX() + fields[0].normalZ() * fields[2].normalZ(),
                "opposite fields face opposite directions");
        double aimYaw = VoidQuiverLogic.fieldAimYawDegrees(100.0D, 7);
        requireTrue(Double.isFinite(aimYaw), "aim yaw is finite");
        double aimRadians = Math.toRadians(aimYaw);
        requireNear(fields[0].normalX(), -Math.sin(aimRadians), "aim yaw faces field normal x");
        requireNear(fields[0].normalZ(), Math.cos(aimRadians), "aim yaw faces field normal z");

        System.out.println("PASS: Void Quiver logic rules");
    }

    private static void requireTrue(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static void requireFalse(boolean value, String message) {
        if (value) throw new AssertionError(message);
    }

    private static void requireEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void requireNear(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-9D) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void requireFinite(double value, String message) {
        if (!Double.isFinite(value)) throw new AssertionError(message);
    }
}
