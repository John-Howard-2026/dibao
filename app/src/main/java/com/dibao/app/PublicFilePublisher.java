package com.dibao.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * 把应用私有目录里下好的文件发布到公共「下载」目录。
 * Android 10+ 走 MediaStore，旧版本直接写文件并触发媒体扫描（否则下载管理页拿不到它的 Uri）。
 */
public class PublicFilePublisher {

    /** 发布下载文件；成功返回可展示的绝对路径，失败返回 null（调用方保留源文件）。 */
    public static String publish(Context context, File source, String fileName, String mimeType) {
        if (mimeType == null || mimeType.isEmpty()) mimeType = "application/octet-stream";
        // 图片/视频改存应用私有目录：不进 MediaStore，相册/图库扫不到
        if (isMedia(mimeType, fileName)) {
            return publishToPrivate(context, source, fileName);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return publishViaMediaStore(context, source, fileName, mimeType);
        }
        return publishDirect(context, source, fileName);
    }

    private static final String[] IMAGE_EXT = {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif"
    };
    private static final String[] VIDEO_EXT = {
        "mp4", "m4v", "webm", "mkv", "mov", "avi", "3gp", "3g2", "flv",
        "ts", "m2ts", "mts", "wmv", "mpg", "mpeg", "ogv"
    };
    private static final String[] AUDIO_EXT = {
        "mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav",
        "mid", "midi", "wma", "amr", "aiff", "ape"
    };

    /** 图片/视频/音频任一，返回 "image"/"video"/"audio"；其它返回空串 */
    public static String mediaKind(String mimeType, String fileName) {
        if (mimeType != null) {
            String mime = mimeType.toLowerCase(Locale.ROOT);
            if (mime.startsWith("image/")) return "image";
            if (mime.startsWith("video/")) return "video";
            if (mime.startsWith("audio/")) return "audio";
        }
        String ext = extensionOf(fileName);
        if (contains(IMAGE_EXT, ext)) return "image";
        if (contains(VIDEO_EXT, ext)) return "video";
        if (contains(AUDIO_EXT, ext)) return "audio";
        return "";
    }

    /** mime 或扩展名表明是图片/视频/音频，就当作媒体处理 */
    public static boolean isMedia(String mimeType, String fileName) {
        return !mediaKind(mimeType, fileName).isEmpty();
    }

    private static boolean contains(String[] values, String value) {
        if (value == null || value.isEmpty()) return false;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(value)) return true;
        }
        return false;
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** 媒体文件落到应用私有目录，不进媒体库，相册扫不到 */
    private static String publishToPrivate(Context context, File source, String fileName) {
        try {
            File dir = tempDir(context, "media");
            File dest = uniqueFile(dir, fileName);
            OutputStream out = new FileOutputStream(dest);
            try {
                copy(source, out);
            } finally {
                out.close();
            }
            return dest.getAbsolutePath();
        } catch (Exception e) {
            LogUtil.log("保存到应用私有目录失败", e);
            return null;
        }
    }

    private static File uniqueFile(File dir, String fileName) {
        File candidate = new File(dir, fileName);
        if (!candidate.exists()) return candidate;
        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            base = fileName.substring(0, dot);
            ext = fileName.substring(dot);
        }
        int index = 1;
        while (candidate.exists() && index < 10000) {
            candidate = new File(dir, base + " (" + index + ")" + ext);
            index++;
        }
        return candidate;
    }

    private static String publishViaMediaStore(Context context, File source, String fileName, String mimeType) {
        ContentResolver resolver = context.getContentResolver();
        Uri item = null;
        try {
            // 自己先避重名：MediaStore 对同名文件的处理在不同 ROM/版本上不一致（有的改名、有的直接失败），
            // 提前取一个唯一名，避免最后拿到的路径和实际落盘文件对不上
            String unique = uniqueName(resolver, fileName);
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, unique);
            values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            item = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (item == null) return null;
            OutputStream out = resolver.openOutputStream(item);
            if (out == null) {
                resolver.delete(item, null, null);
                return null;
            }
            try {
                copy(source, out);
            } finally {
                out.close();
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            resolver.update(item, done, null, null);
            // 以 MediaStore 里的实际名字为准，别用请求名去拼（系统可能改过名）
            String actual = displayNameOf(resolver, item);
            if (actual == null || actual.isEmpty()) actual = unique;
            return new File(publicDownloadDir(), actual).getAbsolutePath();
        } catch (Exception e) {
            LogUtil.log("发布到下载目录失败", e);
            if (item != null) {
                try {
                    resolver.delete(item, null, null);
                } catch (Exception ignored) {
                }
            }
            return null;
        }
    }

    /** 下载目录里已有同名就自增一个 (n)，返回可用的唯一文件名 */
    private static String uniqueName(ContentResolver resolver, String fileName) {
        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            base = fileName.substring(0, dot);
            ext = fileName.substring(dot);
        }
        String candidate = fileName;
        int index = 1;
        while (downloadsHasName(resolver, candidate) && index < 10000) {
            candidate = base + " (" + index + ")" + ext;
            index++;
        }
        return candidate;
    }

    private static boolean downloadsHasName(ContentResolver resolver, String name) {
        Cursor cursor = null;
        try {
            cursor = resolver.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    new String[] { MediaStore.MediaColumns._ID },
                    MediaStore.MediaColumns.DISPLAY_NAME + "=?",
                    new String[] { name }, null);
            return cursor != null && cursor.moveToFirst();
        } catch (Exception e) {
            return false;
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private static String displayNameOf(ContentResolver resolver, Uri item) {
        Cursor cursor = null;
        try {
            cursor = resolver.query(item, new String[] { MediaStore.MediaColumns.DISPLAY_NAME }, null, null, null);
            if (cursor != null && cursor.moveToFirst()) return cursor.getString(0);
        } catch (Exception e) {
            return null;
        } finally {
            if (cursor != null) cursor.close();
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private static String publishDirect(Context context, File source, String fileName) {
        try {
            File dest = new File(publicDownloadDir(), fileName);
            OutputStream out = new java.io.FileOutputStream(dest);
            try {
                copy(source, out);
            } finally {
                out.close();
            }
            MediaScannerConnection.scanFile(context, new String[] { dest.getAbsolutePath() }, null, null);
            return dest.getAbsolutePath();
        } catch (Exception e) {
            LogUtil.log("发布到下载目录失败", e);
            return null;
        }
    }

    /** 应用私有目录下按用途分的临时目录，用于边下边拼。 */
    public static File tempDir(Context context, String name) {
        File base = context.getExternalFilesDir(null);
        if (base == null) base = context.getFilesDir();
        File dir = new File(base, name);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static void copy(File source, OutputStream out) throws IOException {
        InputStream in = new FileInputStream(source);
        try {
            byte[] buffer = new byte[32768];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        } finally {
            in.close();
        }
    }

    @SuppressWarnings("deprecation")
    public static File publicDownloadDir() {
        return Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
    }
}
