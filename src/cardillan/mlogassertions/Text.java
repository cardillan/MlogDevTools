package cardillan.mlogassertions;

import java.util.Arrays;

/** Helpers for the text operations that require a newer Android API than the mod supports. */
public final class Text {
    private Text() {
    }

    /** Equivalent to {@code "0".repeat(count)}, which is only available from Android 13. */
    public static String zeros(int count) {
        if (count <= 0) return "";
        char[] chars = new char[count];
        Arrays.fill(chars, '0');
        return new String(chars);
    }

    /** Equivalent to {@code text.isBlank()}, which is only available from Android 13. */
    public static boolean isBlank(CharSequence text) {
        if (text == null) return true;
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) return false;
        }
        return true;
    }
}
