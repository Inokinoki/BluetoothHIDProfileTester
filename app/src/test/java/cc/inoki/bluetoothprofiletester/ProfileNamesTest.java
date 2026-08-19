package cc.inoki.bluetoothprofiletester;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ProfileNamesTest {
    @Test
    public void namesKnownProfiles() {
        assertEquals("HID Device", ProfileNames.of(ProfileNames.HID_DEVICE));
        assertEquals("GATT", ProfileNames.of(ProfileNames.GATT));
        assertEquals("HFP/HSP", ProfileNames.of(ProfileNames.HEADSET));
        assertEquals("A2DP", ProfileNames.of(ProfileNames.A2DP));
        assertEquals("HID Host (system)", ProfileNames.of(ProfileNames.HID_HOST));
        assertEquals("profile 99", ProfileNames.of(99));
    }

    @Test
    public void connectionStates() {
        assertEquals("CONNECTED", ProfileNames.state(ProfileNames.STATE_CONNECTED));
        assertEquals("DISCONNECTED", ProfileNames.state(ProfileNames.STATE_DISCONNECTED));
        assertEquals("UNKNOWN(8)", ProfileNames.state(8));
    }

    @Test
    public void thirdPartyTestableSet() {
        assertTrue(ProfileNames.isThirdPartyTestable(ProfileNames.HID_DEVICE));
        assertTrue(ProfileNames.isThirdPartyTestable(ProfileNames.GATT));
        assertTrue(ProfileNames.isThirdPartyTestable(ProfileNames.A2DP));
        assertFalse(ProfileNames.isThirdPartyTestable(ProfileNames.HID_HOST));
        assertFalse(ProfileNames.isThirdPartyTestable(ProfileNames.SAP));
        assertFalse(ProfileNames.isThirdPartyTestable(ProfileNames.PAN));
    }

    @Test
    public void sppUuidIsTheStandardSerialPort() {
        assertEquals("00001101-0000-1000-8000-00805f9b34fb", TestUuids.SPP.toString());
    }
}
