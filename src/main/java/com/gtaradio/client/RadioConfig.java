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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages config/gtaradio/ settings, unified gtaradio.m3u playlist, icon cache, custom sounds, and self_radio MP3s.
 */
public final class RadioConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final String SOUND_MODE_GTA = "gta";
    public static final String SOUND_MODE_DEFAULT = "default";
    public static final String SOUND_MODE_OFF = "off";

    public static final String HUD_MODE_TOAST = "toast";
    public static final String HUD_MODE_ALWAYS = "always";
    public static final String HUD_MODE_OFF = "off";

    public static final String UI_STYLE_GTA = "gta";
    public static final String UI_STYLE_MINECRAFT = "minecraft";

    public static final Path CONFIG_DIR = FMLPaths.CONFIGDIR.get().resolve("gtaradio");
    public static final Path PLAYLIST_FILE = CONFIG_DIR.resolve("gtaradio.m3u");
    public static final Path ICON_CACHE_DIR = CONFIG_DIR.resolve("cache").resolve("icons");
    public static final Path SOUNDS_DIR = CONFIG_DIR.resolve("sounds");
    public static final Path SELF_RADIO_DIR = CONFIG_DIR.resolve("self_radio");
    public static final Path SETTINGS_FILE = CONFIG_DIR.resolve("settings.json");

    public static class Settings {
        public String activeGame = GtaVStationOrder.GROUP_NAME;
        public boolean gtavOnlineMode = true;
        public String lastStationId = "off";
        public float volume = 1.0f;
        public boolean linkVolumeToMinecraftMusic = true;
        public float uiSoundVolume = 0.70f;
        public String soundMode = SOUND_MODE_GTA;
        public boolean duckMinecraftMusic = true;
        public String hudMode = HUD_MODE_TOAST;
        public String uiStyle = UI_STYLE_GTA;
        public boolean blurBackground = true;
        public boolean includeSelfRadio = true;
        public boolean shuffleSelfRadio = true;
        public Map<String, List<String>> hiddenStationsByGame = new HashMap<>();
        public Map<String, List<String>> customOrderByGame = new HashMap<>();
    }

    private static Settings settings = new Settings();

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

    public static void loadSettings() {
        if (!Files.exists(SETTINGS_FILE)) {
            saveSettings();
            return;
        }
        try {
            String json = Files.readString(SETTINGS_FILE, StandardCharsets.UTF_8);
            Settings loaded = GSON.fromJson(json, Settings.class);
            if (loaded != null) {
                loaded.volume = clamp01(loaded.volume, 1.0f);
                loaded.uiSoundVolume = clamp01(loaded.uiSoundVolume, 0.70f);
                if (loaded.activeGame == null || loaded.activeGame.isBlank()) {
                    loaded.activeGame = GtaVStationOrder.GROUP_NAME;
                }
                if (loaded.soundMode == null || loaded.soundMode.isBlank()) {
                    loaded.soundMode = SOUND_MODE_GTA;
                }
                if (loaded.hudMode == null || loaded.hudMode.isBlank()) {
                    loaded.hudMode = HUD_MODE_TOAST;
                }
                if (loaded.uiStyle == null || loaded.uiStyle.isBlank()) {
                    loaded.uiStyle = UI_STYLE_GTA;
                }
                if (loaded.hiddenStationsByGame == null) {
                    loaded.hiddenStationsByGame = new HashMap<>();
                }
                if (loaded.customOrderByGame == null) {
                    loaded.customOrderByGame = new HashMap<>();
                }
                settings = loaded;
            }
        } catch (IOException e) {
            GtaRadioMod.LOGGER.warn("Erreur lecture {}, valeurs par défaut utilisées.", SETTINGS_FILE, e);
        }
    }

    public static void saveSettings() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.writeString(SETTINGS_FILE, GSON.toJson(settings), StandardCharsets.UTF_8);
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

    public static List<RadioPack> loadAllPacks() {
        List<RadioPack> packs = new ArrayList<>();
        if (!Files.isRegularFile(PLAYLIST_FILE)) {
            return packs;
        }

        try {
            Map<String, List<RadioStation>> grouped = M3uParser.parseGrouped(PLAYLIST_FILE, CONFIG_DIR);
            for (Map.Entry<String, List<RadioStation>> entry : grouped.entrySet()) {
                String groupName = entry.getKey();
                List<RadioStation> stations = new ArrayList<>(entry.getValue());

                if (settings.includeSelfRadio) {
                    Path localSelfIcon = CONFIG_DIR.resolve("self_radio.png");
                    stations.add(RadioStation.selfRadio(
                            groupName,
                            Files.isRegularFile(localSelfIcon) ? localSelfIcon.toAbsolutePath().toString() : null
                    ));
                }
                stations.add(RadioStation.radioOff(groupName));

                if (groupName.equalsIgnoreCase(GtaVStationOrder.GROUP_NAME)) {
                    stations = GtaVStationOrder.arrange(stations, settings.gtavOnlineMode);
                }

                String gameId = M3uParser.slugify(groupName);
                List<String> customOrder = settings.customOrderByGame.get(gameId);
                if (customOrder != null && !customOrder.isEmpty()) {
                    stations = applyCustomOrder(stations, customOrder);
                }

                packs.add(new RadioPack(gameId, groupName, stations));
            }
        } catch (IOException e) {
            GtaRadioMod.LOGGER.error("Erreur lors du parsing de {}", PLAYLIST_FILE, e);
        }

        return packs;
    }

    private static List<RadioStation> applyCustomOrder(List<RadioStation> defaultList, List<String> customOrder) {
        Map<String, RadioStation> map = new LinkedHashMap<>();
        for (RadioStation s : defaultList) {
            map.put(s.id(), s);
        }
        List<RadioStation> result = new ArrayList<>();
        for (String id : customOrder) {
            RadioStation s = map.remove(id);
            if (s != null) {
                result.add(s);
            }
        }
        result.addAll(map.values());
        return result;
    }

    private static float clamp01(float val, float fallback) {
        if (!Float.isFinite(val)) {
            return fallback;
        }
        return Math.max(0.0f, Math.min(1.0f, val));
    }
}
