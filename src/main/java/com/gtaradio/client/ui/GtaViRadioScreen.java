package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.GtaRadioClient;
import com.gtaradio.client.KeyBindings;
import com.gtaradio.client.MovementInputHelper;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GTA VI top-anchored horizontal radio carousel matching the validated HTML/CSS preview.
 * - Does NOT capture WASD/Space so driving/walking continues seamlessly while open.
 * - Left rail: SETTINGS / RADIO / MY RADIO shortcuts + center pill (▲▼) & Up/Down arrows cycle games when unlocked.
 * - Smooth vector rounded keycaps, progress bar, and chevron arrows via VectorGuiUtils.
 * - OFF toggle keeps the current tile and dims all tiles with "OFF" and zero layout shift.
 */
public class GtaViRadioScreen extends Screen {
    private static final float BASE_DESIGN_WIDTH = 480.0f;

    private final boolean openedByHold;
    private final List<RadioStation> carouselStations = new ArrayList<>();
    private int selectedIndex = 0;
    private float visualKnobIndex = 0.0f;
    private boolean radioIsOff = false;
    private boolean confirmed = false;

    public GtaViRadioScreen(boolean openedByHold) {
        super(Component.translatable("gtaradio.gtavi.title"));
        this.openedByHold = openedByHold;

        RadioStation active = RadioManager.get().getActiveStation();
        this.radioIsOff = (active == null || active.type() == RadioStation.StationType.OFF);

        String activeId = active != null ? active.id() : null;
        for (RadioStation st : RadioManager.get().getStations()) {
            if (st.type() != RadioStation.StationType.OFF && !st.isUtility()) {
                if (activeId != null && st.id().equalsIgnoreCase(activeId)) {
                    this.selectedIndex = carouselStations.size();
                }
                carouselStations.add(st);
            }
        }
        this.visualKnobIndex = this.selectedIndex;
        RadioSoundManager.playOpen();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (openedByHold && !KeyBindings.isPhysicallyDown(KeyBindings.OPEN_WHEEL)) {
            confirmAndClose();
        }
    }

    @Override
    public void removed() {
        super.removed();
        MovementInputHelper.onWheelClosed();
        GtaRadioClient.suppressReopenUntilKeyRelease();
    }

    private void confirmAndClose() {
        if (confirmed) return;
        confirmed = true;
        RadioManager mgr = RadioManager.get();
        if (!carouselStations.isEmpty()) {
            if (radioIsOff) {
                mgr.turnOff();
                RadioSoundManager.playClose();
            } else {
                RadioStation chosen = carouselStations.get(selectedIndex);
                int managerIdx = findManagerIndex(chosen.id());
                boolean needsStart = !mgr.getAudioEngine().isPlayingOrConnecting();
                if (managerIdx >= 0 && (managerIdx != mgr.getActiveStationIndex() || needsStart)) {
                    RadioSoundManager.playSelect();
                    mgr.selectStation(managerIdx);
                } else {
                    RadioSoundManager.playClose();
                }
            }
        }
        this.onClose();
    }

    private int findManagerIndex(String stationId) {
        List<RadioStation> all = RadioManager.get().getStations();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equalsIgnoreCase(stationId)) {
                return i;
            }
        }
        return -1;
    }

    private void shift(int delta) {
        if (carouselStations.isEmpty()) return;
        int n = carouselStations.size();
        int next = ((selectedIndex + delta) % n + n) % n;
        if (next != selectedIndex) {
            selectedIndex = next;
            RadioSoundManager.playHover();
        }
    }

    private void switchGame(int delta) {
        if (RadioManager.get().isServerLocked()) {
            return;
        }
        if (RadioManager.get().cycleGame(delta)) {
            RadioSoundManager.playSelect();
            if (this.minecraft != null) {
                this.minecraft.setScreen(RadioManager.get().createWheelScreen(openedByHold));
            }
        }
    }

    private void toggleOff() {
        radioIsOff = !radioIsOff;
        if (radioIsOff) {
            RadioManager.get().turnOff();
            RadioSoundManager.playClose();
        } else if (!carouselStations.isEmpty()) {
            RadioStation st = carouselStations.get(selectedIndex);
            int idx = findManagerIndex(st.id());
            if (idx >= 0) {
                RadioManager.get().selectStation(idx);
            }
            RadioSoundManager.playSelect();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            shift(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            RadioSoundManager.playClose();
            this.onClose();
            return true;
        }
        // Intentionally do NOT intercept WASD/Q/E/Space so driving/walking continues while open!
        if (keyCode == GLFW.GLFW_KEY_LEFT || KeyBindings.PREV_STATION.matches(keyCode, scanCode)) {
            shift(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || KeyBindings.NEXT_STATION.matches(keyCode, scanCode)) {
            shift(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            switchGame(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            switchGame(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_X || KeyBindings.TOGGLE_MUTE.matches(keyCode, scanCode)) {
            toggleOff();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_EQUAL || keyCode == GLFW.GLFW_KEY_KP_ADD
                || KeyBindings.VOLUME_UP.matches(keyCode, scanCode)) {
            RadioManager.get().adjustVolume(0.05f);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT
                || KeyBindings.VOLUME_DOWN.matches(keyCode, scanCode)) {
            RadioManager.get().adjustVolume(-0.05f);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private float computeUiScale() {
        float fit = Math.min(1.0f, Math.max(0.55f, (this.width - 16.0f) / BASE_DESIGN_WIDTH));
        float userMul = RadioConfig.getSettings().gtaviCarouselScale;
        float combined = fit * userMul;
        float maxFit = Math.max(0.50f, (this.width - 12.0f) / BASE_DESIGN_WIDTH);
        return Math.max(0.42f, Math.min(Math.min(1.35f, maxFit), combined));
    }

    private double[] toLocal(double mx, double my) {
        float scale = computeUiScale();
        float cx = this.width / 2.0f;
        float topY = 16.0f;
        return new double[]{(mx - cx) / scale, (my - topY) / scale};
    }

    private static final int RAIL_HIT_NONE = 0;
    private static final int RAIL_HIT_SETTINGS = 1;
    private static final int RAIL_HIT_RADIO = 2;
    private static final int RAIL_HIT_MY_RADIO = 3;

    private int hitTestRail(double lx, double ly, int rightEdgeX, int cy) {
        int railX = rightEdgeX - 8;
        int halfH = 21;
        if (lx < railX - 96 || lx > railX + 8) {
            return RAIL_HIT_NONE;
        }
        if (ly >= cy - halfH - 12 && ly < cy - 11) {
            return RAIL_HIT_SETTINGS;
        }
        if (ly >= cy - 11 && ly <= cy + 11) {
            return RAIL_HIT_RADIO;
        }
        if (ly > cy + 11 && ly <= cy + halfH + 12) {
            return RAIL_HIT_MY_RADIO;
        }
        return RAIL_HIT_NONE;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            double[] p = toLocal(mouseX, mouseY);
            double lx = p[0];
            double ly = p[1];
            int centerSize = 58;
            int sideSize = 50;
            int gap = 6;
            int cy = centerSize / 2;
            int rowHalfW = (centerSize / 2) + gap + sideSize + gap + sideSize;

            // Left rail shortcuts: SETTINGS / RADIO (Game Selector) / MY RADIO
            int railHit = hitTestRail(lx, ly, -rowHalfW - 20, cy);
            if (railHit == RAIL_HIT_SETTINGS) {
                RadioSoundManager.playSelect();
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new GtaRadioConfigScreen(null));
                }
                return true;
            }
            if (railHit == RAIL_HIT_RADIO) {
                if (!RadioManager.get().isServerLocked()) {
                    RadioSoundManager.playSelect();
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new GameSelectorScreen(null));
                    }
                }
                return true;
            }
            if (railHit == RAIL_HIT_MY_RADIO) {
                RadioSoundManager.playSelect();
                if (this.minecraft != null) {
                    this.minecraft.setScreen(new CustomRadioStudioScreen(null));
                }
                return true;
            }
            // Right TURN OFF / TURN ON button
            if (lx >= rowHalfW + 18 && lx <= rowHalfW + 108 && ly >= cy - 16 && ly <= cy + 16) {
                toggleOff();
                return true;
            }
            // Left / right chevrons
            if (lx >= -rowHalfW - 20 && lx <= -rowHalfW && ly >= cy - 16 && ly <= cy + 16) {
                shift(-1);
                return true;
            }
            if (lx >= rowHalfW && lx <= rowHalfW + 20 && ly >= cy - 16 && ly <= cy + 16) {
                shift(1);
                return true;
            }
            // 5 station tiles
            for (int off = -2; off <= 2; off++) {
                int size = off == 0 ? centerSize : sideSize;
                int cardCx = tileCenterX(0, off, centerSize, sideSize, gap);
                int half = size / 2;
                if (lx >= cardCx - half && lx <= cardCx + half && ly >= cy - half && ly <= cy + half) {
                    if (off == 0) {
                        confirmAndClose();
                    } else {
                        shift(off);
                    }
                    return true;
                }
            }
            confirmAndClose();
            return true;
        }
        if (button == 1) {
            MovementInputHelper.onWheelRightClickPressed();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 1) {
            MovementInputHelper.onWheelRightClickReleased();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int tileCenterX(int cx, int offset, int centerSize, int sideSize, int gap) {
        if (offset == 0) return cx;
        int step = (centerSize / 2) + gap + (sideSize / 2);
        return offset > 0
                ? cx + step + (offset - 1) * (sideSize + gap)
                : cx - step + (offset + 1) * (sideSize + gap);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        boolean hasBlur = RadioConfig.getSettings().blurBackground && mc.options.getMenuBackgroundBlurriness() > 0;
        if (hasBlur) {
            this.renderBlurredBackground(partialTick);
            gui.fill(0, 0, this.width, this.height, 0x330A0C10);
        } else {
            gui.fill(0, 0, this.width, this.height, 0x660A0C10);
        }

        if (carouselStations.isEmpty()) {
            String empty = Component.translatable("gtaradio.gtavi.empty").getString();
            gui.drawCenteredString(this.font, empty, this.width / 2, 48, 0xFFFFFFFF);
            return;
        }

        // Smooth interpolation for progress knob
        visualKnobIndex += (selectedIndex - visualKnobIndex) * 0.25f;

        boolean mcStyle = RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(RadioManager.get().getEffectiveUiStyle());
        float scale = computeUiScale();
        double[] localMouse = toLocal(mouseX, mouseY);
        int centerSize = 58;
        int sideSize = 50;
        int gap = 6;
        int cy = centerSize / 2;
        int rowHalfW = (centerSize / 2) + gap + sideSize + gap + sideSize;
        int count = carouselStations.size();

        gui.pose().pushPose();
        gui.pose().translate(this.width / 2.0f, 16.0f, 0);
        gui.pose().scale(scale, scale, 1.0f);

        // 1. 5 square cards anchored at top of screen
        for (int offset = -2; offset <= 2; offset++) {
            int idx = ((selectedIndex + offset) % count + count) % count;
            RadioStation st = carouselStations.get(idx);
            boolean isCenter = (offset == 0);
            int size = isCenter ? centerSize : sideSize;
            float baseAlpha = Math.abs(offset) == 2 ? 0.78f : (isCenter ? 1.0f : 0.88f);
            drawTile(gui, st, tileCenterX(0, offset, centerSize, sideSize, gap), cy, size, isCenter, baseAlpha, mcStyle);
        }

        // 2. Left symmetrical block: SETTINGS / RADIO / MY RADIO + interactive rail
        drawLeftRail(gui, -rowHalfW - 20, cy, mcStyle, localMouse[0], localMouse[1]);

        // 3. Double-stroked chevron arrows (< and >)
        drawChevron(gui, -rowHalfW - 10, cy, true);
        drawChevron(gui, rowHalfW + 10, cy, false);

        // 4. Right symmetrical block: [X] TURN OFF / TURN ON
        drawRightTurnOff(gui, rowHalfW + 20, cy, mcStyle);

        // 5. Smooth rounded horizontal progress bar (thumb height EXACTLY equals track height)
        int barW = 132;
        int barH = mcStyle ? 5 : 4;
        int barY = cy + centerSize / 2 + 10;
        int barLeft = -barW / 2;

        drawArrowOrKeycap(gui, KeyBindings.PREV_STATION, true, barLeft - 14, barY + barH / 2.0f, mcStyle, 16, 12);
        drawArrowOrKeycap(gui, KeyBindings.NEXT_STATION, false, barLeft + barW + 14, barY + barH / 2.0f, mcStyle, 16, 12);

        float frac = count > 1 ? Math.max(0.0f, Math.min(1.0f, visualKnobIndex / (count - 1))) : 0.5f;
        int knobW = 10;
        float knobX = barLeft + frac * (barW - knobW);

        if (mcStyle) {
            int ikx = Math.round(knobX);
            gui.fill(barLeft - 1, barY - 1, barLeft + barW + 1, barY + barH + 1, 0xFF000000);
            gui.fill(barLeft, barY, barLeft + barW, barY + barH, 0xFF2B2B2B);
            gui.fill(ikx, barY, ikx + knobW, barY + barH, 0xFFFFFFFF);
            gui.fill(ikx + 1, barY + 1, ikx + knobW - 1, barY + barH - 1, 0xFFA0A0A0);
        } else {
            VectorGuiUtils.drawRoundedRectBordered(gui, barLeft - 0.5f, barY - 0.5f, barW + 1.0f, barH + 1.0f, 2.3f, 0x58FFFFFF, 0x66000000, 0.5f);
            VectorGuiUtils.drawRoundedRect(gui, knobX, barY, knobW, barH, 2.0f, 0xFFFFFFFF);
        }

        // 6. Uppercase station name + song title + artist (or OFF when radioIsOff)
        RadioStation selected = carouselStations.get(selectedIndex);
        drawStationMeta(gui, selected, 0, barY + barH + 9, mcStyle);

        gui.pose().popPose();
    }

    private void drawLeftRail(GuiGraphics gui, int rightEdgeX, int cy, boolean mcStyle, double localMouseX, double localMouseY) {
        int railX = rightEdgeX - 8;
        int halfH = 21;
        boolean serverLocked = RadioManager.get().isServerLocked();
        int hovered = hitTestRail(localMouseX, localMouseY, rightEdgeX, cy);
        boolean hoverSettings = (hovered == RAIL_HIT_SETTINGS);
        boolean hoverRadio = (hovered == RAIL_HIT_RADIO) && !serverLocked;
        boolean hoverMyRadio = (hovered == RAIL_HIT_MY_RADIO);

        if (mcStyle) {
            gui.fill(railX, cy - halfH, railX + 2, cy + halfH, 0xFF000000);
            gui.fill(railX - 1, cy - halfH, railX + 1, cy + halfH, 0xFF8B8B8B);
            gui.fill(railX - 3, cy - halfH - 3, railX + 3, cy - halfH + 3, hoverSettings ? 0xFF4E8DD8 : 0xFF000000);
            gui.fill(railX - 2, cy - halfH - 2, railX + 2, cy - halfH + 2, hoverSettings ? 0xFFFFFFFF : 0xFFC6C6C6);
            gui.fill(railX - 3, cy + halfH - 3, railX + 3, cy + halfH + 3, hoverMyRadio ? 0xFF4E8DD8 : 0xFF000000);
            gui.fill(railX - 2, cy + halfH - 2, railX + 2, cy + halfH + 2, hoverMyRadio ? 0xFFFFFFFF : 0xFFC6C6C6);
        } else {
            gui.fill(railX - 1, cy - halfH, railX + 1, cy + halfH, 0xB8FFFFFF);
            if (hoverSettings) {
                VectorGuiUtils.drawFilledCircle(gui, railX, cy - halfH, 5.2f, 16, 0x664E8DD8);
            }
            VectorGuiUtils.drawFilledCircle(gui, railX, cy - halfH, 3.6f, 16, hoverSettings ? 0xFF4E8DD8 : 0xFF000000);
            VectorGuiUtils.drawFilledCircle(gui, railX, cy - halfH, 2.7f, 16, 0xFFFFFFFF);
            if (hoverMyRadio) {
                VectorGuiUtils.drawFilledCircle(gui, railX, cy + halfH, 5.2f, 16, 0x664E8DD8);
            }
            VectorGuiUtils.drawFilledCircle(gui, railX, cy + halfH, 3.6f, 16, hoverMyRadio ? 0xFF4E8DD8 : 0xFF000000);
            VectorGuiUtils.drawFilledCircle(gui, railX, cy + halfH, 2.7f, 16, 0xFFFFFFFF);
        }

        // Center rail pill with crisp vector ▲/▼ triangles (zero Unicode tofu!)
        drawCenterRailPill(gui, railX, cy, mcStyle, hoverRadio, serverLocked);

        int labelRightX = railX - 11;
        String settings = Component.translatableWithFallback("gtaradio.gtavi.settings", "SETTINGS").getString();
        String radio = Component.translatableWithFallback("gtaradio.gtavi.radio", "RADIO").getString();
        String myRadio = Component.translatableWithFallback("gtaradio.gtavi.my_radio", "MY RADIO").getString();

        drawRailLabelRight(gui, settings, labelRightX, cy - halfH - 4, mcStyle, hoverSettings, false);
        drawRailLabelRight(gui, radio, labelRightX, cy - 4, mcStyle, hoverRadio, serverLocked);
        drawRailLabelRight(gui, myRadio, labelRightX, cy + halfH - 4, mcStyle, hoverMyRadio, false);
    }

    private void drawCenterRailPill(GuiGraphics gui, float cx, float cy, boolean mcStyle, boolean hovered, boolean locked) {
        if (mcStyle) {
            int x1 = Math.round(cx) - 7;
            int y1 = Math.round(cy) - 9;
            int x2 = x1 + 14;
            int y2 = y1 + 18;
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, hovered ? 0xFF4E8DD8 : 0xFF000000);
            gui.fill(x1, y1, x2, y2, hovered ? 0xFFE2E8F0 : (locked ? 0xFF9E9E9E : 0xFFC6C6C6));
            gui.fill(x1, y1, x2, y1 + 1, 0xFFFFFFFF);
            gui.fill(x1, y1, x1 + 1, y2, 0xFFFFFFFF);
            gui.fill(x1, y2 - 1, x2, y2, 0xFF555555);
            gui.fill(x2 - 1, y1, x2, y2, 0xFF555555);
            VectorGuiUtils.drawUpDownArrows(gui, cx, cy, 3.2f, locked ? 0xFF555A60 : 0xFF0E1115);
            return;
        }

        float w = 14.0f;
        float h = 19.0f;
        gui.pose().pushPose();
        if (hovered) {
            gui.pose().translate(cx, cy, 0);
            gui.pose().scale(1.06f, 1.06f, 1.0f);
            gui.pose().translate(-cx, -cy, 0);
        }
        float x = cx - w * 0.5f;
        float y = cy - h * 0.5f;
        if (hovered) {
            VectorGuiUtils.drawRoundedRect(gui, x - 1.5f, y - 1.5f, w + 3.0f, h + 3.0f, 5.4f, 0x554E8DD8);
        }
        VectorGuiUtils.drawRoundedRect(gui, x, y + 1.0f, w, h, 4.2f, 0x55000000);
        int fillCol = locked ? 0xFFB8C0C8 : 0xFFFFFFFF;
        int borderCol = hovered ? 0xFF4E8DD8 : 0xFF000000;
        VectorGuiUtils.drawRoundedRectBordered(gui, x, y, w, h, 4.2f, fillCol, borderCol, 1.2f);
        VectorGuiUtils.drawUpDownArrows(gui, cx, cy, 3.6f, locked ? 0xFF555A60 : 0xFF0E1115);
        gui.pose().popPose();
    }

    private void drawRailLabelRight(GuiGraphics gui, String text, int rightX, int y, boolean mcStyle,
                                    boolean hovered, boolean dimmed) {
        int color = dimmed ? 0xFF9AA3AD : (hovered ? 0xFF7EB8FF : 0xFFFFFFFF);
        if (mcStyle) {
            gui.drawString(this.font, text, rightX - this.font.width(text), y, color, true);
        } else {
            Component comp = RadioFonts.styled(text, RadioFonts.GTA_CONDENSED);
            float scale = hovered ? 0.90f : 0.85f;
            int w = this.font.width(comp);
            gui.pose().pushPose();
            gui.pose().translate(rightX, hovered ? y - 0.3f : y, 0);
            gui.pose().scale(scale, scale, 1.0f);
            RadioFonts.drawOutlinedSmooth(gui, this.font, comp, -w, 0.0f, color, 255);
            gui.pose().popPose();
        }
    }

    private void drawRightTurnOff(GuiGraphics gui, int startX, int cy, boolean mcStyle) {
        String offKey = keyLabel(KeyBindings.TOGGLE_MUTE, "X");
        drawKeycap(gui, offKey, startX + 8, cy, mcStyle, 16, 13);

        String label = Component.translatable(radioIsOff ? "gtaradio.gtavi.turn_on" : "gtaradio.gtavi.turn_off").getString();
        int textX = startX + 21;
        if (mcStyle) {
            gui.drawString(this.font, label, textX, cy - 4, 0xFFFFFFFF, true);
        } else {
            Component comp = RadioFonts.styled(label, RadioFonts.GTA_CONDENSED);
            gui.pose().pushPose();
            gui.pose().translate(textX, cy - 4, 0);
            gui.pose().scale(0.85f, 0.85f, 1.0f);
            RadioFonts.drawOutlinedSmooth(gui, this.font, comp, 0.0f, 0.0f, 0xFFFFFFFF, 255);
            gui.pose().popPose();
        }
    }

    private void drawArrowOrKeycap(GuiGraphics gui, KeyMapping mapping, boolean left,
                                   float cx, float cy, boolean mcStyle, float minW, float h) {
        String fallback = left ? "←" : "→";
        String label = keyLabel(mapping, fallback);
        if (fallback.equals(label) || "←".equals(label) || "→".equals(label)) {
            drawKeycapBackground(gui, cx, cy, minW, h, mcStyle, 3.8f);
            VectorGuiUtils.drawLeftRightArrow(gui, cx, cy, 3.0f, left, 0xFF0E1115);
        } else {
            drawKeycap(gui, label, cx, cy, mcStyle, Math.round(minW), Math.round(h));
        }
    }

    private void drawKeycapBackground(GuiGraphics gui, float cx, float cy, float w, float h,
                                      boolean mcStyle, float radius) {
        float x1 = cx - w * 0.5f;
        float y1 = cy - h * 0.5f;
        if (mcStyle) {
            int ix1 = Math.round(x1);
            int iy1 = Math.round(y1);
            int ix2 = Math.round(x1 + w);
            int iy2 = Math.round(y1 + h);
            gui.fill(ix1 - 1, iy1 - 1, ix2 + 1, iy2 + 1, 0xFF000000);
            gui.fill(ix1, iy1, ix2, iy2, 0xFFC6C6C6);
            gui.fill(ix1, iy1, ix2, iy1 + 1, 0xFFFFFFFF);
            gui.fill(ix1, iy1, ix1 + 1, iy2, 0xFFFFFFFF);
            gui.fill(ix1, iy2 - 1, ix2, iy2, 0xFF555555);
            gui.fill(ix2 - 1, iy1, ix2, iy2, 0xFF555555);
        } else {
            VectorGuiUtils.drawRoundedRect(gui, x1, y1 + 1.0f, w, h, radius, 0x55000000);
            VectorGuiUtils.drawRoundedRectBordered(gui, x1, y1, w, h, radius, 0xFFFFFFFF, 0xFF000000, 1.2f);
        }
    }

    private void drawKeycap(GuiGraphics gui, String label, float cx, float cy, boolean mcStyle, int minW, int h) {
        Component comp = mcStyle ? Component.literal(label) : RadioFonts.styled(label, RadioFonts.GTA_CONDENSED);
        int textW = this.font.width(comp);
        float fontScale = mcStyle ? 0.72f : 0.78f;
        float w = Math.max(minW, Math.round(textW * fontScale) + 6);

        drawKeycapBackground(gui, cx, cy, w, h, mcStyle, 3.8f);

        gui.pose().pushPose();
        gui.pose().translate(cx, cy, 0);
        gui.pose().scale(fontScale, fontScale, 1.0f);
        gui.drawString(this.font, comp, -textW / 2, -this.font.lineHeight / 2 + 1, 0xFF0E1115, false);
        gui.pose().popPose();
    }

    private void drawStationMeta(GuiGraphics gui, RadioStation selected, int cx, int y, boolean mcStyle) {
        String name = RadioHudOverlay.displayStationName(selected).toUpperCase(Locale.ROOT);
        String line2 = "";
        String line3 = "";

        if (radioIsOff) {
            line2 = Component.translatable("gtaradio.gtavi.off_label").getString();
        } else {
            RadioStation active = RadioManager.get().getActiveStation();
            if (active != null && active.id().equalsIgnoreCase(selected.id())) {
                RadioAudioEngine engine = RadioManager.get().getAudioEngine();
                String raw = engine.getCurrentTitle();
                if (raw != null && !raw.isBlank()) {
                    int sep = raw.indexOf(" - ");
                    if (sep < 0) sep = raw.indexOf(" – ");
                    if (sep > 0) {
                        line2 = raw.substring(sep + 3).trim().toUpperCase(Locale.ROOT);
                        line3 = raw.substring(0, sep).trim().toUpperCase(Locale.ROOT);
                    } else {
                        line2 = raw.toUpperCase(Locale.ROOT);
                    }
                }
            }
        }

        if (mcStyle) {
            gui.drawCenteredString(this.font, name, cx, y, 0xFFFFFFFF);
            if (!line2.isEmpty()) gui.drawCenteredString(this.font, line2, cx, y + 12, 0xFFEAF0F6);
            if (!line3.isEmpty()) gui.drawCenteredString(this.font, line3, cx, y + 22, 0xFFC8D4E3);
        } else {
            drawCondensedOutlinedCentered(gui, name, cx, y, 1.12f, 0xFFFFFFFF);
            if (!line2.isEmpty()) drawCondensedOutlinedCentered(gui, line2, cx, y + 14, 0.92f, 0xFFFFFFFF);
            if (!line3.isEmpty()) drawCondensedOutlinedCentered(gui, line3, cx, y + 25, 0.92f, 0xFFF0F4F8);
        }
    }

    private void drawCondensedOutlinedCentered(GuiGraphics gui, String text, float cx, float y,
                                               float scale, int color) {
        Component comp = RadioFonts.styled(text, RadioFonts.GTA_CONDENSED);
        gui.pose().pushPose();
        gui.pose().translate(cx, y, 0);
        gui.pose().scale(scale, scale, 1.0f);
        RadioFonts.drawOutlinedSmooth(gui, this.font, comp, -this.font.width(comp) / 2.0f, 0.0f, color, 255);
        gui.pose().popPose();
    }

    private void drawTile(GuiGraphics gui, RadioStation st, int cx, int cy, int size,
                          boolean selected, float baseAlpha, boolean mcStyle) {
        int half = size / 2;
        int x = cx - half;
        int y = cy - half;

        if (mcStyle) {
            if (selected) {
                gui.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xFF000000);
                gui.fill(x - 2, y - 2, x + size + 2, y + size + 2, radioIsOff ? 0xD8FFFFFF : 0xFFFFFFFF);
            } else {
                gui.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xFF3C3C3C);
                gui.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF555555);
            }
            gui.fill(x, y, x + size, y + size, 0xFF1D1D1D);
        } else {
            // Clean GTA-style tile: soft shadow, crisp pure-white border when centered, zero grey MC bevel
            gui.fill(x - 1, y + size, x + size + 2, y + size + 2, 0x55000000);
            if (selected) {
                gui.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0x77000000);
                gui.fill(x - 2, y - 2, x + size + 2, y + size + 2, radioIsOff ? 0xD8FFFFFF : 0xFFFFFFFF);
            } else {
                gui.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0x44000000);
            }
            gui.fill(x, y, x + size, y + size, 0xCC12161C);
        }

        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource());
        if (icon != null) {
            gui.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            try {
                if (radioIsOff) {
                    RenderSystem.setShaderColor(0.45f, 0.45f, 0.45f, 0.90f);
                } else {
                    RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, baseAlpha);
                }
                float scale = Math.min((float) size / Math.max(1, icon.width()), (float) size / Math.max(1, icon.height()));
                int dw = Math.max(1, Math.round(icon.width() * scale));
                int dh = Math.max(1, Math.round(icon.height() * scale));
                gui.blit(icon.location(), cx - dw / 2, cy - dh / 2, 0, 0, dw, dh, dw, dh);
            } finally {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                RenderSystem.disableBlend();
            }
        } else if (st.type() == RadioStation.StationType.SELF_RADIO) {
            int col = radioIsOff ? 0xFF707880 : 0xFFFFFFFF;
            VectorGuiUtils.drawFilledCircle(gui, cx, cy, size * 0.28f, 20, col);
            VectorGuiUtils.drawFilledCircle(gui, cx, cy, size * 0.14f, 16, 0xFF1D2229);
            VectorGuiUtils.drawFilledCircle(gui, cx, cy, size * 0.06f, 12, 0xFF4E8DD8);
        } else {
            int color = radioIsOff ? 0xFF707880 : 0xFFFFFFFF;
            gui.drawCenteredString(this.font, st.shortLabel(), cx, cy - 4, color);
        }
    }

    private void drawChevron(GuiGraphics gui, float cx, float cy, boolean left) {
        float dir = left ? -1.0f : 1.0f;
        float w = 4.2f;
        float h = 5.6f;

        float xTip = cx + dir * w * 0.55f;
        float xTail = cx - dir * w * 0.55f;
        float yTop = cy - h;
        float yBot = cy + h;

        VectorGuiUtils.drawThickLine(gui, xTail, yTop, xTip, cy, 3.6f, 0xFF000000);
        VectorGuiUtils.drawThickLine(gui, xTip, cy, xTail, yBot, 3.6f, 0xFF000000);
        VectorGuiUtils.drawFilledCircle(gui, xTip, cy, 1.8f, 12, 0xFF000000);
        VectorGuiUtils.drawFilledCircle(gui, xTail, yTop, 1.8f, 12, 0xFF000000);
        VectorGuiUtils.drawFilledCircle(gui, xTail, yBot, 1.8f, 12, 0xFF000000);

        VectorGuiUtils.drawThickLine(gui, xTail, yTop, xTip, cy, 1.8f, 0xFFFFFFFF);
        VectorGuiUtils.drawThickLine(gui, xTip, cy, xTail, yBot, 1.8f, 0xFFFFFFFF);
        VectorGuiUtils.drawFilledCircle(gui, xTip, cy, 0.9f, 12, 0xFFFFFFFF);
        VectorGuiUtils.drawFilledCircle(gui, xTail, yTop, 0.9f, 12, 0xFFFFFFFF);
        VectorGuiUtils.drawFilledCircle(gui, xTail, yBot, 0.9f, 12, 0xFFFFFFFF);
    }

    private String keyLabel(KeyMapping mapping, String fallback) {
        if (mapping == null || mapping.isUnbound()) {
            return fallback;
        }
        String raw = mapping.getTranslatedKeyMessage().getString().trim().toUpperCase(Locale.ROOT);
        if (raw.isEmpty() || raw.length() > 5) {
            return fallback;
        }
        // Guard AZERTY punctuation (e.g., M mapped to ',') so keycaps stay clean
        if (raw.length() == 1 && ",.;:'\"`~!@#$%^&*()-_=+[]{}|\\/?<>".indexOf(raw.charAt(0)) >= 0) {
            return fallback;
        }
        return raw;
    }
}
