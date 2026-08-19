package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHeadset;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Read-only view of classic audio profiles. Third-party apps cannot usually initiate A2DP/HFP
 * connects; they can inspect state and call a few Headset APIs.
 */
public class AudioProfileMonitor {
    public interface Listener {
        @MainThread
        void onReport(String report);
    }

    private final Context context;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    @Nullable
    private BluetoothA2dp a2dp;
    @Nullable
    private BluetoothHeadset headset;
    private boolean started;

    private final BluetoothProfile.ServiceListener profileListener = new BluetoothProfile.ServiceListener() {
        @Override
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (profile == BluetoothProfile.A2DP) {
                a2dp = (BluetoothA2dp) proxy;
            } else if (profile == BluetoothProfile.HEADSET) {
                headset = (BluetoothHeadset) proxy;
            }
            refresh();
        }

        @Override
        public void onServiceDisconnected(int profile) {
            if (profile == BluetoothProfile.A2DP) {
                a2dp = null;
            } else if (profile == BluetoothProfile.HEADSET) {
                headset = null;
            }
        }
    };

    public AudioProfileMonitor(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (started) {
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            listener.onReport("No Bluetooth adapter");
            return;
        }
        started = true;
        adapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP);
        adapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET);
        refresh();
    }

    public void stop() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null) {
            if (a2dp != null) {
                adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp);
            }
            if (headset != null) {
                adapter.closeProfileProxy(BluetoothProfile.HEADSET, headset);
            }
        }
        a2dp = null;
        headset = null;
        started = false;
    }

    public void refresh() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("Adapter: ").append(adapter.isEnabled() ? "ON" : "OFF").append('\n');
        builder.append("A2DP: ").append(ProfileNames.state(adapter.getProfileConnectionState(BluetoothProfile.A2DP))).append('\n');
        builder.append("HFP/HSP: ").append(ProfileNames.state(adapter.getProfileConnectionState(BluetoothProfile.HEADSET))).append('\n');
        builder.append("HID Device: ").append(ProfileNames.state(adapter.getProfileConnectionState(BluetoothProfile.HID_DEVICE))).append('\n');
        builder.append("GATT: ").append(ProfileNames.state(adapter.getProfileConnectionState(BluetoothProfile.GATT))).append('\n');
        builder.append('\n');
        builder.append("Third-party apps can actively test HID Device, GATT, and SPP.\n");
        builder.append("A2DP/HFP can be observed here; connect/disconnect is done in system Bluetooth settings.\n");
        builder.append("HID Host, PAN, PBAP, MAP, SAP need privileged/system APIs.\n\n");

        List<BluetoothDevice> bonded = BluetoothDevices.bonded();
        if (bonded.isEmpty()) {
            builder.append("No paired devices.\n");
        } else {
            for (BluetoothDevice device : bonded) {
                builder.append(BluetoothDevices.label(device)).append('\n');
                builder.append("  ").append(device.getAddress()).append('\n');
                builder.append("  A2DP ").append(stateOf(a2dp, device)).append('\n');
                builder.append("  HFP  ").append(stateOf(headset, device)).append('\n');
                builder.append('\n');
            }
        }
        String report = builder.toString();
        mainHandler.post(() -> listener.onReport(report));
    }

    public boolean startVoiceRecognition() {
        if (headset == null) {
            return false;
        }
        List<BluetoothDevice> connected = headset.getConnectedDevices();
        if (connected.isEmpty()) {
            return false;
        }
        return headset.startVoiceRecognition(connected.get(0));
    }

    public boolean stopVoiceRecognition() {
        if (headset == null) {
            return false;
        }
        List<BluetoothDevice> connected = headset.getConnectedDevices();
        if (connected.isEmpty()) {
            return false;
        }
        return headset.stopVoiceRecognition(connected.get(0));
    }

    private static String stateOf(@Nullable BluetoothProfile profile, BluetoothDevice device) {
        if (profile == null) {
            return "proxy not ready";
        }
        return ProfileNames.state(profile.getConnectionState(device));
    }
}
