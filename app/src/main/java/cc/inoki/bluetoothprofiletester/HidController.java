package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppQosSettings;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Registers this phone as a Bluetooth HID combo device and sends mouse/keyboard reports to a host.
 */
public class HidController {
    private static final String TAG = "HidController";

    public interface Listener {
        @MainThread
        void onStatus(String message);

        @MainThread
        void onRegistered(boolean registered);

        @MainThread
        void onConnectionChanged(@Nullable BluetoothDevice device, boolean connected);
    }

    private final Context context;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MouseReport mouseReport = new MouseReport();
    private final KeyboardReport keyboardReport = new KeyboardReport();
    private final Object reportLock = new Object();

    private final BluetoothHidDeviceAppSdpSettings sdpSettings =
            new BluetoothHidDeviceAppSdpSettings(
                    "InokiHID",
                    "Inoki's HID profile tester",
                    "Inoki",
                    BluetoothHidDevice.SUBCLASS1_COMBO,
                    Descriptors.MOUSE_KEYBOARD_COMBO);

    private final BluetoothHidDeviceAppQosSettings qosSettings =
            new BluetoothHidDeviceAppQosSettings(
                    BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
                    800, 9, 0, 11250,
                    BluetoothHidDeviceAppQosSettings.MAX);

    @Nullable
    private BluetoothHidDevice hidDevice;
    @Nullable
    private BluetoothDevice hostDevice;
    private boolean registered;
    private boolean started;

    private final BluetoothHidDevice.Callback hidCallback = new BluetoothHidDevice.Callback() {
        @Override
        public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean registered) {
            super.onAppStatusChanged(pluggedDevice, registered);
            HidController.this.registered = registered;
            postStatus(registered ? "HID app registered" : "HID app unregistered");
            mainHandler.post(() -> listener.onRegistered(registered));
            if (registered && pluggedDevice != null && hidDevice != null) {
                int state = hidDevice.getConnectionState(pluggedDevice);
                if (state != BluetoothProfile.STATE_CONNECTED
                        && state != BluetoothProfile.STATE_CONNECTING) {
                    hidDevice.connect(pluggedDevice);
                }
            }
        }

        @Override
        public void onConnectionStateChanged(BluetoothDevice device, int state) {
            super.onConnectionStateChanged(device, state);
            if (state == BluetoothProfile.STATE_CONNECTED) {
                hostDevice = device;
                postStatus("Connected to " + deviceLabel(device));
                mainHandler.post(() -> listener.onConnectionChanged(device, true));
            } else {
                if (state == BluetoothProfile.STATE_CONNECTING) {
                    postStatus("Connecting to " + deviceLabel(device) + "…");
                } else if (state == BluetoothProfile.STATE_DISCONNECTING) {
                    postStatus("Disconnecting…");
                } else {
                    hostDevice = null;
                    postStatus("Disconnected");
                    mainHandler.post(() -> listener.onConnectionChanged(device, false));
                }
            }
        }

        @Override
        public void onGetReport(BluetoothDevice device, byte type, byte id, int bufferSize) {
            super.onGetReport(device, type, id, bufferSize);
            if (hidDevice == null) {
                return;
            }
            if (type != BluetoothHidDevice.REPORT_TYPE_INPUT) {
                hidDevice.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ);
                return;
            }
            byte[] payload = copyReport(id);
            if (payload == null) {
                hidDevice.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID);
            } else {
                hidDevice.replyReport(device, type, id, payload);
            }
        }

        @Override
        public void onSetReport(BluetoothDevice device, byte type, byte id, byte[] data) {
            super.onSetReport(device, type, id, data);
            if (hidDevice != null) {
                hidDevice.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS);
            }
        }
    };

    private final BluetoothProfile.ServiceListener profileListener =
            new BluetoothProfile.ServiceListener() {
                @Override
                public void onServiceConnected(int profile, BluetoothProfile proxy) {
                    if (profile != BluetoothProfile.HID_DEVICE) {
                        return;
                    }
                    hidDevice = (BluetoothHidDevice) proxy;
                    boolean ok = hidDevice.registerApp(
                            sdpSettings, null, qosSettings, context.getMainExecutor(), hidCallback);
                    postStatus(ok ? "Registering HID app…" : "Failed to register HID app");
                }

                @Override
                public void onServiceDisconnected(int profile) {
                    if (profile == BluetoothProfile.HID_DEVICE) {
                        hidDevice = null;
                        registered = false;
                        hostDevice = null;
                        postStatus("HID service disconnected");
                        mainHandler.post(() -> {
                            listener.onRegistered(false);
                            listener.onConnectionChanged(null, false);
                        });
                    }
                }
            };

    public HidController(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    @MainThread
    public void start() {
        if (started) {
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            listener.onStatus("This device has no Bluetooth adapter");
            return;
        }
        if (!adapter.isEnabled()) {
            listener.onStatus("Bluetooth is turned off");
            return;
        }
        started = true;
        boolean ok = adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE);
        if (!ok) {
            started = false;
            listener.onStatus("HID Device profile is not supported on this phone");
        } else {
            listener.onStatus("Waiting for HID service…");
        }
    }

    @MainThread
    public void stop() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (hidDevice != null) {
            if (hostDevice != null) {
                hidDevice.disconnect(hostDevice);
            }
            if (registered) {
                hidDevice.unregisterApp();
            }
            if (adapter != null) {
                adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice);
            }
        }
        hidDevice = null;
        hostDevice = null;
        registered = false;
        started = false;
    }

    public boolean isRegistered() {
        return registered;
    }

    public boolean isConnected() {
        return hostDevice != null;
    }

    @Nullable
    public BluetoothDevice getHostDevice() {
        return hostDevice;
    }

    public List<BluetoothDevice> getBondedDevices() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return Collections.emptyList();
        }
        try {
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            if (bonded == null || bonded.isEmpty()) {
                return Collections.emptyList();
            }
            return new ArrayList<>(bonded);
        } catch (SecurityException e) {
            Log.e(TAG, "Missing Bluetooth permission", e);
            return Collections.emptyList();
        }
    }

    @MainThread
    public void connect(BluetoothDevice device) {
        if (hidDevice == null || !registered) {
            listener.onStatus("HID app is not registered yet");
            return;
        }
        boolean ok = hidDevice.connect(device);
        postStatus(ok ? "Connecting to " + deviceLabel(device) + "…"
                : "Connect request was rejected");
    }

    @MainThread
    public void disconnect() {
        if (hidDevice == null || hostDevice == null) {
            return;
        }
        hidDevice.disconnect(hostDevice);
    }

    public void setLeftButton(boolean down) {
        synchronized (reportLock) {
            mouseReport.setLeftButton(down);
            sendMouseLocked();
        }
    }

    public void setRightButton(boolean down) {
        synchronized (reportLock) {
            mouseReport.setRightButton(down);
            sendMouseLocked();
        }
    }

    public void clickLeft() {
        setLeftButton(true);
        mainHandler.postDelayed(() -> setLeftButton(false), 30);
    }

    public void clickRight() {
        setRightButton(true);
        mainHandler.postDelayed(() -> setRightButton(false), 30);
    }

    public void move(short dx, short dy) {
        if (dx == 0 && dy == 0) {
            return;
        }
        synchronized (reportLock) {
            mouseReport.setDx(dx);
            mouseReport.setDy(dy);
            sendMouseLocked();
            mouseReport.resetMotion();
        }
    }

    public void scroll(byte vertical, byte horizontal) {
        if (vertical == 0 && horizontal == 0) {
            return;
        }
        synchronized (reportLock) {
            mouseReport.setVscroll(vertical);
            mouseReport.setHscroll(horizontal);
            sendMouseLocked();
            mouseReport.resetMotion();
        }
    }

    public void sendKey(int modifier, int key) {
        synchronized (reportLock) {
            keyboardReport.set(modifier, key);
            sendKeyboardLocked();
        }
    }

    public void releaseKeys() {
        sendKey(KeyboardReport.MOD_NONE, 0);
    }

    public void tapKey(int modifier, int key) {
        sendKey(modifier, key);
        mainHandler.postDelayed(this::releaseKeys, 20);
    }

    public void sendText(String text) {
        sendTextFrom(text, 0);
    }

    private void sendTextFrom(String text, int index) {
        if (index >= text.length()) {
            return;
        }
        HidKeyMap.KeyStroke stroke = HidKeyMap.forCharacter(text.charAt(index));
        if (stroke != null) {
            tapKey(stroke.modifier, stroke.key);
        }
        mainHandler.postDelayed(() -> sendTextFrom(text, index + 1), 40);
    }

    private void sendMouseLocked() {
        if (hidDevice == null || hostDevice == null) {
            return;
        }
        byte[] payload = mouseReport.getReport().clone();
        if (!hidDevice.sendReport(hostDevice, MouseReport.ID, payload)) {
            Log.e(TAG, "Mouse report was not sent");
        }
    }

    private void sendKeyboardLocked() {
        if (hidDevice == null || hostDevice == null) {
            return;
        }
        byte[] payload = keyboardReport.getReport().clone();
        if (!hidDevice.sendReport(hostDevice, KeyboardReport.ID, payload)) {
            Log.e(TAG, "Keyboard report was not sent");
        }
    }

    @Nullable
    private byte[] copyReport(byte id) {
        synchronized (reportLock) {
            if (id == MouseReport.ID) {
                return mouseReport.getReport().clone();
            }
            if (id == KeyboardReport.ID) {
                return keyboardReport.getReport().clone();
            }
            return null;
        }
    }

    private void postStatus(String message) {
        Log.i(TAG, message);
        mainHandler.post(() -> listener.onStatus(message));
    }

    static String deviceLabel(BluetoothDevice device) {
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
}
