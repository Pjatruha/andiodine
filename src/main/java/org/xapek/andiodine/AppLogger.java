package org.xapek.andiodine;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AppLogger {
    public static final String KEY_DEBUG_ENABLED = "debug_log_enabled";
    private static final String LOG_FILE_NAME = "andiodine_debug.log";
    private static final long MAX_LOG_BYTES = 256 * 1024;

    public static boolean isEnabled(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(AppListActivity.PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_DEBUG_ENABLED, false);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        ctx.getSharedPreferences(AppListActivity.PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DEBUG_ENABLED, enabled)
                .apply();
        if (enabled) {
            logForce(ctx, "=== Подробное диагностическое логирование включено ===");
        }
    }

    public static void log(Context ctx, String msg) {
        if (!isEnabled(ctx)) return;
        logForce(ctx, msg);
    }

    public static synchronized void logForce(Context ctx, String msg) {
        try {
            File file = new File(ctx.getFilesDir(), LOG_FILE_NAME);
            if (file.exists() && file.length() > MAX_LOG_BYTES) {
                file.delete();
            }
            String ts = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
            FileWriter fw = new FileWriter(file, true);
            fw.write("[" + ts + "] " + msg + "\n");
            fw.close();
        } catch (Exception ignored) {
        }
    }

    public static synchronized String readAll(Context ctx) {
        File file = new File(ctx.getFilesDir(), LOG_FILE_NAME);
        if (!file.exists()) return "Журнал пуст. Включите запись лога и запустите подключение.";
        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader br = new BufferedReader(new FileReader(file));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
            br.close();
        } catch (Exception e) {
            return "Ошибка чтения лога: " + e.getMessage();
        }
        return sb.toString();
    }

    public static synchronized void clear(Context ctx) {
        File file = new File(ctx.getFilesDir(), LOG_FILE_NAME);
        if (file.exists()) {
            file.delete();
        }
    }
}
