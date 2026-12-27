package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioStation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;

/**
 * Minimal GTA V-style top-center radio banner.
 * Supports "toast" (3s) and "always" (persistent with smooth marquee scrolling for long titles).
 */
public class RadioHudOverlay implements LayeredDraw.Layer {
    private static final int MAX_MARQUEE_WIDTH = 190;

    @Override
    public void render(GuiGraphics gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui
                || mc.screen instanceof RadioWheelScreen
                || mc.screen instanceof GtaViRadioScreen) {
            return;
        }
        RadioManager mgr = RadioManager.get();
        if (!mgr.shouldShowBanner()) {
            return;
        }
        RadioStation station = mgr.getActiveStation();
        if (station == null) {
            return;
        }
        RadioAudioEngine engine = mgr.getAudioEngine();
        Font font = mc.font;

        String title = station.name();
        String sub;
        if (station.type() == RadioStation.StationType.OFF) {
            sub = Component.translatable("gtaradio.hud.silence").getString();
        } else if (engine.isMuted()) {
            sub = Component.translatable("gtaradio.hud.muted").getString();
        } else if (!engine.getCurrentTitle().isBlank()) {
            sub = engine.getCurrentTitle();
        } else {
            sub = switch (engine.getStatus()) {
                case CONNECTING -> Component.translatable("gtaradio.hud.connecting").getString();
                case NO_URL -> Component.translatable("gtaradio.hud.no_url").getString();
                case SELF_EMPTY -> Component.translatable("gtaradio.hud.self_empty").getString();
                case ERROR -> Component.translatable("gtaradio.hud.error").getString();
                default -> Component.translatable("gtaradio.hud.volume",
                        Math.round(engine.getEffectiveVolume() * 100)).getString();
            };
        }

        int cx = gui.guiWidth() / 2;
        int topY = 12;

        // Crisp station logo with exact aspect ratio
        RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(station.logoSource(), false);
        if (icon != null && station.type() != RadioStation.StationType.OFF) {
            float maxBox = 24.0f;
            float scale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
            int dw = Math.max(1, Math.round(icon.width() * scale));
            int dh = Math.max(1, Math.round(icon.height() * scale));
            gui.blit(icon.location(), cx - dw / 2, topY, 0, 0, dw, dh, dw, dh);
            topY += dh + 3;
        }

        drawOutlinedCentered(gui, font, title, cx, topY, 0xFFFFFFFF);
        if (!sub.isEmpty()) {
            gui.pose().pushPose();
            gui.pose().translate(cx, topY + 11, 0);
            gui.pose().scale(0.84f, 0.84f, 1.0f);
            drawMarqueeText(gui, font, sub, 0, 0, MAX_MARQUEE_WIDTH, 0xFFD9E2EC);
            gui.pose().popPose();
        }
    }

    private void drawMarqueeText(GuiGraphics gui, Font font, String text, int cx, int y, int maxWidth, int color) {
        int textW = font.width(text);
        if (textW <= maxWidth) {
            drawOutlinedCentered(gui, font, text, cx, y, color);
            return;
        }

        // Smooth continuous horizontal scroll when track title is wider than maxWidth
        String padded = text + "   •   ";
        int paddedW = font.width(padded);
        long now = System.currentTimeMillis();
        int scrollPx = (int) ((now / 32L) % Math.max(1, paddedW));

        int left = cx - maxWidth / 2;
        gui.enableScissor(left, y - 2, left + maxWidth, y + font.lineHeight + 2);
        int x1 = left - scrollPx;
        int x2 = x1 + paddedW;
        drawOutlined(gui, font, padded, x1, y, color);
        drawOutlined(gui, font, padded, x2, y, color);
        gui.disableScissor();
    }

    private void drawOutlinedCentered(GuiGraphics gui, Font font, String text, int cx, int y, int color) {
        drawOutlined(gui, font, text, cx - font.width(text) / 2, y, color);
    }

    private void drawOutlined(GuiGraphics gui, Font font, String text, int x, int y, int color) {
        gui.drawString(font, text, x - 1, y, 0xFF000000, false);
        gui.drawString(font, text, x + 1, y, 0xFF000000, false);
        gui.drawString(font, text, x, y - 1, 0xFF000000, false);
        gui.drawString(font, text, x, y + 1, 0xFF000000, false);
        gui.drawString(font, text, x, y, color, false);
    }
}
