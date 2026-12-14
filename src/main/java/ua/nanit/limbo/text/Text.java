package ua.nanit.limbo.text;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Immutable chat text: a flat list of segments, each with its own color and decorations.
 * Built from legacy formatted strings ({@code &a}, {@code &l}, {@code &#RRGGBB}) or plain text.
 */
public final class Text {

    public static final int BOLD = 1;
    public static final int ITALIC = 1 << 1;
    public static final int UNDERLINED = 1 << 2;
    public static final int STRIKETHROUGH = 1 << 3;
    public static final int OBFUSCATED = 1 << 4;

    private static final Text EMPTY = new Text(List.of());

    private final List<Segment> segments;

    Text(@NonNull List<Segment> segments) {
        this.segments = List.copyOf(segments);
    }

    @NonNull
    public static Text empty() {
        return EMPTY;
    }

    /**
     * Plain text without formatting. Legacy codes are not parsed.
     */
    @NonNull
    public static Text plain(@NonNull String text) {
        return text.isEmpty() ? EMPTY : new Text(List.of(new Segment(text, null, 0)));
    }

    @NonNull
    public static Text of(@NonNull String text, @NonNull TextColor color) {
        return text.isEmpty() ? EMPTY : new Text(List.of(new Segment(text, color, 0)));
    }

    /**
     * Parses a legacy formatted string. Both {@code &} and {@code §} work as format char.
     */
    @NonNull
    public static Text legacy(@NonNull String text) {
        return LegacyParser.parse(text);
    }

    @NonNull
    public List<Segment> segments() {
        return segments;
    }

    public boolean isEmpty() {
        return segments.isEmpty();
    }

    /**
     * Text without any formatting, for logs
     */
    @NonNull
    public String toPlain() {
        StringBuilder builder = new StringBuilder();
        for (Segment segment : segments) {
            builder.append(segment.text());
        }
        return builder.toString();
    }

    /**
     * Legacy string with {@code §} codes. RGB colors become the nearest named color.
     */
    @NonNull
    public String toLegacy() {
        StringBuilder builder = new StringBuilder();
        TextColor currentColor = null;
        int currentDecorations = 0;

        for (Segment segment : segments) {
            TextColor color = segment.color() != null ? segment.color().nearestNamed() : null;
            int decorations = segment.decorations();

            // A color code (or reset) is the only way to turn decorations off
            boolean dropsDecorations = (currentDecorations & ~decorations) != 0;
            if (!java.util.Objects.equals(color, currentColor) || dropsDecorations) {
                builder.append(LegacyParser.SECTION_CHAR).append(color != null ? color.legacyCode() : 'r');
                currentColor = color;
                currentDecorations = 0;
            }

            int added = decorations & ~currentDecorations;
            appendDecorationCodes(builder, added);
            currentDecorations |= added;

            builder.append(segment.text());
        }
        return builder.toString();
    }

    private static void appendDecorationCodes(StringBuilder builder, int decorations) {
        if ((decorations & OBFUSCATED) != 0) builder.append(LegacyParser.SECTION_CHAR).append('k');
        if ((decorations & BOLD) != 0) builder.append(LegacyParser.SECTION_CHAR).append('l');
        if ((decorations & STRIKETHROUGH) != 0) builder.append(LegacyParser.SECTION_CHAR).append('m');
        if ((decorations & UNDERLINED) != 0) builder.append(LegacyParser.SECTION_CHAR).append('n');
        if ((decorations & ITALIC) != 0) builder.append(LegacyParser.SECTION_CHAR).append('o');
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Text other && segments.equals(other.segments);
    }

    @Override
    public int hashCode() {
        return segments.hashCode();
    }

    @Override
    public String toString() {
        return "Text" + segments;
    }

    /**
     * A run of text with one style
     *
     * @param color       null to use the client default
     * @param decorations bit set of {@link #BOLD}, {@link #ITALIC}, ...
     */
    public record Segment(@NonNull String text, @Nullable TextColor color, int decorations) {

        public boolean has(int decoration) {
            return (decorations & decoration) != 0;
        }
    }
}
