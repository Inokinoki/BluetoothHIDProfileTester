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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

public class SppFragment extends Fragment implements SppController.Listener {
    private SppController controller;
    private Spinner deviceSpinner;
    private TextView statusView;
    private TextView logView;
    private EditText input;
    private final List<BluetoothDevice> devices = new ArrayList<>();
    private ArrayAdapter<String> deviceAdapter;
    private final StringBuilder log = new StringBuilder();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_spp, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        deviceSpinner = view.findViewById(R.id.spp_device_spinner);
        statusView = view.findViewById(R.id.spp_status);
        logView = view.findViewById(R.id.spp_log);
        input = view.findViewById(R.id.spp_input);
        deviceAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, new ArrayList<>());
        deviceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        deviceSpinner.setAdapter(deviceAdapter);
        controller = new SppController(this);
        refreshDevices();

        view.findViewById(R.id.spp_listen_button).setOnClickListener(v -> controller.listen());
        view.findViewById(R.id.spp_connect_button).setOnClickListener(v -> {
            int index = deviceSpinner.getSelectedItemPosition();
            if (index < 0 || index >= devices.size()) {
                Toast.makeText(requireContext(), R.string.toast_select_host, Toast.LENGTH_SHORT).show();
                return;
            }
            controller.connect(devices.get(index));
        });
        view.findViewById(R.id.spp_close_button).setOnClickListener(v -> controller.close());
        view.findViewById(R.id.spp_send_button).setOnClickListener(v ->
                controller.send(input.getText().toString()));
    }

    void onBluetoothReady() {
        refreshDevices();
    }

    private void refreshDevices() {
        if (deviceAdapter == null) {
            return;
        }
        devices.clear();
        devices.addAll(BluetoothDevices.bonded());
        deviceAdapter.clear();
        if (devices.isEmpty()) {
            deviceAdapter.add(getString(R.string.no_paired_devices));
        } else {
            for (BluetoothDevice device : devices) {
                deviceAdapter.add(BluetoothDevices.label(device));
            }
        }
        deviceAdapter.notifyDataSetChanged();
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
    public void onConnected(boolean connected) {
        if (statusView == null || getContext() == null) {
            return;
        }
        statusView.setText(connected ? R.string.spp_connected : R.string.spp_disconnected);
        statusView.setTextColor(ContextCompat.getColor(requireContext(),
                connected ? R.color.status_ok : R.color.status_warn));
    }

    @Override
    public void onDestroyView() {
        if (controller != null) {
            controller.shutdown();
        }
        super.onDestroyView();
    }
}
