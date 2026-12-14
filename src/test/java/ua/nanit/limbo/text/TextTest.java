package ua.nanit.limbo.text;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import ua.nanit.limbo.protocol.registry.Version;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Expected values were checked against Adventure's serializers (same rendering per version)
 * before Adventure was removed.
 */
class TextTest {

    @Test
    void parsesLegacyCodes() {
        Text text = Text.legacy("&cRojo &lbold&a verde");
        assertEquals(List.of(
                new Text.Segment("Rojo ", TextColor.RED, 0),
                new Text.Segment("bold", TextColor.RED, Text.BOLD),
                new Text.Segment(" verde", TextColor.GREEN, 0)  // color code resets decorations
        ), text.segments());
    }

    @Test
    void parsesHexAndSectionChar() {
        assertEquals(List.of(new Text.Segment("a", TextColor.rgb(0xFF8800), 0)), Text.legacy("&#ff8800a").segments());
        assertEquals(List.of(new Text.Segment("b", TextColor.rgb(0xFF0000), 0)), Text.legacy("&x&f&f&0&0&0&0b").segments());
        assertEquals(List.of(new Text.Segment("c", TextColor.GREEN, Text.BOLD)), Text.legacy("§a§lc").segments());
    }

    @Test
    void keepsUnknownCodesAsText() {
        assertEquals("Tom & Jerry &z trailing&", Text.legacy("Tom & Jerry &z trailing&").toPlain());
        assertTrue(Text.legacy("").isEmpty());
        assertTrue(Text.legacy("&a&l").isEmpty());
    }

    @Test
    void jsonPerVersion() {
        Text text = Text.legacy("&#ff8800Naranja &b&lAqua");
        assertEquals("{\"text\":\"\",\"extra\":[{\"text\":\"Naranja \",\"color\":\"gold\"},"
                + "{\"text\":\"Aqua\",\"color\":\"aqua\",\"bold\":true}]}", TextSerializer.toJson(text, Version.V1_12_2));
        assertEquals("{\"text\":\"\",\"extra\":[{\"text\":\"Naranja \",\"color\":\"#FF8800\"},"
                + "{\"text\":\"Aqua\",\"color\":\"aqua\",\"bold\":true}]}", TextSerializer.toJson(text, Version.V1_16));

        assertEquals("{\"text\":\"Hola\"}", TextSerializer.toJson(Text.plain("Hola"), Version.V1_8));
        assertEquals("{\"text\":\"\"}", TextSerializer.toJson(Text.empty(), Version.V1_8));
    }

    @Test
    void jsonEscapes() {
        assertEquals("{\"text\":\"A\\\"b\\\\ c\\nd\\u0001\"}",
                TextSerializer.toJson(Text.plain("A\"b\\ c\nd\u0001"), Version.V1_16));
    }

    @Test
    void nbtSingleSegment() {
        ByteBuf buf = Unpooled.buffer();
        TextSerializer.writeNbt(buf, Text.legacy("&aVerde"));
        // compound { text: "Verde", color: "green" }
        assertEquals("0a" + "08" + "0004" + hex("text") + "0005" + hex("Verde")
                + "08" + "0005" + hex("color") + "0005" + hex("green") + "00", ByteBufUtil.hexDump(buf));
        buf.release();
    }

    @Test
    void nbtWithExtraAndBold() {
        ByteBuf buf = Unpooled.buffer();
        TextSerializer.writeNbt(buf, Text.legacy("a&lb"));
        assertEquals("0a" + "08" + "0004" + hex("text") + "0000"
                + "09" + "0005" + hex("extra") + "0a" + "00000002"
                + "08" + "0004" + hex("text") + "0001" + hex("a") + "00"
                + "08" + "0004" + hex("text") + "0001" + hex("b") + "01" + "0004" + hex("bold") + "01" + "00"
                + "00", ByteBufUtil.hexDump(buf));
        buf.release();
    }

    @Test
    void nbtUsesModifiedUtf8() {
        ByteBuf buf = Unpooled.buffer();
        TextSerializer.writeModifiedUtf8(buf, "\u0000ñ🙂");
        // \0 -> c0 80, ñ -> c3 b1, emoji -> two 3-byte surrogates
        assertEquals("000a" + "c080" + "c3b1" + "eda0bd" + "edb982", ByteBufUtil.hexDump(buf));
        buf.release();
    }

    @Test
    void legacyAndPlainOutput() {
        assertEquals("§b§lNegrita §rnormal", Text.legacy("&b&lNegrita &rnormal").toLegacy());
        assertEquals("§cRojo §lbold§a verde", Text.legacy("&cRojo &lbold&a verde").toLegacy());
        assertEquals("§6Naranja", Text.legacy("&#ff8800Naranja").toLegacy());
        assertEquals("Negrita normal", Text.legacy("&b&lNegrita &rnormal").toPlain());
    }

    @Test
    void nearestNamedColor() {
        assertSame(TextColor.GOLD, TextColor.rgb(0xFF8800).nearestNamed());
        assertSame(TextColor.GREEN, TextColor.rgb(0x55FF55));
        assertSame(TextColor.DARK_BLUE, TextColor.rgb(0x000099).nearestNamed());
    }

    private static String hex(String ascii) {
        return ByteBufUtil.hexDump(ascii.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }
}
