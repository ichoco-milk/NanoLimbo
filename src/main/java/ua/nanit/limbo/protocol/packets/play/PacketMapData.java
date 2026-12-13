package ua.nanit.limbo.protocol.packets.play;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import ua.nanit.limbo.protocol.ByteMessage;
import ua.nanit.limbo.protocol.PacketOut;
import ua.nanit.limbo.protocol.registry.Version;

/**
 * Map item data packet with a full 128x128 color update and no icons.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PacketMapData implements PacketOut {

    public static final int SIZE = 128;

    private int mapId;
    private byte scale;
    private byte[] colors;

    @Override
    public void encode(@NonNull ByteMessage msg, @NonNull Version version) {
        msg.writeVarInt(this.mapId);
        msg.writeByte(this.scale);

        if (version.moreOrEqual(Version.V1_17)) {
            msg.writeBoolean(false); // locked
            msg.writeBoolean(false); // no icons
        } else {
            if (version.moreOrEqual(Version.V1_9)) {
                msg.writeBoolean(false); // tracking position
            }
            if (version.moreOrEqual(Version.V1_14)) {
                msg.writeBoolean(false); // locked
            }
            msg.writeVarInt(0); // icons count
        }

        msg.writeByte(SIZE); // columns
        msg.writeByte(SIZE); // rows
        msg.writeByte(0);    // x offset
        msg.writeByte(0);    // z offset
        msg.writeVarInt(this.colors.length);
        msg.writeBytes(this.colors);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
