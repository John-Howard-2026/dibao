package com.dibao.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 前台服务：承载自研多线程下载，保证切后台/锁屏时继续下载，并用一条汇总通知显示总进度。
 */
public class DownloadService extends Service {

    public static final String ACTION_START = "com.dibao.app.action.DOWNLOAD_START";
    public static final String ACTION_START_HLS = "com.dibao.app.action.DOWNLOAD_START_HLS";
    public static final String ACTION_CANCEL = "com.dibao.app.action.DOWNLOAD_CANCEL";
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_MIME = "mime";
    public static final String EXTRA_REFERER = "referer";
    public static final String EXTRA_USER_AGENT = "user_agent";
    public static final String EXTRA_TASK_ID = "task_id";

    private static final String CHANNEL_ID = "dibao_download";
    private static final int NOTIFICATION_ID = 4201;
    private static final int DEFAULT_THREADS = 4;

    private final Map<String, DownloadTaskManager.Cancellable> running =
        new LinkedHashMap<>();
    private NotificationManager notificationManager;
    private Handler mainHandler;
    private boolean foregroundStarted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        mainHandler = new Handler(Looper.getMainLooper());
        createChannel();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        String action = intent.getAction();
        if (ACTION_CANCEL.equals(action)) {
            cancelTask(intent.getStringExtra(EXTRA_TASK_ID));
        } else if (ACTION_START.equals(action)) {
            startDownload(intent);
        } else if (ACTION_START_HLS.equals(action)) {
            startHls(intent);
        }
        return START_NOT_STICKY;
    }

    private int preferedThreads() {
        int v = getSharedPreferences("dibao_browser", MODE_PRIVATE).getInt("download_threads", DEFAULT_THREADS);
        if (v < 1) v = 1;
        if (v > 16) v = 16;
        return v;
    }

    private void startDownload(Intent intent) {
        final String url = intent.getStringExtra(EXTRA_URL);
        final String name = intent.getStringExtra(EXTRA_NAME);
        if (url == null || name == null) {
            // 经 startForegroundService 启动的必须先进入前台再停，否则系统判定超时
            ensureForeground();
            stopIfIdle();
            return;
        }
        final String mime = intent.getStringExtra(EXTRA_MIME);
        final String referer = intent.getStringExtra(EXTRA_REFERER);
        final String userAgent = intent.getStringExtra(EXTRA_USER_AGENT);

        final DownloadTaskManager manager = DownloadTaskManager.getInstance(this);
        final DownloadTaskManager.Task task = manager.add(name, url, mime, referer);
        final MultiThreadDownloader downloader =
            new MultiThreadDownloader(this, url, name, mime, userAgent, referer, preferedThreads());
        task.downloader = downloader;
        synchronized (running) {
            running.put(task.id, downloader);
        }

        ensureForeground();
        updateNotification();

        downloader.start(new MultiThreadDownloader.Callback() {
            @Override
            public void onPrepared(String fileName, long total, int threads) {
                manager.updateProgress(task.id, task.done, total);
                manager.setThreads(task.id, threads);
                updateNotification();
            }

            @Override
            public void onProgress(long done, long total) {
                manager.updateProgress(task.id, done, total);
                updateNotification();
            }

            @Override
            public void onFinished(boolean success, String message, String savedPath) {
                int status = success ? DownloadTaskManager.STATUS_DONE : DownloadTaskManager.STATUS_FAILED;
                manager.finish(task.id, status, savedPath, message);
                synchronized (running) {
                    running.remove(task.id);
                }
                updateNotification();
                if (success) {
                    final String text = getString(R.string.download_saved, savedPath);
                    mainHandler.post(() -> Toast.makeText(DownloadService.this, text, Toast.LENGTH_LONG).show());
                }
                stopIfIdle();
            }
        });
    }

    /** HLS(m3u8) 播放列表下载：与直链一样跑在前台服务里，不阻塞界面 */
    private void startHls(Intent intent) {
        final String url = intent.getStringExtra(EXTRA_URL);
        final String name = intent.getStringExtra(EXTRA_NAME);
        if (url == null || name == null) {
            ensureForeground();
            stopIfIdle();
            return;
        }
        final String pageUrl = intent.getStringExtra(EXTRA_REFERER);
        final String userAgent = intent.getStringExtra(EXTRA_USER_AGENT);

        final DownloadTaskManager manager = DownloadTaskManager.getInstance(this);
        final DownloadTaskManager.Task task = manager.add(name, url, "video/mp2t", pageUrl);
        task.hls = true;
        final HlsDownloader downloader = new HlsDownloader(this, pageUrl, userAgent);
        task.downloader = downloader;
        synchronized (running) {
            running.put(task.id, downloader);
        }

        ensureForeground();
        updateNotification();

        downloader.start(url, name, new HlsDownloader.Callback() {
            @Override
            public void onProgress(int doneCount, int totalCount, String message) {
                manager.updateProgress(task.id, doneCount, totalCount);
                updateNotification();
            }

            @Override
            public void onFinished(boolean success, String message, String savedPath) {
                int status = success ? DownloadTaskManager.STATUS_DONE : DownloadTaskManager.STATUS_FAILED;
                manager.finish(task.id, status, savedPath, message);
                synchronized (running) {
                    running.remove(task.id);
                }
                updateNotification();
                if (success && savedPath != null) {
                    java.io.File savedFile = new java.io.File(savedPath);
                    DownloadRecordManager.getInstance(DownloadService.this)
                        .add(savedFile.getName(), savedPath, savedFile.length());
                    final String text = getString(R.string.download_saved, savedPath);
                    mainHandler.post(() -> Toast.makeText(DownloadService.this, text, Toast.LENGTH_LONG).show());
                } else {
                    final String failText = message == null ? getString(R.string.download_failed) : message;
                    mainHandler.post(() -> Toast.makeText(DownloadService.this, failText, Toast.LENGTH_LONG).show());
                }
                stopIfIdle();
            }
        });
    }

    private void cancelTask(String id) {
        if (id == null) return;
        DownloadTaskManager.Cancellable downloader;
        synchronized (running) {
            downloader = running.get(id);
        }
        if (downloader != null) downloader.cancel();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
            getString(R.string.download_channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
    }

    private void ensureForeground() {
        if (foregroundStarted) return;
        startForeground(NOTIFICATION_ID, buildNotification());
        foregroundStarted = true;
    }

    private void updateNotification() {
        if (!foregroundStarted || notificationManager == null) return;
        notificationManager.notify(NOTIFICATION_ID, buildNotification());
    }

    private Notification buildNotification() {
        int count;
        synchronized (running) {
            count = running.size();
        }
        long done = 0;
        long total = 0;
        List<DownloadTaskManager.Task> tasks = DownloadTaskManager.getInstance(this).snapshot();
        for (int i = 0; i < tasks.size(); i++) {
            DownloadTaskManager.Task task = tasks.get(i);
            if (task.status == DownloadTaskManager.STATUS_RUNNING && !task.hls) {
                done += task.done;
                if (task.total > 0) total += task.total;
            }
        }

        Notification.Builder builder = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.download_notification_title))
            .setContentText(getString(R.string.download_notification_text, count))
            .setOngoing(true)
            .setOnlyAlertOnce(true);
        if (total > 0) {
            builder.setProgress(100, (int) (done * 100 / total), false);
        } else {
            builder.setProgress(0, 0, true);
        }

        Intent open = new Intent(this, DownloadActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pending = PendingIntent.getActivity(this, 0, open, flags);
        builder.setContentIntent(pending);
        return builder.build();
    }

    private void stopIfIdle() {
        synchronized (running) {
            if (!running.isEmpty()) return;
        }
        if (foregroundStarted) {
            stopForeground(true);
            foregroundStarted = false;
        }
        stopSelf();
    }
}
