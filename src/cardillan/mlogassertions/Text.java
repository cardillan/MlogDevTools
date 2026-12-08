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

    /** Splits a search query into lower-case tokens using spaces as separators. */
    public static String[] searchTokens(String search) {
        if (search == null) return new String[0];
        String query = search.trim();
        return query.isEmpty() ? new String[0] : query.toLowerCase().split("\\s+");
    }

    /** @return true if text contains any of the lower-case tokens as a substring, ignoring case. */
    public static boolean containsAnyToken(String text, String[] tokens) {
        if (tokens.length == 0) return true;
        String lower = text.toLowerCase();
        for (String token : tokens) {
            if (lower.contains(token)) return true;
        }
        return false;
    }
}
