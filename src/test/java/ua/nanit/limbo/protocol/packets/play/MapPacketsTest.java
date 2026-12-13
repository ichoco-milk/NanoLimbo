package ua.nanit.limbo.protocol.packets.play;

import org.junit.jupiter.api.Test;
import ua.nanit.limbo.protocol.ByteMessage;
import ua.nanit.limbo.protocol.registry.State;
import ua.nanit.limbo.protocol.registry.Version;
import ua.nanit.limbo.util.MapColorUtils;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

class MapPacketsTest {

    @Test
    void everySupportedVersionHasPacketIdsAndEncodes() {
        BufferedImage source = new BufferedImage(256, 128, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 256; x++) {
            for (int y = 0; y < 128; y++) {
                source.setRGB(x, y, ((x / 8 + y / 8) % 2 == 0) ? 0xFF000000 : 0xFFFFFFFF);
            }
        }
        BufferedImage image = MapColorUtils.fitToMap(source, 128, false);
        assertEquals(128, image.getWidth());

        int supported = 0;
        for (Version version : Version.values()) {
            if (!PacketSetSlot.isSupported(version)) continue;
            supported++;

            State.PacketRegistry registry = State.PLAY.clientBound.getRegistry(version);
            assertNotEquals(-1, registry.getPacketId(PacketMapData.class), "map id " + version);
            assertNotEquals(-1, registry.getPacketId(PacketSetSlot.class), "set slot id " + version);

            byte[] colors = MapColorUtils.toMapColors(image, MapColorUtils.baseColorCount(version));
            assertEquals(128 * 128, colors.length);
            // Black and white must map to opaque colors; top/bottom padding is transparent
            assertEquals(0, colors[0]);
            assertNotEquals(0, colors[64 * 128 + 64]);

            ByteMessage msg = ByteMessage.create();
            try {
                new PacketMapData(0, (byte) 0, colors).encode(msg, version);
                assertTrue(msg.readableBytes() > 128 * 128);
                msg.clear();
                new PacketSetSlot(PacketSetSlot.HOTBAR_FIRST_SLOT, 0).encode(msg, version);
                assertTrue(msg.readableBytes() > 4);
            } finally {
                msg.release();
            }
        }

        assertFalse(PacketSetSlot.isSupported(Version.V1_7_6));
        assertTrue(PacketSetSlot.isSupported(Version.V1_8));
        assertTrue(PacketSetSlot.isSupported(Version.V26_1));
        assertTrue(supported > 40);
    }

    @Test
    void modernSlotEncodingMatchesProtocol() {
        ByteMessage msg = ByteMessage.create();
        try {
            new PacketSetSlot(36, 5).encode(msg, Version.V1_21_5);
            // window 0, state 0, slot 36, count 1, item 1042 (varint 0x92 0x08), 1 add, 0 remove, comp 37, map 5
            byte[] expected = {0, 0, 0, 36, 1, (byte) 0x92, 0x08, 1, 0, 37, 5};
            assertArrayEquals(expected, msg.toByteArray());

            msg.clear();
            new PacketSetSlot(36, 5).encode(msg, Version.V1_12_2);
            // window 0, slot 36, item 358, count 1, damage 5, no nbt
            byte[] legacy = {0, 0, 36, 0x01, 0x66, 1, 0, 5, 0};
            assertArrayEquals(legacy, msg.toByteArray());
        } finally {
            msg.release();
        }
    }
}
