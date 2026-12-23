package com.dibao.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.URLUtil;
import android.widget.Button;
import android.widget.GridView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 展示当前网页里提取到的图片缩略图，勾选后交给下载服务保存。 */
public class ImagePickerActivity extends Activity {

    private static final int REQ_NOTIF = 2001;

    private ImageThumbAdapter adapter;
    private Button btnSave;
    private TextView tvCount;
    private String referer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_picker);

        ArrayList<String> urls = getIntent().getStringArrayListExtra("urls");
        referer = getIntent().getStringExtra("referer");
        if (urls == null) urls = new ArrayList<>();

        GridView grid = findViewById(R.id.pickGrid);
        TextView empty = findViewById(R.id.pickEmpty);
        tvCount = findViewById(R.id.tvPickCount);
        btnSave = findViewById(R.id.btnSaveSelected);

        adapter = new ImageThumbAdapter(this, urls, referer);
        adapter.setListener(this::updateCount);
        grid.setAdapter(adapter);
        grid.setEmptyView(empty);
        grid.setOnItemClickListener((parent, view, position, id) -> adapter.toggle(position));

        findViewById(R.id.btnPickBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnSelectAll).setOnClickListener(v -> adapter.selectAll(true));
        btnSave.setOnClickListener(v -> saveSelected());

        updateCount(0);
    }

    private void updateCount(int count) {
        tvCount.setText(String.valueOf(count));
        btnSave.setText(getString(R.string.image_picker_save, count));
        btnSave.setEnabled(count > 0);
    }

    private void saveSelected() {
        List<String> selected = adapter.getSelectedUrls();
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.image_picker_none_selected, Toast.LENGTH_SHORT).show();
            return;
        }
        requestNotificationPermissionIfNeeded();
        for (String url : selected) {
            startDownload(url);
        }
        Toast.makeText(this, getString(R.string.image_picker_saved, selected.size()), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void startDownload(String url) {
        try {
            String name = URLUtil.guessFileName(url, null, "image/jpeg");
            Intent intent = new Intent(this, DownloadService.class);
            intent.setAction(DownloadService.ACTION_START);
            intent.putExtra(DownloadService.EXTRA_URL, url);
            intent.putExtra(DownloadService.EXTRA_NAME, name);
            intent.putExtra(DownloadService.EXTRA_MIME, "image/jpeg");
            intent.putExtra(DownloadService.EXTRA_REFERER, referer);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            LogUtil.log("保存图片失败", e);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        requestPermissions(new String[] { android.Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF);
    }

    @Override
    protected void onDestroy() {
        if (adapter != null) adapter.shutdown();
        super.onDestroy();
    }
}
