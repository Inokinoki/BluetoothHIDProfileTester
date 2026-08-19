package cc.inoki.bluetoothprofiletester;

/**
 * Human-readable names for {@code BluetoothProfile} ids and connection states.
 * Numeric values match the public Android constants so this class can be unit-tested
 * without the Android SDK.
 */
public final class ProfileNames {
    public static final int HEADSET = 1;
    public static final int A2DP = 2;
    public static final int HEALTH = 3;
    public static final int HID_HOST = 4;
    public static final int PAN = 5;
    public static final int GATT = 7;
    public static final int GATT_SERVER = 8;
    public static final int SAP = 10;
    public static final int HID_DEVICE = 19;
    public static final int HEARING_AID = 21;

    public static final int STATE_DISCONNECTED = 0;
    public static final int STATE_CONNECTING = 1;
    public static final int STATE_CONNECTED = 2;
    public static final int STATE_DISCONNECTING = 3;

    private ProfileNames() {
    }

    public static String of(int profile) {
        switch (profile) {
            case HEADSET:
                return "HFP/HSP";
            case A2DP:
                return "A2DP";
            case HEALTH:
                return "HDP (removed)";
            case HID_HOST:
                return "HID Host (system)";
            case PAN:
                return "PAN (system)";
            case GATT:
                return "GATT";
            case GATT_SERVER:
                return "GATT server";
            case SAP:
                return "SAP (system)";
            case HID_DEVICE:
                return "HID Device";
            case HEARING_AID:
                return "Hearing Aid";
            default:
                return "profile " + profile;
        }
    }

    public static String state(int state) {
        switch (state) {
            case STATE_DISCONNECTED:
                return "DISCONNECTED";
            case STATE_CONNECTING:
                return "CONNECTING";
            case STATE_CONNECTED:
                return "CONNECTED";
            case STATE_DISCONNECTING:
                return "DISCONNECTING";
            default:
                return "UNKNOWN(" + state + ")";
        }
    }

    public static boolean isThirdPartyTestable(int profile) {
        return profile == HEADSET
                || profile == A2DP
                || profile == GATT
                || profile == GATT_SERVER
                || profile == HID_DEVICE
                || profile == HEARING_AID;
    }
}
