package com.system22.auth;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class MemoryClassSource extends URLStreamHandler {

    private static final String PROTOCOL = "s22core";

    private final Map<String, byte[]> entries;

    private MemoryClassSource(Map<String, byte[]> entries) {
        this.entries = entries;
    }

    @SuppressWarnings("deprecation")
    static URL mount(byte[] innerJar) throws IOException {
        Map<String, byte[]> entries = new HashMap<>();
        byte[] buf = new byte[8192];

        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(innerJar))) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(1024, (int) Math.max(0, e.getSize())));
                int n;
                while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
                entries.put(e.getName(), out.toByteArray());
            }
        }

        if (entries.isEmpty()) throw new IOException("core archive contained no entries");

        return new URL(PROTOCOL, "core", -1, "/", new MemoryClassSource(entries));
    }

    @Override
    protected URLConnection openConnection(URL u) {
        String path = u.getPath();
        if (path.startsWith("/")) path = path.substring(1);
        final byte[] data = entries.get(path);

        return new URLConnection(u) {
            @Override
            public void connect() throws IOException {
                if (data == null) throw new FileNotFoundException(url.toString());
            }

            @Override
            public InputStream getInputStream() throws IOException {
                connect();
                return new ByteArrayInputStream(data);
            }

            @Override
            public int getContentLength() {
                return data == null ? -1 : data.length;
            }

            @Override
            public long getContentLengthLong() {
                return data == null ? -1L : data.length;
            }
        };
    }

    @Override
    protected int hashCode(URL u) {
        return u.toExternalForm().hashCode();
    }

    @Override
    protected boolean equals(URL a, URL b) {
        return a.toExternalForm().equals(b.toExternalForm());
    }

    @Override
    protected boolean sameFile(URL a, URL b) {
        return equals(a, b);
    }

    @Override
    protected synchronized InetAddress getHostAddress(URL u) {
        return null;
    }
}
