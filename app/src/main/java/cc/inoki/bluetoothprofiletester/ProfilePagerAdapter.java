package cc.inoki.bluetoothprofiletester;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

class ProfilePagerAdapter extends FragmentStateAdapter {
    static final int PAGE_HID = 0;
    static final int PAGE_GATT = 1;
    static final int PAGE_SPP = 2;
    static final int PAGE_STATUS = 3;
    static final int PAGE_COUNT = 4;

    ProfilePagerAdapter(@NonNull FragmentActivity activity) {
        super(activity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        switch (position) {
            case PAGE_GATT:
                return new GattFragment();
            case PAGE_SPP:
                return new SppFragment();
            case PAGE_STATUS:
                return new ProfilesFragment();
            case PAGE_HID:
            default:
                return new HidFragment();
        }
    }

    @Override
    public int getItemCount() {
        return PAGE_COUNT;
    }
}
