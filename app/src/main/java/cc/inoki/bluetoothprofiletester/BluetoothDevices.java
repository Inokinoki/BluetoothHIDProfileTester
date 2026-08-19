package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.util.Log;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

final class BluetoothDevices {
    private static final String TAG = "BluetoothDevices";

    private BluetoothDevices() {
    }

    static String label(@Nullable BluetoothDevice device) {
        if (device == null) {
            return "none";
        }
        String name;
        try {
            name = device.getName();
        } catch (SecurityException e) {
            return device.getAddress();
        }
        if (name != null && !name.isEmpty()) {
            return name;
        }
        return device.getAddress();
    }

    static List<BluetoothDevice> bonded() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return Collections.emptyList();
        }
        try {
            Set<BluetoothDevice> devices = adapter.getBondedDevices();
            if (devices == null || devices.isEmpty()) {
                return Collections.emptyList();
            }
            return new ArrayList<>(devices);
        } catch (SecurityException e) {
            Log.e(TAG, "Missing Bluetooth permission", e);
            return Collections.emptyList();
        }
    }
}
