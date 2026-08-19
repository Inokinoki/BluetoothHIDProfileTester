package cc.inoki.bluetoothprofiletester;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

public class HidFragment extends Fragment implements HidController.Listener {
    private static final int NUDGE = 80;
    private static final int SCROLL_STEP = 3;

    private HidController hidController;
    private AirMouse airMouse;

    private TextView statusView;
    private Spinner hostSpinner;
    private Button connectButton;
    private Button disconnectButton;
    private SwitchCompat airMouseSwitch;
    private SwitchCompat invertYSwitch;
    private SeekBar sensitivityBar;
    private TextView sensitivityValue;
    private TouchpadView touchpad;
    private EditText keyboardInput;

    private final List<BluetoothDevice> hosts = new ArrayList<>();
    private ArrayAdapter<String> hostAdapter;
    private boolean started;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_hid, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        statusView = view.findViewById(R.id.status_text);
        hostSpinner = view.findViewById(R.id.host_spinner);
        connectButton = view.findViewById(R.id.connect_button);
        disconnectButton = view.findViewById(R.id.disconnect_button);
        airMouseSwitch = view.findViewById(R.id.air_mouse_switch);
        invertYSwitch = view.findViewById(R.id.invert_y_switch);
        sensitivityBar = view.findViewById(R.id.sensitivity_bar);
        sensitivityValue = view.findViewById(R.id.sensitivity_value);
        touchpad = view.findViewById(R.id.touchpad);
        keyboardInput = view.findViewById(R.id.keyboard_input);

        hostAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, new ArrayList<>());
        hostAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        hostSpinner.setAdapter(hostAdapter);

        hidController = new HidController(requireContext(), this);
        airMouse = new AirMouse(requireContext(), (dx, dy) -> hidController.move(dx, dy));

        bindControls(view);
        updateConnectionButtons(false, false);

        if (!airMouse.hasSensor()) {
            airMouseSwitch.setEnabled(false);
            airMouseSwitch.setText(R.string.air_mouse_unavailable);
        }
        tryStart();
    }

    private void bindControls(View view) {
        view.findViewById(R.id.refresh_button).setOnClickListener(v -> refreshHosts());
        connectButton.setOnClickListener(v -> connectSelectedHost());
        disconnectButton.setOnClickListener(v -> hidController.disconnect());

        bindHoldButton(view.findViewById(R.id.left_button), true);
        bindHoldButton(view.findViewById(R.id.right_button), false);

        view.findViewById(R.id.dx_minus_button).setOnClickListener(v -> hidController.move((short) -NUDGE, (short) 0));
        view.findViewById(R.id.dx_plus_button).setOnClickListener(v -> hidController.move((short) NUDGE, (short) 0));
        view.findViewById(R.id.dy_minus_button).setOnClickListener(v -> hidController.move((short) 0, (short) -NUDGE));
        view.findViewById(R.id.dy_plus_button).setOnClickListener(v -> hidController.move((short) 0, (short) NUDGE));
        view.findViewById(R.id.scroll_up_button).setOnClickListener(v -> hidController.scroll((byte) SCROLL_STEP, (byte) 0));
        view.findViewById(R.id.scroll_down_button).setOnClickListener(v -> hidController.scroll((byte) -SCROLL_STEP, (byte) 0));

        touchpad.setListener(new TouchpadView.Listener() {
            @Override
            public void onMove(short dx, short dy) {
                hidController.move(dx, dy);
            }

            @Override
            public void onScroll(byte vertical) {
                hidController.scroll(vertical, (byte) 0);
            }

            @Override
            public void onLeftClick() {
                hidController.clickLeft();
            }
        });

        sensitivityBar.setMax(20);
        sensitivityBar.setProgress(10);
        applySensitivity(10);
        sensitivityBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                applySensitivity(progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        airMouseSwitch.setOnCheckedChangeListener(this::onAirMouseToggled);
        invertYSwitch.setOnCheckedChangeListener((button, checked) -> airMouse.setInvertY(checked));
        view.findViewById(R.id.calibrate_button).setOnClickListener(v -> airMouse.calibrate());

        view.findViewById(R.id.send_text_button).setOnClickListener(v -> {
            String text = keyboardInput.getText().toString();
            if (text.isEmpty()) {
                toast(getString(R.string.toast_empty_text));
                return;
            }
            hidController.sendText(text);
        });

        bindKey(view, R.id.key_esc, HidKeyMap.ESCAPE);
        bindKey(view, R.id.key_tab, HidKeyMap.TAB);
        bindKey(view, R.id.key_enter, HidKeyMap.ENTER);
        bindKey(view, R.id.key_backspace, HidKeyMap.BACKSPACE);
        bindKey(view, R.id.key_left, HidKeyMap.LEFT);
        bindKey(view, R.id.key_down, HidKeyMap.DOWN);
        bindKey(view, R.id.key_up, HidKeyMap.UP);
        bindKey(view, R.id.key_right, HidKeyMap.RIGHT);
    }

    private void bindHoldButton(View button, boolean left) {
        button.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.setPressed(true);
                if (left) {
                    hidController.setLeftButton(true);
                } else {
                    hidController.setRightButton(true);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.setPressed(false);
                if (left) {
                    hidController.setLeftButton(false);
                } else {
                    hidController.setRightButton(false);
                }
                if (action == MotionEvent.ACTION_UP) {
                    v.performClick();
                }
                return true;
            }
            return false;
        });
    }

    private void bindKey(View root, int id, int hidUsage) {
        root.findViewById(id).setOnClickListener(v -> hidController.tapKey(KeyboardReport.MOD_NONE, hidUsage));
    }

    private void onAirMouseToggled(CompoundButton button, boolean enabled) {
        airMouse.setEnabled(enabled);
        if (getActivity() == null) {
            return;
        }
        if (enabled) {
            requireActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            requireActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void applySensitivity(int progress) {
        int value = Math.max(1, progress);
        airMouse.setSpeed(value * 130f);
        sensitivityValue.setText(getString(R.string.sensitivity_value, value));
    }

    void onBluetoothReady() {
        tryStart();
    }

    private void tryStart() {
        if (started || hidController == null || getContext() == null) {
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            statusView.setText(R.string.status_no_adapter);
            return;
        }
        if (!adapter.isEnabled()) {
            statusView.setText(R.string.status_bluetooth_off);
            return;
        }
        started = true;
        hidController.start();
        refreshHosts();
    }

    private void refreshHosts() {
        hosts.clear();
        hosts.addAll(hidController.getBondedDevices());
        List<String> labels = new ArrayList<>();
        for (BluetoothDevice device : hosts) {
            labels.add(HidController.deviceLabel(device));
        }
        hostAdapter.clear();
        if (labels.isEmpty()) {
            hostAdapter.add(getString(R.string.no_paired_devices));
            connectButton.setEnabled(false);
        } else {
            hostAdapter.addAll(labels);
            connectButton.setEnabled(hidController.isRegistered() && !hidController.isConnected());
        }
        hostAdapter.notifyDataSetChanged();
    }

    private void connectSelectedHost() {
        int index = hostSpinner.getSelectedItemPosition();
        if (index < 0 || index >= hosts.size()) {
            toast(getString(R.string.toast_select_host));
            return;
        }
        hidController.connect(hosts.get(index));
    }

    @Override
    public void onStatus(String message) {
        if (statusView != null) {
            statusView.setText(message);
        }
    }

    @Override
    public void onRegistered(boolean registered) {
        updateConnectionButtons(registered, hidController.isConnected());
        if (registered) {
            refreshHosts();
        }
    }

    @Override
    public void onConnectionChanged(@Nullable BluetoothDevice device, boolean connected) {
        if (getContext() == null) {
            return;
        }
        updateConnectionButtons(hidController.isRegistered(), connected);
        if (connected && device != null) {
            statusView.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_ok));
        } else {
            statusView.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_warn));
        }
    }

    private void updateConnectionButtons(boolean registered, boolean connected) {
        if (connectButton == null) {
            return;
        }
        connectButton.setEnabled(registered && !connected && !hosts.isEmpty());
        disconnectButton.setEnabled(connected);
        hostSpinner.setEnabled(!connected);
    }

    private void toast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (airMouse != null && airMouse.isEnabled()) {
            airMouse.setEnabled(false);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        tryStart();
        if (airMouseSwitch != null && airMouseSwitch.isChecked() && airMouse != null && airMouse.hasSensor()) {
            airMouse.setEnabled(true);
        }
    }

    @Override
    public void onDestroyView() {
        if (airMouse != null) {
            airMouse.setEnabled(false);
        }
        if (hidController != null) {
            hidController.stop();
            started = false;
        }
        super.onDestroyView();
    }
}
