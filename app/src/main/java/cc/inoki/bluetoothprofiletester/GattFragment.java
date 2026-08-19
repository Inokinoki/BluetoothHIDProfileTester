package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothDevice;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

public class GattFragment extends Fragment implements GattController.Listener {
    private GattController controller;
    private Spinner deviceSpinner;
    private TextView logView;
    private EditText writeInput;
    private final List<BluetoothDevice> devices = new ArrayList<>();
    private ArrayAdapter<String> deviceAdapter;
    private final StringBuilder log = new StringBuilder();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_gatt, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        deviceSpinner = view.findViewById(R.id.gatt_device_spinner);
        logView = view.findViewById(R.id.gatt_log);
        writeInput = view.findViewById(R.id.gatt_write_input);
        deviceAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, new ArrayList<>());
        deviceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        deviceSpinner.setAdapter(deviceAdapter);
        controller = new GattController(requireContext(), this);

        view.findViewById(R.id.gatt_scan_button).setOnClickListener(v -> controller.startScan());
        view.findViewById(R.id.gatt_connect_button).setOnClickListener(v -> {
            int index = deviceSpinner.getSelectedItemPosition();
            if (index < 0 || index >= devices.size()) {
                Toast.makeText(requireContext(), R.string.toast_scan_first, Toast.LENGTH_SHORT).show();
                return;
            }
            controller.connect(devices.get(index));
        });
        view.findViewById(R.id.gatt_read_button).setOnClickListener(v -> controller.read());
        view.findViewById(R.id.gatt_write_button).setOnClickListener(v ->
                controller.write(writeInput.getText().toString()));
        view.findViewById(R.id.gatt_subscribe_button).setOnClickListener(v -> controller.subscribe());
        view.findViewById(R.id.gatt_disconnect_button).setOnClickListener(v -> controller.disconnectClient());
        view.findViewById(R.id.gatt_advertise_button).setOnClickListener(v -> controller.startServer());
        view.findViewById(R.id.gatt_notify_button).setOnClickListener(v -> {
            String text = writeInput.getText().toString();
            controller.notifySubscribers(text.isEmpty() ? "ping" : text);
        });
        view.findViewById(R.id.gatt_stop_server_button).setOnClickListener(v -> controller.stopServer());
    }

    void onBluetoothReady() {
        // Scanning waits for an explicit button press.
    }

    @Override
    public void onLog(String line) {
        if (logView == null) {
            return;
        }
        if (log.length() > 4000) {
            log.delete(0, log.length() - 3000);
        }
        log.append(line).append('\n');
        logView.setText(log.toString());
    }

    @Override
    public void onScanDevices(List<BluetoothDevice> found) {
        if (deviceAdapter == null) {
            return;
        }
        devices.clear();
        devices.addAll(found);
        deviceAdapter.clear();
        if (found.isEmpty()) {
            deviceAdapter.add(getString(R.string.no_ble_devices));
        } else {
            for (BluetoothDevice device : found) {
                deviceAdapter.add(BluetoothDevices.label(device) + "  " + device.getAddress());
            }
        }
        deviceAdapter.notifyDataSetChanged();
    }

    @Override
    public void onDestroyView() {
        if (controller != null) {
            controller.shutdown();
        }
        super.onDestroyView();
    }
}
