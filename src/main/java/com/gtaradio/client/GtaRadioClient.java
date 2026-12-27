package com.gtaradio.client;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.ui.GtaRadioConfigScreen;
import com.gtaradio.client.ui.RadioHudOverlay;
import com.gtaradio.client.ui.RadioIconCache;
import com.gtaradio.client.ui.RadioWheelScreen;
import com.gtaradio.core.RadioManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

public final class GtaRadioClient {
    private GtaRadioClient() {
    }

    public static void init(IEventBus modBus) {
        ModLoadingContext.get().registerExtensionPoint(
                IConfigScreenFactory.class,
                () -> (modContainer, parent) -> new GtaRadioConfigScreen(parent)
        );

        modBus.addListener(GtaRadioClient::onClientSetup);
        modBus.addListener(GtaRadioClient::onRegisterKeys);
        modBus.addListener(GtaRadioClient::onRegisterGuiLayers);

        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onPlayerLoggingOut);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> RadioManager.get().initialize());
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        KeyBindings.register(event);
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "radio_hud"),
                new RadioHudOverlay()
        );
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        RadioManager mgr = RadioManager.get();
        mgr.onClientTick();

        if (mc.screen == null && KeyBindings.OPEN_WHEEL.consumeClick()) {
            mc.setScreen(mgr.createWheelScreen(true));
        }

        while (KeyBindings.OPEN_CONFIG.consumeClick()) {
            mc.setScreen(new GtaRadioConfigScreen(mc.screen));
        }
        while (KeyBindings.NEXT_STATION.consumeClick()) {
            mgr.cycleStation(1);
        }
        while (KeyBindings.PREV_STATION.consumeClick()) {
            mgr.cycleStation(-1);
        }
        while (KeyBindings.TOGGLE_MUTE.consumeClick()) {
            mgr.toggleMute();
        }
        while (KeyBindings.VOLUME_UP.consumeClick()) {
            mgr.adjustVolume(0.05f);
        }
        while (KeyBindings.VOLUME_DOWN.consumeClick()) {
            mgr.adjustVolume(-0.05f);
        }
        while (KeyBindings.RELOAD_PACKS.consumeClick()) {
            RadioIconCache.clearMemoryOnly();
            int count = mgr.reloadPacks();
            mc.player.displayClientMessage(Component.translatable("gtaradio.hud.reloaded", count), true);
        }
    }

    private static void onPlayerLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        RadioManager.get().shutdown();
    }
}
