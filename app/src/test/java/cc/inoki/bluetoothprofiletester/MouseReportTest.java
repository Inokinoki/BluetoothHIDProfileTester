package cc.inoki.bluetoothprofiletester;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MouseReportTest {
    @Test
    public void packsLittleEndianAxesAndButtons() {
        MouseReport report = new MouseReport();
        report.setLeftButton(true);
        report.setRightButton(true);
        report.setDx((short) -20);
        report.setDy((short) 300);
        report.setVscroll((byte) -3);
        report.setHscroll((byte) 4);

        byte[] bytes = report.getReport();
        assertEquals(7, bytes.length);
        assertEquals(0x03, bytes[0] & 0xFF);
        assertEquals(0xEC, bytes[1] & 0xFF);
        assertEquals(0xFF, bytes[2] & 0xFF);
        assertEquals(0x2C, bytes[3] & 0xFF);
        assertEquals(0x01, bytes[4] & 0xFF);
        assertEquals((byte) -3, bytes[5]);
        assertEquals((byte) 4, bytes[6]);

        assertEquals(-20, report.getDx());
        assertEquals(300, report.getDy());
        assertEquals((byte) -3, report.getVscroll());
        assertEquals((byte) 4, report.getHscroll());
        assertTrue(report.getLeftButton());
        assertTrue(report.getRightButton());
    }

    @Test
    public void clampsAxesAndClearsButtonsIndependently() {
        MouseReport report = new MouseReport();
        report.setDx((short) 4000);
        report.setDy((short) -4000);
        assertEquals(MouseReport.AXIS_MAX, report.getDx());
        assertEquals(-MouseReport.AXIS_MAX, report.getDy());

        report.setLeftButton(true);
        report.setRightButton(true);
        report.setLeftButton(false);
        assertFalse(report.getLeftButton());
        assertTrue(report.getRightButton());

        report.resetMotion();
        assertEquals(0, report.getDx());
        assertEquals(0, report.getDy());
        assertTrue(report.getRightButton());
    }
}
