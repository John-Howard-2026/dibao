package com.dibao.app;

import android.content.Context;
import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 直链 HTTP 多线程分块下载。
 * 先探测服务端是否支持 Range：支持则切成若干段并发下、边下边把每段进度写进 .dibao 元数据（断点续传），
 * 不支持或长度未知则退化为单线程顺序下。全部下完再发布到公共「下载」目录。
 */
public class MultiThreadDownloader implements DownloadTaskManager.Cancellable {

    public interface Callback {
        /** 探测完成、准备开始时回调一次（单线程时 threads 为 1） */
        void onPrepared(String fileName, long total, int threads);

        void onProgress(long done, long total);

        /** savedPath 为可展示的保存位置；失败时为 null */
        void onFinished(boolean success, String message, String savedPath);
    }

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 20000;
    private static final int MAX_REDIRECTS = 5;
    private static final long MIN_CHUNK = 256 * 1024;
    private static final long SAVE_INTERVAL_MS = 1200L;
    private static final long NOTIFY_INTERVAL_MS = 300L;

    private static class Segment {
        long start;
        long end;
        long done;
    }

    private static class Probe {
        String finalUrl;
        long total;
        boolean acceptRanges;
        String etag;
        String lastModified;
    }

    private final Context context;
    private final String url;
    private final String fileName;
    private final String mimeType;
    private final String userAgent;
    private final String referer;
    private final int threadCount;

    private final Object metaLock = new Object();
    private final Object connLock = new Object();
    private final List<HttpURLConnection> activeConnections = new ArrayList<>();

    private volatile boolean cancelled = false;
    private volatile long notifiedAt = 0;
    private volatile long totalBytes = -1;

    private Probe probe;
    private File metaFile;
    private List<Segment> segments;

    public MultiThreadDownloader(Context context, String url, String fileName, String mimeType,
                                 String userAgent, String referer, int threadCount) {
        this.context = context.getApplicationContext();
        this.url = url;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.userAgent = userAgent;
        this.referer = referer;
        this.threadCount = threadCount < 1 ? 4 : threadCount;
    }

    public void cancel() {
        cancelled = true;
        synchronized (connLock) {
            for (int i = 0; i < activeConnections.size(); i++) {
                try {
                    activeConnections.get(i).disconnect();
                } catch (Exception ignored) {
                }
            }
        }
    }

    public void start(Callback callback) {
        new Thread(() -> execute(callback)).start();
    }

    private void execute(Callback callback) {
        File partFile = null;
        try {
            probe = probe();
            totalBytes = probe.total;
            boolean ranged = probe.acceptRanges && probe.total > 0;

            File dir = PublicFilePublisher.tempDir(context, "http");
            partFile = new File(dir, fileName + ".part");
            metaFile = new File(dir, fileName + ".dibao");

            if (ranged) {
                int threads = chooseThreads(probe.total);
                segments = loadOrCreateSegments(threads);
            } else {
                segments = createSingleSegment();
            }

            final AtomicLong done = new AtomicLong(sumDone(segments));
            callback.onPrepared(fileName, totalBytes, segments.size());
            callback.onProgress(done.get(), totalBytes);

            if (cancelled) {
                callback.onFinished(false, context.getString(R.string.download_cancelled), null);
                return;
            }

            boolean ok = ranged
                ? downloadRanged(probe.finalUrl, partFile, done, callback)
                : downloadSingle(probe.finalUrl, partFile, done, callback);

            if (cancelled) {
                callback.onFinished(false, context.getString(R.string.download_cancelled), null);
                return;
            }
            if (!ok) {
                callback.onFinished(false, context.getString(R.string.download_failed), null);
                return;
            }

            String saved = PublicFilePublisher.publish(context, partFile, fileName, mimeType);
            if (saved == null) {
                saved = partFile.getAbsolutePath();
                callback.onFinished(true, null, saved);
            } else {
                partFile.delete();
                if (metaFile != null) metaFile.delete();
                DownloadRecordManager.getInstance(context).add(fileName, saved, totalBytes);
                callback.onFinished(true, null, saved);
            }
        } catch (Exception e) {
            LogUtil.log("多线程下载失败", e);
            String message = e.getMessage();
            callback.onFinished(false, message == null
                               ? context.getString(R.string.download_failed) : message, null);
        }
    }

    /** 探测：跟随重定向，用 Range 请求判断是否支持分块并取总长度。 */
    private Probe probe() throws Exception {
        Probe result = new Probe();
        String current = url;
        for (int attempt = 0; attempt <= MAX_REDIRECTS; attempt++) {
            if (cancelled) throw new Exception(context.getString(R.string.download_cancelled));
            HttpURLConnection connection = (HttpURLConnection) new URL(current).openConnection();
            configure(connection);
            connection.setRequestProperty("Range", "bytes=0-0");
            try {
                int code = connection.getResponseCode();
                if (code >= 300 && code < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null || location.isEmpty()) throw new Exception("HTTP " + code);
                    current = M3u8Parser.resolve(current, location);
                    if (current == null) throw new Exception("HTTP " + code);
                    continue;
                }
                result.finalUrl = current;
                result.etag = connection.getHeaderField("ETag");
                result.lastModified = connection.getHeaderField("Last-Modified");
                if (code == 206) {
                    result.total = parseContentRangeTotal(connection.getHeaderField("Content-Range"));
                    result.acceptRanges = result.total > 0;
                } else if (code == 200) {
                    result.total = contentLengthOf(connection);
                    String acceptRanges = connection.getHeaderField("Accept-Ranges");
                    result.acceptRanges = result.total > 0 && acceptRanges != null
                        && acceptRanges.toLowerCase(Locale.ROOT).contains("bytes");
                } else {
                    throw new Exception("HTTP " + code);
                }
                return result;
            } finally {
                connection.disconnect();
            }
        }
        throw new Exception("重定向次数过多");
    }

    /** 打开一个已连上且响应为 2xx 的连接；start<0 表示不发送 Range。 */
    private HttpURLConnection open(String url, long start, long end) throws Exception {
        String current = url;
        for (int attempt = 0; attempt <= MAX_REDIRECTS; attempt++) {
            if (cancelled) throw new Exception(context.getString(R.string.download_cancelled));
            HttpURLConnection connection = (HttpURLConnection) new URL(current).openConnection();
            configure(connection);
            if (start >= 0) {
                connection.setRequestProperty("Range", "bytes=" + start + "-" + (end >= 0 ? String.valueOf(end) : ""));
            }
            int code = connection.getResponseCode();
            if (code >= 300 && code < 400) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null || location.isEmpty()) throw new Exception("HTTP " + code);
                current = M3u8Parser.resolve(current, location);
                if (current == null) throw new Exception("HTTP " + code);
                continue;
            }
            if (code != 200 && code != 206) {
                connection.disconnect();
                throw new Exception("HTTP " + code);
            }
            if (code == 200 && start > 0) {
                connection.disconnect();
                throw new Exception("服务器忽略 Range");
            }
            return connection;
        }
        throw new Exception("重定向次数过多");
    }

    private void configure(HttpURLConnection connection) {
        connection.setConnectTimeout(CONNECT_TIMEOUT);
        connection.setReadTimeout(READ_TIMEOUT);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept", "*/*");
        if (userAgent != null && !userAgent.isEmpty()) connection.setRequestProperty("User-Agent", userAgent);
        if (referer != null && !referer.isEmpty()) connection.setRequestProperty("Referer", referer);
        String cookie = CookieManager.getInstance().getCookie(url);
        if (cookie != null && !cookie.isEmpty()) connection.setRequestProperty("Cookie", cookie);
    }

    private boolean downloadRanged(String url, File partFile, AtomicLong done, Callback callback) {
        final AtomicBoolean error = new AtomicBoolean(false);
        final int count = segments.size();
        Thread[] threads = new Thread[count];
        for (int i = 0; i < count; i++) {
            Segment segment = segments.get(i);
            threads[i] = new Thread(() -> {
                try {
                    downloadSegment(url, partFile, segment, done, callback);
                } catch (Exception e) {
                    if (!cancelled) {
                        LogUtil.log("分段下载失败", e);
                        error.set(true);
                    }
                }
            });
            threads[i].start();
        }
        for (int i = 0; i < count; i++) {
            try {
                threads[i].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        saveMeta();
        return !error.get() && !cancelled;
    }

    private void downloadSegment(String url, File partFile, Segment segment, AtomicLong done, Callback callback)
        throws Exception {
        long from = segment.start + segment.done;
        if (from > segment.end) return;

        HttpURLConnection connection = open(url, from, segment.end);
        register(connection);
        try {
            InputStream in = connection.getInputStream();
            RandomAccessFile raf = new RandomAccessFile(partFile, "rw");
            try {
                raf.seek(from);
                byte[] buffer = new byte[32768];
                long lastSave = System.currentTimeMillis();
                int length;
                while ((length = in.read(buffer)) > 0) {
                    if (cancelled) return;
                    raf.write(buffer, 0, length);
                    segment.done += length;
                    long current = done.addAndGet(length);
                    notifyProgress(current, callback);
                    long now = System.currentTimeMillis();
                    if (now - lastSave >= SAVE_INTERVAL_MS) {
                        lastSave = now;
                        saveMeta();
                    }
                }
            } finally {
                raf.close();
                in.close();
            }
        } finally {
            unregister(connection);
            connection.disconnect();
        }
    }

    private boolean downloadSingle(String url, File partFile, AtomicLong done, Callback callback) throws Exception {
        HttpURLConnection connection = open(url, -1, -1);
        register(connection);
        try {
            InputStream in = connection.getInputStream();
            RandomAccessFile raf = new RandomAccessFile(partFile, "rw");
            try {
                raf.setLength(0);
                byte[] buffer = new byte[32768];
                int length;
                while ((length = in.read(buffer)) > 0) {
                    if (cancelled) return false;
                    raf.write(buffer, 0, length);
                    long current = done.addAndGet(length);
                    notifyProgress(current, callback);
                }
            } finally {
                raf.close();
                in.close();
            }
        } finally {
            unregister(connection);
            connection.disconnect();
        }
        return true;
    }

    private void notifyProgress(long done, Callback callback) {
        long now = System.currentTimeMillis();
        if (now - notifiedAt < NOTIFY_INTERVAL_MS) return;
        notifiedAt = now;
        callback.onProgress(done, totalBytes);
    }

    private int chooseThreads(long total) {
        int bySize = (int) (total / MIN_CHUNK);
        if (bySize < 1) bySize = 1;
        return Math.min(threadCount, bySize);
    }

    private List<Segment> createSegments(long total, int threads) {
        List<Segment> list = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Segment segment = new Segment();
            segment.start = total * i / threads;
            segment.end = total * (i + 1) / threads - 1;
            segment.done = 0;
            list.add(segment);
        }
        return list;
    }

    private List<Segment> createSingleSegment() {
        List<Segment> list = new ArrayList<>();
        Segment segment = new Segment();
        segment.start = 0;
        segment.end = -1;
        segment.done = 0;
        list.add(segment);
        return list;
    }

    /** 有可用的 .dibao 断点就续传，否则新建分段并落一份元数据。 */
    private List<Segment> loadOrCreateSegments(int threads) {
        synchronized (metaLock) {
            if (metaFile.exists()) {
                try {
                    JSONObject obj = new JSONObject(readText(metaFile));
                    boolean sameFile = probe.total == obj.optLong("total")
                        && threads == obj.optInt("threads")
                        && eq(probe.finalUrl, obj.optString("url"))
                        && eq(probe.etag, obj.optString("etag"));
                    JSONArray array = obj.optJSONArray("segments");
                    if (sameFile && array != null && array.length() == threads) {
                        List<Segment> list = new ArrayList<>();
                        for (int i = 0; i < array.length(); i++) {
                            JSONObject item = array.getJSONObject(i);
                            Segment segment = new Segment();
                            segment.start = item.optLong("start");
                            segment.end = item.optLong("end");
                            segment.done = item.optLong("done");
                            long length = segment.end - segment.start + 1;
                            if (segment.done < 0) segment.done = 0;
                            if (segment.done > length) segment.done = length;
                            list.add(segment);
                        }
                        return list;
                    }
                } catch (Exception e) {
                    LogUtil.log("读取下载断点失败", e);
                }
            }
            List<Segment> list = createSegments(probe.total, threads);
            saveMeta(list);
            return list;
        }
    }

    private void saveMeta() {
        saveMeta(segments);
    }

    private void saveMeta(List<Segment> list) {
        synchronized (metaLock) {
            if (metaFile == null || probe == null || list == null) return;
            try {
                JSONObject obj = new JSONObject();
                obj.put("url", probe.finalUrl);
                obj.put("name", fileName);
                obj.put("mime", mimeType == null ? "" : mimeType);
                obj.put("referer", referer == null ? "" : referer);
                obj.put("ua", userAgent == null ? "" : userAgent);
                obj.put("total", probe.total);
                obj.put("threads", list.size());
                obj.put("etag", probe.etag == null ? "" : probe.etag);
                obj.put("lastModified", probe.lastModified == null ? "" : probe.lastModified);
                JSONArray array = new JSONArray();
                for (int i = 0; i < list.size(); i++) {
                    Segment segment = list.get(i);
                    JSONObject item = new JSONObject();
                    item.put("start", segment.start);
                    item.put("end", segment.end);
                    item.put("done", segment.done);
                    array.put(item);
                }
                obj.put("segments", array);
                writeText(metaFile, obj.toString());
            } catch (Exception e) {
                LogUtil.log("保存下载断点失败", e);
            }
        }
    }

    private void register(HttpURLConnection connection) {
        synchronized (connLock) {
            activeConnections.add(connection);
        }
    }

    private void unregister(HttpURLConnection connection) {
        synchronized (connLock) {
            activeConnections.remove(connection);
        }
    }

    private static long sumDone(List<Segment> list) {
        long sum = 0;
        for (int i = 0; i < list.size(); i++) {
            sum += list.get(i).done;
        }
        return sum;
    }

    private static boolean eq(String a, String b) {
        String x = a == null ? "" : a;
        String y = b == null ? "" : b;
        return x.equals(y);
    }

    private static long parseContentRangeTotal(String contentRange) {
        if (contentRange == null) return -1;
        int slash = contentRange.lastIndexOf('/');
        if (slash < 0) return -1;
        String value = contentRange.substring(slash + 1).trim();
        if ("*".equals(value)) return -1;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static long contentLengthOf(HttpURLConnection connection) {
        String header = connection.getHeaderField("Content-Length");
        if (header == null) return -1;
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String readText(File file) throws Exception {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
            return new String(out.toByteArray(), "UTF-8");
        }
    }

    private static void writeText(File file, String text) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(text.getBytes("UTF-8"));
        }
    }
}
