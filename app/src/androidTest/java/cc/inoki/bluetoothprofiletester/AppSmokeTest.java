package cc.inoki.bluetoothprofiletester;

import android.content.Context;
import android.content.Intent;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.rules.ActivityScenarioRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayout;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

/**
 * Device smoke tests: the activity and each profile tab inflate without Bluetooth.
 */
@RunWith(AndroidJUnit4.class)
public class AppSmokeTest {
    @Rule
    public final ActivityScenarioRule<MainActivity> scenario =
            new ActivityScenarioRule<>(smokeIntent());

    private static Intent smokeIntent() {
        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_SKIP_BLUETOOTH_SETUP, true);
        return intent;
    }

    @Test
    public void appIdIsTheHidTester() {
        Context appContext = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals("cc.inoki.bluetoothprofiletester", appContext.getPackageName());
    }

    @Test
    public void fourProfileTabsExist() {
        scenario.getScenario().onActivity(activity -> {
            TabLayout tabs = activity.findViewById(R.id.tabs);
            ViewPager2 pager = activity.findViewById(R.id.pager);
            assertNotNull(tabs);
            assertNotNull(pager);
            assertEquals(ProfilePagerAdapter.PAGE_COUNT, tabs.getTabCount());
            assertEquals(activity.getString(R.string.tab_hid), String.valueOf(tabs.getTabAt(0).getText()));
            assertEquals(activity.getString(R.string.tab_gatt), String.valueOf(tabs.getTabAt(1).getText()));
            assertEquals(activity.getString(R.string.tab_spp), String.valueOf(tabs.getTabAt(2).getText()));
            assertEquals(activity.getString(R.string.tab_status), String.valueOf(tabs.getTabAt(3).getText()));
        });
    }

    @Test
    public void hidTabShowsPointerControls() {
        onView(withId(R.id.left_button)).check(matches(isDisplayed()));
        onView(withId(R.id.touchpad)).check(matches(isDisplayed()));
        onView(withId(R.id.connect_button)).check(matches(isDisplayed()));
        onView(withId(R.id.air_mouse_switch)).check(matches(isDisplayed()));
    }

    @Test
    public void eachProfileTabInflatesItsPrimaryAction() {
        onView(withId(R.id.left_button)).check(matches(isDisplayed()));

        openPage(ProfilePagerAdapter.PAGE_GATT);
        onView(withId(R.id.gatt_scan_button)).check(matches(isDisplayed()));
        onView(withId(R.id.gatt_advertise_button)).check(matches(isDisplayed()));

        openPage(ProfilePagerAdapter.PAGE_SPP);
        onView(withId(R.id.spp_listen_button)).check(matches(isDisplayed()));
        onView(withId(R.id.spp_connect_button)).check(matches(isDisplayed()));

        openPage(ProfilePagerAdapter.PAGE_STATUS);
        onView(withId(R.id.profiles_refresh_button)).check(matches(isDisplayed()));
        onView(withId(R.id.voice_start_button)).check(matches(isDisplayed()));
    }

    private void openPage(int page) {
        scenario.getScenario().onActivity(activity -> {
            ViewPager2 pager = activity.findViewById(R.id.pager);
            assertNotNull(pager);
            pager.setCurrentItem(page, false);
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        onView(withId(R.id.pager)).check((view, e) -> {
            if (e != null) {
                throw e;
            }
            assertEquals(page, ((ViewPager2) view).getCurrentItem());
        });
    }
}
