package com.gtaradio.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Exact GTA V radio wheel layout, full-edge logo list, and optical centering offsets
 * calibrated directly against official GTA V screenshots and native 128x128 sprites.
 */
public final class GtaVStationOrder {
    public static final String GROUP_NAME = "GTA V";

    public record Offset(float dx, float dy) {
        public static final Offset ZERO = new Offset(0.0f, 0.0f);
    }

    private static final List<String> CLOCKWISE_FROM_6 = List.of(
            "off",
            "media_player",
            "music_locker_radio",
            "motomami_los_santos",
            "the_blue_ark",
            "worldwide_fm",
            "flylo_fm",
            "the_lowdown_91_1",
            "the_lab",
            "radio_mirror_park",
            "kult_fm",
            "space_103_2",
            "vinewood_boulevard_radio",
            "blonded_los_santos_97_8_fm",
            "los_santos_underground_radio",
            "ifruit_radio",
            "self_radio",
            "still_slipping_los_santos",
            "los_santos_rock_radio",
            "non_stop_pop_fm",
            "radio_los_santos",
            "channel_x",
            "west_coast_talk_radio",
            "rebel_radio",
            "soulwax_fm",
            "blaine_county_radio",
            "east_los_fm",
            "west_coast_classics"
    );

    private static final Set<String> ONLINE_ONLY_IDS = Set.of(
            "motomami_los_santos",
            "music_locker_radio",
            "kult_fm",
            "blonded_los_santos_97_8_fm",
            "los_santos_underground_radio",
            "ifruit_radio",
            "still_slipping_los_santos",
            "media_player"
    );

    /**
     * Only Kult FM and Still Slipping fill 100% edge-to-edge with no translucent grey rim in GTA V.
     * All other logos use the native 128x128 sprite ratio 1:1 on the dark-grey translucent disc.
     */
    private static final Set<String> FULL_EDGE_LOGOS = Set.of(
            "kult_fm",
            "still_slipping_los_santos"
    );

    /**
     * Optical centering offsets in normalized badge-diameter units (validated on 58px preview).
     */
    private static final Map<String, Offset> OPTICAL_OFFSETS = Map.ofEntries(
            Map.entry("west_coast_classics", new Offset(0.0f, -0.026f)),
            Map.entry("east_los_fm", new Offset(0.0f, -0.017f)),
            Map.entry("blonded_los_santos_97_8_fm", new Offset(0.0f, 0.017f)),
            Map.entry("the_lowdown_91_1", new Offset(0.009f, 0.026f)),
            Map.entry("west_coast_talk_radio", new Offset(0.017f, 0.009f)),
            Map.entry("rebel_radio", new Offset(0.0f, 0.017f)),
            Map.entry("radio_mirror_park", new Offset(0.0f, 0.017f)),
            Map.entry("vinewood_boulevard_radio", new Offset(0.0f, 0.009f)),
            Map.entry("radio_los_santos", new Offset(0.0f, -0.009f)),
            Map.entry("motomami_los_santos", new Offset(0.0f, 0.009f))
    );

    private GtaVStationOrder() {
    }

    public static boolean isFullEdgeLogo(String stationId) {
        return FULL_EDGE_LOGOS.contains(normalize(stationId));
    }

    public static Offset getOpticalOffset(String stationId) {
        return OPTICAL_OFFSETS.getOrDefault(normalize(stationId), Offset.ZERO);
    }

    public static List<RadioStation> arrange(List<RadioStation> rawStations, boolean onlineMode) {
        Map<String, RadioStation> byId = new HashMap<>();

        for (RadioStation st : rawStations) {
            String key = normalize(st.id());
            if (!onlineMode && ONLINE_ONLY_IDS.contains(key)) {
                continue;
            }
            byId.put(key, st);
        }

        List<RadioStation> ordered = new ArrayList<>();
        for (String id : CLOCKWISE_FROM_6) {
            RadioStation match = byId.remove(id);
            if (match != null) {
                ordered.add(match);
            }
        }
        for (RadioStation st : rawStations) {
            String key = normalize(st.id());
            if (byId.containsKey(key)) {
                ordered.add(byId.remove(key));
            }
        }
        return ordered;
    }

    public static String normalize(String id) {
        return id == null ? "" : id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }
}
