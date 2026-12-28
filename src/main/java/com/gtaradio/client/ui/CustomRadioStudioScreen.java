package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.ModernWidgets.ModernButton;
import com.gtaradio.client.ui.ModernWidgets.ModernTabButton;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import com.gtaradio.parser.M3uParser;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Clean, modern Custom Radio Studio for "My Radio":
 * - Crisp GTA Sans typography and vector Play/Stop/Trash/Equalizer icons (zero ugly Unicode symbols).
 * - My Stations: vertical drag & drop reordering + swipe left to delete with trash strip & Undo!
 * - Pick GTA Radio: built-in live audio preview (Play/Stop + animated equalizer) before adding.
 * - Add / Edit: dark-styled inputs, Web Stream / Local MP3 mode, logo preview.
 * - Native Windows drag & drop for .mp3 / .ogg / .wav / .png / .jpg / .webp / .m3u.
 */
public class CustomRadioStudioScreen extends Screen {
    private static final int PANEL_BG = 0xEE10141B;
    private static final int BORDER_COLOR = 0x55FFFFFF;
    private static final int DIVIDER_COLOR = 0x2AFFFFFF;
    private static final int HEADER_H = 34;
    private static final int TAB_H = 26;
    private static final int FOOTER_H = 36;
    private static final int ROW_H = 28;
    private static final int ROW_GAP = 3;
    private static final float SWIPE_THRESHOLD = 56.0f;
    private static final float SWIPE_MAX = 116.0f;

    private enum StudioTab { STATIONS, EDITOR, PICKER }
    private enum DragMode { NONE, PENDING, VERTICAL_REORDER, HORIZONTAL_DELETE }

    private final Screen parent;
    private StudioTab currentTab = StudioTab.STATIONS;

    private int panelX, panelY, panelW, panelH;
    private int bodyX, bodyY, bodyW, bodyH;
    private int listTopY, listBottomY;
    private float scrollY = 0.0f;
    private float maxScrollY = 0.0f;

    // Transient toast + Undo delete support
    private String toastMessage = "";
    private int toastColor = 0xFF7CB4F8;
    private long toastUntilMs = 0L;
    private RadioConfig.CustomStationDef undoDef = null;
    private int undoIndex = -1;
    private long undoUntilMs = 0L;
    private int undoBtnX1, undoBtnY1, undoBtnX2, undoBtnY2;

    // Live audio preview state
    @Nullable
    private String previewKey = null;

    // Drag & drop + swipe left to trash state (My Stations tab)
    private DragMode dragMode = DragMode.NONE;
    private int draggedIdx = -1;
    private double pressStartX = 0.0;
    private double pressStartY = 0.0;
    private double pointerY = 0.0;
    private float swipeOffsetX = 0.0f;
    private int dropTargetIdx = -1;
    private final Map<String, Float> animOffsetX = new HashMap<>();
    private final Map<String, Float> animFlash = new HashMap<>();
    private long lastFrameNs = System.nanoTime();

    // Editor draft state
    private int editingIndex = -1;
    private String draftId = "";
    private boolean draftIsLocal = false;
    private final List<String> draftLocalFiles = new ArrayList<>();
    private EditBox nameBox;
    private EditBox urlBox;
    private EditBox logoBox;

    // Picker state
    private List<RadioPack> officialPacks = List.of();
    private int pickerPackIndex = 0;

    public CustomRadioStudioScreen(Screen parent) {
        super(Component.translatable("gtaradio.studio.title"));
        this.parent = parent;
        this.officialPacks = RadioConfig.loadOfficialPacksOnly();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(596, Math.max(340, this.width - 20));
        panelH = Math.min(372, Math.max(236, this.height - 18));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        bodyX = panelX + 12;
        bodyY = panelY + HEADER_H + TAB_H + 8;
        bodyW = panelW - 24;
        bodyH = panelH - HEADER_H - TAB_H - FOOTER_H - 14;

        // Header controls
        int doneW = 70;
        int layoutW = 148;
        int hy = panelY + 7;
        boolean isCarousel = RadioConfig.LAYOUT_GTAVI_CAROUSEL.equalsIgnoreCase(RadioConfig.getSettings().customUiLayout);

        addRenderableWidget(new ModernButton(
                panelX + panelW - doneW - 10, hy, doneW, 20,
                Component.translatable("gtaradio.config.done"),
                b -> this.onClose(),
                true
        ));

        addRenderableWidget(new ModernButton(
                panelX + panelW - doneW - layoutW - 16, hy, layoutW, 20,
                Component.translatable(isCarousel ? "gtaradio.studio.layout.carousel" : "gtaradio.studio.layout.wheel"),
                b -> {
                    RadioConfig.Settings s = RadioConfig.getSettings();
                    s.customUiLayout = RadioConfig.LAYOUT_GTAVI_CAROUSEL.equalsIgnoreCase(s.customUiLayout)
                            ? RadioConfig.LAYOUT_GTAV_WHEEL
                            : RadioConfig.LAYOUT_GTAVI_CAROUSEL;
                    RadioConfig.saveSettings();
                    RadioManager.get().reloadPacks();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                },
                false
        ));

        // 3 top navigation tabs
        int tabW = panelW / 3;
        int tabY = panelY + HEADER_H;
        addRenderableWidget(new ModernTabButton(
                panelX, tabY, tabW, TAB_H,
                Component.translatable("gtaradio.studio.tab.stations"),
                Items.MUSIC_DISC_CAT, currentTab == StudioTab.STATIONS,
                b -> switchTab(StudioTab.STATIONS)
        ));
        addRenderableWidget(new ModernTabButton(
                panelX + tabW, tabY, tabW, TAB_H,
                Component.translatable("gtaradio.studio.tab.editor"),
                Items.WRITABLE_BOOK, currentTab == StudioTab.EDITOR,
                b -> {
                    if (currentTab != StudioTab.EDITOR) {
                        beginNewDraft();
                        switchTab(StudioTab.EDITOR);
                    }
                }
        ));
        addRenderableWidget(new ModernTabButton(
                panelX + tabW * 2, tabY, panelW - tabW * 2, TAB_H,
                Component.translatable("gtaradio.studio.tab.picker"),
                Items.JUKEBOX, currentTab == StudioTab.PICKER,
                b -> switchTab(StudioTab.PICKER)
        ));

        int footerY = panelY + panelH - FOOTER_H + 8;
        int dropBarH = 22;

        switch (currentTab) {
            case STATIONS -> {
                listTopY = bodyY + dropBarH + 18;
                listBottomY = panelY + panelH - FOOTER_H - 6;
                recomputeStationsScroll();

                boolean locked = RadioManager.get().isServerLocked();
                ModernButton useBtn = new ModernButton(
                        panelX + 12, footerY, 168, 20,
                        Component.translatable("gtaradio.studio.activate"),
                        b -> {
                            RadioManager.get().switchPack(RadioConfig.CUSTOM_GAME_NAME);
                            RadioSoundManager.playSelect();
                            showToast(Component.translatable("gtaradio.studio.toast.activated").getString(), 0xFF3FB950);
                        },
                        true
                );
                useBtn.active = !locked;
                addRenderableWidget(useBtn);

                addRenderableWidget(new ModernButton(
                        panelX + panelW - 144, footerY, 132, 20,
                        Component.translatable("gtaradio.studio.new_station"),
                        b -> {
                            beginNewDraft();
                            switchTab(StudioTab.EDITOR);
                        },
                        false
                ));
            }
            case EDITOR -> {
                int formY = bodyY + dropBarH + 10;
                int halfW = (bodyW - 10) / 2;

                nameBox = new EditBox(this.font, bodyX, formY + 11, halfW, 18, Component.translatable("gtaradio.studio.field.name"));
                nameBox.setMaxLength(128);
                nameBox.setBordered(true);
                nameBox.setValue(editingIndex >= 0 && editingIndex < customList().size()
                        ? safe(customList().get(editingIndex).name) : (draftNameCache != null ? draftNameCache : ""));
                addRenderableWidget(nameBox);

                logoBox = new EditBox(this.font, bodyX + halfW + 10, formY + 11, halfW - 24, 18, Component.translatable("gtaradio.studio.field.logo"));
                logoBox.setMaxLength(512);
                logoBox.setBordered(true);
                logoBox.setValue(editingIndex >= 0 && editingIndex < customList().size()
                        ? safe(customList().get(editingIndex).logoSource) : (draftLogoCache != null ? draftLogoCache : ""));
                addRenderableWidget(logoBox);

                int modeY = formY + 36;
                addRenderableWidget(new ModernButton(
                        bodyX, modeY, 178, 20,
                        Component.translatable(draftIsLocal ? "gtaradio.studio.mode.local" : "gtaradio.studio.mode.stream"),
                        b -> {
                            saveDraftCaches();
                            draftIsLocal = !draftIsLocal;
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        },
                        false
                ));

                if (!draftIsLocal) {
                    int urlY = modeY + 32;
                    urlBox = new EditBox(this.font, bodyX, urlY + 11, bodyW, 18, Component.translatable("gtaradio.studio.field.url"));
                    urlBox.setMaxLength(512);
                    urlBox.setBordered(true);
                    urlBox.setValue(editingIndex >= 0 && editingIndex < customList().size()
                            ? safe(customList().get(editingIndex).streamUrl) : (draftUrlCache != null ? draftUrlCache : ""));
                    addRenderableWidget(urlBox);
                    listTopY = urlY + 40;
                    listBottomY = panelY + panelH - FOOTER_H - 6;
                    maxScrollY = 0;
                } else {
                    urlBox = null;
                    addRenderableWidget(new ModernButton(
                            bodyX + 186, modeY, 134, 20,
                            Component.translatable("gtaradio.studio.open_audio_folder"),
                            b -> {
                                try {
                                    Path folder = RadioConfig.CUSTOM_AUDIO_DIR.resolve(draftId.isBlank() ? "draft" : draftId);
                                    Files.createDirectories(folder);
                                    Util.getPlatform().openPath(folder);
                                } catch (IOException ignored) {
                                }
                            },
                            false
                    ));
                    listTopY = modeY + 36;
                    listBottomY = panelY + panelH - FOOTER_H - 6;
                    maxScrollY = Math.max(0.0f, draftLocalFiles.size() * 20 - (listBottomY - listTopY));
                    scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY));
                }

                // Footer: Test | Cancel | Save
                addRenderableWidget(new ModernButton(
                        panelX + 12, footerY, 80, 20,
                        Component.translatable("gtaradio.studio.test"),
                        b -> testDraft(),
                        false
                ));
                addRenderableWidget(new ModernButton(
                        panelX + panelW - 190, footerY, 84, 20,
                        Component.translatable("gtaradio.studio.cancel"),
                        b -> switchTab(StudioTab.STATIONS),
                        false
                ));
                addRenderableWidget(new ModernButton(
                        panelX + panelW - 100, footerY, 88, 20,
                        Component.translatable("gtaradio.studio.save"),
                        b -> saveDraft(),
                        true
                ));
            }
            case PICKER -> {
                if (officialPacks.isEmpty()) {
                    officialPacks = RadioConfig.loadOfficialPacksOnly();
                }
                pickerPackIndex = Math.max(0, Math.min(pickerPackIndex, Math.max(0, officialPacks.size() - 1)));
                int chipY = bodyY + dropBarH + 6;
                int cx = bodyX;
                int chipH = 19;
                for (int i = 0; i < officialPacks.size(); i++) {
                    RadioPack p = officialPacks.get(i);
                    String label = shortGameName(p.displayName());
                    int cw = Math.max(36, this.font.width(label) + 12);
                    if (cx + cw > bodyX + bodyW) {
                        cx = bodyX;
                        chipY += chipH + 3;
                    }
                    final int idx = i;
                    boolean selected = (i == pickerPackIndex);
                    addRenderableWidget(new ModernButton(
                            cx, chipY, cw, chipH,
                            Component.literal(label),
                            b -> {
                                pickerPackIndex = idx;
                                scrollY = 0.0f;
                                RadioSoundManager.playHover();
                                rebuildWidgets();
                            },
                            selected
                    ));
                    cx += cw + 4;
                }
                listTopY = chipY + chipH + 6;
                listBottomY = panelY + panelH - FOOTER_H - 6;
                recomputePickerScroll();

                addRenderableWidget(new ModernButton(
                        panelX + panelW - 134, footerY, 122, 20,
                        Component.translatable("gtaradio.studio.tab.stations"),
                        b -> switchTab(StudioTab.STATIONS),
                        false
                ));
            }
        }
    }

    private String draftNameCache = null;
    private String draftUrlCache = null;
    private String draftLogoCache = null;

    private void saveDraftCaches() {
        if (nameBox != null) draftNameCache = nameBox.getValue();
        if (urlBox != null) draftUrlCache = urlBox.getValue();
        if (logoBox != null) draftLogoCache = logoBox.getValue();
    }

    private void switchTab(StudioTab tab) {
        this.currentTab = tab;
        this.scrollY = 0.0f;
        this.dragMode = DragMode.NONE;
        this.draggedIdx = -1;
        this.swipeOffsetX = 0.0f;
        RadioSoundManager.playHover();
        rebuildWidgets();
    }

    private void beginNewDraft() {
        editingIndex = -1;
        draftId = "custom_" + (System.currentTimeMillis() % 100000L);
        draftIsLocal = false;
        draftLocalFiles.clear();
        draftNameCache = "";
        draftUrlCache = "";
        draftLogoCache = "";
    }

    private void beginEdit(int idx) {
        List<RadioConfig.CustomStationDef> list = customList();
        if (idx < 0 || idx >= list.size()) return;
        RadioConfig.CustomStationDef def = list.get(idx);
        editingIndex = idx;
        draftId = safe(def.id);
        draftIsLocal = def.isLocalPlaylist;
        draftLocalFiles.clear();
        if (def.localFiles != null) {
            draftLocalFiles.addAll(def.localFiles);
        }
        draftNameCache = safe(def.name);
        draftUrlCache = safe(def.streamUrl);
        draftLogoCache = safe(def.logoSource);
        switchTab(StudioTab.EDITOR);
    }

    private void saveDraft() {
        String name = nameBox != null ? nameBox.getValue().trim() : safe(draftNameCache).trim();
        String logo = logoBox != null ? logoBox.getValue().trim() : safe(draftLogoCache).trim();
        String url = urlBox != null ? urlBox.getValue().trim() : safe(draftUrlCache).trim();

        if (name.isEmpty()) {
            showToast(Component.translatable("gtaradio.studio.toast.name_required").getString(), 0xFFE5534B);
            return;
        }
        if (!draftIsLocal && url.isEmpty()) {
            showToast(Component.translatable("gtaradio.studio.toast.url_required").getString(), 0xFFE5534B);
            return;
        }

        List<RadioConfig.CustomStationDef> list = customList();
        RadioConfig.CustomStationDef def = (editingIndex >= 0 && editingIndex < list.size())
                ? list.get(editingIndex) : new RadioConfig.CustomStationDef();

        if (def.id == null || def.id.isBlank()) {
            def.id = makeUniqueId(name);
        }
        def.name = name;
        def.logoSource = logo;
        def.isLocalPlaylist = draftIsLocal;
        if (draftIsLocal) {
            def.streamUrl = "";
            def.localFiles = new ArrayList<>(draftLocalFiles);
        } else {
            def.streamUrl = url;
            def.localFiles = new ArrayList<>();
        }

        if (editingIndex < 0) {
            list.add(def);
        }
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.saved", name).getString(), 0xFF3FB950);
        switchTab(StudioTab.STATIONS);
    }

    private void testDraft() {
        String name = nameBox != null ? nameBox.getValue().trim() : "Preview";
        String logo = logoBox != null ? logoBox.getValue().trim() : "";
        if (draftIsLocal) {
            if (editingIndex >= 0 && editingIndex < customList().size()) {
                RadioConfig.CustomStationDef saved = customList().get(editingIndex);
                RadioStation st = RadioStation.localPlaylist(saved.id, saved.name, RadioConfig.CUSTOM_GAME_NAME, saved.id, logo.isEmpty() ? null : logo);
                togglePreview(st, "draft:" + saved.id);
            } else {
                showToast(Component.translatable("gtaradio.studio.toast.save_to_test_local").getString(), 0xFFD29922);
            }
        } else {
            String url = urlBox != null ? urlBox.getValue().trim() : "";
            if (url.isEmpty()) {
                showToast(Component.translatable("gtaradio.studio.toast.url_required").getString(), 0xFFE5534B);
                return;
            }
            RadioStation st = new RadioStation("preview", name.isEmpty() ? "Preview" : name, "PRV",
                    RadioConfig.CUSTOM_GAME_NAME, url, logo.isEmpty() ? null : logo, 0xFF4E8DD8, RadioStation.StationType.STREAM);
            togglePreview(st, url);
        }
    }

    private void togglePreview(RadioStation st, String key) {
        if (key != null && key.equals(previewKey)) {
            RadioManager.get().getAudioEngine().stop();
            previewKey = null;
            RadioSoundManager.playHover();
            showToast(Component.translatable("gtaradio.studio.toast.stopped").getString(), 0xFFA8B3C2);
            return;
        }
        RadioManager.get().playTestStation(st);
        previewKey = key;
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.playing", st.name()).getString(), 0xFF3FB950);
    }

    private void deleteStationWithUndo(int idx) {
        List<RadioConfig.CustomStationDef> list = customList();
        if (idx < 0 || idx >= list.size()) return;
        RadioConfig.CustomStationDef removed = list.remove(idx);
        undoDef = removed;
        undoIndex = idx;
        undoUntilMs = System.currentTimeMillis() + 5000L;
        if (previewKey != null && previewKey.equals(stationPreviewKey(removed))) {
            RadioManager.get().getAudioEngine().stop();
            previewKey = null;
        }
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        recomputeStationsScroll();
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.deleted", removed.name).getString(), 0xFFE5534B);
    }

    private void performUndoDelete() {
        if (undoDef == null || System.currentTimeMillis() > undoUntilMs) {
            return;
        }
        List<RadioConfig.CustomStationDef> list = customList();
        int insertAt = Math.max(0, Math.min(list.size(), undoIndex));
        list.add(insertAt, undoDef);
        String name = undoDef.name;
        String id = undoDef.id;
        undoDef = null;
        undoIndex = -1;
        undoUntilMs = 0L;
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        recomputeStationsScroll();
        animFlash.put(id, 1.0f);
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.restored", name).getString(), 0xFF3FB950);
    }

    private void commitReorder(int fromIdx, int targetIdx) {
        List<RadioConfig.CustomStationDef> list = customList();
        if (fromIdx < 0 || fromIdx >= list.size()) return;
        int insertAt = Math.max(0, Math.min(list.size() - 1, targetIdx));
        if (insertAt == fromIdx) return;
        RadioConfig.CustomStationDef item = list.remove(fromIdx);
        list.add(insertAt, item);
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        animFlash.put(item.id, 0.85f);
        RadioSoundManager.playHover();
    }

    // =========================================================================
    // Native Windows Drag & Drop (.mp3 / .ogg / .wav / .png / .jpg / .webp / .m3u)
    // =========================================================================
    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths == null || paths.isEmpty()) return;
        List<Path> audioFiles = new ArrayList<>();
        List<Path> imageFiles = new ArrayList<>();
        List<Path> m3uFiles = new ArrayList<>();
        for (Path p : paths) {
            if (p == null || !Files.isRegularFile(p)) continue;
            String low = p.getFileName().toString().toLowerCase(Locale.ROOT);
            if (low.endsWith(".mp3") || low.endsWith(".ogg") || low.endsWith(".wav")) {
                audioFiles.add(p);
            } else if (low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".webp")) {
                imageFiles.add(p);
            } else if (low.endsWith(".m3u") || low.endsWith(".m3u8")) {
                m3uFiles.add(p);
            }
        }

        if (audioFiles.isEmpty() && imageFiles.isEmpty() && m3uFiles.isEmpty()) {
            showToast(Component.translatable("gtaradio.studio.toast.drop_unsupported").getString(), 0xFFD29922);
            return;
        }

        try {
            if (!audioFiles.isEmpty()) {
                handleAudioDrop(audioFiles);
            }
            if (!imageFiles.isEmpty()) {
                handleImageDrop(imageFiles.get(0));
            }
            if (!m3uFiles.isEmpty()) {
                handleM3uDrop(m3uFiles);
            }
        } catch (IOException | RuntimeException e) {
            showToast(Component.translatable("gtaradio.studio.toast.import_error", e.getMessage()).getString(), 0xFFE5534B);
        }
    }

    private void handleAudioDrop(List<Path> files) throws IOException {
        if (currentTab == StudioTab.EDITOR) {
            saveDraftCaches();
            String folderKey = draftId.isBlank() ? makeUniqueId("local_mix") : draftId;
            draftId = folderKey;
            Path destDir = RadioConfig.CUSTOM_AUDIO_DIR.resolve(folderKey);
            Files.createDirectories(destDir);
            for (Path src : files) {
                Path dst = copyUnique(src, destDir);
                draftLocalFiles.add(dst.toAbsolutePath().toString());
            }
            draftIsLocal = true;
            if (safe(draftNameCache).isBlank()) {
                draftNameCache = prettyBaseName(files.get(0));
            }
            RadioSoundManager.playSelect();
            showToast(Component.translatable("gtaradio.studio.toast.audio_imported", files.size()).getString(), 0xFF3FB950);
            rebuildWidgets();
            return;
        }

        RadioConfig.CustomStationDef target = new RadioConfig.CustomStationDef();
        target.id = makeUniqueId(prettyBaseName(files.get(0)));
        target.name = prettyBaseName(files.get(0));
        target.isLocalPlaylist = true;
        target.localFiles = new ArrayList<>();
        Path destDir = RadioConfig.CUSTOM_AUDIO_DIR.resolve(target.id);
        Files.createDirectories(destDir);
        for (Path src : files) {
            Path dst = copyUnique(src, destDir);
            target.localFiles.add(dst.toAbsolutePath().toString());
        }
        customList().add(target);
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        recomputeStationsScroll();
        animFlash.put(target.id, 1.0f);
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.audio_imported", files.size()).getString(), 0xFF3FB950);
        currentTab = StudioTab.STATIONS;
        rebuildWidgets();
    }

    private void handleImageDrop(Path src) throws IOException {
        Files.createDirectories(RadioConfig.CUSTOM_LOGOS_DIR);
        Path dst = copyUnique(src, RadioConfig.CUSTOM_LOGOS_DIR);
        String abs = dst.toAbsolutePath().toString();
        if (currentTab == StudioTab.EDITOR) {
            draftLogoCache = abs;
            if (logoBox != null) logoBox.setValue(abs);
        } else if (!customList().isEmpty()) {
            RadioConfig.CustomStationDef first = customList().get(0);
            first.logoSource = abs;
            RadioConfig.saveSettings();
            RadioManager.get().reloadPacks();
        }
        RadioIconCache.clearCache(false);
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.logo_updated").getString(), 0xFF3FB950);
    }

    private void handleM3uDrop(List<Path> files) throws IOException {
        int added = 0;
        List<RadioConfig.CustomStationDef> list = customList();
        for (Path m3u : files) {
            Path base = m3u.getParent() != null ? m3u.getParent() : RadioConfig.CONFIG_DIR;
            Map<String, List<RadioStation>> grouped = M3uParser.parseGrouped(m3u, base);
            for (List<RadioStation> group : grouped.values()) {
                for (RadioStation st : group) {
                    if (!st.hasPlayableUrl() || containsStreamUrl(st.streamUrl())) continue;
                    RadioConfig.CustomStationDef def = new RadioConfig.CustomStationDef();
                    def.id = makeUniqueId(st.name());
                    def.name = st.name();
                    def.streamUrl = st.streamUrl();
                    def.logoSource = safe(st.logoSource());
                    def.isLocalPlaylist = false;
                    list.add(def);
                    added++;
                }
            }
        }
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        recomputeStationsScroll();
        RadioSoundManager.playSelect();
        showToast(Component.translatable("gtaradio.studio.toast.m3u_imported", added).getString(), 0xFF3FB950);
    }

    private static Path copyUnique(Path src, Path dir) throws IOException {
        String raw = src.getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        int dot = raw.lastIndexOf('.');
        String base = dot > 0 ? raw.substring(0, dot) : raw;
        String ext = dot > 0 ? raw.substring(dot) : "";
        Path dst = dir.resolve(raw);
        int n = 2;
        while (Files.exists(dst)) {
            dst = dir.resolve(base + "_" + n + ext);
            n++;
        }
        Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
        return dst;
    }

    // =========================================================================
    // Pointer interactions (drag reorder, swipe left to trash, play/edit/add)
    // =========================================================================
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Click Undo button inside toast bar if active
        if (button == 0 && undoDef != null && System.currentTimeMillis() <= undoUntilMs
                && mouseX >= undoBtnX1 && mouseX <= undoBtnX2 && mouseY >= undoBtnY1 && mouseY <= undoBtnY2) {
            performUndoDelete();
            return true;
        }

        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button != 0 || mouseX < bodyX || mouseX > bodyX + bodyW - 8 || mouseY < listTopY || mouseY > listBottomY) {
            return false;
        }

        if (currentTab == StudioTab.STATIONS) {
            List<RadioConfig.CustomStationDef> list = customList();
            int y = listTopY - Math.round(scrollY);
            for (int i = 0; i < list.size(); i++) {
                if (mouseY >= y && mouseY < y + ROW_H) {
                    RadioConfig.CustomStationDef def = list.get(i);
                    int editX1 = bodyX + bodyW - 52;
                    int editX2 = bodyX + bodyW - 10;
                    int playX1 = editX1 - 26;
                    int playX2 = editX1 - 4;

                    if (mouseX >= playX1 && mouseX <= playX2) {
                        RadioStation st = toRuntimeStation(def);
                        togglePreview(st, stationPreviewKey(def));
                        return true;
                    }
                    if (mouseX >= editX1 && mouseX <= editX2) {
                        beginEdit(i);
                        return true;
                    }
                    // Start drag reorder or horizontal swipe left to trash
                    dragMode = DragMode.PENDING;
                    draggedIdx = i;
                    pressStartX = mouseX;
                    pressStartY = mouseY;
                    pointerY = mouseY;
                    swipeOffsetX = 0.0f;
                    dropTargetIdx = i;
                    return true;
                }
                y += ROW_H + ROW_GAP;
            }
        } else if (currentTab == StudioTab.EDITOR && draftIsLocal) {
            int y = listTopY - Math.round(scrollY);
            for (int i = 0; i < draftLocalFiles.size(); i++) {
                if (mouseY >= y && mouseY < y + 18 && mouseX >= bodyX + bodyW - 26 && mouseX <= bodyX + bodyW - 8) {
                    draftLocalFiles.remove(i);
                    maxScrollY = Math.max(0.0f, draftLocalFiles.size() * 20 - (listBottomY - listTopY));
                    scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY));
                    RadioSoundManager.playHover();
                    return true;
                }
                y += 20;
            }
        } else if (currentTab == StudioTab.PICKER && !officialPacks.isEmpty()) {
            RadioPack pack = officialPacks.get(pickerPackIndex);
            List<RadioStation> stations = pack.stations();
            int y = listTopY - Math.round(scrollY);
            for (RadioStation st : stations) {
                if (mouseY >= y && mouseY < y + ROW_H) {
                    int addX1 = bodyX + bodyW - 64;
                    int addX2 = bodyX + bodyW - 10;
                    int playX1 = addX1 - 26;
                    int playX2 = addX1 - 4;
                    if (mouseX >= playX1 && mouseX <= playX2) {
                        togglePreview(st, "pick:" + st.streamUrl());
                        return true;
                    }
                    if (mouseX >= addX1 && mouseX <= addX2 && !containsStreamUrl(st.streamUrl())) {
                        RadioConfig.CustomStationDef def = new RadioConfig.CustomStationDef();
                        def.id = makeUniqueId(st.name());
                        def.name = st.name();
                        def.streamUrl = st.streamUrl();
                        def.logoSource = safe(st.logoSource());
                        def.isLocalPlaylist = false;
                        customList().add(def);
                        RadioConfig.saveSettings();
                        RadioManager.get().reloadPacks();
                        RadioSoundManager.playSelect();
                        showToast(Component.translatable("gtaradio.studio.toast.added", st.name()).getString(), 0xFF3FB950);
                        return true;
                    }
                    return true;
                }
                y += ROW_H + ROW_GAP;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (currentTab == StudioTab.STATIONS && dragMode != DragMode.NONE && draggedIdx >= 0) {
            pointerY = mouseY;
            double dx = mouseX - pressStartX;
            double dy = mouseY - pressStartY;
            if (dragMode == DragMode.PENDING) {
                if (dx < -8.0 && Math.abs(dx) > Math.abs(dy)) {
                    dragMode = DragMode.HORIZONTAL_DELETE;
                } else if (Math.abs(dy) > 5.0 && Math.abs(dy) >= Math.abs(dx)) {
                    dragMode = DragMode.VERTICAL_REORDER;
                }
            }
            if (dragMode == DragMode.HORIZONTAL_DELETE) {
                // Only slide left toward trash
                swipeOffsetX = (float) Math.max(-SWIPE_MAX, Math.min(0.0, dx));
                return true;
            }
            if (dragMode == DragMode.VERTICAL_REORDER) {
                updateDropTarget(mouseY);
                return true;
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private void updateDropTarget(double my) {
        int n = customList().size();
        int best = n;
        int y = listTopY - Math.round(scrollY);
        for (int i = 0; i < n; i++) {
            if (my < y + ROW_H / 2.0f) {
                best = i;
                break;
            }
            y += ROW_H + ROW_GAP;
        }
        dropTargetIdx = Math.max(0, Math.min(n, best));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (currentTab == StudioTab.STATIONS && dragMode != DragMode.NONE && draggedIdx >= 0) {
            List<RadioConfig.CustomStationDef> list = customList();
            if (dragMode == DragMode.HORIZONTAL_DELETE) {
                if (swipeOffsetX <= -SWIPE_THRESHOLD) {
                    deleteStationWithUndo(draggedIdx);
                } else if (draggedIdx < list.size()) {
                    animOffsetX.put(list.get(draggedIdx).id, swipeOffsetX);
                }
            } else if (dragMode == DragMode.VERTICAL_REORDER) {
                int target = dropTargetIdx;
                if (target > draggedIdx) target--;
                commitReorder(draggedIdx, target);
            }
            dragMode = DragMode.NONE;
            draggedIdx = -1;
            swipeOffsetX = 0.0f;
            dropTargetIdx = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollYDelta) {
        if (maxScrollY > 0.5f && scrollYDelta != 0) {
            scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY + (scrollYDelta > 0 ? -28.0f : 28.0f)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollYDelta);
    }

    // =========================================================================
    // Rendering
    // =========================================================================
    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - lastFrameNs) / 1_000_000_000.0f));
        lastFrameNs = nowNs;
        float timeSec = (System.currentTimeMillis() % 1000000L) / 1000.0f;

        float decay = (float) Math.pow(0.0012, dt);
        animOffsetX.replaceAll((k, v) -> Math.abs(v) < 0.35f ? 0.0f : v * decay);
        animOffsetX.values().removeIf(v -> v == 0.0f);
        animFlash.replaceAll((k, v) -> v <= 0.02f ? 0.0f : Math.max(0.0f, v - dt * 2.2f));
        animFlash.values().removeIf(v -> v == 0.0f);

        if (dragMode == DragMode.VERTICAL_REORDER && maxScrollY > 0) {
            if (pointerY < listTopY + 20) {
                scrollY = Math.max(0.0f, scrollY - 140.0f * dt);
                updateDropTarget(pointerY);
            } else if (pointerY > listBottomY - 20) {
                scrollY = Math.min(maxScrollY, scrollY + 140.0f * dt);
                updateDropTarget(pointerY);
            }
        }

        // Sync previewKey if engine stopped externally
        if (previewKey != null && !RadioManager.get().getAudioEngine().isPlayingOrConnecting()) {
            previewKey = null;
        }

        super.renderBackground(gui, mouseX, mouseY, partialTick);

        // Main panel shell
        gui.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        gui.renderOutline(panelX, panelY, panelW, panelH, BORDER_COLOR);
        gui.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 1, DIVIDER_COLOR);
        gui.fill(panelX, panelY + HEADER_H + TAB_H, panelX + panelW, panelY + HEADER_H + TAB_H + 1, DIVIDER_COLOR);
        gui.fill(panelX, panelY + panelH - FOOTER_H, panelX + panelW, panelY + panelH - FOOTER_H + 1, DIVIDER_COLOR);

        // Header title in crisp GTA Sans
        Component titleComp = RadioFonts.styled(this.title.getString(), RadioFonts.GTA_SANS);
        gui.drawString(this.font, titleComp, panelX + 12, panelY + 12, 0xFFFFFFFF, false);

        // Drag & drop zone / transient toast bar (with clickable Undo after swipe-delete!)
        renderDropOrToastBar(gui, mouseX, mouseY);

        // Render tab widgets
        super.render(gui, mouseX, mouseY, partialTick);

        switch (currentTab) {
            case STATIONS -> renderStationsList(gui, mouseX, mouseY, timeSec);
            case EDITOR -> renderEditorContent(gui);
            case PICKER -> renderPickerList(gui, mouseX, mouseY, timeSec);
        }

        // Scrollbar
        if (maxScrollY > 0.5f) {
            int viewH = Math.max(1, listBottomY - listTopY);
            int barX = bodyX + bodyW - 4;
            int thumbH = Math.max(18, Math.round((float) viewH * viewH / (viewH + maxScrollY)));
            int thumbY = listTopY + Math.round((scrollY / maxScrollY) * (viewH - thumbH));
            gui.fill(barX, listTopY, barX + 3, listBottomY, 0x26FFFFFF);
            gui.fill(barX, thumbY, barX + 3, thumbY + thumbH, 0xCC4E8DD8);
        }
    }

    private void renderDropOrToastBar(GuiGraphics gui, int mouseX, int mouseY) {
        int barH = 22;
        long now = System.currentTimeMillis();
        boolean showToast = now < toastUntilMs && !toastMessage.isEmpty();
        boolean showUndo = undoDef != null && now <= undoUntilMs;

        int bg = showToast ? lerpAlpha(toastColor, 0.18f) : 0xFF0E131B;
        int border = showToast ? lerpAlpha(toastColor, 0.85f) : 0xFF2C3A4E;
        gui.fill(bodyX, bodyY, bodyX + bodyW, bodyY + barH, bg);
        gui.renderOutline(bodyX, bodyY, bodyW, barH, border);

        String text = showToast ? toastMessage : Component.translatable("gtaradio.studio.drop_hint").getString();
        Component comp = RadioFonts.styled(text, RadioFonts.GTA_SANS);
        int txtColor = showToast ? toastColor : ModernWidgets.TEXT_MUTED;
        int maxW = showUndo ? (bodyW - 86) : (bodyW - 16);
        gui.drawString(this.font, trimComp(comp, maxW), bodyX + (showUndo ? 10 : Math.max(8, (bodyW - this.font.width(comp)) / 2)),
                bodyY + 7, txtColor, false);

        if (showUndo) {
            Component undoLabel = RadioFonts.styled(Component.translatable("gtaradio.studio.undo").getString(), RadioFonts.GTA_SANS);
            int uw = Math.max(52, this.font.width(undoLabel) + 14);
            undoBtnX2 = bodyX + bodyW - 6;
            undoBtnX1 = undoBtnX2 - uw;
            undoBtnY1 = bodyY + 3;
            undoBtnY2 = bodyY + barH - 3;
            boolean hov = mouseX >= undoBtnX1 && mouseX <= undoBtnX2 && mouseY >= undoBtnY1 && mouseY <= undoBtnY2;
            gui.fill(undoBtnX1, undoBtnY1, undoBtnX2, undoBtnY2, hov ? 0xFF4E8DD8 : 0xFF274B7A);
            gui.drawString(this.font, undoLabel, undoBtnX1 + (uw - this.font.width(undoLabel)) / 2, undoBtnY1 + 4, 0xFFFFFFFF, false);
        } else {
            undoBtnX1 = undoBtnX2 = undoBtnY1 = undoBtnY2 = -1;
        }
    }

    private void renderStationsList(GuiGraphics gui, int mouseX, int mouseY, float timeSec) {
        // Subtle gesture hint above list
        Component hint = RadioFonts.styled(Component.translatable("gtaradio.studio.manage_hint").getString(), RadioFonts.GTA_SANS);
        gui.pose().pushPose();
        gui.pose().translate(bodyX + 2, bodyY + 27, 0);
        gui.pose().scale(0.82f, 0.82f, 1.0f);
        gui.drawString(this.font, hint, 0, 0, 0xFF8C97A8, false);
        gui.pose().popPose();

        List<RadioConfig.CustomStationDef> list = customList();
        if (list.isEmpty()) {
            Component empty = RadioFonts.styled(Component.translatable("gtaradio.studio.empty").getString(), RadioFonts.GTA_SANS);
            gui.drawString(this.font, empty, bodyX + Math.max(8, (bodyW - this.font.width(empty)) / 2), listTopY + 38, ModernWidgets.TEXT_MUTED, false);
            return;
        }

        int rowW = bodyW - 8;
        gui.enableScissor(bodyX - 2, listTopY, bodyX + bodyW + 2, listBottomY);
        int y = listTopY - Math.round(scrollY);
        int insertionY = -1;

        for (int i = 0; i < list.size(); i++) {
            if (dragMode == DragMode.VERTICAL_REORDER && i == dropTargetIdx) {
                insertionY = y - 2;
            }
            if (y + ROW_H >= listTopY && y <= listBottomY) {
                RadioConfig.CustomStationDef def = list.get(i);
                boolean swiping = dragMode == DragMode.HORIZONTAL_DELETE && i == draggedIdx;
                boolean dragging = dragMode == DragMode.VERTICAL_REORDER && i == draggedIdx;
                float slideX = swiping ? swipeOffsetX : animOffsetX.getOrDefault(def.id, 0.0f);

                // Crimson trash strip revealed on left swipe
                if (slideX < -2.0f) {
                    float progress = Math.min(1.0f, Math.abs(slideX) / SWIPE_THRESHOLD);
                    int stripCol = lerpAlpha(0xFFB83838, 0.45f + 0.55f * progress);
                    gui.fill(bodyX, y, bodyX + rowW, y + ROW_H, stripCol);
                    VectorGuiUtils.drawTrashIcon(gui, bodyX + rowW - 18.0f, y + ROW_H * 0.5f, 12.0f, 0xFFFFFFFF);
                    Component delText = RadioFonts.styled(Component.translatable("gtaradio.studio.delete_swipe").getString(), RadioFonts.GTA_SANS);
                    if (Math.abs(slideX) > 48.0f) {
                        gui.drawString(this.font, delText, bodyX + rowW - 30 - this.font.width(delText), y + 10, 0xFFFFFFFF, false);
                    }
                }

                if (dragging) {
                    gui.fill(bodyX, y, bodyX + rowW, y + ROW_H, 0x44161B24);
                    gui.renderOutline(bodyX, y, rowW, ROW_H, 0x664E8DD8);
                } else {
                    drawCustomStationRow(gui, def, Math.round(bodyX + slideX), y, rowW, mouseX, mouseY, false, timeSec);
                }
            }
            y += ROW_H + ROW_GAP;
        }

        if (dragMode == DragMode.VERTICAL_REORDER && dropTargetIdx == list.size()) {
            insertionY = y - 2;
        }
        if (insertionY >= listTopY && insertionY <= listBottomY) {
            gui.fill(bodyX, insertionY, bodyX + rowW, insertionY + 2, ModernWidgets.ACCENT_BLUE);
            gui.fill(bodyX - 1, insertionY - 2, bodyX + 3, insertionY + 4, ModernWidgets.ACCENT_BLUE);
        }
        if (dragMode == DragMode.VERTICAL_REORDER && draggedIdx >= 0 && draggedIdx < list.size()) {
            int fy = Math.max(listTopY, Math.min(listBottomY - ROW_H, (int) Math.round(pointerY - ROW_H / 2.0)));
            gui.fill(bodyX + 2, fy + 2, bodyX + rowW + 2, fy + ROW_H + 2, 0x88000000);
            drawCustomStationRow(gui, list.get(draggedIdx), bodyX, fy, rowW, mouseX, mouseY, true, timeSec);
        }
        gui.disableScissor();
    }

    private void drawCustomStationRow(GuiGraphics gui, RadioConfig.CustomStationDef def, int x, int y, int w,
                                      int mouseX, int mouseY, boolean floating, float timeSec) {
        String pKey = stationPreviewKey(def);
        boolean isPlaying = pKey.equals(previewKey);
        boolean hov = !floating && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + ROW_H;

        int fill = floating ? 0xFF1E2838 : (isPlaying ? 0xFF16241D : (hov ? ModernWidgets.FILL_HOVER : ModernWidgets.FILL_DEFAULT));
        int border = floating ? ModernWidgets.ACCENT_BLUE : (isPlaying ? 0xFF3FB950 : (hov ? ModernWidgets.BORDER_HOVER : ModernWidgets.BORDER_DEFAULT));
        gui.fill(x, y, x + w, y + ROW_H, fill);
        gui.renderOutline(x, y, w, ROW_H, border);

        float flash = animFlash.getOrDefault(def.id, 0.0f);
        if (flash > 0.01f) {
            gui.fill(x + 1, y + 1, x + w - 1, y + ROW_H - 1, lerpAlpha(ModernWidgets.ACCENT_BLUE, flash * 0.35f));
        }

        // Grip handle
        gui.drawString(this.font, "≡", x + 7, y + 10, 0xFF7B8799, false);

        // 16x16 logo thumbnail
        int textX = x + 20;
        drawThumb(gui, def.logoSource, textX, y + 6, 16);
        textX += 22;

        // Animated equalizer next to name while previewing
        if (isPlaying) {
            VectorGuiUtils.drawEqualizerIcon(gui, textX + 5, y + ROW_H * 0.5f, 11.0f, 0xFF3FB950, timeSec);
            textX += 15;
        }

        // Right-side controls: [Badge] [Play/Stop icon] [Edit]
        int editX1 = x + w - 44;
        int editX2 = x + w - 6;
        int playX1 = editX1 - 26;
        int playX2 = editX1 - 4;
        boolean hovPlay = !floating && mouseX >= playX1 && mouseX <= playX2 && mouseY >= y + 4 && mouseY <= y + ROW_H - 4;
        boolean hovEdit = !floating && mouseX >= editX1 && mouseX <= editX2 && mouseY >= y + 4 && mouseY <= y + ROW_H - 4;

        // Badge (WEB or MP3 (N))
        String badge = def.isLocalPlaylist ? ("MP3 (" + (def.localFiles == null ? 0 : def.localFiles.size()) + ")") : "WEB";
        int badgeCol = def.isLocalPlaylist ? 0xFF2EA043 : ModernWidgets.PILL_VALUE_BG;
        int bw = Math.max(30, this.font.width(badge) + 8);
        int bx = playX1 - bw - 6;
        gui.fill(bx, y + 8, bx + bw, y + ROW_H - 8, badgeCol);
        gui.drawString(this.font, badge, bx + (bw - this.font.width(badge)) / 2, y + 10, 0xFFFFFFFF, false);

        // Play / Stop vector button
        int pFill = isPlaying ? (hovPlay ? 0xFF39B550 : 0xFF2EA043) : (hovPlay ? 0xFF263345 : 0xFF1A222E);
        int pBorder = isPlaying ? 0xFF56D364 : (hovPlay ? ModernWidgets.ACCENT_BLUE : 0xFF334155);
        gui.fill(playX1, y + 4, playX2, y + ROW_H - 4, pFill);
        gui.renderOutline(playX1, y + 4, playX2 - playX1, ROW_H - 8, pBorder);
        if (isPlaying) {
            VectorGuiUtils.drawStopIcon(gui, (playX1 + playX2) * 0.5f, y + ROW_H * 0.5f, 10.0f, 0xFFFFFFFF);
        } else {
            VectorGuiUtils.drawPlayIcon(gui, (playX1 + playX2) * 0.5f, y + ROW_H * 0.5f, 10.0f, 0xFF56D364);
        }

        // Edit button
        gui.fill(editX1, y + 4, editX2, y + ROW_H - 4, hovEdit ? 0xFF263345 : 0xFF1A222E);
        gui.renderOutline(editX1, y + 4, editX2 - editX1, ROW_H - 8, hovEdit ? ModernWidgets.ACCENT_BLUE : 0xFF334155);
        Component editLabel = RadioFonts.styled(Component.translatable("gtaradio.studio.edit").getString(), RadioFonts.GTA_SANS);
        gui.drawString(this.font, editLabel, editX1 + ((editX2 - editX1) - this.font.width(editLabel)) / 2, y + 10, ModernWidgets.TEXT_PRIMARY, false);

        // Crisp station name
        int maxLabelW = Math.max(24, bx - textX - 6);
        Component nameComp = RadioFonts.styled(def.name, RadioFonts.GTA_SANS);
        gui.drawString(this.font, trimComp(nameComp, maxLabelW), textX, y + 10, ModernWidgets.TEXT_PRIMARY, false);
    }

    private void renderEditorContent(GuiGraphics gui) {
        int formY = bodyY + 32;
        int halfW = (bodyW - 10) / 2;

        gui.drawString(this.font, RadioFonts.styled(Component.translatable("gtaradio.studio.field.name").getString(), RadioFonts.GTA_SANS),
                bodyX, formY, ModernWidgets.TEXT_MUTED, false);
        gui.drawString(this.font, RadioFonts.styled(Component.translatable("gtaradio.studio.field.logo").getString(), RadioFonts.GTA_SANS),
                bodyX + halfW + 10, formY, ModernWidgets.TEXT_MUTED, false);

        // Live 18x18 logo preview next to logo input
        String liveLogo = logoBox != null ? logoBox.getValue().trim() : safe(draftLogoCache);
        drawThumb(gui, liveLogo, bodyX + bodyW - 18, formY + 11, 18);

        if (!draftIsLocal) {
            gui.drawString(this.font, RadioFonts.styled(Component.translatable("gtaradio.studio.field.url").getString(), RadioFonts.GTA_SANS),
                    bodyX, formY + 68, ModernWidgets.TEXT_MUTED, false);
        } else {
            Component hdr = RadioFonts.styled(Component.translatable("gtaradio.studio.local_files_header", draftLocalFiles.size()).getString(), RadioFonts.GTA_SANS);
            gui.drawString(this.font, hdr, bodyX, listTopY - 12, ModernWidgets.ACCENT_BLUE, false);
            if (draftLocalFiles.isEmpty()) {
                gui.drawString(this.font, RadioFonts.styled(Component.translatable("gtaradio.studio.local_hint").getString(), RadioFonts.GTA_SANS),
                        bodyX, listTopY + 12, ModernWidgets.TEXT_MUTED, false);
            } else {
                gui.enableScissor(bodyX - 2, listTopY, bodyX + bodyW + 2, listBottomY);
                int y = listTopY - Math.round(scrollY);
                for (String path : draftLocalFiles) {
                    if (y + 18 >= listTopY && y <= listBottomY) {
                        gui.fill(bodyX, y, bodyX + bodyW - 8, y + 18, ModernWidgets.FILL_DEFAULT);
                        gui.renderOutline(bodyX, y, bodyW - 8, 18, ModernWidgets.BORDER_DEFAULT);
                        String fileName = Path.of(path).getFileName().toString();
                        gui.drawString(this.font, ModernWidgets.ellipsize(this.font, fileName, bodyW - 44), bodyX + 6, y + 5, ModernWidgets.TEXT_PRIMARY, false);
                        gui.drawString(this.font, "✕", bodyX + bodyW - 20, y + 5, 0xFFE5534B, false);
                    }
                    y += 20;
                }
                gui.disableScissor();
            }
        }
    }

    private void renderPickerList(GuiGraphics gui, int mouseX, int mouseY, float timeSec) {
        if (officialPacks.isEmpty()) return;
        RadioPack pack = officialPacks.get(pickerPackIndex);
        List<RadioStation> stations = pack.stations();
        int rowW = bodyW - 8;

        gui.enableScissor(bodyX - 2, listTopY, bodyX + bodyW + 2, listBottomY);
        int y = listTopY - Math.round(scrollY);
        for (RadioStation st : stations) {
            if (y + ROW_H >= listTopY && y <= listBottomY) {
                boolean added = containsStreamUrl(st.streamUrl());
                String pKey = "pick:" + st.streamUrl();
                boolean isPlaying = pKey.equals(previewKey);

                int fill = isPlaying ? 0xFF16241D : ModernWidgets.FILL_DEFAULT;
                int border = isPlaying ? 0xFF3FB950 : ModernWidgets.BORDER_DEFAULT;
                gui.fill(bodyX, y, bodyX + rowW, y + ROW_H, fill);
                gui.renderOutline(bodyX, y, rowW, ROW_H, border);

                int textX = bodyX + 7;
                drawThumb(gui, st.logoSource(), textX, y + 6, 16);
                textX += 22;

                if (isPlaying) {
                    VectorGuiUtils.drawEqualizerIcon(gui, textX + 5, y + ROW_H * 0.5f, 11.0f, 0xFF3FB950, timeSec);
                    textX += 15;
                }

                // Right buttons: [Play/Stop preview] [+ Add / ✓]
                int addX1 = bodyX + rowW - 56;
                int addX2 = bodyX + rowW - 6;
                int playX1 = addX1 - 26;
                int playX2 = addX1 - 4;
                boolean hovPlay = mouseX >= playX1 && mouseX <= playX2 && mouseY >= y + 4 && mouseY <= y + ROW_H - 4;
                boolean hovAdd = !added && mouseX >= addX1 && mouseX <= addX2 && mouseY >= y + 4 && mouseY <= y + ROW_H - 4;

                int pFill = isPlaying ? (hovPlay ? 0xFF39B550 : 0xFF2EA043) : (hovPlay ? 0xFF263345 : 0xFF1A222E);
                int pBorder = isPlaying ? 0xFF56D364 : (hovPlay ? ModernWidgets.ACCENT_BLUE : 0xFF334155);
                gui.fill(playX1, y + 4, playX2, y + ROW_H - 4, pFill);
                gui.renderOutline(playX1, y + 4, playX2 - playX1, ROW_H - 8, pBorder);
                if (isPlaying) {
                    VectorGuiUtils.drawStopIcon(gui, (playX1 + playX2) * 0.5f, y + ROW_H * 0.5f, 10.0f, 0xFFFFFFFF);
                } else {
                    VectorGuiUtils.drawPlayIcon(gui, (playX1 + playX2) * 0.5f, y + ROW_H * 0.5f, 10.0f, 0xFF56D364);
                }

                int aFill = added ? 0xFF1F472B : (hovAdd ? 0xFF4E8DD8 : 0xFF274B7A);
                int aBorder = added ? 0xFF3FB950 : 0xFF4E8DD8;
                gui.fill(addX1, y + 4, addX2, y + ROW_H - 4, aFill);
                gui.renderOutline(addX1, y + 4, addX2 - addX1, ROW_H - 8, aBorder);
                Component aLabel = RadioFonts.styled(added ? "✓" : Component.translatable("gtaradio.studio.add").getString(), RadioFonts.GTA_SANS);
                gui.drawString(this.font, aLabel, addX1 + ((addX2 - addX1) - this.font.width(aLabel)) / 2, y + 10,
                        added ? 0xFF56D364 : 0xFFFFFFFF, false);

                Component nameComp = RadioFonts.styled(st.name(), RadioFonts.GTA_SANS);
                gui.drawString(this.font, trimComp(nameComp, Math.max(24, playX1 - textX - 8)), textX, y + 10, ModernWidgets.TEXT_PRIMARY, false);
            }
            y += ROW_H + ROW_GAP;
        }
        gui.disableScissor();
    }

    private void drawThumb(GuiGraphics gui, @Nullable String source, int x, int y, int box) {
        gui.fill(x, y, x + box, y + box, 0xFF0C1016);
        gui.renderOutline(x, y, box, box, 0x33FFFFFF);
        if (source == null || source.isBlank()) return;
        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(source);
        if (icon == null) return;
        float iscale = Math.min((box - 2.0f) / Math.max(1, icon.width()), (box - 2.0f) / Math.max(1, icon.height()));
        int dw = Math.max(1, Math.round(icon.width() * iscale));
        int dh = Math.max(1, Math.round(icon.height() * iscale));
        gui.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            gui.blit(icon.location(), x + (box - dw) / 2, y + (box - dh) / 2, 0, 0, dw, dh, dw, dh);
        } finally {
            RenderSystem.disableBlend();
        }
    }

    private Component trimComp(Component comp, int maxW) {
        String raw = comp.getString();
        if (this.font.width(comp) <= maxW) return comp;
        int ellW = this.font.width(RadioFonts.styled("...", RadioFonts.GTA_SANS));
        int budget = Math.max(10, maxW - ellW);
        int end = raw.length();
        while (end > 1) {
            Component c = RadioFonts.styled(raw.substring(0, end), RadioFonts.GTA_SANS);
            if (this.font.width(c) <= budget) {
                return RadioFonts.styled(raw.substring(0, end) + "...", RadioFonts.GTA_SANS);
            }
            end--;
        }
        return RadioFonts.styled("...", RadioFonts.GTA_SANS);
    }

    private List<RadioConfig.CustomStationDef> customList() {
        return RadioConfig.getSettings().customStations;
    }

    private void recomputeStationsScroll() {
        int viewH = Math.max(1, listBottomY - listTopY);
        maxScrollY = Math.max(0.0f, customList().size() * (ROW_H + ROW_GAP) - viewH);
        scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY));
    }

    private void recomputePickerScroll() {
        int count = officialPacks.isEmpty() ? 0 : officialPacks.get(pickerPackIndex).stations().size();
        int viewH = Math.max(1, listBottomY - listTopY);
        maxScrollY = Math.max(0.0f, count * (ROW_H + ROW_GAP) - viewH);
        scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY));
    }

    private boolean containsStreamUrl(String url) {
        if (url == null || url.isBlank()) return false;
        for (RadioConfig.CustomStationDef def : customList()) {
            if (!def.isLocalPlaylist && url.equalsIgnoreCase(def.streamUrl)) {
                return true;
            }
        }
        return false;
    }

    private String makeUniqueId(String name) {
        String base = M3uParser.slugify(name);
        if (base.isEmpty()) base = "station";
        String id = base;
        int n = 2;
        while (idExists(id)) {
            id = base + "_" + n++;
        }
        return id;
    }

    private boolean idExists(String id) {
        for (RadioConfig.CustomStationDef def : customList()) {
            if (id.equalsIgnoreCase(def.id)) return true;
        }
        return false;
    }

    private static RadioStation toRuntimeStation(RadioConfig.CustomStationDef def) {
        String logo = safe(def.logoSource).isEmpty() ? null : def.logoSource;
        if (def.isLocalPlaylist) {
            return RadioStation.localPlaylist(def.id, def.name, RadioConfig.CUSTOM_GAME_NAME, def.id, logo);
        }
        return new RadioStation(def.id, def.name, def.name.substring(0, Math.min(3, def.name.length())).toUpperCase(Locale.ROOT),
                RadioConfig.CUSTOM_GAME_NAME, def.streamUrl, logo, 0xFF4E8DD8, RadioStation.StationType.STREAM);
    }

    private static String stationPreviewKey(RadioConfig.CustomStationDef def) {
        return def.isLocalPlaylist ? ("local:" + def.id) : safe(def.streamUrl);
    }

    private static String shortGameName(String name) {
        return name.replace("GTA Vice City Stories", "VCS")
                .replace("GTA Liberty City Stories", "LCS")
                .replace("GTA San Andreas", "SA")
                .replace("GTA Vice City", "VC");
    }

    private static String prettyBaseName(Path p) {
        String fn = p.getFileName().toString();
        int dot = fn.lastIndexOf('.');
        String base = dot > 0 ? fn.substring(0, dot) : fn;
        return base.replace('_', ' ').replace('-', ' ').trim();
    }

    private static String safe(@Nullable String s) {
        return s == null ? "" : s;
    }

    private void showToast(String msg, int color) {
        this.toastMessage = msg;
        this.toastColor = color;
        this.toastUntilMs = System.currentTimeMillis() + 4500L;
    }

    private static int lerpAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
