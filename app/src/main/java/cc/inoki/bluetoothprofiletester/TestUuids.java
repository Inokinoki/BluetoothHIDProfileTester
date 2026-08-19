package cc.inoki.bluetoothprofiletester;

import java.util.UUID;

final class TestUuids {
    /** Standard Serial Port Profile UUID. */
    static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    static final UUID GATT_SERVICE = UUID.fromString("cc1e0001-6b5b-4f7a-9c3d-0b1e5a7e0001");
    static final UUID GATT_CHARACTERISTIC = UUID.fromString("cc1e0002-6b5b-4f7a-9c3d-0b1e5a7e0002");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private TestUuids() {
    }
}
