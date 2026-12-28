package com.gtaradio.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * 100% flat/dark modern 0..100% slider widget (zero vanilla grey textures).
 */
public class PercentageSliderWidget extends AbstractSliderButton {
    private static final int VALUE_TEXT_COLOR = 0xFF7CB4F8;
    private static final int TRACK_BG = 0xFF252E3D;
    private static final int TRACK_FILL = 0xFF4E8DD8;
    private static final int THUMB_COLOR = 0xFFFFFFFF;

    private final String labelText;
    private final DoubleFunction<Component> labelFactory;
    private final DoubleConsumer onChanged;
    private final Runnable onReleased;

    public PercentageSliderWidget(int x, int y, int width, int height,
                                  double initialValue,
                                  DoubleFunction<Component> labelFactory,
                                  DoubleConsumer onChanged,
                                  Runnable onReleased) {
        this(x, y, width, height, initialValue, null, labelFactory, onChanged, onReleased);
    }

    public PercentageSliderWidget(int x, int y, int width, int height,
                                  double initialValue,
                                  String labelText,
                                  DoubleFunction<Component> labelFactory,
                                  DoubleConsumer onChanged,
                                  Runnable onReleased) {
        super(x, y, width, height, Component.empty(), Math.max(0.0, Math.min(1.0, initialValue)));
        this.labelText = labelText;
        this.labelFactory = labelFactory;
        this.onChanged = onChanged;
        this.onReleased = onReleased;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        double rounded = Math.round(this.value * 100.0) / 100.0;
        setMessage(labelFactory.apply(rounded));
    }

    @Override
    protected void applyValue() {
        double rounded = Math.round(this.value * 100.0) / 100.0;
        onChanged.accept(rounded);
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        if (onReleased != null) {
            onReleased.run();
        }
    }

    @Override
    public void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int x1 = this.getX();
        int y1 = this.getY();
        int x2 = x1 + this.width;
        int y2 = y1 + this.height;
        boolean hovered = this.isHoveredOrFocused() && this.active;

        int fill = !this.active ? ModernWidgets.FILL_INACTIVE : (hovered ? ModernWidgets.FILL_HOVER : ModernWidgets.FILL_DEFAULT);
        int border = !this.active ? ModernWidgets.BORDER_INACTIVE : (hovered ? ModernWidgets.BORDER_HOVER : ModernWidgets.BORDER_DEFAULT);

        gui.fill(x1, y1, x2, y2, fill);
        gui.renderOutline(x1, y1, this.width, this.height, border);

        // Label (left) & percentage readout (right) in the upper half of the row
        String pctStr = Math.round(this.value * 100.0) + "%";
        int pctW = font.width(pctStr);
        int textY = y1 + 3;

        String rawLabel = labelText != null ? labelText : extractLabelFallback(this.getMessage().getString());
        int maxLabelW = Math.max(20, this.width - pctW - 22);
        String displayLabel = ModernWidgets.ellipsize(font, rawLabel, maxLabelW);

        int labelCol = this.active ? (hovered ? ModernWidgets.TEXT_BRIGHT : ModernWidgets.TEXT_PRIMARY) : ModernWidgets.TEXT_DISABLED;
        int valueCol = this.active ? VALUE_TEXT_COLOR : ModernWidgets.TEXT_DISABLED;
        gui.drawString(font, displayLabel, x1 + 8, textY, labelCol, false);
        gui.drawString(font, pctStr, x2 - pctW - 8, textY, valueCol, false);

        // Thin modern track near bottom + blue fill + crisp white thumb
        int trackX1 = x1 + 8;
        int trackX2 = x2 - 8;
        int trackW = Math.max(10, trackX2 - trackX1);
        int trackY = y2 - 5;
        int trackH = 3;

        gui.fill(trackX1, trackY, trackX2, trackY + trackH, TRACK_BG);
        double clamped = Math.max(0.0, Math.min(1.0, this.value));
        int thumbCenterX = trackX1 + (int) Math.round(clamped * trackW);
        if (thumbCenterX > trackX1) {
            gui.fill(trackX1, trackY, thumbCenterX, trackY + trackH, this.active ? TRACK_FILL : 0xFF36404F);
        }

        int thumbX1 = Math.max(trackX1 - 1, Math.min(trackX2 - 3, thumbCenterX - 2));
        gui.fill(thumbX1, trackY - 2, thumbX1 + 4, trackY + trackH + 2, this.active ? THUMB_COLOR : 0xFF707A88);
    }

    private static String extractLabelFallback(String full) {
        int colon = Math.max(full.lastIndexOf(':'), full.lastIndexOf('\uFF1A'));
        if (colon > 0) {
            return ModernWidgets.stripTrailingColon(full.substring(0, colon));
        }
        return full;
    }
}
