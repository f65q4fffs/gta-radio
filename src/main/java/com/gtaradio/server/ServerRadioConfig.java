package com.gtaradio.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.gtaradio.GtaRadioMod;
import com.gtaradio.network.ServerRadioSyncPayload;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Server-side JSON configuration for optional multiplayer server radio mode.
 * Stored at {@code config/gtaradio/server_radio.json}. Contains ZERO client imports.
 */
public final class ServerRadioConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final String DEFAULT_SERVER_NAME = "Server Radio";
    public static final String LAYOUT_GTAV_WHEEL = "gtav_wheel";
    public static final String LAYOUT_GTAVI_CAROUSEL = "gtavi_carousel";
    public static final String STYLE_GTA = "gta";
    public static final String STYLE_MINECRAFT = "minecraft";

    private static final int MAX_NAME_LEN = 128;
    private static final int MAX_ID_LEN = 128;

    private static Data data = new Data();

    private ServerRadioConfig() {
    }

    public static final class ServerStationDef {
        public String id = "";
        public String name = "";
        public String streamUrl = "";
        public String logoUrl = "";

        public ServerStationDef() {
        }

        public ServerStationDef(String id, String name, String streamUrl, String logoUrl) {
            this.id = id == null ? "" : id;
            this.name = name == null ? "" : name;
            this.streamUrl = streamUrl == null ? "" : streamUrl;
            this.logoUrl = logoUrl == null ? "" : logoUrl;
        }
    }

    public static class Data {
        public boolean enabled = false;
        public String serverName = DEFAULT_SERVER_NAME;
        public String uiLayout = LAYOUT_GTAV_WHEEL;
        public String uiStyle = STYLE_GTA;
        public boolean allowPlayerOverride = true;
        public List<ServerStationDef> stations = new ArrayList<>();
    }

    public static Path getConfigPath() {
        return FMLPaths.CONFIGDIR.get().resolve(GtaRadioMod.MOD_ID).resolve("server_radio.json");
    }

    public static synchronized Data get() {
        return data;
    }

    public static synchronized Data load() {
        Path path = getConfigPath();
        if (!Files.exists(path)) {
            data = new Data();
            save();
            return data;
        }

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Data loaded = GSON.fromJson(reader, Data.class);
            data = sanitize(loaded);
        } catch (IOException | RuntimeException e) {
            GtaRadioMod.LOGGER.warn("Failed to load server radio config from {}: {}", path, e.getMessage());
            backupCorruptConfig(path);
            data = new Data();
            save();
        }
        return data;
    }

    public static synchronized void save() {
        data = sanitize(data);
        Path path = getConfigPath();
        Path parent = path.getParent();
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");

        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            GtaRadioMod.LOGGER.warn("Failed to save server radio config to {}: {}", path, e.getMessage());
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
    }

    public static synchronized ServerRadioSyncPayload toPayload() {
        Data current = sanitize(data);
        List<ServerRadioSyncPayload.StationEntry> entries = new ArrayList<>(current.stations.size());
        for (ServerStationDef st : current.stations) {
            entries.add(new ServerRadioSyncPayload.StationEntry(st.id, st.name, st.streamUrl, st.logoUrl));
        }
        return new ServerRadioSyncPayload(
                current.enabled,
                current.serverName,
                current.uiLayout,
                current.uiStyle,
                current.allowPlayerOverride,
                entries
        );
    }

    public static synchronized void setEnabled(boolean enabled) {
        data.enabled = enabled;
        save();
    }

    public static synchronized void setServerName(String serverName) {
        String cleaned = cleanText(serverName, MAX_NAME_LEN);
        data.serverName = cleaned.isEmpty() ? DEFAULT_SERVER_NAME : cleaned;
        save();
    }

    public static synchronized void setUi(String layout, String style) {
        data.uiLayout = normalizeLayoutOrDefault(layout);
        if (style != null) {
            data.uiStyle = normalizeStyleOrDefault(style);
        }
        save();
    }

    public static synchronized void setAllowPlayerOverride(boolean allow) {
        data.allowPlayerOverride = allow;
        save();
    }

    /**
     * Inserts or updates a station by case-insensitive ID.
     *
     * @return true if added/updated, false if station limit would be exceeded
     */
    public static synchronized boolean upsertStation(String id, String streamUrl, String name) {
        String cleanId = cleanText(id, MAX_ID_LEN);
        String cleanUrl = cleanText(streamUrl, ServerRadioSyncPayload.MAX_STR);
        String cleanName = cleanText(name, MAX_NAME_LEN);
        if (cleanName.isEmpty()) {
            cleanName = cleanId;
        }
        for (ServerStationDef st : data.stations) {
            if (st.id.equalsIgnoreCase(cleanId)) {
                st.streamUrl = cleanUrl;
                st.name = cleanName;
                save();
                return true;
            }
        }
        if (data.stations.size() >= ServerRadioSyncPayload.MAX_STATIONS) {
            return false;
        }
        data.stations.add(new ServerStationDef(cleanId, cleanName, cleanUrl, ""));
        save();
        return true;
    }

    public static synchronized boolean setStationLogo(String id, String logoUrl) {
        String cleanLogo = cleanText(logoUrl, ServerRadioSyncPayload.MAX_STR);
        for (ServerStationDef st : data.stations) {
            if (st.id.equalsIgnoreCase(id)) {
                st.logoUrl = cleanLogo;
                save();
                return true;
            }
        }
        return false;
    }

    public static synchronized boolean removeStation(String id) {
        boolean removed = data.stations.removeIf(st -> st.id.equalsIgnoreCase(id));
        if (removed) {
            save();
        }
        return removed;
    }

    public static synchronized List<ServerStationDef> snapshotStations() {
        List<ServerStationDef> copy = new ArrayList<>(data.stations.size());
        for (ServerStationDef st : data.stations) {
            copy.add(new ServerStationDef(st.id, st.name, st.streamUrl, st.logoUrl));
        }
        return copy;
    }

    public static String parseLayout(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (LAYOUT_GTAV_WHEEL.equals(normalized) || LAYOUT_GTAVI_CAROUSEL.equals(normalized)) {
            return normalized;
        }
        return null;
    }

    public static String parseStyle(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (STYLE_GTA.equals(normalized) || STYLE_MINECRAFT.equals(normalized)) {
            return normalized;
        }
        return null;
    }

    public static boolean isValidHttpUrl(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return (lower.startsWith("http://") || lower.startsWith("https://"))
                && trimmed.length() > (lower.startsWith("https://") ? 8 : 7);
    }

    private static Data sanitize(Data raw) {
        Data result = raw == null ? new Data() : raw;
        String cleanName = cleanText(result.serverName, MAX_NAME_LEN);
        result.serverName = cleanName.isEmpty() ? DEFAULT_SERVER_NAME : cleanName;
        result.uiLayout = normalizeLayoutOrDefault(result.uiLayout);
        result.uiStyle = normalizeStyleOrDefault(result.uiStyle);

        List<ServerStationDef> cleanStations = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        if (result.stations != null) {
            for (ServerStationDef st : result.stations) {
                if (st == null) {
                    continue;
                }
                if (cleanStations.size() >= ServerRadioSyncPayload.MAX_STATIONS) {
                    break;
                }
                String id = cleanText(st.id, MAX_ID_LEN);
                if (id.isEmpty()) {
                    continue;
                }
                String key = id.toLowerCase(Locale.ROOT);
                if (!seenIds.add(key)) {
                    continue;
                }
                String url = cleanText(st.streamUrl, ServerRadioSyncPayload.MAX_STR);
                if (!isValidHttpUrl(url)) {
                    GtaRadioMod.LOGGER.warn("Skipping server station '{}' with invalid streamUrl: {}", id, url);
                    continue;
                }
                String name = cleanText(st.name, MAX_NAME_LEN);
                if (name.isEmpty()) {
                    name = id;
                }
                String logo = cleanText(st.logoUrl, ServerRadioSyncPayload.MAX_STR);
                if (!logo.isEmpty() && !isValidHttpUrl(logo)) {
                    GtaRadioMod.LOGGER.warn("Clearing invalid logoUrl on server station '{}': {}", id, logo);
                    logo = "";
                }
                cleanStations.add(new ServerStationDef(id, name, url, logo));
            }
        }
        result.stations = cleanStations;
        return result;
    }

    private static String normalizeLayoutOrDefault(String raw) {
        String parsed = parseLayout(raw);
        return parsed != null ? parsed : LAYOUT_GTAV_WHEEL;
    }

    private static String normalizeStyleOrDefault(String raw) {
        String parsed = parseStyle(raw);
        return parsed != null ? parsed : STYLE_GTA;
    }

    private static String cleanText(String raw, int maxLen) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    private static void backupCorruptConfig(Path path) {
        try {
            Path backup = path.resolveSibling(path.getFileName().toString() + ".bak");
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            GtaRadioMod.LOGGER.debug("Could not back up corrupt server radio config {}: {}", path, e.getMessage());
        }
    }
}
