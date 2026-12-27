package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.KeyBindings;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GTA VI top-anchored horizontal radio carousel matching the validated HTML/CSS preview.
 * - Excludes Radio Off from tiles; toggling OFF keeps the current tile and dims all tiles with "OFF" label.
 * - Flat horizontal progress bar where the white thumb matches the exact bar height.
 * - Symmetrical fixed-width side blocks (VEHICLE / RADIO / ON DEMAND <-> TURN OFF / TURN ON) with zero shift.
 * - Double-stroked chevron arrows (black outer + white inner).
 * - Supports both GTA VI style and Minecraft style (native font, beveled inventory keycaps, square rail dots).
 */
public class GtaViRadioScreen extends Screen {
    private final boolean openedByHold;
    private final List<RadioStation> carouselStations = new ArrayList<>();
    private int selectedIndex = 0;
    private boolean radioIsOff = false;
    private boolean confirmed = false;

    public GtaViRadioScreen(boolean openedByHold) {
        super(Component.literal("GTA VI Radio"));
        this.openedByHold = openedByHold;

        RadioStation active = RadioManager.get().getActiveStation();
        this.radioIsOff = (active == null || active.type() == RadioStation.StationType.OFF);

        String activeId = active != null ? active.id() : null;
        for (RadioStation st : RadioManager.get().getStations()) {
            if (st.type() != RadioStation.StationType.OFF) {
                if (activeId != null && st.id().equalsIgnoreCase(activeId)) {
                    this.selectedIndex = carouselStations.size();
                }
                carouselStations.add(st);
            }
        }
        RadioSoundManager.playOpen();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (openedByHold && !isWheelKeyHeld()) {
            confirmAndClose();
        }
    }

    private boolean isWheelKeyHeld() {
        Minecraft mc = Minecraft.getInstance();
        long window = mc.getWindow().getWindow();
        InputConstants.Key key = KeyBindings.OPEN_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    private void confirmAndClose() {
        if (confirmed) return;
        confirmed = true;
        if (!carouselStations.isEmpty()) {
            if (radioIsOff) {
                RadioManager.get().turnOff();
                RadioSoundManager.playClose();
            } else {
                RadioStation chosen = carouselStations.get(selectedIndex);
                int managerIdx = findManagerIndex(chosen.id());
                if (managerIdx >= 0 && managerIdx != RadioManager.get().getActiveStationIndex()) {
                    RadioSoundManager.playSelect();
                    RadioManager.get().selectStation(managerIdx);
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
        int next = (selectedIndex + delta) % n;
        if (next < 0) next += n;
        if (next != selectedIndex) {
            selectedIndex = next;
            RadioSoundManager.playHover();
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
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_A || keyCode == GLFW.GLFW_KEY_Q
                || matchesKeybind(KeyBindings.PREV_STATION, keyCode)) {
            shift(-1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_D || keyCode == GLFW.GLFW_KEY_E
                || matchesKeybind(KeyBindings.NEXT_STATION, keyCode)) {
            shift(1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_X || keyCode == GLFW.GLFW_KEY_SPACE
                || matchesKeybind(KeyBindings.TOGGLE_MUTE, keyCode)) {
            toggleOff();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private boolean matchesKeybind(KeyMapping mapping, int keyCode) {
        return !mapping.isUnbound()
                && mapping.getKey().getType() == InputConstants.Type.KEYSYM
                && mapping.getKey().getValue() == keyCode;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (clickedTurnOff(mouseX, mouseY)) {
                toggleOff();
                return true;
            }
            if (clickedPrevArrow(mouseX, mouseY)) {
                shift(-1);
                return true;
            }
            if (clickedNextArrow(mouseX, mouseY)) {
                shift(1);
                return true;
            }
            int tileOffset = clickedTileOffset(mouseX, mouseY);
            if (tileOffset != Integer.MIN_VALUE) {
                if (tileOffset == 0) {
                    confirmAndClose();
                } else {
                    shift(tileOffset);
                }
                return true;
            }
            confirmAndClose();
            return true;
        }
        if (button == 1) {
            RadioSoundManager.playClose();
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private record Layout(int cx, int cy, int centerSize, int sideSize, int gap, int rowHalfW, int sideBlockW) {
    }

    private Layout computeLayout() {
        int centerSize = 58;
        int sideSize = 50;
        int gap = 6;
        int topY = 18;
        int cy = topY + centerSize / 2;
        int rowHalfW = (centerSize / 2) + gap + sideSize + gap + sideSize;
        int sideBlockW = 86;
        return new Layout(this.width / 2, cy, centerSize, sideSize, gap, rowHalfW, sideBlockW);
    }

    private boolean clickedPrevArrow(double mx, double my) {
        Layout l = computeLayout();
        int ax = l.cx - l.rowHalfW - 10;
        return mx >= ax - 10 && mx <= ax + 10 && my >= l.cy - 14 && my <= l.cy + 14;
    }

    private boolean clickedNextArrow(double mx, double my) {
        Layout l = computeLayout();
        int ax = l.cx + l.rowHalfW + 10;
        return mx >= ax - 10 && mx <= ax + 10 && my >= l.cy - 14 && my <= l.cy + 14;
    }

    private boolean clickedTurnOff(double mx, double my) {
        Layout l = computeLayout();
        int startX = l.cx + l.rowHalfW + 20;
        return mx >= startX - 4 && mx <= startX + l.sideBlockW && my >= l.cy - 14 && my <= l.cy + 14;
    }

    private int clickedTileOffset(double mx, double my) {
        Layout l = computeLayout();
        for (int off = -2; off <= 2; off++) {
            int size = off == 0 ? l.centerSize : l.sideSize;
            int cardCx = tileCenterX(l, off);
            int half = size / 2;
            if (mx >= cardCx - half && mx <= cardCx + half && my >= l.cy - half && my <= l.cy + half) {
                return off;
            }
        }
        return Integer.MIN_VALUE;
    }

    private int tileCenterX(Layout l, int offset) {
        if (offset == 0) return l.cx;
        int step = (l.centerSize / 2) + l.gap + (l.sideSize / 2);
        return offset > 0
                ? l.cx + step + (offset - 1) * (l.sideSize + l.gap)
                : l.cx - step + (offset + 1) * (l.sideSize + l.gap);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        if (RadioConfig.getSettings().blurBackground) {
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

        boolean mcStyle = RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(RadioConfig.getSettings().uiStyle);
        Layout l = computeLayout();
        int count = carouselStations.size();

        // 1. 5 square cards anchored at top of screen
        for (int offset = -2; offset <= 2; offset++) {
            int idx = ((selectedIndex + offset) % count + count) % count;
            RadioStation st = carouselStations.get(idx);
            boolean isCenter = (offset == 0);
            int size = isCenter ? l.centerSize : l.sideSize;
            float baseAlpha = Math.abs(offset) == 2 ? 0.78f : (isCenter ? 1.0f : 0.88f);
            drawTile(gui, st, tileCenterX(l, offset), l.cy, size, isCenter, baseAlpha, mcStyle);
        }

        // 2. Left symmetrical block: VEHICLE / RADIO / ON DEMAND + vertical rail with ▲▼ button
        drawLeftRail(gui, l.cx - l.rowHalfW - 20, l.cy, mcStyle);

        // 3. Double-stroked chevron arrows (< and >)
        drawChevron(gui, l.cx - l.rowHalfW - 10, l.cy, true);
        drawChevron(gui, l.cx + l.rowHalfW + 10, l.cy, false);

        // 4. Right symmetrical block: [X] TURN OFF / TURN ON (fixed anchor -> zero shift!)
        drawRightTurnOff(gui, l.cx + l.rowHalfW + 20, l.cy, mcStyle);

        // 5. Flat horizontal progress bar (thumb height EXACTLY equals track height)
        int barW = 132;
        int barH = mcStyle ? 5 : 4;
        int barY = l.cy + l.centerSize / 2 + 10;
        int barLeft = l.cx - barW / 2;
        String prevKey = keyLabel(KeyBindings.PREV_STATION, "A");
        String nextKey = keyLabel(KeyBindings.NEXT_STATION, "D");

        drawKeycap(gui, prevKey, barLeft - 14, barY + barH / 2, mcStyle, 16, 12);
        drawKeycap(gui, nextKey, barLeft + barW + 14, barY + barH / 2, mcStyle, 16, 12);

        if (mcStyle) {
            gui.fill(barLeft - 1, barY - 1, barLeft + barW + 1, barY + barH + 1, 0xFF000000);
            gui.fill(barLeft, barY, barLeft + barW, barY + barH, 0xFF2B2B2B);
            float frac = count > 1 ? (float) selectedIndex / (count - 1) : 0.5f;
            int knobW = 10;
            int knobX = barLeft + Math.round(frac * (barW - knobW));
            gui.fill(knobX, barY, knobX + knobW, barY + barH, 0xFFFFFFFF);
            gui.fill(knobX + 1, barY + 1, knobX + knobW - 1, barY + barH - 1, 0xFFA0A0A0);
        } else {
            gui.fill(barLeft, barY, barLeft + barW, barY + barH, 0x48FFFFFF);
            float frac = count > 1 ? (float) selectedIndex / (count - 1) : 0.5f;
            int knobW = 10;
            int knobX = barLeft + Math.round(frac * (barW - knobW));
            gui.fill(knobX, barY, knobX + knobW, barY + barH, 0xFFFFFFFF);
        }

        // 6. Uppercase station name + song title + artist (or OFF when radioIsOff)
        RadioStation selected = carouselStations.get(selectedIndex);
        int textY = barY + barH + 9;
        drawStationMeta(gui, selected, l.cx, textY, mcStyle);
    }

    private void drawLeftRail(GuiGraphics gui, int rightEdgeX, int cy, boolean mcStyle) {
        int railX = rightEdgeX - 8;
        int halfH = 21;

        // Vertical connecting line
        if (mcStyle) {
            gui.fill(railX, cy - halfH, railX + 2, cy + halfH, 0xFF000000);
            gui.fill(railX - 1, cy - halfH, railX + 1, cy + halfH, 0xFF8B8B8B);
            // Square top & bottom rail dots
            gui.fill(railX - 3, cy - halfH - 3, railX + 3, cy - halfH + 3, 0xFF000000);
            gui.fill(railX - 2, cy - halfH - 2, railX + 2, cy - halfH + 2, 0xFFC6C6C6);
            gui.fill(railX - 3, cy + halfH - 3, railX + 3, cy + halfH + 3, 0xFF000000);
            gui.fill(railX - 2, cy + halfH - 2, railX + 2, cy + halfH + 2, 0xFFC6C6C6);
        } else {
            gui.fill(railX - 1, cy - halfH, railX + 1, cy + halfH, 0xB8FFFFFF);
            drawFilledCircle(gui, railX, cy - halfH, 3.6f, 16, 0xFF000000);
            drawFilledCircle(gui, railX, cy - halfH, 2.7f, 16, 0xFFFFFFFF);
            drawFilledCircle(gui, railX, cy + halfH, 3.6f, 16, 0xFF000000);
            drawFilledCircle(gui, railX, cy + halfH, 2.7f, 16, 0xFFFFFFFF);
        }

        // Center keyboard keycap ▲▼ replacing the gamepad R stick
        drawKeycap(gui, "↕", railX, cy, mcStyle, 13, 16);

        int labelRightX = railX - 11;
        String vehicle = Component.translatable("gtaradio.gtavi.vehicle").getString();
        String radio = Component.translatable("gtaradio.gtavi.radio").getString();
        String onDemand = Component.translatable("gtaradio.gtavi.on_demand").getString();

        drawRailLabelRight(gui, vehicle, labelRightX, cy - halfH - 4, mcStyle);
        drawRailLabelRight(gui, radio, labelRightX, cy - 4, mcStyle);
        drawRailLabelRight(gui, onDemand, labelRightX, cy + halfH - 4, mcStyle);
    }

    private void drawRailLabelRight(GuiGraphics gui, String text, int rightX, int y, boolean mcStyle) {
        if (mcStyle) {
            int w = this.font.width(text);
            gui.drawString(this.font, text, rightX - w, y, 0xFFFFFFFF, true);
        } else {
            gui.pose().pushPose();
            float sx = 0.80f;
            float sy = 0.92f;
            gui.pose().translate(rightX, y, 0);
            gui.pose().scale(sx, sy, 1.0f);
            int x = -this.font.width(text);
            drawOutlinedString(gui, text, x, 0, 0xFFFFFFFF);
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
            gui.pose().pushPose();
            gui.pose().translate(textX, cy - 4, 0);
            gui.pose().scale(0.80f, 0.92f, 1.0f);
            drawOutlinedString(gui, label, 0, 0, 0xFFFFFFFF);
            gui.pose().popPose();
        }
    }

    private void drawKeycap(GuiGraphics gui, String label, int cx, int cy, boolean mcStyle, int minW, int h) {
        int textW = this.font.width(label);
        int w = Math.max(minW, Math.round(textW * 0.72f) + 6);
        int x1 = cx - w / 2;
        int y1 = cy - h / 2;
        int x2 = x1 + w;
        int y2 = y1 + h;

        if (mcStyle) {
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
            gui.fill(x1, y1, x2, y2, 0xFFC6C6C6);
            gui.fill(x1, y1, x2, y1 + 1, 0xFFFFFFFF);
            gui.fill(x1, y1, x1 + 1, y2, 0xFFFFFFFF);
            gui.fill(x1, y2 - 1, x2, y2, 0xFF555555);
            gui.fill(x2 - 1, y1, x2, y2, 0xFF555555);
        } else {
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
            gui.fill(x1, y1, x2, y2, 0xFFFFFFFF);
        }

        gui.pose().pushPose();
        gui.pose().translate(cx, cy, 0);
        gui.pose().scale(0.72f, 0.72f, 1.0f);
        gui.drawString(this.font, label, -textW / 2, -this.font.lineHeight / 2 + 1, 0xFF0E1115, false);
        gui.pose().popPose();
    }

    private void drawStationMeta(GuiGraphics gui, RadioStation selected, int cx, int y, boolean mcStyle) {
        String name = selected.name().toUpperCase(Locale.ROOT);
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
            if (!line2.isEmpty()) {
                gui.drawCenteredString(this.font, line2, cx, y + 12, 0xFFEAF0F6);
            }
            if (!line3.isEmpty()) {
                gui.drawCenteredString(this.font, line3, cx, y + 22, 0xFFC8D4E3);
            }
        } else {
            // Exact GTA VI proportions: condensed vertical scale(0.89, 1.07) + crisp 4-way black outline
            drawCondensedOutlinedCentered(gui, name, cx, y, 0.89f * 1.18f, 1.07f * 1.18f, 0xFFFFFFFF);
            if (!line2.isEmpty()) {
                drawCondensedOutlinedCentered(gui, line2, cx, y + 14, 0.89f * 0.94f, 1.07f * 0.94f, 0xFFFFFFFF);
            }
            if (!line3.isEmpty()) {
                drawCondensedOutlinedCentered(gui, line3, cx, y + 25, 0.89f * 0.92f, 1.07f * 0.92f, 0xFFF0F4F8);
            }
        }
    }

    private void drawCondensedOutlinedCentered(GuiGraphics gui, String text, float cx, float y,
                                               float sx, float sy, int color) {
        gui.pose().pushPose();
        gui.pose().translate(cx, y, 0);
        gui.pose().scale(sx, sy, 1.0f);
        drawOutlinedString(gui, text, -this.font.width(text) / 2, 0, color);
        gui.pose().popPose();
    }

    private void drawOutlinedString(GuiGraphics gui, String text, int x, int y, int color) {
        int outline = 0xFF000000;
        gui.drawString(this.font, text, x - 1, y, outline, false);
        gui.drawString(this.font, text, x + 1, y, outline, false);
        gui.drawString(this.font, text, x, y - 1, outline, false);
        gui.drawString(this.font, text, x, y + 1, outline, false);
        gui.drawString(this.font, text, x, y, color, false);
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
            if (selected) {
                gui.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0x88000000);
                gui.fill(x - 2, y - 2, x + size + 2, y + size + 2, radioIsOff ? 0xD8FFFFFF : 0xFFFFFFFF);
            }
            gui.fill(x, y, x + size, y + size, 0xD8161A20);
        }

        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource(), false);
        if (icon != null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            if (radioIsOff) {
                // Dim & desaturate all tiles when OFF (exact GTA VI OFF look)
                RenderSystem.setShaderColor(0.45f, 0.45f, 0.45f, 0.90f);
            } else {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, baseAlpha);
            }
            float scale = Math.min((float) size / Math.max(1, icon.width()), (float) size / Math.max(1, icon.height()));
            int dw = Math.max(1, Math.round(icon.width() * scale));
            int dh = Math.max(1, Math.round(icon.height() * scale));
            gui.blit(icon.location(), cx - dw / 2, cy - dh / 2, 0, 0, dw, dh, dw, dh);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.disableBlend();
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

        // Outer black stroke then crisp white inner stroke (double-stroked GTA VI chevron)
        drawThickLine(gui, xTail, yTop, xTip, cy, 3.6f, 0xFF000000);
        drawThickLine(gui, xTip, cy, xTail, yBot, 3.6f, 0xFF000000);
        drawFilledCircle(gui, xTip, cy, 1.8f, 12, 0xFF000000);
        drawFilledCircle(gui, xTail, yTop, 1.8f, 12, 0xFF000000);
        drawFilledCircle(gui, xTail, yBot, 1.8f, 12, 0xFF000000);

        drawThickLine(gui, xTail, yTop, xTip, cy, 1.8f, 0xFFFFFFFF);
        drawThickLine(gui, xTip, cy, xTail, yBot, 1.8f, 0xFFFFFFFF);
        drawFilledCircle(gui, xTip, cy, 0.9f, 12, 0xFFFFFFFF);
        drawFilledCircle(gui, xTail, yTop, 0.9f, 12, 0xFFFFFFFF);
        drawFilledCircle(gui, xTail, yBot, 0.9f, 12, 0xFFFFFFFF);
    }

    private void drawThickLine(GuiGraphics gui, float x1, float y1, float x2, float y2, float thickness, int argb) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.001f) return;
        float nx = (-dy / len) * thickness * 0.5f;
        float ny = (dx / len) * thickness * 0.5f;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        bb.addVertex(mat, x1 + nx, y1 + ny, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x1 - nx, y1 - ny, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x2 + nx, y2 + ny, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x2 - nx, y2 - ny, 0).setColor(r, g, b, a);
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private void drawFilledCircle(GuiGraphics gui, float cx, float cy, float radius, int segments, int argb) {
        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= segments; i++) {
            double angle = (Math.PI * 2.0) * i / segments;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            bb.addVertex(mat, cx + cos * radius, cy + sin * radius, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx, cy, 0).setColor(r, g, b, a);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private String keyLabel(KeyMapping mapping, String fallback) {
        if (mapping == null || mapping.isUnbound()) {
            return fallback;
        }
        String raw = mapping.getTranslatedKeyMessage().getString().trim().toUpperCase(Locale.ROOT);
        if (raw.isEmpty() || raw.length() > 5) {
            return fallback;
        }
        return raw;
    }
}
