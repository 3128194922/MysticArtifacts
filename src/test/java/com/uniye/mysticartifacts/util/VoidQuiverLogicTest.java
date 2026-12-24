package com.uniye.mysticartifacts.util;

public final class VoidQuiverLogicTest {
    private VoidQuiverLogicTest() {
    }

    public static void main(String[] args) {
        requireEquals(4, VoidQuiverLogic.FIELD_COUNT, "four force fields");
        requireNear(1.75D, VoidQuiverLogic.ARROW_SPEED_MULTIPLIER, "75 percent speed increase");

        VoidQuiverLogic.FieldPoint[] centers = VoidQuiverLogic.fieldCenters(
                0.0D, 64.0D, 0.0D, 100L, 7
        );
        requireEquals(4, centers.length, "all four field centers are generated");
        for (int index = 0; index < centers.length; index++) {
            VoidQuiverLogic.FieldPoint center = centers[index];
            requireFinite(center.x(), "field x is finite");
            requireFinite(center.y(), "field y is finite");
            requireFinite(center.z(), "field z is finite");
            requireNear(64.0D + VoidQuiverLogic.FIELD_HEIGHT_OFFSET, center.y(),
                    "field follows player height");
            double radius = Math.hypot(center.x(), center.z());
            requireNear(VoidQuiverLogic.FIELD_ORBIT_RADIUS, radius, "field stays on orbit radius");
        }

        VoidQuiverLogic.FieldPoint center = centers[0];
        requireTrue(VoidQuiverLogic.segmentIntersectsField(
                        center.x() - 3.0D, center.y(), center.z(),
                        center.x() + 3.0D, center.y(), center.z(),
                        center
                ),
                "segment through the center crosses the field");
        requireTrue(VoidQuiverLogic.segmentIntersectsField(
                        center.x(), center.y(), center.z(),
                        center.x(), center.y(), center.z(),
                        center
                ),
                "zero-length segment inside the field counts as a crossing");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        center.x() + VoidQuiverLogic.FIELD_RADIUS + 2.0D, center.y(), center.z(),
                        center.x() + VoidQuiverLogic.FIELD_RADIUS + 5.0D, center.y(), center.z(),
                        center
                ),
                "segment outside the field does not count");
        requireFalse(VoidQuiverLogic.segmentIntersectsField(
                        center.x() - 3.0D, center.y() + VoidQuiverLogic.FIELD_RADIUS + 1.0D, center.z(),
                        center.x() + 3.0D, center.y() + VoidQuiverLogic.FIELD_RADIUS + 1.0D, center.z(),
                        center
                ),
                "segment passing above the field does not count");

        for (int yawStep = 0; yawStep < 16; yawStep++) {
            double yaw = yawStep * (Math.PI * 2.0D / 16.0D);
            double endX = Math.cos(yaw) * 10.0D;
            double endZ = Math.sin(yaw) * 10.0D;
            boolean crossed = false;
            for (VoidQuiverLogic.FieldPoint field : centers) {
                if (VoidQuiverLogic.segmentIntersectsField(
                        0.0D, 65.62D, 0.0D,
                        endX, 65.62D, endZ,
                        field
                )) {
                    crossed = true;
                    break;
                }
            }
            requireTrue(crossed, "horizontal eye-level arrow crosses the ring of fields in every direction");
        }

        VoidQuiverLogic.FieldPoint[] nextTickCenters = VoidQuiverLogic.fieldCenters(
                0.0D, 64.0D, 0.0D, 101L, 7
        );
        requireTrue(Math.abs(nextTickCenters[0].x() - centers[0].x()) > 1.0E-5D
                        || Math.abs(nextTickCenters[0].z() - centers[0].z()) > 1.0E-5D,
                "fields orbit over time");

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
