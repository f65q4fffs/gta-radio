package com.gtaradio.model;

import java.util.List;

/**
 * Represents a game radio lineup extracted from group-title in gtaradio.m3u (e.g. GTA V, GTA IV, GTA SA...).
 */
public record RadioPack(
        String id,
        String displayName,
        List<RadioStation> stations
) {
}
