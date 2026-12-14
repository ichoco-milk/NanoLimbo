/*
 * Copyright (C) 2020 Nan1t
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package ua.nanit.limbo.protocol.packets.status;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import ua.nanit.limbo.protocol.ByteMessage;
import ua.nanit.limbo.protocol.PacketOut;
import ua.nanit.limbo.protocol.registry.Version;
import ua.nanit.limbo.text.Text;
import ua.nanit.limbo.text.TextSerializer;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PacketStatusResponse implements PacketOut {

    private Response response;

    @Override
    public void encode(@NonNull ByteMessage msg, @NonNull Version version) {
        msg.writeString(toJson(this.response, version));
    }

    // The status response is JSON for every version
    @NonNull
    static String toJson(@NonNull Response response, @NonNull Version version) {
        StringBuilder json = new StringBuilder(128);
        json.append("{\"version\":{\"name\":");
        TextSerializer.appendJsonString(json, response.getVersion().getName());
        json.append(",\"protocol\":").append(response.getVersion().getProtocol());

        Response.Players players = response.getPlayers();
        json.append("},\"players\":{\"max\":").append(players.getMax())
                .append(",\"online\":").append(players.getOnline())
                .append(",\"sample\":[");
        Response.PlayerInfo[] sample = players.getSample();
        if (sample != null) {
            for (int i = 0; i < sample.length; i++) {
                if (i > 0) json.append(',');
                json.append("{\"name\":");
                TextSerializer.appendJsonString(json, sample[i].getName());
                json.append(",\"id\":");
                TextSerializer.appendJsonString(json, sample[i].getUniqueId().toString());
                json.append('}');
            }
        }

        json.append("]},\"description\":");
        TextSerializer.appendJson(json, response.getDescription(), version);
        return json.append('}').toString();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Response {
        private Protocol version;
        private Players players;
        private Text description;

        @Data
        @AllArgsConstructor
        public static class Protocol {
            private String name;
            private int protocol;
        }

        @Data
        @AllArgsConstructor
        public static class Players {
            private int max;
            private int online;
            private PlayerInfo[] sample;
        }

        @Data
        @AllArgsConstructor
        public static class PlayerInfo {
            private String name;
            private UUID uniqueId;
        }

    }

}
