package com.gtaradio.audio;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wraps an HTTP Icecast/Shoutcast MP3 stream and strips out ICY inline metadata blocks
 * while notifying a listener whenever StreamTitle updates.
 */
public class IcyMetaInputStream extends FilterInputStream {
    private static final Pattern STREAM_TITLE_PATTERN = Pattern.compile("StreamTitle='(.*?)';");

    private final int metaInterval;
    private final Consumer<String> titleListener;
    private int remainingBytes;

    public IcyMetaInputStream(InputStream in, int metaInterval, Consumer<String> titleListener) {
        super(in);
        this.metaInterval = metaInterval;
        this.remainingBytes = metaInterval;
        this.titleListener = titleListener;
    }

    @Override
    public int read() throws IOException {
        if (metaInterval <= 0) {
            return super.read();
        }
        if (remainingBytes == 0) {
            readMetadataBlock();
            remainingBytes = metaInterval;
        }
        int b = super.read();
        if (b != -1) {
            remainingBytes--;
        }
        return b;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        if (metaInterval <= 0) {
            return super.read(b, off, len);
        }
        if (remainingBytes == 0) {
            readMetadataBlock();
            remainingBytes = metaInterval;
        }
        int toRead = Math.min(len, remainingBytes);
        int read = super.read(b, off, toRead);
        if (read > 0) {
            remainingBytes -= read;
        }
        return read;
    }

    private void readMetadataBlock() throws IOException {
        int lenByte = super.read();
        if (lenByte <= 0) {
            return;
        }
        int metaLength = lenByte * 16;
        byte[] metaBuf = new byte[metaLength];
        int offset = 0;
        while (offset < metaLength) {
            int n = super.read(metaBuf, offset, metaLength - offset);
            if (n < 0) {
                break;
            }
            offset += n;
        }
        String meta = new String(metaBuf, 0, offset, StandardCharsets.UTF_8).trim();
        Matcher m = STREAM_TITLE_PATTERN.matcher(meta);
        if (m.find()) {
            String title = m.group(1).trim();
            if (!title.isEmpty() && titleListener != null) {
                titleListener.accept(title);
            }
        }
    }
}
