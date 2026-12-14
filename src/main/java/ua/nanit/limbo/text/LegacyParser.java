package ua.nanit.limbo.text;

import lombok.NonNull;
import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses legacy formatted text into {@link Text}.
 * <ul>
 *     <li>{@code &0}-{@code &f}: color, also resets decorations (vanilla behavior)</li>
 *     <li>{@code &k &l &m &n &o}: obfuscated, bold, strikethrough, underlined, italic</li>
 *     <li>{@code &r}: reset</li>
 *     <li>{@code &#RRGGBB} or {@code &x&R&R&G&G&B&B}: RGB color</li>
 * </ul>
 * {@code §} works the same as {@code &}. Unknown codes are kept as text.
 */
@UtilityClass
class LegacyParser {

    static final char SECTION_CHAR = '§';
    private static final char AMPERSAND_CHAR = '&';

    @NonNull
    static Text parse(@NonNull String input) {
        if (input.isEmpty()) {
            return Text.empty();
        }

        List<Text.Segment> segments = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        TextColor color = null;
        int decorations = 0;

        int length = input.length();
        int i = 0;
        while (i < length) {
            char c = input.charAt(i);
            if (!isFormatChar(c) || i + 1 >= length) {
                current.append(c);
                i++;
                continue;
            }

            char code = Character.toLowerCase(input.charAt(i + 1));
            TextColor newColor = null;
            int newDecorations = -1;
            int consumed = 2;

            TextColor named = TextColor.byLegacyCode(code);
            if (named != null) {
                newColor = named;
            } else if (code == '#' && isHex(input, i + 2, 6)) {
                newColor = TextColor.rgb(Integer.parseInt(input.substring(i + 2, i + 8), 16));
                consumed = 8;
            } else if (code == 'x' && isRepeatedHex(input, i + 2)) {
                newColor = TextColor.rgb(Integer.parseInt(repeatedHex(input, i + 2), 16));
                consumed = 14;
            } else if (code == 'r') {
                newDecorations = 0;
            } else {
                int decoration = decorationOf(code);
                if (decoration == 0) {
                    current.append(c);
                    i++;
                    continue;
                }
                newDecorations = decorations | decoration;
            }

            if (!current.isEmpty()) {
                segments.add(new Text.Segment(current.toString(), color, decorations));
                current.setLength(0);
            }

            if (newColor != null) {
                color = newColor;
                decorations = 0;
            } else if (code == 'r') {
                color = null;
                decorations = 0;
            } else {
                decorations = newDecorations;
            }
            i += consumed;
        }

        if (!current.isEmpty()) {
            segments.add(new Text.Segment(current.toString(), color, decorations));
        }
        return segments.isEmpty() ? Text.empty() : new Text(segments);
    }

    private static boolean isFormatChar(char c) {
        return c == AMPERSAND_CHAR || c == SECTION_CHAR;
    }

    private static int decorationOf(char code) {
        return switch (code) {
            case 'k' -> Text.OBFUSCATED;
            case 'l' -> Text.BOLD;
            case 'm' -> Text.STRIKETHROUGH;
            case 'n' -> Text.UNDERLINED;
            case 'o' -> Text.ITALIC;
            default -> 0;
        };
    }

    private static boolean isHex(String input, int start, int count) {
        if (start + count > input.length()) {
            return false;
        }
        for (int i = start; i < start + count; i++) {
            if (Character.digit(input.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    // &x&R&R&G&G&B&B: six (format char + hex digit) pairs
    private static boolean isRepeatedHex(String input, int start) {
        if (start + 12 > input.length()) {
            return false;
        }
        for (int i = start; i < start + 12; i += 2) {
            if (!isFormatChar(input.charAt(i)) || Character.digit(input.charAt(i + 1), 16) < 0) {
                return false;
            }
        }
        return true;
    }

    private static String repeatedHex(String input, int start) {
        StringBuilder hex = new StringBuilder(6);
        for (int i = start; i < start + 12; i += 2) {
            hex.append(input.charAt(i + 1));
        }
        return hex.toString();
    }
}
