package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattServer;
import android.bluetooth.BluetoothGattServerCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GATT client (scan / connect / read / write / notify) and a small connectable GATT server.
 */
public class GattController {
    private static final String TAG = "GattController";

    public interface Listener {
        @MainThread
        void onLog(String line);

        @MainThread
        void onScanDevices(List<BluetoothDevice> devices);
    }

    private final Context context;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<String, BluetoothDevice> scanned = new LinkedHashMap<>();

    @Nullable
    private BluetoothLeScanner scanner;
    @Nullable
    private BluetoothGatt gatt;
    @Nullable
    private BluetoothGattCharacteristic clientCharacteristic;
    @Nullable
    private BluetoothGattServer gattServer;
    @Nullable
    private BluetoothLeAdvertiser advertiser;
    @Nullable
    private BluetoothGattCharacteristic serverCharacteristic;
    @Nullable
    private BluetoothDevice serverClient;
    private boolean scanning;
    private boolean advertising;
    private byte[] serverValue = "InokiGATT".getBytes(StandardCharsets.UTF_8);

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            BluetoothDevice device = result.getDevice();
            if (device == null || device.getAddress() == null) {
                return;
            }
            if (scanned.put(device.getAddress(), device) == null) {
                notifyScanDevices();
                log("Found " + BluetoothDevices.label(device));
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            log("Scan failed: " + errorCode);
        }
    };

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                log("GATT connected, discovering services…");
                gatt.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                log("GATT disconnected (status " + status + ")");
                clientCharacteristic = null;
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("Service discovery failed: " + status);
                return;
            }
            clientCharacteristic = null;
            for (BluetoothGattService service : gatt.getServices()) {
                log("Service " + service.getUuid());
                for (BluetoothGattCharacteristic ch : service.getCharacteristics()) {
                    log("  char " + ch.getUuid() + " props=" + props(ch.getProperties()));
                    if (clientCharacteristic == null && isUsable(ch)) {
                        clientCharacteristic = ch;
                    }
                    if (TestUuids.GATT_CHARACTERISTIC.equals(ch.getUuid())) {
                        clientCharacteristic = ch;
                    }
                }
            }
            if (clientCharacteristic != null) {
                log("Using " + clientCharacteristic.getUuid());
            } else {
                log("No readable/writable characteristic found");
            }
        }

        @Override
        public void onCharacteristicRead(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                log("Read " + characteristic.getUuid() + " = " + utf8(characteristic.getValue()));
            } else {
                log("Read failed: " + status);
            }
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic, int status) {
            log(status == BluetoothGatt.GATT_SUCCESS
                    ? "Write ok"
                    : "Write failed: " + status);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            log("Notify " + characteristic.getUuid() + " = " + utf8(characteristic.getValue()));
        }
    };

    private final BluetoothGattServerCallback serverCallback = new BluetoothGattServerCallback() {
        @Override
        public void onConnectionStateChange(BluetoothDevice device, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                serverClient = device;
                log("Central connected: " + BluetoothDevices.label(device));
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (device.equals(serverClient)) {
                    serverClient = null;
                }
                log("Central disconnected: " + BluetoothDevices.label(device));
            }
        }

        @Override
        public void onCharacteristicReadRequest(BluetoothDevice device, int requestId, int offset,
                                                BluetoothGattCharacteristic characteristic) {
            byte[] value = serverValue;
            if (offset > value.length) {
                gattServer.sendResponse(device, requestId, BluetoothGatt.GATT_INVALID_OFFSET, offset, null);
                return;
            }
            byte[] slice = new byte[value.length - offset];
            System.arraycopy(value, offset, slice, 0, slice.length);
            gattServer.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, slice);
            log("Server read by " + BluetoothDevices.label(device));
        }

        @Override
        public void onCharacteristicWriteRequest(BluetoothDevice device, int requestId,
                                                 BluetoothGattCharacteristic characteristic,
                                                 boolean preparedWrite, boolean responseNeeded,
                                                 int offset, byte[] value) {
            if (value != null) {
                serverValue = value;
                characteristic.setValue(value);
                log("Server write from " + BluetoothDevices.label(device) + ": " + utf8(value));
            }
            if (responseNeeded) {
                gattServer.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value);
            }
        }

        @Override
        public void onDescriptorWriteRequest(BluetoothDevice device, int requestId,
                                             BluetoothGattDescriptor descriptor,
                                             boolean preparedWrite, boolean responseNeeded,
                                             int offset, byte[] value) {
            descriptor.setValue(value);
            if (responseNeeded) {
                gattServer.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value);
            }
            log("CCCD written by " + BluetoothDevices.label(device));
        }
    };

    private final AdvertiseCallback advertiseCallback = new AdvertiseCallback() {
        @Override
        public void onStartSuccess(AdvertiseSettings settingsInEffect) {
            advertising = true;
            log("Advertising Inoki GATT service");
        }

        @Override
        public void onStartFailure(int errorCode) {
            advertising = false;
            log("Advertise failed: " + errorCode);
        }
    };

    public GattController(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void startScan() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || adapter.getBluetoothLeScanner() == null) {
            log("BLE scanner is not available");
            return;
        }
        scanned.clear();
        notifyScanDevices();
        scanner = adapter.getBluetoothLeScanner();
        scanning = true;
        scanner.startScan(scanCallback);
        log("Scanning for BLE devices…");
        mainHandler.postDelayed(this::stopScan, 15000);
    }

    public void stopScan() {
        if (!scanning || scanner == null) {
            return;
        }
        scanning = false;
        try {
            scanner.stopScan(scanCallback);
        } catch (Exception e) {
            Log.w(TAG, "stopScan", e);
        }
        log("Scan stopped (" + scanned.size() + " devices)");
    }

    public List<BluetoothDevice> getScannedDevices() {
        return new ArrayList<>(scanned.values());
    }

    public void connect(BluetoothDevice device) {
        stopScan();
        closeClient();
        log("Connecting GATT to " + BluetoothDevices.label(device));
        gatt = device.connectGatt(context, false, gattCallback);
    }

    public void disconnectClient() {
        closeClient();
        log("GATT client closed");
    }

    public void read() {
        if (gatt == null || clientCharacteristic == null) {
            log("Connect and wait for services first");
            return;
        }
        if ((clientCharacteristic.getProperties() & BluetoothGattCharacteristic.PROPERTY_READ) == 0) {
            log("Characteristic is not readable");
            return;
        }
        gatt.readCharacteristic(clientCharacteristic);
    }

    public void write(String text) {
        if (gatt == null || clientCharacteristic == null) {
            log("Connect and wait for services first");
            return;
        }
        int props = clientCharacteristic.getProperties();
        if ((props & (BluetoothGattCharacteristic.PROPERTY_WRITE
                | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) == 0) {
            log("Characteristic is not writable");
            return;
        }
        clientCharacteristic.setValue(text.getBytes(StandardCharsets.UTF_8));
        if ((props & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            clientCharacteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
        } else {
            clientCharacteristic.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        }
        gatt.writeCharacteristic(clientCharacteristic);
    }

    public void subscribe() {
        if (gatt == null || clientCharacteristic == null) {
            log("Connect and wait for services first");
            return;
        }
        BluetoothGattDescriptor cccd = clientCharacteristic.getDescriptor(TestUuids.CCCD);
        if (cccd == null) {
            log("No CCCD on this characteristic");
            return;
        }
        gatt.setCharacteristicNotification(clientCharacteristic, true);
        cccd.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
        gatt.writeDescriptor(cccd);
        log("Subscribed to notifications");
    }

    public void startServer() {
        BluetoothManager manager = (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (manager == null || adapter == null) {
            log("Bluetooth is not available");
            return;
        }
        stopServer();
        gattServer = manager.openGattServer(context, serverCallback);
        BluetoothGattService service = new BluetoothGattService(
                TestUuids.GATT_SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        serverCharacteristic = new BluetoothGattCharacteristic(
                TestUuids.GATT_CHARACTERISTIC,
                BluetoothGattCharacteristic.PROPERTY_READ
                        | BluetoothGattCharacteristic.PROPERTY_WRITE
                        | BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ
                        | BluetoothGattCharacteristic.PERMISSION_WRITE);
        BluetoothGattDescriptor cccd = new BluetoothGattDescriptor(
                TestUuids.CCCD,
                BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE);
        serverCharacteristic.addDescriptor(cccd);
        serverCharacteristic.setValue(serverValue);
        service.addCharacteristic(serverCharacteristic);
        gattServer.addService(service);

        advertiser = adapter.getBluetoothLeAdvertiser();
        if (advertiser == null) {
            log("This phone cannot advertise BLE");
            return;
        }
        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(true)
                .setTimeout(0)
                .build();
        AdvertiseData data = new AdvertiseData.Builder()
                .addServiceUuid(new ParcelUuid(TestUuids.GATT_SERVICE))
                .setIncludeDeviceName(false)
                .build();
        advertiser.startAdvertising(settings, data, advertiseCallback);
        log("GATT server started, service " + TestUuids.GATT_SERVICE);
    }

    public void notifySubscribers(String text) {
        if (gattServer == null || serverCharacteristic == null || serverClient == null) {
            log("No connected central to notify");
            return;
        }
        serverValue = text.getBytes(StandardCharsets.UTF_8);
        serverCharacteristic.setValue(serverValue);
        gattServer.notifyCharacteristicChanged(serverClient, serverCharacteristic, false);
        log("Notified: " + text);
    }

    public void stopServer() {
        if (advertiser != null && advertising) {
            try {
                advertiser.stopAdvertising(advertiseCallback);
            } catch (Exception e) {
                Log.w(TAG, "stopAdvertising", e);
            }
        }
        advertising = false;
        advertiser = null;
        if (gattServer != null) {
            gattServer.close();
            gattServer = null;
        }
        serverCharacteristic = null;
        serverClient = null;
    }

    public void shutdown() {
        stopScan();
        closeClient();
        stopServer();
        mainHandler.removeCallbacksAndMessages(null);
    }

    private void closeClient() {
        if (gatt != null) {
            gatt.disconnect();
            gatt.close();
            gatt = null;
        }
        clientCharacteristic = null;
    }

    private void notifyScanDevices() {
        List<BluetoothDevice> devices = new ArrayList<>(scanned.values());
        mainHandler.post(() -> listener.onScanDevices(devices));
    }

    private void log(String line) {
        Log.i(TAG, line);
        mainHandler.post(() -> listener.onLog(line));
    }

    private static boolean isUsable(BluetoothGattCharacteristic ch) {
        int props = ch.getProperties();
        return (props & (BluetoothGattCharacteristic.PROPERTY_READ
                | BluetoothGattCharacteristic.PROPERTY_WRITE
                | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                | BluetoothGattCharacteristic.PROPERTY_NOTIFY)) != 0;
    }

    private static String props(int properties) {
        StringBuilder builder = new StringBuilder();
        appendProp(builder, properties, BluetoothGattCharacteristic.PROPERTY_READ, "R");
        appendProp(builder, properties, BluetoothGattCharacteristic.PROPERTY_WRITE, "W");
        appendProp(builder, properties, BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE, "Wn");
        appendProp(builder, properties, BluetoothGattCharacteristic.PROPERTY_NOTIFY, "N");
        appendProp(builder, properties, BluetoothGattCharacteristic.PROPERTY_INDICATE, "I");
        return builder.length() == 0 ? "-" : builder.toString();
    }

    private static void appendProp(StringBuilder builder, int properties, int flag, String label) {
        if ((properties & flag) != 0) {
            if (builder.length() > 0) {
                builder.append('|');
            }
            builder.append(label);
        }
    }

    private static String utf8(byte[] value) {
        if (value == null) {
            return "(null)";
        }
        return new String(value, StandardCharsets.UTF_8);
    }
}
