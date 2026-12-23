package com.dibao.app;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * 记录页面加载过程中出现过的视频/音频地址。
 * shouldInterceptRequest 在后台线程回调，UI 线程会读取，所以进出都加锁。
 */
public class MediaSniffer {

    private static final int MAX_ITEMS = 200;

    /** 分片类扩展名不入库：一个 HLS 页面会有成百上千个 .ts/.m4s，只留播放列表本身 */
    private static final String[] VIDEO_EXT = {"mp4", "webm", "m4v", "mov", "mkv", "flv", "3gp"};
    private static final String[] AUDIO_EXT = {"mp3", "m4a", "aac", "ogg", "oga", "flac", "wav", "opus"};

    private static final String KIND_HLS = "hls";
    private static final String KIND_VIDEO = "video";
    private static final String KIND_AUDIO = "audio";

    public static class MediaItem {
        public final String url;
        public final String kind;
        public final String ext;

        MediaItem(String url, String kind, String ext) {
            this.url = url;
            this.kind = kind;
            this.ext = ext;
        }
    }

    private final LinkedHashMap<String, MediaItem> items = new LinkedHashMap<>();

    public synchronized void add(String url) {
        MediaItem item = classify(url);
        if (item == null) return;
        if (items.containsKey(item.url)) return;
        if (items.size() >= MAX_ITEMS) {
            String oldest = items.keySet().iterator().next();
            items.remove(oldest);
        }
        items.put(item.url, item);
    }

    public synchronized List<MediaItem> list() {
        return new ArrayList<>(items.values());
    }

    public synchronized void clear() {
        items.clear();
    }

    public static boolean isHlsUrl(String url) {
        return KIND_HLS.equals(kindOf(url));
    }

    /**
     * DOM 里明确来自 video/audio 元素的地址，即便没有常见后缀也当作媒体；
     * 普通网络请求判定严格一些，避免把接口地址当成媒体。
     */
    public static MediaItem classifyElement(String url) {
        MediaItem item = classify(url);
        if (item != null) return item;
        if (url == null) return null;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return new MediaItem(trimmed, KIND_VIDEO, "");
        }
        return null;
    }

    /** 判定是否是可直接下载的媒体地址，不是则返回 null。 */
    public static MediaItem classify(String url) {
        if (url == null) return null;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null;
        String kind = kindOf(trimmed);
        if (kind == null) return null;
        return new MediaItem(trimmed, kind, extensionOf(trimmed));
    }

    /** 返回 "hls" / "video" / "audio"，都不是则返回 null。 */
    private static String kindOf(String url) {
        String ext = extensionOf(url);
        if (ext.isEmpty()) return null;
        if ("m3u8".equals(ext)) return KIND_HLS;
        for (int i = 0; i < VIDEO_EXT.length; i++) {
            if (VIDEO_EXT[i].equals(ext)) return KIND_VIDEO;
        }
        for (int i = 0; i < AUDIO_EXT.length; i++) {
            if (AUDIO_EXT[i].equals(ext)) return KIND_AUDIO;
        }
        return null;
    }

    /** 取 URL 路径部分的扩展名（小写、不含点）；查询串与锚点先去掉。 */
    public static String extensionOf(String url) {
        if (url == null) return "";
        String path = url;
        int hash = path.indexOf('#');
        if (hash >= 0) path = path.substring(0, hash);
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        int slash = path.lastIndexOf('/');
        int dot = path.lastIndexOf('.');
        if (dot <= slash) return "";
        String ext = path.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (ext.isEmpty() || ext.length() > 5) return "";
        for (int i = 0; i < ext.length(); i++) {
            char c = ext.charAt(i);
            boolean ascii = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (!ascii) return "";
        }
        return ext;
    }
}
