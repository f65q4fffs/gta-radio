package com.gtaradio.parser;

import com.gtaradio.model.RadioStation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hardened M3U/M3U8 parser grouped by group-title (e.g. "GTA V", "GTA VI", "GTA IV", "GTA SA"...).
 * Handles UTF-8 BOM, Windows-1252 ANSI fallback, commas inside station names, duplicate IDs,
 * non-ASCII slugs, and malformed Windows paths safely.
 */
public final class M3uParser {
    private static final Pattern ATTR_PATTERN = Pattern.compile("([a-zA-Z0-9_-]+)=\"([^\"]*)\"");
    private static final int GTA_BLUE_ACCENT = 0xFF4E8DD8;
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");
    private static final Set<String> RESERVED_IDS = Set.of("off", "self_radio");

    private M3uParser() {
    }

    public static Map<String, List<RadioStation>> parseGrouped(Path m3uFile, Path configDir) throws IOException {
        String content = readPlaylistText(m3uFile);
        String[] lines = content.split("\\r?\\n");
        Map<String, List<RadioStation>> grouped = new LinkedHashMap<>();
        Map<String, Set<String>> usedIdsByGroup = new HashMap<>();

        String pendingName = null;
        Map<String, String> pendingAttrs = new LinkedHashMap<>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.length() > 0 && line.charAt(0) == '\uFEFF') {
                line = line.substring(1);
            }
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#EXTM3U")) {
                continue;
            }
            if (line.startsWith("#EXTINF:")) {
                pendingAttrs.clear();
                int commaIdx = findFirstUnquotedComma(line);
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
            String group = pendingAttrs.getOrDefault("group-title", "GTA V").trim();
            if (group.isEmpty()) {
                group = "GTA V";
            }
            String rawId = pendingAttrs.getOrDefault("tvg-id", "");
            String baseId = rawId.isBlank() ? slugify(name) : slugify(rawId);
            String uniqueId = ensureUniqueId(usedIdsByGroup.computeIfAbsent(group, k -> new HashSet<>()), baseId);
            String logo = resolveLogoSource(pendingAttrs.get("tvg-logo"), configDir);
            String shortLabel = deriveShortLabel(name);

            RadioStation station = new RadioStation(
                    uniqueId,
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

    private static String readPlaylistText(Path m3uFile) throws IOException {
        byte[] bytes = Files.readAllBytes(m3uFile);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, WINDOWS_1252);
        }
    }

    private static int findFirstUnquotedComma(String line) {
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                return i;
            }
        }
        return -1;
    }

    private static String ensureUniqueId(Set<String> used, String baseId) {
        String candidate = baseId;
        if (RESERVED_IDS.contains(candidate)) {
            candidate = candidate + "_stream";
        }
        if (used.add(candidate)) {
            return candidate;
        }
        int suffix = 2;
        while (!used.add(candidate + "_" + suffix)) {
            suffix++;
        }
        return candidate + "_" + suffix;
    }

    @Nullable
    private static String resolveLogoSource(@Nullable String rawLogo, Path configDir) {
        if (rawLogo == null || rawLogo.isBlank()) {
            return null;
        }
        String trimmed = rawLogo.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed;
        }
        if (lower.startsWith("file://")) {
            try {
                Path p = Path.of(URI.create(trimmed));
                return Files.isRegularFile(p) ? p.toAbsolutePath().toString() : null;
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        try {
            Path candidate = configDir.resolve(trimmed);
            return Files.isRegularFile(candidate) ? candidate.toAbsolutePath().toString() : null;
        } catch (InvalidPathException ignored) {
            return null;
        }
    }

    private static String deriveShortLabel(String name) {
        String cleaned = name.replaceAll("[\\-_/]+", " ").replaceAll("[^\\p{L}\\p{N} ]", "").trim();
        String[] words = cleaned.isEmpty() ? new String[0] : cleaned.split("\\s+");
        if (words.length >= 2) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(4, words.length); i++) {
                if (!words[i].isEmpty()) {
                    sb.appendCodePoint(Character.toUpperCase(words[i].codePointAt(0)));
                }
            }
            if (sb.length() > 0) {
                return sb.toString();
            }
        }
        String upper = name.toUpperCase(Locale.ROOT);
        int cpCount = upper.codePointCount(0, upper.length());
        if (cpCount <= 4) {
            return upper;
        }
        return upper.substring(0, upper.offsetByCodePoints(0, 4));
    }

    private static String deriveNameFromUrl(String url) {
        String clean = url;
        int q = clean.indexOf('?');
        if (q >= 0) clean = clean.substring(0, q);
        int h = clean.indexOf('#');
        if (h >= 0) clean = clean.substring(0, h);
        int slash = clean.lastIndexOf('/');
        String tail = slash >= 0 && slash + 1 < clean.length() ? clean.substring(slash + 1) : clean;
        try {
            tail = URLDecoder.decode(tail, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
        }
        return tail.replaceAll("(?i)\\.(mp3|m3u8|m3u|ogg|wav|aac)$", "");
    }

    public static String slugify(String input) {
        if (input == null || input.isBlank()) {
            return "station";
        }
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isEmpty()) {
            return "station_" + Integer.toHexString(input.hashCode());
        }
        return normalized;
    }
}
