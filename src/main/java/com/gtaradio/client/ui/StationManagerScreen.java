package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.ModernWidgets.ModernButton;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Single-column interactive station manager:
 * - Radio Off locked at row 0.
 * - Vertical drag & drop to reorder active stations (with blue insertion bar & auto-scroll).
 * - Horizontal swipe sideways to disable (slides smoothly & greys out at bottom under Disabled header)
 *   or swipe back to re-enable, with smooth slide + tint-flash animation on the station card.
 * - Reset All restores official GTA order AND re-enables every hidden station.
 */
public class StationManagerScreen extends Screen {
    private static final int PANEL_BG = 0xEE10141B;
    private static final int BORDER_COLOR = 0x55FFFFFF;
    private static final int DIVIDER_COLOR = 0x2AFFFFFF;
    private static final int HEADER_H = 44;
    private static final int FOOTER_H = 36;
    private static final int ROW_H = 24;
    private static final int ROW_GAP = 2;
    private static final int SECTION_H = 18;
    private static final float SWIPE_THRESHOLD = 54.0f;
    private static final float SWIPE_MAX = 110.0f;

    private record ListEntry(RadioStation station, boolean isHeader, boolean disabled, int activeIndex) {
    }

    private final Screen parent;
    private final String gameId;
    private final List<RadioStation> allStations = new ArrayList<>();
    private final List<ListEntry> displayRows = new ArrayList<>();

    // Per-station smooth animations (slide offset + flash tint)
    private final Map<String, Float> animOffsetX = new HashMap<>();
    private final Map<String, Float> animFlash = new HashMap<>();
    private final Map<String, Integer> animFlashColor = new HashMap<>();

    private int panelX, panelY, panelW, panelH;
    private int listX, listW, listTopY, listBottomY;
    private float scrollY = 0.0f;
    private float maxScrollY = 0.0f;

    // Pointer interaction state
    private enum DragMode { NONE, PENDING, VERTICAL_REORDER, HORIZONTAL_SWIPE }
    private DragMode dragMode = DragMode.NONE;
    private RadioStation draggedStation = null;
    private boolean draggedWasDisabled = false;
    private int draggedActiveIndex = -1;
    private double pressStartX = 0.0;
    private double pressStartY = 0.0;
    private double pointerX = 0.0;
    private double pointerY = 0.0;
    private float swipeOffsetX = 0.0f;
    private int dropTargetActiveIndex = -1;
    private long lastFrameNs = System.nanoTime();

    public StationManagerScreen(Screen parent) {
        super(Component.translatable("gtaradio.stations.title"));
        this.parent = parent;
        RadioPack pack = RadioManager.get().getActivePack();
        this.gameId = pack != null ? pack.id() : "gta_v";
        reloadData();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void reloadData() {
        allStations.clear();
        allStations.addAll(RadioManager.get().getAllStationsUnfiltered());
        rebuildDisplayRows();
    }

    private void rebuildDisplayRows() {
        displayRows.clear();
        List<RadioStation> activeList = new ArrayList<>();
        List<RadioStation> disabledList = new ArrayList<>();

        for (RadioStation st : allStations) {
            if (st.type() == RadioStation.StationType.OFF) {
                activeList.add(0, st);
            } else if (RadioConfig.isStationHidden(gameId, st.id())) {
                disabledList.add(st);
            } else {
                activeList.add(st);
            }
        }

        for (int i = 0; i < activeList.size(); i++) {
            displayRows.add(new ListEntry(activeList.get(i), false, false, i));
        }
        if (!disabledList.isEmpty()) {
            displayRows.add(new ListEntry(null, true, true, -1));
            for (RadioStation st : disabledList) {
                displayRows.add(new ListEntry(st, false, true, -1));
            }
        }
        recomputeMaxScroll();
    }

    private int totalContentHeight() {
        int h = 0;
        for (ListEntry e : displayRows) {
            h += e.isHeader() ? SECTION_H : (ROW_H + ROW_GAP);
        }
        return h;
    }

    private void recomputeMaxScroll() {
        int viewH = Math.max(1, listBottomY - listTopY);
        maxScrollY = Math.max(0.0f, totalContentHeight() - viewH);
        scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY));
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(480, Math.max(300, this.width - 28));
        panelH = Math.min(348, Math.max(204, this.height - 20));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        listX = panelX + 12;
        listW = panelW - 30;
        listTopY = panelY + HEADER_H + 6;
        listBottomY = panelY + panelH - FOOTER_H - 6;
        recomputeMaxScroll();

        int footerY = panelY + panelH - FOOTER_H + 8;
        int doneW = 90;
        int resetW = Math.min(180, panelW - doneW - 30);

        addRenderableWidget(new ModernButton(
                panelX + 12, footerY, resetW, 20,
                Component.translatable("gtaradio.stations.reset_all"),
                btn -> {
                    RadioConfig.getSettings().customOrderByGame.remove(gameId);
                    RadioConfig.getSettings().hiddenStationsByGame.remove(gameId);
                    RadioConfig.saveSettings();
                    RadioManager.get().reloadPacks();
                    reloadData();
                    scrollY = 0.0f;
                    RadioSoundManager.playSelect();
                },
                false
        ));

        addRenderableWidget(new ModernButton(
                panelX + panelW - doneW - 12, footerY, doneW, 20,
                Component.translatable("gtaradio.config.done"),
                btn -> this.onClose(),
                true
        ));
    }

    private int rowTopY(int displayIdx) {
        int y = listTopY - Math.round(scrollY);
        for (int i = 0; i < displayIdx; i++) {
            y += displayRows.get(i).isHeader() ? SECTION_H : (ROW_H + ROW_GAP);
        }
        return y;
    }

    private int findRowAt(double mx, double my) {
        if (mx < listX || mx > listX + listW || my < listTopY || my > listBottomY) {
            return -1;
        }
        int y = listTopY - Math.round(scrollY);
        for (int i = 0; i < displayRows.size(); i++) {
            ListEntry e = displayRows.get(i);
            int h = e.isHeader() ? SECTION_H : (ROW_H + ROW_GAP);
            if (!e.isHeader() && my >= y && my < y + ROW_H) {
                return i;
            }
            y += h;
        }
        return -1;
    }

    private void triggerCardToggleAnimation(RadioStation st, boolean nowDisabled, float initialOffset) {
        String id = st.id();
        animOffsetX.put(id, initialOffset);
        animFlash.put(id, 1.0f);
        animFlashColor.put(id, nowDisabled ? 0xFFB84C4C : 0xFF2EA043);
    }

    private void toggleStationHidden(RadioStation st, boolean newHidden, float initialSlide) {
        if (st == null || st.type() == RadioStation.StationType.OFF) {
            return;
        }
        RadioConfig.setStationHidden(gameId, st.id(), newHidden);
        RadioManager.get().reloadPacks();
        reloadData();
        triggerCardToggleAnimation(st, newHidden, initialSlide);
        RadioSoundManager.playSelect();
    }

    private void commitReorder(RadioStation moved, int targetActiveIndex) {
        List<RadioStation> active = new ArrayList<>();
        List<RadioStation> hidden = new ArrayList<>();
        for (RadioStation st : allStations) {
            if (st.type() == RadioStation.StationType.OFF) {
                active.add(0, st);
            } else if (RadioConfig.isStationHidden(gameId, st.id())) {
                hidden.add(st);
            } else if (!st.id().equals(moved.id())) {
                active.add(st);
            }
        }
        int insertAt = Math.max(1, Math.min(active.size(), targetActiveIndex));
        active.add(insertAt, moved);

        List<String> order = new ArrayList<>();
        for (RadioStation st : active) order.add(st.id());
        for (RadioStation st : hidden) order.add(st.id());

        RadioConfig.getSettings().customOrderByGame.put(gameId, order);
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        reloadData();
        animFlash.put(moved.id(), 0.75f);
        animFlashColor.put(moved.id(), ModernWidgets.ACCENT_BLUE);
        RadioSoundManager.playHover();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int rowIdx = findRowAt(mouseX, mouseY);
            if (rowIdx >= 0) {
                ListEntry entry = displayRows.get(rowIdx);
                RadioStation st = entry.station();
                if (st != null && st.type() != RadioStation.StationType.OFF) {
                    // Instant pill click convenience on right edge
                    int pillX1 = listX + listW - 46;
                    int pillX2 = listX + listW - 6;
                    if (mouseX >= pillX1 && mouseX <= pillX2) {
                        toggleStationHidden(st, !entry.disabled(), entry.disabled() ? -28.0f : 28.0f);
                        return true;
                    }

                    // Begin drag/swipe detection
                    dragMode = DragMode.PENDING;
                    draggedStation = st;
                    draggedWasDisabled = entry.disabled();
                    draggedActiveIndex = entry.activeIndex();
                    pressStartX = mouseX;
                    pressStartY = mouseY;
                    pointerX = mouseX;
                    pointerY = mouseY;
                    swipeOffsetX = 0.0f;
                    dropTargetActiveIndex = entry.activeIndex();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragMode == DragMode.NONE || draggedStation == null) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        pointerX = mouseX;
        pointerY = mouseY;
        double dx = mouseX - pressStartX;
        double dy = mouseY - pressStartY;

        if (dragMode == DragMode.PENDING) {
            if (Math.abs(dx) > 8.0 && Math.abs(dx) > Math.abs(dy)) {
                dragMode = DragMode.HORIZONTAL_SWIPE;
            } else if (!draggedWasDisabled && Math.abs(dy) > 5.0 && Math.abs(dy) >= Math.abs(dx)) {
                dragMode = DragMode.VERTICAL_REORDER;
            }
        }

        if (dragMode == DragMode.HORIZONTAL_SWIPE) {
            swipeOffsetX = (float) Math.max(-SWIPE_MAX, Math.min(SWIPE_MAX, dx));
            return true;
        }

        if (dragMode == DragMode.VERTICAL_REORDER) {
            updateDropTarget(mouseY);
            return true;
        }

        return true;
    }

    private void updateDropTarget(double my) {
        int activeCount = 0;
        for (ListEntry e : displayRows) {
            if (!e.isHeader() && !e.disabled()) activeCount++;
        }
        int best = Math.max(1, activeCount);
        int y = listTopY - Math.round(scrollY);
        for (ListEntry e : displayRows) {
            if (e.isHeader() || e.disabled()) break;
            if (e.activeIndex() >= 1) {
                float mid = y + ROW_H / 2.0f;
                if (my < mid) {
                    best = e.activeIndex();
                    break;
                }
            }
            y += ROW_H + ROW_GAP;
        }
        dropTargetActiveIndex = Math.max(1, Math.min(activeCount, best));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragMode != DragMode.NONE && draggedStation != null) {
            if (dragMode == DragMode.HORIZONTAL_SWIPE) {
                if (Math.abs(swipeOffsetX) >= SWIPE_THRESHOLD) {
                    boolean newHidden = !draggedWasDisabled;
                    toggleStationHidden(draggedStation, newHidden, Math.signum(swipeOffsetX) * 42.0f);
                } else {
                    // Spring gently back to 0
                    animOffsetX.put(draggedStation.id(), swipeOffsetX);
                }
            } else if (dragMode == DragMode.VERTICAL_REORDER && !draggedWasDisabled) {
                int target = dropTargetActiveIndex;
                if (target > draggedActiveIndex) {
                    target--;
                }
                if (target != draggedActiveIndex && target >= 1) {
                    commitReorder(draggedStation, target);
                }
            }
            dragMode = DragMode.NONE;
            draggedStation = null;
            swipeOffsetX = 0.0f;
            dropTargetActiveIndex = -1;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollYDelta) {
        if (maxScrollY > 0 && scrollYDelta != 0) {
            scrollY = Math.max(0.0f, Math.min(maxScrollY, scrollY + (scrollYDelta > 0 ? -24.0f : 24.0f)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollYDelta);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        long nowNs = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (nowNs - lastFrameNs) / 1_000_000_000.0f));
        lastFrameNs = nowNs;

        // Smooth decay for swipe/toggle transition animations
        float decay = (float) Math.pow(0.0012, dt);
        animOffsetX.replaceAll((k, v) -> Math.abs(v) < 0.35f ? 0.0f : v * decay);
        animOffsetX.values().removeIf(v -> v == 0.0f);
        animFlash.replaceAll((k, v) -> v <= 0.02f ? 0.0f : Math.max(0.0f, v - dt * 2.2f));
        animFlash.values().removeIf(v -> v == 0.0f);

        // Auto-scroll when vertically dragging near top/bottom edge
        if (dragMode == DragMode.VERTICAL_REORDER && maxScrollY > 0) {
            if (pointerY < listTopY + 22) {
                scrollY = Math.max(0.0f, scrollY - 140.0f * dt);
                updateDropTarget(pointerY);
            } else if (pointerY > listBottomY - 22) {
                scrollY = Math.min(maxScrollY, scrollY + 140.0f * dt);
                updateDropTarget(pointerY);
            }
        }

        super.renderBackground(gui, mouseX, mouseY, partialTick);

        // Outer dark panel
        gui.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        gui.renderOutline(panelX, panelY, panelW, panelH, BORDER_COLOR);
        gui.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 1, DIVIDER_COLOR);
        gui.fill(panelX, panelY + panelH - FOOTER_H, panelX + panelW, panelY + panelH - FOOTER_H + 1, DIVIDER_COLOR);

        // Header title, pack subtitle & gesture hint
        gui.drawString(this.font, this.title, panelX + 12, panelY + 10, 0xFFFFFFFF, false);
        RadioPack pack = RadioManager.get().getActivePack();
        String sub = pack != null ? pack.displayName() : "";
        if (!sub.isEmpty()) {
            gui.drawString(this.font, sub, panelX + panelW - this.font.width(sub) - 12, panelY + 10, ModernWidgets.ACCENT_BLUE, false);
        }
        Component hint = RadioFonts.styled(Component.translatable("gtaradio.stations.hint").getString(), RadioFonts.GTA_SANS);
        gui.pose().pushPose();
        gui.pose().translate(panelX + 12, panelY + 26, 0);
        gui.pose().scale(0.82f, 0.82f, 1.0f);
        gui.drawString(this.font, hint, 0, 0, ModernWidgets.TEXT_MUTED, false);
        gui.pose().popPose();

        // Scissored single-column list (strictly root GUI coordinates)
        gui.enableScissor(listX - 2, listTopY, listX + listW + 2, listBottomY);
        int y = listTopY - Math.round(scrollY);
        int insertionLineY = -1;

        for (int i = 0; i < displayRows.size(); i++) {
            ListEntry entry = displayRows.get(i);
            if (entry.isHeader()) {
                if (y + SECTION_H >= listTopY && y <= listBottomY) {
                    gui.fill(listX, y + 9, listX + listW, y + 10, 0x2AFFFFFF);
                    Component hText = Component.translatable("gtaradio.stations.disabled_header");
                    int hw = this.font.width(hText);
                    gui.fill(listX + 8, y + 2, listX + hw + 18, y + 16, PANEL_BG);
                    gui.drawString(this.font, hText, listX + 13, y + 5, 0xFF8C97A8, false);
                }
                y += SECTION_H;
                continue;
            }

            if (dragMode == DragMode.VERTICAL_REORDER && !entry.disabled() && entry.activeIndex() == dropTargetActiveIndex) {
                insertionLineY = y - 1;
            }

            if (y + ROW_H >= listTopY && y <= listBottomY) {
                RadioStation st = entry.station();
                boolean isBeingSwiped = dragMode == DragMode.HORIZONTAL_SWIPE && draggedStation != null && draggedStation.id().equals(st.id());
                boolean isBeingDragged = dragMode == DragMode.VERTICAL_REORDER && draggedStation != null && draggedStation.id().equals(st.id());

                float slideX = isBeingSwiped ? swipeOffsetX : animOffsetX.getOrDefault(st.id(), 0.0f);

                // Reveal colored swipe action strip behind the card when sliding sideways
                if (Math.abs(slideX) > 2.0f && st.type() != RadioStation.StationType.OFF) {
                    float progress = Math.min(1.0f, Math.abs(slideX) / SWIPE_THRESHOLD);
                    int stripColor = entry.disabled()
                            ? lerpAlpha(0xFF2EA043, 0.35f + 0.65f * progress)
                            : lerpAlpha(0xFFB84C4C, 0.35f + 0.65f * progress);
                    gui.fill(listX, y, listX + listW, y + ROW_H, stripColor);
                    String actionLabel = entry.disabled()
                            ? Component.translatable("gtaradio.config.on").getString()
                            : Component.translatable("gtaradio.config.off").getString();
                    int ax = slideX < 0 ? (listX + listW - this.font.width(actionLabel) - 10) : (listX + 10);
                    gui.drawString(this.font, actionLabel, ax, y + 8, 0xFFFFFFFF, false);
                }

                if (isBeingDragged) {
                    gui.fill(listX, y, listX + listW, y + ROW_H, 0x55161B24);
                    gui.renderOutline(listX, y, listW, ROW_H, 0x664E8DD8);
                } else {
                    drawStationRow(gui, entry, Math.round(listX + slideX), y, listW, mouseX, mouseY, false);
                }
            }
            y += ROW_H + ROW_GAP;
        }

        // Insertion bar at bottom of active list if dragging below last active station
        if (dragMode == DragMode.VERTICAL_REORDER && insertionLineY < 0) {
            int ay = listTopY - Math.round(scrollY);
            for (ListEntry e : displayRows) {
                if (e.isHeader() || e.disabled()) break;
                ay += ROW_H + ROW_GAP;
            }
            insertionLineY = ay - 1;
        }
        if (insertionLineY >= listTopY && insertionLineY <= listBottomY) {
            gui.fill(listX, insertionLineY, listX + listW, insertionLineY + 2, ModernWidgets.ACCENT_BLUE);
            gui.fill(listX - 1, insertionLineY - 2, listX + 3, insertionLineY + 4, ModernWidgets.ACCENT_BLUE);
        }

        // Floating card following pointer during vertical reorder
        if (dragMode == DragMode.VERTICAL_REORDER && draggedStation != null) {
            int fy = Math.max(listTopY, Math.min(listBottomY - ROW_H, (int) Math.round(pointerY - ROW_H / 2.0)));
            gui.fill(listX + 2, fy + 2, listX + listW + 2, fy + ROW_H + 2, 0x88000000);
            drawStationRow(gui, new ListEntry(draggedStation, false, false, draggedActiveIndex), listX, fy, listW, mouseX, mouseY, true);
        }
        gui.disableScissor();

        // Scrollbar
        if (maxScrollY > 0.5f) {
            int viewH = listBottomY - listTopY;
            int barX = panelX + panelW - 10;
            int thumbH = Math.max(18, Math.round((float) viewH * viewH / (viewH + maxScrollY)));
            int thumbY = listTopY + Math.round((scrollY / maxScrollY) * (viewH - thumbH));
            gui.fill(barX, listTopY, barX + 3, listBottomY, 0x26FFFFFF);
            gui.fill(barX, thumbY, barX + 3, thumbY + thumbH, 0xCC4E8DD8);
        }

        // Footer buttons
        super.render(gui, mouseX, mouseY, partialTick);
    }

    private void drawStationRow(GuiGraphics gui, ListEntry entry, int x, int y, int w,
                                int mouseX, int mouseY, boolean floating) {
        RadioStation st = entry.station();
        boolean isOff = st.type() == RadioStation.StationType.OFF;
        boolean disabled = entry.disabled();
        boolean hovered = !floating && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + ROW_H;

        int fill = floating ? 0xFF1E2838
                : disabled ? (hovered ? 0xFF141820 : 0xFF0E1117)
                : (hovered ? ModernWidgets.FILL_HOVER : ModernWidgets.FILL_DEFAULT);
        int border = floating ? ModernWidgets.ACCENT_BLUE
                : disabled ? 0xFF1F2530
                : (hovered ? ModernWidgets.BORDER_HOVER : ModernWidgets.BORDER_DEFAULT);

        gui.fill(x, y, x + w, y + ROW_H, fill);
        gui.renderOutline(x, y, w, ROW_H, border);

        // Brief card flash tint after swipe/toggle/reorder
        float flash = animFlash.getOrDefault(st.id(), 0.0f);
        if (flash > 0.01f) {
            int col = animFlashColor.getOrDefault(st.id(), ModernWidgets.ACCENT_BLUE);
            gui.fill(x + 1, y + 1, x + w - 1, y + ROW_H - 1, lerpAlpha(col, flash * 0.35f));
        }

        // Left grip handle (locked star for Radio Off)
        if (isOff) {
            gui.drawString(this.font, "★", x + 7, y + 8, ModernWidgets.ACCENT_BLUE, false);
        } else {
            int gripColor = disabled ? 0xFF424B59 : 0xFF7B8799;
            gui.drawString(this.font, "≡", x + 7, y + 8, gripColor, false);
        }

        // 14x14 logo thumbnail (vector icons for utility badges, dimmed when disabled)
        int textX = x + 20;
        if (st.type() == RadioStation.StationType.SETTINGS) {
            int iconColor = disabled ? 0x886B7482 : ModernWidgets.TEXT_PRIMARY;
            VectorGuiUtils.drawGearIcon(gui, textX + 7.0f, y + 12.0f, 6.0f, iconColor);
            textX += 19;
        } else if (st.type() == RadioStation.StationType.GAME_SELECTOR) {
            int iconColor = disabled ? 0x886B7482 : ModernWidgets.TEXT_PRIMARY;
            VectorGuiUtils.drawGameGridIcon(gui, textX + 7.0f, y + 12.0f, 6.0f, iconColor);
            textX += 19;
        } else if (!isOff) {
            RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource());
            if (icon != null) {
                float maxBox = 14.0f;
                float iscale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
                int dw = Math.max(1, Math.round(icon.width() * iscale));
                int dh = Math.max(1, Math.round(icon.height() * iscale));
                gui.flush();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                if (disabled) {
                    RenderSystem.setShaderColor(0.55f, 0.55f, 0.55f, 0.55f);
                }
                try {
                    gui.blit(icon.location(), textX + (14 - dw) / 2, y + 5 + (14 - dh) / 2, 0, 0, dw, dh, dw, dh);
                } finally {
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                    RenderSystem.disableBlend();
                }
                textX += 19;
            }
        }

        // Station name
        int pillW = isOff ? 0 : 40;
        int maxLabelW = Math.max(30, (x + w - pillW - 14) - textX);
        String prefix = (!disabled && !isOff) ? (entry.activeIndex() + ". ") : "";
        String name = ModernWidgets.ellipsize(this.font, prefix + RadioHudOverlay.displayStationName(st), maxLabelW);
        int textColor = isOff ? ModernWidgets.ACCENT_BLUE : (disabled ? 0xFF6B7482 : ModernWidgets.TEXT_PRIMARY);
        gui.drawString(this.font, name, textX, y + 8, textColor, false);

        // Compact clickable ON/OFF pill on right edge (instant alternative to swipe)
        if (!isOff) {
            int px1 = x + w - 46;
            int px2 = x + w - 6;
            int py1 = y + 5;
            int py2 = y + ROW_H - 5;
            int pBg = disabled ? ModernWidgets.PILL_OFF_BG : ModernWidgets.PILL_ON_BG;
            int pTxt = disabled ? ModernWidgets.PILL_OFF_TEXT : ModernWidgets.PILL_ON_TEXT;
            Component pLabel = Component.translatable(disabled ? "gtaradio.config.off" : "gtaradio.config.on");
            gui.fill(px1, py1, px2, py2, pBg);
            gui.drawString(this.font, pLabel, px1 + ((px2 - px1) - this.font.width(pLabel)) / 2, py1 + 3, pTxt, false);
        }
    }

    private static int lerpAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        // Rendered once inside render()
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
