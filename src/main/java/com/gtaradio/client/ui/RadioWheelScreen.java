package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.GtaRadioClient;
import com.gtaradio.client.KeyBindings;
import com.gtaradio.client.MovementInputHelper;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.GtaVStationOrder;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * GTA V radial radio wheel calibrated against the validated HTML/CSS design preview.
 * - Supports both GTA style (translucent circular discs, 1:1 native 128px logo scaling, blue ring)
 *   and Minecraft style (inventory grey beveled square slots, native font with drop shadow).
 * - Movement keys stay synced while open; smooth opening ease-out and hover scale lerp.
 * - Responsive across GUI scales 1..4 so 28 badges never overlap even at 854x480.
 */
public class RadioWheelScreen extends Screen {
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float SIX_OCLOCK = (float) (Math.PI / 2.0);
    private static final int GTA_BLUE_RING = 0xFF4E8DD8;
    private static final int GTA_DARK_BORDER = 0xFF0A0D12;

    private final boolean openedByHold;
    private final long openedAtMs = System.currentTimeMillis();
    private int hoveredIndex;
    private float[] hoverAnim;
    private boolean confirmed = false;

    public RadioWheelScreen(boolean openedByHold) {
        super(Component.translatable("gtaradio.wheel.title"));
        this.openedByHold = openedByHold;
        this.hoveredIndex = Math.max(0, RadioManager.get().getActiveStationIndex());
        this.hoverAnim = new float[Math.max(1, RadioManager.get().getStations().size())];
        if (this.hoveredIndex < this.hoverAnim.length) {
            this.hoverAnim[this.hoveredIndex] = 1.0f;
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
        if (confirmed) {
            return;
        }
        confirmed = true;
        RadioManager mgr = RadioManager.get();
        List<RadioStation> stations = mgr.getStations();
        if (!stations.isEmpty() && hoveredIndex >= 0 && hoveredIndex < stations.size()) {
            RadioStation chosen = stations.get(hoveredIndex);
            if (chosen.type() == RadioStation.StationType.SETTINGS) {
                RadioSoundManager.playSelect();
                Minecraft mc = this.minecraft;
                this.onClose();
                if (mc != null) {
                    mc.setScreen(new GtaRadioConfigScreen(null));
                }
                return;
            }
            if (chosen.type() == RadioStation.StationType.GAME_SELECTOR) {
                RadioSoundManager.playSelect();
                Minecraft mc = this.minecraft;
                this.onClose();
                if (mc != null) {
                    mc.setScreen(new GameSelectorScreen(null));
                }
                return;
            }
            int current = mgr.getActiveStationIndex();
            boolean needsStart = !mgr.getAudioEngine().isPlayingOrConnecting()
                    && chosen.type() != RadioStation.StationType.OFF
                    && !chosen.isUtility();
            if (hoveredIndex != current || needsStart) {
                RadioSoundManager.playSelect();
                mgr.selectStation(hoveredIndex);
            } else {
                RadioSoundManager.playClose();
            }
        }
        this.onClose();
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        updateHoverFromMouse(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        List<RadioStation> stations = RadioManager.get().getStations();
        if (!stations.isEmpty() && scrollY != 0) {
            int delta = scrollY > 0 ? -1 : 1;
            int next = (hoveredIndex + delta) % stations.size();
            if (next < 0) next += stations.size();
            setHoveredIndex(next);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            updateHoverFromMouse(mouseX, mouseY);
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

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            RadioSoundManager.playClose();
            this.onClose();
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

    private void updateHoverFromMouse(double mouseX, double mouseY) {
        List<RadioStation> stations = RadioManager.get().getStations();
        if (stations.isEmpty()) {
            return;
        }
        float cx = this.width / 2.0f;
        float cy = this.height / 2.0f;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        if (Math.hypot(dx, dy) < 22.0) {
            return;
        }

        double rawAngle = Math.atan2(dy, dx) - SIX_OCLOCK;
        while (rawAngle < 0) rawAngle += TAU;
        while (rawAngle >= TAU) rawAngle -= TAU;

        int count = stations.size();
        float sector = TAU / count;
        int idx = (int) Math.floor(((rawAngle + sector / 2.0) % TAU) / sector);
        setHoveredIndex(Math.max(0, Math.min(count - 1, idx)));
    }

    private void setHoveredIndex(int next) {
        if (next != hoveredIndex) {
            hoveredIndex = next;
            RadioSoundManager.playHover();
        }
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        float openProgress = Math.min(1.0f, (System.currentTimeMillis() - openedAtMs) / 120.0f);
        float ease = 1.0f - (float) Math.pow(1.0f - openProgress, 3.0);

        boolean hasBlur = RadioConfig.getSettings().blurBackground && mc.options.getMenuBackgroundBlurriness() > 0;
        if (hasBlur) {
            this.renderBlurredBackground(partialTick);
            int dimA = Math.round(0x24 * ease);
            gui.fill(0, 0, this.width, this.height, (dimA << 24) | 0x0A0C0F);
        } else {
            int dimA = Math.round(0x55 * ease);
            gui.fill(0, 0, this.width, this.height, (dimA << 24) | 0x0A0C0F);
        }

        List<RadioStation> stations = RadioManager.get().getStations();
        if (stations.isEmpty()) {
            String empty = Component.translatable("gtaradio.wheel.empty").getString();
            drawOutlinedCenteredString(gui, empty, this.width / 2, this.height / 2, 0xFFFFFFFF);
            return;
        }

        if (hoverAnim.length != stations.size()) {
            hoverAnim = new float[stations.size()];
        }
        for (int i = 0; i < stations.size(); i++) {
            float target = (i == hoveredIndex) ? 1.0f : 0.0f;
            hoverAnim[i] += (target - hoverAnim[i]) * 0.28f;
        }

        boolean mcStyle = RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(RadioManager.get().getEffectiveUiStyle());
        float cx = this.width / 2.0f;
        float cy = this.height / 2.0f;
        float minDim = Math.min(this.width, this.height);
        int count = stations.size();

        // Responsive sizing across GUI scales 1..4 & user wheel scale setting
        float userScale = Math.max(0.5f, Math.min(1.3f, RadioConfig.getSettings().gtavWheelScale));
        float baseRing = Math.min(minDim * 0.45f, (mcStyle ? (minDim * 0.43f) : (minDim * 0.41f)) * userScale);
        float chordSpacing = 2.0f * baseRing * (float) Math.sin(Math.PI / Math.max(4, count));
        float badgeRadius;
        if (mcStyle) {
            badgeRadius = Math.min(20.0f * Math.max(0.72f, userScale), chordSpacing * 0.42f);
        } else {
            float ideal = count > 22 ? (baseRing * 0.104f) : (baseRing * 0.128f);
            badgeRadius = Math.max(7.5f, Math.min(ideal, chordSpacing * 0.44f));
        }

        float ringRadius = baseRing * (0.86f + 0.14f * ease);
        float sector = TAU / count;

        gui.flush();
        for (int i = 0; i < count; i++) {
            if (i == hoveredIndex) continue;
            float angle = SIX_OCLOCK + i * sector;
            float bx = cx + (float) Math.cos(angle) * ringRadius;
            float by = cy + (float) Math.sin(angle) * ringRadius;
            float scale = 1.0f + hoverAnim[i] * (mcStyle ? 0.16f : 0.14f);
            if (mcStyle) {
                drawMinecraftSlotBadge(gui, stations.get(i), bx, by, badgeRadius * scale, false, ease);
            } else {
                drawGtaStationBadge(gui, stations.get(i), bx, by, badgeRadius * scale, false, ease);
            }
        }

        if (hoveredIndex >= 0 && hoveredIndex < count) {
            float angle = SIX_OCLOCK + hoveredIndex * sector;
            float bx = cx + (float) Math.cos(angle) * ringRadius;
            float by = cy + (float) Math.sin(angle) * ringRadius;
            float scale = 1.0f + hoverAnim[hoveredIndex] * (mcStyle ? 0.16f : 0.14f);
            if (mcStyle) {
                drawMinecraftSlotBadge(gui, stations.get(hoveredIndex), bx, by, badgeRadius * scale, true, ease);
            } else {
                drawGtaStationBadge(gui, stations.get(hoveredIndex), bx, by, badgeRadius * scale, true, ease);
            }
        }

        RadioStation selected = stations.get(Math.max(0, Math.min(count - 1, hoveredIndex)));
        float maxTextW = Math.max(74.0f, (ringRadius - badgeRadius) * 1.62f);
        drawCenterText(gui, cx, cy, selected, hoveredIndex == RadioManager.get().getActiveStationIndex(), mcStyle, maxTextW, userScale);
    }

    private void drawGtaStationBadge(GuiGraphics gui, RadioStation st, float cx, float cy,
                                     float radius, boolean selected, float alphaMul) {
        if (st.type() == RadioStation.StationType.OFF) {
            drawRadioOffBadge(gui, cx, cy, radius, selected, alphaMul);
            return;
        }

        if (selected) {
            drawSelectionRing(gui, cx, cy, radius, alphaMul);
        }

        if (st.type() == RadioStation.StationType.SETTINGS || st.type() == RadioStation.StationType.GAME_SELECTOR) {
            int bgColor = selected ? 0xE5101318 : 0x8F262A30;
            VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius, 32, scaleAlpha(bgColor, alphaMul));
            int iconColor = scaleAlpha(selected ? 0xFFFFFFFF : 0xB8D2D6DC, alphaMul);
            if (st.type() == RadioStation.StationType.SETTINGS) {
                VectorGuiUtils.drawGearIcon(gui, cx, cy, radius * 0.62f, iconColor);
            } else {
                VectorGuiUtils.drawGameGridIcon(gui, cx, cy, radius * 0.62f, iconColor);
            }
            return;
        }

        boolean fullEdge = GtaVStationOrder.isFullEdgeLogo(st.id());
        if (fullEdge) {
            if (selected) {
                VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius, 32, scaleAlpha(0xFF050608, alphaMul));
            }
        } else {
            int bgColor = selected ? 0xE5101318 : 0x8F262A30;
            VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius, 32, scaleAlpha(bgColor, alphaMul));
        }

        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource());
        if (icon != null) {
            gui.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            float iconAlpha = (selected ? 1.0f : 0.62f) * alphaMul;
            RenderSystem.setShaderColor(selected ? 1.0f : 0.92f, selected ? 1.0f : 0.92f, selected ? 1.0f : 0.92f, iconAlpha);
            try {
                float diameter = radius * 2.0f;
                float drawW;
                float drawH;
                if (fullEdge) {
                    drawW = diameter;
                    drawH = diameter;
                } else if (icon.width() > 128 || icon.height() > 128) {
                    float maxBox = radius * 1.80f;
                    float scale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
                    drawW = icon.width() * scale;
                    drawH = icon.height() * scale;
                } else {
                    // Exact 1:1 native GTA V 128x128 sprite ratio
                    float scale = diameter / 128.0f;
                    drawW = icon.width() * scale;
                    drawH = icon.height() * scale;
                }

                GtaVStationOrder.Offset off = GtaVStationOrder.getOpticalOffset(st.id());
                int x = Math.round(cx - drawW / 2.0f + off.dx() * diameter);
                int y = Math.round(cy - drawH / 2.0f + off.dy() * diameter);
                int iw = Math.max(1, Math.round(drawW));
                int ih = Math.max(1, Math.round(drawH));
                gui.blit(icon.location(), x, y, 0, 0, iw, ih, iw, ih);
            } finally {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                RenderSystem.disableBlend();
            }
        } else if (st.type() == RadioStation.StationType.SELF_RADIO) {
            drawSelfRadioEmblem(gui, cx, cy, radius * 0.78f, selected, alphaMul);
        } else {
            drawMonogramFallback(gui, st, cx, cy, selected);
        }
    }

    private void drawMinecraftSlotBadge(GuiGraphics gui, RadioStation st, float cx, float cy,
                                        float half, boolean selected, float alphaMul) {
        int x1 = Math.round(cx - half);
        int y1 = Math.round(cy - half);
        int x2 = Math.round(cx + half);
        int y2 = Math.round(cy + half);
        int size = x2 - x1;

        if (selected) {
            gui.fill(x1 - 3, y1 - 3, x2 + 3, y2 + 3, scaleAlpha(0xFF000000, alphaMul));
            gui.fill(x1 - 2, y1 - 2, x2 + 2, y2 + 2, scaleAlpha(0xFFFFFFFF, alphaMul));
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, scaleAlpha(0xFF000000, alphaMul));
            gui.fill(x1, y1, x2, y2, scaleAlpha(0xFF707070, alphaMul));
            gui.fill(x1, y1, x2, y1 + 1, scaleAlpha(0xFFFFFFFF, alphaMul));
            gui.fill(x1, y1, x1 + 1, y2, scaleAlpha(0xFFFFFFFF, alphaMul));
            gui.fill(x1, y2 - 1, x2, y2, scaleAlpha(0xFF373737, alphaMul));
            gui.fill(x2 - 1, y1, x2, y2, scaleAlpha(0xFF373737, alphaMul));
        } else {
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, scaleAlpha(0xF5000000, alphaMul));
            gui.fill(x1, y1, x2, y2, scaleAlpha(0xF58B8B8B, alphaMul));
            gui.fill(x1, y1, x2, y1 + 1, scaleAlpha(0xFF373737, alphaMul));
            gui.fill(x1, y1, x1 + 1, y2, scaleAlpha(0xFF373737, alphaMul));
            gui.fill(x1, y2 - 1, x2, y2, scaleAlpha(0xFFFFFFFF, alphaMul));
            gui.fill(x2 - 1, y1, x2, y2, scaleAlpha(0xFFFFFFFF, alphaMul));
        }

        if (st.type() == RadioStation.StationType.OFF) {
            drawRadioOffEmblem(gui, cx, cy, half * 0.78f, selected, alphaMul);
            return;
        }
        if (st.type() == RadioStation.StationType.SETTINGS || st.type() == RadioStation.StationType.GAME_SELECTOR) {
            int iconColor = scaleAlpha(selected ? 0xFFFFFFFF : 0xB8D2D6DC, alphaMul);
            if (st.type() == RadioStation.StationType.SETTINGS) {
                VectorGuiUtils.drawGearIcon(gui, cx, cy, half * 0.62f, iconColor);
            } else {
                VectorGuiUtils.drawGameGridIcon(gui, cx, cy, half * 0.62f, iconColor);
            }
            return;
        }

        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource());
        if (icon != null) {
            float maxBox = size * 0.80f;
            float scale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
            int iw = Math.max(1, Math.round(icon.width() * scale));
            int ih = Math.max(1, Math.round(icon.height() * scale));
            int ix = Math.round(cx - iw / 2.0f);
            int iy = Math.round(cy - ih / 2.0f);

            gui.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, (selected ? 1.0f : 0.94f) * alphaMul);
            try {
                gui.blit(icon.location(), ix, iy, 0, 0, iw, ih, iw, ih);
            } finally {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                RenderSystem.disableBlend();
            }
        } else if (st.type() == RadioStation.StationType.SELF_RADIO) {
            drawSelfRadioEmblem(gui, cx, cy, half * 0.70f, selected, alphaMul);
        } else {
            drawMonogramFallback(gui, st, cx, cy, selected);
        }
    }

    private void drawSelfRadioEmblem(GuiGraphics gui, float cx, float cy, float r, boolean selected, float alphaMul) {
        int main = scaleAlpha(selected ? 0xFFFFFFFF : 0xCCD8E2EE, alphaMul);
        int inner = scaleAlpha(selected ? 0xFF4E8DD8 : 0xFF6B8CB5, alphaMul);
        VectorGuiUtils.drawRing(gui, cx, cy, r * 0.72f, r * 0.90f, 24, main);
        VectorGuiUtils.drawRing(gui, cx, cy, r * 0.42f, r * 0.56f, 20, main);
        VectorGuiUtils.drawFilledCircle(gui, cx, cy, r * 0.24f, 16, inner);
    }

    private void drawMonogramFallback(GuiGraphics gui, RadioStation st, float cx, float cy, boolean selected) {
        String label = st.shortLabel();
        gui.pose().pushPose();
        float scale = label.length() >= 4 ? 0.56f : (label.length() == 3 ? 0.66f : 0.78f);
        gui.pose().translate(cx, cy, 0);
        gui.pose().scale(scale, scale, 1.0f);
        int tw = this.font.width(label);
        int textColor = selected ? 0xFFFFFFFF : 0xD0E6EBF2;
        gui.drawString(this.font, label, -tw / 2, -this.font.lineHeight / 2, textColor, false);
        gui.pose().popPose();
    }

    private void drawSelectionRing(GuiGraphics gui, float cx, float cy, float radius, float alphaMul) {
        VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius + 3.8f, 36, scaleAlpha(GTA_DARK_BORDER, alphaMul));
        VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius + 3.0f, 36, scaleAlpha(GTA_BLUE_RING, alphaMul));
        VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius + 0.8f, 36, scaleAlpha(GTA_DARK_BORDER, alphaMul));
    }

    private void drawRadioOffBadge(GuiGraphics gui, float cx, float cy, float radius, boolean selected, float alphaMul) {
        if (selected) {
            drawSelectionRing(gui, cx, cy, radius, alphaMul);
        }
        int bgColor = selected ? 0xFF020304 : 0xA60E1014;
        VectorGuiUtils.drawFilledCircle(gui, cx, cy, radius, 36, scaleAlpha(bgColor, alphaMul));
        drawRadioOffEmblem(gui, cx, cy, radius, selected, alphaMul);
    }

    private void drawRadioOffEmblem(GuiGraphics gui, float cx, float cy, float radius, boolean selected, float alphaMul) {
        int stroke = scaleAlpha(selected ? 0xFFFFFFFF : 0xB8D2D6DC, alphaMul);
        VectorGuiUtils.drawRing(gui, cx, cy, radius * 0.78f, radius * 0.89f, 36, stroke);

        float rSlash = radius * 0.83f;
        float thick = Math.max(1.2f, radius * 0.095f);
        float c = (float) Math.cos(Math.PI / 4.0);
        VectorGuiUtils.drawThickLine(gui,
                cx - rSlash * c, cy - rSlash * c,
                cx + rSlash * c, cy + rSlash * c,
                thick, stroke);
    }

    private void drawCenterText(GuiGraphics gui, float cx, float cy, RadioStation selected,
                                boolean isActive, boolean mcStyle, float maxWidth, float userScale) {
        int icx = Math.round(cx);
        int icy = Math.round(cy);
        float textMul = Math.max(0.70f, Math.min(1.15f, userScale));

        String stationTitle = RadioHudOverlay.displayStationName(selected);
        String artistLine = "";
        String titleLine = "";

        if (isActive && selected.type() != RadioStation.StationType.OFF && !selected.isUtility()) {
            RadioAudioEngine engine = RadioManager.get().getAudioEngine();
            if (engine.isMuted()) {
                titleLine = Component.translatable("gtaradio.hud.muted").getString();
            } else if (!engine.getCurrentTitle().isBlank()) {
                String raw = engine.getCurrentTitle().trim();
                int sep = raw.indexOf(" - ");
                if (sep < 0) sep = raw.indexOf(" – ");
                if (sep > 0) {
                    artistLine = raw.substring(0, sep).trim().toUpperCase(Locale.ROOT);
                    titleLine = raw.substring(sep + 3).trim();
                } else {
                    titleLine = raw;
                }
            } else {
                titleLine = switch (engine.getStatus()) {
                    case CONNECTING -> Component.translatable("gtaradio.hud.connecting").getString();
                    case SELF_EMPTY -> Component.translatable("gtaradio.hud.self_empty").getString();
                    case ERROR -> Component.translatable("gtaradio.hud.error").getString();
                    case NO_URL -> Component.translatable("gtaradio.hud.no_url").getString();
                    default -> "";
                };
            }
        }

        boolean hasExtra = !artistLine.isEmpty() || !titleLine.isEmpty();
        int line1Y = hasExtra ? (icy - Math.round(16 * textMul)) : (icy - Math.round(5 * textMul));

        if (mcStyle) {
            drawFittedCentered(gui, stationTitle, cx, line1Y, 1.0f * textMul, 1.0f * textMul, maxWidth, 0xFFFFFFFF, true);
            if (!artistLine.isEmpty()) {
                drawFittedCentered(gui, artistLine, cx, line1Y + Math.round(13 * textMul), 0.86f * textMul, 0.86f * textMul, maxWidth, 0xFFE2E8F0, true);
            }
            if (!titleLine.isEmpty()) {
                int ty = !artistLine.isEmpty() ? line1Y + Math.round(24 * textMul) : line1Y + Math.round(13 * textMul);
                drawFittedCentered(gui, titleLine, cx, ty, 0.86f * textMul, 0.86f * textMul, maxWidth, 0xFFCBD5E1, true);
            }
        } else {
            drawFittedCentered(gui, stationTitle, cx, line1Y, 1.08f * textMul, 1.08f * textMul, maxWidth, 0xFFFFFFFF, false);
            if (!artistLine.isEmpty()) {
                drawFittedCentered(gui, artistLine, cx, line1Y + Math.round(14 * textMul), 0.86f * textMul, 0.86f * textMul, maxWidth, 0xFFFFFFFF, false);
            }
            if (!titleLine.isEmpty()) {
                int ty = !artistLine.isEmpty() ? line1Y + Math.round(25 * textMul) : line1Y + Math.round(14 * textMul);
                drawFittedCentered(gui, titleLine, cx, ty, 0.86f * textMul, 0.86f * textMul, maxWidth, 0xFFEAF0F6, false);
            }
        }
    }

    private void drawFittedCentered(GuiGraphics gui, String text, float cx, float y,
                                    float sx, float sy, float maxWidth, int color, boolean mcStyle) {
        Component comp = mcStyle ? Component.literal(text) : RadioFonts.styled(text, RadioFonts.GTA_SANS);
        int rawW = this.font.width(comp);
        if (rawW <= 0) {
            return;
        }
        String display = text;
        float fit = Math.min(1.0f, maxWidth / (rawW * sx));
        if (fit < 0.72f) {
            display = trimWithEllipsis(text, Math.round(maxWidth / (sx * 0.72f)), mcStyle);
            comp = mcStyle ? Component.literal(display) : RadioFonts.styled(display, RadioFonts.GTA_SANS);
            fit = 0.72f;
        }
        gui.pose().pushPose();
        gui.pose().translate(cx, y, 0);
        gui.pose().scale(sx * fit, sy * fit, 1.0f);
        if (mcStyle) {
            gui.drawString(this.font, comp, -this.font.width(comp) / 2, 0, color, true);
        } else {
            RadioFonts.drawOutlinedSmooth(gui, this.font, comp, -this.font.width(comp) / 2.0f, 0.0f, color, 255);
        }
        gui.pose().popPose();
    }

    private String trimWithEllipsis(String text, int maxPx, boolean mcStyle) {
        Component full = mcStyle ? Component.literal(text) : RadioFonts.styled(text, RadioFonts.GTA_SANS);
        if (this.font.width(full) <= maxPx) {
            return text;
        }
        int ellW = this.font.width(mcStyle ? Component.literal("...") : RadioFonts.styled("...", RadioFonts.GTA_SANS));
        int budget = Math.max(10, maxPx - ellW);
        int end = text.length();
        while (end > 1) {
            String cand = text.substring(0, end);
            Component cc = mcStyle ? Component.literal(cand) : RadioFonts.styled(cand, RadioFonts.GTA_SANS);
            if (this.font.width(cc) <= budget) {
                return cand + "...";
            }
            end--;
        }
        return text.substring(0, Math.min(1, text.length())) + "...";
    }

    private void drawOutlinedCenteredString(GuiGraphics gui, String text, int cx, int y, int color) {
        int x = cx - this.font.width(text) / 2;
        int outline = 0xFF000000;
        gui.drawString(this.font, text, x - 1, y, outline, false);
        gui.drawString(this.font, text, x + 1, y, outline, false);
        gui.drawString(this.font, text, x, y - 1, outline, false);
        gui.drawString(this.font, text, x, y + 1, outline, false);
        gui.drawString(this.font, text, x, y, color, false);
    }

    private static int scaleAlpha(int argb, float mul) {
        int a = Math.max(0, Math.min(255, Math.round(((argb >> 24) & 0xFF) * mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }
}
