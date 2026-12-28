package com.gtaradio.model;

import org.jetbrains.annotations.Nullable;

public record RadioStation(
        String id,
        String name,
        String shortLabel,
        String groupTitle,
        String streamUrl,
        @Nullable String logoSource,
        int accentColor,
        StationType type
) {
    public static final String ID_OFF = "off";
    public static final String ID_SELF_RADIO = "self_radio";
    public static final String ID_SETTINGS = "__settings__";
    public static final String ID_GAME_SELECTOR = "__games__";

    public enum StationType {
        STREAM,
        SELF_RADIO,
        LOCAL_PLAYLIST,
        SETTINGS,
        GAME_SELECTOR,
        OFF
    }

    public boolean isUtility() {
        return type == StationType.SETTINGS || type == StationType.GAME_SELECTOR;
    }

    public boolean hasPlayableUrl() {
        return streamUrl != null
                && !streamUrl.isBlank()
                && !streamUrl.equalsIgnoreCase("placeholder")
                && !streamUrl.equalsIgnoreCase("none");
    }

    public static RadioStation radioOff(String groupTitle) {
        return new RadioStation(
                ID_OFF,
                "Radio Off",
                "OFF",
                groupTitle,
                "",
                null,
                0xFF4E8DD8,
                StationType.OFF
        );
    }

    public static RadioStation selfRadio(String groupTitle, @Nullable String logoSource) {
        return new RadioStation(
                ID_SELF_RADIO,
                "Self Radio",
                "SELF",
                groupTitle,
                "local://self_radio",
                logoSource,
                0xFF4E8DD8,
                StationType.SELF_RADIO
        );
    }

    public static RadioStation settingsButton(String groupTitle) {
        return new RadioStation(
                ID_SETTINGS,
                "Settings",
                "SET",
                groupTitle,
                "",
                null,
                0xFF4E8DD8,
                StationType.SETTINGS
        );
    }

    public static RadioStation gameSelectorButton(String groupTitle) {
        return new RadioStation(
                ID_GAME_SELECTOR,
                "Select Radio",
                "GTA",
                groupTitle,
                "",
                null,
                0xFF4E8DD8,
                StationType.GAME_SELECTOR
        );
    }

    public static RadioStation localPlaylist(String id, String name, String groupTitle,
                                             String playlistKey, @Nullable String logoSource) {
        String shortLabel = makeShortLabel(name);
        return new RadioStation(
                id,
                name,
                shortLabel,
                groupTitle,
                "playlist://" + playlistKey,
                logoSource,
                0xFF4E8DD8,
                StationType.LOCAL_PLAYLIST
        );
    }

    private static String makeShortLabel(String name) {
        if (name == null || name.isBlank()) {
            return "MP3";
        }
        String clean = name.trim();
        String[] parts = clean.split("\\s+");
        if (parts.length >= 2) {
            StringBuilder sb = new StringBuilder();
            for (String p : parts) {
                if (!p.isEmpty() && sb.length() < 3) {
                    sb.append(Character.toUpperCase(p.charAt(0)));
                }
            }
            if (!sb.isEmpty()) {
                return sb.toString();
            }
        }
        return clean.substring(0, Math.min(3, clean.length())).toUpperCase(java.util.Locale.ROOT);
    }
}
