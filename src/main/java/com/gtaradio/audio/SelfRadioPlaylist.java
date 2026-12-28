package com.gtaradio.audio;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystemLoopException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Thread-safe scanner for config/gtaradio/self_radio/ supporting .mp3, .ogg, and .wav
 * plus symbolic links (e.g., Windows mklink /D to a user's Music folder).
 */
public final class SelfRadioPlaylist {
    private final List<Path> tracks = new ArrayList<>();
    private int currentIndex = -1;
    private Path lastTrack = null;

    public synchronized void reload() {
        tracks.clear();
        currentIndex = -1;
        Path dir = RadioConfig.SELF_RADIO_DIR;
        if (!Files.isDirectory(dir)) {
            return;
        }
        try {
            Files.walkFileTree(dir, EnumSet.of(FileVisitOption.FOLLOW_LINKS), 16, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() && isSupportedAudio(file)) {
                        tracks.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    if (!(exc instanceof FileSystemLoopException)) {
                        GtaRadioMod.LOGGER.debug("Self Radio : accès ignoré pour {} ({})", file, exc.getMessage());
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException | UncheckedIOException | SecurityException e) {
            GtaRadioMod.LOGGER.warn("Self Radio : erreur scan {} : {}", dir, e.getMessage());
        }

        tracks.sort(Comparator.comparing(p -> dir.relativize(p).toString(), String.CASE_INSENSITIVE_ORDER));
        if (RadioConfig.getSettings().shuffleSelfRadio && tracks.size() > 1) {
            Collections.shuffle(tracks);
        }
    }

    private static boolean isSupportedAudio(Path file) {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".mp3") || n.endsWith(".ogg") || n.endsWith(".wav");
    }

    public synchronized boolean isEmpty() {
        return tracks.isEmpty();
    }

    public synchronized int size() {
        return tracks.size();
    }

    public synchronized Path nextTrack() {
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
                if (lastTrack != null && tracks.get(0).equals(lastTrack)) {
                    Collections.swap(tracks, 0, 1);
                }
            }
            currentIndex = 0;
        }
        lastTrack = tracks.get(currentIndex);
        return lastTrack;
    }

    public static String prettyTrackName(Path track) {
        String name = track.getFileName().toString();
        name = name.replaceAll("(?i)\\.(mp3|ogg|wav)$", "");
        return name.replace('_', ' ');
    }
}
