package com.gtaradio.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.gtaradio.GtaRadioMod;
import com.gtaradio.model.GtaVStationOrder;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import com.gtaradio.parser.M3uParser;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Manages config/gtaradio/ settings (atomic writes, corruption recovery, debounced saves),
 * unified gtaradio.m3u playlist, icon cache, custom sounds, and self_radio folder.
 */
public final class RadioConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final String SOUND_MODE_GTA = "gta";
    public static final String SOUND_MODE_DEFAULT = "default";
    public static final String SOUND_MODE_OFF = "off";
    private static final Set<String> VALID_SOUND_MODES = Set.of(SOUND_MODE_GTA, SOUND_MODE_DEFAULT, SOUND_MODE_OFF);

    public static final String HUD_MODE_TOAST = "toast";
    public static final String HUD_MODE_ALWAYS = "always";
    public static final String HUD_MODE_OFF = "off";
    private static final Set<String> VALID_HUD_MODES = Set.of(HUD_MODE_TOAST, HUD_MODE_ALWAYS, HUD_MODE_OFF);

    public static final String UI_STYLE_GTA = "gta";
    public static final String UI_STYLE_MINECRAFT = "minecraft";
    private static final Set<String> VALID_UI_STYLES = Set.of(UI_STYLE_GTA, UI_STYLE_MINECRAFT);

    public static final String HUD_FONT_AUTO = "auto";
    public static final String HUD_FONT_GTA_CONDENSED = "gta_condensed";
    public static final String HUD_FONT_GTA_SANS = "gta_sans";
    public static final String HUD_FONT_MINECRAFT = "minecraft";
    private static final Set<String> VALID_HUD_FONTS = Set.of(
            HUD_FONT_AUTO, HUD_FONT_GTA_CONDENSED, HUD_FONT_GTA_SANS, HUD_FONT_MINECRAFT
    );

    public static final String HUD_ALIGN_AUTO = "auto";
    public static final String HUD_ALIGN_LEFT = "left";
    public static final String HUD_ALIGN_CENTER = "center";
    public static final String HUD_ALIGN_RIGHT = "right";
    private static final Set<String> VALID_HUD_ALIGNS = Set.of(
            HUD_ALIGN_AUTO, HUD_ALIGN_LEFT, HUD_ALIGN_CENTER, HUD_ALIGN_RIGHT
    );

    public static final String HUD_LAYOUT_STACKED = "stacked";
    public static final String HUD_LAYOUT_COMPACT = "compact";
    private static final Set<String> VALID_HUD_LAYOUTS = Set.of(HUD_LAYOUT_STACKED, HUD_LAYOUT_COMPACT);
    private static final int CURRENT_SETTINGS_VERSION = 2;

    public static final String LAYOUT_GTAV_WHEEL = "gtav_wheel";
    public static final String LAYOUT_GTAVI_CAROUSEL = "gtavi_carousel";
    private static final Set<String> VALID_LAYOUTS = Set.of(LAYOUT_GTAV_WHEEL, LAYOUT_GTAVI_CAROUSEL);

    public static final String CUSTOM_GAME_ID = "custom_radio";
    public static final String CUSTOM_GAME_NAME = "My Radio";
    public static final String SERVER_GAME_ID = "server_radio";

    public static final Path CONFIG_DIR = FMLPaths.CONFIGDIR.get().resolve("gtaradio");
    public static final Path PLAYLIST_FILE = CONFIG_DIR.resolve("gtaradio.m3u");
    public static final Path ICON_CACHE_DIR = CONFIG_DIR.resolve("cache").resolve("icons");
    public static final Path SOUNDS_DIR = CONFIG_DIR.resolve("sounds");
    public static final Path SELF_RADIO_DIR = CONFIG_DIR.resolve("self_radio");
    public static final Path CUSTOM_AUDIO_DIR = CONFIG_DIR.resolve("custom_audio");
    public static final Path CUSTOM_LOGOS_DIR = CUSTOM_AUDIO_DIR.resolve("logos");
    public static final Path SETTINGS_FILE = CONFIG_DIR.resolve("settings.json");

    public static class CustomStationDef {
        public String id = "";
        public String name = "";
        public String streamUrl = "";
        public String logoSource = "";
        public boolean isLocalPlaylist = false;
        public List<String> localFiles = new ArrayList<>();
    }

    public static class Settings {
        public int settingsVersion = CURRENT_SETTINGS_VERSION;
        public String activeGame = GtaVStationOrder.GROUP_NAME;
        public boolean gtavOnlineMode = true;
        public String lastStationId = "off";
        public float volume = 1.0f;
        public boolean linkVolumeToMinecraftMusic = true;
        public float uiSoundVolume = 0.70f;
        public String soundMode = SOUND_MODE_GTA;
        public boolean duckMinecraftMusic = true;
        public boolean pauseOnGamePause = false;
        public String hudMode = HUD_MODE_TOAST;
        public String uiStyle = UI_STYLE_GTA;
        public String hudFont = HUD_FONT_AUTO;
        public float hudScale = 1.0f;
        public float hudX = 0.5f;
        public float hudY = 0.03f;
        public String hudAlign = HUD_ALIGN_AUTO;
        public String hudLayout = HUD_LAYOUT_STACKED;
        public boolean hudBackground = false;
        public boolean hudShowLogo = true;
        public boolean hudShowTrack = true;
        public float gtavWheelScale = 1.0f;
        public float gtaviCarouselScale = 1.0f;
        public boolean blurBackground = true;
        public boolean includeSelfRadio = true;
        public boolean shuffleSelfRadio = true;
        public String customUiLayout = LAYOUT_GTAV_WHEEL;
        public List<CustomStationDef> customStations = new ArrayList<>();
        public Map<String, List<String>> hiddenStationsByGame = new HashMap<>();
        public Map<String, List<String>> customOrderByGame = new HashMap<>();
    }

    private static volatile Settings settings = new Settings();
    private static volatile long dirtyAtMs = 0L;

    private RadioConfig() {
    }

    public static Settings getSettings() {
        return settings;
    }

    public static void ensureDirectoriesAndLoad() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.createDirectories(ICON_CACHE_DIR);
            Files.createDirectories(SOUNDS_DIR);
            Files.createDirectories(SELF_RADIO_DIR);
            Files.createDirectories(CUSTOM_AUDIO_DIR);
            Files.createDirectories(CUSTOM_LOGOS_DIR);
            installDefaultPlaylistIfMissing();
            loadSettings();
        } catch (IOException e) {
            GtaRadioMod.LOGGER.error("Impossible d'initialiser config/gtaradio", e);
        }
    }

    private static void installDefaultPlaylistIfMissing() throws IOException {
        if (!Files.exists(PLAYLIST_FILE)) {
            try (InputStream is = RadioConfig.class.getResourceAsStream("/assets/gtaradio/default/gtaradio.m3u")) {
                if (is != null) {
                    Files.copy(is, PLAYLIST_FILE);
                    GtaRadioMod.LOGGER.info("Playlist gtaradio.m3u par défaut installée dans {}", PLAYLIST_FILE);
                }
            }
        }
    }

    public static synchronized void loadSettings() {
        if (!Files.exists(SETTINGS_FILE)) {
            settings = new Settings();
            saveSettings();
            return;
        }
        try {
            String json = Files.readString(SETTINGS_FILE, StandardCharsets.UTF_8);
            if (!json.isEmpty() && json.charAt(0) == '\uFEFF') {
                json = json.substring(1);
            }
            Settings loaded = GSON.fromJson(json, Settings.class);
            if (loaded == null) {
                throw new IllegalStateException("settings.json est vide");
            }
            boolean needsMigration = loaded.settingsVersion < CURRENT_SETTINGS_VERSION;
            settings = sanitize(loaded);
            dirtyAtMs = 0L;
            if (needsMigration) {
                saveSettings();
            }
        } catch (IOException | RuntimeException e) {
            GtaRadioMod.LOGGER.warn("Erreur lecture {} ({}), sauvegarde .bak et réinitialisation.", SETTINGS_FILE, e.getMessage());
            try {
                Path backup = CONFIG_DIR.resolve("settings.json.bak");
                Files.copy(SETTINGS_FILE, backup, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
            settings = new Settings();
            saveSettings();
        }
    }

    private static Settings sanitize(Settings loaded) {
        loaded.volume = clamp01(loaded.volume, 1.0f);
        loaded.uiSoundVolume = clamp01(loaded.uiSoundVolume, 0.70f);
        if (loaded.activeGame == null || loaded.activeGame.isBlank()) {
            loaded.activeGame = GtaVStationOrder.GROUP_NAME;
        }
        if (loaded.lastStationId == null || loaded.lastStationId.isBlank()) {
            loaded.lastStationId = "off";
        }
        if (loaded.settingsVersion < CURRENT_SETTINGS_VERSION) {
            // Migrate existing users to non-pausing Esc radio by default (can still be re-enabled in Audio)
            loaded.pauseOnGamePause = false;
            loaded.settingsVersion = CURRENT_SETTINGS_VERSION;
        }
        loaded.soundMode = validateEnum(loaded.soundMode, VALID_SOUND_MODES, SOUND_MODE_GTA);
        loaded.hudMode = validateEnum(loaded.hudMode, VALID_HUD_MODES, HUD_MODE_TOAST);
        loaded.uiStyle = validateEnum(loaded.uiStyle, VALID_UI_STYLES, UI_STYLE_GTA);
        loaded.hudFont = validateEnum(loaded.hudFont, VALID_HUD_FONTS, HUD_FONT_AUTO);
        loaded.hudAlign = validateEnum(loaded.hudAlign, VALID_HUD_ALIGNS, HUD_ALIGN_AUTO);
        loaded.hudLayout = validateEnum(loaded.hudLayout, VALID_HUD_LAYOUTS, HUD_LAYOUT_STACKED);
        loaded.hudScale = clampRange(loaded.hudScale, 0.5f, 2.0f, 1.0f);
        loaded.gtavWheelScale = clampRange(loaded.gtavWheelScale, 0.5f, 1.3f, 1.0f);
        loaded.gtaviCarouselScale = clampRange(loaded.gtaviCarouselScale, 0.5f, 1.3f, 1.0f);
        loaded.hudX = clamp01(loaded.hudX, 0.5f);
        loaded.hudY = clamp01(loaded.hudY, 0.03f);
        loaded.customUiLayout = validateEnum(loaded.customUiLayout, VALID_LAYOUTS, LAYOUT_GTAV_WHEEL);
        loaded.customStations = sanitizeCustomStations(loaded.customStations);
        loaded.hiddenStationsByGame = sanitizeStringListMap(loaded.hiddenStationsByGame);
        loaded.customOrderByGame = sanitizeStringListMap(loaded.customOrderByGame);
        return loaded;
    }

    private static String validateEnum(String raw, Set<String> valid, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return valid.contains(norm) ? norm : fallback;
    }

    private static Map<String, List<String>> sanitizeStringListMap(Map<String, List<String>> raw) {
        Map<String, List<String>> clean = new HashMap<>();
        if (raw == null) {
            return clean;
        }
        for (Map.Entry<String, List<String>> e : raw.entrySet()) {
            if (e.getKey() == null || e.getKey().isBlank() || e.getValue() == null) {
                continue;
            }
            List<String> list = new ArrayList<>();
            for (String v : e.getValue()) {
                if (v != null && !v.isBlank() && !list.contains(v)) {
                    list.add(v);
                }
            }
            clean.put(e.getKey(), list);
        }
        return clean;
    }

    public static void markDirty() {
        dirtyAtMs = System.currentTimeMillis();
    }

    public static void saveIfDirty(boolean force) {
        long at = dirtyAtMs;
        if (at == 0L) {
            return;
        }
        if (force || (System.currentTimeMillis() - at) >= 600L) {
            saveSettings();
        }
    }

    public static synchronized void saveSettings() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Path tmp = CONFIG_DIR.resolve("settings.json.tmp");
            Files.writeString(tmp, GSON.toJson(settings), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, SETTINGS_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, SETTINGS_FILE, StandardCopyOption.REPLACE_EXISTING);
            }
            dirtyAtMs = 0L;
        } catch (IOException e) {
            GtaRadioMod.LOGGER.error("Impossible de sauvegarder {}", SETTINGS_FILE, e);
        }
    }

    public static List<String> getHiddenIds(String gameKey) {
        return settings.hiddenStationsByGame.computeIfAbsent(gameKey, k -> new ArrayList<>());
    }

    public static boolean isStationHidden(String gameKey, String stationId) {
        List<String> hidden = settings.hiddenStationsByGame.get(gameKey);
        return hidden != null && hidden.contains(stationId);
    }

    public static void setStationHidden(String gameKey, String stationId, boolean hidden) {
        if ("off".equalsIgnoreCase(stationId)) {
            return;
        }
        List<String> list = getHiddenIds(gameKey);
        if (hidden) {
            if (!list.contains(stationId)) {
                list.add(stationId);
            }
        } else {
            list.remove(stationId);
        }
        saveSettings();
    }

    private static List<CustomStationDef> sanitizeCustomStations(List<CustomStationDef> raw) {
        List<CustomStationDef> clean = new ArrayList<>();
        if (raw == null) {
            return clean;
        }
        Set<String> seenIds = new java.util.HashSet<>();
        for (CustomStationDef def : raw) {
            if (def == null) {
                continue;
            }
            if (def.name == null || def.name.isBlank()) {
                continue;
            }
            String id = (def.id == null || def.id.isBlank()) ? M3uParser.slugify(def.name) : M3uParser.slugify(def.id);
            if (id.isEmpty()) {
                id = "station_" + (clean.size() + 1);
            }
            String uniqueId = id;
            int suffix = 2;
            while (!seenIds.add(uniqueId)) {
                uniqueId = id + "_" + suffix++;
            }
            CustomStationDef copy = new CustomStationDef();
            copy.id = uniqueId;
            copy.name = def.name.trim();
            copy.streamUrl = def.streamUrl == null ? "" : def.streamUrl.trim();
            copy.logoSource = def.logoSource == null ? "" : def.logoSource.trim();
            copy.isLocalPlaylist = def.isLocalPlaylist;
            copy.localFiles = new ArrayList<>();
            if (def.localFiles != null) {
                for (String f : def.localFiles) {
                    if (f != null && !f.isBlank() && !copy.localFiles.contains(f.trim())) {
                        copy.localFiles.add(f.trim());
                    }
                }
            }
            clean.add(copy);
        }
        return clean;
    }

    public static List<String> getLocalPlaylistFiles(String stationId) {
        if (stationId == null || stationId.isBlank() || settings.customStations == null) {
            return List.of();
        }
        for (CustomStationDef def : settings.customStations) {
            if (def != null && stationId.equalsIgnoreCase(def.id)) {
                return def.localFiles != null ? List.copyOf(def.localFiles) : List.of();
            }
        }
        return List.of();
    }

    public static List<RadioPack> loadOfficialPacksOnly() {
        List<RadioPack> packs = new ArrayList<>();
        if (!Files.isRegularFile(PLAYLIST_FILE)) {
            return packs;
        }
        try {
            Map<String, List<RadioStation>> grouped = M3uParser.parseGrouped(PLAYLIST_FILE, CONFIG_DIR);
            for (Map.Entry<String, List<RadioStation>> entry : grouped.entrySet()) {
                String groupName = entry.getKey();
                List<RadioStation> stations = new ArrayList<>(entry.getValue());
                if (groupName.equalsIgnoreCase(GtaVStationOrder.GROUP_NAME)) {
                    stations = GtaVStationOrder.arrange(stations, settings.gtavOnlineMode);
                }
                String gameId = M3uParser.slugify(groupName);
                packs.add(new RadioPack(gameId, groupName, stations));
            }
        } catch (IOException | RuntimeException e) {
            GtaRadioMod.LOGGER.error("Erreur lors du parsing officiel de {}", PLAYLIST_FILE, e);
        }
        return packs;
    }

    public static List<RadioPack> loadAllPacks() {
        List<RadioPack> packs = new ArrayList<>();
        if (Files.isRegularFile(PLAYLIST_FILE)) {
            try {
                Map<String, List<RadioStation>> grouped = M3uParser.parseGrouped(PLAYLIST_FILE, CONFIG_DIR);
                for (Map.Entry<String, List<RadioStation>> entry : grouped.entrySet()) {
                    String groupName = entry.getKey();
                    List<RadioStation> stations = new ArrayList<>();
                    // Always keep Radio Off at index 0 (6 o'clock position) across all games
                    stations.add(RadioStation.radioOff(groupName));
                    stations.addAll(entry.getValue());

                    if (settings.includeSelfRadio) {
                        Path localSelfIcon = CONFIG_DIR.resolve("self_radio.png");
                        stations.add(RadioStation.selfRadio(
                                groupName,
                                Files.isRegularFile(localSelfIcon) ? localSelfIcon.toAbsolutePath().toString() : null
                        ));
                    }

                    if (groupName.equalsIgnoreCase(GtaVStationOrder.GROUP_NAME)) {
                        stations = GtaVStationOrder.arrange(stations, settings.gtavOnlineMode);
                    }

                    // Wheel utility badges (Settings + Select Radio) on non-GTA-VI games
                    if (!"GTA VI".equalsIgnoreCase(groupName)) {
                        stations = new ArrayList<>(stations);
                        stations.add(RadioStation.settingsButton(groupName));
                        stations.add(RadioStation.gameSelectorButton(groupName));
                    }

                    String gameId = M3uParser.slugify(groupName);
                    List<String> customOrder = settings.customOrderByGame.get(gameId);
                    if (customOrder != null && !customOrder.isEmpty()) {
                        stations = applyCustomOrder(stations, customOrder);
                    }

                    packs.add(new RadioPack(gameId, groupName, stations));
                }
            } catch (IOException | RuntimeException e) {
                GtaRadioMod.LOGGER.error("Erreur lors du parsing de {}", PLAYLIST_FILE, e);
            }
        }

        // Always append the player's customizable "My Radio" pack
        packs.add(buildCustomPack());
        return packs;
    }

    public static RadioPack buildCustomPack() {
        List<RadioStation> stations = new ArrayList<>();
        stations.add(RadioStation.radioOff(CUSTOM_GAME_NAME));

        if (settings.customStations != null) {
            for (CustomStationDef def : settings.customStations) {
                if (def == null || def.name == null || def.name.isBlank()) {
                    continue;
                }
                String logo = (def.logoSource == null || def.logoSource.isBlank()) ? null : def.logoSource.trim();
                if (def.isLocalPlaylist) {
                    stations.add(RadioStation.localPlaylist(def.id, def.name, CUSTOM_GAME_NAME, def.id, logo));
                } else {
                    String shortLabel = def.name.length() <= 3
                            ? def.name.toUpperCase(Locale.ROOT)
                            : def.name.substring(0, 3).toUpperCase(Locale.ROOT);
                    stations.add(new RadioStation(
                            def.id,
                            def.name,
                            shortLabel,
                            CUSTOM_GAME_NAME,
                            def.streamUrl == null ? "" : def.streamUrl,
                            logo,
                            0xFF4E8DD8,
                            RadioStation.StationType.STREAM
                    ));
                }
            }
        }

        if (settings.includeSelfRadio) {
            Path localSelfIcon = CONFIG_DIR.resolve("self_radio.png");
            stations.add(RadioStation.selfRadio(
                    CUSTOM_GAME_NAME,
                    Files.isRegularFile(localSelfIcon) ? localSelfIcon.toAbsolutePath().toString() : null
            ));
        }

        if (LAYOUT_GTAV_WHEEL.equalsIgnoreCase(settings.customUiLayout)) {
            stations.add(RadioStation.settingsButton(CUSTOM_GAME_NAME));
            stations.add(RadioStation.gameSelectorButton(CUSTOM_GAME_NAME));
        }

        List<String> customOrder = settings.customOrderByGame.get(CUSTOM_GAME_ID);
        if (customOrder != null && !customOrder.isEmpty()) {
            stations = applyCustomOrder(stations, customOrder);
        }
        return new RadioPack(CUSTOM_GAME_ID, CUSTOM_GAME_NAME, stations);
    }

    private static List<RadioStation> applyCustomOrder(List<RadioStation> defaultList, List<String> customOrder) {
        Map<String, RadioStation> map = new LinkedHashMap<>();
        for (RadioStation s : defaultList) {
            map.put(s.id(), s);
        }
        List<RadioStation> result = new ArrayList<>();
        RadioStation off = map.remove("off");
        if (off != null) {
            result.add(off);
        }
        for (String id : customOrder) {
            if (id == null || Objects.equals(id, "off")) {
                continue;
            }
            RadioStation s = map.remove(id);
            if (s != null) {
                result.add(s);
            }
        }
        result.addAll(map.values());
        return result;
    }

    private static float clamp01(float val, float fallback) {
        return clampRange(val, 0.0f, 1.0f, fallback);
    }

    private static float clampRange(float val, float min, float max, float fallback) {
        if (!Float.isFinite(val)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, val));
    }
}
