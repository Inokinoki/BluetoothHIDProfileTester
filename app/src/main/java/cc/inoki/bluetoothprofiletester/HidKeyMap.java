package cc.inoki.bluetoothprofiletester;

/**
 * US-English HID keyboard usages for the combo descriptor (logical max 0x65).
 */
public final class HidKeyMap {
    public static final int ENTER = 0x28;
    public static final int ESCAPE = 0x29;
    public static final int BACKSPACE = 0x2A;
    public static final int TAB = 0x2B;
    public static final int SPACE = 0x2C;
    public static final int RIGHT = 0x4F;
    public static final int LEFT = 0x50;
    public static final int DOWN = 0x51;
    public static final int UP = 0x52;

    private HidKeyMap() {
    }

    /**
     * Maps a character to a HID usage. Returns {@code null} when the character is not on a US
     * QWERTY keyboard.
     */
    public static KeyStroke forCharacter(char character) {
        Integer unshifted = unshiftedUsage(character);
        if (unshifted != null) {
            return new KeyStroke(KeyboardReport.MOD_NONE, unshifted);
        }
        Integer shifted = shiftedUsage(character);
        if (shifted != null) {
            return new KeyStroke(KeyboardReport.MOD_LEFT_SHIFT, shifted);
        }
        return null;
    }

    public static final class KeyStroke {
        public final int modifier;
        public final int key;

        public KeyStroke(int modifier, int key) {
            this.modifier = modifier;
            this.key = key;
        }
    }

    private static Integer unshiftedUsage(char character) {
        if (character >= 'a' && character <= 'z') {
            return 0x04 + (character - 'a');
        }
        if (character >= '1' && character <= '9') {
            return 0x1E + (character - '1');
        }
        switch (character) {
            case '0':
                return 0x27;
            case ' ':
                return SPACE;
            case '-':
                return 0x2D;
            case '=':
                return 0x2E;
            case '[':
                return 0x2F;
            case ']':
                return 0x30;
            case '\\':
                return 0x31;
            case ';':
                return 0x33;
            case '\'':
                return 0x34;
            case '`':
                return 0x35;
            case ',':
                return 0x36;
            case '.':
                return 0x37;
            case '/':
                return 0x38;
            case '\n':
                return ENTER;
            case '\t':
                return TAB;
            default:
                return null;
        }
    }

    private static Integer shiftedUsage(char character) {
        if (character >= 'A' && character <= 'Z') {
            return 0x04 + (character - 'A');
        }
        switch (character) {
            case '!':
                return 0x1E;
            case '@':
                return 0x1F;
            case '#':
                return 0x20;
            case '$':
                return 0x21;
            case '%':
                return 0x22;
            case '^':
                return 0x23;
            case '&':
                return 0x24;
            case '*':
                return 0x25;
            case '(':
                return 0x26;
            case ')':
                return 0x27;
            case '_':
                return 0x2D;
            case '+':
                return 0x2E;
            case '{':
                return 0x2F;
            case '}':
                return 0x30;
            case '|':
                return 0x31;
            case ':':
                return 0x33;
            case '"':
                return 0x34;
            case '~':
                return 0x35;
            case '<':
                return 0x36;
            case '>':
                return 0x37;
            case '?':
                return 0x38;
            default:
                return null;
        }
    }
}
