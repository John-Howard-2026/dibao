package com.dibao.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DownloadActivity extends Activity {

    private static final int KIND_RUNNING = 0;
    private static final int KIND_RESUME = 1;
    private static final int KIND_DONE = 2;

    private ListView downloadList;
    private final List<ListEntry> entries = new ArrayList<>();
    private final List<RowInfo> rows = new ArrayList<>();
    private ListEntryAdapter adapter;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private boolean isRefreshing = true;
    private Runnable refreshTask;

    /** 列表每行对应的实体：进行中任务 / 可续传断点 / 已完成文件 */
    private static class RowInfo {
        int kind;
        String name;
        String path;
        String url;
        String mime;
        String referer;
        String userAgent;
        String taskId;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_download);

        downloadList = findViewById(R.id.downloadList);
        Button refreshBtn = findViewById(R.id.refreshBtn);

        adapter = new ListEntryAdapter(this, entries);
        downloadList.setAdapter(adapter);
        downloadList.setEmptyView(findViewById(R.id.downloadEmpty));

        findViewById(R.id.btnNavBack).setOnClickListener(v -> finish());

        refreshBtn.setOnClickListener(v -> refreshDownloadList());

        downloadList.setOnItemClickListener((parent, view, position, id) -> {
            if (position < 0 || position >= rows.size()) return;
            RowInfo row = rows.get(position);
            if (row.kind == KIND_RUNNING) {
                confirmCancel(row);
            } else if (row.kind == KIND_RESUME) {
                startResume(row);
            } else {
                openLocalFile(new File(row.path));
            }
        });

        refreshDownloadList();

        // 每 2 秒刷新一次进度
        refreshTask = () -> {
            if (!isRefreshing) return;
            refreshDownloadList();
            uiHandler.postDelayed(refreshTask, 2000);
        };
        uiHandler.postDelayed(refreshTask, 2000);
    }

    // 复用同一个 adapter，避免重建导致列表闪烁与滚动位置丢失
    private void refreshDownloadList() {
        entries.clear();
        rows.clear();

        Set<String> runningNames = new HashSet<>();
        List<DownloadTaskManager.Task> tasks = DownloadTaskManager.getInstance(this).snapshot();
        for (int i = 0; i < tasks.size(); i++) {
            DownloadTaskManager.Task task = tasks.get(i);
            if (task.status != DownloadTaskManager.STATUS_RUNNING) continue;
            runningNames.add(task.fileName);
            int percent = task.percent();
            String subtitle = percent < 0
                ? getString(R.string.download_status_waiting)
                : getString(R.string.download_status_downloading, percent);
            String extra;
            if (task.hls) {
                extra = task.total > 0
                    ? getString(R.string.media_hls_progress, (int) task.done, (int) task.total)
                    : getString(R.string.download_status_waiting);
            } else {
                extra = task.total > 0
                    ? getString(R.string.download_size, formatSize(task.done), formatSize(task.total))
                    : formatSize(task.done);
            }
            entries.add(new ListEntry(task.fileName, subtitle, extra));
            RowInfo row = new RowInfo();
            row.kind = KIND_RUNNING;
            row.taskId = task.id;
            row.name = task.fileName;
            rows.add(row);
        }

        appendResumable(runningNames);
        appendCompleted();

        adapter.notifyDataSetChanged();
    }

    /** 磁盘上还有 .dibao 断点的未完成任务，列出来供续传 */
    private void appendResumable(Set<String> runningNames) {
        File dir = PublicFilePublisher.tempDir(this, "http");
        File[] files = dir.listFiles();
        if (files == null) return;
        for (int i = 0; i < files.length; i++) {
            File meta = files[i];
            if (!meta.getName().endsWith(".dibao")) continue;
            try {
                JSONObject obj = new JSONObject(readText(meta));
                String name = obj.optString("name");
                if (name.isEmpty() || runningNames.contains(name)) continue;
                File part = new File(dir, name + ".part");
                if (!part.exists()) {
                    meta.delete();
                    continue;
                }
                long total = obj.optLong("total");
                long done = sumSegmentDone(obj.optJSONArray("segments"));
                if (total > 0 && done >= total) {
                    // 已下完却没发布出去，视为残留，清掉
                    meta.delete();
                    part.delete();
                    continue;
                }
                String extra = total > 0
                    ? getString(R.string.download_size, formatSize(done), formatSize(total))
                    : formatSize(done);
                entries.add(new ListEntry(name, getString(R.string.download_status_resume), extra));
                RowInfo row = new RowInfo();
                row.kind = KIND_RESUME;
                row.name = name;
                row.url = obj.optString("url");
                row.mime = obj.optString("mime");
                row.referer = obj.optString("referer");
                row.userAgent = obj.optString("ua");
                rows.add(row);
            } catch (Exception e) {
                LogUtil.log("读取下载断点失败", e);
            }
        }
    }

    private void appendCompleted() {
        DownloadRecordManager recordManager = DownloadRecordManager.getInstance(this);
        List<DownloadRecordManager.Record> records = recordManager.getAll();
        for (int i = 0; i < records.size(); i++) {
            DownloadRecordManager.Record record = records.get(i);
            File file = new File(record.path);
            if (!file.exists()) {
                recordManager.remove(record.path);
                continue;
            }
            entries.add(new ListEntry(record.name, getString(R.string.download_status_done), formatSize(file.length())));
            RowInfo row = new RowInfo();
            row.kind = KIND_DONE;
            row.name = record.name;
            row.path = record.path;
            rows.add(row);
        }
    }

    private void confirmCancel(final RowInfo row) {
        new AlertDialog.Builder(this)
            .setMessage(R.string.download_cancel_confirm)
            .setPositiveButton(R.string.download_cancel_yes, (dialog, which) -> {
                Intent intent = new Intent(DownloadActivity.this, DownloadService.class);
                intent.setAction(DownloadService.ACTION_CANCEL);
                intent.putExtra(DownloadService.EXTRA_TASK_ID, row.taskId);
                startService(intent);
                Toast.makeText(DownloadActivity.this, R.string.download_cancelled_toast, Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton(R.string.download_cancel_no, null)
            .show();
    }

    private void startResume(RowInfo row) {
        if (row.url == null || row.url.isEmpty()) {
            Toast.makeText(this, R.string.download_resume_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, DownloadService.class);
        intent.setAction(DownloadService.ACTION_START);
        intent.putExtra(DownloadService.EXTRA_URL, row.url);
        intent.putExtra(DownloadService.EXTRA_NAME, row.name);
        intent.putExtra(DownloadService.EXTRA_MIME, row.mime);
        intent.putExtra(DownloadService.EXTRA_REFERER, row.referer);
        intent.putExtra(DownloadService.EXTRA_USER_AGENT, row.userAgent);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void openLocalFile(File file) {
        if (!file.exists()) {
            Toast.makeText(this, "文件不存在或已经被删除了", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri fileUri = contentUriOf(file);
        if (fileUri == null) {
            fileUri = MediaFileProvider.uriFor(this, file);
        }
        if (fileUri == null) {
            Toast.makeText(this, "打开失败，可以到文件管理器的 Download 目录里手动打开", Toast.LENGTH_LONG).show();
            return;
        }

        String mime = mimeOf(file.getName());
        String kind = PublicFilePublisher.mediaKind(mime, file.getName());
        if (!kind.isEmpty()) {
            Intent play = new Intent(this, PlayerActivity.class);
            play.putExtra(PlayerActivity.EXTRA_URI, fileUri.toString());
            play.putExtra(PlayerActivity.EXTRA_NAME, file.getName());
            play.putExtra(PlayerActivity.EXTRA_MIME, mime);
            play.putExtra(PlayerActivity.EXTRA_KIND, kind);
            startActivity(play);
            return;
        }

        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setDataAndType(fileUri, mime);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "没有找到能打开这个文件的应用", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "打开文件时出错: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static String extensionOf(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
    }

    /** 从媒体库里拿文件的 content Uri：Android 7 起 file:// 不能再直接交给外部应用 */
    private Uri contentUriOf(File file) {
        boolean scoped = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
        Uri collection = scoped
            ? MediaStore.Downloads.EXTERNAL_CONTENT_URI
            : MediaStore.Files.getContentUri("external");
        String column = scoped ? MediaStore.Downloads.DISPLAY_NAME : MediaStore.MediaColumns.DATA;
        String value = scoped ? file.getName() : file.getAbsolutePath();

        try (Cursor cursor = getContentResolver().query(collection,
                new String[] { MediaStore.MediaColumns._ID }, column + "=?", new String[] { value }, null)) {
            if (cursor == null) return null;
            if (cursor.moveToFirst()) {
                return ContentUris.withAppendedId(collection, cursor.getLong(0));
            }
        } catch (Exception e) {
            LogUtil.log("查询媒体库失败", e);
        }
        return null;
    }

    private static String mimeOf(String fileName) {
        String ext = extensionOf(fileName);
        if ("ts".equals(ext)) return "video/mp2t";
        String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return mime == null ? "*/*" : mime;
    }

    private static long sumSegmentDone(JSONArray segments) {
        if (segments == null) return 0;
        long sum = 0;
        for (int i = 0; i < segments.length(); i++) {
            JSONObject item = segments.optJSONObject(i);
            if (item != null) sum += item.optLong("done");
        }
        return sum;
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

    private String formatSize(long bytes) {
        if (bytes <= 0) return "0 B";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

    @Override
    protected void onDestroy() {
        isRefreshing = false;
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
