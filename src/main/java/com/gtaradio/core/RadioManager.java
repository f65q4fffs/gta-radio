package com.gtaradio.core;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.GtaViRadioScreen;
import com.gtaradio.client.ui.RadioIconCache;
import com.gtaradio.client.ui.RadioWheelScreen;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.sounds.SoundSource;

import java.util.Collections;
import java.util.List;

/**
 * Central client-side radio manager.
 * Links radio volume to Minecraft MASTER*MUSIC, pauses vanilla music while playing,
 * filters hidden stations, and opens the right UI for GTA V (wheel) vs GTA VI (carousel).
 */
public final class RadioManager {
    private static final RadioManager INSTANCE = new RadioManager();

    private final RadioAudioEngine audioEngine = new RadioAudioEngine();
    private List<RadioPack> packs = Collections.emptyList();
    private RadioPack activePack;
    private List<RadioStation> visibleStations = Collections.emptyList();
    private int activeStationIndex = -1;
    private long bannerShowUntilMs = 0;

    private RadioManager() {
    }

    public static RadioManager get() {
        return INSTANCE;
    }

    public void initialize() {
        RadioConfig.ensureDirectoriesAndLoad();
        audioEngine.setVolume(RadioConfig.getSettings().volume);
        reloadPacks();
    }

    public int reloadPacks() {
        RadioStation prevActive = getActiveStation();
        String prevId = prevActive != null ? prevActive.id() : RadioConfig.getSettings().lastStationId;

        packs = RadioConfig.loadAllPacks();
        String desiredGame = RadioConfig.getSettings().activeGame;
        activePack = packs.stream()
                .filter(p -> p.displayName().equalsIgnoreCase(desiredGame) || p.id().equalsIgnoreCase(desiredGame))
                .findFirst()
                .orElse(packs.isEmpty() ? null : packs.get(0));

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

        int count = visibleStations.size();
        GtaRadioMod.LOGGER.info("Chargement de {} jeu(x). Actif: {} ({} station(s) visible(s)).",
                packs.size(), activePack != null ? activePack.displayName() : "aucun", count);
        return count;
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
        if (activePack != null && activePack.displayName().equalsIgnoreCase("GTA VI")) {
            return new GtaViRadioScreen(openedByHold);
        }
        return new RadioWheelScreen(openedByHold);
    }

    public void selectStation(int index) {
        if (index < 0 || index >= visibleStations.size()) {
            return;
        }
        activeStationIndex = index;
        RadioStation station = visibleStations.get(index);
        RadioConfig.getSettings().lastStationId = station.id();
        RadioConfig.saveSettings();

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

    public void turnOff() {
        int offIdx = findStationIndexById("off");
        if (offIdx >= 0) {
            selectStation(offIdx);
        } else {
            audioEngine.stop();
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

    public void switchPack(String packNameOrId) {
        for (RadioPack pack : packs) {
            if (pack.displayName().equalsIgnoreCase(packNameOrId) || pack.id().equalsIgnoreCase(packNameOrId)) {
                activePack = pack;
                RadioConfig.getSettings().activeGame = pack.displayName();
                RadioConfig.saveSettings();
                rebuildVisibleStations();
                activeStationIndex = Math.max(0, findStationIndexById("off"));
                audioEngine.stop();
                RadioIconCache.preload(visibleStations);
                triggerBanner();
                return;
            }
        }
    }

    public void toggleMute() {
        audioEngine.setMuted(!audioEngine.isMuted());
        triggerBanner();
    }

    public void adjustVolume(float delta) {
        float next = Math.max(0.0f, Math.min(1.0f, audioEngine.getVolume() + delta));
        audioEngine.setVolume(next);
        RadioConfig.getSettings().volume = next;
        RadioConfig.saveSettings();
        triggerBanner();
    }

    public void shutdown() {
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

    public void triggerBanner() {
        bannerShowUntilMs = System.currentTimeMillis() + 3000L;
    }

    public void onClientTick() {
        syncMinecraftMusicVolume();
        if (RadioConfig.getSettings().duckMinecraftMusic && audioEngine.isPlayingOrConnecting() && !audioEngine.isMuted()) {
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
        for (int i = 0; i < visibleStations.size(); i++) {
            if (visibleStations.get(i).id().equalsIgnoreCase(id)) {
                return i;
            }
        }
        return -1;
    }
}
