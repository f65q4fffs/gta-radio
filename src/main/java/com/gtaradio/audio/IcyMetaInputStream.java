package com.gtaradio.audio;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wraps an HTTP Icecast/Shoutcast stream and strips inline ICY metadata blocks.
 * Properly clears stale track titles on empty StreamTitle='', handles skip()/available()/mark(),
 * and avoids truncating titles containing quotes or UTF-8/Windows-1252 characters.
 */
public class IcyMetaInputStream extends FilterInputStream {
    private static final Pattern STREAM_TITLE_PATTERN = Pattern.compile(
            "StreamTitle='(.*?)';(?=\\s*Stream\\w+=|\\s*$)",
            Pattern.DOTALL
    );
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private final int metaInterval;
    private final Consumer<String> titleListener;
    private int remainingBytes;
    private boolean eofReached = false;

    public IcyMetaInputStream(InputStream in, int metaInterval, Consumer<String> titleListener) {
        super(in);
        this.metaInterval = metaInterval;
        this.remainingBytes = metaInterval;
        this.titleListener = titleListener;
    }

    @Override
    public int read() throws IOException {
        if (eofReached) {
            return -1;
        }
        if (metaInterval <= 0) {
            int b = super.read();
            if (b == -1) eofReached = true;
            return b;
        }
        if (remainingBytes == 0) {
            if (!readMetadataBlock()) {
                eofReached = true;
                return -1;
            }
            remainingBytes = metaInterval;
        }
        int b = super.read();
        if (b == -1) {
            eofReached = true;
        } else {
            remainingBytes--;
        }
        return b;
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        if (len <= 0) {
            return 0;
        }
        if (eofReached) {
            return -1;
        }
        if (metaInterval <= 0) {
            int n = super.read(b, off, len);
            if (n == -1) eofReached = true;
            return n;
        }
        if (remainingBytes == 0) {
            if (!readMetadataBlock()) {
                eofReached = true;
                return -1;
            }
            remainingBytes = metaInterval;
        }
        int toRead = Math.min(len, remainingBytes);
        int read = super.read(b, off, toRead);
        if (read == -1) {
            eofReached = true;
        } else if (read > 0) {
            remainingBytes -= read;
        }
        return read;
    }

    @Override
    public long skip(long n) throws IOException {
        if (n <= 0 || eofReached) {
            return 0;
        }
        byte[] buf = new byte[(int) Math.min(n, 4096)];
        long skipped = 0;
        while (skipped < n) {
            int r = read(buf, 0, (int) Math.min(buf.length, n - skipped));
            if (r == -1) {
                break;
            }
            skipped += r;
        }
        return skipped;
    }

    @Override
    public int available() throws IOException {
        if (eofReached) {
            return 0;
        }
        int av = super.available();
        return metaInterval > 0 ? Math.min(av, Math.max(0, remainingBytes)) : av;
    }

    @Override
    public boolean markSupported() {
        return false;
    }

    @Override
    public synchronized void mark(int readlimit) {
        // Not supported: resetting underlying stream would desync remainingBytes
    }

    @Override
    public synchronized void reset() throws IOException {
        throw new IOException("mark/reset not supported on IcyMetaInputStream");
    }

    private boolean readMetadataBlock() throws IOException {
        int lenByte = super.read();
        if (lenByte == -1) {
            return false;
        }
        if (lenByte == 0) {
            return true;
        }
        int metaLength = lenByte * 16;
        byte[] metaBuf = new byte[metaLength];
        int offset = 0;
        while (offset < metaLength) {
            int n = super.read(metaBuf, offset, metaLength - offset);
            if (n < 0) {
                // Truncated metadata block on EOF: do not emit broken title
                return false;
            }
            offset += n;
        }

        // Trim trailing zero padding bytes
        int effectiveLen = offset;
        while (effectiveLen > 0 && metaBuf[effectiveLen - 1] == 0) {
            effectiveLen--;
        }
        String meta = new String(metaBuf, 0, effectiveLen, StandardCharsets.UTF_8);
        if (meta.indexOf('\uFFFD') >= 0) {
            meta = new String(metaBuf, 0, effectiveLen, WINDOWS_1252);
        }
        Matcher m = STREAM_TITLE_PATTERN.matcher(meta);
        if (m.find() && titleListener != null) {
            // Emit even empty string so stale track titles clear during ads / DJ breaks
            titleListener.accept(m.group(1).trim());
        }
        return true;
    }
}
