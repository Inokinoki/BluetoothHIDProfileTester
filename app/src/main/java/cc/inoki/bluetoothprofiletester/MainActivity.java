package cc.inoki.bluetoothprofiletester;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;

public class MainActivity extends AppCompatActivity {
    static final String EXTRA_SKIP_BLUETOOTH_SETUP = "skip_bluetooth_setup";

    private static final int REQUEST_PERMISSIONS = 1;
    private static final int REQUEST_ENABLE_BT = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ViewPager2 pager = findViewById(R.id.pager);
        TabLayout tabs = findViewById(R.id.tabs);
        pager.setAdapter(new ProfilePagerAdapter(this));
        pager.setOffscreenPageLimit(ProfilePagerAdapter.PAGE_COUNT - 1);
        new TabLayoutMediator(tabs, pager, (tab, position) -> {
            switch (position) {
                case ProfilePagerAdapter.PAGE_GATT:
                    tab.setText(R.string.tab_gatt);
                    break;
                case ProfilePagerAdapter.PAGE_SPP:
                    tab.setText(R.string.tab_spp);
                    break;
                case ProfilePagerAdapter.PAGE_STATUS:
                    tab.setText(R.string.tab_status);
                    break;
                case ProfilePagerAdapter.PAGE_HID:
                default:
                    tab.setText(R.string.tab_hid);
                    break;
            }
        }).attach();

        if (skipBluetoothSetup()) {
            return;
        }

        if (hasRequiredPermissions()) {
            enableBluetooth();
        } else {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
            }, REQUEST_PERMISSIONS);
        }
    }

    private boolean skipBluetoothSetup() {
        Intent intent = getIntent();
        return intent != null && intent.getBooleanExtra(EXTRA_SKIP_BLUETOOTH_SETUP, false);
    }

    private boolean hasRequiredPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void enableBluetooth() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            return;
        }
        if (!adapter.isEnabled()) {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST_ENABLE_BT);
            return;
        }
        markBluetoothReady();
    }

    private void markBluetoothReady() {
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            notifyFragment(fragment);
        }
    }

    private void notifyFragment(Fragment fragment) {
        if (fragment instanceof HidFragment) {
            ((HidFragment) fragment).onBluetoothReady();
        } else if (fragment instanceof GattFragment) {
            ((GattFragment) fragment).onBluetoothReady();
        } else if (fragment instanceof SppFragment) {
            ((SppFragment) fragment).onBluetoothReady();
        } else if (fragment instanceof ProfilesFragment) {
            ((ProfilesFragment) fragment).onBluetoothReady();
        }
        for (Fragment child : fragment.getChildFragmentManager().getFragments()) {
            notifyFragment(child);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            for (int result : grantResults) {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    enableBluetooth();
                    return;
                }
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_ENABLE_BT && resultCode == RESULT_OK) {
            markBluetoothReady();
        }
    }
}
