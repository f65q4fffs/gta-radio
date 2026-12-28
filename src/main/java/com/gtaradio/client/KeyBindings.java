package com.gtaradio.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class KeyBindings {
    public static final String CATEGORY = "key.categories.gtaradio";

    public static final KeyMapping OPEN_WHEEL = new KeyMapping(
            "key.gtaradio.wheel",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_TAB,
            CATEGORY
    );

    public static final KeyMapping NEXT_STATION = new KeyMapping(
            "key.gtaradio.next_station",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping PREV_STATION = new KeyMapping(
            "key.gtaradio.prev_station",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping TOGGLE_MUTE = new KeyMapping(
            "key.gtaradio.toggle_mute",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            CATEGORY
    );

    public static final KeyMapping VOLUME_UP = new KeyMapping(
            "key.gtaradio.volume_up",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_KP_ADD,
            CATEGORY
    );

    public static final KeyMapping VOLUME_DOWN = new KeyMapping(
            "key.gtaradio.volume_down",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_KP_SUBTRACT,
            CATEGORY
    );

    public static final KeyMapping RELOAD_PACKS = new KeyMapping(
            "key.gtaradio.reload_packs",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY
    );

    public static final KeyMapping OPEN_CONFIG = new KeyMapping(
            "key.gtaradio.open_config",
            KeyConflictContext.IN_GAME,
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

    /**
     * Safely polls physical GLFW state for any KeyMapping (handles unbound, MOUSE, KEYSYM, and SCANCODE)
     * without triggering GLFW_INVALID_ENUM.
     */
    public static boolean isPhysicallyDown(KeyMapping mapping) {
        if (mapping == null || mapping.isUnbound()) {
            return false;
        }
        InputConstants.Key key = mapping.getKey();
        int value = key.getValue();
        if (value < 0) {
            return false;
        }
        long window = Minecraft.getInstance().getWindow().getWindow();
        return switch (key.getType()) {
            case MOUSE -> GLFW.glfwGetMouseButton(window, value) == GLFW.GLFW_PRESS;
            case KEYSYM -> InputConstants.isKeyDown(window, value);
            case SCANCODE -> {
                for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
                    if (GLFW.glfwGetKeyScancode(k) == value && GLFW.glfwGetKey(window, k) == GLFW.GLFW_PRESS) {
                        yield true;
                    }
                }
                yield false;
            }
        };
    }
}
