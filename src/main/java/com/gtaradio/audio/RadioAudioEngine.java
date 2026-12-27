package com.gtaradio.audio;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.model.RadioStation;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Background MP3 streaming engine using JLayer + Java Sound SourceDataLine.
 * Handles live HTTP/Icecast MP3 streams (with ICY metadata) and local MP3 files (Self Radio / file paths).
 */
public class RadioAudioEngine {
    public enum Status {
        STOPPED,
        CONNECTING,
        PLAYING,
        NO_URL,
        SELF_EMPTY,
        ERROR
    }

    private final SelfRadioPlaylist selfRadioPlaylist = new SelfRadioPlaylist();
    private final AtomicLong generation = new AtomicLong(0);
    private final AtomicBoolean muted = new AtomicBoolean(false);

    private volatile float volume = 1.0f;
    private volatile float minecraftMusicMultiplier = 1.0f;
    private volatile Status status = Status.STOPPED;
    private volatile String currentTitle = "";
    private volatile SourceDataLine activeLine;
    private volatile Thread workerThread;

    public Status getStatus() {
        return status;
    }

    public String getCurrentTitle() {
        return currentTitle;
    }

    public boolean isMuted() {
        return muted.get();
    }

    public void setMuted(boolean muted) {
        this.muted.set(muted);
        applyGain(activeLine);
    }

    public void setVolume(float volume) {
        this.volume = Math.max(0.0f, Math.min(1.0f, volume));
        applyGain(activeLine);
    }

    public void setMinecraftMusicMultiplier(float multiplier) {
        float clamped = Math.max(0.0f, Math.min(1.0f, multiplier));
        if (Math.abs(clamped - this.minecraftMusicMultiplier) > 0.002f) {
            this.minecraftMusicMultiplier = clamped;
            applyGain(activeLine);
        }
    }

    public float getEffectiveVolume() {
        return muted.get() ? 0.0f : (volume * minecraftMusicMultiplier);
    }

    public float getVolume() {
        return volume;
    }

    public boolean isPlayingOrConnecting() {
        return status == Status.PLAYING || status == Status.CONNECTING;
    }

    public void reloadSelfRadio() {
        selfRadioPlaylist.reload();
    }

    public void stop() {
        generation.incrementAndGet();
        status = Status.STOPPED;
        currentTitle = "";
        closeActiveLine();
        Thread t = workerThread;
        if (t != null) {
            t.interrupt();
        }
    }

    public void play(RadioStation station) {
        long myGen = generation.incrementAndGet();
        closeActiveLine();
        Thread prev = workerThread;
        if (prev != null) {
            prev.interrupt();
        }

        if (station == null || station.type() == RadioStation.StationType.OFF) {
            status = Status.STOPPED;
            currentTitle = "";
            return;
        }

        if (station.type() == RadioStation.StationType.SELF_RADIO) {
            currentTitle = "";
            status = Status.CONNECTING;
            workerThread = startDaemon("gtaradio-self", () -> runSelfRadioLoop(myGen));
            return;
        }

        if (!station.hasPlayableUrl()) {
            status = Status.NO_URL;
            currentTitle = "";
            return;
        }

        currentTitle = "";
        status = Status.CONNECTING;
        String url = station.streamUrl();
        workerThread = startDaemon("gtaradio-stream-" + station.id(), () -> runStreamLoop(myGen, url));
    }

    private Thread startDaemon(String name, Runnable task) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private void runSelfRadioLoop(long myGen) {
        selfRadioPlaylist.reload();
        if (selfRadioPlaylist.isEmpty()) {
            if (isCurrent(myGen)) {
                status = Status.SELF_EMPTY;
            }
            return;
        }

        while (isCurrent(myGen)) {
            Path track = selfRadioPlaylist.nextTrack();
            if (track == null || !Files.isRegularFile(track)) {
                if (isCurrent(myGen)) {
                    status = Status.SELF_EMPTY;
                }
                return;
            }
            currentTitle = SelfRadioPlaylist.prettyTrackName(track);
            try (InputStream is = new BufferedInputStream(new FileInputStream(track.toFile()))) {
                decodeMp3Stream(myGen, is);
            } catch (Exception e) {
                if (isCurrent(myGen)) {
                    GtaRadioMod.LOGGER.warn("Erreur lecture MP3 local {}: {}", track, e.getMessage());
                }
            }
        }
    }

    private void runStreamLoop(long myGen, String streamUrl) {
        // Support direct local file paths inside M3U
        if (streamUrl.startsWith("file://") || (!streamUrl.startsWith("http://") && !streamUrl.startsWith("https://"))) {
            try {
                Path path = streamUrl.startsWith("file://") ? Path.of(URI.create(streamUrl)) : Path.of(streamUrl);
                if (!Files.isRegularFile(path)) {
                    if (isCurrent(myGen)) status = Status.ERROR;
                    return;
                }
                currentTitle = SelfRadioPlaylist.prettyTrackName(path);
                try (InputStream is = new BufferedInputStream(new FileInputStream(path.toFile()))) {
                    decodeMp3Stream(myGen, is);
                }
                if (isCurrent(myGen)) {
                    status = Status.STOPPED;
                }
            } catch (Exception e) {
                if (isCurrent(myGen)) {
                    GtaRadioMod.LOGGER.warn("Erreur flux fichier {}: {}", streamUrl, e.getMessage());
                    status = Status.ERROR;
                }
            }
            return;
        }

        HttpURLConnection conn = null;
        try {
            URL url = URI.create(streamUrl).toURL();
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "GtaRadioMinecraft/1.0");
            conn.setRequestProperty("Icy-MetaData", "1");
            conn.connect();

            if (!isCurrent(myGen)) {
                return;
            }

            int responseCode = conn.getResponseCode();
            if (responseCode >= 400) {
                GtaRadioMod.LOGGER.warn("Flux radio HTTP {} pour {}", responseCode, streamUrl);
                status = Status.ERROR;
                return;
            }

            int metaInt = 0;
            String metaHeader = conn.getHeaderField("icy-metaint");
            if (metaHeader != null) {
                try {
                    metaInt = Integer.parseInt(metaHeader.trim());
                } catch (NumberFormatException ignored) {
                }
            }

            InputStream raw = new BufferedInputStream(conn.getInputStream(), 16384);
            InputStream stream = metaInt > 0
                    ? new IcyMetaInputStream(raw, metaInt, title -> {
                        if (isCurrent(myGen)) {
                            currentTitle = title;
                        }
                    })
                    : raw;

            try (InputStream closeable = stream) {
                decodeMp3Stream(myGen, closeable);
            }
        } catch (Exception e) {
            if (isCurrent(myGen)) {
                GtaRadioMod.LOGGER.warn("Erreur connexion flux {}: {}", streamUrl, e.getMessage());
                status = Status.ERROR;
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void decodeMp3Stream(long myGen, InputStream in) throws Exception {
        Bitstream bitstream = new Bitstream(in);
        Decoder decoder = new Decoder();
        SourceDataLine line = null;
        byte[] byteBuffer = new byte[4608];

        try {
            Header frameHeader;
            while (isCurrent(myGen) && (frameHeader = bitstream.readFrame()) != null) {
                SampleBuffer output = (SampleBuffer) decoder.decodeFrame(frameHeader, bitstream);
                int sampleCount = output.getBufferLength();

                if (line == null) {
                    int sampleRate = decoder.getOutputFrequency();
                    int channels = decoder.getOutputChannels();
                    AudioFormat format = new AudioFormat(
                            AudioFormat.Encoding.PCM_SIGNED,
                            sampleRate,
                            16,
                            channels,
                            channels * 2,
                            sampleRate,
                            false
                    );
                    line = openLine(format);
                    if (line == null) {
                        status = Status.ERROR;
                        return;
                    }
                    activeLine = line;
                    applyGain(line);
                    line.start();
                    status = Status.PLAYING;
                }

                short[] samples = output.getBuffer();
                int byteLen = sampleCount * 2;
                if (byteBuffer.length < byteLen) {
                    byteBuffer = new byte[byteLen];
                }
                for (int i = 0; i < sampleCount; i++) {
                    short s = samples[i];
                    byteBuffer[i * 2] = (byte) (s & 0xFF);
                    byteBuffer[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                }
                line.write(byteBuffer, 0, byteLen);
                bitstream.closeFrame();
            }
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
            }
            if (line != null) {
                line.stop();
                line.close();
                if (activeLine == line) {
                    activeLine = null;
                }
            }
        }
    }

    private SourceDataLine openLine(AudioFormat format) {
        try {
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            line.open(format);
            return line;
        } catch (LineUnavailableException e) {
            GtaRadioMod.LOGGER.error("Impossible d'ouvrir la sortie audio Java Sound", e);
            return null;
        }
    }

    private void applyGain(SourceDataLine line) {
        if (line == null || !line.isOpen()) {
            return;
        }
        try {
            if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) line.getControl(FloatControl.Type.MASTER_GAIN);
                float effective = getEffectiveVolume();
                if (effective <= 0.001f) {
                    gain.setValue(gain.getMinimum());
                } else {
                    float dB = (float) (20.0 * Math.log10(effective));
                    dB = Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), dB));
                    gain.setValue(dB);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void closeActiveLine() {
        SourceDataLine line = activeLine;
        activeLine = null;
        if (line != null) {
            try {
                line.stop();
                line.flush();
                line.close();
            } catch (Exception ignored) {
            }
        }
    }

    private boolean isCurrent(long myGen) {
        return generation.get() == myGen && !Thread.currentThread().isInterrupted();
    }
}
