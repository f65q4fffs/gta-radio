package com.gtaradio.parser;

import com.gtaradio.model.RadioStation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses unified M3U/M3U8 playlists grouped by group-title (e.g. "GTA V", "GTA IV", "GTA SA"...).
 * Supports remote tvg-logo URLs (.webp / .png) as well as local file paths.
 */
public final class M3uParser {
    private static final Pattern ATTR_PATTERN = Pattern.compile("([a-zA-Z0-9_-]+)=\"([^\"]*)\"");
    private static final int GTA_BLUE_ACCENT = 0xFF4E8DD8;

    private M3uParser() {
    }

    public static Map<String, List<RadioStation>> parseGrouped(Path m3uFile, Path configDir) throws IOException {
        List<String> lines = Files.readAllLines(m3uFile, StandardCharsets.UTF_8);
        Map<String, List<RadioStation>> grouped = new LinkedHashMap<>();

        String pendingName = null;
        Map<String, String> pendingAttrs = new LinkedHashMap<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#EXTM3U")) {
                continue;
            }
            if (line.startsWith("#EXTINF:")) {
                pendingAttrs.clear();
                int commaIdx = line.lastIndexOf(',');
                String headerPart = commaIdx >= 0 ? line.substring(0, commaIdx) : line;
                pendingName = commaIdx >= 0 ? line.substring(commaIdx + 1).trim() : "Station";
                Matcher matcher = ATTR_PATTERN.matcher(headerPart);
                while (matcher.find()) {
                    pendingAttrs.put(matcher.group(1).toLowerCase(Locale.ROOT), matcher.group(2).trim());
                }
                continue;
            }
            if (line.startsWith("#")) {
                continue;
            }

            String name = pendingName != null && !pendingName.isBlank() ? pendingName : deriveNameFromUrl(line);
            String group = pendingAttrs.getOrDefault("group-title", "GTA V");
            String id = pendingAttrs.getOrDefault("tvg-id", slugify(name));
            String logo = resolveLogoSource(pendingAttrs.get("tvg-logo"), configDir);
            String shortLabel = deriveShortLabel(name);

            RadioStation station = new RadioStation(
                    id,
                    name,
                    shortLabel,
                    group,
                    line,
                    logo,
                    GTA_BLUE_ACCENT,
                    RadioStation.StationType.STREAM
            );
            grouped.computeIfAbsent(group, k -> new ArrayList<>()).add(station);

            pendingName = null;
            pendingAttrs.clear();
        }

        return grouped;
    }

    @Nullable
    private static String resolveLogoSource(@Nullable String rawLogo, Path configDir) {
        if (rawLogo == null || rawLogo.isBlank()) {
            return null;
        }
        if (rawLogo.startsWith("http://") || rawLogo.startsWith("https://")) {
            return rawLogo;
        }
        Path candidate = configDir.resolve(rawLogo);
        if (Files.isRegularFile(candidate)) {
            return candidate.toAbsolutePath().toString();
        }
        return rawLogo;
    }

    private static String deriveShortLabel(String name) {
        String[] words = name.replaceAll("[^a-zA-Z0-9 ]", "").trim().split("\\s+");
        if (words.length >= 2) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(4, words.length); i++) {
                if (!words[i].isEmpty()) {
                    sb.append(Character.toUpperCase(words[i].charAt(0)));
                }
            }
            return sb.toString();
        }
        return name.length() <= 4 ? name.toUpperCase(Locale.ROOT) : name.substring(0, 4).toUpperCase(Locale.ROOT);
    }

    private static String deriveNameFromUrl(String url) {
        int slash = url.lastIndexOf('/');
        String tail = slash >= 0 && slash + 1 < url.length() ? url.substring(slash + 1) : url;
        return tail.replaceAll("\\.(mp3|m3u8|ogg|aac)$", "");
    }

    public static String slugify(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }
}
