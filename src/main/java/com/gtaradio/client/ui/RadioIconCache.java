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
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Downloads, decodes (PNG & WebP via webp-imageio), caches to config/gtaradio/cache/icons/,
 * and registers crisp GL_LINEAR DynamicTextures with original dimensions preserved.
 */
public final class RadioIconCache {
    public record CachedIcon(ResourceLocation location, int width, int height) {
    }

    private static final ExecutorService DOWNLOAD_POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "gtaradio-icon-loader");
        t.setDaemon(true);
        return t;
    });

    private static final Map<String, CachedIcon> TEXTURES = new ConcurrentHashMap<>();
    private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private RadioIconCache() {
    }

    public static void preload(List<RadioStation> stations) {
        for (RadioStation station : stations) {
            String src = station.logoSource();
            if (src != null && !src.isBlank()) {
                getOrRequest(src, false);
            }
        }
    }

    @Nullable
    public static CachedIcon getOrRequest(@Nullable String logoSource, boolean circleCrop) {
        if (logoSource == null || logoSource.isBlank()) {
            return null;
        }
        String cacheKey = logoSource + (circleCrop ? "#circle" : "#raw");
        CachedIcon loaded = TEXTURES.get(cacheKey);
        if (loaded != null) {
            return loaded;
        }
        if (FAILED.contains(cacheKey) || !PENDING.add(cacheKey)) {
            return null;
        }

        DOWNLOAD_POOL.submit(() -> fetchAndRegister(logoSource, cacheKey, circleCrop));
        return null;
    }

    private static void fetchAndRegister(String logoSource, String cacheKey, boolean circleCrop) {
        try {
            Files.createDirectories(RadioConfig.ICON_CACHE_DIR);
            Path rawPng = cachePathFor(logoSource, false);
            Path finalPng = circleCrop ? cachePathFor(logoSource, true) : rawPng;

            if (!Files.isRegularFile(rawPng)) {
                byte[] bytes;
                if (logoSource.startsWith("http://") || logoSource.startsWith("https://")) {
                    bytes = downloadBytes(logoSource);
                } else {
                    Path local = Path.of(logoSource);
                    if (!Files.isRegularFile(local)) {
                        FAILED.add(cacheKey);
                        PENDING.remove(cacheKey);
                        return;
                    }
                    bytes = Files.readAllBytes(local);
                }

                BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
                if (img == null) {
                    GtaRadioMod.LOGGER.warn("Format d'image non supporté pour {}", logoSource);
                    FAILED.add(cacheKey);
                    PENDING.remove(cacheKey);
                    return;
                }
                ImageIO.write(img, "PNG", rawPng.toFile());
            }

            if (circleCrop && !Files.isRegularFile(finalPng)) {
                BufferedImage raw = ImageIO.read(rawPng.toFile());
                if (raw != null) {
                    BufferedImage cropped = makeCircleCropped(raw);
                    ImageIO.write(cropped, "PNG", finalPng.toFile());
                } else {
                    finalPng = rawPng;
                }
            }

            try (InputStream is = Files.newInputStream(finalPng)) {
                NativeImage nativeImage = NativeImage.read(is);
                int w = nativeImage.getWidth();
                int h = nativeImage.getHeight();
                Minecraft.getInstance().execute(() -> {
                    DynamicTexture texture = new DynamicTexture(nativeImage);
                    // Linear filtering avoids blocky/jagged edges when downscaling high-res logos
                    texture.setFilter(true, false);
                    String safeId = "logo_" + shortHash(cacheKey);
                    ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(GtaRadioMod.MOD_ID, safeId);
                    Minecraft.getInstance().getTextureManager().register(loc, texture);
                    TEXTURES.put(cacheKey, new CachedIcon(loc, w, h));
                    PENDING.remove(cacheKey);
                });
            }
        } catch (Exception e) {
            GtaRadioMod.LOGGER.warn("Échec chargement logo {}: {}", logoSource, e.getMessage());
            FAILED.add(cacheKey);
            PENDING.remove(cacheKey);
        }
    }

    private static BufferedImage makeCircleCropped(BufferedImage src) {
        int size = Math.min(src.getWidth(), src.getHeight());
        int sx = (src.getWidth() - size) / 2;
        int sy = (src.getHeight() - size) / 2;
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setClip(new Ellipse2D.Float(0, 0, size, size));
        g.drawImage(src, 0, 0, size, size, sx, sy, sx + size, sy + size, null);
        g.setComposite(AlphaComposite.SrcOver);
        g.dispose();
        return out;
    }

    private static byte[] downloadBytes(String urlStr) throws Exception {
        URL url = URI.create(urlStr).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(10000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "GtaRadioMinecraft/1.0");
        try (InputStream is = conn.getInputStream()) {
            return is.readAllBytes();
        } finally {
            conn.disconnect();
        }
    }

    private static Path cachePathFor(String logoSource, boolean circleCrop) {
        return RadioConfig.ICON_CACHE_DIR.resolve(shortHash(logoSource) + (circleCrop ? "_circle.png" : ".png"));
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
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            for (CachedIcon icon : TEXTURES.values()) {
                mc.getTextureManager().release(icon.location());
            }
            TEXTURES.clear();
            PENDING.clear();
            FAILED.clear();
        });
    }
}
