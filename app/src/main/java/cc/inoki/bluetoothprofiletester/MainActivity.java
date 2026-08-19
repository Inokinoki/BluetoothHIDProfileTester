package cc.inoki.bluetoothprofiletester;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements HidController.Listener {
    private static final int REQUEST_PERMISSIONS = 1;
    private static final int REQUEST_ENABLE_BT = 2;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusView = findViewById(R.id.status_text);
        hostSpinner = findViewById(R.id.host_spinner);
        connectButton = findViewById(R.id.connect_button);
        disconnectButton = findViewById(R.id.disconnect_button);
        airMouseSwitch = findViewById(R.id.air_mouse_switch);
        invertYSwitch = findViewById(R.id.invert_y_switch);
        sensitivityBar = findViewById(R.id.sensitivity_bar);
        sensitivityValue = findViewById(R.id.sensitivity_value);
        touchpad = findViewById(R.id.touchpad);
        keyboardInput = findViewById(R.id.keyboard_input);

        hostAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new ArrayList<>());
        hostAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        hostSpinner.setAdapter(hostAdapter);

        hidController = new HidController(this, this);
        airMouse = new AirMouse(this, (dx, dy) -> hidController.move(dx, dy));

        bindControls();
        updateConnectionButtons(false, false);

        if (!airMouse.hasSensor()) {
            airMouseSwitch.setEnabled(false);
            airMouseSwitch.setText(R.string.air_mouse_unavailable);
        }

        if (hasRequiredPermissions()) {
            startBluetooth();
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_PERMISSIONS);
        }
    }

    private void bindControls() {
        findViewById(R.id.refresh_button).setOnClickListener(v -> refreshHosts());
        connectButton.setOnClickListener(v -> connectSelectedHost());
        disconnectButton.setOnClickListener(v -> hidController.disconnect());

        bindHoldButton(R.id.left_button, true);
        bindHoldButton(R.id.right_button, false);

        findViewById(R.id.dx_minus_button).setOnClickListener(v -> hidController.move((short) -NUDGE, (short) 0));
        findViewById(R.id.dx_plus_button).setOnClickListener(v -> hidController.move((short) NUDGE, (short) 0));
        findViewById(R.id.dy_minus_button).setOnClickListener(v -> hidController.move((short) 0, (short) -NUDGE));
        findViewById(R.id.dy_plus_button).setOnClickListener(v -> hidController.move((short) 0, (short) NUDGE));
        findViewById(R.id.scroll_up_button).setOnClickListener(v -> hidController.scroll((byte) SCROLL_STEP, (byte) 0));
        findViewById(R.id.scroll_down_button).setOnClickListener(v -> hidController.scroll((byte) -SCROLL_STEP, (byte) 0));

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
        findViewById(R.id.calibrate_button).setOnClickListener(v -> airMouse.calibrate());

        findViewById(R.id.send_text_button).setOnClickListener(v -> {
            String text = keyboardInput.getText().toString();
            if (text.isEmpty()) {
                toast(getString(R.string.toast_empty_text));
                return;
            }
            hidController.sendText(text);
        });

        bindKey(R.id.key_esc, HidKeyMap.ESCAPE);
        bindKey(R.id.key_tab, HidKeyMap.TAB);
        bindKey(R.id.key_enter, HidKeyMap.ENTER);
        bindKey(R.id.key_backspace, HidKeyMap.BACKSPACE);
        bindKey(R.id.key_left, HidKeyMap.LEFT);
        bindKey(R.id.key_down, HidKeyMap.DOWN);
        bindKey(R.id.key_up, HidKeyMap.UP);
        bindKey(R.id.key_right, HidKeyMap.RIGHT);
    }

    private void bindHoldButton(int id, boolean left) {
        findViewById(id).setOnTouchListener((v, event) -> {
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

    private void bindKey(int id, int hidUsage) {
        findViewById(id).setOnClickListener(v -> hidController.tapKey(KeyboardReport.MOD_NONE, hidUsage));
    }

    private void onAirMouseToggled(CompoundButton button, boolean enabled) {
        airMouse.setEnabled(enabled);
        if (enabled) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void applySensitivity(int progress) {
        int value = Math.max(1, progress);
        float speed = value * 130f;
        airMouse.setSpeed(speed);
        sensitivityValue.setText(getString(R.string.sensitivity_value, value));
    }

    private void startBluetooth() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            statusView.setText(R.string.status_no_adapter);
            return;
        }
        if (!adapter.isEnabled()) {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST_ENABLE_BT);
            return;
        }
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

    private boolean hasRequiredPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onStatus(String message) {
        statusView.setText(message);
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
        updateConnectionButtons(hidController.isRegistered(), connected);
        if (connected && device != null) {
            statusView.setTextColor(ContextCompat.getColor(this, R.color.status_ok));
        } else {
            statusView.setTextColor(ContextCompat.getColor(this, R.color.status_warn));
        }
    }

    private void updateConnectionButtons(boolean registered, boolean connected) {
        connectButton.setEnabled(registered && !connected && !hosts.isEmpty());
        disconnectButton.setEnabled(connected);
        hostSpinner.setEnabled(!connected);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startBluetooth();
        } else if (requestCode == REQUEST_PERMISSIONS) {
            statusView.setText(R.string.status_permission_denied);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ENABLE_BT && resultCode == RESULT_OK) {
            hidController.start();
            refreshHosts();
        } else if (requestCode == REQUEST_ENABLE_BT) {
            statusView.setText(R.string.status_bluetooth_off);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (airMouse.isEnabled()) {
            airMouse.setEnabled(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (airMouseSwitch.isChecked() && airMouse.hasSensor()) {
            airMouse.setEnabled(true);
        }
    }

    @Override
    protected void onDestroy() {
        airMouse.setEnabled(false);
        hidController.stop();
        super.onDestroy();
    }
}
