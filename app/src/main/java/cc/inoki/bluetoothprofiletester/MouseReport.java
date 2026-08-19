package cc.inoki.bluetoothprofiletester;

/**
 * HID mouse input report (Report ID {@link #ID}) matching {@link Descriptors#MOUSE_KEYBOARD_COMBO}.
 *
 * <pre>
 * byte 0     : button 1 (left), button 2 (right), 6 bits padding
 * bytes 1-2  : X, 16-bit little-endian, relative, -2047..2047
 * bytes 3-4  : Y, 16-bit little-endian, relative, -2047..2047
 * byte 5     : vertical wheel, 8-bit relative, -127..127
 * byte 6     : AC Pan (horizontal scroll), 8-bit relative, -127..127
 * </pre>
 */
public class MouseReport {
    public static final int ID = 4;
    public static final int AXIS_MAX = 2047;
    public static final int WHEEL_MAX = 127;

    private final byte[] report = new byte[7];

    public byte[] getReport() {
        return report;
    }

    public short getDx() {
        return readShortLe(1);
    }

    public void setDx(short dx) {
        writeShortLe(1, clamp(dx, AXIS_MAX));
    }

    public short getDy() {
        return readShortLe(3);
    }

    public void setDy(short dy) {
        writeShortLe(3, clamp(dy, AXIS_MAX));
    }

    public boolean getLeftButton() {
        return (report[0] & 0x01) != 0;
    }

    public void setLeftButton(boolean leftButton) {
        if (leftButton) {
            report[0] |= 0x01;
        } else {
            report[0] &= ~0x01;
        }
    }

    public boolean getRightButton() {
        return (report[0] & 0x02) != 0;
    }

    public void setRightButton(boolean rightButton) {
        if (rightButton) {
            report[0] |= 0x02;
        } else {
            report[0] &= ~0x02;
        }
    }

    public byte getVscroll() {
        return report[5];
    }

    public void setVscroll(byte vscroll) {
        report[5] = (byte) clamp(vscroll, WHEEL_MAX);
    }

    public byte getHscroll() {
        return report[6];
    }

    public void setHscroll(byte hscroll) {
        report[6] = (byte) clamp(hscroll, WHEEL_MAX);
    }

    public void resetMotion() {
        report[1] = 0;
        report[2] = 0;
        report[3] = 0;
        report[4] = 0;
        report[5] = 0;
        report[6] = 0;
    }

    public void reset() {
        report[0] = 0;
        resetMotion();
    }

    private short readShortLe(int offset) {
        return (short) ((report[offset] & 0xFF) | ((report[offset + 1] & 0xFF) << 8));
    }

    private void writeShortLe(int offset, short value) {
        report[offset] = (byte) (value & 0xFF);
        report[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }

    static short clamp(int value, int max) {
        if (value > max) {
            return (short) max;
        }
        if (value < -max) {
            return (short) -max;
        }
        return (short) value;
    }
}
