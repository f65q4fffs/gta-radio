package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * In-game NeoForge configuration screen inspired by Grand Teleport's modular layout.
 */
public class GtaRadioConfigScreen extends Screen {
    private final Screen parent;

    public GtaRadioConfigScreen(Screen parent) {
        super(Component.translatable("gtaradio.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        RadioConfig.Settings s = RadioConfig.getSettings();
        RadioManager mgr = RadioManager.get();

        int colW = 205;
        int gap = 10;
        int leftX = this.width / 2 - colW - gap / 2;
        int rightX = this.width / 2 + gap / 2;
        int y = 42;
        int rowH = 24;

        // Active game selector (GTA V, GTA VI, GTA IV, SA, VC...)
        List<RadioPack> packs = mgr.getPacks();
        String activeGameLabel = mgr.getActivePack() != null ? mgr.getActivePack().displayName() : s.activeGame;
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.active_game", activeGameLabel),
                btn -> {
                    if (!packs.isEmpty()) {
                        int idx = 0;
                        for (int i = 0; i < packs.size(); i++) {
                            if (packs.get(i).displayName().equalsIgnoreCase(s.activeGame)) {
                                idx = (i + 1) % packs.size();
                                break;
                            }
                        }
                        mgr.switchPack(packs.get(idx).displayName());
                        RadioSoundManager.playHover();
                        rebuildWidgets();
                    }
                }
        ).bounds(leftX, y, colW, 20).build());

        // GTA V Story / Online mode toggle
        Component modeLabel = Component.translatable(s.gtavOnlineMode
                ? "gtaradio.config.gtav_mode.online"
                : "gtaradio.config.gtav_mode.story");
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.gtav_mode", modeLabel),
                btn -> {
                    s.gtavOnlineMode = !s.gtavOnlineMode;
                    RadioConfig.saveSettings();
                    mgr.reloadPacks();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(rightX, y, colW, 20).build());

        y += rowH;

        // Link volume to Minecraft Music slider
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.link_mc_music", boolText(s.linkVolumeToMinecraftMusic)),
                btn -> {
                    s.linkVolumeToMinecraftMusic = !s.linkVolumeToMinecraftMusic;
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(leftX, y, colW, 20).build());

        // Fine radio volume multiplier
        int volPct = Math.round(s.volume * 100.0f);
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.volume", volPct),
                btn -> {
                    float next = s.volume >= 0.99f ? 0.0f : Math.min(1.0f, s.volume + 0.10f);
                    mgr.adjustVolume(next - mgr.getAudioEngine().getVolume());
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(rightX, y, colW, 20).build());

        y += rowH;

        // HUD Mode (3s toast / always persistent with marquee / off)
        Component hudLabel = Component.translatable("gtaradio.config.hud_mode." + s.hudMode.toLowerCase());
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.hud_mode", hudLabel),
                btn -> {
                    s.hudMode = switch (s.hudMode.toLowerCase()) {
                        case RadioConfig.HUD_MODE_TOAST -> RadioConfig.HUD_MODE_ALWAYS;
                        case RadioConfig.HUD_MODE_ALWAYS -> RadioConfig.HUD_MODE_OFF;
                        default -> RadioConfig.HUD_MODE_TOAST;
                    };
                    RadioConfig.saveSettings();
                    mgr.triggerBanner();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(leftX, y, colW, 20).build());

        // UI Sound Mode (gta / default / off)
        Component soundLabel = Component.translatable("gtaradio.config.sound_mode." + s.soundMode.toLowerCase());
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.sound_mode", soundLabel),
                btn -> {
                    s.soundMode = switch (s.soundMode.toLowerCase()) {
                        case RadioConfig.SOUND_MODE_GTA -> RadioConfig.SOUND_MODE_DEFAULT;
                        case RadioConfig.SOUND_MODE_DEFAULT -> RadioConfig.SOUND_MODE_OFF;
                        default -> RadioConfig.SOUND_MODE_GTA;
                    };
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(rightX, y, colW, 20).build());

        y += rowH;

        // Pause Minecraft music while radio plays
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.duck_music", boolText(s.duckMinecraftMusic)),
                btn -> {
                    s.duckMinecraftMusic = !s.duckMinecraftMusic;
                    RadioConfig.saveSettings();
                    rebuildWidgets();
                }
        ).bounds(leftX, y, colW, 20).build());

        // Self Radio toggle
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.self_radio", boolText(s.includeSelfRadio)),
                btn -> {
                    s.includeSelfRadio = !s.includeSelfRadio;
                    RadioConfig.saveSettings();
                    mgr.reloadPacks();
                    rebuildWidgets();
                }
        ).bounds(rightX, y, colW, 20).build());

        y += rowH;

        // Blur Background
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.blur_bg", boolText(s.blurBackground)),
                btn -> {
                    s.blurBackground = !s.blurBackground;
                    RadioConfig.saveSettings();
                    rebuildWidgets();
                }
        ).bounds(leftX, y, colW, 20).build());

        // UI Style (GTA / Minecraft)
        Component styleLabel = Component.translatable("gtaradio.config.ui_style." + s.uiStyle.toLowerCase());
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.ui_style", styleLabel),
                btn -> {
                    s.uiStyle = RadioConfig.UI_STYLE_GTA.equalsIgnoreCase(s.uiStyle)
                            ? RadioConfig.UI_STYLE_MINECRAFT
                            : RadioConfig.UI_STYLE_GTA;
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                }
        ).bounds(rightX, y, colW, 20).build());

        y += rowH;

        // Manage Stations (Show/Hide & Order)
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.manage_stations"),
                btn -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new StationManagerScreen(this));
                    }
                }
        ).bounds(this.width / 2 - 105, y, 210, 20).build());

        y += rowH + 4;

        // Reload M3U & cache
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.reload"),
                btn -> {
                    RadioIconCache.clearMemoryOnly();
                    mgr.reloadPacks();
                    RadioSoundManager.playSelect();
                    rebuildWidgets();
                }
        ).bounds(leftX, y, colW, 20).build());

        // Open config/gtaradio/ folder
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.open_folder"),
                btn -> Util.getPlatform().openPath(RadioConfig.CONFIG_DIR)
        ).bounds(rightX, y, colW, 20).build());

        // Done
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.done"),
                btn -> this.onClose()
        ).bounds(this.width / 2 - 80, this.height - 30, 160, 20).build());
    }

    private Component boolText(boolean value) {
        return Component.translatable(value ? "gtaradio.config.on" : "gtaradio.config.off");
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui, mouseX, mouseY, partialTick);
        super.render(gui, mouseX, mouseY, partialTick);
        gui.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
