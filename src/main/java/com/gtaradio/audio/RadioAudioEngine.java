package com.gtaradio.audio;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.model.RadioStation;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.DecoderException;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.minecraft.client.sounds.JOrbisAudioStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Hardened background streaming audio engine.
 * - Supports live HTTP/HTTPS MP3 (JLayer) & OGG (JOrbisAudioStream) streams with manual redirects & auto-reconnect.
 * - Supports local .mp3, .ogg, and .wav files (Self Radio & local M3U entries) with clean line.drain().
 * - Immediately closes sockets/streams on station switch or stop (zero lingering threads during rapid zapping).
 * - Tolerates corrupted live Icecast frames, format switches (mono/stereo/Hz), and missing MASTER_GAIN mixers via PCM gain.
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

    private static final int MAX_REDIRECTS = 5;
    private static final int MAX_RECONNECT_ATTEMPTS = 5;
    private static final int MAX_CONSECUTIVE_FRAME_ERRORS = 40;
    private static final long[] RECONNECT_DELAYS_MS = {1000L, 2000L, 4000L, 6000L, 8000L};

    private static final class StreamSession {
        final long gen;
        volatile HttpURLConnection connection;
        volatile InputStream stream;
        volatile SourceDataLine line;
        volatile Thread thread;
        volatile boolean hasHardwareGain = false;

        StreamSession(long gen) {
            this.gen = gen;
        }

        void abort() {
            SourceDataLine l = this.line;
            this.line = null;
            if (l != null) {
                try {
                    l.stop();
                    l.flush();
                    l.close();
                } catch (Exception ignored) {
                }
            }
            InputStream s = this.stream;
            this.stream = null;
            if (s != null) {
                try {
                    s.close();
                } catch (Exception ignored) {
                }
            }
            HttpURLConnection c = this.connection;
            this.connection = null;
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Exception ignored) {
                }
            }
            Thread t = this.thread;
            if (t != null) {
                t.interrupt();
            }
        }
    }

    private final SelfRadioPlaylist selfRadioPlaylist = new SelfRadioPlaylist();
    private final Object stateLock = new Object();
    private final AtomicLong generation = new AtomicLong(0);
    private final AtomicBoolean muted = new AtomicBoolean(false);
    private final AtomicBoolean pausedByGame = new AtomicBoolean(false);

    private volatile float volume = 1.0f;
    private volatile float minecraftMusicMultiplier = 1.0f;
    private volatile Status status = Status.STOPPED;
    private volatile String currentTitle = "";
    private volatile StreamSession currentSession;

    public Status getStatus() {
        return status;
    }

    public String getCurrentTitle() {
        return currentTitle;
    }

    public boolean isMuted() {
        return muted.get();
    }

    public boolean isPausedByGame() {
        return pausedByGame.get();
    }

    public void setMuted(boolean muted) {
        this.muted.set(muted);
        applyGainToCurrent();
    }

    public void setPausedByGame(boolean paused) {
        if (this.pausedByGame.getAndSet(paused) != paused) {
            applyGainToCurrent();
        }
    }

    public void setVolume(float volume) {
        this.volume = Math.max(0.0f, Math.min(1.0f, volume));
        applyGainToCurrent();
    }

    public void setMinecraftMusicMultiplier(float multiplier) {
        float clamped = Math.max(0.0f, Math.min(1.0f, multiplier));
        if (Math.abs(clamped - this.minecraftMusicMultiplier) > 0.002f) {
            this.minecraftMusicMultiplier = clamped;
            applyGainToCurrent();
        }
    }

    public float getEffectiveVolume() {
        if (muted.get() || pausedByGame.get()) {
            return 0.0f;
        }
        return volume * minecraftMusicMultiplier;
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
        StreamSession old;
        synchronized (stateLock) {
            generation.incrementAndGet();
            old = currentSession;
            currentSession = null;
            status = Status.STOPPED;
            currentTitle = "";
        }
        if (old != null) {
            old.abort();
        }
    }

    public void play(RadioStation station) {
        if (station != null && station.isUtility()) {
            return;
        }

        StreamSession old;
        StreamSession next = null;

        synchronized (stateLock) {
            long myGen = generation.incrementAndGet();
            old = currentSession;
            currentSession = null;
            currentTitle = "";

            if (station == null || station.type() == RadioStation.StationType.OFF) {
                status = Status.STOPPED;
            } else if (station.type() == RadioStation.StationType.SELF_RADIO) {
                status = Status.CONNECTING;
                next = new StreamSession(myGen);
                currentSession = next;
                final StreamSession s = next;
                s.thread = startDaemon("gtaradio-self", () -> runSelfRadioLoop(s));
            } else if (station.type() == RadioStation.StationType.LOCAL_PLAYLIST) {
                List<String> rawFiles = RadioConfig.getLocalPlaylistFiles(station.id());
                List<Path> paths = resolveLocalPlaylistPaths(rawFiles);
                status = Status.CONNECTING;
                next = new StreamSession(myGen);
                currentSession = next;
                final StreamSession s = next;
                s.thread = startDaemon("gtaradio-playlist-" + station.id(), () -> runLocalPlaylistLoop(s, paths));
            } else if (!station.hasPlayableUrl()) {
                status = Status.NO_URL;
            } else {
                status = Status.CONNECTING;
                next = new StreamSession(myGen);
                currentSession = next;
                final StreamSession s = next;
                final String url = station.streamUrl();
                s.thread = startDaemon("gtaradio-stream-" + station.id(), () -> runStreamLoop(s, url));
            }
        }

        if (old != null) {
            old.abort();
        }
    }

    private Thread startDaemon(String name, Runnable task) {
        Thread t = new Thread(task, name);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private boolean isCurrent(StreamSession session) {
        return generation.get() == session.gen && !Thread.currentThread().isInterrupted();
    }

    private void setStatusIfCurrent(StreamSession session, Status newStatus) {
        synchronized (stateLock) {
            if (generation.get() == session.gen) {
                status = newStatus;
            }
        }
    }

    private void setTitleIfCurrent(StreamSession session, String title) {
        synchronized (stateLock) {
            if (generation.get() == session.gen) {
                currentTitle = title == null ? "" : title;
            }
        }
    }

    private void runSelfRadioLoop(StreamSession session) {
        selfRadioPlaylist.reload();
        if (selfRadioPlaylist.isEmpty()) {
            setStatusIfCurrent(session, Status.SELF_EMPTY);
            return;
        }

        int consecutiveFailures = 0;
        while (isCurrent(session)) {
            while (pausedByGame.get() && isCurrent(session)) {
                sleepQuietly(60L);
            }
            if (!isCurrent(session)) {
                return;
            }

            Path track = selfRadioPlaylist.nextTrack();
            if (track == null) {
                setStatusIfCurrent(session, Status.SELF_EMPTY);
                return;
            }
            if (!Files.isRegularFile(track)) {
                selfRadioPlaylist.reload();
                if (selfRadioPlaylist.isEmpty()) {
                    setStatusIfCurrent(session, Status.SELF_EMPTY);
                    return;
                }
                sleepQuietly(50L);
                continue;
            }

            setTitleIfCurrent(session, SelfRadioPlaylist.prettyTrackName(track));
            try {
                long decoded = playLocalFile(session, track);
                if (decoded > 0) {
                    consecutiveFailures = 0;
                } else if (isCurrent(session)) {
                    consecutiveFailures++;
                    sleepQuietly(75L);
                }
            } catch (Throwable e) {
                if (isCurrent(session)) {
                    if (e instanceof Error) {
                        GtaRadioMod.LOGGER.error("Erreur fatale lecture fichier local {}: {}", track, e.toString(), e);
                        setStatusIfCurrent(session, Status.ERROR);
                        return;
                    }
                    consecutiveFailures++;
                    GtaRadioMod.LOGGER.warn("Erreur lecture fichier local {}: {}", track, e.getMessage());
                    sleepQuietly(100L);
                }
            }

            int maxAllowed = Math.max(1, selfRadioPlaylist.size());
            if (consecutiveFailures >= maxAllowed && isCurrent(session)) {
                GtaRadioMod.LOGGER.warn("Self Radio arrêtée : aucun fichier audio lisible ({} échec(s)).", consecutiveFailures);
                setStatusIfCurrent(session, Status.ERROR);
                return;
            }
        }
    }

    private void runLocalPlaylistLoop(StreamSession session, List<Path> files) {
        List<Path> queue = new ArrayList<>();
        if (files != null) {
            for (Path p : files) {
                if (isSupportedLocalAudio(p)) {
                    queue.add(p);
                }
            }
        }
        if (queue.isEmpty()) {
            setStatusIfCurrent(session, Status.SELF_EMPTY);
            return;
        }

        if (RadioConfig.getSettings().shuffleSelfRadio && queue.size() > 1) {
            Collections.shuffle(queue);
        }

        int index = -1;
        Path lastTrack = null;
        int consecutiveFailures = 0;

        while (isCurrent(session)) {
            while (pausedByGame.get() && isCurrent(session)) {
                sleepQuietly(60L);
            }
            if (!isCurrent(session)) {
                return;
            }

            index++;
            if (index >= queue.size()) {
                queue.removeIf(p -> !isSupportedLocalAudio(p));
                if (queue.isEmpty()) {
                    setStatusIfCurrent(session, Status.SELF_EMPTY);
                    return;
                }
                if (RadioConfig.getSettings().shuffleSelfRadio && queue.size() > 1) {
                    Collections.shuffle(queue);
                    if (lastTrack != null && queue.get(0).equals(lastTrack)) {
                        Collections.swap(queue, 0, 1);
                    }
                }
                index = 0;
            }

            Path track = queue.get(index);
            if (!isSupportedLocalAudio(track)) {
                queue.remove(index);
                index--;
                if (queue.isEmpty()) {
                    setStatusIfCurrent(session, Status.SELF_EMPTY);
                    return;
                }
                sleepQuietly(50L);
                continue;
            }

            lastTrack = track;
            setTitleIfCurrent(session, SelfRadioPlaylist.prettyTrackName(track));
            try {
                long decoded = playLocalFile(session, track);
                if (decoded > 0) {
                    consecutiveFailures = 0;
                } else if (isCurrent(session)) {
                    consecutiveFailures++;
                    sleepQuietly(75L);
                }
            } catch (Throwable e) {
                if (isCurrent(session)) {
                    if (e instanceof Error) {
                        GtaRadioMod.LOGGER.error("Erreur fatale lecture playlist locale {}: {}", track, e.toString(), e);
                        setStatusIfCurrent(session, Status.ERROR);
                        return;
                    }
                    consecutiveFailures++;
                    GtaRadioMod.LOGGER.warn("Erreur lecture playlist locale {}: {}", track, e.getMessage());
                    sleepQuietly(100L);
                }
            }

            int maxAllowed = Math.max(1, queue.size());
            if (consecutiveFailures >= maxAllowed && isCurrent(session)) {
                GtaRadioMod.LOGGER.warn("Playlist locale arrêtée : aucun fichier audio lisible ({} échec(s)).", consecutiveFailures);
                setStatusIfCurrent(session, Status.ERROR);
                return;
            }
        }
    }

    private static List<Path> resolveLocalPlaylistPaths(List<String> rawFiles) {
        List<Path> paths = new ArrayList<>();
        if (rawFiles == null) {
            return paths;
        }
        for (String entry : rawFiles) {
            if (entry == null || entry.isBlank()) {
                continue;
            }
            String trimmed = entry.trim();
            try {
                Path candidate;
                if (trimmed.toLowerCase(Locale.ROOT).startsWith("file://")) {
                    candidate = Path.of(URI.create(trimmed));
                } else {
                    Path p = Path.of(trimmed);
                    candidate = p.isAbsolute() ? p : RadioConfig.CONFIG_DIR.resolve(p);
                }
                paths.add(candidate.normalize());
            } catch (IllegalArgumentException e) {
                GtaRadioMod.LOGGER.warn("Chemin de playlist locale invalide ignoré : {}", trimmed);
            }
        }
        return paths;
    }

    private static boolean isSupportedLocalAudio(Path p) {
        if (p == null || !Files.isRegularFile(p)) {
            return false;
        }
        Path fileName = p.getFileName();
        if (fileName == null) {
            return false;
        }
        String lower = fileName.toString().toLowerCase(Locale.ROOT);
        return lower.endsWith(".mp3") || lower.endsWith(".ogg") || lower.endsWith(".wav");
    }

    private void runStreamLoop(StreamSession session, String rawUrl) {
        String trimmed = rawUrl.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("file://") || (!lower.startsWith("http://") && !lower.startsWith("https://"))) {
            handleLocalM3uEntry(session, trimmed, lower);
            return;
        }

        int attempt = 0;
        while (isCurrent(session)) {
            HttpURLConnection conn = null;
            long framesDecoded = 0;
            try {
                setStatusIfCurrent(session, attempt == 0 ? Status.CONNECTING : Status.CONNECTING);
                conn = openWithRedirects(session, trimmed);
                if (conn == null || !isCurrent(session)) {
                    return;
                }

                int responseCode = conn.getResponseCode();
                if (!isCurrent(session)) {
                    return;
                }
                if (responseCode >= 400) {
                    throw new IOException("HTTP " + responseCode);
                }

                String contentType = conn.getContentType();
                String ctLower = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
                if (ctLower.contains("text/html") || ctLower.contains("mpegurl") || ctLower.contains("audio/aac")) {
                    GtaRadioMod.LOGGER.warn("Format de flux non supporté ({}) pour {}", contentType, trimmed);
                    setStatusIfCurrent(session, Status.ERROR);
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
                        ? new IcyMetaInputStream(raw, metaInt, title -> setTitleIfCurrent(session, title))
                        : raw;
                session.stream = stream;

                try (InputStream closeable = stream) {
                    if (ctLower.contains("ogg")) {
                        framesDecoded = decodeOggStream(session, closeable, false);
                    } else {
                        framesDecoded = decodeMp3Stream(session, closeable, false);
                    }
                }
            } catch (Throwable e) {
                if (isCurrent(session)) {
                    if (e instanceof Error) {
                        GtaRadioMod.LOGGER.error("Erreur fatale sur le flux ({}) : {}", trimmed, e.toString(), e);
                        setStatusIfCurrent(session, Status.ERROR);
                        return;
                    }
                    GtaRadioMod.LOGGER.warn("Flux interrompu ({}) : {}", trimmed, e.getMessage());
                }
            } finally {
                session.stream = null;
                if (conn != null) {
                    if (session.connection == conn) {
                        session.connection = null;
                    }
                    try {
                        conn.disconnect();
                    } catch (Exception ignored) {
                    }
                }
            }

            if (!isCurrent(session)) {
                return;
            }

            if (framesDecoded >= 50) {
                attempt = 0;
            } else {
                attempt++;
            }

            if (attempt >= MAX_RECONNECT_ATTEMPTS) {
                GtaRadioMod.LOGGER.warn("Abandon du flux {} après {} tentatives.", trimmed, attempt);
                setStatusIfCurrent(session, Status.ERROR);
                return;
            }

            setStatusIfCurrent(session, Status.CONNECTING);
            long delay = RECONNECT_DELAYS_MS[Math.min(attempt, RECONNECT_DELAYS_MS.length - 1)];
            if (!sleepQuietly(delay)) {
                return;
            }
        }
    }

    private void handleLocalM3uEntry(StreamSession session, String rawUrl, String lower) {
        try {
            Path path;
            if (lower.startsWith("file://")) {
                path = Path.of(URI.create(rawUrl));
            } else {
                Path candidate = Path.of(rawUrl);
                path = candidate.isAbsolute() ? candidate : RadioConfig.CONFIG_DIR.resolve(rawUrl);
            }
            if (!Files.isRegularFile(path)) {
                setStatusIfCurrent(session, Status.ERROR);
                return;
            }
            setTitleIfCurrent(session, SelfRadioPlaylist.prettyTrackName(path));
            long decoded = playLocalFile(session, path);
            if (isCurrent(session)) {
                setStatusIfCurrent(session, decoded > 0 ? Status.STOPPED : Status.ERROR);
            }
        } catch (IllegalArgumentException e) {
            if (isCurrent(session)) {
                GtaRadioMod.LOGGER.warn("Chemin local invalide {}: {}", rawUrl, e.getMessage());
                setStatusIfCurrent(session, Status.ERROR);
            }
        } catch (Exception e) {
            if (isCurrent(session)) {
                GtaRadioMod.LOGGER.warn("Erreur lecture fichier {}: {}", rawUrl, e.getMessage());
                setStatusIfCurrent(session, Status.ERROR);
            }
        }
    }

    private HttpURLConnection openWithRedirects(StreamSession session, String startUrl) throws IOException {
        String currentUrl = startUrl;
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            if (!isCurrent(session)) {
                return null;
            }
            URL url = URI.create(currentUrl).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(7000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "GtaRadioMinecraft/1.0");
            conn.setRequestProperty("Icy-MetaData", "1");
            session.connection = conn;

            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                session.connection = null;
                if (loc == null || loc.isBlank()) {
                    throw new IOException("Redirection HTTP " + code + " sans Location");
                }
                currentUrl = URI.create(currentUrl).resolve(loc).toString();
                continue;
            }
            return conn;
        }
        throw new IOException("Trop de redirections HTTP");
    }

    private long playLocalFile(StreamSession session, Path track) throws Exception {
        String name = track.getFileName().toString().toLowerCase(Locale.ROOT);
        try (InputStream is = new BufferedInputStream(new FileInputStream(track.toFile()), 16384)) {
            if (name.endsWith(".ogg")) {
                return decodeOggStream(session, is, true);
            } else if (name.endsWith(".wav")) {
                return decodeWavStream(session, is, true);
            } else {
                return decodeMp3Stream(session, is, true);
            }
        }
    }

    private long decodeMp3Stream(StreamSession session, InputStream in, boolean localFile) throws Exception {
        Bitstream bitstream = new Bitstream(in);
        Decoder decoder = new Decoder();
        SourceDataLine line = null;
        int currentRate = -1;
        int currentChannels = -1;
        byte[] byteBuffer = new byte[4608];
        long framesDecoded = 0;
        int consecutiveErrors = 0;
        boolean endedNaturally = false;

        try {
            while (isCurrent(session)) {
                if (localFile) {
                    while (pausedByGame.get() && isCurrent(session)) {
                        sleepQuietly(50L);
                    }
                    if (!isCurrent(session)) {
                        break;
                    }
                }

                Header frameHeader;
                try {
                    frameHeader = bitstream.readFrame();
                } catch (BitstreamException be) {
                    consecutiveErrors++;
                    if (consecutiveErrors > MAX_CONSECUTIVE_FRAME_ERRORS) {
                        throw be;
                    }
                    safeCloseFrame(bitstream);
                    continue;
                }

                if (frameHeader == null) {
                    endedNaturally = true;
                    break;
                }

                int frameRate = frameHeader.frequency();
                int frameChannels = frameHeader.mode() == Header.SINGLE_CHANNEL ? 1 : 2;
                if (line != null && (frameRate != currentRate || frameChannels != currentChannels)) {
                    // Format changed mid-stream (e.g., jingle -> song): rebuild Decoder and reopen line
                    closeLine(session, line);
                    line = null;
                    decoder = new Decoder();
                }

                SampleBuffer output;
                try {
                    output = (SampleBuffer) decoder.decodeFrame(frameHeader, bitstream);
                } catch (DecoderException | ArrayIndexOutOfBoundsException | NullPointerException frameErr) {
                    consecutiveErrors++;
                    if (consecutiveErrors > MAX_CONSECUTIVE_FRAME_ERRORS) {
                        throw frameErr;
                    }
                    safeCloseFrame(bitstream);
                    continue;
                }

                consecutiveErrors = 0;
                int sampleCount = output.getBufferLength();
                if (sampleCount > 0) {
                    if (line == null) {
                        currentRate = decoder.getOutputFrequency();
                        currentChannels = decoder.getOutputChannels();
                        AudioFormat format = new AudioFormat(
                                AudioFormat.Encoding.PCM_SIGNED,
                                currentRate,
                                16,
                                currentChannels,
                                currentChannels * 2,
                                currentRate,
                                false
                        );
                        line = openAndBindLine(session, format);
                        if (line == null) {
                            return framesDecoded;
                        }
                    }

                    short[] samples = output.getBuffer();
                    int byteLen = sampleCount * 2;
                    if (byteBuffer.length < byteLen) {
                        byteBuffer = new byte[byteLen];
                    }
                    float swGain = softwareGainFactor(session);
                    for (int i = 0; i < sampleCount; i++) {
                        short s = samples[i];
                        if (swGain == 0.0f) {
                            s = 0;
                        } else if (swGain < 0.999f) {
                            s = (short) Math.max(-32768, Math.min(32767, Math.round(s * swGain)));
                        }
                        byteBuffer[i * 2] = (byte) (s & 0xFF);
                        byteBuffer[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                    }
                    line.write(byteBuffer, 0, byteLen);
                    framesDecoded++;
                }
                bitstream.closeFrame();
            }

            if (localFile && endedNaturally && line != null && isCurrent(session)) {
                line.drain();
            }
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
            }
            closeLine(session, line);
        }
        return framesDecoded;
    }

    private long decodeOggStream(StreamSession session, InputStream in, boolean localFile) throws Exception {
        long chunksDecoded = 0;
        SourceDataLine line = null;
        try (JOrbisAudioStream ogg = new JOrbisAudioStream(in)) {
            AudioFormat srcFmt = ogg.getFormat();
            int sampleRate = Math.max(8000, Math.round(srcFmt.getSampleRate()));
            int channels = Math.max(1, srcFmt.getChannels());
            AudioFormat pcm16 = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    sampleRate,
                    16,
                    channels,
                    channels * 2,
                    sampleRate,
                    false
            );
            line = openAndBindLine(session, pcm16);
            if (line == null) {
                return 0;
            }

            FloatArrayList floats = new FloatArrayList(4096);
            byte[] pcmBuf = new byte[8192];
            boolean endedNaturally = false;

            while (isCurrent(session)) {
                if (localFile) {
                    while (pausedByGame.get() && isCurrent(session)) {
                        sleepQuietly(50L);
                    }
                    if (!isCurrent(session)) {
                        break;
                    }
                }
                floats.clear();
                boolean more = ogg.readChunk(floats::add);
                if (!floats.isEmpty()) {
                    int n = floats.size();
                    int byteLen = n * 2;
                    if (pcmBuf.length < byteLen) {
                        pcmBuf = new byte[byteLen];
                    }
                    float swGain = softwareGainFactor(session);
                    for (int i = 0; i < n; i++) {
                        float sample = Math.max(-1.0f, Math.min(1.0f, floats.getFloat(i)));
                        short s = swGain == 0.0f ? 0 : (short) Math.round(sample * 32767.0f * swGain);
                        pcmBuf[i * 2] = (byte) (s & 0xFF);
                        pcmBuf[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                    }
                    line.write(pcmBuf, 0, byteLen);
                    chunksDecoded++;
                }
                if (!more) {
                    endedNaturally = true;
                    break;
                }
            }
            if (localFile && endedNaturally && isCurrent(session)) {
                line.drain();
            }
        } finally {
            closeLine(session, line);
        }
        return chunksDecoded;
    }

    private long decodeWavStream(StreamSession session, InputStream in, boolean localFile) throws Exception {
        long chunksDecoded = 0;
        SourceDataLine line = null;
        try (AudioInputStream raw = AudioSystem.getAudioInputStream(in)) {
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
            try (AudioInputStream decoded = AudioSystem.getAudioInputStream(pcm16, raw)) {
                line = openAndBindLine(session, pcm16);
                if (line == null) {
                    return 0;
                }
                byte[] buf = new byte[4096];
                int n;
                boolean endedNaturally = false;
                while (isCurrent(session)) {
                    if (localFile) {
                        while (pausedByGame.get() && isCurrent(session)) {
                            sleepQuietly(50L);
                        }
                        if (!isCurrent(session)) {
                            break;
                        }
                    }
                    n = decoded.read(buf, 0, buf.length);
                    if (n == -1) {
                        endedNaturally = true;
                        break;
                    }
                    if (n > 0) {
                        float swGain = softwareGainFactor(session);
                        if (swGain == 0.0f) {
                            for (int i = 0; i < n; i++) buf[i] = 0;
                        } else if (swGain < 0.999f) {
                            for (int i = 0; i + 1 < n; i += 2) {
                                short s = (short) ((buf[i] & 0xFF) | (buf[i + 1] << 8));
                                s = (short) Math.max(-32768, Math.min(32767, Math.round(s * swGain)));
                                buf[i] = (byte) (s & 0xFF);
                                buf[i + 1] = (byte) ((s >> 8) & 0xFF);
                            }
                        }
                        line.write(buf, 0, n);
                        chunksDecoded++;
                    }
                }
                if (localFile && endedNaturally && isCurrent(session)) {
                    line.drain();
                }
            }
        } finally {
            closeLine(session, line);
        }
        return chunksDecoded;
    }

    private SourceDataLine openAndBindLine(StreamSession session, AudioFormat format) {
        SourceDataLine line;
        try {
            line = AudioSystem.getSourceDataLine(format);
            line.open(format);
        } catch (LineUnavailableException e) {
            GtaRadioMod.LOGGER.error("Impossible d'ouvrir la sortie audio Java Sound", e);
            setStatusIfCurrent(session, Status.ERROR);
            return null;
        }

        synchronized (stateLock) {
            if (generation.get() != session.gen) {
                try {
                    line.close();
                } catch (Exception ignored) {
                }
                return null;
            }
            session.hasHardwareGain = line.isControlSupported(FloatControl.Type.MASTER_GAIN);
            session.line = line;
            applyGain(line);
            line.start();
            status = Status.PLAYING;
        }
        return line;
    }

    private float softwareGainFactor(StreamSession session) {
        float effective = getEffectiveVolume();
        if (effective <= 0.0005f) {
            return 0.0f;
        }
        return session.hasHardwareGain ? 1.0f : effective;
    }

    private void applyGainToCurrent() {
        StreamSession s = currentSession;
        if (s != null) {
            applyGain(s.line);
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
                if (effective <= 0.0005f) {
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

    private void closeLine(StreamSession session, SourceDataLine line) {
        if (line == null) {
            return;
        }
        synchronized (stateLock) {
            if (session.line == line) {
                session.line = null;
            }
        }
        try {
            line.stop();
            line.close();
        } catch (Exception ignored) {
        }
    }

    private static void safeCloseFrame(Bitstream bitstream) {
        try {
            bitstream.closeFrame();
        } catch (Exception ignored) {
        }
    }

    private static boolean sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
