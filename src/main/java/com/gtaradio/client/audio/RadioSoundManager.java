package com.gtaradio.client.audio;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Plays UI feedback sounds (hover tick, select confirm, open/close wheel, radio static burst).
 * Supports three modes inspired by Grand Teleport: "gta" (.wav in config/gtaradio/sounds/ or assets .ogg),
 * "default" (crisp Minecraft fallback), and "off".
 */
public final class RadioSoundManager {
    private static final SoundEvent EV_HOVER = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "ui_hover"));
    private static final SoundEvent EV_SELECT = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "ui_select"));
    private static final SoundEvent EV_OPEN = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "ui_open"));
    private static final SoundEvent EV_CLOSE = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "ui_close"));
    private static final SoundEvent EV_STATIC = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "radio_static"));

    private RadioSoundManager() {
    }

    public static void playOpen() {
        play("ui_open", EV_OPEN, 0.9f, 0.55f);
    }

    public static void playClose() {
        play("ui_close", EV_CLOSE, 0.75f, 0.45f);
    }

    public static void playHover() {
        play("ui_hover", EV_HOVER, 1.55f, 0.45f);
    }

    public static void playSelect() {
        play("ui_select", EV_SELECT, 1.15f, 0.65f);
    }

    public static void playRadioStatic() {
        String mode = RadioConfig.getSettings().soundMode;
        if (RadioConfig.SOUND_MODE_OFF.equalsIgnoreCase(mode)) {
            return;
        }
        float vol = RadioConfig.getSettings().uiSoundVolume;
        if (vol <= 0.01f) {
            return;
        }
        if (RadioConfig.SOUND_MODE_GTA.equalsIgnoreCase(mode)) {
            if (tryPlayExternalWav("radio_static", vol * 0.65f)) {
                return;
            }
            if (hasBundledSound("radio_static")) {
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(EV_STATIC, 1.0f, vol * 0.65f)
                );
            }
        }
    }

    private static void play(String key, SoundEvent gtaEvent, float defaultPitch, float defaultScale) {
        String mode = RadioConfig.getSettings().soundMode;
        if (RadioConfig.SOUND_MODE_OFF.equalsIgnoreCase(mode)) {
            return;
        }
        float vol = RadioConfig.getSettings().uiSoundVolume;
        if (vol <= 0.01f) {
            return;
        }

        if (RadioConfig.SOUND_MODE_GTA.equalsIgnoreCase(mode)) {
            if (tryPlayExternalWav(key, vol)) {
                return;
            }
            if (hasBundledSound(key)) {
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(gtaEvent, 1.0f, vol)
                );
                return;
            }
        }

        // Clean Minecraft fallback when custom GTA sound pack is not yet installed or mode == "default"
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), defaultPitch, vol * defaultScale)
        );
    }

    private static boolean hasBundledSound(String key) {
        ResourceLocation res = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, "sounds/" + key + ".ogg");
        return Minecraft.getInstance().getResourceManager().getResource(res).isPresent();
    }

    private static boolean tryPlayExternalWav(String key, float volume) {
        Path wav = RadioConfig.SOUNDS_DIR.resolve(key + ".wav");
        if (!Files.isRegularFile(wav)) {
            return false;
        }
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(wav.toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float dB = (float) (20.0 * Math.log10(Math.max(0.001f, volume)));
                dB = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), dB));
                gain.setValue(dB);
            }
            clip.addLineListener(event -> {
                if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.start();
            return true;
        } catch (Exception e) {
            GtaRadioMod.LOGGER.warn("Impossible de lire {}: {}", wav, e.getMessage());
            return false;
        }
    }
}
