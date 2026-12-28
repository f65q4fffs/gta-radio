package com.gtaradio.client;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.audio.RadioSoundManager;
import com.gtaradio.client.ui.GtaRadioConfigScreen;
import com.gtaradio.client.ui.GtaViRadioScreen;
import com.gtaradio.client.ui.RadioHudOverlay;
import com.gtaradio.client.ui.RadioIconCache;
import com.gtaradio.client.ui.RadioWheelScreen;
import com.gtaradio.core.RadioManager;
import com.gtaradio.network.GtaRadioNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Strictly client-side NeoForge entrypoint. Ignored completely on dedicated servers.
 */
@Mod(value = GtaRadioMod.MOD_ID, dist = Dist.CLIENT)
public final class GtaRadioClient {
    private static volatile boolean pendingOpenConfig = false;
    private static boolean suppressWheelReopen = false;

    public GtaRadioClient(IEventBus modBus, ModContainer modContainer) {
        modContainer.registerExtensionPoint(
                IConfigScreenFactory.class,
                (container, parent) -> new GtaRadioConfigScreen(parent)
        );

        modBus.addListener(GtaRadioClient::onClientSetup);
        modBus.addListener(GtaRadioClient::onRegisterKeys);
        modBus.addListener(GtaRadioClient::onRegisterGuiLayers);

        NeoForge.EVENT_BUS.addListener(MovementInputHelper::onMovementInputUpdate);
        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onRenderGuiLayerPre);
        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onPlayerLoggingIn);
        NeoForge.EVENT_BUS.addListener(GtaRadioClient::onPlayerLoggingOut);
        NeoForge.EVENT_BUS.addListener(RadioClientCommands::onRegisterClientCommands);

        Thread shutdownHook = new Thread(() -> RadioManager.get().shutdown(), "gtaradio-shutdown");
        shutdownHook.setDaemon(true);
        Runtime.getRuntime().addShutdownHook(shutdownHook);
    }

    public static void suppressReopenUntilKeyRelease() {
        suppressWheelReopen = true;
    }

    public static void scheduleOpenConfig() {
        pendingOpenConfig = true;
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RadioManager.get().initialize();
            GtaRadioNetwork.setClientSyncHandler(payload -> RadioManager.get().applyServerConfig(payload));
        });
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

    private static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.TAB_LIST)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RadioWheelScreen || mc.screen instanceof GtaViRadioScreen) {
            event.setCanceled(true);
            return;
        }
        if (mc.screen == null && KeyBindings.OPEN_WHEEL.getKey().getValue() == org.lwjgl.glfw.GLFW.GLFW_KEY_TAB
                && KeyBindings.isPhysicallyDown(KeyBindings.OPEN_WHEEL)) {
            event.setCanceled(true);
        }
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (pendingOpenConfig) {
            pendingOpenConfig = false;
            mc.setScreen(new GtaRadioConfigScreen(null));
            return;
        }

        RadioManager mgr = RadioManager.get();
        mgr.onClientTick();

        if (mc.player == null) {
            return;
        }

        if (mc.screen instanceof RadioWheelScreen || mc.screen instanceof GtaViRadioScreen) {
            MovementInputHelper.tickRightClickWhileWheelOpen();
            // Drain stale clicks while overlay is open to prevent instant reopen on close
            while (KeyBindings.OPEN_WHEEL.consumeClick()) {
                // intentionally drained
            }
            return;
        }

        if (mc.screen == null) {
            if (suppressWheelReopen) {
                while (KeyBindings.OPEN_WHEEL.consumeClick()) {
                    // intentionally drained while key is still held after closing
                }
                if (!KeyBindings.isPhysicallyDown(KeyBindings.OPEN_WHEEL)) {
                    suppressWheelReopen = false;
                }
            } else {
                boolean openRequested = false;
                while (KeyBindings.OPEN_WHEEL.consumeClick()) {
                    openRequested = true;
                }
                if (openRequested) {
                    mc.setScreen(mgr.createWheelScreen(true));
                    return;
                }
            }
        } else {
            // Drain stale clicks while another screen is open to prevent instant reopen on close
            while (KeyBindings.OPEN_WHEEL.consumeClick()) {
                // intentionally drained
            }
        }

        if (mc.screen == null) {
            while (KeyBindings.OPEN_CONFIG.consumeClick()) {
                mc.setScreen(new GtaRadioConfigScreen(null));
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
                int count = mgr.fullReload(false);
                mc.player.displayClientMessage(Component.translatable("gtaradio.hud.reloaded", count), true);
            }
        }
    }

    private static void onPlayerLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        // Ensure UI state accurately reflects that audio starts stopped on world entry
        RadioManager.get().resetActiveStateToOff();
    }

    private static void onPlayerLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        RadioConfig.saveIfDirty(true);
        RadioManager.get().clearServerConfig();
        RadioManager.get().shutdown();
        RadioManager.get().resetActiveStateToOff();
        RadioSoundManager.reloadCache();
    }
}
