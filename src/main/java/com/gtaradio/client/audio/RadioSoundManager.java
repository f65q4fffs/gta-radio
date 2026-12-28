package com.gtaradio.client.audio;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Memory-cached UI feedback sounds supporting:
 * - "gta": custom config/gtaradio/sounds/<key>.ogg or .wav (PCM16-converted), falling back to synthesized GTA-style PCM cues.
 * - "default": subtle vanilla Minecraft UI click.
 * - "off": silent.
 * Always respects Minecraft's MASTER sound slider and prevents Clip leaks / disk stalls on rapid hover.
 */
public final class RadioSoundManager {
    private record CachedPcm(AudioFormat format, byte[] pcmData) {
    }

    private static final float SYNTH_RATE = 44100.0f;
    private static final AudioFormat SYNTH_FMT = new AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED, SYNTH_RATE, 16, 1, 2, SYNTH_RATE, false
    );

    private static final Map<String, CachedPcm> EXTERNAL_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> EXTERNAL_MISSING = new ConcurrentHashMap<>();
    private static final Map<String, CachedPcm> SYNTH_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Clip> REUSABLE_CLIPS = new ConcurrentHashMap<>();

    private RadioSoundManager() {
    }

    public static void reloadCache() {
        EXTERNAL_CACHE.clear();
        EXTERNAL_MISSING.clear();
        for (Clip clip : REUSABLE_CLIPS.values()) {
            try {
                clip.stop();
                clip.close();
            } catch (Exception ignored) {
            }
        }
        REUSABLE_CLIPS.clear();
    }

    public static void playOpen() {
        play("ui_open", 0.90f, 0.50f);
    }

    public static void playClose() {
        play("ui_close", 0.72f, 0.42f);
    }

    public static void playHover() {
        play("ui_hover", 1.55f, 0.42f);
    }

    public static void playSelect() {
        play("ui_select", 1.15f, 0.60f);
    }

    public static void playRadioStatic() {
        String mode = RadioConfig.getSettings().soundMode;
        if (!RadioConfig.SOUND_MODE_GTA.equalsIgnoreCase(mode)) {
            return;
        }
        float effective = effectiveUiVolume() * 0.55f;
        if (effective <= 0.001f) {
            return;
        }
        CachedPcm pcm = getOrLoadGtaPcm("radio_static");
        if (pcm != null) {
            playPcm("radio_static", pcm, effective, true);
        }
    }

    private static void play(String key, float defaultPitch, float defaultScale) {
        String mode = RadioConfig.getSettings().soundMode;
        if (RadioConfig.SOUND_MODE_OFF.equalsIgnoreCase(mode)) {
            return;
        }
        float effective = effectiveUiVolume();
        if (effective <= 0.001f) {
            return;
        }

        if (RadioConfig.SOUND_MODE_GTA.equalsIgnoreCase(mode)) {
            CachedPcm pcm = getOrLoadGtaPcm(key);
            if (pcm != null) {
                playPcm(key, pcm, effective, false);
                return;
            }
        }

        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), defaultPitch, effective * defaultScale)
        );
    }

    private static float effectiveUiVolume() {
        Minecraft mc = Minecraft.getInstance();
        float master = mc.options != null ? mc.options.getSoundSourceVolume(SoundSource.MASTER) : 1.0f;
        return Math.max(0.0f, Math.min(1.0f, RadioConfig.getSettings().uiSoundVolume * master));
    }

    @Nullable
    private static CachedPcm getOrLoadGtaPcm(String key) {
        CachedPcm cached = EXTERNAL_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (!EXTERNAL_MISSING.containsKey(key)) {
            CachedPcm loaded = tryLoadExternal(key);
            if (loaded != null) {
                EXTERNAL_CACHE.put(key, loaded);
                return loaded;
            }
            EXTERNAL_MISSING.put(key, Boolean.TRUE);
        }
        return SYNTH_CACHE.computeIfAbsent(key, RadioSoundManager::synthesizeFallback);
    }

    @Nullable
    private static CachedPcm tryLoadExternal(String key) {
        Path ogg = RadioConfig.SOUNDS_DIR.resolve(key + ".ogg");
        if (Files.isRegularFile(ogg)) {
            try (InputStream is = new BufferedInputStream(new FileInputStream(ogg.toFile()));
                 JOrbisAudioStream stream = new JOrbisAudioStream(is)) {
                AudioFormat srcFmt = stream.getFormat();
                int rate = Math.max(8000, Math.round(srcFmt.getSampleRate()));
                int ch = Math.max(1, srcFmt.getChannels());
                AudioFormat pcm16 = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, ch, ch * 2, rate, false);
                FloatArrayList floats = new FloatArrayList(4096);
                while (stream.readChunk(floats::add)) {
                    if (floats.size() > rate * ch * 5) {
                        break; // cap UI SFX at 5 seconds
                    }
                }
                byte[] out = new byte[floats.size() * 2];
                for (int i = 0; i < floats.size(); i++) {
                    short s = (short) Math.round(Math.max(-1.0f, Math.min(1.0f, floats.getFloat(i))) * 32767.0f);
                    out[i * 2] = (byte) (s & 0xFF);
                    out[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                }
                return new CachedPcm(pcm16, out);
            } catch (Exception e) {
                GtaRadioMod.LOGGER.warn("Impossible de charger le son OGG {}: {}", ogg, e.getMessage());
            }
        }

        Path wav = RadioConfig.SOUNDS_DIR.resolve(key + ".wav");
        if (Files.isRegularFile(wav)) {
            try (AudioInputStream raw = AudioSystem.getAudioInputStream(wav.toFile())) {
                AudioFormat base = raw.getFormat();
                AudioFormat pcm16 = new AudioFormat(
                        AudioFormat.Encoding.PCM_SIGNED,
                        base.getSampleRate(),
                        16,
                        base.getChannels(),
                        base.getChannels() * 2,
                        base.getSampleRate(),
                        false
                );
                try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm16, raw);
                     ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                    byte[] buf = new byte[4096];
                    int maxBytes = (int) (pcm16.getSampleRate() * pcm16.getFrameSize() * 5);
                    int n;
                    while ((n = converted.read(buf)) != -1 && baos.size() < maxBytes) {
                        baos.write(buf, 0, n);
                    }
                    return new CachedPcm(pcm16, baos.toByteArray());
                }
            } catch (Exception e) {
                GtaRadioMod.LOGGER.warn("Impossible de charger le son WAV {}: {}", wav, e.getMessage());
            }
        }
        return null;
    }

    private static void playPcm(String key, CachedPcm pcm, float volume, boolean oneShot) {
        if (pcm.pcmData().length == 0) {
            return;
        }
        try {
            if (!oneShot) {
                // Reuse a single Clip per UI cue so rapid wheel sweeps never stall or exhaust mixer lines
                Clip clip = REUSABLE_CLIPS.get(key);
                if (clip == null || !clip.isOpen()) {
                    clip = AudioSystem.getClip();
                    clip.open(pcm.format(), pcm.pcmData(), 0, pcm.pcmData().length);
                    REUSABLE_CLIPS.put(key, clip);
                }
                setClipGain(clip, volume);
                clip.stop();
                clip.setFramePosition(0);
                clip.start();
                return;
            }

            Clip clip = AudioSystem.getClip();
            try {
                clip.open(pcm.format(), pcm.pcmData(), 0, pcm.pcmData().length);
                setClipGain(clip, volume);
                clip.addLineListener(ev -> {
                    if (ev.getType() == LineEvent.Type.STOP) {
                        clip.close();
                    }
                });
                clip.start();
            } catch (Exception inner) {
                clip.close();
                throw inner;
            }
        } catch (Exception e) {
            GtaRadioMod.LOGGER.debug("Lecture son UI {} impossible: {}", key, e.getMessage());
        }
    }

    private static void setClipGain(Clip clip, float volume) {
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float dB = (float) (20.0 * Math.log10(Math.max(0.001f, volume)));
            dB = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), dB));
            gain.setValue(dB);
        }
    }

    private static CachedPcm synthesizeFallback(String key) {
        Random rng = new Random(key.hashCode());
        return switch (key) {
            case "ui_hover" -> {
                // Ultra-short soft low tactile tick (8 ms, no harsh high sine or white noise)
                int len = (int) (SYNTH_RATE * 0.008f);
                byte[] data = new byte[len * 2];
                double phase = 0.0;
                for (int i = 0; i < len; i++) {
                    float t = i / SYNTH_RATE;
                    float frac = (float) i / len;
                    float freq = 260.0f - 110.0f * frac;
                    phase += 2.0 * Math.PI * freq / SYNTH_RATE;
                    float attack = Math.min(1.0f, i / (SYNTH_RATE * 0.0008f));
                    float env = attack * (float) Math.exp(-t * 520.0);
                    writeSample(data, i, (float) Math.sin(phase) * env * 0.24f);
                }
                yield new CachedPcm(SYNTH_FMT, data);
            }
            case "ui_select" -> {
                // Soft muffled tactile thump (14 ms, low 170 -> 95 Hz sweep)
                int len = (int) (SYNTH_RATE * 0.014f);
                byte[] data = new byte[len * 2];
                double phase = 0.0;
                for (int i = 0; i < len; i++) {
                    float t = i / SYNTH_RATE;
                    float frac = (float) i / len;
                    float freq = 170.0f - 75.0f * frac;
                    phase += 2.0 * Math.PI * freq / SYNTH_RATE;
                    float attack = Math.min(1.0f, i / (SYNTH_RATE * 0.0012f));
                    float env = attack * (float) Math.exp(-t * 310.0);
                    writeSample(data, i, (float) Math.sin(phase) * env * 0.28f);
                }
                yield new CachedPcm(SYNTH_FMT, data);
            }
            case "ui_open", "ui_close" ->
                    // Silent by default like GTA V (custom config/gtaradio/sounds/*.ogg|.wav still play if added)
                    new CachedPcm(SYNTH_FMT, new byte[0]);
            case "radio_static" -> {
                // Very short soft low-pass FM tuning burst (45 ms)
                int len = (int) (SYNTH_RATE * 0.045f);
                byte[] data = new byte[len * 2];
                float lp1 = 0.0f;
                float lp2 = 0.0f;
                for (int i = 0; i < len; i++) {
                    float frac = (float) i / len;
                    float env = (float) Math.sin(Math.PI * frac);
                    float noise = rng.nextFloat() * 2.0f - 1.0f;
                    lp1 += 0.18f * (noise - lp1);
                    lp2 += 0.18f * (lp1 - lp2);
                    writeSample(data, i, lp2 * env * 0.07f);
                }
                yield new CachedPcm(SYNTH_FMT, data);
            }
            default -> new CachedPcm(SYNTH_FMT, new byte[0]);
        };
    }

    private static void writeSample(byte[] buf, int idx, float val) {
        short s = (short) Math.max(-32767, Math.min(32767, Math.round(val * 32767.0f)));
        buf[idx * 2] = (byte) (s & 0xFF);
        buf[idx * 2 + 1] = (byte) ((s >> 8) & 0xFF);
    }
}
