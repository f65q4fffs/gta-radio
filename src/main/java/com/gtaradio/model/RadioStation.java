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
    public enum StationType {
        STREAM,
        SELF_RADIO,
        OFF
    }

    public boolean hasPlayableUrl() {
        return streamUrl != null
                && !streamUrl.isBlank()
                && !streamUrl.equalsIgnoreCase("placeholder")
                && !streamUrl.equalsIgnoreCase("none");
    }

    public static RadioStation radioOff(String groupTitle) {
        return new RadioStation(
                "off",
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
                "self_radio",
                "Self Radio",
                "SELF",
                groupTitle,
                "local://self_radio",
                logoSource,
                0xFF4E8DD8,
                StationType.SELF_RADIO
        );
    }
}
