package cc.inoki.bluetoothprofiletester;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class OrientationMathTest {
    @Test
    public void wrapAngleKeepsDeltasInPiRange() {
        assertEquals(0.0, OrientationMath.wrapAngle(0), 1e-9);
        assertEquals(Math.PI, OrientationMath.wrapAngle(Math.PI), 1e-9);
        assertEquals(-Math.PI + 0.1, OrientationMath.wrapAngle(Math.PI + 0.1), 1e-9);
        assertEquals(Math.PI - 0.1, OrientationMath.wrapAngle(-Math.PI - 0.1), 1e-9);
    }

    @Test
    public void yawDecreaseMovesCursorRight() {
        short[] delta = OrientationMath.toMouseDelta(0.2, 0, 0.1, 0, 1000f, false);
        assertEquals(100, delta[0]);
        assertEquals(0, delta[1]);
    }

    @Test
    public void pitchAndInvertYAffectVerticalAxis() {
        short[] delta = OrientationMath.toMouseDelta(0, 0.2, 0, 0.1, 1000f, false);
        assertEquals(0, delta[0]);
        assertEquals(100, delta[1]);

        short[] inverted = OrientationMath.toMouseDelta(0, 0.2, 0, 0.1, 1000f, true);
        assertEquals(-100, inverted[1]);
    }
}
