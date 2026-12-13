package ua.nanit.limbo.protocol.packets.play;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import ua.nanit.limbo.protocol.ByteMessage;
import ua.nanit.limbo.protocol.PacketOut;
import ua.nanit.limbo.protocol.registry.Version;

import java.util.EnumMap;
import java.util.Map;

import static ua.nanit.limbo.protocol.registry.Version.*;

/**
 * Sets a slot of the player inventory (window 0) to a filled map with the given map id.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PacketSetSlot implements PacketOut {

    /** First hotbar slot in the player inventory window */
    public static final int HOTBAR_FIRST_SLOT = 36;

    // Registry id of minecraft:filled_map per version (source: PrismarineJS minecraft-data)
    private static final Map<Version, Integer> FILLED_MAP_IDS = new EnumMap<>(Version.class);
    // Registry id of the minecraft:map_id data component (1.20.5+)
    private static final Map<Version, Integer> MAP_ID_COMPONENT = new EnumMap<>(Version.class);

    static {
        range(FILLED_MAP_IDS, 358, V1_8, V1_12_2);
        range(FILLED_MAP_IDS, 608, V1_13, V1_13_1);
        range(FILLED_MAP_IDS, 613, V1_13_2, V1_13_2);
        range(FILLED_MAP_IDS, 671, V1_14, V1_15_2);
        range(FILLED_MAP_IDS, 733, V1_16, V1_16_4);
        range(FILLED_MAP_IDS, 847, V1_17, V1_18_2);
        range(FILLED_MAP_IDS, 886, V1_19, V1_19_1);
        range(FILLED_MAP_IDS, 914, V1_19_3, V1_19_3);
        range(FILLED_MAP_IDS, 937, V1_19_4, V1_19_4);
        range(FILLED_MAP_IDS, 941, V1_20, V1_20_2);
        range(FILLED_MAP_IDS, 979, V1_20_3, V1_20_3);
        range(FILLED_MAP_IDS, 982, V1_20_5, V1_21);
        range(FILLED_MAP_IDS, 1022, V1_21_2, V1_21_2);
        range(FILLED_MAP_IDS, 1031, V1_21_4, V1_21_4);
        range(FILLED_MAP_IDS, 1042, V1_21_5, V1_21_5);
        range(FILLED_MAP_IDS, 1059, V1_21_6, V1_21_7);
        range(FILLED_MAP_IDS, 1104, V1_21_9, V1_21_11);
        range(FILLED_MAP_IDS, 1105, V26_1, V26_1);

        range(MAP_ID_COMPONENT, 26, V1_20_5, V1_21);
        range(MAP_ID_COMPONENT, 36, V1_21_2, V1_21_4);
        range(MAP_ID_COMPONENT, 37, V1_21_5, V1_21_9);
        range(MAP_ID_COMPONENT, 44, V1_21_11, V1_21_11);
        range(MAP_ID_COMPONENT, 46, V26_1, V26_1);
    }

    private int slot;
    private int mapId;

    public static boolean isSupported(@NonNull Version version) {
        return FILLED_MAP_IDS.containsKey(version);
    }

    @Override
    public void encode(@NonNull ByteMessage msg, @NonNull Version version) {
        Integer itemId = FILLED_MAP_IDS.get(version);
        if (itemId == null) {
            throw new IllegalArgumentException("Filled map item is not mapped for version " + version);
        }

        msg.writeByte(0); // window id (player inventory); same single byte for VarInt in 1.21.2+
        if (version.moreOrEqual(V1_17_1)) {
            msg.writeVarInt(0); // state id
        }
        msg.writeShort(this.slot);

        if (version.moreOrEqual(V1_20_5)) {
            msg.writeVarInt(1); // count
            msg.writeVarInt(itemId);
            msg.writeVarInt(1); // components to add
            msg.writeVarInt(0); // components to remove
            msg.writeVarInt(MAP_ID_COMPONENT.get(version));
            msg.writeVarInt(this.mapId);
            return;
        }

        if (version.less(V1_13)) {
            msg.writeShort(itemId);
            msg.writeByte(1);              // count
            msg.writeShort(this.mapId);    // damage = map id
            msg.writeByte(0);              // no NBT (TAG_End)
            return;
        }

        if (version.moreOrEqual(V1_13_2)) {
            msg.writeBoolean(true); // present
            msg.writeVarInt(itemId);
        } else {
            msg.writeShort(itemId);
        }
        msg.writeByte(1); // count
        msg.writeCompoundTag(CompoundBinaryTag.builder().putInt("map", this.mapId).build(), version);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }

    private static void range(Map<Version, Integer> map, int value, Version from, Version to) {
        for (Version version : Version.values()) {
            if (version.isSupported() && version.fromTo(from, to)) {
                map.put(version, value);
            }
        }
    }
}
