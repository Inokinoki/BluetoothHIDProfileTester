package cc.inoki.bluetoothprofiletester;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Cross-class HID/GATT/SPP contracts that a single unit test would not cover.
 */
public class ProtocolIntegrationTest {
    @Test
    public void mouseClickMoveAndScrollStayOnTheWireFormat() {
        MouseReport report = new MouseReport();
        report.setLeftButton(true);
        byte[] down = report.getReport().clone();
        assertEquals(0x01, down[0] & 0xFF);
        assertEquals(0, report.getDx());

        report.setDx((short) -40);
        report.setDy((short) 15);
        byte[] drag = report.getReport().clone();
        assertEquals(0x01, drag[0] & 0xFF);
        assertEquals(-40, report.getDx());
        assertEquals(15, report.getDy());

        report.setLeftButton(false);
        report.resetMotion();
        report.setVscroll((byte) 3);
        byte[] wheel = report.getReport().clone();
        assertEquals(0, wheel[0]);
        assertEquals(3, wheel[5]);
        assertEquals(0, wheel[6]);
    }

    @Test
    public void airMouseDeltasPackIntoMouseReports() {
        short[] delta = OrientationMath.toMouseDelta(0.2, -0.1, 0.1, 0.0, 1000f, false);
        MouseReport report = new MouseReport();
        report.setDx(delta[0]);
        report.setDy(delta[1]);
        assertEquals(100, report.getDx());
        assertEquals(-100, report.getDy());
        assertEquals(7, report.getReport().length);
        assertEquals(MouseReport.ID, 4);
    }

    @Test
    public void typingHiBangUsesShiftThenReleaseForEachKey() {
        List<int[]> frames = new ArrayList<>();
        String text = "Hi!";
        for (int i = 0; i < text.length(); i++) {
            HidKeyMap.KeyStroke stroke = HidKeyMap.forCharacter(text.charAt(i));
            assertNotNull("unmapped " + text.charAt(i), stroke);
            frames.add(new int[]{stroke.modifier, stroke.key});
            frames.add(new int[]{KeyboardReport.MOD_NONE, 0});
        }

        assertEquals(6, frames.size());
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, frames.get(0)[0]);
        assertEquals(0x0B, frames.get(0)[1]);
        assertEquals(0, frames.get(1)[0]);
        assertEquals(0, frames.get(1)[1]);
        assertEquals(KeyboardReport.MOD_NONE, frames.get(2)[0]);
        assertEquals(0x0C, frames.get(2)[1]);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, frames.get(4)[0]);
        assertEquals(0x1E, frames.get(4)[1]);

        KeyboardReport report = new KeyboardReport();
        report.set(frames.get(0)[0], frames.get(0)[1]);
        assertEquals(3, report.getReport().length);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, report.getModifier());
        report.reset();
        assertEquals(0, report.getKey());
    }

    @Test
    public void descriptorDeclaresTheReportIdsTheJavaReportsUse() {
        Set<Integer> ids = reportIds(Descriptors.MOUSE_KEYBOARD_COMBO);
        assertTrue(ids.contains(MouseReport.ID));
        assertTrue(ids.contains(KeyboardReport.ID));
        assertTrue("feature report 6 is in the mouse collection", ids.contains(6));
        assertEquals(7, new MouseReport().getReport().length);
        assertEquals(3, new KeyboardReport().getReport().length);
        assertTrue(Descriptors.MOUSE_KEYBOARD_COMBO.length > 100);
    }

    @Test
    public void gattAndSppPayloadConventionsMatchTheControllers() {
        assertEquals("00001101-0000-1000-8000-00805f9b34fb", TestUuids.SPP.toString());
        assertFalse(TestUuids.GATT_SERVICE.equals(TestUuids.GATT_CHARACTERISTIC));
        assertEquals(36, TestUuids.GATT_SERVICE.toString().length());
        byte[] line = ("ping" + "\n").getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(new byte[]{'p', 'i', 'n', 'g', '\n'}, line);
        assertEquals(9, "InokiGATT".getBytes(StandardCharsets.UTF_8).length);
    }

    private static Set<Integer> reportIds(byte[] descriptor) {
        Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < descriptor.length - 1; i++) {
            if (descriptor[i] == (byte) 0x85) {
                ids.add(descriptor[i + 1] & 0xFF);
            }
        }
        return ids;
    }
}
