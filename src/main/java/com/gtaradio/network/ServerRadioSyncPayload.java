package com.gtaradio.network;

import com.gtaradio.GtaRadioMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure common NeoForge custom payload synchronizing optional server-defined radio UI & stations
 * to connecting clients. Contains ZERO client-side imports for safe dedicated server loading.
 */
public record ServerRadioSyncPayload(
        boolean enabled,
        String serverName,
        String uiLayout,
        String uiStyle,
        boolean allowPlayerOverride,
        List<StationEntry> stations
) implements CustomPacketPayload {
    public static final int MAX_STATIONS = 128;
    public static final int MAX_STR = 512;

    public static final CustomPacketPayload.Type<ServerRadioSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "server_radio_sync"));

    public record StationEntry(String id, String name, String streamUrl, String logoUrl) {
        public StationEntry {
            id = id == null ? "" : truncate(id, 128);
            name = name == null ? "" : truncate(name, 128);
            streamUrl = streamUrl == null ? "" : truncate(streamUrl, MAX_STR);
            logoUrl = logoUrl == null ? "" : truncate(logoUrl, MAX_STR);
        }
    }

    public ServerRadioSyncPayload {
        serverName = serverName == null ? "Server Radio" : truncate(serverName, 128);
        uiLayout = uiLayout == null ? "gtav_wheel" : truncate(uiLayout, 32);
        uiStyle = uiStyle == null ? "gta" : truncate(uiStyle, 32);
        stations = stations == null
                ? Collections.emptyList()
                : List.copyOf(stations.subList(0, Math.min(stations.size(), MAX_STATIONS)));
    }

    public static final StreamCodec<FriendlyByteBuf, ServerRadioSyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public ServerRadioSyncPayload decode(FriendlyByteBuf buf) {
                    boolean enabled = buf.readBoolean();
                    String serverName = buf.readUtf(128);
                    String uiLayout = buf.readUtf(32);
                    String uiStyle = buf.readUtf(32);
                    boolean allowOverride = buf.readBoolean();
                    int count = Math.max(0, Math.min(MAX_STATIONS, buf.readVarInt()));
                    List<StationEntry> stations = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        String id = buf.readUtf(128);
                        String name = buf.readUtf(128);
                        String url = buf.readUtf(MAX_STR);
                        String logo = buf.readUtf(MAX_STR);
                        stations.add(new StationEntry(id, name, url, logo));
                    }
                    return new ServerRadioSyncPayload(enabled, serverName, uiLayout, uiStyle, allowOverride, stations);
                }

                @Override
                public void encode(FriendlyByteBuf buf, ServerRadioSyncPayload p) {
                    buf.writeBoolean(p.enabled());
                    buf.writeUtf(p.serverName(), 128);
                    buf.writeUtf(p.uiLayout(), 32);
                    buf.writeUtf(p.uiStyle(), 32);
                    buf.writeBoolean(p.allowPlayerOverride());
                    List<StationEntry> list = p.stations();
                    int count = Math.min(MAX_STATIONS, list.size());
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        StationEntry st = list.get(i);
                        buf.writeUtf(st.id(), 128);
                        buf.writeUtf(st.name(), 128);
                        buf.writeUtf(st.streamUrl(), MAX_STR);
                        buf.writeUtf(st.logoUrl(), MAX_STR);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
