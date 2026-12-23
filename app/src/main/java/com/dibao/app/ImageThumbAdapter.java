package com.dibao.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 图片缩略图网格适配器：异步拉取缩略图（采样 + 内存缓存）并维护选中态。 */
public class ImageThumbAdapter extends BaseAdapter {

    public interface Listener {
        void onSelectionChanged(int count);
    }

    private static final String UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    private static final int THUMB_TARGET = 256;
    private static final long MAX_IMAGE_BYTES = 12L * 1024 * 1024;

    private final Context context;
    private final List<String> urls;
    private final String referer;
    private final Set<String> selected = new HashSet<>();
    private final LruCache<String, Bitmap> cache = new LruCache<>(120);
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;

    public ImageThumbAdapter(Context context, List<String> urls, String referer) {
        this.context = context;
        this.urls = urls;
        this.referer = referer;
    }

    public void setListener(Listener l) { this.listener = l; }

    public void shutdown() { pool.shutdownNow(); }

    @Override public int getCount() { return urls.size(); }
    @Override public Object getItem(int position) { return urls.get(position); }
    @Override public long getItemId(int position) { return position; }

    public List<String> getSelectedUrls() { return new ArrayList<>(selected); }

    public void toggle(int position) {
        if (position < 0 || position >= urls.size()) return;
        String url = urls.get(position);
        if (!selected.remove(url)) selected.add(url);
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(selected.size());
    }

    public void selectAll(boolean all) {
        selected.clear();
        if (all) selected.addAll(urls);
        notifyDataSetChanged();
        if (listener != null) listener.onSelectionChanged(selected.size());
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View root = convertView;
        if (root == null) {
            root = LayoutInflater.from(context).inflate(R.layout.item_image_thumb, parent, false);
        }
        ImageView image = root.findViewById(R.id.thumbImage);
        TextView check = root.findViewById(R.id.thumbCheck);
        String url = urls.get(position);

        boolean isSelected = selected.contains(url);
        check.setVisibility(isSelected ? View.VISIBLE : View.GONE);
        root.setBackgroundResource(isSelected ? R.drawable.bg_thumb_sel : android.R.color.transparent);

        image.setTag(url);
        Bitmap bmp = cache.get(url);
        if (bmp != null) {
            image.setImageBitmap(bmp);
        } else {
            image.setImageDrawable(null);
            loadThumb(url, image);
        }
        return root;
    }

    private void loadThumb(final String url, final ImageView image) {
        pool.execute(() -> {
            Bitmap bmp = fetchThumb(url);
            if (bmp == null) return;
            cache.put(url, bmp);
            main.post(() -> {
                if (url.equals(image.getTag())) image.setImageBitmap(bmp);
            });
        });
    }

    private Bitmap fetchThumb(String url) {
        try {
            byte[] data = fetchBytes(url);
            if (data == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / sample > THUMB_TARGET * 2 || bounds.outHeight / sample > THUMB_TARGET * 2) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception e) {
            return null;
        }
    }

    private byte[] fetchBytes(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "image/*,*/*");
            if (referer != null && !referer.isEmpty()) c.setRequestProperty("Referer", referer);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
            if (c.getResponseCode() < 200 || c.getResponseCode() >= 300) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                long total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_IMAGE_BYTES) return null;
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            c.disconnect();
        }
    }
}
