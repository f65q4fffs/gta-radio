package com.gtaradio.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public final class KeyBindings {
    public static final String CATEGORY = "key.categories.gtaradio";

    public static final KeyMapping OPEN_WHEEL = new KeyMapping(
            "key.gtaradio.wheel",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_TAB,
            CATEGORY
    );

    public static final KeyMapping NEXT_STATION = new KeyMapping(
            "key.gtaradio.next_station",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping PREV_STATION = new KeyMapping(
            "key.gtaradio.prev_station",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping TOGGLE_MUTE = new KeyMapping(
            "key.gtaradio.toggle_mute",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            CATEGORY
    );

    public static final KeyMapping VOLUME_UP = new KeyMapping(
            "key.gtaradio.volume_up",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_KP_ADD,
            CATEGORY
    );

    public static final KeyMapping VOLUME_DOWN = new KeyMapping(
            "key.gtaradio.volume_down",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_KP_SUBTRACT,
            CATEGORY
    );

    public static final KeyMapping RELOAD_PACKS = new KeyMapping(
            "key.gtaradio.reload_packs",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping OPEN_CONFIG = new KeyMapping(
            "key.gtaradio.open_config",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    private KeyBindings() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN_WHEEL);
        event.register(NEXT_STATION);
        event.register(PREV_STATION);
        event.register(TOGGLE_MUTE);
        event.register(VOLUME_UP);
        event.register(VOLUME_DOWN);
        event.register(RELOAD_PACKS);
        event.register(OPEN_CONFIG);
    }
}
