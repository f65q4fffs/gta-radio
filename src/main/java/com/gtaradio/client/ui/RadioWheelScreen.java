package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.KeyBindings;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.GtaVStationOrder;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * GTA V radial radio wheel calibrated against the validated HTML/CSS design preview.
 * Supports both GTA style (translucent circular discs, 1:1 native 128px logo scaling, blue ring)
 * and Minecraft style (inventory grey beveled square slots, native font with drop shadow).
 */
public class RadioWheelScreen extends Screen {
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float SIX_OCLOCK = (float) (Math.PI / 2.0);
    private static final int GTA_BLUE_RING = 0xFF4E8DD8;
    private static final int GTA_DARK_BORDER = 0xFF0A0D12;

    private final boolean openedByHold;
    private int hoveredIndex;
    private boolean confirmed = false;

    public RadioWheelScreen(boolean openedByHold) {
        super(Component.literal("GTA Radio"));
        this.openedByHold = openedByHold;
        this.hoveredIndex = Math.max(0, RadioManager.get().getActiveStationIndex());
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
        if (confirmed) {
            return;
        }
        confirmed = true;
        List<RadioStation> stations = RadioManager.get().getStations();
        if (!stations.isEmpty() && hoveredIndex >= 0 && hoveredIndex < stations.size()) {
            int current = RadioManager.get().getActiveStationIndex();
            if (hoveredIndex != current) {
                RadioSoundManager.playSelect();
                RadioManager.get().selectStation(hoveredIndex);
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
            RadioSoundManager.playClose();
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            RadioSoundManager.playClose();
            this.onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_EQUAL || keyCode == GLFW.GLFW_KEY_KP_ADD) {
            RadioManager.get().adjustVolume(0.05f);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT) {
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
        if (Math.hypot(dx, dy) < 26.0) {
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
        if (RadioConfig.getSettings().blurBackground) {
            this.renderBlurredBackground(partialTick);
            gui.fill(0, 0, this.width, this.height, 0x240A0C0F);
        } else {
            gui.fill(0, 0, this.width, this.height, 0x550A0C0F);
        }

        List<RadioStation> stations = RadioManager.get().getStations();
        if (stations.isEmpty()) {
            String empty = Component.translatable("gtaradio.wheel.empty").getString();
            drawOutlinedCenteredString(gui, empty, this.width / 2, this.height / 2, 0xFFFFFFFF);
            return;
        }

        boolean mcStyle = RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(RadioConfig.getSettings().uiStyle);
        float cx = this.width / 2.0f;
        float cy = this.height / 2.0f;
        float minDim = Math.min(this.width, this.height);
        int count = stations.size();

        float ringRadius;
        float badgeRadius;
        if (mcStyle) {
            ringRadius = minDim * 0.43f;
            float spacing = 2.0f * ringRadius * (float) Math.sin(Math.PI / Math.max(4, count));
            badgeRadius = Math.min(20.0f, spacing * 0.42f);
        } else {
            ringRadius = Math.min(minDim * 0.40f, count > 22 ? 156.0f : 142.0f);
            badgeRadius = count > 22 ? Math.max(13.5f, ringRadius * 0.102f) : Math.max(15.5f, ringRadius * 0.128f);
        }
        float sector = TAU / count;

        for (int i = 0; i < count; i++) {
            if (i == hoveredIndex) continue;
            float angle = SIX_OCLOCK + i * sector;
            float bx = cx + (float) Math.cos(angle) * ringRadius;
            float by = cy + (float) Math.sin(angle) * ringRadius;
            if (mcStyle) {
                drawMinecraftSlotBadge(gui, stations.get(i), bx, by, badgeRadius, false);
            } else {
                drawGtaStationBadge(gui, stations.get(i), bx, by, badgeRadius, false);
            }
        }

        if (hoveredIndex >= 0 && hoveredIndex < count) {
            float angle = SIX_OCLOCK + hoveredIndex * sector;
            float bx = cx + (float) Math.cos(angle) * ringRadius;
            float by = cy + (float) Math.sin(angle) * ringRadius;
            if (mcStyle) {
                drawMinecraftSlotBadge(gui, stations.get(hoveredIndex), bx, by, badgeRadius * 1.16f, true);
            } else {
                drawGtaStationBadge(gui, stations.get(hoveredIndex), bx, by, badgeRadius * 1.14f, true);
            }
        }

        RadioStation selected = stations.get(Math.max(0, Math.min(count - 1, hoveredIndex)));
        drawCenterText(gui, cx, cy, selected, hoveredIndex == RadioManager.get().getActiveStationIndex(), mcStyle);
    }

    private void drawGtaStationBadge(GuiGraphics gui, RadioStation st, float cx, float cy, float radius, boolean selected) {
        if (st.type() == RadioStation.StationType.OFF) {
            drawRadioOffBadge(gui, cx, cy, radius, selected);
            return;
        }

        if (selected) {
            drawSelectionRing(gui, cx, cy, radius);
        }

        boolean fullEdge = GtaVStationOrder.isFullEdgeLogo(st.id());
        if (fullEdge) {
            if (selected) {
                drawFilledCircle(gui, cx, cy, radius, 32, 0xFF050608);
            }
        } else {
            int bgColor = selected ? 0xE5101318 : 0x8F262A30;
            drawFilledCircle(gui, cx, cy, radius, 32, bgColor);
        }

        // Never circle-crop in Java so transparent corner-to-corner logos are never clipped
        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource(), false);
        if (icon != null) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            if (selected) {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            } else {
                RenderSystem.setShaderColor(0.94f, 0.94f, 0.94f, 0.78f);
            }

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

            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.disableBlend();
        } else {
            drawMonogramFallback(gui, st, cx, cy, selected);
        }
    }

    private void drawMinecraftSlotBadge(GuiGraphics gui, RadioStation st, float cx, float cy, float half, boolean selected) {
        int x1 = Math.round(cx - half);
        int y1 = Math.round(cy - half);
        int x2 = Math.round(cx + half);
        int y2 = Math.round(cy + half);
        int size = x2 - x1;

        if (selected) {
            // Outer black + crisp white frame + inner black outline
            gui.fill(x1 - 3, y1 - 3, x2 + 3, y2 + 3, 0xFF000000);
            gui.fill(x1 - 2, y1 - 2, x2 + 2, y2 + 2, 0xFFFFFFFF);
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
            // Inverted bevel: top/left white, bottom/right dark grey, fill #707070
            gui.fill(x1, y1, x2, y2, 0xFF707070);
            gui.fill(x1, y1, x2, y1 + 1, 0xFFFFFFFF);
            gui.fill(x1, y1, x1 + 1, y2, 0xFFFFFFFF);
            gui.fill(x1, y2 - 1, x2, y2, 0xFF373737);
            gui.fill(x2 - 1, y1, x2, y2, 0xFF373737);
        } else {
            // Classic Minecraft inventory slot: outer black, top/left #373737, bottom/right #FFFFFF, fill #8B8B8B
            gui.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xF5000000);
            gui.fill(x1, y1, x2, y2, 0xF58B8B8B);
            gui.fill(x1, y1, x2, y1 + 1, 0xFF373737);
            gui.fill(x1, y1, x1 + 1, y2, 0xFF373737);
            gui.fill(x1, y2 - 1, x2, y2, 0xFFFFFFFF);
            gui.fill(x2 - 1, y1, x2, y2, 0xFFFFFFFF);
        }

        if (st.type() == RadioStation.StationType.OFF) {
            drawRadioOffEmblem(gui, cx, cy, half * 0.78f, selected);
            return;
        }

        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(st.logoSource(), false);
        if (icon != null) {
            float maxBox = size * 0.80f;
            float scale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
            int iw = Math.max(1, Math.round(icon.width() * scale));
            int ih = Math.max(1, Math.round(icon.height() * scale));
            int ix = Math.round(cx - iw / 2.0f);
            int iy = Math.round(cy - ih / 2.0f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, selected ? 1.0f : 0.94f);
            gui.blit(icon.location(), ix, iy, 0, 0, iw, ih, iw, ih);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.disableBlend();
        } else {
            drawMonogramFallback(gui, st, cx, cy, selected);
        }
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

    private void drawSelectionRing(GuiGraphics gui, float cx, float cy, float radius) {
        drawFilledCircle(gui, cx, cy, radius + 3.8f, 36, GTA_DARK_BORDER);
        drawFilledCircle(gui, cx, cy, radius + 3.0f, 36, GTA_BLUE_RING);
        drawFilledCircle(gui, cx, cy, radius + 0.8f, 36, GTA_DARK_BORDER);
    }

    private void drawRadioOffBadge(GuiGraphics gui, float cx, float cy, float radius, boolean selected) {
        if (selected) {
            drawSelectionRing(gui, cx, cy, radius);
        }
        int bgColor = selected ? 0xFF020304 : 0xA60E1014;
        drawFilledCircle(gui, cx, cy, radius, 36, bgColor);
        drawRadioOffEmblem(gui, cx, cy, radius, selected);
    }

    private void drawRadioOffEmblem(GuiGraphics gui, float cx, float cy, float radius, boolean selected) {
        int stroke = selected ? 0xFFFFFFFF : 0xB8D2D6DC;
        drawRing(gui, cx, cy, radius * 0.78f, radius * 0.89f, 36, stroke);

        // Diagonal slash from top-left to bottom-right with culling disabled so it never disappears
        float rSlash = radius * 0.83f;
        float thick = Math.max(1.2f, radius * 0.095f);
        float c = (float) Math.cos(Math.PI / 4.0);
        float nx = -c * thick * 0.5f;
        float ny = c * thick * 0.5f;
        float x1 = cx - rSlash * c;
        float y1 = cy - rSlash * c;
        float x2 = cx + rSlash * c;
        float y2 = cy + rSlash * c;

        float a = ((stroke >> 24) & 0xFF) / 255.0f;
        float r = ((stroke >> 16) & 0xFF) / 255.0f;
        float g = ((stroke >> 8) & 0xFF) / 255.0f;
        float b = (stroke & 0xFF) / 255.0f;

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

    private void drawCenterText(GuiGraphics gui, float cx, float cy, RadioStation selected, boolean isActive, boolean mcStyle) {
        int icx = Math.round(cx);
        int icy = Math.round(cy);

        String artistLine = "";
        String titleLine = "";

        if (isActive && selected.type() != RadioStation.StationType.OFF) {
            RadioAudioEngine engine = RadioManager.get().getAudioEngine();
            if (engine.isMuted()) {
                titleLine = Component.translatable("gtaradio.hud.muted").getString();
            } else if (!engine.getCurrentTitle().isBlank()) {
                String raw = engine.getCurrentTitle().trim();
                int sep = raw.indexOf(" - ");
                int sepLen = 3;
                if (sep < 0) {
                    sep = raw.indexOf(" – ");
                    sepLen = 3;
                }
                if (sep > 0) {
                    artistLine = raw.substring(0, sep).trim().toUpperCase(Locale.ROOT);
                    titleLine = raw.substring(sep + sepLen).trim();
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
        int line1Y = hasExtra ? (icy - 16) : (icy - 5);

        if (mcStyle) {
            gui.drawCenteredString(this.font, selected.name(), icx, line1Y, 0xFFFFFFFF);
            if (!artistLine.isEmpty()) {
                gui.pose().pushPose();
                gui.pose().translate(cx, line1Y + 13, 0);
                gui.pose().scale(0.86f, 0.86f, 1.0f);
                gui.drawCenteredString(this.font, artistLine, 0, 0, 0xFFE2E8F0);
                gui.pose().popPose();
            }
            if (!titleLine.isEmpty()) {
                int ty = !artistLine.isEmpty() ? line1Y + 24 : line1Y + 13;
                gui.pose().pushPose();
                gui.pose().translate(cx, ty, 0);
                gui.pose().scale(0.86f, 0.86f, 1.0f);
                gui.drawCenteredString(this.font, titleLine, 0, 0, 0xFFCBD5E1);
                gui.pose().popPose();
            }
        } else {
            // GTA V style: 3 clean condensed lines with crisp 4-way black outline
            drawScaledOutlinedCentered(gui, selected.name(), cx, line1Y, 0.92f, 1.06f, 0xFFFFFFFF);
            if (!artistLine.isEmpty()) {
                drawScaledOutlinedCentered(gui, artistLine, cx, line1Y + 14, 0.80f, 0.94f, 0xFFFFFFFF);
            }
            if (!titleLine.isEmpty()) {
                int ty = !artistLine.isEmpty() ? line1Y + 25 : line1Y + 14;
                drawScaledOutlinedCentered(gui, titleLine, cx, ty, 0.80f, 0.94f, 0xFFFFFFFF);
            }
        }
    }

    private void drawScaledOutlinedCentered(GuiGraphics gui, String text, float cx, float y,
                                            float sx, float sy, int color) {
        gui.pose().pushPose();
        gui.pose().translate(cx, y, 0);
        gui.pose().scale(sx, sy, 1.0f);
        drawOutlinedCenteredString(gui, text, 0, 0, color);
        gui.pose().popPose();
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

    private void drawFilledCircle(GuiGraphics gui, float cx, float cy, float radius, int segments, int argb) {
        drawRing(gui, cx, cy, 0.0f, radius, segments, argb);
    }

    private void drawRing(GuiGraphics gui, float cx, float cy, float innerR, float outerR, int segments, int argb) {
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
            float angle = TAU * i / segments;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            bb.addVertex(mat, cx + cos * outerR, cy + sin * outerR, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx + cos * innerR, cy + sin * innerR, 0).setColor(r, g, b, a);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
