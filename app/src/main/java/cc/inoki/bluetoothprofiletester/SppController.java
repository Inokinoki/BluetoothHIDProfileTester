package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Classic Bluetooth Serial Port Profile over RFCOMM.
 */
public class SppController {
    private static final String TAG = "SppController";
    private static final String SDP_NAME = "InokiSPP";

    public interface Listener {
        @MainThread
        void onLog(String line);

        @MainThread
        void onConnected(boolean connected);
    }

    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newCachedThreadPool();

    @Nullable
    private BluetoothServerSocket serverSocket;
    @Nullable
    private BluetoothSocket socket;
    @Nullable
    private OutputStream output;
    private volatile boolean running;

    public SppController(Listener listener) {
        this.listener = listener;
    }

    public void listen() {
        close();
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            log("No Bluetooth adapter");
            return;
        }
        try {
            serverSocket = adapter.listenUsingRfcommWithServiceRecord(SDP_NAME, TestUuids.SPP);
        } catch (IOException | SecurityException e) {
            log("Listen failed: " + e.getMessage());
            return;
        }
        running = true;
        log("SPP listening as " + SDP_NAME + " (" + TestUuids.SPP + ")");
        executor.execute(() -> {
            try {
                BluetoothSocket accepted = serverSocket.accept();
                attach(accepted, "Incoming connection from " + BluetoothDevices.label(accepted.getRemoteDevice()));
            } catch (IOException e) {
                if (running) {
                    log("Accept failed: " + e.getMessage());
                }
            }
        });
    }

    public void connect(BluetoothDevice device) {
        close();
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null) {
            adapter.cancelDiscovery();
        }
        running = true;
        log("Connecting SPP to " + BluetoothDevices.label(device));
        executor.execute(() -> {
            BluetoothSocket outgoing;
            try {
                outgoing = device.createRfcommSocketToServiceRecord(TestUuids.SPP);
                outgoing.connect();
                attach(outgoing, "SPP connected to " + BluetoothDevices.label(device));
            } catch (IOException | SecurityException e) {
                log("Connect failed: " + e.getMessage());
                mainHandler.post(() -> listener.onConnected(false));
            }
        });
    }

    public void send(String text) {
        OutputStream stream = output;
        if (stream == null) {
            log("Not connected");
            return;
        }
        executor.execute(() -> {
            try {
                stream.write((text + "\n").getBytes(StandardCharsets.UTF_8));
                stream.flush();
                log("Sent: " + text);
            } catch (IOException e) {
                log("Send failed: " + e.getMessage());
            }
        });
    }

    public void close() {
        running = false;
        BluetoothServerSocket server = serverSocket;
        serverSocket = null;
        if (server != null) {
            try {
                server.close();
            } catch (IOException ignored) {
            }
        }
        BluetoothSocket current = socket;
        socket = null;
        output = null;
        if (current != null) {
            try {
                current.close();
            } catch (IOException ignored) {
            }
        }
        mainHandler.post(() -> listener.onConnected(false));
    }

    public void shutdown() {
        close();
        executor.shutdownNow();
    }

    private void attach(BluetoothSocket connected, String message) throws IOException {
        socket = connected;
        output = connected.getOutputStream();
        InputStream input = connected.getInputStream();
        mainHandler.post(() -> {
            listener.onConnected(true);
            listener.onLog(message);
        });
        byte[] buffer = new byte[512];
        try {
            while (running) {
                int read = input.read(buffer);
                if (read < 0) {
                    break;
                }
                String chunk = new String(buffer, 0, read, StandardCharsets.UTF_8);
                log("Received: " + chunk.trim());
            }
        } catch (IOException e) {
            if (running) {
                log("SPP read error: " + e.getMessage());
            }
        }
        log("SPP stream closed");
        mainHandler.post(() -> listener.onConnected(false));
    }

    private void log(String line) {
        Log.i(TAG, line);
        mainHandler.post(() -> listener.onLog(line));
    }
}
