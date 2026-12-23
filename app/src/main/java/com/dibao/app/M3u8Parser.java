package com.dibao.app;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * m3u8 纯解析（不联网），供 HlsDownloader 使用。
 * 支持 master/media playlist、EXT-X-KEY(AES-128)、EXT-X-MAP、EXT-X-BYTERANGE、EXT-X-MEDIA-SEQUENCE。
 */
public class M3u8Parser {

    public static class Segment {
        public String url;
        /** 非空表示这一片用 AES-128 加密 */
        public String keyUri;
        public String iv;
        public long byteOffset = -1;
        public long byteLength = -1;
        public long sequence;
    }

    public static class Variant {
        public int bandwidth;
        public String url;
    }

    public static class Playlist {
        public final List<Segment> segments = new ArrayList<>();
        public final List<String> initUris = new ArrayList<>();
        public final List<Variant> variants = new ArrayList<>();
        public long totalDurationMs;
        public boolean isMaster;
    }

    public static Playlist parse(String text, String baseUrl) {
        Playlist playlist = new Playlist();
        if (text == null) return playlist;

        String keyUri = null;
        String keyIv = null;
        long byteOffset = -1;
        long byteLength = -1;
        long sequence = 0;
        double pendingDuration = 0;
        int pendingBandwidth = -1;

        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            if (line.startsWith("#")) {
                if (line.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                    sequence = parseLong(valueOf(line), 0);
                } else if (line.startsWith("#EXT-X-KEY:")) {
                    String attrs = valueOf(line);
                    String method = attr(attrs, "METHOD");
                    if (method == null || "NONE".equalsIgnoreCase(method)) {
                        keyUri = null;
                        keyIv = null;
                    } else if ("AES-128".equalsIgnoreCase(method)) {
                        keyUri = resolve(baseUrl, attr(attrs, "URI"));
                        keyIv = attr(attrs, "IV");
                    } else {
                        // SAMPLE-AES / 其它加密方式不支持，按未加密处理，避免产出乱码文件
                        keyUri = null;
                        keyIv = null;
                    }
                } else if (line.startsWith("#EXT-X-MAP:")) {
                    String uri = resolve(baseUrl, attr(valueOf(line), "URI"));
                    if (uri != null) playlist.initUris.add(uri);
                } else if (line.startsWith("#EXT-X-BYTERANGE:")) {
                    String value = valueOf(line);
                    int at = value.indexOf('@');
                    if (at >= 0) {
                        byteLength = parseLong(value.substring(0, at), -1);
                        byteOffset = parseLong(value.substring(at + 1), -1);
                    } else {
                        byteLength = parseLong(value, -1);
                        byteOffset = lastEnd(playlist);
                    }
                } else if (line.startsWith("#EXTINF:")) {
                    String value = valueOf(line);
                    int comma = value.indexOf(',');
                    if (comma >= 0) value = value.substring(0, comma);
                    pendingDuration = parseDouble(value, 0);
                } else if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    pendingBandwidth = (int) parseLong(attr(valueOf(line), "BANDWIDTH"), -1);
                }
                continue;
            }

            String resolved = resolve(baseUrl, line);
            if (resolved == null) continue;

            if (pendingBandwidth >= 0) {
                Variant variant = new Variant();
                variant.bandwidth = pendingBandwidth;
                variant.url = resolved;
                playlist.variants.add(variant);
                playlist.isMaster = true;
                pendingBandwidth = -1;
                continue;
            }

            Segment segment = new Segment();
            segment.url = resolved;
            segment.keyUri = keyUri;
            segment.iv = keyIv;
            segment.byteOffset = byteOffset;
            segment.byteLength = byteLength;
            segment.sequence = sequence;
            playlist.segments.add(segment);
            playlist.totalDurationMs += (long) (pendingDuration * 1000);

            pendingDuration = 0;
            byteOffset = -1;
            byteLength = -1;
            sequence++;
        }
        return playlist;
    }

    /** 把相对地址解析成绝对地址；无法解析时返回 null。 */
    public static String resolve(String baseUrl, String relative) {
        if (relative == null) return null;
        String trimmed = relative.trim();
        if (trimmed.isEmpty()) return null;
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed;
        if (baseUrl == null || baseUrl.isEmpty()) return null;
        try {
            return new URI(baseUrl).resolve(trimmed).toString();
        } catch (Exception e) {
            int slash = baseUrl.lastIndexOf('/');
            return slash < 0 ? null : baseUrl.substring(0, slash + 1) + trimmed;
        }
    }

    /** 取冒号后面的内容。 */
    private static String valueOf(String line) {
        int colon = line.indexOf(':');
        return colon < 0 ? "" : line.substring(colon + 1).trim();
    }

    /** BYTERANGE 省略偏移时，偏移紧接上一分片结尾。 */
    private static long lastEnd(Playlist playlist) {
        if (playlist.segments.isEmpty()) return -1;
        Segment last = playlist.segments.get(playlist.segments.size() - 1);
        if (last.byteOffset < 0 || last.byteLength < 0) return -1;
        return last.byteOffset + last.byteLength;
    }

    private static String attr(String attrs, String name) {
        if (attrs == null) return null;
        String quoted = name + "=\"";
        int at = attrs.indexOf(quoted);
        if (at >= 0) {
            int start = at + quoted.length();
            int end = attrs.indexOf('"', start);
            return end > start ? attrs.substring(start, end) : null;
        }
        String[] parts = attrs.split(",");
        for (int i = 0; i < parts.length; i++) {
            int eq = parts[i].indexOf('=');
            if (eq <= 0) continue;
            if (parts[i].substring(0, eq).trim().equals(name)) {
                return parts[i].substring(eq + 1).trim();
            }
        }
        return null;
    }

    private static long parseLong(String text, long fallback) {
        if (text == null) return fallback;
        try {
            return Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String text, double fallback) {
        if (text == null) return fallback;
        try {
            return Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
