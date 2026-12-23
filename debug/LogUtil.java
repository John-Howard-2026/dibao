// 文件：app/src/main/java/com/dibao/application/LogUtil.java
package com.dibao.app;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class LogUtil {
    private static final String DIR_PATH = "/storage/emulated/0/Download/rizhi/";
    private static final String FILE_PATH = DIR_PATH + "dibao.txt";

    public static void init() {
        try {
            File dir = new File(DIR_PATH);
            if (!dir.exists()) {
                dir.mkdirs();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void log(String message) {
        try {
            File dir = new File(DIR_PATH);
            if (!dir.exists()) dir.mkdirs();
            File file = new File(FILE_PATH);
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            String time = sdf.format(new Date());
            try (FileWriter writer = new FileWriter(file, true)) {
                writer.write("[" + time + "] " + message + "\n");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void log(String tag, Throwable t) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        t.printStackTrace(pw);
        log(tag + " 异常:\n" + sw.toString());
    }
}
