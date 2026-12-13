package ua.nanit.limbo.configuration;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal INI parser working directly over the raw bytes.
 * <ul>
 *     <li>Comments with {@code ;} or {@code #} (full line, or inline after a whitespace)</li>
 *     <li>Sections {@code [name]}, nested with dots: {@code [netty.threads]}</li>
 *     <li>Values: quoted strings ({@code "..."} / {@code '...'} with escapes), arrays {@code [a, b, c]}
 *     (may span several lines and be nested), booleans, integers ({@link Integer}/{@link Long}),
 *     decimals ({@link Double}) and plain strings</li>
 * </ul>
 * Only the final values are allocated as {@link String}: keys, section names and strings.
 * Booleans and integers are parsed straight from the bytes.
 */
public final class IniParser {
    private static final byte[] TRUE = {'t', 'r', 'u', 'e'};
    private static final byte[] FALSE = {'f', 'a', 'l', 's', 'e'};

    private byte[] buffer;
    private int index;
    private int length;
    private byte[] scratch;

    public @NotNull ConfigSection parse(final byte @NotNull [] buffer) {
        this.buffer = buffer;
        this.length = buffer.length;
        this.index = hasBom(buffer) ? 3 : 0;

        final Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> current = root;

        try {
            while (true) {
                skipBlank();
                if (index >= length) {
                    break;
                }
                final byte b = buffer[index];
                if (b == '#' || b == ';') {
                    skipLine();
                    continue;
                }
                if (b == '[') {
                    current = parseSection(root);
                } else {
                    parseEntry(current);
                }
                endLine();
            }
        } finally {
            this.buffer = null;
            this.scratch = null;
        }
        return new ConfigSection(root);
    }

    private @NotNull Map<String, Object> parseSection(final @NotNull Map<String, Object> root) {
        index++; // '['
        Map<String, Object> section = root;

        while (true) {
            skipSpaces();
            final int start = index;
            int end = index;
            byte c = 0;
            while (index < length && (c = buffer[index]) != '.' && c != ']' && c != '\n' && c != '\r') {
                index++;
                if (!isSpace(c)) end = index;
            }
            if (end == start) {
                throw error("Empty section name");
            }
            section = child(section, string(start, end));

            if (index >= length || (c != '.' && c != ']')) {
                throw error("Unterminated section, expected ']'");
            }
            index++;
            if (c == ']') {
                return section;
            }
        }
    }

    @SuppressWarnings("unchecked")
    private @NotNull Map<String, Object> child(final @NotNull Map<String, Object> parent, final @NotNull String name) {
        final Object value = parent.get(name);
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        if (value != null) {
            throw error("Section '" + name + "' is already defined as a value");
        }
        final Map<String, Object> section = new LinkedHashMap<>();
        parent.put(name, section);
        return section;
    }

    private void parseEntry(final @NotNull Map<String, Object> section) {
        final int start = index;
        int end = index;
        byte c;
        while (index < length && (c = buffer[index]) != '=') {
            if (c == '\n' || c == '\r') {
                throw error("Expected '=' after key");
            }
            index++;
            if (!isSpace(c)) end = index;
        }
        if (index >= length) {
            throw error("Expected '=' after key");
        }
        if (end == start) {
            throw error("Empty key");
        }
        final String key = string(start, end);
        index++; // '='
        skipSpaces();

        final @NotNull Object value = parseValue(false);
        if (section.get(key) instanceof Map) {
            throw error("Key '" + key + "' is already defined as a section");
        }
        section.put(key, value);
    }

    /** After a section or entry only spaces and a comment may remain on the line. */
    private void endLine() {
        skipSpaces();
        if (index >= length) return;
        final byte c = buffer[index];
        if (c == '\n' || c == '\r' || c == '#' || c == ';') {
            skipLine();
            return;
        }
        throw error("Unexpected character '" + (char) c + "'");
    }

    private @NotNull Object parseValue(final boolean inArray) {
        if (index >= length) {
            if (inArray) throw error("Unterminated array, expected ']'");
            return "";
        }
        final byte c = buffer[index];
        if (c == '"' || c == '\'') {
            return parseQuoted(c);
        }
        if (c == '[') {
            return parseArray();
        }
        return parseBare(inArray);
    }

    private @NotNull List<Object> parseArray() {
        index++; // '['
        final List<Object> list = new ArrayList<>();

        while (true) {
            skipArrayBlank();
            if (index >= length) {
                throw error("Unterminated array, expected ']'");
            }
            if (buffer[index] == ']') {
                index++;
                return list;
            }

            list.add(parseValue(true));

            skipArrayBlank();
            if (index >= length) {
                throw error("Unterminated array, expected ']'");
            }
            final byte c = buffer[index++];
            if (c == ']') {
                return list;
            }
            if (c != ',') {
                index--;
                throw error("Expected ',' or ']' in array");
            }
        }
    }

    private @NotNull Object parseQuoted(final byte quote) {
        final int start = ++index;
        boolean escaped = false;

        while (index < length) {
            final byte c = buffer[index];
            if (c == quote) break;
            if (c == '\n' || c == '\r') {
                throw error("Unterminated string");
            }
            if (c == '\\') {
                escaped = true;
                index += 2;
            } else {
                index++;
            }
        }
        if (index >= length) {
            throw error("Unterminated string");
        }

        final int end = index++;
        return escaped ? unescape(start, end) : string(start, end);
    }

    private @NotNull String unescape(final int start, final int end) {
        final int size = end - start;
        if (scratch == null || scratch.length < size) {
            scratch = new byte[Math.max(size, 64)];
        }
        int n = 0;
        for (int i = start; i < end; i++) {
            byte c = buffer[i];
            if (c == '\\') {
                c = switch (buffer[++i]) {
                    case 'n' -> '\n';
                    case 't' -> '\t';
                    case 'r' -> '\r';
                    case '0' -> 0;
                    default -> buffer[i]; // \\ \" \' and any other char as-is
                };
            }
            scratch[n++] = c;
        }
        return new String(scratch, 0, n, StandardCharsets.UTF_8);
    }

    private @NotNull Object parseBare(final boolean inArray) {
        final int start = index;
        int end = index;

        while (index < length) {
            final byte c = buffer[index];
            if (c == '\n' || c == '\r') break;
            if (inArray && (c == ',' || c == ']')) break;
            if ((c == '#' || c == ';') && (index == start || isSpace(buffer[index - 1]))) break;
            index++;
            if (!isSpace(c)) end = index;
        }
        return convert(start, end);
    }

    private @NotNull Object convert(final int start, final int end) {
        if (start == end) return "";
        if (equalsIgnoreCase(start, end, TRUE)) return Boolean.TRUE;
        if (equalsIgnoreCase(start, end, FALSE)) return Boolean.FALSE;

        final Object number = parseNumber(start, end);
        return number != null ? number : string(start, end);
    }

    /**
     * Integers are accumulated directly from the bytes; only decimals or
     * out-of-range integers need a (latin-1, cheap) String for {@link Double#parseDouble}.
     */
    private @Nullable Object parseNumber(final int start, final int end) {
        int i = start;
        final byte first = buffer[i];
        final boolean negative = first == '-';
        if (negative || first == '+') i++;

        long value = 0;
        boolean digits = false;
        boolean decimal = false;
        boolean overflow = false;

        for (; i < end && isDigit(buffer[i]); i++) {
            final int digit = buffer[i] - '0';
            if (value > (Long.MAX_VALUE - digit) / 10) {
                overflow = true;
            } else if (!overflow) {
                value = value * 10 + digit;
            }
            digits = true;
        }

        if (i < end && buffer[i] == '.') {
            decimal = true;
            for (i++; i < end && isDigit(buffer[i]); i++) {
                digits = true;
            }
        }
        if (!digits) return null;

        if (i < end && (buffer[i] == 'e' || buffer[i] == 'E')) {
            decimal = true;
            i++;
            if (i < end && (buffer[i] == '-' || buffer[i] == '+')) i++;
            final int expStart = i;
            while (i < end && isDigit(buffer[i])) i++;
            if (i == expStart) return null;
        }
        if (i != end) return null;

        if (!decimal && !overflow) {
            final long signed = negative ? -value : value;
            if (signed >= Integer.MIN_VALUE && signed <= Integer.MAX_VALUE) {
                return (int) signed;
            }
            return signed;
        }
        return Double.parseDouble(new String(buffer, start, end - start, StandardCharsets.ISO_8859_1));
    }

    private void skipSpaces() {
        while (index < length && isSpace(buffer[index])) index++;
    }

    private void skipBlank() {
        byte c;
        while (index < length && ((c = buffer[index]) == ' ' || c == '\t' || c == '\n' || c == '\r')) index++;
    }

    /** Whitespace, newlines and comments are allowed between array elements. */
    private void skipArrayBlank() {
        while (true) {
            skipBlank();
            if (index < length && (buffer[index] == '#' || buffer[index] == ';')) {
                skipLine();
            } else {
                return;
            }
        }
    }

    private void skipLine() {
        while (index < length && buffer[index++] != '\n');
    }

    private boolean equalsIgnoreCase(final int start, final int end, final byte[] lowercase) {
        if (end - start != lowercase.length) return false;
        for (int i = 0; i < lowercase.length; i++) {
            if ((buffer[start + i] | 0x20) != lowercase[i]) return false;
        }
        return true;
    }

    private String string(final int start, final int end) {
        return new String(buffer, start, end - start, StandardCharsets.UTF_8);
    }

    private IllegalArgumentException error(final String message) {
        int line = 1;
        final int limit = Math.min(index, length);
        for (int i = 0; i < limit; i++) {
            if (buffer[i] == '\n') line++;
        }
        return new IllegalArgumentException("Invalid INI at line " + line + ": " + message);
    }

    private static boolean hasBom(final byte[] b) {
        return b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF;
    }

    private static boolean isSpace(final byte c) {
        return c == ' ' || c == '\t';
    }

    private static boolean isDigit(final byte c) {
        return c >= '0' && c <= '9';
    }
}
