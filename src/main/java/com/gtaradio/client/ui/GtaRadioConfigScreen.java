package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.ModernWidgets.GameCardButton;
import com.gtaradio.client.ui.ModernWidgets.ModernButton;
import com.gtaradio.client.ui.ModernWidgets.ModernTabButton;
import com.gtaradio.client.ui.ModernWidgets.ModernToggleRow;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.GtaVStationOrder;
import com.gtaradio.model.RadioPack;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 100% flat/dark modern sidebar configuration screen (zero vanilla grey textures).
 * Tabs: Games (visual 4x2 logo grid), General, Audio, Interface (+ HUD editor & fonts), Stations...
 * Does NOT pause Minecraft singleplayer music/radio when open.
 */
public class GtaRadioConfigScreen extends Screen {
    private static final int PANEL_BG = 0xEE10141B;
    private static final int SIDEBAR_BG = 0xFF0C1016;
    private static final int BORDER_COLOR = 0x55FFFFFF;
    private static final int DIVIDER_COLOR = 0x2AFFFFFF;
    private static final int HEADER_H = 34;
    private static final int FOOTER_H = 36;
    private static final int ROW_H = 26;

    private enum Tab {
        GAMES("gtaradio.config.tab.games", Items.NETHER_STAR),
        GENERAL("gtaradio.config.tab.general", Items.COMPASS),
        AUDIO("gtaradio.config.tab.audio", Items.JUKEBOX),
        INTERFACE("gtaradio.config.tab.interface", Items.PAINTING);

        final String labelKey;
        final Item iconItem;

        Tab(String labelKey, Item iconItem) {
            this.labelKey = labelKey;
            this.iconItem = iconItem;
        }
    }

    private final Screen parent;
    private Tab currentTab = Tab.GAMES;

    private int panelX, panelY, panelW, panelH, sidebarW;
    private int contentX, contentY, contentW, contentH;
    private int scrollY = 0;
    private int maxScrollY = 0;

    private final List<AbstractWidget> scrollWidgets = new ArrayList<>();
    private final List<Integer> scrollBaseY = new ArrayList<>();

    public GtaRadioConfigScreen(Screen parent) {
        super(Component.translatable("gtaradio.config.title"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        scrollWidgets.clear();
        scrollBaseY.clear();

        panelW = Math.min(580, Math.max(300, this.width - 24));
        panelH = Math.min(352, Math.max(204, this.height - 20));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        sidebarW = panelW >= 430 ? 132 : 104;
        contentX = panelX + sidebarW + 12;
        contentY = panelY + HEADER_H + 10;
        contentW = panelW - sidebarW - 28;
        contentH = panelH - HEADER_H - FOOTER_H - 20;

        buildSidebarAndFooter();
        buildTabContent();
        applyScroll();
    }

    @Override
    protected void rebuildWidgets() {
        int savedScroll = scrollY;
        super.rebuildWidgets();
        scrollY = Math.max(0, Math.min(savedScroll, maxScrollY));
        applyScroll();
    }

    private void buildSidebarAndFooter() {
        int tabX = panelX + 6;
        int tabW = sidebarW - 12;
        int ty = panelY + HEADER_H + 8;

        for (Tab tab : Tab.values()) {
            final Tab target = tab;
            ModernTabButton btn = new ModernTabButton(
                    tabX, ty, tabW, 24,
                    Component.translatable(tab.labelKey),
                    tab.iconItem,
                    currentTab == tab,
                    b -> {
                        if (currentTab != target) {
                            currentTab = target;
                            scrollY = 0;
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                    }
            );
            addRenderableWidget(btn);
            ty += 27;
        }

        // Direct shortcut to Station Manager screen
        addRenderableWidget(new ModernTabButton(
                tabX, ty + 8, tabW, 24,
                Component.translatable("gtaradio.config.tab.stations"),
                Items.MUSIC_DISC_CAT,
                false,
                b -> {
                    if (this.minecraft != null) {
                        RadioSoundManager.playSelect();
                        this.minecraft.setScreen(new StationManagerScreen(this));
                    }
                }
        ));

        // Footer buttons
        int footerY = panelY + panelH - FOOTER_H + 8;
        addRenderableWidget(new ModernButton(
                panelX + 8, footerY, Math.min(104, sidebarW - 16), 20,
                Component.translatable("gtaradio.config.reset"),
                b -> {
                    resetCurrentTab();
                    RadioSoundManager.playSelect();
                    rebuildWidgets();
                },
                false
        ));

        int rightAreaStart = panelX + sidebarW + 12;
        int doneW = 78;
        int doneX = panelX + panelW - doneW - 10;
        int midAvail = Math.max(120, doneX - rightAreaStart - 10);
        int actionW = Math.min(130, (midAvail - 6) / 2);

        addRenderableWidget(new ModernButton(
                rightAreaStart, footerY, actionW, 20,
                Component.translatable("gtaradio.config.reload"),
                b -> {
                    RadioManager.get().fullReload(true);
                    GameCardButton.clearLogoCache();
                    RadioSoundManager.playSelect();
                    rebuildWidgets();
                },
                false
        ));

        addRenderableWidget(new ModernButton(
                rightAreaStart + actionW + 6, footerY, actionW, 20,
                Component.translatable("gtaradio.config.open_folder"),
                b -> Util.getPlatform().openPath(RadioConfig.CONFIG_DIR),
                false
        ));

        addRenderableWidget(new ModernButton(
                doneX, footerY, doneW, 20,
                Component.translatable("gtaradio.config.done"),
                b -> this.onClose(),
                true
        ));
    }

    private void buildTabContent() {
        RadioConfig.Settings s = RadioConfig.getSettings();
        RadioManager mgr = RadioManager.get();
        Component onText = Component.translatable("gtaradio.config.on");
        Component offText = Component.translatable("gtaradio.config.off");
        int y = contentY;

        switch (currentTab) {
            case GAMES -> {
                List<RadioPack> packs = mgr.getPacks();
                RadioPack activePack = mgr.getActivePack();
                boolean serverLocked = mgr.isServerLocked();
                int cols = contentW >= 320 ? 4 : 2;
                int gap = 8;
                int cardW = (contentW - gap * (cols - 1)) / cols;
                int cardH = Math.max(76, Math.min(98, (contentH - 42) / 2));

                for (int i = 0; i < packs.size(); i++) {
                    RadioPack p = packs.get(i);
                    int col = i % cols;
                    int row = i / cols;
                    int cx = contentX + col * (cardW + gap);
                    int cy = contentY + row * (cardH + gap);
                    boolean isActive = activePack != null && activePack.id().equals(p.id());
                    boolean isServerCard = RadioConfig.SERVER_GAME_ID.equals(p.id());

                    GameCardButton card = new GameCardButton(
                            cx, cy, cardW, cardH,
                            p.id(), p.displayName(), isActive,
                            btn -> {
                                if (!isActive) {
                                    mgr.switchPack(p.id());
                                    RadioSoundManager.playSelect();
                                    rebuildWidgets();
                                }
                            }
                    );
                    if (serverLocked && !isServerCard) {
                        card.active = false;
                    }
                    addScrollWidget(card, cy);
                }

                int rows = Math.max(1, (packs.size() + cols - 1) / cols);
                y = contentY + rows * (cardH + gap) + 4;

                boolean isGtaV = activePack != null && GtaVStationOrder.GROUP_NAME.equalsIgnoreCase(activePack.displayName());
                if (isGtaV) {
                    Component modeLabel = Component.translatable(s.gtavOnlineMode
                            ? "gtaradio.config.gtav_mode.online"
                            : "gtaradio.config.gtav_mode.story");
                    addScrollWidget(ModernToggleRow.valueRow(
                            contentX, y, contentW, 22,
                            keyLabel("gtaradio.config.gtav_mode"),
                            modeLabel,
                            btn -> {
                                s.gtavOnlineMode = !s.gtavOnlineMode;
                                RadioConfig.saveSettings();
                                mgr.reloadPacks();
                                RadioSoundManager.playHover();
                                rebuildWidgets();
                            }
                    ), y);
                    y += ROW_H;
                }

                addScrollWidget(new ModernButton(
                        contentX, y, contentW, 22,
                        Component.translatable("gtaradio.config.open_studio"),
                        btn -> {
                            if (this.minecraft != null) {
                                RadioSoundManager.playSelect();
                                this.minecraft.setScreen(new CustomRadioStudioScreen(this));
                            }
                        },
                        true
                ), y);
                y += ROW_H;
            }
            case GENERAL -> {
                String activeGameLabel = mgr.getActivePack() != null ? mgr.getActivePack().displayName() : s.activeGame;
                boolean isGtaV = GtaVStationOrder.GROUP_NAME.equalsIgnoreCase(activeGameLabel);
                Component modeLabel = Component.translatable(s.gtavOnlineMode
                        ? "gtaradio.config.gtav_mode.online"
                        : "gtaradio.config.gtav_mode.story");
                ModernToggleRow gtavModeBtn = ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.gtav_mode"),
                        modeLabel,
                        btn -> {
                            s.gtavOnlineMode = !s.gtavOnlineMode;
                            RadioConfig.saveSettings();
                            mgr.reloadPacks();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                );
                gtavModeBtn.active = isGtaV;
                addScrollWidget(gtavModeBtn, y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.self_radio"),
                        s.includeSelfRadio, onText, offText,
                        btn -> {
                            s.includeSelfRadio = !s.includeSelfRadio;
                            RadioConfig.saveSettings();
                            mgr.reloadPacks();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.self_shuffle"),
                        s.shuffleSelfRadio, onText, offText,
                        btn -> {
                            s.shuffleSelfRadio = !s.shuffleSelfRadio;
                            RadioConfig.saveSettings();
                            mgr.getAudioEngine().reloadSelfRadio();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H + 4;

                addScrollWidget(new ModernButton(
                        contentX, y, contentW, 22,
                        Component.translatable("gtaradio.config.manage_stations"),
                        btn -> {
                            if (this.minecraft != null) {
                                RadioSoundManager.playSelect();
                                this.minecraft.setScreen(new StationManagerScreen(this));
                            }
                        },
                        false
                ), y);
                y += ROW_H;

                addScrollWidget(new ModernButton(
                        contentX, y, contentW, 22,
                        Component.translatable("gtaradio.config.open_studio"),
                        btn -> {
                            if (this.minecraft != null) {
                                RadioSoundManager.playSelect();
                                this.minecraft.setScreen(new CustomRadioStudioScreen(this));
                            }
                        },
                        true
                ), y);
                y += ROW_H;
            }
            case AUDIO -> {
                addScrollWidget(new PercentageSliderWidget(
                        contentX, y, contentW, 24, s.volume,
                        keyLabel("gtaradio.config.volume"),
                        v -> Component.translatable("gtaradio.config.volume", Math.round(v * 100.0)),
                        v -> mgr.setVolume((float) v),
                        RadioConfig::saveSettings
                ), y);
                y += ROW_H + 2;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.link_mc_music"),
                        s.linkVolumeToMinecraftMusic, onText, offText,
                        btn -> {
                            s.linkVolumeToMinecraftMusic = !s.linkVolumeToMinecraftMusic;
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.duck_music"),
                        s.duckMinecraftMusic, onText, offText,
                        btn -> {
                            s.duckMinecraftMusic = !s.duckMinecraftMusic;
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.pause_on_esc"),
                        s.pauseOnGamePause, onText, offText,
                        btn -> {
                            s.pauseOnGamePause = !s.pauseOnGamePause;
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                String soundKey = s.soundMode.toLowerCase(Locale.ROOT);
                Component soundLabel = Component.translatable("gtaradio.config.sound_mode." + soundKey);
                addScrollWidget(ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.sound_mode"),
                        soundLabel,
                        btn -> {
                            s.soundMode = switch (soundKey) {
                                case RadioConfig.SOUND_MODE_GTA -> RadioConfig.SOUND_MODE_DEFAULT;
                                case RadioConfig.SOUND_MODE_DEFAULT -> RadioConfig.SOUND_MODE_OFF;
                                default -> RadioConfig.SOUND_MODE_GTA;
                            };
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(new PercentageSliderWidget(
                        contentX, y, contentW, 24, s.uiSoundVolume,
                        keyLabel("gtaradio.config.ui_volume"),
                        v -> Component.translatable("gtaradio.config.ui_volume", Math.round(v * 100.0)),
                        v -> {
                            s.uiSoundVolume = (float) v;
                            RadioConfig.markDirty();
                        },
                        () -> {
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                        }
                ), y);
                y += ROW_H + 2;
            }
            case INTERFACE -> {
                String styleKey = s.uiStyle.toLowerCase(Locale.ROOT);
                Component styleLabel = Component.translatable("gtaradio.config.ui_style." + styleKey);
                addScrollWidget(ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.ui_style"),
                        styleLabel,
                        btn -> {
                            s.uiStyle = RadioConfig.UI_STYLE_GTA.equalsIgnoreCase(styleKey)
                                    ? RadioConfig.UI_STYLE_MINECRAFT
                                    : RadioConfig.UI_STYLE_GTA;
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                String hudKey = s.hudMode.toLowerCase(Locale.ROOT);
                Component hudLabel = Component.translatable("gtaradio.config.hud_mode." + hudKey);
                addScrollWidget(ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_mode"),
                        hudLabel,
                        btn -> {
                            s.hudMode = switch (hudKey) {
                                case RadioConfig.HUD_MODE_TOAST -> RadioConfig.HUD_MODE_ALWAYS;
                                case RadioConfig.HUD_MODE_ALWAYS -> RadioConfig.HUD_MODE_OFF;
                                default -> RadioConfig.HUD_MODE_TOAST;
                            };
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(new ModernButton(
                        contentX, y, contentW, 22,
                        Component.translatable("gtaradio.config.edit_hud"),
                        btn -> {
                            if (this.minecraft != null) {
                                RadioSoundManager.playSelect();
                                this.minecraft.setScreen(new HudEditorScreen(this));
                            }
                        },
                        true
                ), y);
                y += ROW_H + 2;

                String fontKey = s.hudFont.toLowerCase(Locale.ROOT);
                Component fontLabel = Component.translatable("gtaradio.config.hud_font." + fontKey);
                addScrollWidget(ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_font"),
                        fontLabel,
                        btn -> {
                            s.hudFont = switch (fontKey) {
                                case RadioConfig.HUD_FONT_AUTO -> RadioConfig.HUD_FONT_GTA_CONDENSED;
                                case RadioConfig.HUD_FONT_GTA_CONDENSED -> RadioConfig.HUD_FONT_GTA_SANS;
                                case RadioConfig.HUD_FONT_GTA_SANS -> RadioConfig.HUD_FONT_MINECRAFT;
                                default -> RadioConfig.HUD_FONT_AUTO;
                            };
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                double normScale = (s.hudScale - 0.5) / 1.5;
                addScrollWidget(makeScaledSlider(
                        contentX, y, contentW, 24, normScale,
                        keyLabel("gtaradio.config.hud_scale"),
                        0.5, 1.5,
                        v -> Component.translatable("gtaradio.config.hud_scale", Math.round(v * 100.0)),
                        v -> {
                            s.hudScale = (float) Math.round(v * 20.0) / 20.0f;
                            RadioConfig.markDirty();
                        }
                ), y);
                y += ROW_H + 2;

                double normGtav = (s.gtavWheelScale - 0.5) / 0.8;
                addScrollWidget(makeScaledSlider(
                        contentX, y, contentW, 24, normGtav,
                        keyLabel("gtaradio.config.gtav_scale"),
                        0.5, 0.8,
                        v -> Component.translatable("gtaradio.config.gtav_scale", Math.round(v * 100.0)),
                        v -> {
                            s.gtavWheelScale = (float) Math.round(v * 20.0) / 20.0f;
                            RadioConfig.markDirty();
                        }
                ), y);
                y += ROW_H + 2;

                double normGtavi = (s.gtaviCarouselScale - 0.5) / 0.8;
                addScrollWidget(makeScaledSlider(
                        contentX, y, contentW, 24, normGtavi,
                        keyLabel("gtaradio.config.gtavi_scale"),
                        0.5, 0.8,
                        v -> Component.translatable("gtaradio.config.gtavi_scale", Math.round(v * 100.0)),
                        v -> {
                            s.gtaviCarouselScale = (float) Math.round(v * 20.0) / 20.0f;
                            RadioConfig.markDirty();
                        }
                ), y);
                y += ROW_H + 2;

                String layoutKey = s.hudLayout.toLowerCase(Locale.ROOT);
                addScrollWidget(ModernToggleRow.valueRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_layout"),
                        Component.translatable("gtaradio.config.hud_layout." + layoutKey),
                        btn -> {
                            s.hudLayout = RadioConfig.HUD_LAYOUT_STACKED.equalsIgnoreCase(layoutKey)
                                    ? RadioConfig.HUD_LAYOUT_COMPACT
                                    : RadioConfig.HUD_LAYOUT_STACKED;
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_bg"),
                        s.hudBackground, onText, offText,
                        btn -> {
                            s.hudBackground = !s.hudBackground;
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_show_logo"),
                        s.hudShowLogo, onText, offText,
                        btn -> {
                            s.hudShowLogo = !s.hudShowLogo;
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.hud_show_track"),
                        s.hudShowTrack, onText, offText,
                        btn -> {
                            s.hudShowTrack = !s.hudShowTrack;
                            RadioConfig.saveSettings();
                            mgr.triggerBanner();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;

                addScrollWidget(ModernToggleRow.boolRow(
                        contentX, y, contentW, 22,
                        keyLabel("gtaradio.config.blur_bg"),
                        s.blurBackground, onText, offText,
                        btn -> {
                            s.blurBackground = !s.blurBackground;
                            RadioConfig.saveSettings();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                ), y);
                y += ROW_H;
            }
        }

        int totalH = y - contentY;
        maxScrollY = Math.max(0, totalH - contentH);
        scrollY = Math.max(0, Math.min(scrollY, maxScrollY));
    }

    private static String keyLabel(String translationKey) {
        return ModernWidgets.stripTrailingColon(Component.translatable(translationKey, "").getString());
    }

    private void addScrollWidget(AbstractWidget widget, int baseY) {
        scrollWidgets.add(widget);
        scrollBaseY.add(baseY);
        addRenderableWidget(widget);
    }

    private void applyScroll() {
        for (int i = 0; i < scrollWidgets.size(); i++) {
            AbstractWidget w = scrollWidgets.get(i);
            int ny = scrollBaseY.get(i) - scrollY;
            w.setY(ny);
            boolean visible = (ny + w.getHeight() >= contentY) && (ny <= contentY + contentH);
            w.visible = visible;
        }
    }

    private void resetCurrentTab() {
        RadioConfig.Settings s = RadioConfig.getSettings();
        RadioConfig.Settings def = new RadioConfig.Settings();
        switch (currentTab) {
            case GAMES -> {
                RadioManager.get().switchPack(def.activeGame);
                s.gtavOnlineMode = def.gtavOnlineMode;
                RadioManager.get().reloadPacks();
            }
            case GENERAL -> {
                s.gtavOnlineMode = def.gtavOnlineMode;
                s.includeSelfRadio = def.includeSelfRadio;
                s.shuffleSelfRadio = def.shuffleSelfRadio;
                RadioManager.get().reloadPacks();
            }
            case AUDIO -> {
                s.volume = def.volume;
                s.linkVolumeToMinecraftMusic = def.linkVolumeToMinecraftMusic;
                s.duckMinecraftMusic = def.duckMinecraftMusic;
                s.pauseOnGamePause = def.pauseOnGamePause;
                s.soundMode = def.soundMode;
                s.uiSoundVolume = def.uiSoundVolume;
                RadioManager.get().getAudioEngine().setVolume(s.volume);
            }
            case INTERFACE -> {
                s.uiStyle = def.uiStyle;
                s.hudMode = def.hudMode;
                s.hudFont = def.hudFont;
                s.hudScale = def.hudScale;
                s.hudX = def.hudX;
                s.hudY = def.hudY;
                s.hudAlign = def.hudAlign;
                s.hudLayout = def.hudLayout;
                s.hudBackground = def.hudBackground;
                s.hudShowLogo = def.hudShowLogo;
                s.hudShowTrack = def.hudShowTrack;
                s.gtavWheelScale = def.gtavWheelScale;
                s.gtaviCarouselScale = def.gtaviCarouselScale;
                s.blurBackground = def.blurBackground;
            }
        }
        RadioConfig.saveSettings();
    }

    private PercentageSliderWidget makeScaledSlider(int x, int y, int w, int h, double normInitial,
                                                    String label, double minVal, double spanVal,
                                                    java.util.function.DoubleFunction<Component> msgFactory,
                                                    java.util.function.DoubleConsumer onRealChanged) {
        return new PercentageSliderWidget(
                x, y, w, h, normInitial, label,
                v -> msgFactory.apply(minVal + v * spanVal),
                v -> onRealChanged.accept(minVal + v * spanVal),
                RadioConfig::saveSettings
        ) {
            @Override
            public void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
                super.renderWidget(gui, mouseX, mouseY, partialTick);
                int actualPct = Math.round((float) (minVal + this.value * spanVal) * 100.0f);
                String wrongPct = Math.round(this.value * 100.0) + "%";
                String rightPct = actualPct + "%";
                int x2 = this.getX() + this.width;
                int y1 = this.getY();
                int wipeW = Math.max(GtaRadioConfigScreen.this.font.width(wrongPct), GtaRadioConfigScreen.this.font.width(rightPct)) + 4;
                int fill = this.isHoveredOrFocused() && this.active ? ModernWidgets.FILL_HOVER : ModernWidgets.FILL_DEFAULT;
                gui.fill(x2 - wipeW - 7, y1 + 2, x2 - 2, y1 + 13, fill);
                gui.drawString(GtaRadioConfigScreen.this.font, rightPct,
                        x2 - GtaRadioConfigScreen.this.font.width(rightPct) - 8, y1 + 3, 0xFF7CB4F8, false);
            }
        };
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollYDelta) {
        if (maxScrollY > 0 && mouseX >= contentX && mouseX <= contentX + contentW + 8
                && mouseY >= contentY && mouseY <= contentY + contentH) {
            scrollY = Math.max(0, Math.min(maxScrollY, scrollY + (scrollYDelta > 0 ? -16 : 16)));
            applyScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollYDelta);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);

        // Panel shell
        gui.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        gui.fill(panelX, panelY, panelX + sidebarW, panelY + panelH, SIDEBAR_BG);
        gui.renderOutline(panelX, panelY, panelW, panelH, BORDER_COLOR);
        gui.fill(panelX + sidebarW, panelY, panelX + sidebarW + 1, panelY + panelH, DIVIDER_COLOR);
        gui.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 1, DIVIDER_COLOR);
        gui.fill(panelX, panelY + panelH - FOOTER_H, panelX + panelW, panelY + panelH - FOOTER_H + 1, DIVIDER_COLOR);

        // Header title & active tab badge
        gui.drawString(this.font, this.title, panelX + 12, panelY + 13, 0xFFFFFFFF, false);
        gui.drawString(this.font, Component.translatable(currentTab.labelKey), contentX, panelY + 13, ModernWidgets.ACCENT_BLUE, false);

        // Subtle separator above Station Manager shortcut in sidebar
        int shortcutSepY = panelY + HEADER_H + 8 + (Tab.values().length * 27) + 3;
        gui.fill(panelX + 10, shortcutSepY, panelX + sidebarW - 10, shortcutSepY + 1, DIVIDER_COLOR);

        // Render non-scroll widgets (sidebar & footer)
        for (var r : this.renderables) {
            if (r instanceof AbstractWidget w && !scrollWidgets.contains(w)) {
                w.render(gui, mouseX, mouseY, partialTick);
            }
        }

        // Scissored scrollable content area (coordinates are strictly root GUI coords)
        gui.enableScissor(contentX - 2, contentY, contentX + contentW + 2, contentY + contentH);
        for (AbstractWidget w : scrollWidgets) {
            if (w.visible) {
                w.render(gui, mouseX, mouseY, partialTick);
            }
        }
        gui.disableScissor();

        // Scrollbar indicator if needed
        if (maxScrollY > 0) {
            int trackX = contentX + contentW + 6;
            int thumbH = Math.max(18, Math.round((float) contentH * contentH / (contentH + maxScrollY)));
            int thumbY = contentY + Math.round((float) scrollY / maxScrollY * (contentH - thumbH));
            gui.fill(trackX, contentY, trackX + 3, contentY + contentH, 0x26FFFFFF);
            gui.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xCC4E8DD8);
        }
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        // Rendered once inside render() before our panel chrome
    }

    @Override
    public void removed() {
        super.removed();
        RadioConfig.saveIfDirty(true);
    }

    @Override
    public void onClose() {
        RadioConfig.saveIfDirty(true);
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
