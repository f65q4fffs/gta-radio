package com.gtaradio.client.ui;

import com.gtaradio.GtaRadioMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 100% flat/dark modern UI widgets (zero vanilla grey Minecraft button textures)
 * shared by GtaRadioConfigScreen and StationManagerScreen.
 */
public final class ModernWidgets {
    public static final int FILL_DEFAULT = 0xFF161B24;
    public static final int FILL_HOVER = 0xFF1F2735;
    public static final int FILL_INACTIVE = 0xFF0F131A;
    public static final int BORDER_DEFAULT = 0xFF2C3648;
    public static final int BORDER_HOVER = 0xFF4E8DD8;
    public static final int BORDER_INACTIVE = 0xFF1E242E;

    public static final int PRIMARY_FILL = 0xFF3B77C2;
    public static final int PRIMARY_HOVER = 0xFF4E8DD8;
    public static final int PRIMARY_BORDER = 0xFF5E9FE8;

    public static final int TAB_ACTIVE_FILL = 0xFF161E2B;
    public static final int TAB_HOVER_FILL = 0xFF121822;
    public static final int ACCENT_BLUE = 0xFF4E8DD8;

    public static final int TEXT_PRIMARY = 0xFFE6EDF3;
    public static final int TEXT_BRIGHT = 0xFFFFFFFF;
    public static final int TEXT_MUTED = 0xFFA8B3C2;
    public static final int TEXT_DISABLED = 0xFF5A6577;

    public static final int PILL_ON_BG = 0xFF2EA043;
    public static final int PILL_ON_TEXT = 0xFFFFFFFF;
    public static final int PILL_OFF_BG = 0xFF36404F;
    public static final int PILL_OFF_TEXT = 0xFFC4CCD6;
    public static final int PILL_VALUE_BG = 0xFF274B7A;
    public static final int PILL_VALUE_TEXT = 0xFFE6F0FF;

    private ModernWidgets() {
    }

    /**
     * Strips trailing colon/spaces from translatable format keys invoked with ""
     * (e.g. "Active game: " or "Jeu actif : " -> "Active game" / "Jeu actif").
     */
    public static String stripTrailingColon(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        while (!s.isEmpty()) {
            char c = s.charAt(s.length() - 1);
            if (c == ':' || c == '\uFF1A' || c == '%' || c == '\uFF05' || Character.isWhitespace(c)) {
                s = s.substring(0, s.length() - 1);
            } else {
                break;
            }
        }
        return s;
    }

    static String ellipsize(Font font, String text, int maxWidth) {
        if (maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int ellW = font.width("...");
        if (maxWidth <= ellW) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellW) + "...";
    }

    /**
     * Flat dark button with crisp 1 px border and optional GTA-blue primary styling.
     */
    public static class ModernButton extends Button {
        private final boolean primary;
        @Nullable
        private final Integer customFill;
        @Nullable
        private final Integer customHoverFill;
        @Nullable
        private final Integer customBorder;
        @Nullable
        private final Integer customTextColor;

        public ModernButton(int x, int y, int width, int height,
                            Component message, OnPress onPress, boolean primary) {
            this(x, y, width, height, message, onPress, primary, null, null, null, null);
        }

        public ModernButton(int x, int y, int width, int height,
                            Component message, OnPress onPress, boolean primary,
                            @Nullable Integer customFill,
                            @Nullable Integer customHoverFill,
                            @Nullable Integer customBorder,
                            @Nullable Integer customTextColor) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.primary = primary;
            this.customFill = customFill;
            this.customHoverFill = customHoverFill;
            this.customBorder = customBorder;
            this.customTextColor = customTextColor;
        }

        @Override
        protected void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x1 = this.getX();
            int y1 = this.getY();
            int x2 = x1 + this.width;
            int y2 = y1 + this.height;
            boolean hovered = this.isHoveredOrFocused() && this.active;

            int fill;
            int border;
            int textCol;
            if (!this.active) {
                fill = FILL_INACTIVE;
                border = BORDER_INACTIVE;
                textCol = TEXT_DISABLED;
            } else if (primary) {
                fill = hovered ? PRIMARY_HOVER : PRIMARY_FILL;
                border = hovered ? 0xFF7CB4F8 : PRIMARY_BORDER;
                textCol = TEXT_BRIGHT;
            } else {
                fill = hovered
                        ? (customHoverFill != null ? customHoverFill : FILL_HOVER)
                        : (customFill != null ? customFill : FILL_DEFAULT);
                border = hovered
                        ? BORDER_HOVER
                        : (customBorder != null ? customBorder : BORDER_DEFAULT);
                textCol = customTextColor != null
                        ? customTextColor
                        : (hovered ? TEXT_BRIGHT : TEXT_PRIMARY);
            }

            gui.fill(x1, y1, x2, y2, fill);
            gui.renderOutline(x1, y1, this.width, this.height, border);

            String label = ellipsize(font, this.getMessage().getString(), this.width - 8);
            int tx = x1 + (this.width - font.width(label)) / 2;
            int ty = y1 + (this.height - font.lineHeight) / 2 + 1;
            gui.drawString(font, label, tx, ty, textCol, false);
        }
    }

    /**
     * Sidebar navigation tab button with left 3 px GTA-blue accent bar and ItemStack icon.
     */
    public static class ModernTabButton extends Button {
        private final ItemStack icon;
        private final boolean selected;

        public ModernTabButton(int x, int y, int width, int height,
                               Component message, @Nullable Item iconItem,
                               boolean selected, OnPress onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.icon = iconItem != null ? new ItemStack(iconItem) : ItemStack.EMPTY;
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x1 = this.getX();
            int y1 = this.getY();
            int x2 = x1 + this.width;
            int y2 = y1 + this.height;
            boolean hovered = this.isHoveredOrFocused();

            if (selected) {
                gui.fill(x1, y1, x2, y2, TAB_ACTIVE_FILL);
                gui.fill(x1, y1, x1 + 3, y2, ACCENT_BLUE);
            } else if (hovered) {
                gui.fill(x1, y1, x2, y2, TAB_HOVER_FILL);
            }

            int textStartX = x1 + 10;
            if (!icon.isEmpty()) {
                int iy = y1 + (this.height - 16) / 2;
                gui.renderItem(icon, x1 + 7, iy);
                textStartX = x1 + 27;
            }

            int maxW = Math.max(8, x2 - textStartX - 6);
            String label = ellipsize(font, this.getMessage().getString(), maxW);
            int ty = y1 + (this.height - font.lineHeight) / 2 + 1;
            int textCol = selected ? TEXT_BRIGHT : (hovered ? TEXT_PRIMARY : TEXT_MUTED);
            gui.drawString(font, label, textStartX, ty, textCol, false);
        }
    }

    /**
     * Flat settings row with left-aligned label and right-aligned colored pill badge.
     */
    public static class ModernToggleRow extends Button {
        private final Component label;
        private final Component badge;
        private final int badgeBg;
        private final int badgeTextColor;

        public ModernToggleRow(int x, int y, int width, int height,
                               Component label, Component badge,
                               int badgeBg, int badgeTextColor,
                               OnPress onPress) {
            super(x, y, width, height, Component.empty(), onPress, DEFAULT_NARRATION);
            this.label = label;
            this.badge = badge;
            this.badgeBg = badgeBg;
            this.badgeTextColor = badgeTextColor;
        }

        public static ModernToggleRow boolRow(int x, int y, int width, int height,
                                              String labelText, boolean value,
                                              Component onText, Component offText,
                                              OnPress onPress) {
            return new ModernToggleRow(
                    x, y, width, height,
                    Component.literal(labelText),
                    value ? onText : offText,
                    value ? PILL_ON_BG : PILL_OFF_BG,
                    value ? PILL_ON_TEXT : PILL_OFF_TEXT,
                    onPress
            );
        }

        public static ModernToggleRow valueRow(int x, int y, int width, int height,
                                               String labelText, Component valueBadge,
                                               OnPress onPress) {
            return new ModernToggleRow(
                    x, y, width, height,
                    Component.literal(labelText),
                    valueBadge,
                    PILL_VALUE_BG,
                    PILL_VALUE_TEXT,
                    onPress
            );
        }

        @Override
        protected void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x1 = this.getX();
            int y1 = this.getY();
            int x2 = x1 + this.width;
            int y2 = y1 + this.height;
            boolean hovered = this.isHoveredOrFocused() && this.active;

            int fill = !this.active ? FILL_INACTIVE : (hovered ? FILL_HOVER : FILL_DEFAULT);
            int border = !this.active ? BORDER_INACTIVE : (hovered ? BORDER_HOVER : BORDER_DEFAULT);
            int labelColor = !this.active ? TEXT_DISABLED : (hovered ? TEXT_BRIGHT : TEXT_PRIMARY);

            gui.fill(x1, y1, x2, y2, fill);
            gui.renderOutline(x1, y1, this.width, this.height, border);

            // Right-aligned pill badge
            String rawBadge = badge.getString();
            int maxPillW = Math.max(28, (this.width - 24) / 2);
            String badgeStr = ellipsize(font, rawBadge, maxPillW - 10);
            int pillW = Math.max(28, font.width(badgeStr) + 10);
            int pillH = Math.min(this.height - 6, 13);
            int pillX = x2 - pillW - 6;
            int pillY = y1 + (this.height - pillH) / 2;

            int pBg = this.active ? badgeBg : 0xFF232934;
            int pTxt = this.active ? badgeTextColor : TEXT_DISABLED;
            gui.fill(pillX, pillY, pillX + pillW, pillY + pillH, pBg);
            gui.drawString(
                    font,
                    badgeStr,
                    pillX + (pillW - font.width(badgeStr)) / 2,
                    pillY + (pillH - font.lineHeight) / 2 + 1,
                    pTxt,
                    false
            );

            // Left-aligned label
            int maxLabelW = Math.max(20, pillX - (x1 + 8) - 8);
            String labelStr = ellipsize(font, label.getString(), maxLabelW);
            gui.drawString(
                    font,
                    labelStr,
                    x1 + 8,
                    y1 + (this.height - font.lineHeight) / 2 + 1,
                    labelColor,
                    false
            );
        }
    }

    /**
     * Visual game card displaying the bundled 256x256 GTA logo PNG with crisp active blue border.
     */
    public static class GameCardButton extends Button {
        private static final int CARD_ACTIVE_FILL = 0xFF1E2838;
        private static final Map<String, Boolean> LOGO_EXISTS_CACHE = new ConcurrentHashMap<>();

        private final String packId;
        private final String displayName;
        private final boolean selected;
        @Nullable
        private final ResourceLocation logoLocation;

        public GameCardButton(int x, int y, int width, int height,
                              String packId, String displayName,
                              boolean selected, OnPress onPress) {
            super(x, y, width, height, Component.literal(displayName), onPress, DEFAULT_NARRATION);
            this.packId = packId;
            this.displayName = displayName;
            this.selected = selected;
            this.logoLocation = resolveGameLogo(packId);
        }

        public static void clearLogoCache() {
            LOGO_EXISTS_CACHE.clear();
        }

        @Nullable
        private static ResourceLocation resolveGameLogo(String packId) {
            if (packId == null || packId.isBlank()) {
                return null;
            }
            String slug = packId.toLowerCase(Locale.ROOT);
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "textures/games/" + slug + ".png");
            boolean exists = LOGO_EXISTS_CACHE.computeIfAbsent(slug, k -> {
                Minecraft mc = Minecraft.getInstance();
                return mc != null && mc.getResourceManager() != null && mc.getResourceManager().getResource(loc).isPresent();
            });
            return exists ? loc : null;
        }

        @Override
        protected void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int x1 = this.getX();
            int y1 = this.getY();
            int x2 = x1 + this.width;
            int y2 = y1 + this.height;
            boolean hovered = this.isHoveredOrFocused() && this.active;

            int fill = selected ? CARD_ACTIVE_FILL : (hovered ? FILL_HOVER : FILL_DEFAULT);
            gui.fill(x1, y1, x2, y2, fill);

            if (selected) {
                gui.renderOutline(x1, y1, this.width, this.height, ACCENT_BLUE);
                gui.renderOutline(x1 + 1, y1 + 1, this.width - 2, this.height - 2, 0xCC4E8DD8);
                // Small active blue indicator dot top-right
                gui.fill(x2 - 8, y1 + 4, x2 - 4, y1 + 8, ACCENT_BLUE);
            } else {
                gui.renderOutline(x1, y1, this.width, this.height, hovered ? BORDER_HOVER : BORDER_DEFAULT);
            }

            // Centered 256x256 logo in upper card area
            int labelAreaH = 16;
            int availW = Math.max(16, this.width - 14);
            int availH = Math.max(16, this.height - labelAreaH - 10);
            int logoSize = Math.min(availW, availH);
            int lx = x1 + (this.width - logoSize) / 2;
            int ly = y1 + 6 + (availH - logoSize) / 2;

            if (logoLocation != null) {
                gui.flush();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                try {
                    gui.blit(logoLocation, lx, ly, logoSize, logoSize, 0.0f, 0.0f, 256, 256, 256, 256);
                } finally {
                    RenderSystem.disableBlend();
                }
            } else {
                // Clean monogram fallback for custom M3U groups
                String mono = displayName.length() <= 4 ? displayName.toUpperCase(Locale.ROOT)
                        : displayName.substring(0, 3).toUpperCase(Locale.ROOT);
                Component monoComp = RadioFonts.styled(mono, RadioFonts.GTA_CONDENSED);
                gui.drawString(font, monoComp, x1 + (this.width - font.width(monoComp)) / 2,
                        y1 + (availH - font.lineHeight) / 2 + 5, TEXT_MUTED, false);
            }

            // Bottom label in crisp GTA Sans
            String shortName = ellipsize(font, displayName, this.width - 8);
            Component nameComp = RadioFonts.styled(shortName, RadioFonts.GTA_SANS);
            int nw = font.width(nameComp);
            float nScale = nw > (this.width - 8) ? Math.max(0.70f, (this.width - 8.0f) / nw) : 0.86f;
            gui.pose().pushPose();
            gui.pose().translate(x1 + this.width / 2.0f, y2 - 12.0f, 0);
            gui.pose().scale(nScale, nScale, 1.0f);
            gui.drawString(font, nameComp, -nw / 2, 0, selected ? TEXT_BRIGHT : (hovered ? TEXT_PRIMARY : TEXT_MUTED), false);
            gui.pose().popPose();
        }
    }
}
