package com.gtaradio.client.ui;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Customizable radio HUD overlay supporting:
 * - "toast" (3s fade) and "always" (persistent with smooth scrolling marquee).
 * - Layouts: "stacked" (logo above text) and "compact" (logo left, text beside it).
 * - Optional sleek dark translucent rounded card background.
 * - Crisp TrueType fonts (Auto, GTA Condensed, GTA Sans, Minecraft).
 * - Relative X/Y positioning, alignment (Auto/Left/Center/Right), scale (50%-200%), logo & track toggles.
 * Shared with HudEditorScreen so live preview matches in-game rendering 1:1.
 */
public class RadioHudOverlay implements LayeredDraw.Layer {
    private static final int MAX_MARQUEE_WIDTH = 190;
    private static final float LOGO_MAX_BOX_STACKED = 24.0f;
    private static final float LOGO_MAX_BOX_COMPACT = 22.0f;
    private static final int CARD_PAD_X = 7;
    private static final int CARD_PAD_Y = 5;

    public record HudBounds(int x, int y, int width, int height, String resolvedAlign,
                            int unscaledW, int unscaledH, float scale) {
    }

    private record HudContent(@Nullable RadioStation station, String title, String sub, boolean isPreviewFallback) {
    }

    @Override
    public void render(GuiGraphics gui, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui
                || mc.screen instanceof RadioWheelScreen
                || mc.screen instanceof GtaViRadioScreen
                || mc.screen instanceof HudEditorScreen) {
            return;
        }
        RadioManager mgr = RadioManager.get();
        if (!mgr.shouldShowBanner()) {
            return;
        }
        float alpha = mgr.getBannerAlpha();
        if (alpha <= 0.02f) {
            return;
        }
        renderHud(gui, alpha, false);
    }

    public static HudBounds renderHud(GuiGraphics gui, float alpha, boolean editorPreview) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        RadioConfig.Settings s = RadioConfig.getSettings();
        HudContent content = resolveContent(editorPreview);
        if (content == null) {
            return new HudBounds(gui.guiWidth() / 2, 12, 60, 20, RadioConfig.HUD_ALIGN_CENTER, 60, 20, 1.0f);
        }

        boolean compact = RadioConfig.HUD_LAYOUT_COMPACT.equalsIgnoreCase(s.hudLayout);
        boolean drawCard = s.hudBackground;
        ResourceLocation fontId = RadioFonts.resolveHudFont();
        boolean mcFont = RadioFonts.MINECRAFT.equals(fontId);

        Component titleComp = RadioFonts.styled(content.title(), fontId);
        Component subComp = content.sub().isEmpty() ? Component.empty() : RadioFonts.styled(content.sub(), fontId);

        RadioIconCache.CachedIcon icon = null;
        int logoW = 0;
        int logoH = 0;
        float maxBox = compact ? LOGO_MAX_BOX_COMPACT : LOGO_MAX_BOX_STACKED;
        if (s.hudShowLogo) {
            if (content.station() != null && content.station().type() != RadioStation.StationType.OFF) {
                icon = RadioIconCache.getOrRequest(content.station().logoSource());
                if (icon != null) {
                    float iscale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
                    logoW = Math.max(1, Math.round(icon.width() * iscale));
                    logoH = Math.max(1, Math.round(icon.height() * iscale));
                }
            } else if (editorPreview && content.isPreviewFallback()) {
                logoW = Math.round(maxBox);
                logoH = Math.round(maxBox);
            }
        }

        int titleW = font.width(titleComp);
        int subRawW = content.sub().isEmpty() ? 0 : font.width(subComp);
        float subScale = 0.86f;
        int subDisplayW = content.sub().isEmpty() ? 0 : Math.min(Math.round(MAX_MARQUEE_WIDTH * subScale), Math.round(subRawW * subScale));

        int textBlockW = Math.max(36, Math.max(titleW, subDisplayW));
        int textBlockH = font.lineHeight + 1;
        if (s.hudShowTrack && !content.sub().isEmpty()) {
            textBlockH += Math.round(font.lineHeight * subScale) + 2;
        }

        int padX = drawCard ? CARD_PAD_X : 0;
        int padY = drawCard ? CARD_PAD_Y : 0;
        int innerW;
        int innerH;
        if (compact) {
            int gap = logoW > 0 ? 6 : 0;
            innerW = logoW + gap + textBlockW;
            innerH = Math.max(logoH, textBlockH);
        } else {
            innerW = Math.max(logoW, textBlockW);
            innerH = (logoH > 0 ? logoH + 3 : 0) + textBlockH;
        }
        int unscaledW = innerW + padX * 2;
        int unscaledH = innerH + padY * 2;

        HudBounds bounds = computeBoundsFromSize(gui.guiWidth(), gui.guiHeight(), unscaledW, unscaledH, s.hudScale);
        float scale = bounds.scale();
        String align = bounds.resolvedAlign();

        int aInt = Math.max(4, Math.min(255, Math.round(alpha * 255.0f)));
        int titleColor = (aInt << 24) | 0x00FFFFFF;
        int subColor = (aInt << 24) | 0x00DCE4EE;

        gui.pose().pushPose();
        gui.pose().translate(bounds.x(), bounds.y(), 0);
        gui.pose().scale(scale, scale, 1.0f);

        if (drawCard) {
            int cardBg = (Math.round(alpha * 0xB8) << 24) | 0x000C1016;
            int cardBorder = (Math.round(alpha * 0x48) << 24) | 0x00FFFFFF;
            VectorGuiUtils.drawRoundedRectBordered(gui, 0, 0, unscaledW, unscaledH, 5.0f, cardBg, cardBorder, 0.9f);
        }

        int localTitleX;
        int localTitleY;
        int localSubX;
        int localSubY;
        int subBoxW = Math.round(MAX_MARQUEE_WIDTH * subScale);

        if (compact) {
            int lx = padX;
            int ly = padY + (innerH - logoH) / 2;
            if (s.hudShowLogo && (icon != null || (editorPreview && content.isPreviewFallback()))) {
                drawLogo(gui, icon, lx, ly, logoW, logoH, alpha, aInt, titleColor, font, fontId);
            }
            int txStart = padX + (logoW > 0 ? logoW + 6 : 0);
            int tyStart = padY + (innerH - textBlockH) / 2;
            localTitleX = txStart;
            localTitleY = tyStart;
            localSubX = txStart;
            localSubY = tyStart + font.lineHeight + 1;
            if (subRawW > MAX_MARQUEE_WIDTH) {
                subBoxW = Math.min(subBoxW, textBlockW);
            }
        } else {
            int localY = padY;
            if (s.hudShowLogo && (icon != null || (editorPreview && content.isPreviewFallback()))) {
                int lx = padX + alignedX(innerW, logoW, align);
                drawLogo(gui, icon, lx, localY, logoW, logoH, alpha, aInt, titleColor, font, fontId);
                localY += logoH + 3;
            }
            localTitleX = padX + alignedX(innerW, titleW, align);
            localTitleY = localY;
            localSubX = padX + alignedX(innerW, subDisplayW, align);
            localSubY = localY + font.lineHeight + 1;
        }

        // Station title
        if (mcFont) {
            gui.drawString(font, titleComp, localTitleX, localTitleY, titleColor, true);
        } else {
            RadioFonts.drawOutlinedSmooth(gui, font, titleComp, localTitleX, localTitleY, titleColor, aInt);
        }

        // Track / status line
        if (s.hudShowTrack && !content.sub().isEmpty()) {
            if (subRawW <= MAX_MARQUEE_WIDTH) {
                gui.pose().pushPose();
                gui.pose().translate(localSubX, localSubY, 0);
                gui.pose().scale(subScale, subScale, 1.0f);
                if (mcFont) {
                    gui.drawString(font, subComp, 0, 0, subColor, true);
                } else {
                    RadioFonts.drawOutlinedSmooth(gui, font, subComp, 0, 0, subColor, aInt);
                }
                gui.pose().popPose();
            } else {
                int boxLocalX = compact ? localSubX : (padX + alignedX(innerW, subBoxW, align));
                int scX1 = bounds.x() + Math.round(boxLocalX * scale) - 1;
                int scX2 = bounds.x() + Math.round((boxLocalX + subBoxW) * scale) + 1;
                int scY1 = bounds.y() + Math.round((localSubY - 2) * scale);
                int scY2 = bounds.y() + Math.round((localSubY + (font.lineHeight + 2) * subScale) * scale);

                String paddedStr = content.sub() + "   •   ";
                Component paddedComp = RadioFonts.styled(paddedStr, fontId);
                int paddedW = Math.max(1, font.width(paddedComp));
                int scrollPx = (int) ((System.currentTimeMillis() / 32L) % paddedW);

                gui.pose().popPose();
                gui.enableScissor(scX1, scY1, scX2, scY2);
                gui.pose().pushPose();
                gui.pose().translate(bounds.x() + boxLocalX * scale, bounds.y() + localSubY * scale, 0);
                gui.pose().scale(scale * subScale, scale * subScale, 1.0f);
                if (mcFont) {
                    gui.drawString(font, paddedComp, -scrollPx, 0, subColor, true);
                    gui.drawString(font, paddedComp, -scrollPx + paddedW, 0, subColor, true);
                } else {
                    RadioFonts.drawOutlinedSmooth(gui, font, paddedComp, -scrollPx, 0, subColor, aInt);
                    RadioFonts.drawOutlinedSmooth(gui, font, paddedComp, -scrollPx + paddedW, 0, subColor, aInt);
                }
                gui.pose().popPose();
                gui.disableScissor();
                return bounds;
            }
        }

        gui.pose().popPose();
        return bounds;
    }

    private static void drawLogo(GuiGraphics gui, @Nullable RadioIconCache.CachedIcon icon,
                                 int lx, int ly, int logoW, int logoH, float alpha, int aInt,
                                 int titleColor, Font font, ResourceLocation fontId) {
        if (icon != null) {
            gui.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
            try {
                gui.blit(icon.location(), lx, ly, 0, 0, logoW, logoH, logoW, logoH);
            } finally {
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                RenderSystem.disableBlend();
            }
        } else {
            gui.fill(lx, ly, lx + logoW, ly + logoH, (aInt << 24) | 0x001E2838);
            gui.renderOutline(lx, ly, logoW, logoH, (aInt << 24) | 0x004E8DD8);
            Component badge = RadioFonts.styled("FM", fontId);
            gui.drawString(font, badge, lx + (logoW - font.width(badge)) / 2, ly + (logoH - font.lineHeight) / 2 + 1, titleColor, false);
        }
    }

    public static HudBounds computeBounds(int guiW, int guiH, boolean editorPreview) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        RadioConfig.Settings s = RadioConfig.getSettings();
        HudContent content = resolveContent(editorPreview);
        if (content == null) {
            return computeBoundsFromSize(guiW, guiH, 100, 32, s.hudScale);
        }

        boolean compact = RadioConfig.HUD_LAYOUT_COMPACT.equalsIgnoreCase(s.hudLayout);
        boolean drawCard = s.hudBackground;
        ResourceLocation fontId = RadioFonts.resolveHudFont();
        Component titleComp = RadioFonts.styled(content.title(), fontId);
        Component subComp = content.sub().isEmpty() ? Component.empty() : RadioFonts.styled(content.sub(), fontId);

        int logoW = 0;
        int logoH = 0;
        float maxBox = compact ? LOGO_MAX_BOX_COMPACT : LOGO_MAX_BOX_STACKED;
        if (s.hudShowLogo) {
            if (content.station() != null && content.station().type() != RadioStation.StationType.OFF) {
                RadioIconCache.CachedIcon icon = RadioIconCache.getOrRequest(content.station().logoSource());
                if (icon != null) {
                    float iscale = Math.min(maxBox / Math.max(1, icon.width()), maxBox / Math.max(1, icon.height()));
                    logoW = Math.max(1, Math.round(icon.width() * iscale));
                    logoH = Math.max(1, Math.round(icon.height() * iscale));
                }
            } else if (editorPreview && content.isPreviewFallback()) {
                logoW = Math.round(maxBox);
                logoH = Math.round(maxBox);
            }
        }

        float subScale = 0.86f;
        int titleW = font.width(titleComp);
        int subDisplayW = content.sub().isEmpty() ? 0 : Math.min(Math.round(MAX_MARQUEE_WIDTH * subScale), Math.round(font.width(subComp) * subScale));

        int textBlockW = Math.max(36, Math.max(titleW, subDisplayW));
        int textBlockH = font.lineHeight + 1;
        if (s.hudShowTrack && !content.sub().isEmpty()) {
            textBlockH += Math.round(font.lineHeight * subScale) + 2;
        }

        int padX = drawCard ? CARD_PAD_X : 0;
        int padY = drawCard ? CARD_PAD_Y : 0;
        int unscaledW;
        int unscaledH;
        if (compact) {
            unscaledW = logoW + (logoW > 0 ? 6 : 0) + textBlockW + padX * 2;
            unscaledH = Math.max(logoH, textBlockH) + padY * 2;
        } else {
            unscaledW = Math.max(logoW, textBlockW) + padX * 2;
            unscaledH = (logoH > 0 ? logoH + 3 : 0) + textBlockH + padY * 2;
        }
        return computeBoundsFromSize(guiW, guiH, unscaledW, unscaledH, s.hudScale);
    }

    private static HudBounds computeBoundsFromSize(int guiW, int guiH, int unscaledW, int unscaledH, float rawScale) {
        RadioConfig.Settings s = RadioConfig.getSettings();
        float scale = Math.max(0.5f, Math.min(2.0f, rawScale));
        int w = Math.max(16, Math.round(unscaledW * scale));
        int h = Math.max(12, Math.round(unscaledH * scale));
        String align = resolveAlign(s.hudAlign, s.hudX);

        int anchorX = Math.round(s.hudX * guiW);
        int anchorY = Math.round(s.hudY * guiH);
        int x = switch (align) {
            case RadioConfig.HUD_ALIGN_LEFT -> anchorX;
            case RadioConfig.HUD_ALIGN_RIGHT -> anchorX - w;
            default -> anchorX - w / 2;
        };
        int y = anchorY;

        x = Math.max(4, Math.min(Math.max(4, guiW - w - 4), x));
        y = Math.max(4, Math.min(Math.max(4, guiH - h - 4), y));
        return new HudBounds(x, y, w, h, align, unscaledW, unscaledH, scale);
    }

    public static String resolveAlign(String setting, float hudX) {
        if (setting != null) {
            String low = setting.toLowerCase(Locale.ROOT);
            if (RadioConfig.HUD_ALIGN_LEFT.equals(low)) return RadioConfig.HUD_ALIGN_LEFT;
            if (RadioConfig.HUD_ALIGN_RIGHT.equals(low)) return RadioConfig.HUD_ALIGN_RIGHT;
            if (RadioConfig.HUD_ALIGN_CENTER.equals(low)) return RadioConfig.HUD_ALIGN_CENTER;
        }
        if (hudX < 0.30f) return RadioConfig.HUD_ALIGN_LEFT;
        if (hudX > 0.70f) return RadioConfig.HUD_ALIGN_RIGHT;
        return RadioConfig.HUD_ALIGN_CENTER;
    }

    private static int alignedX(int containerW, int itemW, String align) {
        return switch (align) {
            case RadioConfig.HUD_ALIGN_LEFT -> 0;
            case RadioConfig.HUD_ALIGN_RIGHT -> Math.max(0, containerW - itemW);
            default -> Math.max(0, (containerW - itemW) / 2);
        };
    }

    @Nullable
    private static HudContent resolveContent(boolean editorPreview) {
        RadioManager mgr = RadioManager.get();
        RadioStation station = mgr.getActiveStation();
        RadioAudioEngine engine = mgr.getAudioEngine();
        boolean showTrack = RadioConfig.getSettings().hudShowTrack;

        if (station == null || (editorPreview && station.type() == RadioStation.StationType.OFF)) {
            if (editorPreview) {
                return new HudContent(station, "Flash FM", showTrack ? "Gorillaz - DARE" : "", true);
            }
            return null;
        }

        String title = displayStationName(station);
        String sub = "";
        if (showTrack) {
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
        }
        return new HudContent(station, title, sub, false);
    }

    static String displayStationName(RadioStation station) {
        return switch (station.type()) {
            case OFF -> Component.translatable("gtaradio.station.off").getString();
            case SELF_RADIO -> Component.translatable("gtaradio.station.self_radio").getString();
            case SETTINGS -> Component.translatable("gtaradio.station.settings").getString();
            case GAME_SELECTOR -> Component.translatable("gtaradio.station.game_selector").getString();
            default -> station.name();
        };
    }
}
