package cc.inoki.bluetoothprofiletester;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class KeyboardReportTest {
    @Test
    public void packsModifierAndSingleKey() {
        KeyboardReport report = new KeyboardReport();
        report.set(KeyboardReport.MOD_LEFT_SHIFT, HidKeyMap.ENTER);
        byte[] bytes = report.getReport();
        assertEquals(3, bytes.length);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, bytes[0] & 0xFF);
        assertEquals(0, bytes[1]);
        assertEquals(HidKeyMap.ENTER, bytes[2] & 0xFF);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, report.getModifier());
        assertEquals(HidKeyMap.ENTER, report.getKey());
    }

    @Test
    public void mapsUsCharacters() {
        HidKeyMap.KeyStroke letter = HidKeyMap.forCharacter('a');
        assertNotNull(letter);
        assertEquals(KeyboardReport.MOD_NONE, letter.modifier);
        assertEquals(0x04, letter.key);

        HidKeyMap.KeyStroke shifted = HidKeyMap.forCharacter('A');
        assertNotNull(shifted);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, shifted.modifier);
        assertEquals(0x04, shifted.key);

        HidKeyMap.KeyStroke question = HidKeyMap.forCharacter('?');
        assertNotNull(question);
        assertEquals(KeyboardReport.MOD_LEFT_SHIFT, question.modifier);
        assertEquals(0x38, question.key);

        assertNull(HidKeyMap.forCharacter('你'));
    }
}
