package com.gtaradio.client.ui;

import com.gtaradio.client.RadioConfig;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Scrollable station manager screen: show/hide stations and reorder them cleanly.
 */
public class StationManagerScreen extends Screen {
    private static final int ROW_H = 22;
    private final Screen parent;
    private final String gameId;
    private final List<RadioStation> editableList = new ArrayList<>();
    private int scrollOffset = 0;

    public StationManagerScreen(Screen parent) {
        super(Component.translatable("gtaradio.stations.title"));
        this.parent = parent;
        RadioPack pack = RadioManager.get().getActivePack();
        this.gameId = pack != null ? pack.id() : "gta_v";
        this.editableList.addAll(RadioManager.get().getAllStationsUnfiltered());
    }

    @Override
    protected void init() {
        super.init();
        int topY = 40;
        int bottomY = this.height - 40;
        int visibleRows = Math.max(1, (bottomY - topY) / ROW_H);
        int maxScroll = Math.max(0, editableList.size() - visibleRows);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        int centerX = this.width / 2;
        int rowW = 310;
        int startX = centerX - rowW / 2;

        for (int i = 0; i < visibleRows && (i + scrollOffset) < editableList.size(); i++) {
            int idx = i + scrollOffset;
            RadioStation st = editableList.get(idx);
            int y = topY + i * ROW_H;

            boolean isOff = st.type() == RadioStation.StationType.OFF;
            boolean hidden = RadioConfig.isStationHidden(gameId, st.id());

            // Up button
            Button upBtn = Button.builder(Component.literal("▲"), btn -> move(idx, -1))
                    .bounds(startX + 185, y, 22, 18)
                    .build();
            upBtn.active = idx > 0;
            addRenderableWidget(upBtn);

            // Down button
            Button downBtn = Button.builder(Component.literal("▼"), btn -> move(idx, 1))
                    .bounds(startX + 210, y, 22, 18)
                    .build();
            downBtn.active = idx < editableList.size() - 1;
            addRenderableWidget(downBtn);

            // Show / Hide button
            Button visBtn = Button.builder(
                    Component.translatable(hidden ? "gtaradio.config.off" : "gtaradio.config.on"),
                    btn -> {
                        if (!isOff) {
                            RadioConfig.setStationHidden(gameId, st.id(), !hidden);
                            RadioManager.get().reloadPacks();
                            RadioSoundManager.playHover();
                            rebuildWidgets();
                        }
                    }
            ).bounds(startX + 236, y, 60, 18).build();
            visBtn.active = !isOff;
            addRenderableWidget(visBtn);
        }

        // Bottom controls
        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.stations.reset_order"),
                btn -> {
                    RadioConfig.getSettings().customOrderByGame.remove(gameId);
                    RadioConfig.saveSettings();
                    RadioManager.get().reloadPacks();
                    editableList.clear();
                    editableList.addAll(RadioManager.get().getAllStationsUnfiltered());
                    scrollOffset = 0;
                    RadioSoundManager.playSelect();
                    rebuildWidgets();
                }
        ).bounds(centerX - 155, this.height - 28, 150, 20).build());

        addRenderableWidget(Button.builder(
                Component.translatable("gtaradio.config.done"),
                btn -> this.onClose()
        ).bounds(centerX + 5, this.height - 28, 150, 20).build());
    }

    private void move(int idx, int delta) {
        int target = idx + delta;
        if (target < 0 || target >= editableList.size()) {
            return;
        }
        RadioStation item = editableList.remove(idx);
        editableList.add(target, item);

        List<String> newOrder = editableList.stream().map(RadioStation::id).toList();
        RadioConfig.getSettings().customOrderByGame.put(gameId, new ArrayList<>(newOrder));
        RadioConfig.saveSettings();
        RadioManager.get().reloadPacks();
        RadioSoundManager.playHover();
        rebuildWidgets();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int topY = 40;
        int bottomY = this.height - 40;
        int visibleRows = Math.max(1, (bottomY - topY) / ROW_H);
        int maxScroll = Math.max(0, editableList.size() - visibleRows);
        if (maxScroll > 0 && scrollY != 0) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + (scrollY > 0 ? -1 : 1)));
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui, mouseX, mouseY, partialTick);
        super.render(gui, mouseX, mouseY, partialTick);

        gui.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        RadioPack pack = RadioManager.get().getActivePack();
        String sub = pack != null ? pack.displayName() : "";
        gui.drawCenteredString(this.font, sub, this.width / 2, 24, 0xFFB8C7D9);

        int topY = 40;
        int bottomY = this.height - 40;
        int visibleRows = Math.max(1, (bottomY - topY) / ROW_H);
        int startX = this.width / 2 - 155;

        for (int i = 0; i < visibleRows && (i + scrollOffset) < editableList.size(); i++) {
            int idx = i + scrollOffset;
            RadioStation st = editableList.get(idx);
            int y = topY + i * ROW_H;
            boolean hidden = RadioConfig.isStationHidden(gameId, st.id());
            String label = (idx) + ". " + st.name();
            int color = hidden ? 0xFF707880 : 0xFFFFFFFF;
            gui.drawString(this.font, label, startX + 4, y + 5, color, true);
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
