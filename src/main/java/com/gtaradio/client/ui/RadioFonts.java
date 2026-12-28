package com.gtaradio.client.ui;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Bundled TrueType font helpers for crisp, non-pixelated GTA UI & HUD typography.
 * Falls back cleanly to Minecraft's default bitmap font when configured.
 */
public final class RadioFonts {
    public static final ResourceLocation GTA_CONDENSED = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "gta_condensed");
    public static final ResourceLocation GTA_SANS = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "gta_sans");
    public static final ResourceLocation MINECRAFT = Style.DEFAULT_FONT;

    private RadioFonts() {
    }

    public static Component styled(String text, ResourceLocation fontId) {
        if (text == null || text.isEmpty()) {
            return Component.empty();
        }
        if (MINECRAFT.equals(fontId)) {
            return Component.literal(text);
        }
        return Component.literal(text).withStyle(Style.EMPTY.withFont(fontId));
    }

    public static ResourceLocation resolveHudFont() {
        String pref = RadioConfig.getSettings().hudFont;
        if (pref != null) {
            String key = pref.toLowerCase(Locale.ROOT);
            if (RadioConfig.HUD_FONT_MINECRAFT.equals(key)) {
                return MINECRAFT;
            }
            if (RadioConfig.HUD_FONT_GTA_CONDENSED.equals(key)) {
                return GTA_CONDENSED;
            }
            if (RadioConfig.HUD_FONT_GTA_SANS.equals(key)) {
                return GTA_SANS;
            }
        }
        // "auto": follow active UI style and game
        if (RadioConfig.UI_STYLE_MINECRAFT.equalsIgnoreCase(RadioConfig.getSettings().uiStyle)) {
            return MINECRAFT;
        }
        RadioPack pack = RadioManager.get().getActivePack();
        if (pack != null && "GTA VI".equalsIgnoreCase(pack.displayName())) {
            return GTA_CONDENSED;
        }
        return GTA_SANS;
    }

    /**
     * Draws a crisp dark-outlined Component preserving its TrueType Style font.
     */
    public static void drawOutlined(GuiGraphics gui, Font font, Component text, int x, int y, int color, int outlineAlpha) {
        int outline = (Math.max(0, Math.min(255, outlineAlpha)) << 24);
        gui.drawString(font, text, x - 1, y, outline, false);
        gui.drawString(font, text, x + 1, y, outline, false);
        gui.drawString(font, text, x, y - 1, outline, false);
        gui.drawString(font, text, x, y + 1, outline, false);
        gui.drawString(font, text, x, y, color, false);
    }

    /**
     * Draws a crisp soft-outlined Component using fractional offsets suited to oversampled TrueType fonts.
     */
    public static void drawOutlinedSmooth(GuiGraphics gui, Font font, Component text, float x, float y, int color, int outlineAlpha) {
        int outline = (Math.max(0, Math.min(255, outlineAlpha)) << 24);
        float d = 0.75f;
        float[][] offsets = {{-d, 0}, {d, 0}, {0, -d}, {0, d}};
        for (float[] o : offsets) {
            gui.pose().pushPose();
            gui.pose().translate(x + o[0], y + o[1], 0);
            gui.drawString(font, text, 0, 0, outline, false);
            gui.pose().popPose();
        }
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0);
        gui.drawString(font, text, 0, 0, color, false);
        gui.pose().popPose();
    }

    public static void drawOutlinedCentered(GuiGraphics gui, Font font, Component text, int cx, int y, int color, int outlineAlpha) {
        int w = font.width(text);
        drawOutlined(gui, font, text, cx - w / 2, y, color, outlineAlpha);
    }
}
