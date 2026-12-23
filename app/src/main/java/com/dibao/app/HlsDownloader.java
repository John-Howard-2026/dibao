package com.dibao.app;

import android.content.Context;
import android.webkit.CookieManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 把 HLS(m3u8) 的分片下载下来、按需 AES-128 解密、按顺序拼成一个文件，再发布到公共「下载」目录。
 * 只做拼接不做转封装：TS 分片拼出来就是 .ts，fMP4 的 EXT-X-MAP 初始化段前置拼接。
 */
public class HlsDownloader implements DownloadTaskManager.Cancellable {

    public interface Callback {
        void onProgress(int done, int total, String message);

        /** savedPath 为可展示的保存位置；发布到公共目录失败时退化为应用私有目录路径 */
        void onFinished(boolean success, String message, String savedPath);
    }

    private static final int MAX_REDIRECTS = 5;
    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 20000;
    /** 分片并发下载的段数（按分片数取 min） */
    private static final int MAX_PARALLEL = 6;

    private final Context context;
    private final String pageUrl;
    private final String userAgent;
    private final Map<String, byte[]> keyCache = new ConcurrentHashMap<>();

    private volatile boolean cancelled = false;
    private String resolvedName;

    public HlsDownloader(Context context, String pageUrl, String userAgent) {
        this.context = context.getApplicationContext();
        this.pageUrl = pageUrl;
        this.userAgent = userAgent;
    }

    public void cancel() {
        cancelled = true;
    }

    public void start(String playlistUrl, String fileName, Callback callback) {
        new Thread(() -> execute(playlistUrl, fileName, callback)).start();
    }

    private void execute(String playlistUrl, String fileName, Callback callback) {
        File temp = null;
        try {
            temp = download(playlistUrl, fileName, callback);
            if (temp == null) {
                return;   // download() 内部已经回调过失败
            }
            String publishName = resolvedName == null ? fileName : resolvedName;
            String saved = PublicFilePublisher.publish(context, temp, publishName, mimeOf(publishName));
            temp.delete();
            if (saved != null) {
                callback.onFinished(true, null, saved);
            } else {
                callback.onFinished(false, context.getString(R.string.download_publish_failed), null);
            }
        } catch (Exception e) {
            LogUtil.log("HLS 下载失败", e);
            if (temp != null) temp.delete();
            callback.onFinished(false, e.getMessage(), null);
        }
    }

    /** 下载并合并到应用私有目录，成功返回临时文件；失败时已回调并返回 null。 */
    private File download(String playlistUrl, String fileName, Callback callback) throws Exception {
        callback.onProgress(0, 0, context.getString(R.string.media_hls_reading));

        M3u8Parser.Playlist playlist = M3u8Parser.parse(fetchText(playlistUrl), playlistUrl);
        if (playlist.isMaster && !playlist.variants.isEmpty()) {
            M3u8Parser.Variant best = null;
            List<M3u8Parser.Variant> variants = playlist.variants;
            for (int i = 0; i < variants.size(); i++) {
                M3u8Parser.Variant variant = variants.get(i);
                if (best == null || variant.bandwidth > best.bandwidth) best = variant;
            }
            playlist = M3u8Parser.parse(fetchText(best.url), best.url);
        }
        if (playlist.segments.isEmpty()) {
            callback.onFinished(false, context.getString(R.string.media_hls_no_segments), null);
            return null;
        }
        resolvedName = adjustName(fileName, playlist);
        final List<M3u8Parser.Segment> segments = playlist.segments;
        final int total = segments.size();
        final File dir = PublicFilePublisher.tempDir(context, "hls");
        final File temp = new File(dir, resolvedName + ".part");

        final int workers = Math.min(MAX_PARALLEL, total);
        final File[] parts = new File[workers];
        final AtomicInteger done = new AtomicInteger(0);
        final AtomicReference<Exception> error = new AtomicReference<>();

        try {
            // EXT-X-MAP 初始化段在最前，串行写
            try (OutputStream head = new FileOutputStream(temp)) {
                for (int i = 0; i < playlist.initUris.size(); i++) {
                    head.write(fetchBytes(playlist.initUris.get(i), -1, -1));
                }
            }

            Thread[] threads = new Thread[workers];
            for (int k = 0; k < workers; k++) {
                final int from = (int) ((long) total * k / workers);
                final int to = (int) ((long) total * (k + 1) / workers);
                parts[k] = new File(dir, resolvedName + ".part." + k);
                final File partFile = parts[k];
                threads[k] = new Thread(() -> {
                    try (OutputStream out = new FileOutputStream(partFile)) {
                        for (int i = from; i < to; i++) {
                            if (cancelled || error.get() != null) return;
                            M3u8Parser.Segment segment = segments.get(i);
                            byte[] data = fetchBytes(segment.url, segment.byteOffset, segment.byteLength);
                            if (segment.keyUri != null) data = decrypt(data, segment);
                            out.write(data);
                            int d = done.incrementAndGet();
                            callback.onProgress(d, total,
                                context.getString(R.string.media_hls_progress, d, total));
                        }
                    } catch (Exception e) {
                        error.compareAndSet(null, e);
                    }
                });
                threads[k].start();
            }

            for (int k = 0; k < workers; k++) {
                try {
                    threads[k].join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }

            if (cancelled) throw new Exception(context.getString(R.string.media_hls_cancelled));
            Exception failure = error.get();
            if (failure != null) throw failure;

            // 按段顺序拼到最终文件
            try (OutputStream out = new FileOutputStream(temp, true)) {
                for (int k = 0; k < workers; k++) {
                    try (InputStream in = new FileInputStream(parts[k])) {
                        byte[] buffer = new byte[32768];
                        int length;
                        while ((length = in.read(buffer)) > 0) out.write(buffer, 0, length);
                    }
                    parts[k].delete();
                }
            }
            return temp;
        } catch (Exception e) {
            // 失败/取消不留半成品，否则临时目录会攒一堆 .part
            temp.delete();
            for (int k = 0; k < parts.length; k++) {
                if (parts[k] != null) parts[k].delete();
            }
            throw e;
        }
    }

    /** fMP4 流（带 EXT-X-MAP）拼出来其实是 MP4，按 .mp4 存，播放兼容性更好 */
    private static String adjustName(String fileName, M3u8Parser.Playlist playlist) {
        if (playlist.initUris.isEmpty()) return fileName;
        if (fileName.toLowerCase(Locale.ROOT).endsWith(".ts")) {
            return fileName.substring(0, fileName.length() - 3) + ".mp4";
        }
        return fileName;
    }

    private static String mimeOf(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".ts") || lower.endsWith(".m2ts")) return "video/mp2t";
        if (lower.endsWith(".mp4") || lower.endsWith(".m4v")) return "video/mp4";
        return "application/octet-stream";
    }

    private String fetchText(String url) throws Exception {
        return new String(fetchBytes(url, -1, -1), "UTF-8");
    }

    private byte[] fetchBytes(String url, long offset, long length) throws Exception {
        String current = url;
        for (int attempt = 0; attempt <= MAX_REDIRECTS; attempt++) {
            if (cancelled) throw new Exception(context.getString(R.string.media_hls_cancelled));
            HttpURLConnection connection = (HttpURLConnection) new URL(current).openConnection();
            try {
                connection.setConnectTimeout(CONNECT_TIMEOUT);
                connection.setReadTimeout(READ_TIMEOUT);
                connection.setRequestProperty("Accept", "*/*");
                if (userAgent != null) connection.setRequestProperty("User-Agent", userAgent);
                if (pageUrl != null) connection.setRequestProperty("Referer", pageUrl);
                String cookie = CookieManager.getInstance().getCookie(current);
                if (cookie != null && !cookie.isEmpty()) connection.setRequestProperty("Cookie", cookie);
                if (offset >= 0 && length > 0) {
                    connection.setRequestProperty("Range", "bytes=" + offset + "-" + (offset + length - 1));
                }
                int code = connection.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null || location.isEmpty()) throw new Exception("HTTP " + code);
                    current = M3u8Parser.resolve(current, location);
                    if (current == null) throw new Exception("HTTP " + code);
                    continue;
                }
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                return readAll(connection.getInputStream());
            } finally {
                connection.disconnect();
            }
        }
        throw new Exception("重定向次数过多");
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            byte[] buffer = new byte[16384];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        } finally {
            in.close();
        }
        return out.toByteArray();
    }

    private byte[] decrypt(byte[] data, M3u8Parser.Segment segment) throws Exception {
        byte[] key = keyCache.get(segment.keyUri);
        if (key == null) {
            key = fetchBytes(segment.keyUri, -1, -1);
            keyCache.put(segment.keyUri, key);
        }
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(ivOf(segment)));
        return cipher.doFinal(data);
    }

    /** IV 优先用 playlist 里写的，否则按分片序号构造（HLS 规范）。 */
    private static byte[] ivOf(M3u8Parser.Segment segment) {
        String hex = segment.iv;
        if (hex != null) {
            if (hex.startsWith("0x") || hex.startsWith("0X")) hex = hex.substring(2);
            if (hex.length() == 32) {
                byte[] iv = new byte[16];
                for (int i = 0; i < 16; i++) {
                    iv[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
                }
                return iv;
            }
        }
        byte[] iv = new byte[16];
        long sequence = segment.sequence;
        for (int i = 0; i < 8; i++) {
            iv[15 - i] = (byte) (sequence & 0xFF);
            sequence >>= 8;
        }
        return iv;
    }
}
