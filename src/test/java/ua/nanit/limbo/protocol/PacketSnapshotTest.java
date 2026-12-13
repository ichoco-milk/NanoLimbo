package ua.nanit.limbo.protocol;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ua.nanit.limbo.protocol.registry.Version;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PacketSnapshotTest {

    @AfterEach
    void releasePool() {
        PacketSnapshot.releaseSharedPool();
    }

    @Test
    void identicalPayloadsShareOneArray() throws Exception {
        PacketSnapshot first = PacketSnapshot.of(BytesPacket.class, v -> new BytesPacket(new byte[]{1, 2, 3}),
                List.of(Version.V1_8, Version.V1_21));
        PacketSnapshot second = PacketSnapshot.of(BytesPacket.class, v -> new BytesPacket(new byte[]{1, 2, 3}),
                List.of(Version.V26_1));

        assertSame(stored(first, Version.V1_8), stored(first, Version.V1_21));
        assertSame(stored(first, Version.V1_8), stored(second, Version.V26_1));
    }

    @Test
    void hashCollisionKeepsDifferentPayloads() throws Exception {
        byte[] a = {0, 31};
        byte[] b = {1, 0};
        assertEquals(Arrays.hashCode(a), Arrays.hashCode(b), "test needs colliding arrays");

        PacketSnapshot snapshot = PacketSnapshot.of(BytesPacket.class,
                v -> new BytesPacket(v == Version.V1_8 ? a : b),
                List.of(Version.V1_8, Version.V1_9));

        assertArrayEquals(a, written(snapshot, Version.V1_8));
        assertArrayEquals(b, written(snapshot, Version.V1_9));
    }

    @Test
    void unknownVersionFails() {
        PacketSnapshot snapshot = PacketSnapshot.of(BytesPacket.class, v -> new BytesPacket(new byte[]{1}),
                List.of(Version.V1_8));
        ByteMessage msg = ByteMessage.create();
        try {
            assertThrows(IllegalArgumentException.class, () -> snapshot.encode(msg, Version.V1_9));
        } finally {
            msg.release();
        }
    }

    private static byte[] written(PacketSnapshot snapshot, Version version) {
        ByteMessage msg = ByteMessage.create();
        try {
            snapshot.encode(msg, version);
            return msg.toByteArray();
        } finally {
            msg.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static byte[] stored(PacketSnapshot snapshot, Version version) throws Exception {
        Field field = PacketSnapshot.class.getDeclaredField("versionMessages");
        field.setAccessible(true);
        return ((Map<Version, byte[]>) field.get(snapshot)).get(version);
    }

    public record BytesPacket(byte[] bytes) implements PacketOut {
        @Override
        public void encode(ByteMessage msg, Version version) {
            msg.writeBytes(bytes);
        }
    }
}
