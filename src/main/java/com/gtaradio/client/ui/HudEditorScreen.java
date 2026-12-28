package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.ModernWidgets.ModernButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Interactive drag-and-drop visual editor for the radio HUD overlay (Always On & Toast).
 * - Drag the preview block anywhere on screen with center-snap guides.
 * - Scroll mouse wheel or use -/+ buttons to adjust scale (50%..200%).
 * - Cycle font, alignment, layout (Stacked / Compact), and background card (Off / Card).
 */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private boolean dragging = false;
    private double dragOffsetX = 0.0;
    private double dragOffsetY = 0.0;
    private boolean snappedCenter = false;
    private RadioHudOverlay.HudBounds lastBounds;

    public HudEditorScreen(Screen parent) {
        super(Component.translatable("gtaradio.hud_editor.title"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        RadioConfig.Settings s = RadioConfig.getSettings();
        int barW = Math.min(this.width - 16, 480);
        int barH = 56;
        int barX = (this.width - barW) / 2;
        int barY = this.height - barH - 8;
        int row1Y = barY + 6;
        int row2Y = barY + 30;

        String fontKey = s.hudFont.toLowerCase(Locale.ROOT);
        String alignKey = s.hudAlign.toLowerCase(Locale.ROOT);
        String layoutKey = s.hudLayout.toLowerCase(Locale.ROOT);
        int pct = Math.round(s.hudScale * 100.0f);

        // Row 1: Font | Align | Layout | Background Card
        int innerW = barW - 16;
        int gap = 5;
        int x1 = barX + 8;
        int fontW = Math.round(innerW * 0.30f);
        int alignW = Math.round(innerW * 0.23f);
        int layoutW = Math.round(innerW * 0.26f);
        int bgW = innerW - fontW - alignW - layoutW - gap * 3;

        addRenderableWidget(new ModernButton(
                x1, row1Y, fontW, 20,
                Component.translatable("gtaradio.config.hud_font", Component.translatable("gtaradio.config.hud_font." + fontKey)),
                b -> {
                    s.hudFont = switch (fontKey) {
                        case RadioConfig.HUD_FONT_AUTO -> RadioConfig.HUD_FONT_GTA_CONDENSED;
                        case RadioConfig.HUD_FONT_GTA_CONDENSED -> RadioConfig.HUD_FONT_GTA_SANS;
                        case RadioConfig.HUD_FONT_GTA_SANS -> RadioConfig.HUD_FONT_MINECRAFT;
                        default -> RadioConfig.HUD_FONT_AUTO;
                    };
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                },
                false
        ));
        x1 += fontW + gap;

        addRenderableWidget(new ModernButton(
                x1, row1Y, alignW, 20,
                Component.translatable("gtaradio.config.hud_align", Component.translatable("gtaradio.config.hud_align." + alignKey)),
                b -> {
                    s.hudAlign = switch (alignKey) {
                        case RadioConfig.HUD_ALIGN_AUTO -> RadioConfig.HUD_ALIGN_LEFT;
                        case RadioConfig.HUD_ALIGN_LEFT -> RadioConfig.HUD_ALIGN_CENTER;
                        case RadioConfig.HUD_ALIGN_CENTER -> RadioConfig.HUD_ALIGN_RIGHT;
                        default -> RadioConfig.HUD_ALIGN_AUTO;
                    };
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                },
                false
        ));
        x1 += alignW + gap;

        addRenderableWidget(new ModernButton(
                x1, row1Y, layoutW, 20,
                Component.translatable("gtaradio.config.hud_layout", Component.translatable("gtaradio.config.hud_layout." + layoutKey)),
                b -> {
                    s.hudLayout = RadioConfig.HUD_LAYOUT_STACKED.equalsIgnoreCase(layoutKey)
                            ? RadioConfig.HUD_LAYOUT_COMPACT
                            : RadioConfig.HUD_LAYOUT_STACKED;
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                },
                false
        ));
        x1 += layoutW + gap;

        addRenderableWidget(new ModernButton(
                x1, row1Y, bgW, 20,
                Component.translatable("gtaradio.config.hud_bg", Component.translatable(s.hudBackground ? "gtaradio.config.on" : "gtaradio.config.off")),
                b -> {
                    s.hudBackground = !s.hudBackground;
                    RadioConfig.saveSettings();
                    RadioSoundManager.playHover();
                    rebuildWidgets();
                },
                false
        ));

        // Row 2: Scale - | XX% | + | Reset | Done
        int x2 = barX + 8;
        addRenderableWidget(new ModernButton(x2, row2Y, 26, 20, Component.literal("−"), b -> adjustScale(-0.05f), false));
        x2 += 29;

        ModernButton pctBtn = new ModernButton(x2, row2Y, 48, 20, Component.literal(pct + "%"), b -> adjustScale(0.0f), false);
        pctBtn.active = false;
        addRenderableWidget(pctBtn);
        x2 += 51;

        addRenderableWidget(new ModernButton(x2, row2Y, 26, 20, Component.literal("+"), b -> adjustScale(0.05f), false));

        int doneW = 92;
        int resetW = 86;
        int doneX = barX + barW - 8 - doneW;
        int resetX = doneX - 6 - resetW;

        addRenderableWidget(new ModernButton(
                resetX, row2Y, resetW, 20,
                Component.translatable("gtaradio.hud_editor.reset"),
                b -> {
                    RadioConfig.Settings def = new RadioConfig.Settings();
                    s.hudX = def.hudX;
                    s.hudY = def.hudY;
                    s.hudScale = def.hudScale;
                    s.hudFont = def.hudFont;
                    s.hudAlign = def.hudAlign;
                    s.hudLayout = def.hudLayout;
                    s.hudBackground = def.hudBackground;
                    RadioConfig.saveSettings();
                    RadioSoundManager.playSelect();
                    rebuildWidgets();
                },
                false
        ));

        addRenderableWidget(new ModernButton(
                doneX, row2Y, doneW, 20,
                Component.translatable("gtaradio.config.done"),
                b -> this.onClose(),
                true
        ));
    }

    private void adjustScale(float delta) {
        RadioConfig.Settings s = RadioConfig.getSettings();
        if (delta == 0.0f) {
            s.hudScale = 1.0f;
        } else {
            s.hudScale = Math.round(Math.max(0.5f, Math.min(2.0f, s.hudScale + delta)) * 20.0f) / 20.0f;
        }
        RadioConfig.saveSettings();
        RadioSoundManager.playHover();
        rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && lastBounds != null) {
            int pad = 10;
            if (mouseX >= lastBounds.x() - pad && mouseX <= lastBounds.x() + lastBounds.width() + pad
                    && mouseY >= lastBounds.y() - pad && mouseY <= lastBounds.y() + lastBounds.height() + pad) {
                dragging = true;
                RadioConfig.Settings s = RadioConfig.getSettings();
                float anchorX = s.hudX * this.width;
                float anchorY = s.hudY * this.height;
                dragOffsetX = mouseX - anchorX;
                dragOffsetY = mouseY - anchorY;
                return true;
            }
            if (mouseY < this.height - 68) {
                dragging = true;
                dragOffsetX = 0.0;
                dragOffsetY = lastBounds.height() / 2.0;
                updateAnchorFromMouse(mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && button == 0) {
            updateAnchorFromMouse(mouseX, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            dragging = false;
            snappedCenter = false;
            RadioConfig.saveSettings();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            adjustScale(scrollY > 0 ? 0.05f : -0.05f);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void updateAnchorFromMouse(double mouseX, double mouseY) {
        RadioConfig.Settings s = RadioConfig.getSettings();
        float targetX = (float) (mouseX - dragOffsetX);
        float targetY = (float) (mouseY - dragOffsetY);

        if (Math.abs(targetX - this.width / 2.0f) <= 8.0f) {
            targetX = this.width / 2.0f;
            snappedCenter = true;
        } else {
            snappedCenter = false;
        }

        s.hudX = Math.max(0.01f, Math.min(0.99f, targetX / Math.max(1, this.width)));
        s.hudY = Math.max(0.01f, Math.min(0.84f, targetY / Math.max(1, this.height)));
        RadioConfig.markDirty();
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        gui.fill(0, 0, this.width, this.height, 0x44080B10);

        if (dragging) {
            int thirdX1 = this.width / 3;
            int thirdX2 = (this.width * 2) / 3;
            int midY = this.height / 2;
            gui.fill(thirdX1, 0, thirdX1 + 1, this.height, 0x22FFFFFF);
            gui.fill(thirdX2, 0, thirdX2 + 1, this.height, 0x22FFFFFF);
            gui.fill(0, midY, this.width, midY + 1, 0x22FFFFFF);
            int centerLineColor = snappedCenter ? 0xCC4E8DD8 : 0x33FFFFFF;
            gui.fill(this.width / 2, 0, this.width / 2 + 1, this.height, centerLineColor);
        }

        // Helper pill above bottom dock
        Component title = RadioFonts.styled(this.title.getString(), RadioFonts.GTA_SANS);
        Component hint = RadioFonts.styled(Component.translatable("gtaradio.hud_editor.hint").getString(), RadioFonts.GTA_SANS);
        int pillW = Math.max(this.font.width(title), this.font.width(hint)) + 28;
        int pillX = (this.width - pillW) / 2;
        int pillY = Math.max(6, this.height - 98);
        gui.fill(pillX, pillY, pillX + pillW, pillY + 28, 0xCC0E131B);
        gui.renderOutline(pillX, pillY, pillW, 28, 0x44FFFFFF);
        gui.drawString(this.font, title, (this.width - this.font.width(title)) / 2, pillY + 4, 0xFFFFFFFF, false);
        gui.drawString(this.font, hint, (this.width - this.font.width(hint)) / 2, pillY + 15, ModernWidgets.TEXT_MUTED, false);

        // Live 1:1 HUD preview
        RadioHudOverlay.HudBounds b = RadioHudOverlay.renderHud(gui, 1.0f, true);
        this.lastBounds = b;

        // Selection frame + corner handles
        int pad = 4;
        int x1 = b.x() - pad;
        int y1 = b.y() - pad;
        int x2 = b.x() + b.width() + pad;
        int y2 = b.y() + b.height() + pad;
        int frameColor = dragging ? 0xFF7CB4F8 : 0xCC4E8DD8;
        gui.fill(x1, y1, x2, y2, 0x184E8DD8);
        gui.renderOutline(x1, y1, x2 - x1, y2 - y1, frameColor);
        gui.fill(x1 - 1, y1 - 1, x1 + 3, y1 + 3, 0xFFFFFFFF);
        gui.fill(x2 - 3, y1 - 1, x2 + 1, y1 + 3, 0xFFFFFFFF);
        gui.fill(x1 - 1, y2 - 3, x1 + 3, y2 + 1, 0xFFFFFFFF);
        gui.fill(x2 - 3, y2 - 3, x2 + 1, y2 + 1, 0xFFFFFFFF);

        // Bottom 2-row dock backdrop
        int barW = Math.min(this.width - 16, 480);
        int barH = 56;
        int barX = (this.width - barW) / 2;
        int barY = this.height - barH - 8;
        gui.fill(barX, barY, barX + barW, barY + barH, 0xE60C1016);
        gui.renderOutline(barX, barY, barW, barH, 0x55FFFFFF);

        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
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
