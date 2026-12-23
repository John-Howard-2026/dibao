package com.dibao.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.InputStream;

/**
 * 应用内查看/播放下载好的媒体文件：content:// 由 MediaFileProvider（私有目录）或系统媒体库提供。
 * 图片用 ImageView 显示；音频/视频用 VideoView 播放；打不开时兜底交给外部。
 */
public class PlayerActivity extends Activity {

    public static final String EXTRA_URI = "uri";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_MIME = "mime";
    public static final String EXTRA_KIND = "kind";

    private VideoView videoView;
    private ImageView imageView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        videoView = findViewById(R.id.playerView);
        imageView = findViewById(R.id.playerImage);
        TextView audioHint = findViewById(R.id.playerAudioHint);
        TextView title = findViewById(R.id.playerTitle);

        String uri = getIntent().getStringExtra(EXTRA_URI);
        String name = getIntent().getStringExtra(EXTRA_NAME);
        String mime = getIntent().getStringExtra(EXTRA_MIME);
        String kind = getIntent().getStringExtra(EXTRA_KIND);
        title.setText(TextUtils.isEmpty(name) ? getString(R.string.player_title) : name);

        findViewById(R.id.btnPlayerBack).setOnClickListener(v -> finish());

        if (TextUtils.isEmpty(uri)) {
            Toast.makeText(this, R.string.player_failed, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if ("image".equals(kind)) {
            showImage(uri, mime);
        } else {
            if ("audio".equals(kind)) audioHint.setVisibility(View.VISIBLE);
            playMedia(uri, mime);
        }
    }

    private void showImage(String uri, String mime) {
        videoView.setVisibility(View.GONE);
        imageView.setVisibility(View.VISIBLE);
        try {
            Bitmap bitmap = decodeSampled(Uri.parse(uri));
            if (bitmap == null) {
                fallback(uri, mime);
                return;
            }
            imageView.setImageBitmap(bitmap);
        } catch (Exception e) {
            LogUtil.log("显示图片失败", e);
            fallback(uri, mime);
        }
    }

    /** 先读尺寸算采样率，避免大图 OOM；解码失败返回 null */
    private Bitmap decodeSampled(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
        int target = 2048;
        int sample = 1;
        while (bounds.outWidth / sample > target || bounds.outHeight / sample > target) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }

    private void playMedia(String uri, String mime) {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        MediaController controller = new MediaController(this);
        controller.setAnchorView(videoView);
        videoView.setMediaController(controller);
        videoView.setOnErrorListener((mp, what, extra) -> {
            fallback(uri, mime);
            return true;
        });
        videoView.setVideoURI(Uri.parse(uri));
        videoView.start();
    }

    private void fallback(String uri, String mime) {
        Toast.makeText(this, R.string.player_failed, Toast.LENGTH_SHORT).show();
        openExternal(uri, mime);
        finish();
    }

    private void openExternal(String uri, String mime) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setDataAndType(Uri.parse(uri), TextUtils.isEmpty(mime) ? "*/*" : mime);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.player_no_external, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            LogUtil.log("外部播放失败", e);
        }
    }
}
