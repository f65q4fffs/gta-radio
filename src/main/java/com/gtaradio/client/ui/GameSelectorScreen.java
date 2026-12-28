package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.ModernWidgets.GameCardButton;
import com.gtaradio.client.ui.ModernWidgets.ModernButton;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Visual 4-column game radio selector grid displaying Server Radio (when connected),
 * all official GTA game packs with their bundled 256x256 logos, and My Radio.
 * Does NOT pause Minecraft music/radio while open.
 */
public class GameSelectorScreen extends Screen {
    private static final int PANEL_BG = 0xEE10141B;
    private static final int BORDER_COLOR = 0x55FFFFFF;
    private static final int DIVIDER_COLOR = 0x2AFFFFFF;
    private static final int HEADER_H = 38;
    private static final int FOOTER_H = 36;
    private static final int LOCK_BAR_H = 22;
    private static final int CARD_GAP = 8;

    private static final int LOCK_BAR_BG = 0x33D29922;
    private static final int LOCK_BAR_BORDER = 0x99D29922;
    private static final int LOCK_BAR_TEXT = 0xFFF2D078;

    @Nullable
    private final Screen parent;

    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int gridX;
    private int gridY;
    private int gridW;
    private int gridH;
    private int scrollY = 0;
    private int maxScrollY = 0;

    private final List<GameCardButton> cardWidgets = new ArrayList<>();
    private final List<Integer> cardBaseY = new ArrayList<>();
    private final List<Boolean> cardLocked = new ArrayList<>();

    public GameSelectorScreen(@Nullable Screen parent) {
        super(Component.translatable("gtaradio.games.title"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        cardWidgets.clear();
        cardBaseY.clear();
        cardLocked.clear();

        RadioManager mgr = RadioManager.get();
        boolean serverLocked = mgr.isServerLocked();

        panelW = Math.min(548, Math.max(300, this.width - 24));
        panelH = Math.min(358, Math.max(204, this.height - 20));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        int lockOffset = serverLocked ? (LOCK_BAR_H + 8) : 0;
        gridX = panelX + 14;
        gridY = panelY + HEADER_H + 10 + lockOffset;
        gridW = panelW - 34;
        gridH = Math.max(60, panelH - HEADER_H - FOOTER_H - 20 - lockOffset);

        buildCards(mgr, serverLocked);
        buildFooter();
        applyScroll();
    }

    private void buildCards(RadioManager mgr, boolean serverLocked) {
        List<RadioPack> packs = mgr.getPacks();
        RadioPack activePack = mgr.getActivePack();

        int cols = gridW >= 340 ? 4 : (gridW >= 220 ? 3 : 2);
        int cardW = Math.max(64, (gridW - CARD_GAP * (cols - 1)) / cols);
        int cardH = Math.max(76, Math.min(94, (gridH - CARD_GAP) / 2));

        for (int i = 0; i < packs.size(); i++) {
            RadioPack pack = packs.get(i);
            int col = i % cols;
            int row = i / cols;
            int cx = gridX + col * (cardW + CARD_GAP);
            int cy = gridY + row * (cardH + CARD_GAP);
            boolean isActive = activePack != null && activePack.id().equals(pack.id());
            boolean isServerPack = RadioConfig.SERVER_GAME_ID.equalsIgnoreCase(pack.id());
            boolean locked = serverLocked && !isServerPack;

            GameCardButton card = new GameCardButton(
                    cx, cy, cardW, cardH,
                    pack.id(), pack.displayName(), isActive,
                    btn -> {
                        if (locked) {
                            return;
                        }
                        mgr.switchPack(pack.displayName());
                        RadioSoundManager.playSelect();
                        this.onClose();
                    }
            );
            card.active = !locked;
            cardWidgets.add(card);
            cardBaseY.add(cy);
            cardLocked.add(locked);
            addRenderableWidget(card);
        }

        int rows = Math.max(1, (packs.size() + cols - 1) / cols);
        int totalH = rows * cardH + (rows - 1) * CARD_GAP;
        maxScrollY = Math.max(0, totalH - gridH);
        scrollY = Math.max(0, Math.min(scrollY, maxScrollY));
    }

    private void buildFooter() {
        int footerY = panelY + panelH - FOOTER_H + 8;
        int doneW = 78;
        int settingsW = Math.min(92, Math.max(64, (panelW - 44) / 4));
        int studioW = Math.min(156, Math.max(96, panelW - doneW - settingsW - 36));

        int xLeft = panelX + 12;
        addRenderableWidget(new ModernButton(
                xLeft, footerY, studioW, 20,
                Component.translatable("gtaradio.config.open_studio"),
                btn -> {
                    if (this.minecraft != null) {
                        RadioSoundManager.playSelect();
                        this.minecraft.setScreen(new CustomRadioStudioScreen(this));
                    }
                },
                false
        ));

        int doneX = panelX + panelW - doneW - 12;
        int settingsX = doneX - settingsW - 8;
        if (settingsX < xLeft + studioW + 6) {
            settingsX = xLeft + studioW + 6;
        }
        addRenderableWidget(new ModernButton(
                settingsX, footerY, settingsW, 20,
                Component.translatable("gtaradio.games.settings"),
                btn -> {
                    if (this.minecraft != null) {
                        RadioSoundManager.playSelect();
                        this.minecraft.setScreen(new GtaRadioConfigScreen(this));
                    }
                },
                false
        ));

        addRenderableWidget(new ModernButton(
                doneX, footerY, doneW, 20,
                Component.translatable("gtaradio.config.done"),
                btn -> this.onClose(),
                true
        ));
    }

    private void applyScroll() {
        for (int i = 0; i < cardWidgets.size(); i++) {
            GameCardButton card = cardWidgets.get(i);
            int ny = cardBaseY.get(i) - scrollY;
            card.setY(ny);
            card.visible = (ny + card.getHeight() >= gridY) && (ny <= gridY + gridH);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && (mouseY < gridY || mouseY > gridY + gridH)) {
            // Prevent clicks on partially scrolled-out cards behind header/footer chrome
            for (var child : this.children()) {
                if (child instanceof AbstractWidget w && !cardWidgets.contains(w)) {
                    if (w.mouseClicked(mouseX, mouseY, button)) {
                        this.setFocused(w);
                        if (button == 0) {
                            this.setDragging(true);
                        }
                        return true;
                    }
                }
            }
            return false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollYDelta) {
        if (maxScrollY > 0 && mouseX >= gridX - 4 && mouseX <= gridX + gridW + 10
                && mouseY >= gridY && mouseY <= gridY + gridH) {
            scrollY = Math.max(0, Math.min(maxScrollY, scrollY + (scrollYDelta > 0 ? -24 : 24)));
            applyScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollYDelta);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(gui, mouseX, mouseY, partialTick);

        RadioManager mgr = RadioManager.get();
        RadioPack activePack = mgr.getActivePack();
        boolean serverLocked = mgr.isServerLocked();

        // Outer modern dark panel
        gui.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        gui.renderOutline(panelX, panelY, panelW, panelH, BORDER_COLOR);
        gui.fill(panelX, panelY + HEADER_H, panelX + panelW, panelY + HEADER_H + 1, DIVIDER_COLOR);
        gui.fill(panelX, panelY + panelH - FOOTER_H, panelX + panelW, panelY + panelH - FOOTER_H + 1, DIVIDER_COLOR);

        // Header title & active pack subtitle
        Component titleComp = RadioFonts.styled(this.title.getString(), RadioFonts.GTA_SANS);
        gui.drawString(this.font, titleComp, panelX + 14, panelY + 9, ModernWidgets.TEXT_BRIGHT, false);

        String activeLabel = activePack != null ? activePack.displayName() : RadioConfig.getSettings().activeGame;
        String subText = Component.translatable("gtaradio.config.active_game", activeLabel).getString();
        String clippedSub = ModernWidgets.ellipsize(this.font, subText, Math.max(80, panelW - 28));
        gui.pose().pushPose();
        gui.pose().translate(panelX + 14, panelY + 23, 0);
        gui.pose().scale(0.84f, 0.84f, 1.0f);
        gui.drawString(this.font, clippedSub, 0, 0, ModernWidgets.ACCENT_BLUE, false);
        gui.pose().popPose();

        // Subtle warning banner when server forces its radio pack
        if (serverLocked) {
            int bx1 = panelX + 14;
            int by1 = panelY + HEADER_H + 6;
            int bx2 = panelX + panelW - 14;
            int by2 = by1 + LOCK_BAR_H;
            gui.fill(bx1, by1, bx2, by2, LOCK_BAR_BG);
            gui.renderOutline(bx1, by1, bx2 - bx1, LOCK_BAR_H, LOCK_BAR_BORDER);

            String notice = ModernWidgets.ellipsize(
                    this.font,
                    Component.translatable("gtaradio.server.locked_notice").getString(),
                    bx2 - bx1 - 14
            );
            int ty = by1 + (LOCK_BAR_H - this.font.lineHeight) / 2 + 1;
            gui.drawString(this.font, notice, bx1 + 7, ty, LOCK_BAR_TEXT, false);
        }

        // Render footer buttons (non-card widgets)
        for (var r : this.renderables) {
            if (r instanceof AbstractWidget w && !cardWidgets.contains(w)) {
                w.render(gui, mouseX, mouseY, partialTick);
            }
        }

        // Scissored scrollable 4-column visual grid (strictly root GUI coordinates)
        gui.enableScissor(gridX - 2, gridY, gridX + gridW + 2, gridY + gridH);
        for (int i = 0; i < cardWidgets.size(); i++) {
            GameCardButton card = cardWidgets.get(i);
            if (!card.visible) {
                continue;
            }
            card.render(gui, mouseX, mouseY, partialTick);

            if (cardLocked.get(i)) {
                int cx = card.getX();
                int cy = card.getY();
                int cw = card.getWidth();
                int ch = card.getHeight();
                gui.fill(cx + 1, cy + 1, cx + cw - 1, cy + ch - 1, 0x990A0D12);
                gui.drawString(this.font, "LOCK", cx + cw - this.font.width("LOCK") - 5, cy + 5, 0xCCA8B3C2, false);
            }
        }
        gui.disableScissor();

        // Scrollbar indicator if overflowing
        if (maxScrollY > 0) {
            int trackX = gridX + gridW + 6;
            int thumbH = Math.max(20, Math.round((float) gridH * gridH / (gridH + maxScrollY)));
            int thumbY = gridY + Math.round((float) scrollY / maxScrollY * (gridH - thumbH));
            gui.fill(trackX, gridY, trackX + 3, gridY + gridH, 0x26FFFFFF);
            gui.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, 0xCC4E8DD8);
        }
    }

    @Override
    public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        // Rendered once inside render() before our panel chrome
    }

    @Override
    public void onClose() {
        RadioConfig.saveIfDirty(true);
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
