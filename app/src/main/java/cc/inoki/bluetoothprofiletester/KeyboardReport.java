package cc.inoki.bluetoothprofiletester;

/**
 * HID keyboard input report (Report ID {@link #ID}) matching {@link Descriptors#MOUSE_KEYBOARD_COMBO}.
 *
 * <pre>
 * byte 0 : modifier bits (LCtrl, LShift, LAlt, LGUI, RCtrl, RShift, RAlt, RGUI)
 * byte 1 : reserved
 * byte 2 : single key usage (this descriptor is 1KRO, not 6KRO)
 * </pre>
 */
public class KeyboardReport {
    public static final int ID = 8;

    public static final int MOD_NONE = 0;
    public static final int MOD_LEFT_CTRL = 1 << 0;
    public static final int MOD_LEFT_SHIFT = 1 << 1;
    public static final int MOD_LEFT_ALT = 1 << 2;
    public static final int MOD_LEFT_GUI = 1 << 3;

    private final byte[] report = new byte[3];

    public byte[] getReport() {
        return report;
    }

    public int getModifier() {
        return report[0] & 0xFF;
    }

    public int getKey() {
        return report[2] & 0xFF;
    }

    public void set(int modifier, int key) {
        report[0] = (byte) (modifier & 0xFF);
        report[1] = 0;
        report[2] = (byte) (key & 0xFF);
    }

    public void reset() {
        set(MOD_NONE, 0);
    }
}
