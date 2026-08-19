package cc.inoki.bluetoothprofiletester;

/**
 * Converts yaw/pitch deltas into relative mouse units.
 *
 * Speed is mouse units per radian. A value near {@code 1024 / (π/4)} ≈ 1304 means turning the
 * phone 45° moves the cursor by about 1024 units.
 */
public final class OrientationMath {
    public static final float DEFAULT_SPEED = (float) (1024.0 / (Math.PI / 4));

    private OrientationMath() {
    }

    public static double wrapAngle(double value) {
        while (value <= -Math.PI) {
            value += 2 * Math.PI;
        }
        while (value > Math.PI) {
            value -= 2 * Math.PI;
        }
        return value;
    }

    /**
     * @param invertY when true, pitching the top of the phone toward the user moves the cursor up
     */
    public static short[] toMouseDelta(double lastYaw, double lastPitch, double yaw, double pitch,
                                      float speed, boolean invertY) {
        double dYaw = wrapAngle(lastYaw - yaw);
        double dPitch = lastPitch - pitch;
        if (invertY) {
            dPitch = -dPitch;
        }
        short dx = MouseReport.clamp((int) Math.round(dYaw * speed), MouseReport.AXIS_MAX);
        short dy = MouseReport.clamp((int) Math.round(dPitch * speed), MouseReport.AXIS_MAX);
        return new short[]{dx, dy};
    }
}
