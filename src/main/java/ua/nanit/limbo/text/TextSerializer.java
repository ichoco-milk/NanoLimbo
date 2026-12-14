package ua.nanit.limbo.text;

import io.netty.buffer.ByteBuf;
import lombok.NonNull;
import lombok.experimental.UtilityClass;
import ua.nanit.limbo.protocol.registry.Version;

import java.util.List;

/**
 * Writes {@link Text} in the network formats used by each client version:
 * <ul>
 *     <li>before 1.16: JSON, RGB colors downsampled to the nearest named color</li>
 *     <li>1.16 - 1.20.2: JSON with RGB colors</li>
 *     <li>1.20.3+: NBT compound (when sent inside play/configuration packets)</li>
 * </ul>
 * Legacy text has no click or hover events, so the 1.21.5 event renames don't apply here.
 */
@UtilityClass
public class TextSerializer {

    private static final byte TAG_END = 0;
    private static final byte TAG_BYTE = 1;
    private static final byte TAG_STRING = 8;
    private static final byte TAG_LIST = 9;
    private static final byte TAG_COMPOUND = 10;

    public static boolean usesNbt(@NonNull Version version) {
        return version.moreOrEqual(Version.V1_20_3);
    }

    @NonNull
    public static String toJson(@NonNull Text text, @NonNull Version version) {
        StringBuilder json = new StringBuilder(64);
        appendJson(json, text, version);
        return json.toString();
    }

    public static void appendJson(@NonNull StringBuilder json, @NonNull Text text, @NonNull Version version) {
        boolean rgb = version.moreOrEqual(Version.V1_16);
        List<Text.Segment> segments = text.segments();

        if (segments.isEmpty()) {
            json.append("{\"text\":\"\"}");
        } else if (segments.size() == 1) {
            appendSegmentJson(json, segments.getFirst(), rgb);
        } else {
            json.append("{\"text\":\"\",\"extra\":[");
            for (int i = 0; i < segments.size(); i++) {
                if (i > 0) json.append(',');
                appendSegmentJson(json, segments.get(i), rgb);
            }
            json.append("]}");
        }
    }

    private static void appendSegmentJson(StringBuilder json, Text.Segment segment, boolean rgb) {
        json.append("{\"text\":");
        appendJsonString(json, segment.text());

        if (segment.color() != null) {
            TextColor color = rgb ? segment.color() : segment.color().nearestNamed();
            json.append(",\"color\":");
            appendJsonString(json, color.serialized());
        }
        if (segment.has(Text.BOLD)) json.append(",\"bold\":true");
        if (segment.has(Text.ITALIC)) json.append(",\"italic\":true");
        if (segment.has(Text.UNDERLINED)) json.append(",\"underlined\":true");
        if (segment.has(Text.STRIKETHROUGH)) json.append(",\"strikethrough\":true");
        if (segment.has(Text.OBFUSCATED)) json.append(",\"obfuscated\":true");
        json.append('}');
    }

    public static void appendJsonString(@NonNull StringBuilder json, @NonNull String value) {
        json.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                default -> {
                    if (c < 0x20 || c == ' ' || c == ' ') {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }
        json.append('"');
    }

    /**
     * Writes the text as a nameless network NBT compound (1.20.3+)
     */
    public static void writeNbt(@NonNull ByteBuf buf, @NonNull Text text) {
        List<Text.Segment> segments = text.segments();
        buf.writeByte(TAG_COMPOUND);

        if (segments.size() == 1) {
            writeSegmentPayload(buf, segments.getFirst());
            return;
        }

        writeStringEntry(buf, "text", "");
        if (!segments.isEmpty()) {
            buf.writeByte(TAG_LIST);
            writeName(buf, "extra");
            buf.writeByte(TAG_COMPOUND);
            buf.writeInt(segments.size());
            for (Text.Segment segment : segments) {
                writeSegmentPayload(buf, segment);
            }
        }
        buf.writeByte(TAG_END);
    }

    // Compound payload: entries followed by TAG_End
    private static void writeSegmentPayload(ByteBuf buf, Text.Segment segment) {
        writeStringEntry(buf, "text", segment.text());
        if (segment.color() != null) {
            writeStringEntry(buf, "color", segment.color().serialized());
        }
        if (segment.has(Text.BOLD)) writeTrue(buf, "bold");
        if (segment.has(Text.ITALIC)) writeTrue(buf, "italic");
        if (segment.has(Text.UNDERLINED)) writeTrue(buf, "underlined");
        if (segment.has(Text.STRIKETHROUGH)) writeTrue(buf, "strikethrough");
        if (segment.has(Text.OBFUSCATED)) writeTrue(buf, "obfuscated");
        buf.writeByte(TAG_END);
    }

    private static void writeTrue(ByteBuf buf, String name) {
        buf.writeByte(TAG_BYTE);
        writeName(buf, name);
        buf.writeByte(1);
    }

    private static void writeStringEntry(ByteBuf buf, String name, String value) {
        buf.writeByte(TAG_STRING);
        writeName(buf, name);
        writeModifiedUtf8(buf, value);
    }

    private static void writeName(ByteBuf buf, String name) {
        writeModifiedUtf8(buf, name);
    }

    /**
     * NBT strings use Java's modified UTF-8 (same as DataOutput#writeUTF), prefixed by an unsigned short length
     */
    static void writeModifiedUtf8(ByteBuf buf, String value) {
        int lengthIndex = buf.writerIndex();
        buf.writeShort(0);
        int start = buf.writerIndex();

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= 0x0001 && c <= 0x007F) {
                buf.writeByte(c);
            } else if (c <= 0x07FF) {
                // Includes '\0', encoded as two bytes in modified UTF-8
                buf.writeByte(0xC0 | ((c >> 6) & 0x1F));
                buf.writeByte(0x80 | (c & 0x3F));
            } else {
                // Surrogates are encoded one by one (3 bytes each)
                buf.writeByte(0xE0 | ((c >> 12) & 0x0F));
                buf.writeByte(0x80 | ((c >> 6) & 0x3F));
                buf.writeByte(0x80 | (c & 0x3F));
            }
        }

        int length = buf.writerIndex() - start;
        if (length > 0xFFFF) {
            throw new IllegalArgumentException("NBT string too long: " + length + " bytes");
        }
        buf.setShort(lengthIndex, length);
    }
}
