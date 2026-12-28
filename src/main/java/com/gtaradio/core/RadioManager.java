package com.gtaradio.core;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.CustomRadioStudioScreen;
import com.gtaradio.client.ui.GameSelectorScreen;
import com.gtaradio.client.ui.GtaRadioConfigScreen;
import com.gtaradio.client.ui.GtaViRadioScreen;
import com.gtaradio.client.ui.HudEditorScreen;
import com.gtaradio.client.ui.RadioIconCache;
import com.gtaradio.client.ui.RadioWheelScreen;
import com.gtaradio.client.ui.StationManagerScreen;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import com.gtaradio.network.ServerRadioSyncPayload;
import com.gtaradio.parser.M3uParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Central client-side radio manager.
 * Links radio volume to Minecraft MASTER*MUSIC, pauses vanilla music while playing,
 * handles game pause (Esc), prevents ghost streams on reload, and routes GTA V wheel vs GTA VI carousel.
 */
public final class RadioManager {
    private static final RadioManager INSTANCE = new RadioManager();

    private final RadioAudioEngine audioEngine = new RadioAudioEngine();
    private List<RadioPack> packs = Collections.emptyList();
    private volatile ServerRadioSyncPayload activeServerPayload = null;
    private volatile RadioPack serverPack = null;
    private String savedSoloGame = null;
    private RadioPack activePack;
    private List<RadioStation> visibleStations = Collections.emptyList();
    private int activeStationIndex = -1;
    private long bannerShowUntilMs = 0L;
    private long bannerShownAtMs = 0L;

    private RadioManager() {
    }

    public static RadioManager get() {
        return INSTANCE;
    }

    public void initialize() {
        RadioConfig.ensureDirectoriesAndLoad();
        audioEngine.setVolume(RadioConfig.getSettings().volume);
        reloadPacks();
        // Audio starts stopped on boot; keep UI synced to Radio Off so re-selecting any station immediately plays it
        resetActiveStateToOff();
    }

    public int fullReload(boolean purgeDiskIcons) {
        RadioConfig.loadSettings();
        audioEngine.setVolume(RadioConfig.getSettings().volume);
        RadioIconCache.clearCache(purgeDiskIcons);
        RadioSoundManager.reloadCache();
        return reloadPacks();
    }

    public int reloadPacks() {
        RadioStation prevActive = getActiveStation();
        String prevId = prevActive != null ? prevActive.id() : "off";
        String prevUrl = prevActive != null ? prevActive.streamUrl() : "";
        boolean wasPlaying = audioEngine.isPlayingOrConnecting();
        boolean wasOnServer = isOnServerPack();

        packs = RadioConfig.loadAllPacks();
        audioEngine.reloadSelfRadio();

        if (wasOnServer && hasServerPack()) {
            activePack = serverPack;
        } else {
            String desiredGame = RadioConfig.getSettings().activeGame;
            activePack = packs.stream()
                    .filter(p -> p.displayName().equalsIgnoreCase(desiredGame) || p.id().equalsIgnoreCase(desiredGame))
                    .findFirst()
                    .orElse(packs.isEmpty() ? null : packs.get(0));
        }

        rebuildVisibleStations();

        if (!visibleStations.isEmpty()) {
            int idx = findStationIndexById(prevId);
            if (idx < 0) {
                idx = findStationIndexById("off");
            }
            activeStationIndex = idx >= 0 ? idx : 0;
            RadioIconCache.preload(visibleStations);
        } else {
            activeStationIndex = -1;
        }

        // Prevent ghost streams when the active station gets hidden/removed or its URL changes
        RadioStation current = getActiveStation();
        if (wasPlaying) {
            if (current == null || current.type() == RadioStation.StationType.OFF) {
                audioEngine.stop();
            } else if (!Objects.equals(prevId, current.id()) || !Objects.equals(prevUrl, current.streamUrl())) {
                audioEngine.play(current);
            }
        }

        int count = visibleStations.size();
        GtaRadioMod.LOGGER.info("Chargement de {} jeu(x). Actif: {} ({} station(s) visible(s)).",
                getPacks().size(), activePack != null ? activePack.displayName() : "aucun", count);
        return count;
    }

    public void applyServerConfig(ServerRadioSyncPayload payload) {
        if (payload == null || !payload.enabled()) {
            clearServerConfig();
            return;
        }

        if (savedSoloGame == null) {
            savedSoloGame = RadioConfig.getSettings().activeGame;
        }

        String displayName = (payload.serverName() == null || payload.serverName().isBlank())
                ? "Server Radio"
                : payload.serverName().trim();

        List<RadioStation> stations = new ArrayList<>();
        stations.add(RadioStation.radioOff(displayName));

        Set<String> seenIds = new HashSet<>();
        seenIds.add(RadioStation.ID_OFF);
        for (ServerRadioSyncPayload.StationEntry entry : payload.stations()) {
            if (entry == null || entry.name().isBlank() || entry.streamUrl().isBlank()) {
                continue;
            }
            String stName = entry.name().trim();
            String baseId = entry.id().isBlank() ? M3uParser.slugify(stName) : entry.id().trim();
            if (baseId.isEmpty()
                    || RadioStation.ID_OFF.equalsIgnoreCase(baseId)
                    || RadioStation.ID_SELF_RADIO.equalsIgnoreCase(baseId)
                    || RadioStation.ID_SETTINGS.equalsIgnoreCase(baseId)
                    || RadioStation.ID_GAME_SELECTOR.equalsIgnoreCase(baseId)) {
                baseId = "srv_" + stations.size();
            }
            String uniqueId = baseId;
            int suffix = 2;
            while (!seenIds.add(uniqueId.toLowerCase(Locale.ROOT))) {
                uniqueId = baseId + "_" + suffix++;
            }
            String logo = entry.logoUrl().isBlank() ? null : entry.logoUrl().trim();
            String shortLabel = makeShortLabel(stName);
            stations.add(new RadioStation(
                    uniqueId,
                    stName,
                    shortLabel,
                    displayName,
                    entry.streamUrl().trim(),
                    logo,
                    0xFF4E8DD8,
                    RadioStation.StationType.STREAM
            ));
        }

        if (RadioConfig.LAYOUT_GTAV_WHEEL.equalsIgnoreCase(payload.uiLayout()) && payload.allowPlayerOverride()) {
            stations.add(RadioStation.settingsButton(displayName));
            stations.add(RadioStation.gameSelectorButton(displayName));
        }

        RadioPack builtServerPack = new RadioPack(RadioConfig.SERVER_GAME_ID, displayName, List.copyOf(stations));
        activeServerPayload = payload;
        serverPack = builtServerPack;
        activePack = builtServerPack;

        rebuildVisibleStations();
        resetActiveStateToOff();
        audioEngine.stop();
        RadioIconCache.preload(visibleStations);
        triggerBanner();
    }

    public void clearServerConfig() {
        activeServerPayload = null;
        serverPack = null;
        if (savedSoloGame != null) {
            RadioConfig.getSettings().activeGame = savedSoloGame;
            savedSoloGame = null;
        }
        audioEngine.stop();
        reloadPacks();
    }

    public boolean hasServerPack() {
        return serverPack != null && activeServerPayload != null && activeServerPayload.enabled();
    }

    public boolean isServerLocked() {
        return hasServerPack() && !activeServerPayload.allowPlayerOverride();
    }

    public boolean isOnServerPack() {
        return hasServerPack() && activePack != null && RadioConfig.SERVER_GAME_ID.equals(activePack.id());
    }

    public String getEffectiveUiStyle() {
        if (isOnServerPack()) {
            String serverStyle = activeServerPayload.uiStyle();
            if (RadioConfig.UI_STYLE_GTA.equalsIgnoreCase(serverStyle)) {
                return RadioConfig.UI_STYLE_GTA;
            }
            if (RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(serverStyle)) {
                return RadioConfig.UI_STYLE_MINECRAFT;
            }
        }
        return RadioConfig.getSettings().uiStyle;
    }

    private static String makeShortLabel(String name) {
        if (name == null || name.isBlank()) {
            return "FM";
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
        return clean.substring(0, Math.min(3, clean.length())).toUpperCase(Locale.ROOT);
    }

    public void resetActiveStateToOff() {
        int offIdx = findStationIndexById("off");
        if (offIdx >= 0) {
            activeStationIndex = offIdx;
        } else if (!visibleStations.isEmpty()) {
            activeStationIndex = 0;
        } else {
            activeStationIndex = -1;
        }
    }

    private void rebuildVisibleStations() {
        if (activePack == null) {
            visibleStations = Collections.emptyList();
            return;
        }
        String gameId = activePack.id();
        visibleStations = activePack.stations().stream()
                .filter(st -> st.type() == RadioStation.StationType.OFF || !RadioConfig.isStationHidden(gameId, st.id()))
                .toList();
    }

    public List<RadioPack> getPacks() {
        if (hasServerPack()) {
            List<RadioPack> combined = new ArrayList<>(packs.size() + 1);
            combined.add(serverPack);
            combined.addAll(packs);
            return Collections.unmodifiableList(combined);
        }
        return packs;
    }

    public RadioPack getActivePack() {
        return activePack;
    }

    public List<RadioStation> getStations() {
        return visibleStations;
    }

    public List<RadioStation> getAllStationsUnfiltered() {
        return activePack != null ? activePack.stations() : Collections.emptyList();
    }

    public int getActiveStationIndex() {
        return activeStationIndex;
    }

    public RadioStation getActiveStation() {
        if (activeStationIndex >= 0 && activeStationIndex < visibleStations.size()) {
            return visibleStations.get(activeStationIndex);
        }
        return null;
    }

    public Screen createWheelScreen(boolean openedByHold) {
        boolean useCarousel = (isOnServerPack()
                && RadioConfig.LAYOUT_GTAVI_CAROUSEL.equalsIgnoreCase(activeServerPayload.uiLayout()))
                || (activePack != null && "GTA VI".equalsIgnoreCase(activePack.displayName()))
                || (activePack != null
                && RadioConfig.CUSTOM_GAME_ID.equals(activePack.id())
                && RadioConfig.LAYOUT_GTAVI_CAROUSEL.equalsIgnoreCase(RadioConfig.getSettings().customUiLayout));
        return useCarousel ? new GtaViRadioScreen(openedByHold) : new RadioWheelScreen(openedByHold);
    }

    public void selectStation(int index) {
        if (index < 0 || index >= visibleStations.size()) {
            return;
        }
        RadioStation station = visibleStations.get(index);
        if (station.isUtility()) {
            return;
        }
        activeStationIndex = index;
        RadioConfig.getSettings().lastStationId = station.id();
        RadioConfig.markDirty();

        if (station.type() == RadioStation.StationType.OFF) {
            audioEngine.stop();
        } else {
            syncMinecraftMusicVolume();
            RadioSoundManager.playRadioStatic();
            audioEngine.play(station);
            pauseVanillaMusic();
        }
        triggerBanner();
    }

    public void playTestStation(RadioStation station) {
        if (station == null || station.isUtility()) {
            return;
        }
        if (station.type() == RadioStation.StationType.OFF) {
            audioEngine.stop();
            return;
        }
        syncMinecraftMusicVolume();
        audioEngine.play(station);
        pauseVanillaMusic();
    }

    public void turnOff() {
        int offIdx = findStationIndexById("off");
        if (offIdx >= 0) {
            selectStation(offIdx);
        } else {
            audioEngine.stop();
            triggerBanner();
        }
    }

    public void cycleStation(int delta) {
        if (visibleStations.isEmpty()) {
            return;
        }
        int next = (activeStationIndex + delta) % visibleStations.size();
        if (next < 0) next += visibleStations.size();
        RadioSoundManager.playHover();
        selectStation(next);
    }

    public boolean cycleGame(int delta) {
        if (isServerLocked()) {
            return false;
        }
        List<RadioPack> allPacks = getPacks();
        if (allPacks.size() <= 1) {
            return false;
        }
        int cur = 0;
        for (int i = 0; i < allPacks.size(); i++) {
            if (activePack != null && allPacks.get(i).id().equals(activePack.id())) {
                cur = i;
                break;
            }
        }
        int next = ((cur + delta) % allPacks.size() + allPacks.size()) % allPacks.size();
        switchPack(allPacks.get(next).id());
        return true;
    }

    public boolean switchPack(String packNameOrId) {
        RadioPack currentServer = this.serverPack;
        boolean targetsServer = hasServerPack() && currentServer != null
                && (currentServer.displayName().equalsIgnoreCase(packNameOrId)
                || currentServer.id().equalsIgnoreCase(packNameOrId));
        if (isServerLocked() && !targetsServer) {
            return false;
        }
        if (targetsServer) {
            activePack = currentServer;
            rebuildVisibleStations();
            resetActiveStateToOff();
            audioEngine.stop();
            RadioIconCache.preload(visibleStations);
            triggerBanner();
            return true;
        }
        for (RadioPack pack : packs) {
            if (pack.displayName().equalsIgnoreCase(packNameOrId) || pack.id().equalsIgnoreCase(packNameOrId)) {
                activePack = pack;
                RadioConfig.getSettings().activeGame = pack.displayName();
                RadioConfig.saveSettings();
                rebuildVisibleStations();
                resetActiveStateToOff();
                audioEngine.stop();
                RadioIconCache.preload(visibleStations);
                triggerBanner();
                return true;
            }
        }
        return false;
    }

    public void toggleMute() {
        audioEngine.setMuted(!audioEngine.isMuted());
        triggerBanner();
    }

    public void setVolume(float vol) {
        float clamped = Math.round(Math.max(0.0f, Math.min(1.0f, vol)) * 100.0f) / 100.0f;
        audioEngine.setVolume(clamped);
        RadioConfig.getSettings().volume = clamped;
        RadioConfig.markDirty();
        triggerBanner();
    }

    public void adjustVolume(float delta) {
        setVolume(audioEngine.getVolume() + delta);
    }

    public void shutdown() {
        RadioConfig.saveIfDirty(true);
        audioEngine.stop();
    }

    public RadioAudioEngine getAudioEngine() {
        return audioEngine;
    }

    public boolean shouldShowBanner() {
        String mode = RadioConfig.getSettings().hudMode;
        if (RadioConfig.HUD_MODE_OFF.equalsIgnoreCase(mode)) {
            return false;
        }
        if (RadioConfig.HUD_MODE_ALWAYS.equalsIgnoreCase(mode)) {
            RadioStation st = getActiveStation();
            return st != null && (st.type() != RadioStation.StationType.OFF || System.currentTimeMillis() < bannerShowUntilMs);
        }
        return System.currentTimeMillis() < bannerShowUntilMs;
    }

    public float getBannerAlpha() {
        String mode = RadioConfig.getSettings().hudMode;
        if (RadioConfig.HUD_MODE_ALWAYS.equalsIgnoreCase(mode)) {
            RadioStation st = getActiveStation();
            if (st != null && st.type() != RadioStation.StationType.OFF) {
                return 1.0f;
            }
        }
        long now = System.currentTimeMillis();
        long elapsed = now - bannerShownAtMs;
        long remaining = bannerShowUntilMs - now;
        if (remaining <= 0) {
            return 0.0f;
        }
        if (elapsed < 150L) {
            return Math.max(0.0f, elapsed / 150.0f);
        }
        if (remaining < 400L) {
            return Math.max(0.0f, remaining / 400.0f);
        }
        return 1.0f;
    }

    public void triggerBanner() {
        long now = System.currentTimeMillis();
        bannerShownAtMs = now;
        bannerShowUntilMs = now + 3000L;
    }

    public void onClientTick() {
        RadioConfig.saveIfDirty(false);
        syncMinecraftMusicVolume();
        Minecraft mc = Minecraft.getInstance();
        boolean inModConfig = mc.screen instanceof GtaRadioConfigScreen
                || mc.screen instanceof StationManagerScreen
                || mc.screen instanceof HudEditorScreen
                || mc.screen instanceof GameSelectorScreen
                || mc.screen instanceof CustomRadioStudioScreen;
        boolean paused = RadioConfig.getSettings().pauseOnGamePause && mc.isPaused() && !inModConfig;
        audioEngine.setPausedByGame(paused);

        if (!paused
                && RadioConfig.getSettings().duckMinecraftMusic
                && audioEngine.getStatus() == RadioAudioEngine.Status.PLAYING
                && audioEngine.getEffectiveVolume() > 0.001f) {
            pauseVanillaMusic();
        }
    }

    private void syncMinecraftMusicVolume() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) {
            return;
        }
        if (RadioConfig.getSettings().linkVolumeToMinecraftMusic) {
            float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            float music = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            audioEngine.setMinecraftMusicMultiplier(master * music);
        } else {
            audioEngine.setMinecraftMusicMultiplier(1.0f);
        }
    }

    private void pauseVanillaMusic() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getMusicManager() != null) {
            mc.getMusicManager().stopPlaying();
        }
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().stop(null, SoundSource.MUSIC);
        }
    }

    private int findStationIndexById(String id) {
        if (id == null) {
            return -1;
        }
        for (int i = 0; i < visibleStations.size(); i++) {
            if (visibleStations.get(i).id().equalsIgnoreCase(id)) {
                return i;
            }
        }
        return -1;
    }
}
