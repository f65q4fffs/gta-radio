package com.gtaradio.audio;

import com.gtaradio.client.RadioConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Scans config/gtaradio/self_radio/ recursively for local MP3 files.
 */
public final class SelfRadioPlaylist {
    private final List<Path> tracks = new ArrayList<>();
    private int currentIndex = -1;

    public void reload() {
        tracks.clear();
        currentIndex = -1;
        Path dir = RadioConfig.SELF_RADIO_DIR;
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3"))
                    .forEach(tracks::add);
        } catch (IOException ignored) {
        }
        if (RadioConfig.getSettings().shuffleSelfRadio && tracks.size() > 1) {
            Collections.shuffle(tracks);
        }
    }

    public boolean isEmpty() {
        return tracks.isEmpty();
    }

    public Path nextTrack() {
        if (tracks.isEmpty()) {
            reload();
        }
        if (tracks.isEmpty()) {
            return null;
        }
        currentIndex++;
        if (currentIndex >= tracks.size()) {
            if (RadioConfig.getSettings().shuffleSelfRadio && tracks.size() > 1) {
                Collections.shuffle(tracks);
            }
            currentIndex = 0;
        }
        return tracks.get(currentIndex);
    }

    public static String prettyTrackName(Path track) {
        String name = track.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith(".mp3")) {
            name = name.substring(0, name.length() - 4);
        }
        return name.replace('_', ' ');
    }
}
