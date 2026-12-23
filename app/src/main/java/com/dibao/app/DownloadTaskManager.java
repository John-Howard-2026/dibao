package com.dibao.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 下载任务的内存登记表：记录进行中/刚结束的任务进度，供下载管理页展示与取消。
 * 只活在进程内；进程结束后未完成的任务可从磁盘上的 .dibao 断点续传。
 */
public class DownloadTaskManager {

    public static final int STATUS_RUNNING = 0;
    public static final int STATUS_DONE = 1;
    public static final int STATUS_FAILED = 2;
    public static final int STATUS_CANCELLED = 3;

    /** 可取消的下载器（多线程直链 / HLS）统一抽象 */
    public interface Cancellable {
        void cancel();
    }

    public static class Task {
        public final String id;
        public final String fileName;
        public final String url;
        public final String mimeType;
        public final String referer;
        public long done;
        public long total;
        public int threads;
        public int status = STATUS_RUNNING;
        public String savedPath;
        public String message;
        public boolean hls;
        public Cancellable downloader;

        Task(String id, String fileName, String url, String mimeType, String referer) {
            this.id = id;
            this.fileName = fileName;
            this.url = url;
            this.mimeType = mimeType;
            this.referer = referer;
        }

        /** 未知总长时返回 -1，UI 用不确定进度条。 */
        public int percent() {
            if (total <= 0) return -1;
            long value = done * 100 / total;
            if (value < 0) value = 0;
            if (value > 100) value = 100;
            return (int) value;
        }
    }

    private static DownloadTaskManager instance;

    private final List<Task> tasks = new ArrayList<>();

    private DownloadTaskManager(Context context) {
        // 任务状态只放内存，不持久化；断点信息由 MultiThreadDownloader 的 .dibao 文件负责
    }

    public static synchronized DownloadTaskManager getInstance(Context context) {
        if (instance == null) {
            instance = new DownloadTaskManager(context.getApplicationContext());
        }
        return instance;
    }

    public synchronized Task add(String fileName, String url, String mimeType, String referer) {
        Task task = new Task(UUID.randomUUID().toString(), fileName, url, mimeType, referer);
        tasks.add(0, task);
        return task;
    }

    public synchronized Task find(String id) {
        if (id == null) return null;
        for (int i = 0; i < tasks.size(); i++) {
            if (id.equals(tasks.get(i).id)) return tasks.get(i);
        }
        return null;
    }

    public synchronized void updateProgress(String id, long done, long total) {
        Task task = find(id);
        if (task == null) return;
        task.done = done;
        if (total > 0) task.total = total;
    }

    public synchronized void setThreads(String id, int threads) {
        Task task = find(id);
        if (task != null) task.threads = threads;
    }

    public synchronized void finish(String id, int status, String savedPath, String message) {
        Task task = find(id);
        if (task == null) return;
        task.status = status;
        task.savedPath = savedPath;
        task.message = message;
        if (status == STATUS_DONE && task.total > 0) task.done = task.total;
    }

    public synchronized void remove(String id) {
        if (id == null) return;
        for (int i = tasks.size() - 1; i >= 0; i--) {
            if (id.equals(tasks.get(i).id)) tasks.remove(i);
        }
    }

    public synchronized List<Task> snapshot() {
        return new ArrayList<>(tasks);
    }
}
