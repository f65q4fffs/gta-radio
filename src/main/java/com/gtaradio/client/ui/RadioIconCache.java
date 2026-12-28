package com.gtaradio.client.ui;

import com.gtaradio.GtaRadioMod;
import com.gtaradio.client.RadioConfig;
import com.gtaradio.model.RadioStation;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import javax.imageio.spi.IIORegistry;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Downloads, decodes (PNG/JPG/WebP with explicit jarJar SPI registration),
 * atomically caches to config/gtaradio/cache/icons/, and registers GL_LINEAR DynamicTextures.
 * Hardened against ARM64 UnsatisfiedLinkError, infinite stream OOM, and partial cache files.
 */
public final class RadioIconCache {
    public record CachedIcon(ResourceLocation location, int width, int height) {
    }

    private static final int MAX_DOWNLOAD_BYTES = 4 * 1024 * 1024;
    private static final int MAX_CACHE_DIMENSION = 256;

    private static final ExecutorService DOWNLOAD_POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "gtaradio-icon-loader");
        t.setDaemon(true);
        return t;
    });

    private static final Map<String, CachedIcon> TEXTURES = new ConcurrentHashMap<>();
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger GENERATION = new AtomicInteger(0);
    private static volatile boolean webpSpiAttempted = false;
    private static volatile boolean webpAvailable = false;

    private RadioIconCache() {
    }

    private static synchronized void ensureWebpRegistered() {
        if (webpSpiAttempted) {
            return;
        }
        webpSpiAttempted = true;
        try {
            IIORegistry.getDefaultInstance().registerServiceProvider(new com.luciad.imageio.webp.WebPImageReaderSpi());
            webpAvailable = true;
        } catch (Throwable t) {
            GtaRadioMod.LOGGER.warn("Décodeur WebP indisponible sur cette plateforme ({}) — fallback monogramme actif.", t.toString());
            webpAvailable = false;
        }
    }

    public static void preload(List<RadioStation> stations) {
        ensureWebpRegistered();
        for (RadioStation station : stations) {
            String src = station.logoSource();
            if (src != null && !src.isBlank()) {
                getOrRequest(src);
            }
        }
    }

    @Nullable
    public static CachedIcon getOrRequest(@Nullable String logoSource) {
        if (logoSource == null || logoSource.isBlank()) {
            return null;
        }
        CachedIcon loaded = TEXTURES.get(logoSource);
        if (loaded != null) {
            return loaded;
        }
        if (FAILED.contains(logoSource) || !PENDING.add(logoSource)) {
            return null;
        }

        int gen = GENERATION.get();
        DOWNLOAD_POOL.submit(() -> fetchAndRegister(logoSource, gen));
        return null;
    }

    private static void fetchAndRegister(String logoSource, int gen) {
        ensureWebpRegistered();
        try {
            if (gen != GENERATION.get()) {
                return;
            }
            Files.createDirectories(RadioConfig.ICON_CACHE_DIR);
            Path cachedPng = cachePathFor(logoSource);

            if (!Files.isRegularFile(cachedPng)) {
                byte[] bytes = loadRawBytes(logoSource);
                if (bytes == null || bytes.length == 0) {
                    FAILED.add(logoSource);
                    return;
                }

                // Skip WebP decode cleanly if native library failed to load (e.g., Apple Silicon ARM64)
                if (isWebpHeader(bytes) && !webpAvailable) {
                    FAILED.add(logoSource);
                    return;
                }

                BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
                if (img == null) {
                    GtaRadioMod.LOGGER.warn("Format d'image non supporté pour {}", logoSource);
                    FAILED.add(logoSource);
                    return;
                }
                img = downscaleIfTooLarge(img);
                writePngAtomically(img, cachedPng);
            }

            NativeImage nativeImage;
            try (InputStream is = Files.newInputStream(cachedPng)) {
                nativeImage = NativeImage.read(is);
            } catch (IOException corrupt) {
                // Remove truncated/corrupted cache file so next reload can re-download cleanly
                Files.deleteIfExists(cachedPng);
                throw corrupt;
            }

            if (gen != GENERATION.get()) {
                nativeImage.close();
                return;
            }

            int w = nativeImage.getWidth();
            int h = nativeImage.getHeight();
            final NativeImage imgToUpload = nativeImage;
            Minecraft.getInstance().execute(() -> {
                if (gen != GENERATION.get()) {
                    imgToUpload.close();
                    return;
                }
                try {
                    DynamicTexture texture = new DynamicTexture(imgToUpload);
                    texture.setFilter(true, false);
                    String safeId = "logo_" + shortHash(logoSource);
                    ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, safeId);
                    Minecraft.getInstance().getTextureManager().register(loc, texture);
                    TEXTURES.put(logoSource, new CachedIcon(loc, w, h));
                } catch (Throwable t) {
                    imgToUpload.close();
                    FAILED.add(logoSource);
                    GtaRadioMod.LOGGER.warn("Échec enregistrement texture {}: {}", logoSource, t.toString());
                }
            });
        } catch (Throwable t) {
            GtaRadioMod.LOGGER.warn("Échec chargement logo {}: {}", logoSource, t.toString());
            FAILED.add(logoSource);
        } finally {
            PENDING.remove(logoSource);
        }
    }

    @Nullable
    private static byte[] loadRawBytes(String logoSource) throws IOException {
        if (logoSource.startsWith("http://") || logoSource.startsWith("https://")) {
            return downloadBytesBounded(logoSource);
        }
        Path local = Path.of(logoSource);
        if (!Files.isRegularFile(local) || Files.size(local) > MAX_DOWNLOAD_BYTES) {
            return null;
        }
        return Files.readAllBytes(local);
    }

    private static byte[] downloadBytesBounded(String urlStr) throws IOException {
        URL url = URI.create(urlStr).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(10000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "GtaRadioMinecraft/1.0");
        try {
            int code = conn.getResponseCode();
            if (code >= 400) {
                throw new IOException("HTTP " + code);
            }
            long contentLength = conn.getContentLengthLong();
            if (contentLength > MAX_DOWNLOAD_BYTES) {
                throw new IOException("Image trop volumineuse (" + contentLength + " octets)");
            }
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(65536, (int) Math.max(4096, contentLength)))) {
                byte[] buf = new byte[8192];
                int total = 0;
                int n;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_DOWNLOAD_BYTES) {
                        throw new IOException("Limite de 4 Mo dépassée pour le logo");
                    }
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            conn.disconnect();
        }
    }

    private static boolean isWebpHeader(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    private static BufferedImage downscaleIfTooLarge(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= MAX_CACHE_DIMENSION && h <= MAX_CACHE_DIMENSION) {
            return src;
        }
        float scale = Math.min((float) MAX_CACHE_DIMENSION / w, (float) MAX_CACHE_DIMENSION / h);
        int nw = Math.max(1, Math.round(w * scale));
        int nh = Math.max(1, Math.round(h * scale));
        BufferedImage resized = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = resized.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(src, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return resized;
    }

    private static void writePngAtomically(BufferedImage img, Path target) throws IOException {
        Path tmp = Files.createTempFile(RadioConfig.ICON_CACHE_DIR, "icon_", ".tmp");
        try {
            if (!ImageIO.write(img, "PNG", tmp.toFile())) {
                throw new IOException("ImageIO ne peut pas écrire le format PNG");
            }
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static Path cachePathFor(String logoSource) {
        return RadioConfig.ICON_CACHE_DIR.resolve(shortHash(logoSource) + ".png");
    }

    private static String shortHash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    public static void clearMemoryOnly() {
        clearCache(false);
    }

    public static void clearCache(boolean purgeDisk) {
        GENERATION.incrementAndGet();
        PENDING.clear();
        FAILED.clear();

        if (purgeDisk && Files.isDirectory(RadioConfig.ICON_CACHE_DIR)) {
            try (Stream<Path> files = Files.list(RadioConfig.ICON_CACHE_DIR)) {
                files.filter(Files::isRegularFile).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                    }
                });
            } catch (IOException ignored) {
            }
        }

        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            for (CachedIcon icon : TEXTURES.values()) {
                mc.getTextureManager().release(icon.location());
            }
            TEXTURES.clear();
        });
    }
}
